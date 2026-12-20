package com.artlu.craftalie.test;

import static com.artlu.craftalie.test.Fake.check;
import static com.artlu.craftalie.test.Fake.name;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import com.artlu.craftalie.game.Config;
import com.artlu.craftalie.game.CustomKit;
import com.artlu.craftalie.game.CustomWords;
import com.artlu.craftalie.game.Difficulty;
import com.artlu.craftalie.game.GameItem;
import com.artlu.craftalie.game.GameManager;
import com.artlu.craftalie.game.GamePhase;
import com.artlu.craftalie.game.GameSettings;
import com.artlu.craftalie.game.Hosts;
import com.artlu.craftalie.game.Kit;
import com.artlu.craftalie.game.Voting;
import com.artlu.craftalie.game.WordCategory;
import com.artlu.craftalie.menu.GameMenu;
import com.artlu.craftalie.menu.SettingsMenu;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/** Damage rules, keeping the kit on death, hosts, the chest menus and the config file. */
public class SafetyAndMenuTests {
    private static MinecraftServer server(GameTestHelper helper) {
        return helper.getLevel().getServer();
    }

    // ---------- Damage and death ----------

    @GameTest(environment = "craftalie-gametest:safety", maxTicks = 400)
    public void damageRulesAndKeepingTheKitOnDeath(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        GameSettings.gatherSeconds = 60;
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");
        ServerLevel level = server.overworld();
        ServerPlayer[] victim = { players.get(0) };
        ServerPlayer attacker = players.get(1);

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                })
                .thenIdle(70) // new players can't be hurt for their first 3 seconds
                .thenExecute(() -> {
                    // No PvP while gathering (the default)
                    float before = victim[0].getHealth();
                    check(helper, !victim[0].hurtServer(level, victim[0].damageSources().playerAttack(attacker), 4f),
                            "PvP should be blocked");
                    check(helper, victim[0].getHealth() == before, "no PvP damage");
                    // Everything else still hurts while gathering
                    check(helper, victim[0].hurtServer(level, victim[0].damageSources().generic(), 4f),
                            "normal damage while gathering");
                    check(helper, victim[0].getHealth() < before, "took damage");

                    // Dying keeps the kit, and the star never drops
                    victim[0].kill(level);
                    check(helper, victim[0].isDeadOrDying(), "dead");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    AABB around = victim[0].getBoundingBox().inflate(8);
                    List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, around);
                    check(helper, drops.stream().noneMatch(e -> Kit.isKit(e.getItem()) || GameItem.is(e.getItem())),
                            "kit items and the star shouldn't drop, dropped: " + drops);
                    victim[0] = server.getPlayerList().respawn(victim[0], false, Entity.RemovalReason.KILLED);
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    ServerPlayer p = victim[0];
                    check(helper, p.getInventory().getItem(0).is(Items.DIAMOND_AXE), "axe back after respawn");
                    check(helper, p.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA), "elytra back");
                    check(helper, Fake.stars(p) == 1, "star back");

                    // Nobody gets hurt at show & tell
                    Fake.console(server, "craftalie skip");
                    check(helper, GameManager.getPhase() == GamePhase.MEETING, "meeting");
                    check(helper, !p.hurtServer(level, p.damageSources().generic(), 4f), "safe at the meeting");
                    check(helper, !p.hurtServer(level, p.damageSources().fall(), 4f), "safe from falls too");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    @GameTest(environment = "craftalie-gametest:pvp_on", maxTicks = 100)
    public void pvpCanBeTurnedOn(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        GameSettings.gatherSeconds = 60;
        GameSettings.allowPvp = true;
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");
        ServerLevel level = server.overworld();

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                })
                .thenIdle(70)
                .thenExecute(() -> {
                    ServerPlayer a = players.get(0);
                    check(helper, a.hurtServer(level, a.damageSources().playerAttack(players.get(1)), 2f),
                            "PvP on while gathering");
                    Fake.console(server, "craftalie skip");
                    check(helper, !a.hurtServer(level, a.damageSources().playerAttack(players.get(1)), 2f),
                            "but never at show & tell");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- Hosts ----------

    @GameTest(environment = "craftalie-gametest:hosts", maxTicks = 200)
    public void onlyHostsRunTheGame(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");
        ServerPlayer alice = players.get(0), bob = players.get(1), carol = players.get(2);
        Fake.op(server, alice);

        helper.startSequence()
                .thenExecute(() -> {
                    check(helper, Hosts.roleOf(alice, server) == Hosts.Role.HOST, "operator is the host");
                    check(helper, Hosts.roleOf(bob, server) == Hosts.Role.PLAYER, "Bob is a player");
                    check(helper, Fake.run(bob, "craftalie start") == -1, "players can't start");
                    check(helper, Fake.run(bob, "craftalie set rounds 3") == -1, "players can't change settings");
                    check(helper, Fake.run(bob, "craftalie settings") == 1, "players can list settings");

                    check(helper, Fake.run(alice, "craftalie host add Bob") == 1, "add co-host");
                    check(helper, Hosts.roleOf(bob, server) == Hosts.Role.CO_HOST, "Bob is a co-host");
                    check(helper, Fake.run(bob, "craftalie set rounds 3") == 1, "co-hosts can change settings");
                    check(helper, GameSettings.totalRounds == 3, "rounds set");
                    check(helper, Fake.run(bob, "craftalie host add Carol") == 0, "co-hosts can't add co-hosts");
                    check(helper, Fake.run(bob, "craftalie host transfer Carol") == 0, "or hand over hosting");

                    check(helper, Fake.run(alice, "craftalie host transfer Carol") == 1, "hand over");
                    check(helper, Hosts.roleOf(carol, server) == Hosts.Role.HOST, "Carol hosts");
                    check(helper, Hosts.roleOf(alice, server) == Hosts.Role.PLAYER, "Alice is a player now");
                    check(helper, Fake.run(carol, "craftalie host claim") == 0, "only owners/ops can claim");
                    check(helper, Fake.run(alice, "craftalie host claim") == 1, "operator claims it back");
                    check(helper, Hosts.roleOf(alice, server) == Hosts.Role.HOST, "Alice hosts again");

                    check(helper, Fake.run(bob, "craftalie host remove Bob") == 1, "co-host steps down");
                    check(helper, Hosts.roleOf(bob, server) == Hosts.Role.PLAYER, "Bob is a player again");
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    check(helper, Fake.stars(alice) == 1, "host carries the star between games");
                    check(helper, Fake.stars(bob) == 0 && Fake.stars(carol) == 0, "players don't");
                    GameSettings.hostStar = false;
                })
                .thenIdle(25)
                .thenExecute(() -> check(helper, Fake.stars(alice) == 0, "host star can be turned off"))
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- Menus ----------

    @GameTest(environment = "craftalie-gametest:menus", maxTicks = 400)
    public void settingsAndGameMenusWork(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");
        ServerPlayer alice = players.get(0), bob = players.get(1);
        Fake.op(server, alice);
        final int roundsSlot = 37, startSlot = 49;

        helper.startSequence()
                .thenExecute(() -> {
                    // Bob (not a host) can look but not touch
                    SettingsMenu.open(bob, server);
                    check(helper, bob.containerMenu instanceof SettingsMenu, "Bob sees the settings");
                    bob.containerMenu.clicked(roundsSlot, 0, ContainerInput.PICKUP, bob);
                    check(helper, GameSettings.totalRounds == 1, "Bob can't change rounds");
                    // And can't take the buttons out, whichever way he clicks
                    bob.containerMenu.clicked(roundsSlot, 0, ContainerInput.SWAP, bob);
                    bob.containerMenu.clicked(roundsSlot, 0, ContainerInput.THROW, bob);
                    bob.containerMenu.clicked(roundsSlot, 0, ContainerInput.QUICK_MOVE, bob);
                    bob.containerMenu.clicked(roundsSlot, 0, ContainerInput.CLONE, bob);
                    bob.containerMenu.clicked(roundsSlot, 0, ContainerInput.PICKUP_ALL, bob);
                    check(helper, bob.containerMenu.getCarried().isEmpty(), "nothing on Bob's cursor");
                    check(helper, bob.getInventory().isEmpty(), "nothing in Bob's inventory");

                    // Alice (host) can
                    SettingsMenu.open(alice, server);
                    alice.containerMenu.clicked(roundsSlot, 0, ContainerInput.PICKUP, alice);
                    check(helper, GameSettings.totalRounds == 2, "left-click adds one, was " + GameSettings.totalRounds);
                    alice.containerMenu.clicked(roundsSlot, 1, ContainerInput.PICKUP, alice);
                    alice.containerMenu.clicked(roundsSlot, 1, ContainerInput.PICKUP, alice);
                    alice.containerMenu.clicked(roundsSlot, 1, ContainerInput.PICKUP, alice);
                    check(helper, GameSettings.totalRounds == 1, "right-click takes one away, never below 1");
                    check(helper, alice.containerMenu.getCarried().isEmpty(), "nothing on Alice's cursor");
                    alice.containerMenu.clicked(startSlot, 0, ContainerInput.PICKUP, alice);
                })
                // Starts once the menu has closed
                .thenWaitUntil(() -> check(helper, GameManager.isRunning(), "game started from the menu"))
                .thenExecute(() -> {
                    check(helper, !(alice.containerMenu instanceof SettingsMenu), "settings closed");

                    // Right-clicking the star opens the game menu
                    alice.getInventory().setSelectedSlot(6);
                    check(helper, GameItem.is(alice.getMainHandItem()), "holding the star");
                    alice.gameMode.useItem(alice, server.overworld(), alice.getMainHandItem(), InteractionHand.MAIN_HAND);
                    check(helper, alice.containerMenu instanceof GameMenu, "star opens the game menu");

                    Fake.console(server, "craftalie skip");
                    alice.containerMenu.clicked(12, 0, ContainerInput.PICKUP, alice); // ready to move on
                    check(helper, GameManager.isReady(alice.getUUID()), "ready from the menu");
                    alice.containerMenu.clicked(12, 0, ContainerInput.PICKUP, alice);
                    check(helper, !GameManager.isReady(alice.getUUID()), "and take it back");

                    Fake.console(server, "craftalie skip");
                    check(helper, GameManager.getPhase() == GamePhase.VOTING, "voting");
                })
                .thenIdle(1) // the menu redraws with the vote heads
                .thenExecute(() -> {
                    alice.containerMenu.clicked(18, 0, ContainerInput.PICKUP, alice); // first head
                    check(helper, Voting.hasVoted(alice.getUUID()), "voted from the menu");
                    check(helper, !Voting.voteOf(alice.getUUID()).equals(alice.getUUID()), "not for herself");
                    check(helper, alice.containerMenu.getCarried().isEmpty(), "heads stay in the menu");

                    // Stop from the menu (needs a shift-click)
                    alice.containerMenu.clicked(49, 0, ContainerInput.PICKUP, alice);
                    check(helper, GameManager.isRunning(), "plain click doesn't stop");
                    alice.containerMenu.clicked(49, 0, ContainerInput.QUICK_MOVE, alice);
                    check(helper, !GameManager.isRunning(), "shift-click stops");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- Config file ----------

    @GameTest(environment = "craftalie-gametest:config", maxTicks = 100)
    public void settingsSurviveARestart(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        ServerPlayer alice = Fake.join(server, "Alice");
        Path file = FabricLoader.getInstance().getConfigDir().resolve("craftalie.json");

        helper.startSequence()
                .thenExecute(() -> {
                    GameSettings.gatherSeconds = 123;
                    GameSettings.meetingOrder = GameSettings.MeetingOrder.TURNS;
                    GameSettings.meetingX = -40;
                    GameSettings.meetingZ = 77;
                    GameSettings.imposterClue = GameSettings.ImposterClue.BOTH;
                    GameSettings.enabledCategories.remove(WordCategory.MECHANIC);
                    GameSettings.enabledDifficulties.remove(Difficulty.HARD);
                    GameSettings.rocketCount = 9;
                    GameSettings.allowPvp = true;
                    CustomWords.add("Creaking | Pale garden | creakings", WordCategory.MOB, Difficulty.HARD);
                    ItemStack named = new ItemStack(Items.DIAMOND_SWORD);
                    named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                            net.minecraft.network.chat.Component.literal("Stabby"));
                    CustomKit.set(0, named);
                    CustomKit.set(38, new ItemStack(Items.CHAINMAIL_LEGGINGS));
                    Hosts.load(alice.getUUID(), Set.of(java.util.UUID.nameUUIDFromBytes(new byte[] { 1 })));
                    Config.save(server);

                    // "Restart": forget everything, then load
                    GameSettings.resetToDefaults();
                    GameSettings.meetingX = 0;
                    GameSettings.meetingZ = 0;
                    CustomWords.clear();
                    CustomKit.clear();
                    Hosts.load(null, Set.of());
                    Config.load(server);

                    check(helper, GameSettings.gatherSeconds == 123, "gather");
                    check(helper, GameSettings.meetingOrder == GameSettings.MeetingOrder.TURNS, "order");
                    check(helper, GameSettings.meetingX == -40 && GameSettings.meetingZ == 77, "spot");
                    check(helper, GameSettings.imposterClue == GameSettings.ImposterClue.BOTH, "clue");
                    check(helper, !GameSettings.enabledCategories.contains(WordCategory.MECHANIC), "categories");
                    check(helper, GameSettings.enabledCategories.size() == 3, "categories size");
                    check(helper, !GameSettings.enabledDifficulties.contains(Difficulty.HARD), "difficulties");
                    check(helper, GameSettings.rocketCount == 9 && GameSettings.allowPvp, "kit + pvp");
                    check(helper, CustomWords.all().size() == 1 && CustomWords.all().get(0).matches("creakings"),
                            "custom word");
                    check(helper, CustomKit.get(0).is(Items.DIAMOND_SWORD)
                            && CustomKit.get(0).getHoverName().getString().equals("Stabby"), "kit item and its name");
                    check(helper, CustomKit.get(38).is(Items.CHAINMAIL_LEGGINGS), "kit armor");
                    check(helper, alice.getUUID().equals(Hosts.host()) && Hosts.coHosts().size() == 1, "hosts");
                })
                .thenExecute(() -> {
                    // A broken file doesn't crash anything; settings stay as they were
                    try {
                        Files.writeString(file, "{ this is not json");
                    } catch (java.io.IOException e) {
                        throw new RuntimeException(e);
                    }
                    GameSettings.resetToDefaults();
                    Config.load(server);
                    check(helper, GameSettings.gatherSeconds == 300, "defaults kept");

                    // Unknown values fall back, the rest still loads
                    try {
                        Files.writeString(file, """
                                {"settings": {"gatherSeconds": 99, "meetingOrder": "SIDEWAYS",
                                  "enabledCategories": ["MOB", "NOT_A_CATEGORY"]},
                                 "customWords": [{"word": "Broken"}, {"word": "Ok", "hint": "Fine",
                                  "category": "ITEM", "difficulty": "EASY"}],
                                 "customKit": [{"slot": 0, "item": {"id": "othermod:gizmo"}}],
                                 "hosts": {"coHosts": ["not-a-uuid"]}}
                                """);
                    } catch (java.io.IOException e) {
                        throw new RuntimeException(e);
                    }
                    Config.load(server);
                    check(helper, GameSettings.gatherSeconds == 99, "good values load");
                    check(helper, GameSettings.meetingOrder == GameSettings.MeetingOrder.FREE, "bad enum falls back");
                    check(helper, GameSettings.enabledCategories.equals(Set.of(WordCategory.MOB)), "bad category skipped");
                    check(helper, CustomWords.all().size() == 1, "broken word skipped, good one kept");
                    check(helper, CustomKit.isEmpty(), "unknown item skipped");
                    try {
                        Files.deleteIfExists(file);
                    } catch (java.io.IOException e) {
                        throw new RuntimeException(e);
                    }
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }
}
