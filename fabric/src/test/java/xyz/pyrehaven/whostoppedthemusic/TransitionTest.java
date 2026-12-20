package xyz.pyrehaven.whostoppedthemusic;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import xyz.pyrehaven.whostoppedthemusic.music.Deck;
import xyz.pyrehaven.whostoppedthemusic.music.Fade;
import xyz.pyrehaven.whostoppedthemusic.music.FadeMixer;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ContextResolver;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Resolution;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioConfig;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioConfig.Frequency;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioId;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioTransition;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Situation;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Situation.Precipitation;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Special;

import static xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioTransition.*;

/**
 * 3.0.0 transitions: Interrupt is a sudden switch, Smooth fades is a real overlapping crossfade,
 * and rapid switches never leak a song. {@link Player} drives {@link FadeMixer} and
 * {@link ScenarioTransition} the same way MusicDirector does, with fake channels.
 */
final class TransitionTest {
    private static final ScenarioId PLAINS = ScenarioId.biome("minecraft:plains");
    private static final ScenarioId RIVER = ScenarioId.biome("minecraft:river");
    private static final ScenarioId DESERT = ScenarioId.biome("minecraft:desert");
    private static final ScenarioId BIRCH = ScenarioId.biome("minecraft:birch_forest");
    private static final ScenarioId TAIGA = ScenarioId.biome("minecraft:taiga");
    private static final ScenarioId GROUP = ScenarioId.group("g1");
    private static final ScenarioId BOSS = ScenarioId.special(Special.BOSS);
    private static final List<Deck.Entry> GAME = List.of(new Deck.Entry("game1", 1), new Deck.Entry("game2", 1));
    private static final List<Deck.Entry> SAND = List.of(new Deck.Entry("sand", 1));
    private static final List<Deck.Entry> MOON = List.of(new Deck.Entry("moon", 1));

    @TempDir Path directory;

    // Fake channels and a player that does what MusicDirector does.

    static final class Song {
        final String id;
        final Fade fade = new Fade();
        boolean playing = true;
        Song(String id) { this.id = id; }
        @Override public String toString() { return id + "@" + fade.level(); }
    }

    static final class Player {
        final List<Song> started = new ArrayList<>();
        final FadeMixer<Song> mixer = new FadeMixer<>(s -> s.fade, s -> s.playing, s -> s.playing = false);
        Song current;
        boolean fades = true;
        boolean paused;
        boolean jukebox;
        Resolution followed;

        boolean audible() { return current != null && current.playing && !paused; }

        void start(String id, int outTicks, int inTicks) {
            boolean crossfade = outTicks > 0 && fades && audible() && !jukebox;
            if (crossfade) mixer.handOff(current, outTicks);
            else cutStop();
            current = null;
            if (id == null || jukebox) return;
            var song = new Song(id);
            if (crossfade) song.fade.fadeIn(inTicks);
            started.add(song);
            current = song;
        }

        void cutStop() {
            mixer.cut();
            if (current != null) current.playing = false;
            current = null;
        }

        /** MusicDirector.followScenario. */
        ScenarioTransition follow(Resolution to) {
            var from = followed;
            followed = to;
            var plan = ScenarioTransition.plan(from, to, fades, audible(), audible() ? current.id : null);
            String first = to.silent() ? null : to.entries().getFirst().id();
            switch (plan) {
                case KEEP -> { }
                case CUT -> start(first, 0, 0);
                case CROSSFADE -> start(first, Fade.SCENARIO_OUT_TICKS, Fade.SCENARIO_IN_TICKS);
            }
            return plan;
        }

        void skip(String id) { start(id, Fade.SKIP_OUT_TICKS, Fade.SKIP_IN_TICKS); }

        void jukebox(boolean near) {
            if (near && !jukebox) mixer.cut();
            jukebox = near;
        }

        void tick() { mixer.tick(current, paused || jukebox); }

        List<Song> sounding() { return started.stream().filter(s -> s.playing).toList(); }
    }

    // Scenario helpers

    private static ScenarioConfig config(int priority, boolean interrupt, List<Deck.Entry> day, List<Deck.Entry> night) {
        return new ScenarioConfig(priority, true, interrupt, Frequency.CONSTANT, JukeboxSetting.PAUSE_MUSIC, true, 64, day, night);
    }

    private static Map<ScenarioId, ScenarioConfig> configs() {
        var result = new HashMap<ScenarioId, ScenarioConfig>();
        for (var special : Special.values()) {
            result.put(ScenarioId.special(special), new ScenarioConfig(3, false, false, Frequency.CONSTANT,
                    JukeboxSetting.PAUSE_MUSIC, true, 64, List.of()));
        }
        result.put(PLAINS, config(2, false, GAME, null));
        result.put(RIVER, config(2, false, GAME, null));
        result.put(DESERT, config(2, false, SAND, null));
        return result;
    }

    private static Situation in(ScenarioId biome, boolean night) {
        return new Situation(false, false, false, false, false, biome, Set.of(), 64, true, true, false, false,
                Precipitation.NONE, night);
    }

    private static Situation boss(ScenarioId biome) {
        return new Situation(false, false, true, false, false, biome, Set.of(), 64, true, true, false, false,
                Precipitation.NONE, false);
    }

    /** Resolves against what the player last followed, as CustomPlayback does. */
    private static Resolution resolve(Player player, Situation situation, Map<ScenarioId, ScenarioConfig> values,
                                      Map<ScenarioId, ScenarioId> groups) {
        var from = player.followed;
        return ContextResolver.resolve(situation, values, from == null ? List.of() : from.winners(), groups,
                from != null && from.night());
    }

    private static Resolution resolve(Player player, Situation situation, Map<ScenarioId, ScenarioConfig> values) {
        return resolve(player, situation, values, Map.of());
    }

    private static Player playingIn(ScenarioId biome, Map<ScenarioId, ScenarioConfig> values) {
        var player = new Player();
        player.follow(resolve(player, in(biome, false), values));
        player.start("game1", 0, 0);
        return player;
    }

    // 1. Interrupt is a sudden switch

    @Test void interruptingBiomeCutsAtOnceAndStartsAtFullVolume() {
        var values = configs();
        values.put(DESERT, config(2, true, SAND, null));
        var player = playingIn(PLAINS, values);
        var old = player.current;
        assertEquals(CUT, player.follow(resolve(player, in(DESERT, false), values)));
        assertFalse(old.playing, "the old song stops at once");
        assertTrue(player.mixer.fading().isEmpty(), "no fade-out tail");
        assertEquals("sand", player.current.id, "the new scenario starts right away, no gap");
        assertEquals(1, player.current.fade.level(), "no fade-in");
        assertFalse(player.current.fade.moving());
    }

    @Test void interruptAlsoCutsWhenNothingIsPlayingAndStopsFadingTails() {
        var values = configs();
        values.put(DESERT, config(2, true, SAND, null));
        var player = playingIn(PLAINS, values);
        player.skip("game2");
        var tail = player.mixer.fading().getFirst();
        player.current.playing = false; // silent between songs
        assertEquals(CUT, player.follow(resolve(player, in(DESERT, false), values)));
        assertFalse(tail.playing, "fading tails stop too");
        assertEquals("sand", player.current.id, "a song starts even in the gap between songs");
    }

    @Test void bossInterruptsAndMenuAlwaysDoes() {
        var values = configs();
        values.put(BOSS, config(10, true, SAND, null));
        var player = playingIn(PLAINS, values);
        assertEquals(CUT, player.follow(resolve(player, boss(PLAINS), values)));
        assertEquals(1, player.current.fade.level());
        var menu = new Situation(true, false, false, false, false, PLAINS, Set.of(), 64, true, true, false, false,
                Precipitation.NONE, false);
        assertTrue(resolve(player, menu, values).interrupt());
    }

    @Test void interruptIntoSilenceStopsAndStaysSilent() {
        var values = configs();
        values.put(DESERT, config(2, true, List.of(), null));
        var player = playingIn(PLAINS, values);
        var old = player.current;
        assertEquals(CUT, player.follow(resolve(player, in(DESERT, false), values)));
        assertFalse(old.playing);
        assertNull(player.current);
        assertTrue(player.sounding().isEmpty());
    }

    @Test void interruptWinsEvenWithFadesOn() {
        var values = configs();
        values.put(DESERT, config(2, true, SAND, null));
        var from = ContextResolver.resolve(in(PLAINS, false), values, List.of());
        var to = ContextResolver.resolve(in(DESERT, false), values, from.winners());
        assertEquals(CUT, ScenarioTransition.plan(from, to, true, true, "game1"));
        assertEquals(CUT, ScenarioTransition.plan(from, to, false, true, "game1"));
    }

    // 2. A real overlapping crossfade

    @Test void scenarioChangeCrossfadesWithBothSongsHeardTogether() {
        var values = configs();
        var player = playingIn(PLAINS, values);
        var old = player.current;
        assertEquals(CROSSFADE, player.follow(resolve(player, in(DESERT, false), values)));
        var incoming = player.current;
        assertEquals("sand", incoming.id, "the new song starts at once, not after the old one is gone");
        assertEquals(Fade.START, incoming.fade.level(), 1e-6, "it starts quiet but not silent");
        assertTrue(old.playing && player.mixer.contains(old));
        int overlap = 0;
        for (int tick = 0; tick < Fade.SCENARIO_OUT_TICKS + 5; tick++) {
            player.tick();
            if (old.playing && old.fade.level() > 0 && incoming.fade.level() > 0) overlap++;
        }
        assertTrue(overlap >= Fade.SCENARIO_IN_TICKS, "both songs were audible together for " + overlap + " ticks");
        assertFalse(old.playing, "the old song stops once silent");
        assertTrue(player.mixer.fading().isEmpty());
        assertEquals(1, incoming.fade.level(), 1e-6);
        assertEquals(List.of(incoming), player.sounding());
    }

    @Test void levelsCrossOverSmoothly() {
        var player = new Player();
        player.start("a", 0, 0);
        var a = player.current;
        player.skip("b");
        var b = player.current;
        float lastA = a.fade.level(), lastB = b.fade.level();
        for (int tick = 0; tick < Fade.SKIP_OUT_TICKS - 1; tick++) {
            player.tick();
            assertTrue(a.fade.level() < lastA && b.fade.level() > lastB, "one goes down while the other goes up");
            assertTrue(a.fade.level() > 0 && b.fade.level() > 0, "both audible at tick " + tick);
            lastA = a.fade.level();
            lastB = b.fade.level();
        }
        player.tick();
        assertTrue(a.fade.silent() && !a.playing);
        assertEquals(1, b.fade.level(), 1e-6);
    }

    @Test void manualSkipCrossfadesAndFadesOffCuts() {
        var player = new Player();
        player.start("a", 0, 0);
        var a = player.current;
        player.skip("b");
        assertTrue(a.playing && player.mixer.contains(a), "the skipped song fades out");
        assertEquals(Fade.START, player.current.fade.level(), 1e-6);
        player.fades = false;
        var b = player.current;
        player.skip("c");
        assertFalse(b.playing, "fades off: an instant cut");
        assertFalse(a.playing, "and any tail goes with it");
        assertEquals(1, player.current.fade.level());
    }

    @Test void pausedSongIsCutNotCrossfaded() {
        var player = new Player();
        player.start("a", 0, 0);
        var a = player.current;
        player.paused = true;
        player.skip("b");
        assertFalse(a.playing);
        assertEquals(1, player.current.fade.level());
    }

    @Test void crossfadeIntoSilenceJustFadesOut() {
        var values = configs();
        values.put(DESERT, config(2, false, List.of(), null));
        var player = playingIn(PLAINS, values);
        var old = player.current;
        assertEquals(CROSSFADE, player.follow(resolve(player, in(DESERT, false), values)));
        assertNull(player.current);
        for (int tick = 0; tick < Fade.SCENARIO_OUT_TICKS + 2; tick++) player.tick();
        assertFalse(old.playing);
        assertTrue(player.sounding().isEmpty());
    }

    // 3. Rapid switches mid-crossfade

    @Test void rapidSwitchesCapTheTailsAndEndOnTheLastSong() {
        var player = new Player();
        player.start("s0", 0, 0);
        for (int i = 1; i <= 6; i++) {
            player.skip("s" + i);
            player.tick();
            player.tick();
            assertTrue(player.mixer.fading().size() <= FadeMixer.MAX_FADING, "never more than the cap");
            assertFalse(player.mixer.contains(player.current), "the current song never fades out");
        }
        var survivors = player.mixer.fading().stream().map(s -> s.id).toList();
        assertEquals(List.of("s3", "s4", "s5"), survivors, "the oldest tails were stopped first");
        for (var song : player.started) {
            if (!survivors.contains(song.id) && song != player.current) assertFalse(song.playing, "no leaked song: " + song);
        }
        for (int tick = 0; tick < 60; tick++) player.tick();
        assertEquals(List.of(player.current), player.sounding(), "only the last song is left");
        assertEquals("s6", player.current.id);
        assertEquals(1, player.current.fade.level(), 1e-6);
    }

    @Test void rapidScenarioSwitchesEndDeterministically() {
        var values = configs();
        values.put(TAIGA, config(2, false, MOON, null));
        var player = playingIn(PLAINS, values);
        for (var biome : List.of(DESERT, TAIGA, PLAINS, DESERT, TAIGA)) {
            player.follow(resolve(player, in(biome, false), values));
            player.tick();
            assertTrue(player.mixer.fading().size() <= FadeMixer.MAX_FADING);
        }
        for (int tick = 0; tick < 60; tick++) player.tick();
        assertEquals(1, player.sounding().size());
        assertEquals("moon", player.current.id);
        assertEquals(1, player.current.fade.level(), 1e-6);
    }

    @Test void tailThatEndsByItselfIsForgotten() {
        var player = new Player();
        player.start("a", 0, 0);
        var a = player.current;
        player.skip("b");
        a.playing = false;
        player.tick();
        assertTrue(player.mixer.fading().isEmpty());
    }

    // 4. Same group

    @Test void movingInsideAGroupNeverRestartsOrCrossfades() {
        var values = configs();
        values.put(BIRCH, config(2, true, GAME, null));
        values.put(TAIGA, config(2, true, SAND, null));
        values.put(GROUP, config(2, true, GAME, null));
        var groups = Map.of(BIRCH, GROUP, TAIGA, GROUP);
        var player = new Player();
        assertEquals(CUT, player.follow(resolve(player, in(BIRCH, false), values, groups)));
        var song = player.current;
        assertEquals(KEEP, player.follow(resolve(player, in(TAIGA, false), values, groups)));
        assertSame(song, player.current);
        assertTrue(player.mixer.fading().isEmpty());
        assertEquals(1, song.fade.level());
    }

    // 5. Identical soundtracks

    @Test void sameSongsDoNotCrossfadeButDifferentSongsDo() {
        var values = configs();
        var player = playingIn(PLAINS, values);
        var song = player.current;
        assertEquals(KEEP, player.follow(resolve(player, in(RIVER, false), values)), "Plains -> River share their songs");
        assertSame(song, player.current);
        assertEquals(KEEP, player.follow(resolve(player, in(PLAINS, false), values)));
        assertEquals(CROSSFADE, player.follow(resolve(player, in(DESERT, false), values)), "Desert has its own songs");
    }

    @Test void sameSongsButThePlayingOneIsNotAmongThemCrossfades() {
        var values = configs();
        var from = ContextResolver.resolve(in(PLAINS, false), values, List.of());
        var to = ContextResolver.resolve(in(RIVER, false), values, from.winners());
        assertEquals(KEEP, ScenarioTransition.plan(from, to, true, true, "game2"));
        assertEquals(CROSSFADE, ScenarioTransition.plan(from, to, true, true, "picked-by-hand"));
        assertEquals(KEEP, ScenarioTransition.plan(from, to, true, false, null), "nothing audible: nothing to fade");
    }

    // 6. Day and night

    @Test void duskCrossfadesWithFadesOn() {
        var values = configs();
        values.put(PLAINS, config(2, false, GAME, MOON));
        var player = playingIn(PLAINS, values);
        var old = player.current;
        var night = resolve(player, in(PLAINS, true), values);
        assertFalse(night.interrupt());
        assertEquals(CROSSFADE, player.follow(night));
        assertTrue(player.mixer.contains(old));
        assertEquals("moon", player.current.id);
    }

    @Test void duskCutsWithInterruptOn() {
        var values = configs();
        values.put(PLAINS, config(2, true, GAME, MOON));
        var player = playingIn(PLAINS, values);
        var old = player.current;
        var night = resolve(player, in(PLAINS, true), values);
        assertTrue(night.interrupt(), "day -> night on a winner with a night list interrupts");
        assertEquals(CUT, player.follow(night));
        assertFalse(old.playing);
        assertEquals("moon", player.current.id);
        assertEquals(1, player.current.fade.level());
        var day = resolve(player, in(PLAINS, false), values);
        assertTrue(day.interrupt(), "and back at dawn");
        assertEquals(CUT, player.follow(day));
    }

    @Test void duskWaitsForTheSongWithFadesAndInterruptOff() {
        var values = configs();
        values.put(PLAINS, config(2, false, GAME, MOON));
        var player = playingIn(PLAINS, values);
        player.fades = false;
        var song = player.current;
        assertEquals(KEEP, player.follow(resolve(player, in(PLAINS, true), values)));
        assertSame(song, player.current);
        assertTrue(song.playing);
        assertTrue(player.followed.night(), "the next song comes from the night list");
    }

    @Test void noNightListMeansNothingHappensAtDusk() {
        var values = configs();
        values.put(PLAINS, config(2, true, GAME, null));
        var player = playingIn(PLAINS, values);
        var song = player.current;
        var night = resolve(player, in(PLAINS, true), values);
        assertFalse(night.interrupt());
        assertEquals(KEEP, player.follow(night));
        assertSame(song, player.current);
    }

    @Test void pendingInterruptSurvivesAPause() {
        var values = configs();
        values.put(DESERT, config(2, true, SAND, null));
        var player = playingIn(PLAINS, values);
        var followed = player.followed;
        // Paused: MusicDirector does not follow the scenario, so the interrupt waits.
        for (int tick = 0; tick < 3; tick++) assertTrue(resolve(player, in(DESERT, false), values).interrupt());
        assertSame(followed, player.followed);
        assertEquals(CUT, player.follow(resolve(player, in(DESERT, false), values)));
        assertFalse(resolve(player, in(DESERT, false), values).interrupt(), "followed: no more interrupt");
    }

    // 7. Jukebox

    @Test void jukeboxCutsTailsAndHoldsTheFadeIn() {
        var player = new Player();
        player.start("a", 0, 0);
        var a = player.current;
        player.skip("b");
        var b = player.current;
        player.tick();
        float level = b.fade.level();
        player.jukebox(true);
        assertFalse(a.playing, "no tail plays over a jukebox");
        for (int tick = 0; tick < 10; tick++) player.tick();
        assertEquals(level, b.fade.level(), "the fade-in waits while the jukebox holds");
        player.skip("c");
        assertNull(player.current, "nothing starts over a jukebox");
        assertFalse(b.playing);
        player.jukebox(false);
        player.start("d", 0, 0);
        assertEquals(1, player.current.fade.level());
    }

    @Test void jukeboxReleaseLetsTheFadeInFinish() {
        var player = new Player();
        player.start("a", 0, 0);
        player.skip("b");
        var b = player.current;
        player.jukebox(true);
        player.tick();
        player.jukebox(false);
        for (int tick = 0; tick < Fade.SKIP_IN_TICKS; tick++) player.tick();
        assertEquals(1, b.fade.level(), 1e-6);
    }

    // 8. Old settings files

    @Test void oldFileKeepsInterruptAndFadesDefaultOn() throws Exception {
        var file = directory.resolve("whostoppedthemusic.json");
        String old = """
                {"configVersion":2,"firstRunDone":true,"mode":"CUSTOM",
                 "custom":{"scenarios":{"biome/minecraft/plains":{"interrupt":true},
                   "biome/minecraft/desert":{"interrupt":false,"songs":[{"id":"sand","weight":2}]}}}}
                """;
        Files.writeString(file, old);
        var settings = Settings.load(file);
        assertEquals(old, Files.readString(file), "loading never rewrites the file");
        assertTrue(settings.fades());
        var defaults = config(2, false, GAME, null);
        assertTrue(settings.scenario(PLAINS, defaults).interrupt());
        assertEquals(GAME, settings.scenario(PLAINS, defaults).songs());
        assertFalse(settings.scenario(DESERT, config(2, true, GAME, null)).interrupt());
        assertEquals(List.of(new Deck.Entry("sand", 2)), settings.scenario(DESERT, defaults).songs());
    }
}
