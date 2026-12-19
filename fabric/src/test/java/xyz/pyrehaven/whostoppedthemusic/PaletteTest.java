package xyz.pyrehaven.whostoppedthemusic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import xyz.pyrehaven.whostoppedthemusic.ui.Palette;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.WeightChance;

/** The V3 palette meets WCAG 2.2 contrast, and the weight wording stays honest. */
final class PaletteTest {
    private static final int[] SURFACES = {Palette.BACKGROUND, Palette.CARD, Palette.RAISED};

    @Test void contrastMathMatchesWcag() {
        assertEquals(21, Palette.contrast(0xFF000000, 0xFFFFFFFF), 0.01);
        assertEquals(1, Palette.contrast(Palette.CARD, Palette.CARD), 1e-9);
        // The 1.3.2 border colour this release replaces: 2.87:1 on the background, under 3:1.
        assertEquals(2.87, Palette.contrast(Palette.BLUE, Palette.BACKGROUND), 0.01);
    }

    @Test void textIsAtLeast45ToOneOnEverySurface() {
        for (int surface : SURFACES) {
            for (int text : new int[]{Palette.TEXT, Palette.ARTIST, Palette.MUTED, Palette.ORANGE}) {
                assertTrue(Palette.contrast(text, surface) >= 4.5,
                        Integer.toHexString(text) + " on " + Integer.toHexString(surface) + " = " + Palette.contrast(text, surface));
            }
        }
        assertTrue(Palette.contrast(Palette.TEXT, Palette.ORANGE) >= 3, "check mark on an orange box");
    }

    @Test void controlBoundariesAndStatesAreAtLeast3ToOne() {
        for (int surface : SURFACES) {
            for (int edge : new int[]{Palette.EDGE, Palette.GLOW, Palette.ORANGE, Palette.MUTED}) {
                assertTrue(Palette.contrast(edge, surface) >= 3,
                        Integer.toHexString(edge) + " on " + Integer.toHexString(surface) + " = " + Palette.contrast(edge, surface));
            }
        }
    }

    @Test void weightChanceWording() {
        assertEquals(new WeightChance(WeightChance.Kind.ABOUT, 1, 9), WeightChance.of(1, 11));
        assertEquals("weight_chance", WeightChance.of(1, 11).key());
        assertEquals(new WeightChance(WeightChance.Kind.ABOUT, 5, 100), WeightChance.of(5, 5), "alone in its list");
        assertEquals(WeightChance.Kind.LESS_THAN_ONE, WeightChance.of(1, 101).kind(), "never 0% for a song that plays");
        assertEquals("weight_chance_low", WeightChance.of(1, 101).key());
        assertEquals(WeightChance.Kind.MORE_THAN_99, WeightChance.of(100, 101).kind(), "never 100% for a shared list");
        assertEquals("weight_chance_high", WeightChance.of(100, 101).key());
        assertEquals(WeightChance.Kind.ABOUT, WeightChance.of(1, 0).kind(), "no songs: no division by zero");
        assertEquals(50, WeightChance.of(1, 2).percent());
    }
}
