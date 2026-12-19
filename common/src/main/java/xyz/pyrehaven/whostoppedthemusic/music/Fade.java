package xyz.pyrehaven.whostoppedthemusic.music;

/**
 * A linear volume ramp counted in client ticks (20 per second), independent of Minecraft.
 * Each song keeps its own; the sound engine multiplies the song's volume by {@link #level()}.
 */
public final class Fade {
    /** Skipping to another song (Next, Previous, a picked song): a quick crossfade. */
    public static final int SKIP_TICKS = 10;
    /** The scenario changes (another biome, weather, boss...): a slower fade out. */
    public static final int SCENARIO_TICKS = 40;
    /** A song that starts right after a fade comes in over this many ticks. */
    public static final int IN_TICKS = 20;
    /** Fade-ins only follow a fade-out that ended at most this long ago (covers the gap between songs). */
    public static final int CROSSFADE_WINDOW_TICKS = SCENARIO_TICKS + 200;
    /** Starting level of a fade-in. Not 0: a silent start would hide Minecraft's Now Playing toast. */
    public static final float START = 0.05f;

    private float level = 1;
    private float step;

    public float level() { return level; }

    /** Fading out (towards silence). */
    public boolean out() { return step < 0; }

    /** Still changing. */
    public boolean moving() { return step != 0; }

    public boolean silent() { return level <= 0; }

    public void fadeOut(int ticks) {
        step = -level / Math.max(1, ticks);
        if (step == 0) step = -1;
    }

    public void fadeIn(int ticks) {
        level = START;
        step = (1 - START) / Math.max(1, ticks);
    }

    /** Advances one tick; returns whether the level changed. */
    public boolean tick() {
        if (step == 0) return false;
        level = Math.clamp(level + step, 0f, 1f);
        if (level == 0 || level == 1) step = 0;
        return true;
    }

    /** Back to full volume, no ramp. */
    public void reset() {
        level = 1;
        step = 0;
    }
}
