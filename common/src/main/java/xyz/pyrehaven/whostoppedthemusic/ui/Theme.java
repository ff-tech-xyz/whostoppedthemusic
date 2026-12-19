package xyz.pyrehaven.whostoppedthemusic.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

/** Shared sizes, colours (see {@link Palette}) and drawing for every Who Stopped The Music screen. */
public final class Theme {
    public static final int ORANGE = Palette.ORANGE;
    public static final int BLUE = Palette.BLUE;
    public static final int GLOW = Palette.GLOW;
    public static final int EDGE = Palette.EDGE;
    public static final int HOVER = Palette.GLOW;
    public static final int MUTED = Palette.MUTED;
    public static final int BACKGROUND = Palette.BACKGROUND;
    public static final int CARD = Palette.CARD;
    public static final int RAISED = Palette.RAISED;
    public static final int DIVIDER = Palette.DIVIDER;
    public static final int TEXT = Palette.TEXT;

    public static final int SCENARIO_ROW = 34;
    public static final int LIBRARY_ROW = 24;
    /** One song per line in the Basic picker and Add music: [pick] [name] [play/remove]. */
    public static final int COMPACT_ROW = 24;
    /** Left edge of a scenario row (blue), orange when the row is playing. */
    public static final int ROW_EDGE = 3;
    public static final int CASE_SPINE = 7;
    public static final int CASSETTE_WIDTH = 190;
    public static final int CASSETTE_HEIGHT = 100;
    public static final int DRAG_WIDTH = CASSETTE_WIDTH;
    public static final int DRAG_HEIGHT = CASSETTE_HEIGHT;
    public static final int INSERT_MILLIS = 260;

    public static final int EDITOR_BACK_WIDTH = 48;
    public static final int INTEGER_LENGTH = 11;
    public static final int PRIORITY_LABEL_WIDTH = 60;
    public static final int TOGGLE_WIDTH = 26;
    public static final int TOGGLE_HEIGHT = 12;
    public static final int POPUP_WIDTH = 196;
    public static final int POPUP_HEIGHT = 62;
    public static final int ARTIST = Palette.ARTIST;
    public static final int SPINDLE = Palette.SPINDLE;
    public static final long REEL_PERIOD_NANOS = 2_000_000_000L;
    public static final int LABEL_PADDING = 3;
    public static final int LABEL_LINE_GAP = 2;
    public static final int MENU_BUTTON_WIDTH = 200;
    public static final int MENU_FOOTER = 28;
    public static final int NOTE_RISE = 24;
    public static final int NOTE_COUNT = 3;
    public static final long NOTE_PERIOD_NANOS = 1_800_000_000L;
    public static final int SMALL_REEL = 6;
    public static final int REEL_WIDTH_DIVISOR = 24;
    public static final int LABEL_MIN_TAPE_HEIGHT = 34;
    public static final int MARGIN = 8;
    public static final int PADDING = 12;
    public static final int GAP = 6;
    public static final int LINE = 12;
    public static final int BORDER = 1;
    public static final int ACCENT = 2;
    public static final int CONTROL_HEIGHT = 20;
    public static final int ROW = CONTROL_HEIGHT + GAP;
    public static final int EDITOR_CONTROLS = ROW * 2 + LINE;
    public static final int EDITOR_DETAIL = ROW * 2 + LINE;
    public static final int MISSING_OVERLAY = 0x66737373;
    public static final int MAX_WIDTH = 600;
    public static final int DONE_WIDTH = 120;
    /** First content row, below the header (title and mode tabs). */
    public static final int BASIC_TOP = 38;
    /** Mode tabs and editor header controls sit on this row, under the orange bar. */
    public static final int HEADER_Y = MARGIN + 4;
    public static final int TAB_PADDING = 8;
    public static final int SEARCH_LIMIT = 100;
    public static final int BASIC_PLAYER_MIN = 122;
    public static final int BASIC_PLAYER_MAX = 210;
    public static final int BASIC_VOLUME_SPACE = 30;

    public static final double SCROLL_RESPONSE_MS = 65.0;
    public static final int SCROLL_MAX_FRAME_MS = 100;
    public static final double SCROLL_EPSILON = 0.1;
    public static final int TRACK_SIDE_CONTROLS_MIN = 180;
    public static final int VOLUME_HEIGHT = 120;
    public static final int BASIC_FOOTER_SPACE = MARGIN + CONTROL_HEIGHT + GAP * 2;
    public static final int TRACK_HEIGHT = 100;
    public static final int TRACK_HEADER_HEIGHT = 18;
    public static final int TRACK_PLAY_WIDTH = 24;
    public static final int TRACK_REMOVE_WIDTH = 64;
    public static final int IMPORT_HEADER_ROWS = 2;
    public static final int TRACK_SCROLLBAR_SPACE = 10;
    public static final int TRACK_TEXT_GAP = 4;
    public static final int TRANSPORT_RADIUS = 4;
    public static final int TRANSPORT_BAR = 2;
    public static final int BASIC_STOP_WIDTH = 44;
    public static final int PAUSE_NEXT_WIDTH = 28;
    public static final int PAUSE_NEXT_GAP = 4;
    public static final int VANILLA_NARROW_THRESHOLD = 360;
    public static final int VANILLA_CONTROLS_WIDTH = 170;
    public static final int VANILLA_TOP = 44;

    private Theme() {
    }

    public static Font font() { return Minecraft.getInstance().font; }

    public static MutableComponent text(String key, Object... args) {
        return Component.translatable("whostoppedthemusic." + key, args);
    }

    public static void panel(GuiGraphicsExtractor graphics, int left, int width, int height) {
        graphics.fill(left, MARGIN, left + width, height - MARGIN, CARD);
    }

    public static void panelHeading(GuiGraphicsExtractor graphics, Font font, Component title, int left, int width, int height) {
        panelHeading(graphics, font, title, left, width, height, left + width - PADDING, null);
    }

    /**
     * The panel, the orange brand bar, the title (clipped to {@code titleRight}, scrolling on
     * hover) and a hairline under the header row.
     */
    public static void panelHeading(GuiGraphicsExtractor graphics, Font font, Component title, int left, int width, int height,
                                    int titleRight, OverflowText line) {
        panel(graphics, left, width, height);
        graphics.fill(left, MARGIN, left + width, MARGIN + ACCENT, ORANGE);
        int titleY = HEADER_Y + (CONTROL_HEIGHT - font.lineHeight) / 2 + BORDER;
        // A clipped title looks broken: narrow screens get the short one.
        if (font.width(title) > titleRight - left - PADDING) title = text("screen.title_short");
        if (line == null) graphics.text(font, title, left + PADDING, titleY, TEXT);
        else line.draw(graphics, font, title, left + PADDING, titleRight, titleY, TEXT, false, true, false);
        graphics.fill(left + PADDING, BASIC_TOP - GAP / 2 - BORDER, left + width - PADDING, BASIC_TOP - GAP / 2, DIVIDER);
    }

    /** Draws a hairline between two areas of a panel. */
    public static void divider(GuiGraphicsExtractor graphics, int left, int right, int y) {
        graphics.fill(left, y, right, y + BORDER, DIVIDER);
    }

    public static Button button(int x, int y, int width, Component label, Button.OnPress action) {
        return captionButton(x, y, width, null, label, action);
    }

    public static Captioned captionButton(int x, int y, int width, Component caption, Component description, Button.OnPress action) {
        var button = new Captioned(x, y, width, caption, description, action);
        button.setTooltip(Tooltip.create(description));
        return button;
    }

    /** A framed button whose face (caption) can differ from its name, which stays in tooltip and narration. */
    public static final class Captioned extends Button {
        private final OverflowText line = new OverflowText();
        private Component caption;

        private Captioned(int x, int y, int width, Component caption, Component description, Button.OnPress action) {
            super(x, y, width, CONTROL_HEIGHT, description, action, DEFAULT_NARRATION);
            this.caption = caption;
        }

        /** Null shows the name itself. */
        public void face(Component value) { caption = value; }

        @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
            extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
        }
        @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            scenarioContents(graphics, this, caption == null ? getMessage() : caption, line, getX() + GAP, getRight() - GAP);
        }
    }

    public static void scenarioContents(GuiGraphicsExtractor graphics, Button button, Component label, OverflowText line, int left, int right) {
        buttonFrame(graphics, button);
        var font = Minecraft.getInstance().font;
        int inset = Math.max(0, (right - left - font.width(label)) / 2);
        line.draw(graphics, font, label, left + inset, right,
                button.getY() + (button.getHeight() - font.lineHeight) / 2 + BORDER, button.active ? TEXT : MUTED, false, false, button.isHovered());
    }

    /** Hover or keyboard focus: the same instant glow for both (Doherty threshold). */
    public static boolean hot(net.minecraft.client.gui.components.AbstractWidget widget) {
        return widget.active && (widget.isHovered() || widget.isFocused());
    }

    public static EditBox search(Font font) {
        return search(font, Component.translatable("whostoppedthemusic.search"));
    }

    public static EditBox search(Font font, Component text) {
        var search = new EditBox(font, 0, 0, CONTROL_HEIGHT, CONTROL_HEIGHT, text);
        search.setHint(text);
        search.setMaxLength(SEARCH_LIMIT);
        return search;
    }

    /**
     * A pixel pill switch. On: filled orange, knob right. Off: an empty pill outlined in EDGE
     * (3:1 on every surface), knob left. Knob position tells the state without colour.
     */
    public static void toggle(GuiGraphicsExtractor graphics, int x, int y, boolean on, boolean focused) {
        int radius = TOGGLE_HEIGHT / 2;
        int rim = focused ? HOVER : on ? ORANGE : EDGE;
        for (int row = 0; row < TOGGLE_HEIGHT; row++) {
            int inset = row == 0 || row == TOGGLE_HEIGHT - 1 ? radius / 2 : row == 1 || row == TOGGLE_HEIGHT - 2 ? BORDER : 0;
            graphics.fill(x + inset, y + row, x + TOGGLE_WIDTH - inset, y + row + BORDER, rim);
        }
        for (int row = 1; row < TOGGLE_HEIGHT - 1; row++) {
            int inset = row == 1 || row == TOGGLE_HEIGHT - 2 ? radius / 2 + BORDER : row == 2 || row == TOGGLE_HEIGHT - 3 ? ACCENT : BORDER;
            graphics.fill(x + inset, y + row, x + TOGGLE_WIDTH - inset, y + row + BORDER, on ? ORANGE : BACKGROUND);
        }
        int knobX = x + (on ? TOGGLE_WIDTH - TOGGLE_HEIGHT : 0) + ACCENT;
        graphics.fill(knobX, y + ACCENT, knobX + TOGGLE_HEIGHT - ACCENT * 2, y + TOGGLE_HEIGHT - ACCENT,
                on ? TEXT : ARTIST);
    }

    /**
     * Plain frame: one fill and a 1px border, no stripes or shadows. Hover/focus raises the fill
     * and the border glows. Disabled buttons sink into the background with a quiet border, so
     * they don't look clickable.
     */
    public static void buttonFrame(GuiGraphicsExtractor graphics, Button button) {
        frame(graphics, button.getX(), button.getY(), button.getWidth(), button.getHeight(), button.active, hot(button));
    }

    public static void frame(GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean active, boolean hot) {
        if (!active) {
            graphics.fill(x, y, x + width, y + height, BACKGROUND);
            graphics.outline(x, y, width, height, Palette.SUNKEN_EDGE);
            return;
        }
        graphics.fill(x, y, x + width, y + height, hot ? RAISED : CARD);
        graphics.outline(x, y, width, height, hot ? HOVER : EDGE);
    }

    /**
     * A pixel checkbox (12px box) centred in a {@code size} square. Unpicked: an empty box with
     * an EDGE border. Picked: filled orange with a white check mark, so it reads without colour.
     */
    public static void checkbox(GuiGraphicsExtractor graphics, int x, int y, int size, boolean picked, boolean hot) {
        int box = 12;
        int bx = x + (size - box) / 2;
        int by = y + (size - box) / 2;
        graphics.fill(bx, by, bx + box, by + box, picked ? ORANGE : BACKGROUND);
        graphics.outline(bx, by, box, box, hot ? HOVER : picked ? ORANGE : EDGE);
        if (!picked) return;
        // Two-pixel check mark.
        int[][] marks = {{3, 6}, {4, 7}, {5, 8}, {6, 7}, {7, 6}, {8, 5}, {9, 4}};
        for (int[] m : marks) graphics.fill(bx + m[0] - 1, by + m[1] - 1, bx + m[0] + 1, by + m[1] + 1, TEXT);
    }

    /**
     * One compact list row with a checkbox at its left (Basic songs, group biomes). The whole
     * row is the click target. Picked rows get an orange spine and a check mark; hover and
     * focus glow.
     */
    public static void pickRow(GuiGraphicsExtractor graphics, Button row, boolean picked) {
        boolean hot = hot(row);
        rowBackground(graphics, row.getX(), row.getY(), row.getWidth(), row.getHeight(), picked, hot, false);
        checkbox(graphics, row.getX() + ACCENT, row.getY(), row.getHeight(), picked, false);
    }

    /** Background of a compact row: raised on hover, orange spine when picked, orange frame when playing. */
    public static void rowBackground(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                                     boolean picked, boolean hot, boolean playing) {
        graphics.fill(x, y, x + width, y + height, hot || playing ? RAISED : CARD);
        if (picked) graphics.fill(x, y, x + ACCENT, y + height, ORANGE);
        if (playing) graphics.outline(x, y, width, height, ORANGE);
        else if (hot) graphics.outline(x, y, width, height, HOVER);
        else graphics.fill(x + (picked ? ACCENT : 0), y + height - BORDER, x + width, y + height, DIVIDER);
    }

    /** A centred caption inside a frame (used by buttons that draw their own label). */
    public static void label(GuiGraphicsExtractor graphics, Button button, Component label, OverflowText line, int color) {
        var font = Minecraft.getInstance().font;
        int left = button.getX() + GAP;
        int right = button.getRight() - GAP;
        int inset = Math.max(0, (right - left - font.width(label)) / 2);
        line.draw(graphics, font, label, left + inset, right,
                button.getY() + (button.getHeight() - font.lineHeight) / 2 + BORDER, color, false, false, button.isHovered());
    }
}
