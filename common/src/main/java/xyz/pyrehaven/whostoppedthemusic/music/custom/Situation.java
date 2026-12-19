package xyz.pyrehaven.whostoppedthemusic.music.custom;

import java.util.Objects;
import java.util.Set;

/**
 * Camera-block environment plus player abilities/underwater and screen/dragon flags.
 * {@code night} is Minecraft's own "dark outside" test for the current dimension
 * ({@code Level.isDarkOutside()}): dusk to dawn in dimensions with a day cycle, never in the
 * Nether or the End.
 */
public record Situation(boolean credits, boolean menu, boolean boss, boolean creative,
                        boolean underWater, ScenarioId biome, Set<String> biomeTags,
                        int cameraY, boolean canSeeSky, boolean exposedToRain,
                        boolean raining, boolean thundering, Precipitation precipitation, boolean night) {
    public enum Precipitation { RAIN, SNOW, NONE }

    /** A daytime situation (the pre-3.0 shape). */
    public Situation(boolean credits, boolean menu, boolean boss, boolean creative,
                     boolean underWater, ScenarioId biome, Set<String> biomeTags,
                     int cameraY, boolean canSeeSky, boolean exposedToRain,
                     boolean raining, boolean thundering, Precipitation precipitation) {
        this(credits, menu, boss, creative, underWater, biome, biomeTags, cameraY, canSeeSky, exposedToRain,
                raining, thundering, precipitation, false);
    }

    public Situation {
        biomeTags = Set.copyOf(biomeTags);
        Objects.requireNonNull(precipitation);
        if (biome != null && biome.kind() != ScenarioId.Kind.BIOME) {
            throw new IllegalArgumentException("Expected biome scenario");
        }
        if (!credits && !menu) Objects.requireNonNull(biome, "In-world situation needs a biome");
    }
}
