package xyz.pyrehaven.whostoppedthemusic.ui.custom;

import static xyz.pyrehaven.whostoppedthemusic.ui.Theme.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.music.custom.BiomeCatalog;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioConfig;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioId;
import xyz.pyrehaven.whostoppedthemusic.music.custom.Special;
import xyz.pyrehaven.whostoppedthemusic.ui.OverflowText;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.SmoothList;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

/** Registry rows only: absent mods remain saved but never appear as invented UI rows. */
public final class ScenarioList extends SmoothList<ScenarioList.Row> {
    private final Settings settings;
    private final Consumer<ScenarioId> open;
    private final boolean picker;
    private List<BiomeCatalog.Entry> biomes = List.of();
    private String query = "";
    private List<Settings.Group> groupRevision = List.of();
    private final Set<String> expanded = new HashSet<>(Set.of(GROUPS));
    private static final String GROUPS = "groups";
    private final Set<String> searchCollapsed = new HashSet<>();

    public ScenarioList(Minecraft client, Settings settings, Consumer<ScenarioId> open) {
        this(client, settings, open, false);
    }

    public ScenarioList(Minecraft client, Settings settings, Consumer<ScenarioId> open, boolean picker) {
        super(client, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT, 0, Theme.SCENARIO_ROW);
        this.settings = settings;
        this.open = open;
        this.picker = picker;
        refresh();
        filter("");
    }

    public void refresh() {
        var loaded = MusicDirector.get(minecraft).customPlayback().catalog().entries();
        var mine = settings.groups();
        if (!loaded.equals(biomes) || !mine.equals(groupRevision)) {
            biomes = loaded;
            groupRevision = mine;
            double scroll = scrollAmount();
            filter(query);
            setScrollAmount(scroll);
        }
    }

    public void filter(String value) {
        var nextQuery = value.strip().toLowerCase(Locale.ROOT);
        if (!nextQuery.equals(query)) searchCollapsed.clear();
        query = nextQuery;
        clearEntries();
        // The player's own groups first (only once there is one), then the dimensions, then Misc.
        var mine = settings.groups().stream().filter(g -> query.isEmpty() || g.name().toLowerCase(Locale.ROOT).contains(query)
                || g.biomes().stream().anyMatch(b -> matches(ScenarioId.biome(b))))
                .sorted(Comparator.comparing(g -> g.name().toLowerCase(Locale.ROOT))).toList();
        if (!mine.isEmpty()) {
            addEntry(new Row(GROUPS, text("scenario.my_groups"), mine.size()), Theme.TRACK_HEADER_HEIGHT);
            if (isExpanded(GROUPS)) mine.forEach(g -> addEntry(new Row(g.scenario(), Component.literal(g.name())), Theme.SCENARIO_ROW));
        }
        var groups = new TreeMap<String, List<BiomeCatalog.Entry>>(Comparator
                .comparingInt(ScenarioList::groupOrder).thenComparing(Comparator.naturalOrder()));
        for (var entry : biomes) {
            if (matches(entry.id()) || groupName(entry.group()).getString().toLowerCase(Locale.ROOT).contains(query)) {
                groups.computeIfAbsent(entry.group(), ignored -> new ArrayList<>()).add(entry);
            }
        }
        groups.forEach((group, entries) -> {
            addEntry(new Row("biome/" + group, groupName(group), entries.size()), Theme.TRACK_HEADER_HEIGHT);
            if (isExpanded("biome/" + group)) entries.stream().sorted(Comparator.comparing(e -> ScenarioLabels.name(e.id()).getString()))
                    .forEach(e -> addEntry(new Row(e.id(), ScenarioLabels.name(e.id())), Theme.SCENARIO_ROW));
        });
        var specials = Arrays.stream(Special.values()).map(ScenarioId::special)
                .filter(id -> matches(id) || text("scenario.misc").getString().toLowerCase(Locale.ROOT).contains(query)).toList();
        if (!specials.isEmpty()) {
            addEntry(new Row("misc", text("scenario.misc"), specials.size()), Theme.TRACK_HEADER_HEIGHT);
            if (isExpanded("misc")) specials.forEach(id -> addEntry(new Row(id, ScenarioLabels.name(id)), Theme.SCENARIO_ROW));
        }
        setScrollAmount(0);
    }

    private Component groupName(String group) {
        return text("scenario.biomes", Component.translatableWithFallback("whostoppedthemusic.scenario.group." + group, group));
    }

    private boolean isExpanded(String group) {
        return query.isEmpty() ? expanded.contains(group) : !searchCollapsed.contains(group);
    }

    private void toggleGroup(String group) {
        var state = query.isEmpty() ? expanded : searchCollapsed;
        if (!state.remove(group)) state.add(group);
        double scroll = scrollAmount();
        filter(query);
        setScrollAmount(scroll);
    }

    private boolean matches(ScenarioId id) {
        return id.toString().contains(query) || ScenarioLabels.name(id).getString().toLowerCase(Locale.ROOT).contains(query);
    }

    private static int groupOrder(String group) {
        return switch (group) { case "overworld" -> 0; case "nether" -> 1; case "end" -> 2; default -> 3; };
    }

    private ScenarioConfig defaults(ScenarioId id) { return MusicDirector.get(minecraft).customPlayback().defaults(id).config(); }
    private ScenarioConfig config(ScenarioId id) { return settings.scenario(id, defaults(id)); }
    @Override protected int wheelRowHeight() { return Theme.SCENARIO_ROW; }
    @Override public int getRowWidth() { return getWidth() - Theme.TRACK_SCROLLBAR_SPACE; }
    @Override protected void extractListBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(getX(), getY(), getRight(), getBottom(), Theme.CARD);
    }
    @Override protected void extractListSeparators(GuiGraphicsExtractor graphics) {}

    public final class Row extends ContainerObjectSelectionList.Entry<Row> {
        private final ScenarioId id;
        private final Component title;
        private final Button edit;
        private final Toggle toggle;
        /** A section header: the whole line toggles it; the arrow and count show its state. */
        private Row(String group, Component title, int count) {
            this.id = null;
            this.title = title;
            toggle = null;
            boolean open = isExpanded(group);
            var label = Component.literal(open ? "▼ " : "▶ ").append(title);
            var amount = Component.literal(Integer.toString(count));
            edit = new Button(0, 0, Theme.CONTROL_HEIGHT, Theme.TRACK_HEADER_HEIGHT, label,
                    button -> toggleGroup(group), supplier -> supplier.get()) {
                private final OverflowText line = new OverflowText();
                @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
                    extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
                }
                @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                    boolean hot = Theme.hot(this);
                    if (hot) {
                        graphics.fill(getX(), getY(), getRight(), getBottom(), Theme.RAISED);
                        graphics.outline(getX(), getY(), getWidth(), getHeight(), Theme.HOVER);
                    }
                    var font = minecraft.font;
                    int textY = getY() + (getHeight() - font.lineHeight) / 2 + Theme.BORDER;
                    int countX = getRight() - Theme.GAP - font.width(amount);
                    line.draw(graphics, font, getMessage().copy().withStyle(style -> style.withBold(true)), getX() + Theme.GAP,
                            countX - Theme.GAP, textY, Theme.TEXT, false, false, isHovered());
                    graphics.text(font, amount, countX, textY, Theme.ARTIST, false);
                    if (!hot) Theme.divider(graphics, getX(), getRight(), getBottom() - Theme.BORDER);
                }
            };
            edit.setTooltip(Tooltip.create(text(open ? "scenario.section_close" : "scenario.section_open", title)));
        }

        private Row(ScenarioId id, Component title) {
            this.id = id;
            this.title = title;
            toggle = !picker && id != null && id.kind() == ScenarioId.Kind.SPECIAL && !ScenarioLabels.fixed(id)
                    ? new Toggle(title, () -> config(id).active(), () -> settings.setScenario(id,
                            config(id).withActive(!config(id).active()), defaults(id))) : null;
            // In the main list a grouped biome opens its group: that's the music that plays there.
            edit = new Button(0, 0, Theme.CONTROL_HEIGHT, Theme.SCENARIO_ROW - Theme.GAP, title,
                    button -> open.accept(picker || id.kind() != ScenarioId.Kind.BIOME ? id
                            : settings.groupOf(id).map(Settings.Group::scenario).orElse(id)), supplier -> supplier.get()) {
                private final OverflowText name = new OverflowText();
                private final OverflowText detail = new OverflowText();
                @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
                    extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
                }
                @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                    var resolution = MusicDirector.get(minecraft).customPlayback().resolution();
                    boolean playing = resolution != null && resolution.winners().contains(id);
                    var c = config(id);
                    var heading = Component.empty();
                    if (playing) heading.append(text("scenario.playing_prefix"));
                    heading.append(ScenarioLabels.name(id));
                    if (settings.songsEdited(id, defaults(id))) heading.append(text("scenario.edited"));
                    var group = id.kind() == ScenarioId.Kind.BIOME ? settings.groupOf(id).orElse(null) : null;
                    MutableComponent summary;
                    if (group != null && !picker) summary = text("scenario.in_group", group.name());
                    else if (ScenarioLabels.fixed(id)) summary = text("scenario.always", c.songs().size());
                    else summary = text("scenario.summary", c.priority(), c.songs().size());
                    if (id.kind() == ScenarioId.Kind.GROUP) summary = text("scenario.group_summary",
                            settings.group(id.id()).map(g -> g.biomes().size()).orElse(0), summary);
                    if (c.hasNightSongs() && (group == null || picker)) summary.append(text("scenario.has_night"));
                    if (playing) summary.append(text("scenario.playing"));
                    setMessage(heading.copy().append(". ").append(summary));
                    setTooltip(Tooltip.create(getMessage()));
                    // Dark row, blue left edge; orange edge and bold "playing" text for what plays now.
                    boolean hot = Theme.hot(this);
                    graphics.fill(getX(), getY(), getRight(), getBottom(), Theme.RAISED);
                    graphics.fill(getX(), getY(), getX() + Theme.ROW_EDGE, getBottom(), playing ? Theme.ORANGE : Theme.EDGE);
                    if (hot) graphics.outline(getX(), getY(), getWidth(), getHeight(), Theme.HOVER);
                    int right = getRight() - Theme.GAP - (toggle == null ? 0 : Theme.TOGGLE_WIDTH + Theme.GAP);
                    int textX = getX() + Theme.ROW_EDGE + Theme.GAP;
                    name.draw(graphics, minecraft.font, heading.withStyle(style -> style.withBold(playing)),
                            textX, right, getY() + Theme.ACCENT + Theme.BORDER, Theme.TEXT, false, false, isHovered());
                    detail.draw(graphics, minecraft.font, summary, textX, right,
                            getBottom() - minecraft.font.lineHeight - Theme.ACCENT, Theme.ARTIST, false, false, isHovered());
                }
            };
        }

        @VersionGated("26.4+") public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            extractContent(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), hovered, Gui264.partialTicks(graphics));
        }
        @Override @VersionGated("26.1-26.3") public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
            edit.setRectangle(getContentWidth(), getContentHeight() - (id == null ? 0 : Theme.GAP), getContentX(), getContentY());
            // The toggle is a separate focus/click target, never a row-click side effect.
            if (toggle != null) toggle.setPosition(edit.getRight() - Theme.TOGGLE_WIDTH - Theme.GAP,
                    edit.getY() + (edit.getHeight() - Theme.CONTROL_HEIGHT) / 2);
            Gui264.extract(edit, graphics, mouseX, mouseY, delta);
            if (toggle != null) Gui264.extract(toggle, graphics, mouseX, mouseY, delta);
        }

        @Override public List<? extends GuiEventListener> children() {
            return toggle == null ? List.of(edit) : List.of(toggle, edit);
        }
        @Override public List<? extends NarratableEntry> narratables() {
            return toggle == null ? List.of(edit) : List.of(toggle, edit);
        }
    }

}
