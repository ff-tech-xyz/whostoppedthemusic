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
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

public final class CassetteWidget extends Button {
    private final Minecraft client;
    private final CassetteArtwork artwork = new CassetteArtwork();

    public CassetteWidget(Minecraft client, Screen parent, Settings settings) {
        this(client, parent, settings, fit(parent));
    }

    private CassetteWidget(Minecraft client, Screen parent, Settings settings, Box box) {
        super(Theme.MARGIN, box.bottom() - box.size().height(), box.size().width(), box.size().height(),
                Component.translatable("whostoppedthemusic.cassette.open"),
                button -> Compat.setScreen(client, new MusicScreen(parent, settings)), DEFAULT_NARRATION);
        this.client = client;
        setTooltip(Tooltip.create(getMessage()));
    }

    /**
     * The bottom edge and size of the biggest tape in the bottom-left corner, left of the
     * menu buttons, that doesn't cover another button. Minecraft 26.1-26.2 put the Language
     * button in that space (26.3 doesn't); for each button in the way, either shrink to fit
     * beside it or move up to sit above it, whichever keeps the tape bigger.
     */
    private record Box(int bottom, CassetteArtwork.Size size) {}

    private static Box fit(Screen parent) {
        int bottom = parent.height - Theme.MENU_FOOTER;
        int width = (parent.width - Theme.MENU_BUTTON_WIDTH) / 2 - Theme.MARGIN * 2;
        var size = CassetteArtwork.size(width, Theme.CASSETTE_HEIGHT);
        for (int pass = 0; pass < 8; pass++) {
            var blocking = blocking(parent, bottom, size);
            if (blocking == null) break;
            var beside = CassetteArtwork.size(Math.max(1, blocking.getX() - Theme.MARGIN * 2), size.height());
            int above = blocking.getY() - Theme.GAP;
            var aboveSize = CassetteArtwork.size(size.width(), Math.max(1, above - Theme.MARGIN));
            if (blocking.getX() > Theme.MARGIN * 2 && beside.height() > aboveSize.height()) {
                size = beside;
            } else {
                bottom = above;
                size = aboveSize;
            }
        }
        return new Box(bottom, size);
    }

    private static AbstractWidget blocking(Screen parent, int bottom, CassetteArtwork.Size size) {
        for (var child : parent.children()) {
            if (child instanceof AbstractWidget widget && Compat.visible(widget)
                    && widget.getX() < Theme.MARGIN + size.width() && widget.getRight() > Theme.MARGIN
                    && widget.getY() < bottom && widget.getBottom() > bottom - size.height()) {
                return widget;
            }
        }
        return null;
    }

    @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
        extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        var director = MusicDirector.get(client);
        artwork.drawPlayer(graphics, this, director);
    }
}
