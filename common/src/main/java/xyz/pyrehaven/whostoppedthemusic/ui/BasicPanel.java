package xyz.pyrehaven.whostoppedthemusic.ui;

import static xyz.pyrehaven.whostoppedthemusic.ui.Theme.text;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.TrackList;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;

public final class BasicPanel {
    private final Minecraft client;
    private final Settings settings;
    private final EditBox search;
    private final TrackList list;
    private final Theme.Captioned all;
    private final Theme.Captioned none;
    private final MusicControls controls;
    private boolean collapsed;

    public BasicPanel(Minecraft client, Settings settings) {
        this.client = client;
        this.settings = settings;
        controls = new MusicControls(client, settings);
        search = Theme.search(client.font);
        list = new TrackList(client, settings, 0, 0, Theme.TRACK_HEIGHT, Theme.TRACK_HEIGHT);
        all = Theme.captionButton(0, 0, Theme.CONTROL_HEIGHT, null, text("all"), button -> setAll(true));
        none = Theme.captionButton(0, 0, Theme.CONTROL_HEIGHT, null, text("none"), button -> setAll(false));
        search.setResponder(value -> {
            list.filter(value);
            updateBrowserVisibility();
        });
    }

    public void layout(int left, int contentWidth, int height, Consumer<AbstractWidget> add, Runnable rebuild) {
        int x = left + Theme.PADDING;
        int available = contentWidth - Theme.PADDING * 2;
        int playerWidth = Math.clamp((available - Theme.BASIC_VOLUME_SPACE - Theme.GAP) * 2 / 5,
                Theme.BASIC_PLAYER_MIN, Theme.BASIC_PLAYER_MAX);
        int playerX = collapsed ? left + (contentWidth - playerWidth) / 2
                : x + available - Theme.BASIC_VOLUME_SPACE - Theme.GAP - playerWidth;
        int y = Theme.BASIC_TOP;
        int bottom = height - Theme.BASIC_FOOTER_SPACE;
        int browserWidth = playerX - x - Theme.CONTROL_HEIGHT - Theme.GAP * 2;
        // Keep browser widgets alive so rebuilds preserve query and scroll state.
        if (!collapsed) {
            search.setRectangle(browserWidth, Theme.CONTROL_HEIGHT, x, y);
            int listY = y + Theme.ROW;
            // Compact one-line rows fill the whole height; Select All / Deselect All sit below.
            int listHeight = bottom - Theme.ROW - listY;
            list.layout(x, listY, browserWidth, listHeight);
            all.setRectangle((browserWidth - Theme.GAP) / 2, Theme.CONTROL_HEIGHT, x, listY + listHeight + Theme.GAP);
            // Narrow: "All" / "None" on the face; the full names stay in tooltip and narration.
            boolean narrow = client.font.width(text("none")) > all.getWidth() - Theme.GAP * 2;
            all.face(narrow ? text("all_short") : null);
            none.face(narrow ? text("none_short") : null);
            none.setRectangle(browserWidth - all.getWidth() - Theme.GAP, Theme.CONTROL_HEIGHT,
                    x + all.getWidth() + Theme.GAP, all.getY());
            add.accept(search);
            add.accept(list);
            add.accept(all);
            add.accept(none);
        }
        updateBrowserVisibility();
        // A plain framed arrow; its name (and tooltip) says what it does.
        var collapse = Theme.captionButton(playerX - Theme.GAP - Theme.CONTROL_HEIGHT, y, Theme.CONTROL_HEIGHT,
                Component.literal(collapsed ? ">" : "<"), text(collapsed ? "browser.expand" : "browser.collapse"), button -> {
                    collapsed = !collapsed;
                    rebuild.run();
                });
        add.accept(collapse);
        controls.player(playerX, y, playerWidth, bottom, add);
        update();
    }

    public void decorate(net.minecraft.client.gui.GuiGraphicsExtractor graphics) { controls.decorate(graphics); }

    public void update() {
        controls.update();
    }

    public void refreshSongs() { list.filter(search.getValue()); }

    private void updateBrowserVisibility() {
        search.active = !collapsed;
        list.active = !collapsed;
        all.active = none.active = !collapsed && search.getValue().isBlank();
        Compat.setVisible(search, search.active);
        Compat.setVisible(list, list.active);
        Compat.setVisible(all, all.active);
        Compat.setVisible(none, none.active);
    }

    private void setAll(boolean ticked) {
        if (!search.getValue().isBlank()) return;
        settings.setAllTicked(WhoStoppedTheMusic.LIBRARY.tracks().stream().map(t -> t.id()).toList(), ticked);
        MusicDirector.get(client).playlistChanged();
    }

}
