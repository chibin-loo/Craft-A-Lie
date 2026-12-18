package com.artlu.craftalie.game;

import java.util.EnumSet;
import java.util.Set;

public final class GameSettings {
    public enum PickaxeMode {
        SILK_TOUCH, REGULAR, BOTH
    }

    public enum ImposterClue {
        HINT, CATEGORY, BOTH
    }

    /** Free talk: everyone shares at once. Turns: one at a time, in a random order. */
    public enum MeetingOrder {
        FREE, TURNS
    }

    /** Standard: built from the kit settings. Custom: whatever the host put in the kit editor. */
    public enum KitMode {
        STANDARD, CUSTOM
    }

    public enum WordSource {
        BUILT_IN, CUSTOM, BOTH
    }

    // Players & timing
    public static int minPlayers;
    public static int gatherSeconds;
    public static int meetingSeconds;
    public static MeetingOrder meetingOrder;
    public static int voteSeconds;
    public static int guessSeconds;
    public static int totalRounds;
    public static boolean soundsEnabled;
    /** Hosts carry the Craft-A-Lie star between games too (it opens settings). */
    public static boolean hostStar;

    /**
     * Where everyone gathers for show & tell (overworld, ground level is found
     * automatically). Part of setting up the world, so "reset to defaults"
     * leaves it alone.
     */
    public static int meetingX = 0;
    public static int meetingZ = 0;

    // Words
    public static ImposterClue imposterClue;
    public static WordSource wordSource;
    public static final Set<WordCategory> enabledCategories = EnumSet.noneOf(WordCategory.class);
    public static final Set<Difficulty> enabledDifficulties = EnumSet.noneOf(Difficulty.class);

    // Kit
    public static KitMode kitMode;
    public static boolean keepKitOnDeath;
    public static boolean clearInventoryOnGameStart;
    public static PickaxeMode pickaxeMode;
    public static boolean giveSword;
    public static boolean giveAxe;
    public static boolean giveShovel;
    public static int efficiencyLevel;
    public static boolean unbreakableTools;
    public static boolean giveElytra;
    public static int rocketCount;
    public static int foodCount;
    public static boolean refreshRocketsEachRound;
    public static boolean allowPvp;

    static {
        resetToDefaults();
    }

    private GameSettings() {
    }

    /**
     * The one place the default values live. Custom words, the custom kit and
     * the host list are separate and are not touched by this.
     */
    public static void resetToDefaults() {
        minPlayers = 3;
        gatherSeconds = 300;
        meetingSeconds = 180;
        meetingOrder = MeetingOrder.FREE;
        voteSeconds = 45;
        guessSeconds = 30;
        totalRounds = 2;
        soundsEnabled = true;
        hostStar = true;

        imposterClue = ImposterClue.HINT;
        wordSource = WordSource.BOTH;
        enabledCategories.clear();
        enabledCategories.addAll(EnumSet.allOf(WordCategory.class));
        enabledDifficulties.clear();
        enabledDifficulties.addAll(EnumSet.allOf(Difficulty.class));

        kitMode = KitMode.STANDARD;
        keepKitOnDeath = true;
        clearInventoryOnGameStart = true;
        pickaxeMode = PickaxeMode.BOTH;
        giveSword = true;
        giveAxe = true;
        giveShovel = true;
        efficiencyLevel = 3;
        unbreakableTools = true;
        giveElytra = true;
        rocketCount = 2;
        foodCount = 64;
        refreshRocketsEachRound = true;
        allowPvp = false;
    }
}
