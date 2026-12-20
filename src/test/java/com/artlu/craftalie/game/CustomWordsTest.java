package com.artlu.craftalie.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CustomWordsTest {
    @BeforeEach
    @AfterEach
    void reset() {
        CustomWords.clear();
    }

    private static WordEntry add(String text) {
        return CustomWords.add(text, WordCategory.MOB, Difficulty.HARD);
    }

    @Test
    void addsWordAndHint() {
        WordEntry entry = add("  Snow Golem  |  Cold ");
        assertEquals("Snow Golem", entry.word());
        assertEquals("Cold", entry.hint());
        assertEquals(WordCategory.MOB, entry.category());
        assertEquals(Difficulty.HARD, entry.difficulty());
        assertTrue(entry.aliases().isEmpty());
        assertEquals(1, CustomWords.all().size());
    }

    @Test
    void parsesAliases() {
        WordEntry entry = CustomWords.add("Golden Carrot | Healing | gold carrot, , carrots ", WordCategory.ITEM,
                Difficulty.MEDIUM);
        assertEquals(List.of("gold carrot", "carrots"), entry.aliases());
        assertTrue(entry.matches("Gold Carrot"));
    }

    @Test
    void needsAWordAndAHint() {
        assertThrows(IllegalArgumentException.class, () -> add("Creaking"));
        assertThrows(IllegalArgumentException.class, () -> add("Creaking |   "));
        assertThrows(IllegalArgumentException.class, () -> add(" | Night"));
        assertTrue(CustomWords.all().isEmpty());
    }

    @Test
    void refusesLongText() {
        assertThrows(IllegalArgumentException.class, () -> add("A".repeat(33) + " | Hint"));
        assertThrows(IllegalArgumentException.class, () -> add("Word | " + "B".repeat(33)));
    }

    @Test
    void refusesAHintThatIsPartOfTheWord() {
        assertThrows(IllegalArgumentException.class, () -> add("Iron Golem | iron"));
        assertThrows(IllegalArgumentException.class, () -> add("Snow Golem | Snow-golem"));
    }

    /** A hint that contains the whole word gives it away just as much. */
    @Test
    void refusesAHintThatContainsTheWord() {
        assertThrows(IllegalArgumentException.class, () -> add("Golem | Iron Golem"));
        assertThrows(IllegalArgumentException.class, () -> add("Creaking | Creaking trees"));
    }

    /** Same for a hint that is one of the word's own accepted spellings. */
    @Test
    void refusesAHintThatIsAnAlias() {
        assertThrows(IllegalArgumentException.class, () -> add("Snow Golem | Snowman | snowman, snowmen"));
    }

    @Test
    void refusesDuplicatesOfBuiltInWordsAndAliases() {
        assertThrows(IllegalArgumentException.class, () -> add("Creeper | Boom"));
        assertThrows(IllegalArgumentException.class, () -> add("dog | Pets")); // alias of Wolf
        assertThrows(IllegalArgumentException.class, () -> add("ENDER-PEARL | Teleport"));
    }

    @Test
    void refusesDuplicatesOfCustomWords() {
        add("Creaking | Pale garden");
        assertThrows(IllegalArgumentException.class, () -> add("creaking | Trees"));
        assertEquals(1, CustomWords.all().size());
    }

    @Test
    void removesByWordOrAlias() {
        add("Snow Golem | Cold | snowman");
        assertNull(CustomWords.remove("creeper"));
        WordEntry removed = CustomWords.remove("SNOWMAN");
        assertNotNull(removed);
        assertEquals("Snow Golem", removed.word());
        assertTrue(CustomWords.all().isEmpty());
    }

    @Test
    void replaceSwapsInPlace() {
        WordEntry first = add("Creaking | Pale garden");
        WordEntry second = add("Snow Golem | Cold");
        WordEntry easier = new WordEntry(first.word(), first.hint(), first.category(), Difficulty.EASY,
                first.aliases());
        CustomWords.replace(first, easier);
        assertEquals(List.of(easier, second), CustomWords.all());
    }
}
