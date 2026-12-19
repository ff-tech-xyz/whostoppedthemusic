package xyz.pyrehaven.whostoppedthemusic.ui.custom;

import static xyz.pyrehaven.whostoppedthemusic.ui.Theme.text;

import java.lang.invoke.MethodHandles;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.music.custom.BiomeCatalog;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioId;
import xyz.pyrehaven.whostoppedthemusic.ui.OverflowText;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.SmoothList;

/**
 * Picks the biomes of one group: one line per biome, the whole line toggles it. Picked biomes
 * show a check mark and an orange spine; a biome already in another group says which, and
 * picking it moves it here (a biome is in one group at a time).
 */
public final class GroupBiomesScreen extends Screen {
    private static final Gui264.SuperCall SUPER_RENDER = Gui264.superCall(MethodHandles.lookup(), Screen.class, "extractRenderState");
    private final Screen parent;
    private final Settings settings;
    private final String group;
    private EditBox search;
    private Biomes list;
    private int left;
    private int contentWidth;
    private final OverflowText heading = new OverflowText();

    public GroupBiomesScreen(Screen parent, Settings settings, String group) {
        super(text("group.biomes_title", settings.group(group).map(Settings.Group::name).orElse(group)));
        this.parent = parent;
        this.settings = settings;
        this.group = group;
    }

    @Override protected void init() {
        contentWidth = Math.min(Theme.MAX_WIDTH, width - Theme.MARGIN * 2);
        left = (width - contentWidth) / 2;
        int x = left + Theme.PADDING;
        int available = contentWidth - Theme.PADDING * 2;
        if (list == null) {
            list = new Biomes(minecraft);
            search = Theme.search(font, text("scenario.search"));
            search.setResponder(list::filter);
        }
        search.setRectangle(available, Theme.CONTROL_HEIGHT, x, Theme.BASIC_TOP);
        addRenderableWidget(search);
        int footer = height - Theme.MARGIN - Theme.CONTROL_HEIGHT;
        list.updateSizeAndPosition(available, footer - Theme.GAP - Theme.BASIC_TOP - Theme.ROW, x, Theme.BASIC_TOP + Theme.ROW);
        addRenderableWidget(list);
        addRenderableWidget(Theme.button(width / 2 - Theme.DONE_WIDTH / 2, footer, Theme.DONE_WIDTH,
                Component.translatable("gui.done"), button -> onClose()));
    }

    @VersionGated("26.4+") public void extractBackground(GuiGraphicsExtractor graphics) {
        extractBackground(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, Theme.BACKGROUND);
    }

    @VersionGated("26.4+") public void extractRenderState(GuiGraphicsExtractor graphics) {
        extractRenderState(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
    }
    @Override @VersionGated("26.1-26.3") public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int count = settings.group(group).map(g -> g.biomes().size()).orElse(0);
        var label = text("group.biomes_title", settings.group(group).map(Settings.Group::name).orElse(group))
                .append(text("group.picked", count).withStyle(style -> style.withBold(false)));
        Theme.panelHeading(graphics, font, label, left, contentWidth, height, left + contentWidth - Theme.PADDING, heading);
        SUPER_RENDER.invoke(this, graphics, mouseX, mouseY, delta);
    }

    @Override public void onClose() { Compat.setScreen(minecraft, parent); }

    private final class Biomes extends SmoothList<Biomes.Row> {
        private String query = "";

        Biomes(Minecraft client) {
            super(client, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT, 0, Theme.COMPACT_ROW);
            filter("");
        }

        void filter(String value) {
            query = value.strip().toLowerCase(Locale.ROOT);
            clearEntries();
            List<BiomeCatalog.Entry> entries = MusicDirector.get(minecraft).customPlayback().catalog().entries();
            entries.stream().filter(e -> query.isEmpty() || e.id().id().contains(query)
                            || ScenarioLabels.name(e.id()).getString().toLowerCase(Locale.ROOT).contains(query))
                    .sorted(Comparator.comparing((BiomeCatalog.Entry e) -> !member(e.id()))
                            .thenComparing(e -> ScenarioLabels.name(e.id()).getString()))
                    .forEach(e -> addEntry(new Row(e.id())));
            setScrollAmount(0);
        }

        private boolean member(ScenarioId biome) {
            return settings.groupOf(biome).map(g -> g.id().equals(group)).orElse(false);
        }

        @Override protected int wheelRowHeight() { return Theme.COMPACT_ROW; }
        @Override public int getRowWidth() { return getWidth() - Theme.TRACK_SCROLLBAR_SPACE; }
        @Override protected void extractListBackground(GuiGraphicsExtractor graphics) { }
        @Override protected void extractListSeparators(GuiGraphicsExtractor graphics) { }

        final class Row extends ContainerObjectSelectionList.Entry<Row> {
            private final Button pick;

            Row(ScenarioId biome) {
                var name = ScenarioLabels.name(biome);
                pick = new Button(0, 0, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT, name, button -> {
                    settings.setGroup(biome, member(biome) ? null : group);
                    MusicDirector.get(minecraft).customPlayback().reload();
                }, supplier -> supplier.get()) {
                    private final OverflowText line = new OverflowText();
                    private final OverflowText note = new OverflowText();
                    @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
                        extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
                    }
                    @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                        boolean picked = member(biome);
                        var other = settings.groupOf(biome).filter(g -> !g.id().equals(group)).orElse(null);
                        var state = picked ? text("group.in_this") : other != null ? text("scenario.in_group", other.name()) : Component.empty();
                        var message = name.copy();
                        if (!state.getString().isEmpty()) message.append(" · ").append(state);
                        setMessage(message);
                        setTooltip(Tooltip.create(text(picked ? "group.remove_biome" : other != null ? "group.move_biome" : "group.add_biome", name)));
                        Theme.pickRow(graphics, this, picked);
                        var font = minecraft.font;
                        int textX = getX() + Theme.CONTROL_HEIGHT + Theme.GAP;
                        int noteWidth = state.getString().isEmpty() ? 0 : Math.min(font.width(state), getWidth() / 2);
                        int textY = getY() + (getHeight() - font.lineHeight) / 2 + Theme.BORDER;
                        line.draw(graphics, font, picked ? name.copy().withStyle(style -> style.withBold(true)) : name, textX,
                                getRight() - Theme.GAP - noteWidth - (noteWidth > 0 ? Theme.GAP : 0), textY, Theme.TEXT, false, false, isHovered());
                        if (noteWidth > 0) note.draw(graphics, font, state, getRight() - Theme.GAP - noteWidth, getRight() - Theme.GAP,
                                textY, Theme.ARTIST, false, false, isHovered());
                    }
                };
            }

            @VersionGated("26.4+") public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
                extractContent(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), hovered, Gui264.partialTicks(graphics));
            }
            @Override @VersionGated("26.1-26.3") public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
                pick.setRectangle(getContentWidth(), Theme.CONTROL_HEIGHT, getContentX(), getContentY() + (getContentHeight() - Theme.CONTROL_HEIGHT) / 2);
                Gui264.extract(pick, graphics, mouseX, mouseY, delta);
            }

            @Override public List<? extends GuiEventListener> children() { return List.of(pick); }
            @Override public List<? extends NarratableEntry> narratables() { return List.of(pick); }
        }
    }
}
