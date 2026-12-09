package xyz.pyrehaven.whostoppedthemusic.ui.widget;

import java.lang.invoke.MethodHandles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.util.Util;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

/** Wheel targets and frame-time motion for every clipped music/scenario list. */
public abstract class SmoothList<E extends ContainerObjectSelectionList.Entry<E>> extends ContainerObjectSelectionList<E> {
    // super.extractWidgetRenderState: its arguments changed in Minecraft 26.4 (see Gui264).
    private static final Gui264.SuperCall SUPER_RENDER = Gui264.superCall(MethodHandles.lookup(), ContainerObjectSelectionList.class, "extractWidgetRenderState");
    private double targetScroll;
    private long lastFrame;

    protected SmoothList(Minecraft client, int width, int height, int y, int rowHeight) {
        super(client, width, height, y, rowHeight);
    }

    protected abstract int wheelRowHeight();

    @Override public void setScrollAmount(double amount) {
        super.setScrollAmount(amount);
        targetScroll = scrollAmount();
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (!active || !visible || !isMouseOver(mouseX, mouseY)) return false;
        targetScroll = Math.clamp(targetScroll - vertical * wheelRowHeight() / 2.0, 0, maxScrollAmount());
        return true;
    }

    @VersionGated("26.4+") public void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        extractWidgetRenderState(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        long now = Util.getMillis();
        double blend = 1 - Math.exp(-Math.min(now - lastFrame, Theme.SCROLL_MAX_FRAME_MS) / Theme.SCROLL_RESPONSE_MS);
        lastFrame = now;
        double distance = targetScroll - scrollAmount();
        super.setScrollAmount(Math.abs(distance) < Theme.SCROLL_EPSILON ? targetScroll : scrollAmount() + distance * blend);
        SUPER_RENDER.invoke(this, graphics, mouseX, mouseY, delta);
    }
}
