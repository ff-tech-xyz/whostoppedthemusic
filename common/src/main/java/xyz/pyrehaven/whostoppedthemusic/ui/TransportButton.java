package xyz.pyrehaven.whostoppedthemusic.ui;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

public final class TransportButton extends Button {
    public enum Action { PLAY, PAUSE, RESUME, NEXT, PREVIOUS }

    private Action action;
    private BooleanSupplier enabledWhen;

    public TransportButton(int x, int y, int width, Action action, Runnable press) {
        super(x, y, width, Theme.CONTROL_HEIGHT, Component.empty(), ignored -> press.run(), DEFAULT_NARRATION);
        action(action);
    }

    /** Re-checks whether the button can be pressed every frame it's drawn. */
    public void enabledWhen(BooleanSupplier condition) {
        enabledWhen = condition;
    }

    public void action(Action action) {
        if (this.action == action) return;
        this.action = action;
        setMessage(Component.translatable("whostoppedthemusic." + action.name().toLowerCase(Locale.ROOT)));
        setTooltip(Tooltip.create(getMessage()));
    }

    @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
        extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (enabledWhen != null) active = enabledWhen.getAsBoolean();
        Theme.buttonFrame(graphics, this);
        int x = getX() + getWidth() / 2;
        int y = getY() + getHeight() / 2;
        int radius = Theme.TRANSPORT_RADIUS;
        int bar = Theme.TRANSPORT_BAR;
        int color = active ? Theme.TEXT : Theme.MUTED;
        if (action == Action.PAUSE) {
            graphics.fill(x - radius, y - radius, x - radius + bar, y + radius, color);
            graphics.fill(x + radius - bar, y - radius, x + radius, y + radius, color);
            return;
        }
        boolean previous = action == Action.PREVIOUS;
        int direction = previous ? -1 : 1;
        int start = x - direction * radius;
        for (int column = 0; column < radius * 2; column++) {
            int height = radius - column / 2;
            int edge = start + direction * column;
            graphics.fill(edge, y - height, edge + 1, y + height, color);
        }
        if (action == Action.NEXT || previous) {
            int edge = x + direction * radius;
            graphics.fill(edge, y - radius, edge + bar, y + radius, color);
        }
    }
}
