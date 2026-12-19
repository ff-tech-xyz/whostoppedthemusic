package xyz.pyrehaven.whostoppedthemusic.ui.widget;

/**
 * How the editor words a song's share of its list: "plays about 9% of the time". Never says
 * 0% for a song that can play, or 100% for one that shares the list. Game-independent.
 */
public record WeightChance(Kind kind, int weight, int percent) {
    public enum Kind { ABOUT, LESS_THAN_ONE, MORE_THAN_99 }

    public static WeightChance of(int weight, int total) {
        if (total <= 0) return new WeightChance(Kind.ABOUT, weight, 0);
        double share = weight * 100.0 / total;
        if (weight > 0 && share < 1) return new WeightChance(Kind.LESS_THAN_ONE, weight, 1);
        if (weight < total && share > 99) return new WeightChance(Kind.MORE_THAN_99, weight, 99);
        return new WeightChance(Kind.ABOUT, weight, (int) Math.round(share));
    }

    /** Translation key under whostoppedthemusic. */
    public String key() {
        return switch (kind) {
            case ABOUT -> "weight_chance";
            case LESS_THAN_ONE -> "weight_chance_low";
            case MORE_THAN_99 -> "weight_chance_high";
        };
    }
}
