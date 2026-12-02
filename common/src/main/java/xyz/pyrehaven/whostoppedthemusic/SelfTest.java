package xyz.pyrehaven.whostoppedthemusic;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import xyz.pyrehaven.whostoppedthemusic.music.TrackSoundInstance;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import xyz.pyrehaven.whostoppedthemusic.ui.CassetteWidget;
import xyz.pyrehaven.whostoppedthemusic.ui.MusicScreen;

/**
 * A quick start-up check for loaders without a client test framework (NeoForge).
 * Only runs when the game is started with -Dwhostoppedthemusic.selfTest=true; it then
 * checks the title screen hooks, the M key, translations, the song list and song streaming, prints
 * PASSED or FAILED to the log, and closes the game.
 */
final class SelfTest {
    static final boolean ENABLED = Boolean.getBoolean("whostoppedthemusic.selfTest");
    private static int step;
    private static int waited;
    private static int streamsBefore;
    private static int lastLogged = -2;
    private static boolean reportedLoadingIssues;
    private static TrackSoundInstance preview;

    private SelfTest() {}

    static void tick(Minecraft client) {
        if (!ENABLED || step < 0) return;
        try {
            var screen = Compat.screen(client);
            if (step != lastLogged) {
                lastLogged = step;
                WhoStoppedTheMusic.LOGGER.info("WSTM self-test step {} (screen: {})", step,
                        screen == null ? "none" : screen.getClass().getSimpleName());
            }
            switch (step) {
                case 0 -> {
                    // Wait for the title screen (resource loading can take a while).
                    if (screen != null && screen.getClass().getSimpleName().equals("LoadingErrorScreen") && !reportedLoadingIssues) {
                        reportedLoadingIssues = true;
                        reportLoadingIssues(screen);
                    }
                    if (screen instanceof TitleScreen) step = 1;
                    else if (++waited > 20 * 120) fail(client, "title screen never appeared");
                    else if (waited % 200 == 0) WhoStoppedTheMusic.LOGGER.info("WSTM self-test waiting for the title screen ({})",
                            screen == null ? "none" : screen.getClass().getSimpleName());
                }
                case 1 -> {
                    check(screen.children().stream().anyMatch(CassetteWidget.class::isInstance),
                            "cassette player is on the title screen");
                    check(Language.getInstance().has("key.whostoppedthemusic.open"), "the mod's translations are loaded");
                    check(WhoStoppedTheMusic.screenKey(screen, new KeyEvent(InputConstants.KEY_M, 0, 0)), "M is handled on the title screen");
                    step = 2;
                    waited = 0;
                }
                case 2 -> {
                    check(screen instanceof MusicScreen, "M opens the music screen");
                    if (++waited < 20) return; // let it draw for a second
                    check(!WhoStoppedTheMusic.LIBRARY.tracks().isEmpty(), "the song list found Minecraft's music");
                    screen.onClose();
                    // Play a song preview through the mod's own stream (the loader's sound hook).
                    streamsBefore = TrackSoundInstance.streamsOpened();
                    preview = new TrackSoundInstance(Identifier.fromNamespaceAndPath(WhoStoppedTheMusic.MOD_ID, "self_test"),
                            WhoStoppedTheMusic.LIBRARY.tracks().getFirst(), true);
                    client.getSoundManager().play(preview);
                    step = 3;
                    waited = 0;
                }
                case 3 -> {
                    if (TrackSoundInstance.streamsOpened() == streamsBefore) {
                        if (++waited > 20 * 10) fail(client, "the loader never asked the mod for the song stream");
                        return;
                    }
                    client.getSoundManager().stop(preview);
                    step = 4;
                }
                case 4 -> {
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

    /** NeoForge's loading problems screen doesn't log its issues; print what it holds. */
    private static void reportLoadingIssues(Object screen) {
        for (Class<?> type = screen.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (var field : type.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    WhoStoppedTheMusic.LOGGER.error("WSTM loading issue screen {}.{} = {}", type.getSimpleName(), field.getName(), field.get(screen));
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // Some fields can't be opened; the rest are enough.
                }
            }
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
