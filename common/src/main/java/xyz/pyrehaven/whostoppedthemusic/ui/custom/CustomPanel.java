package xyz.pyrehaven.whostoppedthemusic.ui.custom;

import static xyz.pyrehaven.whostoppedthemusic.ui.Theme.text;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioId;
import xyz.pyrehaven.whostoppedthemusic.ui.MusicControls;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;

/** Custom mode: the scenario browser (search, New group, list) beside the shared player. */
public final class CustomPanel {
    private final Settings settings;
    private final EditBox search;
    private final ScenarioList list;
    private final MusicControls controls;
    private final Consumer<ScenarioId> open;

    public CustomPanel(Minecraft client, Settings settings, Consumer<ScenarioId> open, Screen parent) {
        this.settings = settings;
        this.open = open;
        search = Theme.search(client.font, Component.translatable("whostoppedthemusic.scenario.search"));
        list = new ScenarioList(client, settings, open);
        search.setResponder(list::filter);
        controls = new MusicControls(client, settings);
    }

    public void layout(int left, int contentWidth, int height, Consumer<AbstractWidget> add) {
        int x = left + Theme.PADDING;
        int available = contentWidth - Theme.PADDING * 2;
        int playerWidth = Math.clamp((available - Theme.BASIC_VOLUME_SPACE - Theme.GAP) * 2 / 5,
                Theme.BASIC_PLAYER_MIN, Theme.BASIC_PLAYER_MAX);
        int playerX = x + available - Theme.BASIC_VOLUME_SPACE - Theme.GAP - playerWidth;
        int browserWidth = playerX - x - Theme.GAP * 2;
        int bottom = height - Theme.BASIC_FOOTER_SPACE;
        list.refresh();
        // "+ New group" beside the search: one clear way to make a group, out of the list's way.
        var label = text("group.new");
        boolean wide = browserWidth >= Theme.font().width(label) * 3;
        int newWidth = wide ? Theme.font().width(label) + Theme.GAP * 2 : Theme.CONTROL_HEIGHT;
        var create = Theme.captionButton(x + browserWidth - newWidth, Theme.BASIC_TOP, newWidth,
                wide ? label : Component.literal("+"), text("group.new_hint"), button -> {
                    var group = settings.createGroup("", List.of());
                    list.refresh();
                    open.accept(group.scenario());
                });
        search.setRectangle(browserWidth - newWidth - Theme.GAP, Theme.CONTROL_HEIGHT, x, Theme.BASIC_TOP);
        list.updateSizeAndPosition(browserWidth, bottom - Theme.BASIC_TOP - Theme.ROW, x, Theme.BASIC_TOP + Theme.ROW);
        add.accept(search);
        add.accept(create);
        add.accept(list);
        controls.player(playerX, Theme.BASIC_TOP, playerWidth, bottom, add);
    }

    public void decorate(GuiGraphicsExtractor graphics) { controls.decorate(graphics); }
    public void update() { controls.update(); }
    public void refresh() { list.refresh(); }
}
