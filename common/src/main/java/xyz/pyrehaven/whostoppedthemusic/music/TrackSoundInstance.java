package xyz.pyrehaven.whostoppedthemusic.music;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.util.valueproviders.ConstantFloat;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

public final class TrackSoundInstance extends SimpleSoundInstance {
    private final Track track;
    private final boolean preview;
    private WeighedSoundEvents resolved;
    private final Fade fade = new Fade();
    private static final AtomicInteger STREAMS_OPENED = new AtomicInteger();

    /** How many song streams the loader asked this mod for (used by the start-up self-test). */
    public static int streamsOpened() { return STREAMS_OPENED.get(); }

    public TrackSoundInstance(Identifier pool, Track track) {
        this(pool, track, false);
    }

    public TrackSoundInstance(Identifier pool, Track track, boolean preview) {
        super(pool, SoundSource.MUSIC, 1, 1, SoundInstance.createUnseededRandom(), false, 0, Attenuation.NONE, 0, 0, 0, true);
        this.track = track;
        this.preview = preview;
        relative = true;
        attenuation = Attenuation.NONE;
    }

    public Track track() { return track; }
    public boolean preview() { return preview; }
    /** Smooth-fade level; the director moves it, the sound engine reads it through getVolume(). */
    public Fade fade() { return fade; }

    // The engine reads this when the song starts and whenever Music volume is refreshed.
    @Override public float getVolume() { return super.getVolume() * fade.level(); }

    @Override public boolean canPlaySound() { return track.playable(); }
    @Override public boolean canStartSilent() { return preview; }

    // Fabric (Fabric API's sound hook) calls this one.
    public CompletableFuture<AudioStream> getAudioStream(
            SoundBufferLibrary library, Identifier id, boolean looping) {
        return openStream(library, id, looping);
    }

    // NeoForge calls this one instead (same job, its own name).
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, Sound sound, boolean looping) {
        return openStream(library, sound.getPath(), looping);
    }

    private CompletableFuture<AudioStream> openStream(SoundBufferLibrary library, Identifier id, boolean looping) {
        STREAMS_OPENED.incrementAndGet();
        if (!preview && track.local() == null) return library.getStream(id, looping);
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (!preview) return track.local().open();
                var client = Minecraft.getInstance();
                MidpointAudioStream.Input input = track.local() == null
                        ? () -> client.getResourceManager().getResourceOrThrow(id).open()
                        : () -> Files.newInputStream(track.local().song().file());
                MidpointAudioStream.Decoder decoder = track.local() == null
                        ? () -> new JOrbisAudioStream(input.open()) : track.local()::open;
                boolean ogg = track.local() == null || track.local().song().file().toString().toLowerCase(Locale.ROOT).endsWith(".ogg");
                return MidpointAudioStream.open(input, decoder, ogg);
            }
            catch (IOException | RuntimeException error) {
                if (track.local() != null) track.local().failed(error);
                var client = Minecraft.getInstance();
                client.execute(() -> MusicDirector.get(client).failed(this));
                throw new CompletionException(error);
            }
        }, Util.nonCriticalIoPool());
    }

    // Minecraft 26.4 calls this one (resolve, then say whether there's a sound to play).
    @VersionGated("26.4+")
    public boolean resolveAndSelectSound(SoundManager manager) {
        resolveTrack();
        return sound != null;
    }

    // Minecraft 26.3 calls this one.
    @Override
    @VersionGated("26.3")
    public WeighedSoundEvents getOrResolve(SoundManager manager) {
        return resolveTrack();
    }

    // Minecraft 26.1 to 26.2 call this one instead (same job, older name).
    public WeighedSoundEvents resolve(SoundManager manager) {
        return resolveTrack();
    }

    // Minecraft 26.3+ asks for the resolved event separately; older versions never do.
    @Override
    @VersionGated("26.3+")
    public WeighedSoundEvents getSoundEvent() {
        return resolved;
    }

    private WeighedSoundEvents resolveTrack() {
        sound = track.sound();
        if (preview) sound = new Sound(sound.getLocation(), sound.getVolume(),
                ConstantFloat.of(1), sound.getWeight(), sound.getType(), true, false, sound.getAttenuationDistance());
        resolved = Compat.weighedSoundEvents(identifier);
        resolved.addSound(sound);
        return resolved;
    }
}
