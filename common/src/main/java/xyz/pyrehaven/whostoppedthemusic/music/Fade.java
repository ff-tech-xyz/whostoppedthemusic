package xyz.pyrehaven.whostoppedthemusic.music;

/**
 * A linear volume ramp counted in client ticks (20 per second), independent of Minecraft.
 * Each song keeps its own; the sound engine multiplies the song's volume by {@link #level()}.
 */
public final class Fade {
    /** Skipping to another song (Next, Previous, a picked song): the old song fades out over this... */
    public static final int SKIP_OUT_TICKS = 20;
    /** ...while the new one fades in over this, both playing at once. */
    public static final int SKIP_IN_TICKS = 20;
    /** The scenario changes (another biome, weather, night...): the old song fades out over this... */
    public static final int SCENARIO_OUT_TICKS = 50;
    /** ...while the new scenario's song fades in over this, both playing at once. */
    public static final int SCENARIO_IN_TICKS = 40;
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

    /** Down to silence from wherever the level is now. */
    public void fadeOut(int ticks) {
        step = -level / Math.max(1, ticks);
        if (step == 0) step = -1;
    }

    /** Up to full volume, starting from {@link #START}. */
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
