package xyz.pyrehaven.whostoppedthemusic;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import xyz.pyrehaven.whostoppedthemusic.ui.MusicScreen;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.ScenarioList;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.ScenarioScreen;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.Toggle;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;

/** Pixel contract for live switches, through normal settings navigation and mouse input. */
final class ToggleGameTest {
    static void run(ClientGameTestContext context) {
        context.getInput().resizeWindow(960, 720);
        context.runOnClient(client -> {
            client.options.guiScale().set(2);
            WhoStoppedTheMusic.settings().setMode(Mode.VANILLA);
            xyz.pyrehaven.whostoppedthemusic.music.MusicDirector.get(client).syncMode();
        });
        context.getInput().pressKey(InputConstants.KEY_M);
        context.waitForScreen(MusicScreen.class);
        context.clickScreenButton("whostoppedthemusic.mode.custom");
        context.runOnClient(client -> widgets(client).filter(EditBox.class::isInstance)
                .map(EditBox.class::cast).findFirst().orElseThrow().setValue("Thunder"));
        context.waitTicks(3);
        var rowToggle = context.computeOnClient(client -> widgets(client).filter(Toggle.class::isInstance).findFirst().orElseThrow());
        exercise(context, rowToggle, "row");
        var open = context.computeOnClient(client -> widgets(client).filter(w -> !(w instanceof Toggle)
                && w.getMessage().getString().startsWith("Thunder")).findFirst().orElseThrow());
        click(context, open);
        context.waitForScreen(ScenarioScreen.class);
        context.waitTicks(3);
        for (int[] window : new int[][] {{960, 720, 2}, {1280, 960, 4}, {320, 240, 1}}) {
            context.getInput().resizeWindow(window[0], window[1]);
            context.runOnClient(client -> client.options.guiScale().set(window[2]));
            context.waitTicks(3);
            var toggles = context.computeOnClient(client -> widgets(client).filter(Toggle.class::isInstance).toList());
            for (int i = 0; i < toggles.size(); i++) exercise(context, toggles.get(i), "editor-scale" + window[2] + "-" + i);
        }
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(MusicScreen.class);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(net.minecraft.client.gui.screens.TitleScreen.class);
        org.slf4j.LoggerFactory.getLogger("whostoppedthemusic-test").info(
                "TOGGLE RENDER PASS: normal M/search/row/editor navigation, live row and all three editor switches, both directions, hovered/focused and pointer-away pixels without reopening");
    }

    private static Stream<AbstractWidget> widgets(Minecraft client) {
        var children = Compat.screen(client).children();
        return Stream.concat(children.stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast),
                children.stream().filter(ScenarioList.class::isInstance).map(ScenarioList.class::cast)
                        .flatMap(list -> list.children().stream()).flatMap(row -> row.children().stream())
                        .filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast));
    }

    private static void exercise(ClientGameTestContext context, AbstractWidget toggle, String name) {
        var screen = context.computeOnClient(client -> Compat.screen(client));
        boolean initial = context.computeOnClient(client -> toggle.getMessage().getString().endsWith("ON"));
        for (int step = 0; step < 3; step++) {
            if (step > 0) click(context, toggle);
            context.waitTicks(2);
            boolean on = context.computeOnClient(client -> toggle.getMessage().getString().endsWith("ON"));
            if (on != (step == 1 ? !initial : initial)) throw new AssertionError("mouse input must flip " + name);
            pixels(context, toggle, context.takeScreenshot("toggle-" + name + "-" + step + "-focused"), on);
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(2);
            pixels(context, toggle, context.takeScreenshot("toggle-" + name + "-" + step + "-away"), on);
            context.runOnClient(client -> {
                if (Compat.screen(client) != screen) throw new AssertionError("toggle must retain the same settings page");
            });
        }
    }

    private static void click(ClientGameTestContext context, AbstractWidget widget) {
        double[] pos = context.computeOnClient(client -> {
            double scale = client.getWindow().getGuiScale();
            return new double[] {(widget.getX() + widget.getWidth() / 2.0) * scale,
                    (widget.getY() + widget.getHeight() / 2.0) * scale};
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    /**
     * V3 switch: a 1px rim (orange when on, EDGE when off; a focused row switch glows), an
     * interior filled orange (on) or dark (off), and an inset knob right (on, white) or left
     * (off, light grey). Wide switches sit inside a framed row whose border glows on focus.
     */
    private static void pixels(ClientGameTestContext context, AbstractWidget toggle, Path capture, boolean on) {
        int scale = context.computeOnClient(client -> (int) client.getWindow().getGuiScale());
        boolean wide = context.computeOnClient(client -> toggle.getWidth() > Theme.TOGGLE_WIDTH);
        int left = context.computeOnClient(client -> toggle.getRight() - Theme.TOGGLE_WIDTH - (wide ? Theme.ACCENT * 2 : 0));
        int top = context.computeOnClient(client -> toggle.getY() + (toggle.getHeight() - Theme.TOGGLE_HEIGHT) / 2);
        boolean focused = context.computeOnClient(client -> toggle.isHovered() || toggle.isFocused());
        try {
            var image = javax.imageio.ImageIO.read(capture.toFile());
            int rim = !wide && focused ? Theme.HOVER : on ? Theme.ORANGE : Theme.EDGE;
            for (int x = Theme.TOGGLE_HEIGHT / 4; x < Theme.TOGGLE_WIDTH - Theme.TOGGLE_HEIGHT / 4; x++) {
                for (int y : new int[] {0, Theme.TOGGLE_HEIGHT - 1}) {
                    int actual = image.getRGB((left + x) * scale, (top + y) * scale);
                    if (actual != rim) throw new AssertionError(capture + " rim at " + x + "," + y
                            + " expected=" + Integer.toHexString(rim) + " actual=" + Integer.toHexString(actual));
                }
            }
            if (wide) {
                int frame = focused ? Theme.HOVER : Theme.EDGE;
                int actual = image.getRGB((toggle.getX() + toggle.getWidth() / 2) * scale, toggle.getY() * scale);
                if (actual != frame) throw new AssertionError(capture + " row frame expected=" + Integer.toHexString(frame)
                        + " actual=" + Integer.toHexString(actual));
            }
            int knob = (on ? Theme.TOGGLE_WIDTH - Theme.TOGGLE_HEIGHT : 0) + Theme.ACCENT;
            int knobSize = Theme.TOGGLE_HEIGHT - Theme.ACCENT * 2;
            for (int y = Theme.ACCENT; y < Theme.TOGGLE_HEIGHT - Theme.ACCENT; y++) {
                for (int x = Theme.ACCENT + 1; x < Theme.TOGGLE_WIDTH - Theme.ACCENT - 1; x++) {
                    int expected = x >= knob && x < knob + knobSize ? (on ? Theme.TEXT : Theme.ARTIST)
                            : on ? Theme.ORANGE : Theme.BACKGROUND;
                    int actual = image.getRGB((left + x) * scale, (top + y) * scale);
                    if (actual != expected) throw new AssertionError(capture + " on=" + on + " pixel " + x + "," + y
                            + " expected=" + Integer.toHexString(expected) + " actual=" + Integer.toHexString(actual));
                }
            }
        } catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
    }
}
