package xyz.pyrehaven.whostoppedthemusic.ui.custom;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.ui.OverflowText;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

/** One live pill toggle for scenario rows and editor settings. */
public final class Toggle extends Button {
    private final BooleanSupplier value;
    private final Component label;
    private final Component caption;
    private final OverflowText line = new OverflowText();
    private Component hint = Component.empty();
    private Component shown;

    public Toggle(Component label, BooleanSupplier value, Runnable change) {
        this(label, label, value, change);
    }

    public Toggle(Component caption, Component label, BooleanSupplier value, Runnable change) {
        super(0, 0, Theme.TOGGLE_WIDTH, Theme.CONTROL_HEIGHT, label, button -> change.run(), supplier -> supplier.get());
        this.caption = caption;
        this.label = label;
        this.value = value;
        describe();
    }

    /** An extra tooltip line that explains the setting. */
    public Toggle hint(Component value) {
        hint = value;
        shown = null;
        describe();
        return this;
    }

    /** "Label: On/Off", for narration and tooltips. */
    private boolean describe() {
        boolean on = value.getAsBoolean();
        var description = Component.translatable("whostoppedthemusic.setting_state", label,
                Component.translatable(on ? "options.on" : "options.off"));
        if (!description.equals(shown)) {
            shown = description;
            setMessage(description);
            var tooltip = description.copy();
            if (!hint.getString().isEmpty()) tooltip.append("\n").append(hint);
            setTooltip(Tooltip.create(tooltip));
        }
        return on;
    }

    @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
        extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        boolean on = describe();
        if (getWidth() > Theme.TOGGLE_WIDTH) {
            // The whole row is the click target; the caption sits left, the switch right.
            Theme.buttonFrame(graphics, this);
            var font = net.minecraft.client.Minecraft.getInstance().font;
            line.draw(graphics, font, caption, getX() + Theme.GAP, getRight() - Theme.TOGGLE_WIDTH - Theme.GAP - Theme.ACCENT,
                    getY() + (getHeight() - font.lineHeight) / 2 + Theme.BORDER, active ? Theme.TEXT : Theme.MUTED, false, false, isHovered());
            Theme.toggle(graphics, getRight() - Theme.TOGGLE_WIDTH - Theme.ACCENT * 2,
                    getY() + (getHeight() - Theme.TOGGLE_HEIGHT) / 2, on, false);
            return;
        }
        Theme.toggle(graphics, getRight() - Theme.TOGGLE_WIDTH, getY() + (getHeight() - Theme.TOGGLE_HEIGHT) / 2, on, Theme.hot(this));
    }
}
