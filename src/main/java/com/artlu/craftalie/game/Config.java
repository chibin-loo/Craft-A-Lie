package com.artlu.craftalie.game;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.artlu.craftalie.CraftALie;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/**
 * Saves settings, custom words, the custom kit and the host list to
 * config/craftalie.json, so they survive restarts.
 */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private Config() {
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("craftalie.json");
    }

    // ---------- Saving ----------

    public static void save(MinecraftServer server) {
        try {
            JsonObject root = new JsonObject();
            root.add("settings", saveSettings());
            root.add("customWords", saveWords());
            root.add("customKit", saveKit(server));

            JsonObject hosts = new JsonObject();
            if (Hosts.host() != null) {
                hosts.addProperty("host", Hosts.host().toString());
            }
            JsonArray co = new JsonArray();
            Hosts.coHosts().forEach(id -> co.add(id.toString()));
            hosts.add("coHosts", co);
            root.add("hosts", hosts);

            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(root));
        } catch (Exception e) {
            CraftALie.LOGGER.error("Couldn't save Craft-A-Lie settings", e);
        }
    }

    private static JsonObject saveSettings() {
        JsonObject s = new JsonObject();
        s.addProperty("minPlayers", GameSettings.minPlayers);
        s.addProperty("gatherSeconds", GameSettings.gatherSeconds);
        s.addProperty("meetingSeconds", GameSettings.meetingSeconds);
        s.addProperty("meetingOrder", GameSettings.meetingOrder.name());
        s.addProperty("voteSeconds", GameSettings.voteSeconds);
        s.addProperty("guessSeconds", GameSettings.guessSeconds);
        s.addProperty("totalRounds", GameSettings.totalRounds);
        s.addProperty("soundsEnabled", GameSettings.soundsEnabled);
        s.addProperty("hostStar", GameSettings.hostStar);
        s.addProperty("meetingX", GameSettings.meetingX);
        s.addProperty("meetingZ", GameSettings.meetingZ);
        s.addProperty("allowPvp", GameSettings.allowPvp);
        s.addProperty("imposterClue", GameSettings.imposterClue.name());
        s.addProperty("wordSource", GameSettings.wordSource.name());
        JsonArray categories = new JsonArray();
        GameSettings.enabledCategories.forEach(c -> categories.add(c.name()));
        s.add("enabledCategories", categories);
        JsonArray difficulties = new JsonArray();
        GameSettings.enabledDifficulties.forEach(d -> difficulties.add(d.name()));
        s.add("enabledDifficulties", difficulties);
        s.addProperty("kitMode", GameSettings.kitMode.name());
        s.addProperty("keepKitOnDeath", GameSettings.keepKitOnDeath);
        s.addProperty("clearInventoryOnGameStart", GameSettings.clearInventoryOnGameStart);
        s.addProperty("pickaxeMode", GameSettings.pickaxeMode.name());
        s.addProperty("giveSword", GameSettings.giveSword);
        s.addProperty("giveAxe", GameSettings.giveAxe);
        s.addProperty("giveShovel", GameSettings.giveShovel);
        s.addProperty("efficiencyLevel", GameSettings.efficiencyLevel);
        s.addProperty("unbreakableTools", GameSettings.unbreakableTools);
        s.addProperty("giveElytra", GameSettings.giveElytra);
        s.addProperty("rocketCount", GameSettings.rocketCount);
        s.addProperty("foodCount", GameSettings.foodCount);
        s.addProperty("refreshRocketsEachRound", GameSettings.refreshRocketsEachRound);
        return s;
    }

    private static JsonArray saveWords() {
        JsonArray words = new JsonArray();
        for (WordEntry entry : CustomWords.all()) {
            JsonObject w = new JsonObject();
            w.addProperty("word", entry.word());
            w.addProperty("hint", entry.hint());
            w.addProperty("category", entry.category().name());
            w.addProperty("difficulty", entry.difficulty().name());
            JsonArray aliases = new JsonArray();
            entry.aliases().forEach(aliases::add);
            w.add("aliases", aliases);
            words.add(w);
        }
        return words;
    }

    private static JsonArray saveKit(MinecraftServer server) {
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        JsonArray kit = new JsonArray();
        for (int slot = 0; slot < CustomKit.SIZE; slot++) {
            ItemStack stack = CustomKit.get(slot);
            if (stack.isEmpty()) {
                continue;
            }
            JsonObject entry = new JsonObject();
            entry.addProperty("slot", slot);
            entry.add("item", ItemStack.CODEC.encodeStart(ops, stack).getOrThrow());
            kit.add(entry);
        }
        return kit;
    }

    // ---------- Loading ----------

    public static void load(MinecraftServer server) {
        if (!Files.exists(path())) {
            return;
        }
        JsonObject root;
        try {
            root = JsonParser.parseString(Files.readString(path())).getAsJsonObject();
        } catch (Exception e) {
            CraftALie.LOGGER.error("Couldn't read config/craftalie.json, using defaults", e);
            return;
        }
        // Each part is loaded separately so one broken part doesn't lose the rest.
        try {
            if (root.has("settings")) {
                loadSettings(root.getAsJsonObject("settings"));
            }
        } catch (Exception e) {
            CraftALie.LOGGER.error("Couldn't load Craft-A-Lie settings", e);
        }
        try {
            loadWords(root.getAsJsonArray("customWords"));
        } catch (Exception e) {
            CraftALie.LOGGER.error("Couldn't load custom words", e);
        }
        try {
            loadKit(server, root.getAsJsonArray("customKit"));
        } catch (Exception e) {
            CraftALie.LOGGER.error("Couldn't load the custom kit", e);
        }
        try {
            loadHosts(root.getAsJsonObject("hosts"));
        } catch (Exception e) {
            CraftALie.LOGGER.error("Couldn't load the host list", e);
        }
    }

    private static void loadSettings(JsonObject s) {
        GameSettings.minPlayers = integer(s, "minPlayers", GameSettings.minPlayers);
        GameSettings.gatherSeconds = integer(s, "gatherSeconds", GameSettings.gatherSeconds);
        GameSettings.meetingSeconds = integer(s, "meetingSeconds", GameSettings.meetingSeconds);
        GameSettings.meetingOrder = choice(s, "meetingOrder", GameSettings.meetingOrder);
        GameSettings.voteSeconds = integer(s, "voteSeconds", GameSettings.voteSeconds);
        GameSettings.guessSeconds = integer(s, "guessSeconds", GameSettings.guessSeconds);
        GameSettings.totalRounds = integer(s, "totalRounds", GameSettings.totalRounds);
        GameSettings.soundsEnabled = bool(s, "soundsEnabled", GameSettings.soundsEnabled);
        GameSettings.hostStar = bool(s, "hostStar", GameSettings.hostStar);
        GameSettings.meetingX = integer(s, "meetingX", GameSettings.meetingX);
        GameSettings.meetingZ = integer(s, "meetingZ", GameSettings.meetingZ);
        GameSettings.allowPvp = bool(s, "allowPvp", GameSettings.allowPvp);
        GameSettings.imposterClue = choice(s, "imposterClue", GameSettings.imposterClue);
        GameSettings.wordSource = choice(s, "wordSource", GameSettings.wordSource);
        if (s.has("enabledCategories")) {
            GameSettings.enabledCategories.clear();
            for (JsonElement e : s.getAsJsonArray("enabledCategories")) {
                parse(WordCategory.class, e.getAsString(), c -> GameSettings.enabledCategories.add(c));
            }
        }
        if (s.has("enabledDifficulties")) {
            GameSettings.enabledDifficulties.clear();
            for (JsonElement e : s.getAsJsonArray("enabledDifficulties")) {
                parse(Difficulty.class, e.getAsString(), d -> GameSettings.enabledDifficulties.add(d));
            }
        }
        GameSettings.kitMode = choice(s, "kitMode", GameSettings.kitMode);
        GameSettings.keepKitOnDeath = bool(s, "keepKitOnDeath", GameSettings.keepKitOnDeath);
        GameSettings.clearInventoryOnGameStart = bool(s, "clearInventoryOnGameStart",
                GameSettings.clearInventoryOnGameStart);
        GameSettings.pickaxeMode = choice(s, "pickaxeMode", GameSettings.pickaxeMode);
        GameSettings.giveSword = bool(s, "giveSword", GameSettings.giveSword);
        GameSettings.giveAxe = bool(s, "giveAxe", GameSettings.giveAxe);
        GameSettings.giveShovel = bool(s, "giveShovel", GameSettings.giveShovel);
        GameSettings.efficiencyLevel = integer(s, "efficiencyLevel", GameSettings.efficiencyLevel);
        GameSettings.unbreakableTools = bool(s, "unbreakableTools", GameSettings.unbreakableTools);
        GameSettings.giveElytra = bool(s, "giveElytra", GameSettings.giveElytra);
        GameSettings.rocketCount = integer(s, "rocketCount", GameSettings.rocketCount);
        GameSettings.foodCount = integer(s, "foodCount", GameSettings.foodCount);
        GameSettings.refreshRocketsEachRound = bool(s, "refreshRocketsEachRound",
                GameSettings.refreshRocketsEachRound);
    }

    private static void loadWords(JsonArray words) {
        CustomWords.clear();
        if (words == null) {
            return;
        }
        for (JsonElement element : words) {
            try {
                JsonObject w = element.getAsJsonObject();
                List<String> aliases = new ArrayList<>();
                if (w.has("aliases")) {
                    w.getAsJsonArray("aliases").forEach(a -> aliases.add(a.getAsString()));
                }
                CustomWords.addLoaded(new WordEntry(
                        w.get("word").getAsString(),
                        w.get("hint").getAsString(),
                        WordCategory.valueOf(w.get("category").getAsString()),
                        Difficulty.valueOf(w.get("difficulty").getAsString()),
                        List.copyOf(aliases)));
            } catch (Exception e) {
                CraftALie.LOGGER.warn("Skipping a custom word that couldn't be read: {}", element);
            }
        }
    }

    private static void loadKit(MinecraftServer server, JsonArray kit) {
        CustomKit.clear();
        if (kit == null) {
            return;
        }
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        for (JsonElement element : kit) {
            try {
                JsonObject entry = element.getAsJsonObject();
                int slot = entry.get("slot").getAsInt();
                if (slot >= 0 && slot < CustomKit.SIZE) {
                    CustomKit.set(slot, ItemStack.CODEC.parse(ops, entry.get("item")).getOrThrow());
                }
            } catch (Exception e) {
                // Most likely an item from a mod that's no longer installed
                CraftALie.LOGGER.warn("Skipping a custom kit item that couldn't be read: {}", element);
            }
        }
    }

    private static void loadHosts(JsonObject hosts) {
        if (hosts == null) {
            return;
        }
        UUID host = hosts.has("host") ? UUID.fromString(hosts.get("host").getAsString()) : null;
        Set<UUID> co = new LinkedHashSet<>();
        if (hosts.has("coHosts")) {
            hosts.getAsJsonArray("coHosts").forEach(e -> co.add(UUID.fromString(e.getAsString())));
        }
        Hosts.load(host, co);
    }

    // ---------- Helpers ----------

    private static int integer(JsonObject o, String key, int fallback) {
        return o.has(key) ? o.get(key).getAsInt() : fallback;
    }

    private static boolean bool(JsonObject o, String key, boolean fallback) {
        return o.has(key) ? o.get(key).getAsBoolean() : fallback;
    }

    private static <E extends Enum<E>> E choice(JsonObject o, String key, E fallback) {
        if (!o.has(key)) {
            return fallback;
        }
        try {
            return Enum.valueOf(fallback.getDeclaringClass(), o.get(key).getAsString());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static <E extends Enum<E>> void parse(Class<E> type, String name, java.util.function.Consumer<E> then) {
        try {
            then.accept(Enum.valueOf(type, name));
        } catch (IllegalArgumentException ignored) {
            // a category or difficulty that no longer exists
        }
    }
}
