package xyz.pyrehaven.whostoppedthemusic.ui.widget;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.ui.Palette;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.compat.Keys;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

/** Integer view of the focused scenario entry; Settings remains the value owner. */
public final class WeightSlider extends AbstractWidget {
    private final IntSupplier weight;
    private final IntSupplier total;
    private final IntConsumer change;

    public WeightSlider(int x, int y, int width, IntSupplier weight, IntSupplier total, IntConsumer change) {
        super(x, y, width, Theme.CONTROL_HEIGHT, Component.empty());
        this.weight = weight;
        this.total = total;
        this.change = change;
    }

    private void setFromMouse(double x) {
        change.accept(Math.clamp(1 + (int) Math.round((x - getX() - Theme.GAP) * 99 / (getWidth() - Theme.GAP * 2)), 1, 100));
    }

    @Override public void onClick(MouseButtonEvent event, boolean doubleClick) { setFromMouse(event.x()); }
    @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) { setFromMouse(event.x()); }
    @Override public boolean keyPressed(KeyEvent event) {
        // Key numbers differ between Minecraft versions, so these are compared, not switched on.
        int key = event.key();
        int value = key == Keys.LEFT || key == Keys.DOWN ? weight.getAsInt() - 1
                : key == Keys.RIGHT || key == Keys.UP ? weight.getAsInt() + 1
                : key == Keys.HOME ? 1
                : key == Keys.END ? 100
                : -1;
        if (value == -1) return false;
        change.accept(Math.clamp(value, 1, 100));
        return true;
    }

    @VersionGated("26.4+") protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        extractWidgetRenderState(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        var chance = WeightChance.of(weight.getAsInt(), total.getAsInt());
        var message = Component.translatable("whostoppedthemusic." + chance.key(), chance.weight(), chance.percent());
        if (!message.equals(getMessage())) {
            setMessage(message);
            setTooltip(Tooltip.create(message));
        }
        int center = getY() + getHeight() / 2;
        int knob = getX() + Theme.GAP + (weight.getAsInt() - 1) * (getWidth() - Theme.GAP * 2) / 99;
        graphics.fill(getX() + Theme.GAP, center - Theme.BORDER, getRight() - Theme.GAP, center + Theme.BORDER, active ? Theme.EDGE : Palette.SUNKEN_EDGE);
        if (active) graphics.fill(getX() + Theme.GAP, center - Theme.BORDER, knob, center + Theme.BORDER, Theme.ORANGE);
        graphics.fill(knob - Theme.ACCENT, getY() + Theme.BORDER, knob + Theme.ACCENT, getBottom() - Theme.BORDER,
                !active ? Theme.MUTED : Theme.hot(this) ? Theme.HOVER : Theme.TEXT);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
