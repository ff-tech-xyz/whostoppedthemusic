package xyz.pyrehaven.whostoppedthemusic.music.custom;

import java.util.Set;
import java.util.stream.Collectors;
import xyz.pyrehaven.whostoppedthemusic.music.Deck;

/**
 * What the music does when Custom's scenario changes, independent of Minecraft.
 *
 * <ul>
 *   <li>Same scenario key (for example two biomes of one group): {@link #KEEP}, the song goes on.</li>
 *   <li>The new scenario interrupts: {@link #CUT}, a sudden switch to its music.</li>
 *   <li>Smooth fades on and a song is audible: {@link #CROSSFADE} to the new scenario's music,
 *       unless the soundtrack didn't really change (same songs, and the playing song is one of
 *       them), then {@link #KEEP}.</li>
 *   <li>Otherwise {@link #KEEP}: the song plays out and the next one comes from the new scenario.</li>
 * </ul>
 */
public enum ScenarioTransition {
    /** Leave the playing song alone. */
    KEEP,
    /** Stop everything at once and start the new scenario's song at full volume (or go silent). */
    CUT,
    /** Fade the playing song out while the new scenario's song fades in (or fade into silence). */
    CROSSFADE;

    /**
     * @param from    the scenario the music last followed, or null before the first one
     * @param to      the scenario that wins now
     * @param fades   Smooth fades is on (and the mode can fade)
     * @param audible a song is playing and not paused
     * @param playing the playing song's id, or null when none
     */
    public static ScenarioTransition plan(Resolution from, Resolution to, boolean fades, boolean audible, String playing) {
        if (from != null && from.key().equals(to.key())) return KEEP;
        if (to.interrupt()) return CUT;
        if (!fades || !audible) return KEEP;
        boolean sameSongs = from != null && ids(from).equals(ids(to));
        boolean stillFits = playing != null && ids(to).contains(playing);
        return sameSongs && stillFits ? KEEP : CROSSFADE;
    }

    private static Set<String> ids(Resolution resolution) {
        return resolution.entries().stream().map(Deck.Entry::id).collect(Collectors.toSet());
    }
}
