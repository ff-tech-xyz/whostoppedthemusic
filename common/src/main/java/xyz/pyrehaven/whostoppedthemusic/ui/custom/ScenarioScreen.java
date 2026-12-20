package xyz.pyrehaven.whostoppedthemusic.ui.custom;

import static xyz.pyrehaven.whostoppedthemusic.ui.Theme.text;

import java.lang.invoke.MethodHandles;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic;
import xyz.pyrehaven.whostoppedthemusic.music.Deck;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.music.Track;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioConfig;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioId;
import xyz.pyrehaven.whostoppedthemusic.ui.CassetteArtwork;
import xyz.pyrehaven.whostoppedthemusic.ui.MusicControls;
import xyz.pyrehaven.whostoppedthemusic.ui.OverflowText;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.TrackList;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.ConfirmButton;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.TabButton;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.WeightSlider;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

/** One editor for biomes and specials; all mutations go through Settings. */
public final class ScenarioScreen extends Screen {
    // super.extractRenderState: its arguments changed in Minecraft 26.4 (see Gui264).
    private static final Gui264.SuperCall SUPER_RENDER = Gui264.superCall(MethodHandles.lookup(), Screen.class, "extractRenderState");
    private final Screen parent;
    private final Settings settings;
    private final ScenarioId scenario;
    private MusicControls controls;
    private int left;
    private int contentWidth;
    private EditBox search;
    private TrackList library;
    private TrackList songs;
    private WeightSlider weight;
    private Button remove;
    private Button preview;
    private Button priority;
    private ConfirmButton resetButton;
    private Track dragging;
    private final Button heldTape = new Button(0, 0, Theme.DRAG_WIDTH, Theme.DRAG_HEIGHT, Component.empty(),
            button -> {}, supplier -> supplier.get()) {
        private final CassetteArtwork artwork = new CassetteArtwork();
        @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
            extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
        }
        @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            artwork.drawLoose(graphics, this, dragging);
        }
    };
    private List<Track> libraryRevision;
    private List<Deck.Entry> songRevision;
    private int rightX;
    private int columnWidth;
    private int bodyY;
    private final OverflowText heading = new OverflowText();
    private final OverflowText count = new OverflowText();
    private final OverflowText probability = new OverflowText();
    private final OverflowText empty = new OverflowText();
    /** Which list the editor shows: the day list, or the night list (biomes and groups only). */
    private boolean night;
    private EditBox groupName;
    private int listTop;

    public ScenarioScreen(Screen parent, Settings settings, ScenarioId scenario) {
        super(ScenarioLabels.name(scenario));
        this.parent = parent;
        this.settings = settings;
        this.scenario = scenario;
    }

    @Override protected void init() {
        boolean first = library == null;
        if (first) {
            search = Theme.search(font);
            library = new TrackList(minecraft, settings, 0, 0, Theme.TRACK_HEIGHT, Theme.TRACK_HEIGHT);
            library.library(track -> dragging = track, id -> activeSongs().stream().anyMatch(e -> e.id().equals(id)));
            songs = new TrackList(minecraft, settings, 0, 0, Theme.TRACK_HEIGHT, Theme.TRACK_HEIGHT);
            songs.songs(this::activeSongs);
            search.setResponder(library::filter);
        }
        contentWidth = Math.min(Theme.MAX_WIDTH, width - Theme.MARGIN * 2);
        left = (width - contentWidth) / 2;
        int x = left + Theme.PADDING;
        int available = contentWidth - Theme.PADDING * 2;
        addRenderableWidget(Theme.button(x, Theme.HEADER_Y, Theme.EDITOR_BACK_WIDTH, Component.translatable("gui.back"), button -> onClose()));
        if (scenario.kind() == ScenarioId.Kind.GROUP) groupHeader(x + Theme.EDITOR_BACK_WIDTH + Theme.GAP, available - Theme.EDITOR_BACK_WIDTH - Theme.GAP);
        settingsGrid(x, Theme.BASIC_TOP, available);
        bodyY = Theme.BASIC_TOP + Theme.EDITOR_CONTROLS;
        columnWidth = (available - Theme.GAP * 2) / 2;
        rightX = x + available - columnWidth;
        search.setRectangle(columnWidth, Theme.CONTROL_HEIGHT, x, bodyY + Theme.LINE);
        addRenderableWidget(search);
        int bottom = height - Theme.MARGIN;
        library.layout(x, search.getBottom() + Theme.GAP, columnWidth, bottom - search.getBottom() - Theme.GAP);
        addRenderableWidget(library);
        int listY = bodyY + Theme.LINE;
        if (scenario.hasDayCycle()) {
            // Day | Night above the list, level with the library search.
            int half = columnWidth / 2;
            addRenderableWidget(new TabButton(rightX, listY, half, text("day"), true, () -> !night, () -> showNight(false))
                    .face(() -> text("day_count", config().songs().size())));
            var nightTab = addRenderableWidget(new TabButton(rightX + half, listY, columnWidth - half, text("night"), false,
                    () -> night, () -> showNight(true)).face(this::nightFace));
            nightTab.setTooltip(Tooltip.create(text("night_hint")));
            listY += Theme.ROW;
        }
        listTop = listY;
        int detailY = bottom - Theme.EDITOR_DETAIL;
        songs.layout(rightX, listY, columnWidth, Math.max(Theme.CONTROL_HEIGHT, detailY - listY - Theme.GAP));
        addRenderableWidget(songs);
        weight = addRenderableWidget(new WeightSlider(rightX, detailY, columnWidth, this::focusedWeight,
                () -> activeSongs().stream().mapToInt(Deck.Entry::weight).sum(), this::changeWeight));
        int half = (columnWidth - Theme.GAP) / 2;
        preview = addRenderableWidget(Theme.button(rightX, bottom - Theme.CONTROL_HEIGHT, half, text("preview"), button -> {
            var track = focusedTrack();
            if (track != null) MusicDirector.get(minecraft).preview().toggle(track);
        }));
        preview.setTooltip(Tooltip.create(text("preview_hint")));
        remove = addRenderableWidget(Theme.button(rightX + half + Theme.GAP, bottom - Theme.CONTROL_HEIGHT,
                columnWidth - half - Theme.GAP, text("remove"), button -> removeFocused()));
        // A retained editor may return from a picker after its settings or library changed.
        library.refresh();
        songs.refresh();
        libraryRevision = WhoStoppedTheMusic.LIBRARY.tracks();
        songRevision = activeSongs();
        if (first) WhoStoppedTheMusic.LIBRARY.refreshSongs();
    }

    /** A group's name (edit in place), its biomes, and Delete, on the header row. */
    private void groupHeader(int x, int available) {
        var group = settings.group(scenario.id()).orElse(null);
        if (group == null) return;
        var biomesLabel = text("group.biomes", group.biomes().size());
        int biomesWidth = Math.min(available / 3, font.width(biomesLabel) + Theme.GAP * 2);
        int deleteWidth = Math.min(available / 4, font.width(text("group.delete")) + Theme.GAP * 2);
        int nameWidth = available - biomesWidth - deleteWidth - Theme.GAP * 2;
        if (groupName == null) {
            groupName = Theme.search(font, text("group.name"));
            groupName.setMaxLength(Settings.GROUP_NAME_LIMIT);
            groupName.setValue(group.name());
            groupName.setResponder(value -> settings.renameGroup(scenario.id(), value));
        }
        groupName.setRectangle(nameWidth, Theme.CONTROL_HEIGHT, x, Theme.HEADER_Y);
        groupName.setTooltip(Tooltip.create(text("group.name")));
        addRenderableWidget(groupName);
        var biomes = addRenderableWidget(Theme.captionButton(x + nameWidth + Theme.GAP, Theme.HEADER_Y, biomesWidth, biomesLabel,
                text("group.biomes_hint"), button -> Compat.setScreen(minecraft, new GroupBiomesScreen(this, settings, scenario.id()))));
        biomes.setMessage(text("group.biomes", group.biomes().size()));
        addRenderableWidget(new ConfirmButton(x + available - deleteWidth, Theme.HEADER_Y, deleteWidth,
                () -> text("group.delete"), () -> text("confirm_again"), () -> text("group.delete_hint", group.name()), () -> {
                    settings.deleteGroup(scenario.id());
                    onClose();
                }));
    }

    private Component nightFace() {
        var c = config();
        if (c.hasNightSongs()) return text("night_count", c.nightSongs().size());
        var unset = text("night_unset");
        return TabButton.fit(unset) <= columnWidth - columnWidth / 2 ? unset : text("night");
    }

    private void showNight(boolean value) {
        if (night == value) return;
        night = value;
        MusicDirector.get(minecraft).preview().cancel();
        songRevision = activeSongs();
        songs.refresh();
        library.refresh();
    }

    /** The list being edited. Night without a night list is empty here (the day list plays). */
    private List<Deck.Entry> activeSongs() {
        var c = config();
        if (!night) return c.songs();
        return c.hasNightSongs() ? c.nightSongs() : List.of();
    }

    private void settingsGrid(int x, int y, int available) {
        boolean special = scenario.kind() == ScenarioId.Kind.SPECIAL;
        boolean fixed = ScenarioLabels.fixed(scenario);
        int columns = special && !fixed ? 4 : 3;
        int cell = (available - Theme.GAP * (columns - 1)) / columns;
        int last = x + (columns - 1) * (cell + Theme.GAP);
        controls = new MusicControls(minecraft, settings, () -> List.of(scenario));
        controls.scenarioSettings(last, y, available - (last - x), this::addRenderableWidget, true);
        if (!fixed) {
            if (special) toggle(x, y, cell, "active", () -> config().active(), () -> edit(c -> c.withActive(!c.active())));
            int priorityX = special ? x + cell + Theme.GAP : x;
            int step = Theme.CONTROL_HEIGHT;
            addRenderableWidget(Theme.button(priorityX, y, step, Component.literal("−"), button -> edit(c -> c.withPriority(Math.max(1, c.priority() - 1)))));
            priority = addRenderableWidget(Theme.button(priorityX + step, y, cell - step * 2, text("priority", config().priority()), button -> {}));
            addRenderableWidget(Theme.button(priorityX + cell - step, y, step, Component.literal("+"), button -> edit(c -> c.withPriority(Math.min(10, c.priority() + 1)))));
            toggle(last - cell - Theme.GAP, y, cell, "interrupt", () -> config().interrupt(), () -> edit(c -> c.withInterrupt(!c.interrupt())))
                    .hint(text("interrupt_hint"));
        }
        int second = y + Theme.ROW;
        if (special && !fixed) {
            if (List.of("thunder", "rain", "snow").contains(scenario.id())) {
                toggle(x, second, cell, "outside", () -> config().mustBeOutside(), () -> edit(c -> c.withOutside(!c.mustBeOutside())));
            } else if (scenario.id().equals("underground")) {
                var level = Theme.search(font, text("y_level"));
                level.setRectangle(cell, Theme.CONTROL_HEIGHT, x, second);
                level.setMaxLength(Theme.INTEGER_LENGTH);
                level.setValue(Integer.toString(config().yLevel()));
                level.setTooltip(Tooltip.create(text("y_level")));
                level.setResponder(value -> {
                    level.setTextColor(validInteger(value) ? Theme.TEXT : Theme.ORANGE);
                    if (validInteger(value)) edit(c -> c.withYLevel(Integer.parseInt(value)));
                });
                addRenderableWidget(level);
            }
        }
        // Copy first; Reset last and quieter, and it needs a second click: it throws edits away.
        int copyX = special && !fixed ? x + cell + Theme.GAP : x;
        var copy = addRenderableWidget(Theme.captionButton(copyX, second, cell, text("copy_short"), text("copy_songs"), button -> Compat.setScreen(minecraft, new CopyPicker())));
        copy.setTooltip(Tooltip.create(copy.getMessage()));
        var reset = addRenderableWidget(new ConfirmButton(copyX + cell + Theme.GAP, second, cell,
                () -> text(night ? "clear_night_short" : "reset_short"), () -> text("confirm_again"),
                () -> text(night ? "clear_night" : special ? "reset_default" : scenario.kind() == ScenarioId.Kind.GROUP ? "reset_group" : "reset_vanilla"),
                () -> {
                    if (night) edit(c -> c.withNightSongs(null));
                    else edit(c -> c.withSongs(defaults().songs()));
                }));
        resetButton = reset;
    }

    private Toggle toggle(int x, int y, int width, String key, BooleanSupplier value, Runnable change) {
        var toggle = new Toggle(text(key + "_short"), text(key), value, change);
        toggle.setRectangle(width, Theme.CONTROL_HEIGHT, x, y);
        return addRenderableWidget(toggle);
    }

    private static boolean validInteger(String value) {
        try { Integer.parseInt(value); return true; }
        catch (NumberFormatException error) { return false; }
    }

    private ScenarioConfig defaults() { return MusicDirector.get(minecraft).customPlayback().defaults(scenario).config(); }
    private ScenarioConfig config() { return settings.scenario(scenario, defaults()); }
    private void edit(UnaryOperator<ScenarioConfig> edit) {
        var updated = edit.apply(config());
        settings.setScenario(scenario, updated, defaults());
        var preview = MusicDirector.get(minecraft).preview();
        var list = night ? (updated.hasNightSongs() ? updated.nightSongs() : List.<Deck.Entry>of()) : updated.songs();
        if (preview.active() && list.stream().noneMatch(e -> preview.playing(e.id()))) preview.cancel();
    }
    private Deck.Entry focused() { return activeSongs().stream().filter(e -> e.id().equals(songs.focusedId())).findFirst().orElse(null); }
    private int focusedWeight() { var entry = focused(); return entry == null ? 1 : entry.weight(); }
    private Track focusedTrack() {
        return focused() == null ? null : WhoStoppedTheMusic.LIBRARY.find(songs.focusedId()).filter(Track::playable).orElse(null);
    }

    private void changeWeight(int value) {
        String id = songs.focusedId();
        edit(c -> c.withSongs(night, activeSongs().stream().map(e -> e.id().equals(id) ? new Deck.Entry(id, value) : e).toList()));
    }

    private void removeFocused() {
        MusicDirector.get(minecraft).preview().cancel();
        String id = songs.focusedId();
        edit(c -> c.withSongs(night, activeSongs().stream().filter(e -> !e.id().equals(id)).toList()));
    }

    private void add(Track track) {
        var current = activeSongs();
        edit(c -> {
            if (current.stream().anyMatch(e -> e.id().equals(track.id()))) return c;
            var counts = new TreeMap<Integer, Integer>();
            current.forEach(e -> counts.merge(e.weight(), 1, Integer::sum));
            int modal = counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(10);
            var entries = new ArrayList<>(current);
            entries.add(new Deck.Entry(track.id(), modal));
            return c.withSongs(night, entries);
        });
        songs.refresh();
        songs.selectSong(track.id());
        songs.inserted(track.id());
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != null) {
            var track = dragging;
            dragging = null;
            if (songs.isMouseOver(event.x(), event.y())) add(track);
            super.mouseReleased(event);
            return true;
        }
        return super.mouseReleased(event);
    }

    @VersionGated("26.4+") public void extractBackground(GuiGraphicsExtractor graphics) {
        extractBackground(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, Theme.BACKGROUND);
        Theme.panelHeading(graphics, font, Component.empty(), left, contentWidth, height);
        if (scenario.kind() != ScenarioId.Kind.GROUP) {
            var label = ScenarioLabels.name(scenario).copy().withStyle(style -> style.withBold(true))
                    .append(Component.literal("  ").append(description()).withStyle(style -> style.withBold(false)));
            if (settings.songsEdited(scenario, defaults())) label.append(text("scenario.edited"));
            int textLeft = left + Theme.PADDING + Theme.EDITOR_BACK_WIDTH + Theme.GAP;
            heading.draw(graphics, font, label, textLeft, left + contentWidth - Theme.PADDING,
                    Theme.HEADER_Y + (Theme.CONTROL_HEIGHT - font.lineHeight) / 2 + Theme.BORDER, Theme.TEXT, false, false,
                    mouseY >= Theme.HEADER_Y && mouseY < Theme.BASIC_TOP && mouseX >= textLeft && mouseX < left + contentWidth - Theme.PADDING);
        }
        graphics.text(font, text("song_library"), left + Theme.PADDING, bodyY, Theme.ARTIST, false);
        count.draw(graphics, font, text("songs_in", ScenarioLabels.name(scenario), activeSongs().size()), rightX, rightX + columnWidth, bodyY, Theme.ARTIST, false, false,
                mouseX >= rightX && mouseX < rightX + columnWidth && mouseY >= bodyY && mouseY < bodyY + Theme.LINE);
    }

    @VersionGated("26.4+") public void extractRenderState(GuiGraphicsExtractor graphics) {
        extractRenderState(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        controls.updateSettings();
        if (priority != null) {
            priority.setMessage(text(priority.getWidth() < Theme.PRIORITY_LABEL_WIDTH ? "priority_short" : "priority", config().priority()));
            priority.setTooltip(Tooltip.create(text("priority", config().priority())));
        }
        if (libraryRevision != WhoStoppedTheMusic.LIBRARY.tracks()) {
            libraryRevision = WhoStoppedTheMusic.LIBRARY.tracks();
            library.refresh();
            songs.refresh();
        }
        if (!activeSongs().equals(songRevision)) {
            songRevision = activeSongs();
            songs.refresh();
        }
        weight.active = remove.active = focused() != null;
        preview.active = focusedTrack() != null;
        if (resetButton != null) resetButton.active = !night || config().hasNightSongs();
        SUPER_RENDER.invoke(this, graphics, mouseX, mouseY, delta);
        if (activeSongs().isEmpty() && dragging == null) {
            // Say what an empty list means, inside the list.
            var hint = !night ? text("empty_day") : config().hasNightSongs() ? text("empty_night") : text("night_falls_back");
            var lines = font.split(hint, columnWidth - Theme.GAP * 2);
            int y = listTop + Theme.GAP;
            // On small screens the list can reach past the weight slider; stay inside both.
            int limit = Math.min(songs.getBottom(), weight.getY()) - Theme.GAP;
            for (var line : lines) {
                if (y + font.lineHeight > limit) break;
                graphics.text(font, line, rightX + Theme.GAP, y, Theme.ARTIST, false);
                y += Theme.LINE;
            }
        }
        var selected = focused();
        if (selected != null) {
            probability.draw(graphics, font, weight.getMessage(),
                    rightX, rightX + columnWidth, weight.getBottom() + Theme.BORDER, Theme.TEXT, false, false, weight.isHovered());
        }
        if (dragging != null) {
            if (songs.isMouseOver(mouseX, mouseY)) graphics.outline(songs.getX(), songs.getY(), songs.getWidth(), songs.getHeight(), Theme.HOVER);
            heldTape.setPosition(Math.clamp(mouseX - Theme.DRAG_WIDTH / 2, Theme.MARGIN, width - Theme.DRAG_WIDTH - Theme.MARGIN),
                    Math.clamp(mouseY - Theme.DRAG_HEIGHT / 2, Theme.MARGIN, height - Theme.DRAG_HEIGHT - Theme.MARGIN));
            Gui264.extractWithoutMouse(heldTape, graphics, delta);
        }
    }

    private Component description() {
        if (scenario.kind() == ScenarioId.Kind.GROUP) return text("scenario.group_kind");
        if (scenario.kind() == ScenarioId.Kind.BIOME) {
            var entry = MusicDirector.get(minecraft).customPlayback().catalog().get(scenario);
            return text("scenario.biome_kind", Component.translatableWithFallback("whostoppedthemusic.scenario.group." + (entry == null ? scenario.id() : entry.group()), scenario.id()));
        }
        return text(List.of("thunder", "rain", "snow").contains(scenario.id()) ? "scenario.weather_kind" : "scenario.special_kind");
    }

    @Override public void onClose() { dragging = null; Compat.setScreen(minecraft, parent); }
    @Override public void removed() {
        MusicDirector.get(minecraft).preview().cancel();
        dragging = null;
        super.removed();
    }

    private final class CopyPicker extends Screen {
        private ScenarioList list;
        private EditBox query;
        private CopyPicker() { super(text("copy_songs")); }
        @Override protected void init() {
            int available = Math.min(Theme.MAX_WIDTH, width - Theme.MARGIN * 2);
            int x = (width - available) / 2;
            if (list == null) {
                list = new ScenarioList(minecraft, settings, id -> {
                    var source = settings.scenario(id, MusicDirector.get(minecraft).customPlayback().defaults(id).config());
                    edit(c -> c.withSongs(night, source.songs()));
                    onClose();
                }, true);
                query = Theme.search(font, text("scenario.search"));
                query.setResponder(list::filter);
            }
            query.setRectangle(available, Theme.CONTROL_HEIGHT, x, Theme.BASIC_TOP);
            addRenderableWidget(query);
            list.updateSizeAndPosition(available, height - Theme.BASIC_FOOTER_SPACE - Theme.BASIC_TOP - Theme.ROW, x, Theme.BASIC_TOP + Theme.ROW);
            addRenderableWidget(list);
            addRenderableWidget(Theme.button(width / 2 - Theme.DONE_WIDTH / 2, height - Theme.MARGIN - Theme.CONTROL_HEIGHT,
                    Theme.DONE_WIDTH, Component.translatable("gui.cancel"), button -> onClose()));
        }
        @VersionGated("26.4+") public void extractBackground(GuiGraphicsExtractor graphics) {
            extractBackground(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
        }
        @Override @VersionGated("26.1-26.3") public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            graphics.fill(0, 0, width, height, Theme.CARD);
            graphics.text(font, title, Theme.MARGIN, Theme.MARGIN, Theme.TEXT, false);
        }
        @Override public void onClose() { Compat.setScreen(minecraft, ScenarioScreen.this); }
    }

}
