package xyz.pyrehaven.whostoppedthemusic.music;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The songs that are fading out while the current song plays on, independent of Minecraft.
 *
 * A crossfade hands the playing song to the mixer ({@link #handOff}); its channel keeps playing
 * while its level goes down, and the director starts the next song straight away, so both are
 * heard together. A finished or vanished tail is stopped and forgotten. At most
 * {@link #MAX_FADING} tails play at once: a newer hand-off stops the oldest tail first.
 */
public final class FadeMixer<T> {
    public static final int MAX_FADING = 3;

    private final Function<T, Fade> fade;
    private final Predicate<T> alive;
    private final Consumer<T> stop;
    private final List<T> fading = new ArrayList<>();

    /**
     * @param fade  the song's fade level
     * @param alive whether the song's channel still plays (a song can end by itself mid-fade)
     * @param stop  stops the song's channel
     */
    public FadeMixer(Function<T, Fade> fade, Predicate<T> alive, Consumer<T> stop) {
        this.fade = fade;
        this.alive = alive;
        this.stop = stop;
    }

    /** Songs fading out right now, oldest first. */
    public List<T> fading() { return List.copyOf(fading); }

    public boolean contains(T song) { return fading.contains(song); }

    /** Starts fading {@code outgoing} out from its current level; it keeps playing until silent. */
    public void handOff(T outgoing, int ticks) {
        if (fading.contains(outgoing)) return;
        while (fading.size() >= MAX_FADING) stop.accept(fading.removeFirst());
        fade.apply(outgoing).fadeOut(ticks);
        fading.add(outgoing);
    }

    /** Forgets {@code song} without stopping it (its channel already failed or stopped). */
    public void remove(T song) { fading.remove(song); }

    /** Stops every fading song at once. */
    public void cut() {
        if (fading.isEmpty()) return;
        var tails = List.copyOf(fading);
        fading.clear();
        tails.forEach(stop);
    }

    /**
     * One tick: fading songs go down (and stop when silent), {@code current} goes up if it is
     * fading in and not {@code held}. Returns whether any level changed, so the caller knows to
     * push the new volumes to the sound engine.
     */
    public boolean tick(T current, boolean held) {
        boolean changed = false;
        for (var iterator = fading.iterator(); iterator.hasNext(); ) {
            var song = iterator.next();
            if (!alive.test(song)) {
                iterator.remove();
                continue;
            }
            changed |= fade.apply(song).tick();
            if (fade.apply(song).silent()) {
                iterator.remove();
                stop.accept(song);
            }
        }
        if (current != null && !held && !fading.contains(current)) changed |= fade.apply(current).tick();
        return changed;
    }
}
