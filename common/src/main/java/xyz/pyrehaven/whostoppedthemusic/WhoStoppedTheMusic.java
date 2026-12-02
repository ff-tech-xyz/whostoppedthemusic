package xyz.pyrehaven.whostoppedthemusic;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.sounds.MusicManager.MusicFrequency;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.music.TrackLibrary;
import xyz.pyrehaven.whostoppedthemusic.ui.CassetteWidget;
import xyz.pyrehaven.whostoppedthemusic.ui.MusicScreen;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.ui.TransportButton;

/**
 * Shared start-up for Fabric and NeoForge. The loader-specific classes only hand over the
 * config folder and register {@link #OPEN_KEY}; everything else is hooked with mixins
 * (see ClientHooksMixin and ScreenHooksMixin), so it behaves the same on both loaders.
 */
public final class WhoStoppedTheMusic {
    public static final String MOD_ID = "whostoppedthemusic";
    public static final String VERSION = "1.3.0";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final TrackLibrary LIBRARY = new TrackLibrary();
    public static final KeyMapping.Category KEY_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "music"));
    public static final KeyMapping OPEN_KEY =
            new KeyMapping("key.whostoppedthemusic.open", InputConstants.KEY_M, KEY_CATEGORY);

    private static Settings settings;

    private WhoStoppedTheMusic() {}

    public static Settings settings() { return settings; }

    /** Called once by the loader entry point, before the game window opens. */
    public static void init(Path configDir) {
        settings = Settings.load(configDir.resolve("whostoppedthemusic.json"));
        LOGGER.info("Who Stopped The Music {} loaded", VERSION);
    }

    /** Once, when the game has finished starting up (options are loaded). */
    public static void started(Minecraft client) {
        if (settings == null) return;
        settings.completeFirstRun(() -> {
            client.options.musicFrequency().set(MusicFrequency.CONSTANT);
            client.options.save();
        });
    }

    /** End of every client tick, in menus and in game. */
    public static void tick(Minecraft client) {
        if (settings == null) return;
        SelfTest.tick(client);
        while (OPEN_KEY.consumeClick()) {
            if (client.level != null && Compat.screen(client) == null) {
                Compat.setScreen(client, new MusicScreen(null, settings));
            }
        }
    }

    /** After a screen builds its widgets (first open and every resize). */
    public static void screenReady(Screen screen, Consumer<AbstractWidget> add) {
        if (settings == null) return;
        if (screen instanceof TitleScreen || screen instanceof PauseScreen pause && pause.showsPauseMenu()) {
            var client = Minecraft.getInstance();
            var cassette = new CassetteWidget(client, screen, settings);
            add.accept(cassette);
            var next = new TransportButton(cassette.getRight() - Theme.PAUSE_NEXT_WIDTH,
                    cassette.getY() - Theme.CONTROL_HEIGHT - Theme.PAUSE_NEXT_GAP,
                    Theme.PAUSE_NEXT_WIDTH, TransportButton.Action.NEXT,
                    () -> MusicDirector.get(client).next());
            next.enabledWhen(() -> MusicDirector.get(client).canNext());
            add.accept(next);
        }
    }

    /** Key pressed while a screen is open. Returns true when the mod used the key. */
    public static boolean screenKey(Screen screen, KeyEvent event) {
        if (settings == null || !(screen instanceof TitleScreen) || !OPEN_KEY.matches(event)) return false;
        Compat.setScreen(Minecraft.getInstance(), new MusicScreen(screen, settings));
        return true;
    }
}
