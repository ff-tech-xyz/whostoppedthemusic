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
            library.library(track -> dragging = track, id -> config().songs().stream().anyMatch(e -> e.id().equals(id)));
            songs = new TrackList(minecraft, settings, 0, 0, Theme.TRACK_HEIGHT, Theme.TRACK_HEIGHT);
            songs.songs(() -> config().songs());
            search.setResponder(library::filter);
        }
        contentWidth = Math.min(Theme.MAX_WIDTH, width - Theme.MARGIN * 2);
        left = (width - contentWidth) / 2;
        int x = left + Theme.PADDING;
        int available = contentWidth - Theme.PADDING * 2;
        addRenderableWidget(Theme.button(x, Theme.MARGIN, Theme.EDITOR_BACK_WIDTH, Component.translatable("gui.back"), button -> onClose()));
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
        int detailY = bottom - Theme.EDITOR_DETAIL;
        songs.layout(rightX, listY, columnWidth, detailY - listY - Theme.GAP);
        addRenderableWidget(songs);
        weight = addRenderableWidget(new WeightSlider(rightX, detailY, columnWidth, this::focusedWeight,
                () -> config().songs().stream().mapToInt(Deck.Entry::weight).sum(), this::changeWeight));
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
        songRevision = config().songs();
        if (first) WhoStoppedTheMusic.LIBRARY.refreshSongs();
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
            toggle(last - cell - Theme.GAP, y, cell, "interrupt", () -> config().interrupt(), () -> edit(c -> c.withInterrupt(!c.interrupt())));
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
        int resetX = special && !fixed ? x + cell + Theme.GAP : x;
        var reset = addRenderableWidget(Theme.captionButton(resetX, second, cell, text("reset_short"), text(special ? "reset_default" : "reset_vanilla"), button -> edit(c -> c.withSongs(defaults().songs()))));
        reset.setTooltip(Tooltip.create(reset.getMessage()));
        var copy = addRenderableWidget(Theme.captionButton(resetX + cell + Theme.GAP, second, cell, text("copy_short"), text("copy_songs"), button -> Compat.setScreen(minecraft, new CopyPicker())));
        copy.setTooltip(Tooltip.create(copy.getMessage()));
    }

    private void toggle(int x, int y, int width, String key, BooleanSupplier value, Runnable change) {
        var toggle = new Toggle(text(key + "_short"), text(key), value, change);
        toggle.setRectangle(width, Theme.CONTROL_HEIGHT, x, y);
        addRenderableWidget(toggle);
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
        if (preview.active() && updated.songs().stream().noneMatch(e -> preview.playing(e.id()))) preview.cancel();
    }
    private Deck.Entry focused() { return config().songs().stream().filter(e -> e.id().equals(songs.focusedId())).findFirst().orElse(null); }
    private int focusedWeight() { var entry = focused(); return entry == null ? 1 : entry.weight(); }
    private Track focusedTrack() {
        return focused() == null ? null : WhoStoppedTheMusic.LIBRARY.find(songs.focusedId()).filter(Track::playable).orElse(null);
    }

    private void changeWeight(int value) {
        String id = songs.focusedId();
        edit(c -> c.withSongs(c.songs().stream().map(e -> e.id().equals(id) ? new Deck.Entry(id, value) : e).toList()));
    }

    private void removeFocused() {
        MusicDirector.get(minecraft).preview().cancel();
        String id = songs.focusedId();
        edit(c -> c.withSongs(c.songs().stream().filter(e -> !e.id().equals(id)).toList()));
    }

    private void add(Track track) {
        edit(c -> {
            if (c.songs().stream().anyMatch(e -> e.id().equals(track.id()))) return c;
            var counts = new TreeMap<Integer, Integer>();
            c.songs().forEach(e -> counts.merge(e.weight(), 1, Integer::sum));
            int modal = counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(10);
            var entries = new ArrayList<>(c.songs());
            entries.add(new Deck.Entry(track.id(), modal));
            return c.withSongs(entries);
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
        Theme.panel(graphics, left, contentWidth, height);
        var label = title.copy().append("  (").append(description()).append(")");
        if (settings.songsEdited(scenario, defaults())) label.append(text("scenario.edited"));
        heading.draw(graphics, font, label, left + Theme.PADDING + Theme.EDITOR_BACK_WIDTH + Theme.GAP,
                left + contentWidth - Theme.PADDING, Theme.MARGIN + Theme.GAP, Theme.TEXT, false, false,
                mouseY >= Theme.MARGIN && mouseY < Theme.BASIC_TOP && mouseX >= left + Theme.PADDING + Theme.EDITOR_BACK_WIDTH + Theme.GAP && mouseX < left + contentWidth - Theme.PADDING);
        graphics.text(font, text("song_library"), left + Theme.PADDING, bodyY, Theme.TEXT, false);
        count.draw(graphics, font, text("songs_in", title, config().songs().size()), rightX, rightX + columnWidth, bodyY, Theme.TEXT, false, false,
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
        if (!config().songs().equals(songRevision)) {
            songRevision = config().songs();
            songs.refresh();
        }
        weight.active = remove.active = focused() != null;
        preview.active = focusedTrack() != null;
        SUPER_RENDER.invoke(this, graphics, mouseX, mouseY, delta);
        var selected = focused();
        if (selected != null) {
            probability.draw(graphics, font, weight.getMessage(),
                    rightX, rightX + columnWidth, weight.getBottom() + Theme.BORDER, Theme.TEXT, false, false, weight.isHovered());
        }
        if (dragging != null) {
            if (songs.isMouseOver(mouseX, mouseY)) graphics.outline(songs.getX(), songs.getY(), songs.getWidth(), songs.getHeight(), Theme.GLOW);
            heldTape.setPosition(Math.clamp(mouseX - Theme.DRAG_WIDTH / 2, Theme.MARGIN, width - Theme.DRAG_WIDTH - Theme.MARGIN),
                    Math.clamp(mouseY - Theme.DRAG_HEIGHT / 2, Theme.MARGIN, height - Theme.DRAG_HEIGHT - Theme.MARGIN));
            Gui264.extractWithoutMouse(heldTape, graphics, delta);
        }
    }

    private Component description() {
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
                    edit(c -> c.withSongs(source.songs()));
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
