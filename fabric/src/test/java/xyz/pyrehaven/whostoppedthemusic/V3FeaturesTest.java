package xyz.pyrehaven.whostoppedthemusic;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import xyz.pyrehaven.whostoppedthemusic.music.Deck;
import xyz.pyrehaven.whostoppedthemusic.music.Fade;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ContextResolver;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Resolution;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioConfig;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioConfig.Frequency;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioId;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Situation;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Situation.Precipitation;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Special;

/** 3.0.0: night lists, biome groups, smooth fades and settings compatibility. */
final class V3FeaturesTest {
    private static final ScenarioId FOREST = ScenarioId.biome("minecraft:forest");
    private static final ScenarioId BIRCH = ScenarioId.biome("minecraft:birch_forest");
    private static final ScenarioId TAIGA = ScenarioId.biome("minecraft:taiga");
    private static final ScenarioId GROUP = ScenarioId.group("g1");
    private static final Deck.Entry DAY = new Deck.Entry("day", 1);
    private static final Deck.Entry MOON = new Deck.Entry("moon", 1);

    @TempDir Path directory;

    private static ScenarioConfig config(int priority, boolean interrupt, List<Deck.Entry> day, List<Deck.Entry> night) {
        return new ScenarioConfig(priority, true, interrupt, Frequency.CONSTANT, JukeboxSetting.PAUSE_MUSIC, true, 64, day, night);
    }

    private static Map<ScenarioId, ScenarioConfig> configs() {
        var result = new HashMap<ScenarioId, ScenarioConfig>();
        for (var special : Special.values()) {
            result.put(ScenarioId.special(special), new ScenarioConfig(3, false, false, Frequency.CONSTANT,
                    JukeboxSetting.PAUSE_MUSIC, true, 64, List.of()));
        }
        return result;
    }

    private static Situation in(ScenarioId biome, boolean night) {
        return new Situation(false, false, false, false, false, biome, Set.of(), 64, true, true, false, false,
                Precipitation.NONE, night);
    }

    // Night vs day list selection

    @Test void nightListPlaysAtNightAndDayListByDay() {
        var values = configs();
        values.put(FOREST, config(2, false, List.of(DAY), List.of(MOON)));
        var day = ContextResolver.resolve(in(FOREST, false), values, Set.of());
        var night = ContextResolver.resolve(in(FOREST, true), values, Set.of());
        assertEquals(List.of(DAY), day.entries());
        assertEquals(List.of(MOON), night.entries());
        assertFalse(day.night());
        assertTrue(night.night());
        assertNotEquals(day.key(), night.key(), "night gets its own deck");
        assertFalse(ContextResolver.resolve(in(FOREST, true), values, day.winners()).interrupt(),
                "dusk never cuts the playing song: the night list starts with the next song");
    }

    @Test void withoutNightListTheDayListPlaysAtNightUnchanged() {
        var values = configs();
        values.put(FOREST, config(2, false, List.of(DAY), null));
        var day = ContextResolver.resolve(in(FOREST, false), values, Set.of());
        var night = ContextResolver.resolve(in(FOREST, true), values, Set.of());
        assertEquals(day, night, "no night list: same songs, same key, same deck as before 3.0");
        assertEquals("biome/minecraft/forest", night.key());
    }

    @Test void emptyNightListMeansSilentNights() {
        var values = configs();
        values.put(FOREST, config(2, false, List.of(DAY), List.of()));
        assertTrue(ContextResolver.resolve(in(FOREST, true), values, Set.of()).silent());
        assertFalse(ContextResolver.resolve(in(FOREST, false), values, Set.of()).silent());
    }

    @Test void configHelpersEditTheChosenHalfOfTheDay() {
        var config = config(2, false, List.of(DAY), null);
        assertFalse(config.hasNightSongs());
        assertEquals(List.of(DAY), config.songs(true));
        var withNight = config.withSongs(true, List.of(MOON));
        assertEquals(List.of(MOON), withNight.songs(true));
        assertEquals(List.of(DAY), withNight.songs(false));
        assertEquals(withNight.nightSongs(), withNight.withPriority(5).nightSongs(), "other edits keep the night list");
        assertFalse(withNight.withNightSongs(null).hasNightSongs());
        assertThrows(IllegalArgumentException.class, () -> config.withNightSongs(List.of(MOON, MOON)));
    }

    // Groups

    @Test void groupedBiomesResolveToTheGroupAndMovingInsideItNeverInterrupts() {
        var values = configs();
        values.put(BIRCH, config(2, true, List.of(new Deck.Entry("birch", 1)), null));
        values.put(TAIGA, config(2, true, List.of(new Deck.Entry("taiga", 1)), null));
        values.put(GROUP, config(2, true, List.of(new Deck.Entry("woods", 1)), null));
        var groups = Map.of(BIRCH, GROUP, TAIGA, GROUP);
        var first = ContextResolver.resolve(in(BIRCH, false), values, Set.of(), groups);
        assertEquals(List.of(GROUP), first.winners());
        assertEquals(List.of(new Deck.Entry("woods", 1)), first.entries(), "the group's config is used, not the biome's");
        assertTrue(first.interrupt(), "entering the group can interrupt (Interrupt is on)");
        var moved = ContextResolver.resolve(in(TAIGA, false), values, first.winners(), groups);
        assertEquals(first.key(), moved.key(), "same group: same key, same deck, same Music");
        assertFalse(moved.interrupt(), "same group: the playing song continues");
        values.put(FOREST, config(2, true, List.of(new Deck.Entry("forest", 1)), null));
        var left = ContextResolver.resolve(in(FOREST, false), values, moved.winners(), groups);
        assertEquals(List.of(FOREST), left.winners());
        assertTrue(left.interrupt(), "leaving for an interrupting biome still interrupts");
    }

    @Test void groupNightListWorksLikeABiomes() {
        var values = configs();
        values.put(GROUP, config(2, false, List.of(DAY), List.of(MOON)));
        var night = ContextResolver.resolve(in(TAIGA, true), values, Set.of(), Map.of(TAIGA, GROUP));
        assertEquals(List.of(MOON), night.entries());
        assertEquals("group/g1@night", night.key());
    }

    @Test void groupIdsParseAndPrint() {
        assertEquals(GROUP, ScenarioId.parse("group/g1"));
        assertEquals("group/g1", GROUP.toString());
        assertThrows(IllegalArgumentException.class, () -> ScenarioId.group("Bad Name"));
        assertFalse(ScenarioId.special(Special.RAIN).hasDayCycle());
        assertTrue(GROUP.hasDayCycle() && FOREST.hasDayCycle());
        assertThrows(IllegalArgumentException.class, () -> new Situation(false, false, false, false, false, GROUP,
                Set.of(), 64, true, true, false, false, Precipitation.NONE), "the camera is in a biome, never a group");
    }

    @Test void settingsGroupMembershipCreateRenameMoveDelete() throws Exception {
        var file = directory.resolve("whostoppedthemusic.json");
        var settings = Settings.load(file);
        var woods = settings.createGroup("  Woods  ", List.of(BIRCH, TAIGA));
        assertEquals("g1", woods.id());
        assertEquals("Woods", woods.name());
        assertEquals(List.of("minecraft:birch_forest", "minecraft:taiga"), woods.biomes());
        assertEquals(Map.of(BIRCH, GROUP, TAIGA, GROUP), settings.groupMap());
        var cold = settings.createGroup("", List.of(TAIGA));
        assertEquals("Group 2", cold.name(), "blank names get a numbered name");
        assertEquals("g1", settings.groupOf(BIRCH).orElseThrow().id());
        assertEquals("g2", settings.groupOf(TAIGA).orElseThrow().id(), "a biome moves: it is in one group only");
        settings.renameGroup("g2", "Cold");
        settings.setGroup(FOREST, "g1");
        settings.setGroup(BIRCH, null);
        assertTrue(settings.groupOf(BIRCH).isEmpty());
        var defaults = config(2, false, List.of(DAY), null);
        settings.setScenario(GROUP, defaults.withSongs(List.of(MOON)), defaults);

        var loaded = Settings.load(file);
        assertEquals(List.of("g1", "g2"), loaded.groups().stream().map(Settings.Group::id).toList());
        assertEquals("Cold", loaded.group("g2").orElseThrow().name());
        assertEquals(List.of("minecraft:forest"), loaded.group("g1").orElseThrow().biomes());
        assertEquals(List.of(MOON), loaded.scenario(GROUP, defaults).songs());
        var json = JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonObject("custom");
        assertFalse(json.getAsJsonObject("scenarios").has("group/g1"), "group music is stored with the group");
        assertTrue(json.getAsJsonObject("groups").getAsJsonObject("g1").has("music"));

        loaded.deleteGroup("g1");
        var after = Settings.load(file);
        assertTrue(after.group("g1").isEmpty());
        assertTrue(after.groupOf(FOREST).isEmpty(), "deleting a group frees its biomes");
        assertEquals(defaults, after.scenario(GROUP, defaults), "deleting a group deletes its music");
        assertEquals("g1", after.createGroup("Again", List.of()).id(), "ids are reused once free");
    }

    // Settings compatibility

    @Test void oldFileLoadsWithNewDefaultsAndUntouchedScenarios() throws Exception {
        var file = directory.resolve("whostoppedthemusic.json");
        String old = """
                {"configVersion":2,"firstRunDone":true,"mode":"CUSTOM","jukebox":"PLAY_OVER",
                 "basic":{"shuffle":false,"unticked":["a"]},
                 "custom":{"defaults":{"frequency":"FREQUENT","jukebox":"PLAY_OVER"},
                   "knownBiomes":{"minecraft:forest":"overworld"},
                   "scenarios":{"biome/minecraft/forest":{"priority":4,"songs":[{"id":"day","weight":3}]}}}}
                """;
        Files.writeString(file, old);
        var settings = Settings.load(file);
        assertEquals(old, Files.readString(file), "loading never rewrites the file");
        assertTrue(settings.fades(), "smooth fades default on");
        assertTrue(settings.groups().isEmpty(), "no groups");
        var defaults = config(2, false, List.of(), null);
        var forest = settings.scenario(FOREST, defaults);
        assertEquals(4, forest.priority());
        assertEquals(List.of(new Deck.Entry("day", 3)), forest.songs());
        assertFalse(forest.hasNightSongs(), "no night lists");
        assertEquals(Frequency.FREQUENT, forest.frequency());
        assertEquals(Mode.CUSTOM, settings.mode());
        assertFalse(settings.shuffle());
    }

    @Test void newFieldsRoundTrip() throws Exception {
        var file = directory.resolve("whostoppedthemusic.json");
        var settings = Settings.load(file);
        var defaults = config(2, false, List.of(DAY), null);
        settings.setScenario(FOREST, defaults.withNightSongs(List.of(MOON)), defaults);
        settings.setScenario(TAIGA, defaults.withNightSongs(List.of()), defaults);
        settings.setFades(false);
        var loaded = Settings.load(file);
        assertFalse(loaded.fades());
        assertEquals(List.of(MOON), loaded.scenario(FOREST, defaults).nightSongs());
        assertEquals(List.of(), loaded.scenario(TAIGA, defaults).nightSongs(), "silent nights survive a reload");
        assertTrue(loaded.songsEdited(FOREST, defaults), "a night list counts as edited songs");
        loaded.setScenario(FOREST, loaded.scenario(FOREST, defaults).withNightSongs(null), defaults);
        assertFalse(Settings.load(file).scenario(FOREST, defaults).hasNightSongs(), "clearing night falls back to day");
        assertFalse(Settings.load(file).songsEdited(FOREST, defaults));
        loaded.setFades(true);
        assertTrue(Settings.load(file).fades());
    }

    @Test void badGroupsAndNightListsAreSkippedWithoutLosingTheRest() throws Exception {
        var file = directory.resolve("whostoppedthemusic.json");
        Files.writeString(file, """
                {"firstRunDone":true,"mode":"BASIC","fades":false,
                 "custom":{"groups":{"g1":{"name":"Good","biomes":["minecraft:taiga","minecraft:taiga"]},
                                     "Bad Id":{"name":"x"},
                                     "g2":{"name":"Thief","biomes":["minecraft:taiga","minecraft:plains"]},
                                     "g3":{"name":"Broken","biomes":[1]},
                                     "g4":{"name":"Bad music","music":{"nightSongs":[{"id":"a","weight":1},{"id":"a","weight":2}]}}},
                   "scenarios":{"biome/minecraft/forest":{"nightSongs":[{"id":"moon","weight":500}]}}}}
                """);
        var settings = Settings.load(file);
        assertEquals(Mode.BASIC, settings.mode());
        assertFalse(settings.fades());
        assertEquals(List.of("g1", "g2"), settings.groups().stream().map(Settings.Group::id).toList());
        assertEquals(List.of("minecraft:taiga"), settings.group("g1").orElseThrow().biomes());
        assertEquals(List.of("minecraft:plains"), settings.group("g2").orElseThrow().biomes(), "a biome stays in its first group");
        var defaults = config(2, false, List.of(DAY), null);
        assertEquals(List.of(new Deck.Entry("moon", 100)), settings.scenario(FOREST, defaults).nightSongs(), "night weights clamp");
        Files.writeString(file, "{\"firstRunDone\":true,\"custom\":{\"groups\":[]}}");
        assertTrue(Settings.load(file).firstRunDone(), "a malformed groups value doesn't make the file broken");
    }

    // Fades

    @Test void fadesDefaultOnAndToggle() throws Exception {
        var file = directory.resolve("whostoppedthemusic.json");
        var settings = Settings.load(file);
        assertTrue(settings.fades());
        settings.setFades(false);
        assertFalse(Settings.load(file).fades());
        assertTrue(Files.readString(file).contains("\"fades\": false"));
    }

    @Test void fadeRampsOutToSilenceAndInFromAQuietStart() {
        var fade = new Fade();
        assertEquals(1, fade.level());
        assertFalse(fade.moving());
        fade.fadeOut(4);
        assertTrue(fade.out() && fade.moving());
        for (int i = 0; i < 3; i++) assertTrue(fade.tick());
        assertEquals(0.25f, fade.level(), 1e-6);
        fade.tick();
        assertTrue(fade.silent());
        assertFalse(fade.moving());
        assertFalse(fade.tick(), "a finished fade stays put");
        fade.fadeIn(Fade.SKIP_IN_TICKS);
        assertTrue(fade.level() > 0, "a fade-in never starts at zero");
        assertFalse(fade.out());
        for (int i = 0; i < Fade.SKIP_IN_TICKS; i++) fade.tick();
        assertEquals(1, fade.level(), 1e-6);
        assertFalse(fade.moving());
        fade.fadeOut(0);
        fade.tick();
        assertTrue(fade.silent(), "zero-length fades finish in one tick");
        fade.reset();
        assertEquals(1, fade.level());
    }

    @Test void resolutionWithoutNightKeepsItsOldKey() {
        var r = new Resolution(List.of(FOREST), List.of(DAY), false, Frequency.CONSTANT, JukeboxSetting.PAUSE_MUSIC);
        assertFalse(r.night());
        assertEquals("biome/minecraft/forest", r.key());
    }
}
