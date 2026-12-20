package com.artlu.craftalie.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record WordEntry(String word, String hint, WordCategory category,
        Difficulty difficulty, List<String> aliases) {

    /**
     * True if a guess matches the word or any alias. Case, spaces, dashes,
     * underscores and punctuation are ignored, and a plural ("bows", "golden
     * apples") counts too.
     */
    public boolean matches(String guess) {
        String g = normalize(guess);
        if (g.isEmpty()) {
            return false;
        }
        for (String spelling : spellings()) {
            String s = normalize(spelling);
            if (!s.isEmpty() && (g.equals(s) || g.equals(s + "s") || g.equals(s + "es"))) {
                return true;
            }
        }
        return false;
    }

    /** The word followed by its aliases. */
    public List<String> spellings() {
        List<String> all = new ArrayList<>(aliases.size() + 1);
        all.add(word);
        all.addAll(aliases);
        return all;
    }

    /** Lower case, letters and digits only: "Flint & Steel!" becomes "flintsteel". */
    static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
