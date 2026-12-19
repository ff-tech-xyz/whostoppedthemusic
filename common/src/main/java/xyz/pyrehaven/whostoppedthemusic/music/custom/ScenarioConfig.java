package xyz.pyrehaven.whostoppedthemusic.music.custom;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import xyz.pyrehaven.whostoppedthemusic.JukeboxSetting;
import xyz.pyrehaven.whostoppedthemusic.music.Deck;

/**
 * Effective settings after defaults/overrides; persistence remains owned by Settings.
 * {@code nightSongs} is null when the scenario has no night list: its day {@code songs} then play
 * at night too. An empty night list means deliberate silence at night, like an empty day list.
 */
public record ScenarioConfig(int priority, boolean active, boolean interrupt, Frequency frequency,
                             JukeboxSetting jukebox, boolean mustBeOutside, int yLevel,
                             List<Deck.Entry> songs, List<Deck.Entry> nightSongs) {
    // Kept game-independent; the playback adapter maps these values to vanilla MusicFrequency.
    public enum Frequency { DEFAULT, FREQUENT, CONSTANT }

    /** A scenario without a night list (the pre-3.0 shape). */
    public ScenarioConfig(int priority, boolean active, boolean interrupt, Frequency frequency,
                          JukeboxSetting jukebox, boolean mustBeOutside, int yLevel, List<Deck.Entry> songs) {
        this(priority, active, interrupt, frequency, jukebox, mustBeOutside, yLevel, songs, null);
    }

    public ScenarioConfig withFrequency(Frequency value) {
        return new ScenarioConfig(priority, active, interrupt, value, jukebox, mustBeOutside, yLevel, songs, nightSongs);
    }

    public ScenarioConfig withJukebox(JukeboxSetting value) {
        return new ScenarioConfig(priority, active, interrupt, frequency, value, mustBeOutside, yLevel, songs, nightSongs);
    }

    public ScenarioConfig withActive(boolean value) {
        return new ScenarioConfig(priority, value, interrupt, frequency, jukebox, mustBeOutside, yLevel, songs, nightSongs);
    }

    public ScenarioConfig withPriority(int value) {
        return new ScenarioConfig(value, active, interrupt, frequency, jukebox, mustBeOutside, yLevel, songs, nightSongs);
    }

    public ScenarioConfig withInterrupt(boolean value) {
        return new ScenarioConfig(priority, active, value, frequency, jukebox, mustBeOutside, yLevel, songs, nightSongs);
    }

    public ScenarioConfig withOutside(boolean value) {
        return new ScenarioConfig(priority, active, interrupt, frequency, jukebox, value, yLevel, songs, nightSongs);
    }

    public ScenarioConfig withYLevel(int value) {
        return new ScenarioConfig(priority, active, interrupt, frequency, jukebox, mustBeOutside, value, songs, nightSongs);
    }

    public ScenarioConfig withSongs(List<Deck.Entry> value) {
        return new ScenarioConfig(priority, active, interrupt, frequency, jukebox, mustBeOutside, yLevel, value, nightSongs);
    }

    /** Null clears the night list, so the day songs play at night again. */
    public ScenarioConfig withNightSongs(List<Deck.Entry> value) {
        return new ScenarioConfig(priority, active, interrupt, frequency, jukebox, mustBeOutside, yLevel, songs, value);
    }

    /** The list for one half of the day: {@code night} selects the night list when there is one. */
    public List<Deck.Entry> songs(boolean night) {
        return night && nightSongs != null ? nightSongs : songs;
    }

    /** Replaces the list for one half of the day (the night list when {@code night}). */
    public ScenarioConfig withSongs(boolean night, List<Deck.Entry> value) {
        return night ? withNightSongs(value) : withSongs(value);
    }

    public boolean hasNightSongs() { return nightSongs != null; }

    public ScenarioConfig {
        if (priority < 1 || priority > 10) throw new IllegalArgumentException("priority must be 1–10");
        Objects.requireNonNull(frequency);
        Objects.requireNonNull(jukebox);
        songs = validated(songs);
        nightSongs = nightSongs == null ? null : validated(nightSongs);
    }

    private static List<Deck.Entry> validated(List<Deck.Entry> list) {
        var copy = List.copyOf(list);
        var ids = new HashSet<String>();
        for (var song : copy) {
            if (song.weight() > 100) throw new IllegalArgumentException("scenario weight must be 1–100");
            if (!ids.add(song.id())) throw new IllegalArgumentException("Duplicate song: " + song.id());
        }
        return copy;
    }
}
