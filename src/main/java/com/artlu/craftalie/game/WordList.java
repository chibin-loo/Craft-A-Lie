package com.artlu.craftalie.game;

import static com.artlu.craftalie.game.Difficulty.EASY;
import static com.artlu.craftalie.game.Difficulty.HARD;
import static com.artlu.craftalie.game.Difficulty.MEDIUM;
import static com.artlu.craftalie.game.WordCategory.BLOCK;
import static com.artlu.craftalie.game.WordCategory.ITEM;
import static com.artlu.craftalie.game.WordCategory.MECHANIC;
import static com.artlu.craftalie.game.WordCategory.MOB;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Every secret word the game can pick.
 *
 * <h2>Difficulty</h2>
 * How hard it is for the crew to find something that fits, in one gather round
 * with the default kit (diamond tools, elytra, a couple of rockets):
 * <ul>
 * <li>EASY: everyone knows it, and something related is a few minutes from
 * almost any spawn.</li>
 * <li>MEDIUM: most players know it, but you need a particular biome, a cave, a
 * village or a short craft to find something.</li>
 * <li>HARD: rare, deep, far away or in another dimension, or it takes real
 * Minecraft knowledge to connect an item to it.</li>
 * </ul>
 * For mobs the crew brings something linked to the mob (leather for Cow, string
 * for Spider), so difficulty is about how easy those links are to find.
 *
 * <h2>Hints</h2>
 * The hint is all the imposter gets (in the default "hint" mode), so:
 * <ul>
 * <li>it's a theme, not a description, so the imposter can bluff;</li>
 * <li>it is never one of the words, and never part of the word it's for;</li>
 * <li>where possible it's shared by several words (Night: Bed, Zombie,
 * Skeleton, Spider, Sleeping), so a caught imposter can't work the word out
 * from the hint alone.</li>
 * </ul>
 * Extra strings after the difficulty are other spellings accepted when the
 * imposter guesses.
 */
public final class WordList {
    private static final List<WordEntry> WORDS = List.of(
            // ---------- Items ----------
            w("Bread", "Food", ITEM, EASY, "loaf"),
            w("Bow", "Combat", ITEM, EASY),
            w("Shield", "Combat", ITEM, EASY),
            w("Map", "Exploration", ITEM, EASY, "maps"),
            w("Book", "Library", ITEM, EASY, "books"),
            w("Fishing Rod", "Water", ITEM, EASY, "rod", "fishing pole"),
            w("Bucket", "Water", ITEM, EASY, "buckets"),
            w("Boat", "Water", ITEM, EASY, "raft"),
            w("Flint and Steel", "Fire", ITEM, EASY, "flint & steel", "flint n steel", "lighter"),
            w("Painting", "Decoration", ITEM, EASY, "paintings"),
            w("Item Frame", "Decoration", ITEM, EASY, "frame", "item frames"),
            w("Egg", "Farm animals", ITEM, EASY, "eggs"),
            w("Apple", "Trees", ITEM, EASY, "apples"),
            w("Wheat", "Crops", ITEM, EASY),
            w("Iron Ingot", "Caves", ITEM, EASY, "iron", "iron ingots"),
            w("Coal", "Fuel", ITEM, EASY, "charcoal"),

            w("Compass", "Exploration", ITEM, MEDIUM),
            w("Clock", "Time", ITEM, MEDIUM, "watch"),
            w("Saddle", "Riding", ITEM, MEDIUM),
            w("Shears", "Farm animals", ITEM, MEDIUM),
            w("Lead", "Pets", ITEM, MEDIUM, "leash"),
            w("Crossbow", "Combat", ITEM, MEDIUM),
            w("Golden Apple", "Healing", ITEM, MEDIUM, "gapple", "golden apples", "gold apple"),
            w("Potion", "Magic", ITEM, MEDIUM, "potions"),
            w("Minecart", "Travel", ITEM, MEDIUM, "cart"),
            w("Bundle", "Storage", ITEM, MEDIUM, "bundles"),
            w("Cookie", "Sweet", ITEM, MEDIUM, "cookies"),
            w("Honey Bottle", "Sweet", ITEM, MEDIUM, "honey"),
            w("Emerald", "Village", ITEM, MEDIUM, "emeralds"),
            w("Brush", "Ruins", ITEM, MEDIUM),

            w("Ender Pearl", "The End", ITEM, HARD, "pearl", "ender pearls"),
            w("Totem of Undying", "Raiders", ITEM, HARD, "totem"),
            w("Trident", "Ocean", ITEM, HARD),
            w("Name Tag", "Pets", ITEM, HARD),
            w("Spyglass", "Exploration", ITEM, HARD, "telescope"),
            w("Music Disc", "Dungeons", ITEM, HARD, "disc", "record", "music discs"),
            w("Heart of the Sea", "Ocean", ITEM, HARD, "heart of sea"),
            w("Mace", "Heavy", ITEM, HARD),
            w("Wind Charge", "Trials", ITEM, HARD, "wind charges"),
            w("Recovery Compass", "Deep dark", ITEM, HARD),
            w("Goat Horn", "Mountains", ITEM, HARD, "horn"),

            // ---------- Blocks ----------
            w("Crafting Table", "Trees", BLOCK, EASY, "workbench", "crafting bench"),
            w("Furnace", "Cooking", BLOCK, EASY),
            w("Campfire", "Cooking", BLOCK, EASY),
            w("Chest", "Storage", BLOCK, EASY, "chests"),
            w("TNT", "Destruction", BLOCK, EASY, "dynamite"),
            w("Bed", "Night", BLOCK, EASY, "beds"),
            w("Glass", "Houses", BLOCK, EASY, "glass pane"),
            w("Door", "Houses", BLOCK, EASY, "doors"),
            w("Ladder", "Climbing", BLOCK, EASY, "ladders"),
            w("Pumpkin", "Crops", BLOCK, EASY, "pumpkins"),
            w("Torch", "Light", BLOCK, EASY, "torches"),
            w("Wool", "Farm animals", BLOCK, EASY),
            w("Oak Log", "Trees", BLOCK, EASY, "log", "logs", "wood", "oak"),
            w("Cake", "Sweet", BLOCK, EASY),

            w("Cactus", "Desert", BLOCK, MEDIUM, "cacti"),
            w("Anvil", "Heavy", BLOCK, MEDIUM),
            w("Note Block", "Music", BLOCK, MEDIUM),
            w("Jukebox", "Music", BLOCK, MEDIUM),
            w("Obsidian", "Nether", BLOCK, MEDIUM),
            w("Bookshelf", "Library", BLOCK, MEDIUM, "bookshelves"),
            w("Hay Bale", "Crops", BLOCK, MEDIUM, "hay", "hay block"),
            w("Lantern", "Light", BLOCK, MEDIUM, "lanterns"),
            w("Bell", "Village", BLOCK, MEDIUM),
            w("Piston", "Circuits", BLOCK, MEDIUM, "pistons", "sticky piston"),
            w("Ice", "Cold", BLOCK, MEDIUM, "packed ice"),
            w("Cobweb", "Sticky", BLOCK, MEDIUM, "web", "spider web", "cobwebs"),

            w("Beacon", "Light", BLOCK, HARD),
            w("Sponge", "Ocean", BLOCK, HARD),
            w("Slime Block", "Sticky", BLOCK, HARD, "slime"),
            w("Scaffolding", "Climbing", BLOCK, HARD),
            w("Amethyst", "Caves", BLOCK, HARD, "amethyst cluster", "amethyst block", "geode"),
            w("Glowstone", "Nether", BLOCK, HARD),
            w("Sculk Sensor", "Deep dark", BLOCK, HARD, "sculk"),
            w("Coral", "Ocean", BLOCK, HARD, "coral block", "coral reef"),
            w("Spawner", "Dungeons", BLOCK, HARD, "mob spawner", "monster spawner"),

            // ---------- Mobs ----------
            w("Creeper", "Destruction", MOB, EASY, "creepers"),
            w("Cow", "Farm animals", MOB, EASY, "cows"),
            w("Chicken", "Farm animals", MOB, EASY, "chickens"),
            w("Pig", "Farm animals", MOB, EASY, "pigs"),
            w("Sheep", "Farm animals", MOB, EASY),
            w("Villager", "Houses", MOB, EASY, "villagers"),
            w("Skeleton", "Night", MOB, EASY, "skeletons"),
            w("Zombie", "Night", MOB, EASY, "zombies"),
            w("Spider", "Night", MOB, EASY, "spiders"),
            w("Cat", "Pets", MOB, EASY, "kitten", "cats"),
            w("Horse", "Riding", MOB, EASY, "horses"),
            w("Squid", "Water", MOB, EASY),
            w("Bat", "Caves", MOB, EASY, "bats"),

            w("Wolf", "Forest", MOB, MEDIUM, "dog", "wolves"),
            w("Enderman", "The End", MOB, MEDIUM, "endermen"),
            w("Bee", "Flying", MOB, MEDIUM, "bees"),
            w("Iron Golem", "Village", MOB, MEDIUM, "iron golems"),
            w("Turtle", "Ocean", MOB, MEDIUM, "turtles", "sea turtle"),
            w("Fox", "Forest", MOB, MEDIUM, "foxes"),
            w("Witch", "Swamp", MOB, MEDIUM, "witches"),
            w("Frog", "Swamp", MOB, MEDIUM, "frogs"),
            w("Drowned", "Water", MOB, MEDIUM),
            w("Pillager", "Raiders", MOB, MEDIUM, "pillagers"),
            w("Phantom", "Flying", MOB, MEDIUM, "phantoms"),
            w("Goat", "Mountains", MOB, MEDIUM, "goats"),
            w("Camel", "Desert", MOB, MEDIUM, "camels"),
            w("Dolphin", "Ocean", MOB, MEDIUM, "dolphins"),
            w("Llama", "Riding", MOB, MEDIUM, "llamas"),
            w("Armadillo", "Armor", MOB, MEDIUM, "armadillos"),
            w("Polar Bear", "Cold", MOB, MEDIUM, "polar bears"),

            w("Blaze", "Nether", MOB, HARD, "blazes"),
            w("Ghast", "Nether", MOB, HARD, "ghasts"),
            w("Piglin", "Nether", MOB, HARD, "piglins"),
            w("Warden", "Deep dark", MOB, HARD),
            w("Axolotl", "Caves", MOB, HARD, "axolotls"),
            w("Glow Squid", "Caves", MOB, HARD),
            w("Breeze", "Trials", MOB, HARD),
            w("Sniffer", "Ruins", MOB, HARD),
            w("Allay", "Music", MOB, HARD),
            w("Panda", "Jungle", MOB, HARD, "pandas"),
            w("Parrot", "Jungle", MOB, HARD, "parrots"),
            w("Shulker", "The End", MOB, HARD, "shulkers"),
            w("Ender Dragon", "The End", MOB, HARD, "dragon"),
            w("Wither", "Destruction", MOB, HARD),
            w("Happy Ghast", "Flying", MOB, HARD),
            w("Copper Golem", "Storage", MOB, HARD, "copper golems"),
            w("Mooshroom", "Farm animals", MOB, HARD, "mooshrooms", "mushroom cow"),

            // ---------- Mechanics ----------
            w("Farming", "Food", MECHANIC, EASY, "farm"),
            w("Mining", "Caves", MECHANIC, EASY, "mine"),
            w("Fishing", "Water", MECHANIC, EASY, "fish"),
            w("Explosion", "Destruction", MECHANIC, EASY, "explosions", "explode", "exploding"),
            w("Building", "Houses", MECHANIC, EASY, "build"),
            w("Sleeping", "Night", MECHANIC, EASY, "sleep"),
            w("Breeding", "Farm animals", MECHANIC, EASY, "breed"),
            w("Smelting", "Fire", MECHANIC, EASY, "smelt"),

            w("Taming", "Pets", MECHANIC, MEDIUM, "tame"),
            w("Redstone", "Circuits", MECHANIC, MEDIUM),
            w("Enchanting", "Magic", MECHANIC, MEDIUM, "enchant", "enchantment", "enchantments"),
            w("Brewing", "Magic", MECHANIC, MEDIUM, "brew", "brewing stand"),
            w("Experience", "Magic", MECHANIC, MEDIUM, "xp", "exp", "levels"),
            w("Trading", "Village", MECHANIC, MEDIUM, "trade"),
            w("Nether Portal", "Travel", MECHANIC, MEDIUM, "portal"),
            w("Weather", "Sky", MECHANIC, MEDIUM, "rain", "thunderstorm"),
            w("Respawning", "Death", MECHANIC, MEDIUM, "respawn"),
            w("Smithing", "Armor", MECHANIC, MEDIUM, "smithing table"),

            w("Raid", "Village", MECHANIC, HARD, "raids"),
            w("Archaeology", "Ruins", MECHANIC, HARD),
            w("Bartering", "Nether", MECHANIC, HARD, "barter"),
            w("Curing", "Healing", MECHANIC, HARD, "cure", "curing villagers"));

    private WordList() {
    }

    /**
     * Shortcut so each word fits on one line. Extra strings are accepted guess
     * aliases.
     */
    private static WordEntry w(String word, String hint, WordCategory category,
            Difficulty difficulty, String... aliases) {
        return new WordEntry(word, hint, category, difficulty, List.of(aliases));
    }

    /** The words that ship with the mod. */
    public static List<WordEntry> builtIn() {
        return WORDS;
    }

    /** Built-in words, the host's custom words, or both, depending on the word source setting. */
    public static List<WordEntry> pool() {
        return switch (GameSettings.wordSource) {
            case BUILT_IN -> WORDS;
            case CUSTOM -> CustomWords.all();
            case BOTH -> {
                List<WordEntry> both = new ArrayList<>(WORDS);
                both.addAll(CustomWords.all());
                yield both;
            }
        };
    }

    /** The built-in or custom word this text matches (word or alias), or null. */
    public static WordEntry find(String text) {
        for (WordEntry entry : WORDS) {
            if (entry.matches(text)) {
                return entry;
            }
        }
        for (WordEntry entry : CustomWords.all()) {
            if (entry.matches(text)) {
                return entry;
            }
        }
        return null;
    }

    /** True if the current category and difficulty settings allow this word. */
    public static boolean isAllowed(WordEntry entry) {
        return GameSettings.enabledCategories.contains(entry.category())
                && GameSettings.enabledDifficulties.contains(entry.difficulty());
    }

    /** How many words in the pool the current category and difficulty settings allow. */
    public static int allowedCount() {
        return (int) pool().stream().filter(WordList::isAllowed).count();
    }

    /**
     * How many words in the pool are in a category and/or difficulty, ignoring
     * the on/off settings. Pass null to mean "any".
     */
    public static int count(WordCategory category, Difficulty difficulty) {
        return (int) pool().stream()
                .filter(e -> category == null || e.category() == category)
                .filter(e -> difficulty == null || e.difficulty() == difficulty)
                .count();
    }

    /**
     * Picks a random word allowed by the current settings. If nothing matches,
     * any word from the pool; if the pool is empty (custom only, none added), any
     * built-in word.
     */
    public static WordEntry random(Random random) {
        List<WordEntry> pool = pool();
        List<WordEntry> allowed = pool.stream().filter(WordList::isAllowed).toList();
        List<WordEntry> pick = !allowed.isEmpty() ? allowed : !pool.isEmpty() ? pool : WORDS;
        return pick.get(random.nextInt(pick.size()));
    }
}
