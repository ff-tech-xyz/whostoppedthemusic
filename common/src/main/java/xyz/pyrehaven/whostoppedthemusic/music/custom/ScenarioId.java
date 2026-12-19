package xyz.pyrehaven.whostoppedthemusic.music.custom;

import java.util.Locale;
import java.util.Objects;

/**
 * A Custom scenario: a biome, a special situation, or one of the player's own biome groups.
 * Group ids are short stable slugs ("g1"); their display names live in Settings.
 */
public record ScenarioId(Kind kind, String id) implements Comparable<ScenarioId> {
    public enum Kind { BIOME, SPECIAL, GROUP }

    public ScenarioId {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(id);
        switch (kind) {
            case BIOME -> {
                if (!id.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) {
                    throw new IllegalArgumentException("Expected namespaced biome id: " + id);
                }
            }
            case SPECIAL -> {
                Special.valueOf(id.toUpperCase(Locale.ROOT));
                if (!id.equals(id.toLowerCase(Locale.ROOT))) {
                    throw new IllegalArgumentException("Expected lowercase special id: " + id);
                }
            }
            case GROUP -> {
                if (!id.matches("[a-z0-9_-]+")) throw new IllegalArgumentException("Expected group slug: " + id);
            }
        }
    }

    public static ScenarioId biome(String id) { return new ScenarioId(Kind.BIOME, id); }

    public static ScenarioId group(String id) { return new ScenarioId(Kind.GROUP, id); }

    public static ScenarioId parse(String value) {
        if (value.startsWith("special/")) return new ScenarioId(Kind.SPECIAL, value.substring(8));
        if (value.startsWith("group/")) return group(value.substring(6));
        if (value.startsWith("biome/")) {
            String biome = value.substring(6);
            int slash = biome.indexOf('/');
            if (slash > 0) return biome(biome.substring(0, slash) + ":" + biome.substring(slash + 1));
        }
        throw new IllegalArgumentException("Invalid scenario id: " + value);
    }

    public static ScenarioId special(Special special) {
        return new ScenarioId(Kind.SPECIAL, special.name().toLowerCase(Locale.ROOT));
    }

    /** Biomes and groups can have a separate night list; specials can't. */
    public boolean hasDayCycle() { return kind != Kind.SPECIAL; }

    @Override public String toString() {
        return switch (kind) {
            case BIOME -> "biome/" + id.replace(':', '/');
            case SPECIAL -> "special/" + id;
            case GROUP -> "group/" + id;
        };
    }

    @Override public int compareTo(ScenarioId other) { return toString().compareTo(other.toString()); }
}
