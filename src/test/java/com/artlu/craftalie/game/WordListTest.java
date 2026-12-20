package com.artlu.craftalie.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WordListTest {
    @BeforeEach
    @AfterEach
    void reset() {
        GameSettings.resetToDefaults();
        CustomWords.clear();
    }

    private static String norm(String text) {
        return CustomWords.normalize(text);
    }

    // ---------- The built-in data ----------

    /** The README's word table should match the list. */
    @Test
    void countsMatchTheReadme() {
        assertEquals(145, WordList.builtIn().size());
        int[][] expected = {
                // easy, medium, hard
                { 16, 14, 11 }, // item
                { 14, 12, 9 }, // block
                { 13, 17, 17 }, // mob
                { 8, 10, 4 }, // mechanic
        };
        WordCategory[] categories = { WordCategory.ITEM, WordCategory.BLOCK, WordCategory.MOB,
                WordCategory.MECHANIC };
        Difficulty[] difficulties = { Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD };
        for (int c = 0; c < categories.length; c++) {
            for (int d = 0; d < difficulties.length; d++) {
                assertEquals(expected[c][d], WordList.count(categories[c], difficulties[d]),
                        categories[c] + " / " + difficulties[d]);
            }
        }
    }

    /** Every word and alias should mean exactly one word, or a guess could match the wrong one. */
    @Test
    void noSpellingBelongsToTwoWords() {
        List<String> clashes = new ArrayList<>();
        for (WordEntry entry : WordList.builtIn()) {
            for (String spelling : entry.spellings()) {
                for (String form : List.of(spelling, spelling + "s")) {
                    for (WordEntry other : WordList.builtIn()) {
                        if (other != entry && other.matches(form)) {
                            clashes.add(form + " (" + entry.word() + " and " + other.word() + ")");
                        }
                    }
                }
            }
        }
        assertTrue(clashes.isEmpty(), "Shared spellings: " + clashes);
    }

    @Test
    void everySpellingMatchesItsOwnWord() {
        for (WordEntry entry : WordList.builtIn()) {
            for (String spelling : entry.spellings()) {
                assertTrue(entry.matches(spelling), spelling);
                assertSame(entry, WordList.find(spelling), spelling);
            }
        }
    }

    /** A hint must never be one of the words, or the imposter could just say it. */
    @Test
    void noHintIsAWord() {
        List<String> bad = new ArrayList<>();
        for (WordEntry entry : WordList.builtIn()) {
            WordEntry match = WordList.find(entry.hint());
            if (match != null) {
                bad.add(entry.word() + " has hint " + entry.hint() + ", which is the word " + match.word());
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /** The hint shouldn't give its own word away, in either direction. */
    @Test
    void noHintGivesItsWordAway() {
        List<String> bad = new ArrayList<>();
        for (WordEntry entry : WordList.builtIn()) {
            String hint = norm(entry.hint());
            List<String> spellings = new ArrayList<>(entry.aliases());
            spellings.add(entry.word());
            for (String spelling : spellings) {
                String s = norm(spelling);
                if (s.contains(hint) || hint.contains(s)) {
                    bad.add(entry.word() + " / " + spelling + " / hint " + entry.hint());
                }
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void everyEntryIsFilledIn() {
        for (WordEntry entry : WordList.builtIn()) {
            assertFalse(entry.word().isBlank());
            assertFalse(entry.hint().isBlank(), entry.word());
            assertNotNull(entry.category(), entry.word());
            assertNotNull(entry.difficulty(), entry.word());
            assertTrue(entry.word().length() <= 32 && entry.hint().length() <= 32, entry.word());
        }
    }

    /** README: "most hints are shared by several words". */
    @Test
    void mostHintsAreShared() {
        Map<String, Integer> uses = new HashMap<>();
        for (WordEntry entry : WordList.builtIn()) {
            uses.merge(entry.hint().toLowerCase(Locale.ROOT), 1, Integer::sum);
        }
        long shared = uses.values().stream().filter(n -> n > 1).count();
        assertTrue(shared * 2 > uses.size(), "Only " + shared + " of " + uses.size() + " hints are shared");
        Set<String> single = new HashSet<>();
        uses.forEach((hint, n) -> {
            if (n == 1) {
                single.add(hint);
            }
        });
        System.out.println("Hints used by only one word: " + single);
    }

    @Test
    void readmeExamplesWork() {
        assertEquals("Golden Apple", WordList.find("gapple").word());
        assertEquals("Wolf", WordList.find("dog").word());
        assertEquals("Experience", WordList.find("xp").word());
        for (String word : List.of("Bed", "Zombie", "Skeleton", "Spider", "Sleeping")) {
            assertEquals("Night", WordList.find(word).hint(), word);
        }
    }

    // ---------- Picking a word ----------

    @Test
    void randomOnlyPicksAllowedWords() {
        GameSettings.enabledCategories.clear();
        GameSettings.enabledCategories.add(WordCategory.MOB);
        GameSettings.enabledDifficulties.clear();
        GameSettings.enabledDifficulties.add(Difficulty.HARD);
        assertEquals(17, WordList.allowedCount());
        Random random = new Random(1);
        for (int i = 0; i < 500; i++) {
            WordEntry entry = WordList.random(random);
            assertEquals(WordCategory.MOB, entry.category());
            assertEquals(Difficulty.HARD, entry.difficulty());
        }
    }

    @Test
    void randomUsesTheWholePoolWhenNothingIsAllowed() {
        GameSettings.enabledCategories.clear();
        assertEquals(0, WordList.allowedCount());
        assertNotNull(WordList.random(new Random(2)));
    }

    @Test
    void customOnlyPicksCustomWords() {
        GameSettings.wordSource = GameSettings.WordSource.CUSTOM;
        WordEntry creaking = CustomWords.add("Creaking | Pale garden", WordCategory.MOB, Difficulty.HARD);
        assertEquals(1, WordList.allowedCount());
        Random random = new Random(3);
        for (int i = 0; i < 20; i++) {
            assertSame(creaking, WordList.random(random));
        }
    }

    @Test
    void customOnlyWithNoWordsFallsBackToBuiltIn() {
        GameSettings.wordSource = GameSettings.WordSource.CUSTOM;
        assertTrue(WordList.pool().isEmpty());
        assertTrue(WordList.builtIn().contains(WordList.random(new Random(4))));
    }

    @Test
    void bothMixesCustomWordsIn() {
        CustomWords.add("Creaking | Pale garden", WordCategory.MOB, Difficulty.HARD);
        assertEquals(146, WordList.pool().size());
        GameSettings.wordSource = GameSettings.WordSource.BUILT_IN;
        assertEquals(145, WordList.pool().size());
        assertEquals("Creaking", WordList.find("creaking").word()); // still found for duplicate checks
    }

    @Test
    void everyWordCanComeUp() {
        Set<String> seen = new HashSet<>();
        Random random = new Random(5);
        for (int i = 0; i < 20_000; i++) {
            seen.add(WordList.random(random).word());
        }
        assertEquals(WordList.builtIn().size(), seen.size());
    }
}
