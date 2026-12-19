package xyz.pyrehaven.whostoppedthemusic.ui.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.ui.OverflowText;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.compat.Keys;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

/**
 * A setting that cycles on click and shows its current value on its face ("Frequency:
 * Constant", or just "Constant" when the button is too narrow). The full description stays in
 * the tooltip and narration. Right-click offers a captured value without first invoking the
 * left-click mutation.
 */
public final class SettingButton extends Button {
    private final Runnable applyAll;
    private Component description;
    private final Component caption;
    private final Component help;
    private final OverflowText line = new OverflowText();
    private Component value = Component.empty();

    public SettingButton(int x, int y, int width, Component caption, Component help, Component label, Component value,
                         OnPress cycle, Runnable applyAll) {
        super(x, y, width, Theme.CONTROL_HEIGHT, label, cycle, supplier -> supplier.get());
        this.applyAll = applyAll;
        this.caption = caption;
        this.help = help;
        label(label, value);
    }

    public void label(Component description, Component value) {
        this.value = value;
        if (!description.equals(this.description)) {
            this.description = description;
            setMessage(description);
            var tooltip = description.copy();
            if (!help.getString().isEmpty()) tooltip.append("\n").append(help);
            setTooltip(Tooltip.create(tooltip));
        }
    }

    /** "Caption: value" when it fits, else the value alone. */
    private Component face() {
        var full = Component.translatable("whostoppedthemusic.setting_state", caption, value);
        return Minecraft.getInstance().font.width(full) <= getWidth() - Theme.GAP * 2 ? full : value;
    }

    @Override protected boolean isValidClickButton(MouseButtonInfo button) {
        return button.button() == Keys.MOUSE_LEFT || button.button() == Keys.MOUSE_RIGHT;
    }

    @Override public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == Keys.MOUSE_RIGHT) applyAll.run();
        else super.onClick(event, doubleClick);
    }

    @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
        extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        Theme.scenarioContents(graphics, this, face(), line, getX() + Theme.GAP, getRight() - Theme.GAP);
    }
}
