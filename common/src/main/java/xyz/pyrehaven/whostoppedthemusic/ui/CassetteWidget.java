package xyz.pyrehaven.whostoppedthemusic.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;

public final class CassetteWidget extends Button {
    private final Minecraft client;
    private final CassetteArtwork artwork = new CassetteArtwork();

    public CassetteWidget(Minecraft client, Screen parent, Settings settings) {
        this(client, parent, settings, fit(parent));
    }

    private CassetteWidget(Minecraft client, Screen parent, Settings settings, CassetteArtwork.Size size) {
        super(Theme.MARGIN, parent.height - Theme.MENU_FOOTER - size.height(), size.width(), size.height(),
                Component.translatable("whostoppedthemusic.cassette.open"),
                button -> Compat.setScreen(client, new MusicScreen(parent, settings)), DEFAULT_NARRATION);
        this.client = client;
        setTooltip(Tooltip.create(getMessage()));
    }

    /**
     * The biggest tape left of the menu buttons that doesn't cover another button. Minecraft
     * 26.1-26.2 put the Language button in that space (26.3 doesn't), so for each button in
     * the way, shrink to fit beside it or below it, whichever keeps the tape bigger.
     */
    private static CassetteArtwork.Size fit(Screen parent) {
        int bottom = parent.height - Theme.MENU_FOOTER;
        int width = (parent.width - Theme.MENU_BUTTON_WIDTH) / 2 - Theme.MARGIN * 2;
        int height = Theme.CASSETTE_HEIGHT;
        var size = CassetteArtwork.size(width, height);
        for (int pass = 0; pass < 8; pass++) {
            AbstractWidget blocking = null;
            for (var child : parent.children()) {
                if (child instanceof AbstractWidget widget && widget.visible
                        && widget.getX() < Theme.MARGIN + size.width() && widget.getRight() > Theme.MARGIN
                        && widget.getY() < bottom && widget.getBottom() > bottom - size.height()) {
                    blocking = widget;
                    break;
                }
            }
            if (blocking == null) return size;
            var beside = CassetteArtwork.size(Math.max(1, blocking.getX() - Theme.MARGIN * 2), height);
            var below = CassetteArtwork.size(width, Math.max(1, bottom - blocking.getBottom()));
            var choice = blocking.getX() > Theme.MARGIN && beside.height() >= below.height() ? beside : below;
            width = choice.width();
            height = choice.height();
            size = choice;
        }
        return size;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        var director = MusicDirector.get(client);
        artwork.drawPlayer(graphics, this, director);
    }
}
