package xyz.pyrehaven.whostoppedthemusic.music;

import com.mojang.blaze3d.audio.Channel;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.MusicManager.MusicFrequency;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import xyz.pyrehaven.whostoppedthemusic.JukeboxSetting;
import xyz.pyrehaven.whostoppedthemusic.Mode;
import xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic;
import xyz.pyrehaven.whostoppedthemusic.mixin.MusicFrequencyInvoker;
import xyz.pyrehaven.whostoppedthemusic.mixin.MusicManagerAccessor;
import xyz.pyrehaven.whostoppedthemusic.music.custom.CustomPlayback;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Preview;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioTransition;
import xyz.pyrehaven.whostoppedthemusic.music.custom.SituationReader;

/**
 * Selection, transport and transitions inside the vanilla manager's playback loop.
 *
 * Vanilla still owns the gap between songs and the channels. Everything that switches songs on
 * purpose goes through {@link #startTrack}: Next, Previous, a picked song, and Custom's scenario
 * changes ({@link #followScenario}). A switch is either a hard cut (the old song stops at once)
 * or, with Smooth fades on, a crossfade: the old song is handed to {@link #mixer} and keeps
 * playing while it fades out, and the new song starts at once and fades in over it.
 */
public final class MusicDirector {
    public static final Music BASIC = new Music(Holder.direct(SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("whostoppedthemusic", "basic"))), Musics.GAME.minDelay(), Musics.GAME.maxDelay(), false);

    private final Minecraft client;
    private final MusicManager manager;
    private final MusicManagerAccessor vanilla;
    private final RandomSource random = RandomSource.create();
    private SoundInstance paused;
    private final Deck deck = new Deck(new Random());
    private Mode mode = Mode.VANILLA;
    private boolean stopped;
    private boolean jukeboxHeld;
    // What the next startPlaying picks (see choose): a chosen song, and a fade-in for a crossfade.
    private Track requested;
    private int requestedFadeIn;
    private volatile SoundInstance advancing;
    private final CustomPlayback custom = new CustomPlayback(WhoStoppedTheMusic.settings(), WhoStoppedTheMusic.LIBRARY);
    private final Preview preview;
    private final FadeMixer<TrackSoundInstance> mixer;

    public MusicDirector(Minecraft client, MusicManager manager) {
        this.client = client;
        this.manager = manager;
        this.vanilla = (MusicManagerAccessor) manager;
        this.preview = new Preview(client, this);
        this.mixer = new FadeMixer<>(TrackSoundInstance::fade, this::sounding, track -> client.getSoundManager().stop(track));
    }

    public Preview preview() { return preview; }
    public boolean jukeboxHolding() { return jukebox() == JukeboxSetting.PAUSE_MUSIC && JukeboxWatcher.nearby(client); }

    public boolean basic() { return WhoStoppedTheMusic.settings().mode() == Mode.BASIC; }

    public boolean custom() { return WhoStoppedTheMusic.settings().mode() == Mode.CUSTOM; }
    private boolean playlist() { return basic() || custom(); }
    public CustomPlayback customPlayback() { return custom; }

    public Music music(Music vanilla) { return custom() ? custom.music() : basic() ? BASIC : vanilla; }

    public MusicFrequency frequency(MusicFrequency vanilla) {
        return custom() && custom.resolution() != null ? MusicFrequency.valueOf(custom.resolution().frequency().name()) : vanilla;
    }

    public float volume(float vanilla) { return basic() || custom() && custom.edited() ? 1 : vanilla; }

    private JukeboxSetting jukebox() {
        return custom() && custom.resolution() != null ? custom.resolution().jukebox() : WhoStoppedTheMusic.settings().jukebox();
    }

    /** Picks the gap before the next song the way the game does when music stops. */
    public void pickGap() {
        var frequency = frequency(vanilla.whostoppedthemusic$frequency());
        vanilla.whostoppedthemusic$nextSongDelay(((MusicFrequencyInvoker) (Object) frequency)
                .whostoppedthemusic$nextSongDelay(music(client.getSituationalMusic()), random) + 100);
    }

    /** Follows a change of mode at once (a hard cut); returns whether the mode changed. */
    public boolean syncMode() {
        Mode selected = WhoStoppedTheMusic.settings().mode();
        if (mode == selected) return false;
        mode = selected;
        custom.resetWinners();
        if (custom()) resolveCustom();
        stopped = false;
        requested = null;
        cutStop();
        vanilla.whostoppedthemusic$nextSongDelay(0);
        return true;
    }

    public List<Track> selected() {
        var settings = WhoStoppedTheMusic.settings();
        return WhoStoppedTheMusic.LIBRARY.tracks().stream().filter(Track::playable).filter(t -> settings.ticked(t.id())).toList();
    }

    private void configureDeck() {
        if (custom()) return;
        deck.configure(selected().stream().map(t -> new Deck.Entry(t.id(), 1)).toList(),
                WhoStoppedTheMusic.settings().shuffle());
    }

    /** Stops the current song and every fading one at once (Stop, mode switch, a failed or removed song). */
    private void cutStop() {
        cutFades();
        manager.stopPlaying();
    }

    private boolean fadesEnabled() { return playlist() && WhoStoppedTheMusic.settings().fades(); }

    /** A crossfade needs a song that is really being heard: not paused, previewed over or held by a jukebox. */
    private boolean canCrossfade() {
        return fadesEnabled() && current() instanceof TrackSoundInstance track && !track.preview()
                && active() && !paused() && !preview.active() && !jukeboxHolding();
    }

    /** Stops every song that is still fading out (pause, stop, preview, jukebox, mode or world switch). */
    public void cutFades() { mixer.cut(); }

    /** Songs fading out right now, oldest first (for tests). */
    public List<TrackSoundInstance> fading() { return mixer.fading(); }

    private boolean sounding(SoundInstance sound) {
        var handle = channel(sound);
        return handle != null && !handle.isStopped();
    }

    private void tickFades() {
        var current = current() instanceof TrackSoundInstance track ? track : null;
        boolean held = paused() || preview.active() || jukeboxHolding();
        if (mixer.tick(current, held)) client.getSoundManager().refreshCategoryVolume(SoundSource.MUSIC);
    }

    /**
     * Plays the next song now: {@code explicit}, or else the active deck's next song. With
     * {@code outTicks > 0} and a song audibly playing, it crossfades: the old song fades out over
     * {@code outTicks} while the new one fades in over {@code inTicks}, both heard together.
     * Otherwise the old song stops at once and the new one starts at full volume.
     */
    private void startTrack(Track explicit, int outTicks, int inTicks) {
        Music music = music(client.getSituationalMusic());
        if (music == null) return;
        stopped = false;
        boolean crossfade = outTicks > 0 && canCrossfade();
        if (crossfade) {
            mixer.handOff((TrackSoundInstance) current(), outTicks);
            vanilla.whostoppedthemusic$currentMusic(null);
        } else {
            cutStop();
        }
        requested = explicit;
        requestedFadeIn = crossfade ? inTicks : 0;
        try {
            manager.startPlaying(music);
        } finally {
            requested = null;
            requestedFadeIn = 0;
        }
        // Faded into silence (or nothing may start yet): wait the usual gap, as after a stop.
        if (crossfade && current() == null) pickGap();
    }

    /** Custom: when the scenario changes, switch songs the way {@link ScenarioTransition} says. */
    private void followScenario() {
        var to = custom.resolution();
        if (to == null) return;
        var from = custom.followed();
        custom.follow();
        if (stopped) return;
        boolean audible = active() && !paused();
        String playing = audible && current() instanceof TrackSoundInstance track ? track.track().id() : null;
        switch (ScenarioTransition.plan(from, to, fadesEnabled(), audible, playing)) {
            case KEEP -> { }
            case CUT -> {
                if (to.silent()) cutStop();
                else startTrack(null, 0, 0);
            }
            case CROSSFADE -> startTrack(null, Fade.SCENARIO_OUT_TICKS, Fade.SCENARIO_IN_TICKS);
        }
    }

    public void playlistChanged() {
        configureDeck();
        if (basic() && selected().isEmpty()) manager.stopPlaying();
    }

    public void libraryChanged() {
        preview.libraryChanged();
        custom.reload();
        configureDeck();
        if (current() instanceof TrackSoundInstance chosen && chosen.track().local() != null
                && WhoStoppedTheMusic.LIBRARY.tracks().stream().noneMatch(t -> t.id().equals(chosen.track().id()) && t.playable())) {
            cutStop();
        }
    }

    /**
     * Runs before vanilla's tick, in this order: follow the mode, resolve Custom's scenario, move
     * the fades, then the holds (preview, pause, jukebox), then Custom's scenario switch. Returns
     * true to skip vanilla's tick (held, or stopped).
     */
    public boolean holdTick() {
        if (!syncMode() && custom()) resolveCustom();
        tickFades();
        observeChannel();
        if (preview.tick()) return true;
        if (paused()) return true;
        if (jukeboxHolding()) {
            if (!jukeboxHeld) cutFades();
            jukeboxHeld = true;
            vanilla.whostoppedthemusic$fadePlaying(0);
            return true;
        }
        if (jukeboxHeld) {
            jukeboxHeld = false;
            var handle = channel();
            if (handle != null) handle.execute(channel -> ((MusicChannelControl) channel).whostoppedthemusic$pause(false));
            vanilla.whostoppedthemusic$nextSongDelay(0);
        }
        if (custom()) followScenario();
        return playlist() && stopped;
    }

    public void worldChanged(ClientLevel level) {
        preview.cancel();
        cutFades();
        custom.catalog().rebuild(level == null ? RegistryAccess.EMPTY : level.registryAccess(),
                level == null ? null : level.dimensionType(), WhoStoppedTheMusic.settings());
        custom.reload();
    }

    private void resolveCustom() {
        custom.tick(SituationReader.read(client), client.level == null ? null : client.level.dimensionType());
    }

    private Deck activeDeck() { return custom() ? custom.deck() : deck; }

    public boolean mayStart() {
        return !preview.active() && !jukeboxHolding()
                && (!playlist() || !stopped && (requested != null || (custom()
                ? custom.resolution() != null && !custom.resolution().silent() : !selected().isEmpty())));
    }

    /** Vanilla's startPlaying asks for the song to play; Basic and Custom pick it here. */
    public SimpleSoundInstance choose(SoundEvent vanilla) {
        if (!playlist()) return SimpleSoundInstance.forMusic(vanilla);
        configureDeck();
        Track track = requested != null ? requested : WhoStoppedTheMusic.LIBRARY.find(activeDeck().next()).orElseThrow();
        var chosen = new TrackSoundInstance(music(BASIC).sound().value().location(), track);
        if (requestedFadeIn > 0) chosen.fade().fadeIn(requestedFadeIn);
        // A song from the current scenario is playing, so the music follows that scenario now.
        if (custom()) custom.follow();
        return chosen;
    }

    public boolean canPrevious() { return playlist() && !stopped && activeDeck() != null && activeDeck().canPrevious(); }

    public void previous() {
        if (!canPrevious()) return;
        configureDeck();
        String id = activeDeck().previous();
        if (id != null) startTrack(WhoStoppedTheMusic.LIBRARY.find(id).orElseThrow(), Fade.SKIP_OUT_TICKS, Fade.SKIP_IN_TICKS);
    }

    public void play(Track track) {
        if (!track.playable()) return;
        configureDeck();
        activeDeck().played(track.id());
        startTrack(WhoStoppedTheMusic.LIBRARY.find(track.id()).orElseThrow(), Fade.SKIP_OUT_TICKS, Fade.SKIP_IN_TICKS);
    }

    public void next() {
        syncMode();
        startTrack(null, Fade.SKIP_OUT_TICKS, Fade.SKIP_IN_TICKS);
    }

    public static MusicDirector get(Minecraft client) {
        return ((DirectorAccess) client.getMusicManager()).whostoppedthemusic$director();
    }

    public SoundInstance current() {
        return vanilla.whostoppedthemusic$currentMusic();
    }

    public boolean active() {
        var handle = channel();
        return handle != null && !handle.isStopped();
    }

    public boolean paused() {
        return paused != null && paused == current() && active();
    }

    /** Sample native playback on the sound thread, including startup and jukebox fades. */
    private void observeChannel() {
        var source = displaySource();
        var handle = channel(source);
        if (handle == null || handle.isStopped()) advancing = null;
        else handle.execute(channel -> advancing = channel.playing() ? source : null);
    }

    public boolean advancing() {
        return advancing != null && advancing == current() && active() && !paused();
    }

    /** The editor temporarily displays its preview instead of the held background source. */
    public SoundInstance displaySource() {
        return preview.active() ? preview.source() : current();
    }

    public boolean displayAdvancing() {
        var source = displaySource();
        var handle = channel(source);
        return source != null && source == advancing && handle != null && !handle.isStopped()
                && (source != current() || !paused());
    }

    public boolean playing(Track track) {
        var source = displaySource();
        var handle = channel(source);
        if (handle == null || handle.isStopped()) return false;
        if (source instanceof TrackSoundInstance chosen) return chosen.track().id().equals(track.id());
        return source.getSound() != null && source.getSound().getLocation().toString().equals(track.id());
    }

    public boolean canNext() {
        if (custom()) return custom.resolution() != null && !custom.resolution().silent();
        return basic() ? !selected().isEmpty() : client.getSituationalMusic() != null;
    }

    public Track.Metadata metadata() {
        if (!active() || manager.getCurrentMusicTranslationKey() == null)
            return new Track.Metadata(Component.empty(), Component.empty());
        if (current() instanceof TrackSoundInstance track) return track.track().metadata();
        String id = current().getSound().getLocation().toString();
        return WhoStoppedTheMusic.LIBRARY.find(id).map(Track::metadata).orElseGet(() -> Track.metadata(Component.translatableWithFallback(
                        manager.getCurrentMusicTranslationKey().replace('/', '.'), TrackNames.prettify(id))));
    }

    public Component playbackStatus() {
        if (!active()) return Component.translatable("whostoppedthemusic.cassette.silence");
        if (paused()) return Component.translatable("whostoppedthemusic.state.paused");
        return client.options.getFinalSoundSourceVolume(SoundSource.MUSIC) > 0 ? Component.empty()
                : Component.translatable("whostoppedthemusic.state.muted");
    }

    /** Vanilla has resolved the sound and allocated its channel; stream loading may still be pending. */
    public void started() {
        paused = null;
        var handle = channel();
        if (handle != null) {
            handle.execute(channel -> ((MusicChannelControl) channel).whostoppedthemusic$manage());
        }
    }

    public void togglePlayback() {
        preview.cancel();
        cutFades();
        if (!active()) {
            next();
            return;
        }
        boolean resume = paused();
        paused = resume ? null : current();
        var handle = channel();
        if (handle != null) {
            handle.execute(channel -> ((MusicChannelControl) channel).whostoppedthemusic$pause(!resume));
        }
    }

    public void stop() {
        if (!playlist()) return;
        stopped = true;
        cutStop();
    }

    public void stopped() {
        preview.cancel();
        paused = null;
    }

    /** An asynchronously failed open must release its INITIAL native source as well. */
    public void failed(TrackSoundInstance source) {
        var handle = SoundChannels.get(client, source);
        if (handle != null) handle.execute(Channel::destroy);
        preview.failed(source);
        mixer.remove(source);
        if (current() == source) cutStop();
    }

    private ChannelAccess.ChannelHandle channel() {
        return channel(current());
    }

    private ChannelAccess.ChannelHandle channel(SoundInstance source) {
        return SoundChannels.get(client, source);
    }

}
