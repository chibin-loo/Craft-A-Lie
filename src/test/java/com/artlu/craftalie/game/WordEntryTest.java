package com.artlu.craftalie.game;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class WordEntryTest {
    private final WordEntry goldenApple = new WordEntry("Golden Apple", "Healing", WordCategory.ITEM,
            Difficulty.MEDIUM, List.of("gapple", "gold apple"));
    private final WordEntry bow = new WordEntry("Bow", "Combat", WordCategory.ITEM, Difficulty.EASY, List.of());
    private final WordEntry flint = new WordEntry("Flint and Steel", "Fire", WordCategory.ITEM, Difficulty.EASY,
            List.of("flint & steel"));

    @Test
    void ignoresCaseSpacesDashesAndUnderscores() {
        assertTrue(goldenApple.matches("golden apple"));
        assertTrue(goldenApple.matches("GOLDENAPPLE"));
        assertTrue(goldenApple.matches("  Golden-Apple  "));
        assertTrue(goldenApple.matches("golden_apple"));
    }

    @Test
    void acceptsAliases() {
        assertTrue(goldenApple.matches("Gapple"));
        assertTrue(goldenApple.matches("gold apple"));
        assertTrue(flint.matches("Flint & Steel"));
    }

    @Test
    void rejectsOtherWords() {
        assertFalse(goldenApple.matches("apple"));
        assertFalse(goldenApple.matches("golden carrot"));
        assertFalse(goldenApple.matches(""));
        assertFalse(bow.matches("crossbow"));
    }

    /** Many built-in words list their plural as an alias, so every word should accept it. */
    @Test
    void acceptsPlurals() {
        assertTrue(bow.matches("bows"));
        assertTrue(goldenApple.matches("golden apples"));
        assertTrue(goldenApple.matches("gapples"));
    }

    /** "Spider!" or "it's the warden." shouldn't lose the game on punctuation. */
    @Test
    void ignoresPunctuation() {
        assertTrue(bow.matches("Bow!"));
        assertTrue(bow.matches("bow."));
        assertTrue(goldenApple.matches("\"golden apple\""));
    }
}
