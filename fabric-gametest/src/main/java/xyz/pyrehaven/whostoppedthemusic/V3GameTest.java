package xyz.pyrehaven.whostoppedthemusic;

import static xyz.pyrehaven.whostoppedthemusic.CustomUiSupport.click;
import static xyz.pyrehaven.whostoppedthemusic.CustomUiSupport.config;
import static xyz.pyrehaven.whostoppedthemusic.CustomUiSupport.fit;
import static xyz.pyrehaven.whostoppedthemusic.CustomUiSupport.press;
import static xyz.pyrehaven.whostoppedthemusic.CustomUiSupport.rowButtons;
import static xyz.pyrehaven.whostoppedthemusic.CustomUiSupport.search;
import static xyz.pyrehaven.whostoppedthemusic.GameTestSupport.channelState;
import static xyz.pyrehaven.whostoppedthemusic.GameTestSupport.channelStopped;
import static xyz.pyrehaven.whostoppedthemusic.GameTestSupport.check;

import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import org.slf4j.LoggerFactory;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import xyz.pyrehaven.whostoppedthemusic.music.Deck;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.music.TrackSoundInstance;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioId;
import xyz.pyrehaven.whostoppedthemusic.music.custom.SituationReader;
import xyz.pyrehaven.whostoppedthemusic.ui.MusicScreen;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.GroupBiomesScreen;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.ScenarioScreen;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.Toggle;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.TabButton;

/** 3.0.0: mode tabs, biome groups, Day | Night lists and smooth fades, in the real client. */
final class V3GameTest {
    private static final ScenarioId FOREST = ScenarioId.biome("minecraft:forest");
    private static final ScenarioId BIRCH = ScenarioId.biome("minecraft:birch_forest");
    private static final ScenarioId TAIGA = ScenarioId.biome("minecraft:taiga");
    private static final String PIGSTEP = "minecraft:records/pigstep";

    static void run(ClientGameTestContext context) {
        context.getInput().resizeWindow(960, 720);
        context.runOnClient(client -> {
            client.options.guiScale().set(2);
            WhoStoppedTheMusic.settings().setMode(Mode.CUSTOM);
            WhoStoppedTheMusic.settings().groups().forEach(g -> WhoStoppedTheMusic.settings().deleteGroup(g.id()));
            MusicDirector.get(client).syncMode();
        });
        context.setScreen(() -> new MusicScreen(null, WhoStoppedTheMusic.settings()));
        context.waitTicks(3);
        tabs(context);
        groups(context);
        nightTabs(context);
        fadesSwitch(context);
        inWorld(context);
        LoggerFactory.getLogger("whostoppedthemusic-test").info("V3 PASS: mode tabs select directly, New group/rename/biome picker/My groups/in-group rows, Day|Night tabs with drag, fallback and click-again Clear night, Smooth fades switch, same-group walk keeps the song, dark-outside night list with a sudden switch, overlapping crossfade on Next and instant cut with fades off, biome crossfade and biome interrupt");
    }

    private static Stream<AbstractWidget> widgets(Minecraft client) {
        var screen = Compat.screen(client);
        var direct = screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast);
        var rows = screen.children().stream().filter(ContainerObjectSelectionList.class::isInstance)
                .map(c -> (ContainerObjectSelectionList<?>) c).flatMap(list -> list.children().stream())
                .flatMap(row -> row.children().stream()).filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast);
        return Stream.concat(direct, rows);
    }

    private static AbstractWidget widget(Minecraft client, String prefix) {
        return widgets(client).filter(w -> w.getMessage().getString().startsWith(prefix)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing control: " + prefix + " in " + widgets(client).map(w -> w.getMessage().getString()).toList()));
    }

    private static void tabs(ClientGameTestContext context) {
        context.runOnClient(client -> {
            var tabs = Compat.screen(client).children().stream().filter(TabButton.class::isInstance).map(TabButton.class::cast).toList();
            check(tabs.size() == 3, "three mode tabs");
            check(tabs.stream().map(t -> t.getMessage().getString()).toList().equals(List.of("Vanilla", "Basic", "Custom")), "tabs in mode order");
            check(tabs.stream().filter(TabButton::selected).map(t -> t.getMessage().getString()).toList().equals(List.of("Custom")), "Custom tab selected");
            for (int i = 1; i < tabs.size(); i++) check(tabs.get(i - 1).getRight() == tabs.get(i).getX(), "tabs touch: one segmented control");
        });
        context.clickScreenButton("whostoppedthemusic.mode.vanilla");
        context.runOnClient(client -> check(WhoStoppedTheMusic.settings().mode() == Mode.VANILLA, "Vanilla tab selects Vanilla directly"));
        context.clickScreenButton("whostoppedthemusic.mode.vanilla");
        context.runOnClient(client -> check(WhoStoppedTheMusic.settings().mode() == Mode.VANILLA, "clicking the selected tab keeps the mode"));
        context.clickScreenButton("whostoppedthemusic.mode.custom");
        context.runOnClient(client -> check(WhoStoppedTheMusic.settings().mode() == Mode.CUSTOM, "Custom tab selects Custom directly"));
    }

    private static void groups(ClientGameTestContext context) {
        context.runOnClient(client -> check(rowButtons(client).stream().noneMatch(b -> b.getMessage().getString().contains("My groups")),
                "no My groups section until there is a group"));
        press(context, "New biome group", 0);
        context.waitForScreen(ScenarioScreen.class);
        context.runOnClient(client -> {
            var groups = WhoStoppedTheMusic.settings().groups();
            check(groups.size() == 1 && groups.getFirst().name().equals("Group 1"), "New group makes Group 1 and opens it");
            check(field(Compat.screen(client), "scenario").equals(groups.getFirst().scenario()), "the group editor is open");
            var name = Compat.screen(client).children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
            name.setValue("Woods");
        });
        context.waitTicks(2);
        context.runOnClient(client -> check(WhoStoppedTheMusic.settings().group("g1").orElseThrow().name().equals("Woods"), "rename in place"));
        fit(context);
        context.takeScreenshot("group-editor");
        press(context, "Biomes (0)", 0);
        context.waitForScreen(GroupBiomesScreen.class);
        for (var biome : List.of("Birch Forest", "Taiga")) {
            search(context, biome.toLowerCase());
            context.runOnClient(client -> click(client, widget(client, biome), 0));
            context.waitTicks(2);
        }
        search(context, "");
        context.runOnClient(client -> check(WhoStoppedTheMusic.settings().group("g1").orElseThrow().biomes()
                .equals(List.of(BIRCH.id(), TAIGA.id())), "picker adds biomes"));
        context.waitTicks(2);
        fit(context);
        context.takeScreenshot("group-biomes-picker");
        context.clickScreenButton("gui.done");
        context.waitForScreen(ScenarioScreen.class);
        context.runOnClient(client -> check(widget(client, "Biomes (2)") != null, "editor shows the member count"));
        context.runOnClient(client -> Compat.screen(client).onClose());
        context.waitForScreen(MusicScreen.class);
        context.waitTicks(3);
        context.runOnClient(client -> {
            var labels = rowButtons(client).stream().map(b -> b.getMessage().getString()).toList();
            check(labels.getFirst().equals("▼ My groups"), "My groups section first: " + labels);
            check(labels.get(1).startsWith("Woods") && labels.get(1).contains("2 biomes"), "group row with its biome count: " + labels);
        });
        context.takeScreenshot("custom-my-groups");
        search(context, "birch");
        context.runOnClient(client -> check(rowButtons(client).stream().anyMatch(b -> b.getMessage().getString().startsWith("Birch Forest")
                && b.getMessage().getString().contains("in group Woods")), "a grouped biome says which group it's in"));
        context.takeScreenshot("custom-in-group");
        context.runOnClient(client -> click(client, rowButtons(client).stream()
                .filter(b -> b.getMessage().getString().startsWith("Birch Forest")).findFirst().orElseThrow(), 0));
        context.waitForScreen(ScenarioScreen.class);
        context.runOnClient(client -> check(field(Compat.screen(client), "scenario").equals(ScenarioId.group("g1")),
                "a grouped biome opens its group: that's the music that plays there"));
        context.runOnClient(client -> Compat.screen(client).onClose());
        context.waitForScreen(MusicScreen.class);
        search(context, "forest");
        context.runOnClient(client -> click(client, rowButtons(client).stream()
                .filter(b -> b.getMessage().getString().startsWith("Forest")).findFirst().orElseThrow(), 0));
        context.waitForScreen(ScenarioScreen.class);
    }

    /** In the Forest editor: Day | Night, a real drag into the night list, fallback text, Clear night. */
    private static void nightTabs(ClientGameTestContext context) {
        context.runOnClient(client -> {
            check(widget(client, "Day") instanceof TabButton day && day.selected(), "Day tab selected first");
            check(widget(client, "Night") instanceof TabButton, "Night tab present for a biome");
            check(!config(client, FOREST).hasNightSongs(), "no night list yet");
        });
        press(context, "Night", 0);
        context.runOnClient(client -> check(((TabButton) widget(client, "Night")).selected(), "Night tab selects the night list"));
        context.waitTicks(2);
        context.takeScreenshot("editor-night-fallback");
        ScenarioEditorGameTest.drag(context, "Sweden", true);
        context.runOnClient(client -> {
            var c = config(client, FOREST);
            check(c.hasNightSongs() && c.nightSongs().size() == 1, "dropping on Night starts a night list");
            var d = MusicDirector.get(client).customPlayback().defaults(FOREST).config();
            check(c.songs().equals(d.songs()), "the day list is untouched");
        });
        context.waitTicks(2);
        fit(context);
        context.takeScreenshot("editor-night-list");
        press(context, "Clear the night list", 0);
        context.runOnClient(client -> check(config(client, FOREST).hasNightSongs(), "first click only arms Clear night"));
        press(context, "Click again", 0);
        context.runOnClient(client -> check(!config(client, FOREST).hasNightSongs(), "Clear night falls back to the day list"));
        context.getInput().resizeWindow(320, 240);
        context.runOnClient(client -> client.options.guiScale().set(1));
        context.waitTicks(4);
        fit(context);
        context.takeScreenshot("editor-night-small");
        context.getInput().resizeWindow(960, 720);
        context.runOnClient(client -> client.options.guiScale().set(2));
        context.runOnClient(client -> Compat.screen(client).onClose());
        context.waitForScreen(MusicScreen.class);
    }

    private static void fadesSwitch(ClientGameTestContext context) {
        context.runOnClient(client -> check(WhoStoppedTheMusic.settings().fades(), "smooth fades on by default"));
        context.runOnClient(client -> {
            var toggle = widget(client, "Smooth fades");
            check(toggle instanceof Toggle && toggle.getMessage().getString().equals("Smooth fades: ON"), "switch shows its state: " + toggle.getMessage().getString());
            click(client, toggle, 0);
            check(!WhoStoppedTheMusic.settings().fades(), "switch turns fades off");
            check(!Settings.load(CustomUiSupport.configFile()).fades(), "saved");
            click(client, toggle, 0);
            check(WhoStoppedTheMusic.settings().fades(), "and on again");
        });
        context.takeScreenshot("custom-fades-switch");
        context.runOnClient(client -> Compat.setScreen(client, null));
    }

    private static void inWorld(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            context.waitForScreen(null);
            var server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("weather clear");
            server.runCommand("time set noon");
            server.runCommand("fill -40 99 -8 40 99 8 stone");
            server.runCommand("fillbiome -40 96 -8 -1 120 8 minecraft:birch_forest");
            server.runCommand("fillbiome 0 96 -8 40 120 8 minecraft:taiga");
            server.runCommand("tp @a -20 100 0");
            context.runOnClient(client -> {
                client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.7);
                client.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.7);
                var settings = WhoStoppedTheMusic.settings();
                var group = ScenarioId.group("g1");
                var d = MusicDirector.get(client).customPlayback().defaults(group).config();
                // Interrupt on: only a real change of scenario may restart the song.
                settings.setScenario(group, d.withInterrupt(true).withSongs(List.of(new Deck.Entry(PIGSTEP, 1),
                        new Deck.Entry("minecraft:music/game/sweden", 1))), d);
            });
            context.waitFor(client -> SituationReader.read(client).biome().equals(BIRCH));
            context.waitFor(client -> MusicDirector.get(client).customPlayback().resolution() != null
                    && MusicDirector.get(client).customPlayback().resolution().winners().equals(List.of(ScenarioId.group("g1"))));
            context.runOnClient(client -> MusicDirector.get(client).next());
            context.waitFor(client -> channelState(client, MusicDirector.get(client).current(), true).join());
            SoundInstance playing = context.computeOnClient(client -> MusicDirector.get(client).current());
            String key = context.computeOnClient(client -> MusicDirector.get(client).customPlayback().resolution().key());
            server.runCommand("tp @a 20 100 0");
            context.waitFor(client -> SituationReader.read(client).biome().equals(TAIGA));
            context.waitTicks(20);
            context.runOnClient(client -> {
                var director = MusicDirector.get(client);
                check(director.customPlayback().resolution().key().equals(key), "same group in Taiga: same scenario key");
                check(director.current() == playing, "walking Birch Forest -> Taiga keeps the very same song");
                check(director.fading().isEmpty(), "nothing faded out");
            });
            context.waitFor(client -> channelState(client, playing, true).join());

            // Night: Minecraft's own dark-outside test picks the night list.
            context.runOnClient(client -> {
                var settings = WhoStoppedTheMusic.settings();
                var group = ScenarioId.group("g1");
                var d = MusicDirector.get(client).customPlayback().defaults(group).config();
                var c = settings.scenario(group, d);
                settings.setScenario(group, c.withNightSongs(List.of(new Deck.Entry(PIGSTEP, 1))), d);
            });
            context.runOnClient(client -> check(!SituationReader.read(client).night(), "noon is day"));
            server.runCommand("time set midnight");
            context.waitFor(client -> SituationReader.read(client).night());
            context.waitFor(client -> MusicDirector.get(client).customPlayback().resolution().night());
            context.runOnClient(client -> {
                var resolution = MusicDirector.get(client).customPlayback().resolution();
                check(resolution.key().equals("group/g1@night"), "night key: " + resolution.key());
                check(resolution.entries().stream().map(Deck.Entry::id).toList().equals(List.of(PIGSTEP)), "night list plays at night");
                var director = MusicDirector.get(client);
                // Interrupt is on: dusk is a sudden switch to the night list, no fade either way.
                check(director.current() != playing && director.current() instanceof TrackSoundInstance night
                        && night.track().id().equals(PIGSTEP) && night.fade().level() == 1, "dusk with Interrupt on switches at once");
                check(director.fading().isEmpty(), "a sudden switch leaves no fading tail");
            });
            context.waitFor(client -> channelStopped(client, playing));
            server.runCommand("time set noon");
            context.waitFor(client -> !MusicDirector.get(client).customPlayback().resolution().night());
            context.waitFor(client -> channelState(client, MusicDirector.get(client).current(), true).join());
            SoundInstance day = context.computeOnClient(client -> MusicDirector.get(client).current());

            // Fades on: Next lets the old song fade out while the new one starts.
            context.runOnClient(client -> MusicDirector.get(client).next());
            context.runOnClient(client -> {
                var director = MusicDirector.get(client);
                check(director.fading().contains(day), "Next fades the old song out");
                check(director.current() != day && director.current() instanceof TrackSoundInstance, "a new song started");
            });
            context.waitFor(client -> channelState(client, MusicDirector.get(client).current(), true).join()
                    && channelState(client, day, true).join());
            context.runOnClient(client -> check(((TrackSoundInstance) MusicDirector.get(client).current()).fade().level() < 1
                    && ((TrackSoundInstance) day).fade().level() > 0, "both songs play together during the crossfade"));
            context.waitFor(client -> MusicDirector.get(client).fading().isEmpty());
            context.waitFor(client -> channelStopped(client, day));
            context.waitFor(client -> channelState(client, MusicDirector.get(client).current(), true).join());
            context.runOnClient(client -> {
                var current = (TrackSoundInstance) MusicDirector.get(client).current();
                check(current.fade().level() > 0, "the new song is audible");
            });
            context.waitFor(client -> !((TrackSoundInstance) MusicDirector.get(client).current()).fade().moving());

            // Fades off: the old behaviour, an instant cut.
            context.runOnClient(client -> WhoStoppedTheMusic.settings().setFades(false));
            SoundInstance second = context.computeOnClient(client -> MusicDirector.get(client).current());
            context.runOnClient(client -> {
                MusicDirector.get(client).next();
                check(MusicDirector.get(client).fading().isEmpty(), "fades off: nothing fades");
            });
            context.waitFor(client -> channelStopped(client, second));
            context.runOnClient(client -> {
                check(((TrackSoundInstance) MusicDirector.get(client).current()).fade().level() == 1, "fades off: new song at full volume");
                WhoStoppedTheMusic.settings().setFades(true);
                WhoStoppedTheMusic.settings().deleteGroup("g1");
            });
            biomeSwitches(context, server);
        }
    }

    /** Ungrouped biomes: a crossfade into other music, a sudden switch into an interrupting biome. */
    private static void biomeSwitches(ClientGameTestContext context,
                                      net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
        context.runOnClient(client -> {
            var settings = WhoStoppedTheMusic.settings();
            var birch = MusicDirector.get(client).customPlayback().defaults(BIRCH).config();
            settings.setScenario(BIRCH, birch.withInterrupt(false).withSongs(List.of(new Deck.Entry("minecraft:music/game/sweden", 1))), birch);
            var taiga = MusicDirector.get(client).customPlayback().defaults(TAIGA).config();
            settings.setScenario(TAIGA, taiga.withInterrupt(false).withSongs(List.of(new Deck.Entry(PIGSTEP, 1))), taiga);
        });
        server.runCommand("tp @a -20 100 0");
        context.waitFor(client -> MusicDirector.get(client).customPlayback().resolution().winners().equals(List.of(BIRCH)));
        context.runOnClient(client -> MusicDirector.get(client).next());
        context.waitFor(client -> channelState(client, MusicDirector.get(client).current(), true).join()
                && MusicDirector.get(client).fading().isEmpty());
        SoundInstance birchSong = context.computeOnClient(client -> MusicDirector.get(client).current());
        server.runCommand("tp @a 20 100 0");
        context.waitFor(client -> MusicDirector.get(client).customPlayback().resolution().winners().equals(List.of(TAIGA)));
        context.runOnClient(client -> {
            var director = MusicDirector.get(client);
            check(director.fading().contains(birchSong), "Interrupt off, fades on: the Birch Forest song fades out");
            check(director.current() instanceof TrackSoundInstance taiga && taiga.track().id().equals(PIGSTEP),
                    "the Taiga song starts at once, over the fading one");
        });
        context.waitFor(client -> channelState(client, MusicDirector.get(client).current(), true).join());
        context.waitFor(client -> channelStopped(client, birchSong));
        context.waitFor(client -> !((TrackSoundInstance) MusicDirector.get(client).current()).fade().moving());

        // Interrupt on: walking into Birch Forest is a sudden switch, even mid-song.
        context.runOnClient(client -> {
            var settings = WhoStoppedTheMusic.settings();
            var birch = MusicDirector.get(client).customPlayback().defaults(BIRCH).config();
            settings.setScenario(BIRCH, settings.scenario(BIRCH, birch).withInterrupt(true), birch);
        });
        SoundInstance taigaSong = context.computeOnClient(client -> MusicDirector.get(client).current());
        server.runCommand("tp @a -20 100 0");
        context.waitFor(client -> MusicDirector.get(client).customPlayback().resolution().winners().equals(List.of(BIRCH)));
        context.runOnClient(client -> {
            var director = MusicDirector.get(client);
            check(director.fading().isEmpty() && director.current() != taigaSong, "Interrupt: no fade-out, the song is replaced");
            check(director.current() instanceof TrackSoundInstance birch && birch.fade().level() == 1
                    && birch.track().id().equals("minecraft:music/game/sweden"), "the new song starts at full volume right away");
        });
        context.waitFor(client -> channelStopped(client, taigaSong));
        context.waitFor(client -> channelState(client, MusicDirector.get(client).current(), true).join());
        context.runOnClient(client -> {
            var settings = WhoStoppedTheMusic.settings();
            for (var id : List.of(BIRCH, TAIGA)) {
                var d = MusicDirector.get(client).customPlayback().defaults(id).config();
                settings.setScenario(id, d, d);
            }
        });
    }

    private static Object field(Object owner, String name) { return CustomUiSupport.field(owner, name); }
}
