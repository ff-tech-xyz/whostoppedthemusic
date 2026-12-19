package xyz.pyrehaven.whostoppedthemusic.ui;

/**
 * The V3 colours, with no game code so the contrast rules can be unit-tested.
 *
 * PyreHaven blue and orange each have one job. Blue is structure: frames, borders, cassette
 * shells, reels, slider tracks, and it glows on hover/focus. Orange means "on, picked or
 * playing", plus the one brand bar at the top of a screen and the cassette label stripe.
 *
 * WCAG 2.2: text is at least 4.5:1 against the surface it sits on (1.4.3), and the boundary of
 * every control and its states at least 3:1 (1.4.11). Nothing is told by colour alone (1.4.1):
 * picked rows also get a check mark, the playing row bold text and "playing", the active tab
 * an underline and bold text, disabled controls a sunken frame.
 */
public final class Palette {
    // Brand.
    public static final int ORANGE = 0xFFE46011;
    /** The cassette shell's blue. A fill only: on the dark surfaces it is under 3:1, so it never marks a boundary. */
    public static final int BLUE = 0xFF27607C;
    /** Hover/focus glow, the reels and the playing spindles' frame. */
    public static final int GLOW = 0xFF4FA8D8;
    /** Every control border and the off-switch outline: lighter than BLUE so boundaries pass 3:1. */
    public static final int EDGE = 0xFF3D7EA0;

    // Surfaces, darkest first.
    public static final int BACKGROUND = 0xFF070B10;
    public static final int CARD = 0xFF0E141C;
    /** Rows and hovered controls: a step up from CARD. */
    public static final int RAISED = 0xFF15222E;
    /** Hairlines between areas (decorative, never a control boundary). */
    public static final int DIVIDER = 0xFF1E2C3A;
    /** Border of a disabled control: deliberately quiet, it isn't clickable (exempt from 1.4.11). */
    public static final int SUNKEN_EDGE = 0xFF1A2531;

    // Text.
    public static final int TEXT = 0xFFF2F4F7;
    /** Secondary text: artists, summaries, hints. */
    public static final int ARTIST = 0xFFB7CADA;
    /** Disabled labels and icons: dimmer than ARTIST but still 4.5:1 on every surface. */
    public static final int MUTED = 0xFF8A9CAE;

    public static final int SPINDLE = 0xFFE04444;

    private Palette() {}

    /** WCAG relative luminance of an ARGB colour (alpha ignored). */
    public static double luminance(int argb) {
        return 0.2126 * channel(argb >> 16) + 0.7152 * channel(argb >> 8) + 0.0722 * channel(argb);
    }

    private static double channel(int value) {
        double c = (value & 0xFF) / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** WCAG contrast ratio between two colours, from 1 to 21. */
    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }
}
