package com.artlu.craftalie.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Words the host added themselves. */
public final class CustomWords {
    private static final List<WordEntry> WORDS = new ArrayList<>();

    private CustomWords() {
    }

    public static List<WordEntry> all() {
        return Collections.unmodifiableList(WORDS);
    }

    public static void clear() {
        WORDS.clear();
    }

    public static void addLoaded(WordEntry entry) {
        WORDS.add(entry);
    }

    /**
     * Parses "Word | Hint" or "Word | Hint | alias, alias" and adds it.
     * Returns the new entry, or throws with a message saying what's wrong.
     */
    public static WordEntry add(String text, WordCategory category, Difficulty difficulty) {
        String[] parts = text.split("\\|");
        if (parts.length < 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalArgumentException("Write it as: word | hint   (for example: Iron Golem | Village)");
        }
        String word = parts[0].trim();
        String hint = parts[1].trim();
        List<String> aliases = new ArrayList<>();
        if (parts.length > 2) {
            for (String alias : parts[2].split(",")) {
                if (!alias.isBlank()) {
                    aliases.add(alias.trim());
                }
            }
        }
        if (word.length() > 32 || hint.length() > 32) {
            throw new IllegalArgumentException("Keep the word and hint under 32 characters each.");
        }
        if (normalize(word).isEmpty() || normalize(hint).isEmpty()) {
            throw new IllegalArgumentException("The word and hint need some letters in them.");
        }
        WordEntry entry = new WordEntry(word, hint, category, difficulty, List.copyOf(aliases));
        String h = normalize(hint);
        for (String spelling : entry.spellings()) {
            String s = normalize(spelling);
            if (!s.isEmpty() && (s.contains(h) || h.contains(s))) {
                throw new IllegalArgumentException(
                        "The hint can't be part of the word (or contain it), or it gives the word away.");
            }
        }
        WordEntry existing = WordList.find(word);
        if (existing != null) {
            throw new IllegalArgumentException("\"" + existing.word() + "\" is already in the word list.");
        }
        WORDS.add(entry);
        return entry;
    }

    /** Removes the custom word matching this text (or one of its aliases). */
    public static WordEntry remove(String text) {
        for (int i = 0; i < WORDS.size(); i++) {
            if (WORDS.get(i).matches(text)) {
                return WORDS.remove(i);
            }
        }
        return null;
    }

    /** Swaps an entry for an edited copy (used to change difficulty from the menu). */
    public static void replace(WordEntry old, WordEntry updated) {
        int i = WORDS.indexOf(old);
        if (i >= 0) {
            WORDS.set(i, updated);
        }
    }

    static String normalize(String text) {
        return WordEntry.normalize(text);
    }
}
