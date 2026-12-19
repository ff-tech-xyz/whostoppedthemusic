package xyz.pyrehaven.whostoppedthemusic.ui.widget;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;
import xyz.pyrehaven.whostoppedthemusic.ui.OverflowText;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;

/**
 * One segment of a segmented control (mode tabs, Day | Night). Segments sit side by side and
 * share their borders. The selected one is raised, bold and underlined in orange; the others
 * are plain. Narration says which one is selected.
 */
public final class TabButton extends Button {
    private final BooleanSupplier selected;
    private final boolean first;
    private final OverflowText line = new OverflowText();
    private Supplier<Component> face;

    public TabButton(int x, int y, int width, Component label, boolean first, BooleanSupplier selected, Runnable select) {
        super(x, y, width, Theme.CONTROL_HEIGHT, label, button -> select.run(), DEFAULT_NARRATION);
        this.selected = selected;
        this.first = first;
        this.face = this::getMessage;
    }

    /** What the tab shows when that differs from its name (e.g. a count). */
    public TabButton face(Supplier<Component> face) {
        this.face = face;
        return this;
    }

    public boolean selected() { return selected.getAsBoolean(); }

    /** Width that fits {@code label} with padding. */
    public static int fit(Component label) {
        return Minecraft.getInstance().font.width(label.copy().withStyle(style -> style.withBold(true))) + Theme.TAB_PADDING * 2;
    }

    @Override protected MutableComponent createNarrationMessage() {
        var base = super.createNarrationMessage();
        return selected() ? Component.translatable("whostoppedthemusic.tab_selected", base) : base;
    }

    @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
        extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        boolean on = selected();
        boolean hot = Theme.hot(this);
        int x = getX();
        int y = getY();
        int right = getRight();
        int bottom = getBottom();
        graphics.fill(x, y, right, bottom, on || hot ? Theme.RAISED : Theme.CARD);
        int edge = hot ? Theme.HOVER : Theme.EDGE;
        graphics.fill(x, y, right, y + Theme.BORDER, edge);
        graphics.fill(x, bottom - Theme.BORDER, right, bottom, edge);
        graphics.fill(right - Theme.BORDER, y, right, bottom, edge);
        if (first || hot) graphics.fill(x, y, x + Theme.BORDER, bottom, edge);
        if (on) graphics.fill(x + Theme.BORDER, bottom - Theme.BORDER - Theme.ACCENT, right - Theme.BORDER, bottom - Theme.BORDER, Theme.ORANGE);
        Component label = face.get();
        if (on) label = label.copy().withStyle(style -> style.withBold(true));
        Theme.label(graphics, this, label, line, !active ? Theme.MUTED : on || hot ? Theme.TEXT : Theme.ARTIST);
    }
}
