package xyz.pyrehaven.whostoppedthemusic.ui.widget;

import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;
import xyz.pyrehaven.whostoppedthemusic.ui.OverflowText;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;

/**
 * A quiet button for actions that throw work away. The first click only arms it ("Click again
 * to …", bold); a second click within three seconds runs the action. A thin bar along the
 * bottom shrinks to show how long it stays armed. Armed text is bold white, not orange: orange
 * only means on, picked or playing.
 */
public final class ConfirmButton extends Button {
    static final long ARMED_MILLIS = 3000;
    private final Supplier<Component> caption;
    private final Supplier<Component> confirm;
    private final Supplier<Component> description;
    private final Runnable action;
    private final OverflowText line = new OverflowText();
    private Component shownTooltip;
    private long armedUntil;

    public ConfirmButton(int x, int y, int width, Supplier<Component> caption, Supplier<Component> confirm,
                         Supplier<Component> description, Runnable action) {
        super(x, y, width, Theme.CONTROL_HEIGHT, description.get(), button -> ((ConfirmButton) button).press(), DEFAULT_NARRATION);
        this.caption = caption;
        this.confirm = confirm;
        this.description = description;
        this.action = action;
    }

    public boolean armed() { return active && Util.getMillis() < armedUntil; }

    private void press() {
        if (armed()) {
            armedUntil = 0;
            action.run();
        } else armedUntil = Util.getMillis() + ARMED_MILLIS;
    }

    @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
        extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        boolean armed = armed();
        if (!active) armedUntil = 0;
        var message = armed ? confirm.get() : description.get();
        setMessage(message);
        if (!message.equals(shownTooltip)) {
            shownTooltip = message;
            setTooltip(Tooltip.create(message));
        }
        Theme.buttonFrame(graphics, this);
        var label = armed ? confirm.get().copy().withStyle(style -> style.withBold(true)) : caption.get();
        Theme.label(graphics, this, label, line, !active ? Theme.MUTED : armed ? Theme.TEXT : Theme.ARTIST);
        if (armed) {
            long remaining = Math.max(0, armedUntil - Util.getMillis());
            int barWidth = (int) ((getWidth() - Theme.BORDER * 2) * remaining / ARMED_MILLIS);
            graphics.fill(getX() + Theme.BORDER, getBottom() - Theme.BORDER - Theme.ACCENT, getX() + Theme.BORDER + barWidth,
                    getBottom() - Theme.BORDER, Theme.TEXT);
        }
    }
}
