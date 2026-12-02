package xyz.pyrehaven.whostoppedthemusic;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import xyz.pyrehaven.whostoppedthemusic.ui.CassetteWidget;
import xyz.pyrehaven.whostoppedthemusic.ui.MusicScreen;

/**
 * A quick start-up check for loaders without a client test framework (NeoForge).
 * Only runs when the game is started with -Dwhostoppedthemusic.selfTest=true; it then
 * checks the title screen hooks, the M key, translations and the song list, prints
 * PASSED or FAILED to the log, and closes the game.
 */
final class SelfTest {
    static final boolean ENABLED = Boolean.getBoolean("whostoppedthemusic.selfTest");
    private static int step;
    private static int waited;

    private SelfTest() {}

    static void tick(Minecraft client) {
        if (!ENABLED || step < 0) return;
        try {
            var screen = Compat.screen(client);
            switch (step) {
                case 0 -> {
                    // Wait for the title screen (resource loading can take a while).
                    if (screen instanceof TitleScreen) step = 1;
                    else if (++waited > 20 * 120) fail(client, "title screen never appeared");
                }
                case 1 -> {
                    check(screen.children().stream().anyMatch(CassetteWidget.class::isInstance),
                            "cassette player is on the title screen");
                    check(I18n.exists("key.whostoppedthemusic.open"), "the mod's translations are loaded");
                    check(WhoStoppedTheMusic.screenKey(screen, new KeyEvent(InputConstants.KEY_M, 0, 0)), "M is handled on the title screen");
                    step = 2;
                    waited = 0;
                }
                case 2 -> {
                    check(screen instanceof MusicScreen, "M opens the music screen");
                    if (++waited < 20) return; // let it draw for a second
                    check(!WhoStoppedTheMusic.LIBRARY.tracks().isEmpty(), "the song list found Minecraft's music");
                    screen.onClose();
                    step = 3;
                }
                case 3 -> {
                    check(screen instanceof TitleScreen, "closing the music screen returns to the title screen");
                    WhoStoppedTheMusic.LOGGER.info("WSTM SELF-TEST PASSED");
                    step = -1;
                    client.stop();
                }
                default -> { }
            }
        } catch (RuntimeException | AssertionError error) {
            WhoStoppedTheMusic.LOGGER.error("WSTM SELF-TEST FAILED", error);
            fail(client, String.valueOf(error.getMessage()));
        }
    }

    private static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError(what);
    }

    private static void fail(Minecraft client, String why) {
        WhoStoppedTheMusic.LOGGER.error("WSTM SELF-TEST FAILED: {}", why);
        step = -1;
        client.stop();
    }
}
