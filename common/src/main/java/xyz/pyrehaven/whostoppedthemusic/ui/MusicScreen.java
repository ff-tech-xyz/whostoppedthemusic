package xyz.pyrehaven.whostoppedthemusic.ui;

import java.lang.invoke.MethodHandles;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.Mode;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.CustomPanel;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.ScenarioScreen;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.TabButton;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

public final class MusicScreen extends Screen {
    // super.extractRenderState: its arguments changed in Minecraft 26.4 (see Gui264).
    private static final Gui264.SuperCall SUPER_RENDER = Gui264.superCall(MethodHandles.lookup(), Screen.class, "extractRenderState");
    private final Screen parent;
    private final Settings settings;
    private int left;
    private int contentWidth;
    private MusicControls controls;
    private BasicPanel basicPanel;
    private CustomPanel customPanel;
    private final OverflowText titleLine = new OverflowText();
    private int titleRight;
    private int vanillaDivider;
    private int vanillaDividerX;
    private int vanillaDividerWidth;

    public MusicScreen(Screen parent, Settings settings) {
        super(Component.translatable("whostoppedthemusic.screen.title"));
        this.parent = parent;
        this.settings = settings;
    }

    @Override
    protected void init() {
        contentWidth = Math.min(Theme.MAX_WIDTH, width - Theme.MARGIN * 2);
        left = (width - contentWidth) / 2;
        modeTabs();
        if (settings.mode() == Mode.CUSTOM) {
            if (customPanel == null) customPanel = new CustomPanel(minecraft, settings,
                    id -> Compat.setScreen(minecraft, new ScenarioScreen(this, settings, id)), this);
            customPanel.layout(left, contentWidth, height, this::addRenderableWidget);
            doneButton();
            return;
        }
        if (settings.mode() == Mode.BASIC) {
            initBasic();
            doneButton();
            return;
        }
        int x = left + Theme.PADDING;
        int available = contentWidth - Theme.PADDING * 2;
        int controlsWidth = available < Theme.VANILLA_NARROW_THRESHOLD ? Theme.BASIC_PLAYER_MIN : Theme.VANILLA_CONTROLS_WIDTH;
        int tapeWidth = available - controlsWidth - Theme.BASIC_VOLUME_SPACE - Theme.GAP * 3;
        int controlsX = x + tapeWidth + Theme.GAP * 2;
        controlsX = Math.min(controlsX, x + available - Theme.BASIC_VOLUME_SPACE - Theme.GAP - controlsWidth);
        int y = Math.max(Theme.VANILLA_TOP, (height - Theme.VOLUME_HEIGHT) / 2);
        var director = MusicDirector.get(minecraft);
        var tapeSize = CassetteArtwork.size(tapeWidth, Theme.VOLUME_HEIGHT);
        var tape = new Button(x + (tapeWidth - tapeSize.width()) / 2,
                y + (Theme.VOLUME_HEIGHT - tapeSize.height()) / 2, tapeSize.width(), tapeSize.height(),
                Component.empty(), button -> { }, supplier -> supplier.get()) {
            private final CassetteArtwork artwork = new CassetteArtwork();
            @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
                extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
            }
            @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                artwork.drawPlayer(graphics, this, director);
            }
        };
        addRenderableWidget(tape);
        controls = new MusicControls(minecraft, settings);
        // Vanilla: settings on top, transport below a hairline, volume at the far right.
        int groupHeight = Theme.ROW * 2 + Theme.GAP + Theme.CONTROL_HEIGHT;
        int settingsY = y + (Theme.VOLUME_HEIGHT - groupHeight) / 2;
        controls.settings(controlsX, settingsY, controlsWidth, this::addRenderableWidget);
        int transportWidth = (controlsWidth - Theme.GAP) / 2;
        int transportY = settingsY + Theme.ROW * 2 + Theme.GAP;
        vanillaDivider = transportY - Theme.GAP;
        vanillaDividerX = controlsX;
        vanillaDividerWidth = controlsWidth;
        controls.transport(controlsX, transportY, transportWidth, controlsWidth - transportWidth - Theme.GAP, this::addRenderableWidget);
        addRenderableWidget(new MusicVolumeSlider(minecraft, controlsX + controlsWidth + Theme.GAP, y, Theme.VOLUME_HEIGHT));
        updateTransport();
        doneButton();
    }

    private void initBasic() {
        if (basicPanel == null) {
            basicPanel = new BasicPanel(minecraft, settings);
            WhoStoppedTheMusic.LIBRARY.refreshSongs().thenRun(() -> {
                if (Compat.screen(minecraft) == this) basicPanel.refreshSongs();
            });
        }
        basicPanel.layout(left, contentWidth, height, this::addRenderableWidget, this::rebuildWidgets);
    }

    /**
     * Vanilla | Basic | Custom as tabs in the header, right-aligned beside the title. Every
     * mode is visible and one click away; the active one is raised, bold and underlined in orange.
     */
    private void modeTabs() {
        var modes = Mode.values();
        int tab = 0;
        for (var mode : modes) tab = Math.max(tab, TabButton.fit(modeName(mode)));
        int right = left + contentWidth - Theme.PADDING;
        int tabsX = right - tab * modes.length;
        titleRight = tabsX - Theme.GAP * 2;
        for (int i = 0; i < modes.length; i++) {
            var mode = modes[i];
            var button = addRenderableWidget(new TabButton(tabsX + tab * i, Theme.HEADER_Y, i == modes.length - 1 ? right - tabsX - tab * i : tab,
                    modeName(mode), i == 0, () -> settings.mode() == mode, () -> changeMode(mode)));
            button.setTooltip(Tooltip.create(Theme.text("mode." + mode.name().toLowerCase(Locale.ROOT) + ".hint")));
        }
    }

    private static Component modeName(Mode mode) {
        return Component.translatable("whostoppedthemusic.mode." + mode.name().toLowerCase(Locale.ROOT));
    }

    private void changeMode(Mode mode) {
        if (settings.mode() == mode) return;
        settings.setMode(mode);
        MusicDirector.get(minecraft).syncMode();
        rebuildWidgets();
    }

    private void doneButton() {
        int y = height - Theme.MARGIN - Theme.CONTROL_HEIGHT;
        boolean playlist = settings.mode() != Mode.VANILLA;
        int buttonWidth = playlist ? Math.min(Theme.DONE_WIDTH, (contentWidth - Theme.PADDING * 2 - Theme.GAP) / 2) : Theme.DONE_WIDTH;
        if (playlist) addRenderableWidget(AddSongsScreen.button(this, settings, width / 2 - buttonWidth - Theme.GAP / 2, y, buttonWidth));
        addRenderableWidget(Theme.button(playlist ? width / 2 + Theme.GAP / 2 : width / 2 - buttonWidth / 2,
                y, buttonWidth,
                Component.translatable("gui.done"), button -> onClose()));
    }

    @Override public void added() {
        if (basicPanel != null) basicPanel.refreshSongs();
    }

    private void updateTransport() {
        if (settings.mode() == Mode.CUSTOM) {
            customPanel.update();
            return;
        }
        if (settings.mode() == Mode.BASIC) {
            basicPanel.update();
            return;
        }
        controls.update();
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
        Theme.panelHeading(graphics, font, title, left, contentWidth, height, titleRight, titleLine);
        if (settings.mode() == Mode.VANILLA) Theme.divider(graphics, vanillaDividerX, vanillaDividerX + vanillaDividerWidth, vanillaDivider);
        else if (settings.mode() == Mode.BASIC && basicPanel != null) basicPanel.decorate(graphics);
        else if (customPanel != null) customPanel.decorate(graphics);
        updateTransport();
        SUPER_RENDER.invoke(this, graphics, mouseX, mouseY, delta);
    }

    @Override public void tick() {
        if (settings.mode() == Mode.CUSTOM && customPanel != null) customPanel.refresh();
    }

    @Override
    public void removed() {
        minecraft.options.save();
    }

    @Override
    public void onClose() {
        Compat.setScreen(minecraft, parent);
    }
}
