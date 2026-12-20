package com.artlu.craftalie.test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.artlu.craftalie.game.CustomKit;
import com.artlu.craftalie.game.CustomWords;
import com.artlu.craftalie.game.GameItem;
import com.artlu.craftalie.game.GameManager;
import com.artlu.craftalie.game.GameSettings;
import com.artlu.craftalie.game.Hosts;
import com.artlu.craftalie.game.KitKeeper;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.item.ItemStack;

/** Fake players and shortcuts for driving a game from a test. */
final class Fake {
    private static final java.util.Map<UUID, Connection> CONNECTIONS = new java.util.HashMap<>();

    /** Every chat line broadcast to everyone, in order. */
    static final List<String> CHAT = new ArrayList<>();

    private Fake() {
    }

    /**
     * Called every server tick. The server only ticks connections it accepted
     * itself, so this does the same for the fake ones: players tick (menus
     * close, spawn protection wears off) just like real ones.
     */
    static void tickConnections() {
        for (Connection connection : List.copyOf(CONNECTIONS.values())) {
            connection.tick();
        }
    }

    /**
     * A player with a real (in-memory) connection, so join/leave events fire
     * and the server treats them like anyone else. The same name always gets
     * the same UUID, so leaving and joining again is "the same person".
     */
    static ServerPlayer join(MinecraftServer server, String name) {
        UUID id = UUID.nameUUIDFromBytes(("craftalie-test:" + name).getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(id, name);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        CONNECTIONS.put(id, connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        ServerPlayer joined = server.getPlayerList().getPlayer(id);
        // Stand on the ground near spawn (not inside it)
        ServerLevel level = server.overworld();
        int x = 8 + (CONNECTIONS.size() * 2), z = 8;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        joined.teleportTo(level, x + 0.5, y, z + 0.5, Set.of(), 0f, 0f, true);
        return joined;
    }

    static List<ServerPlayer> joinAll(MinecraftServer server, String... names) {
        List<ServerPlayer> players = new ArrayList<>();
        for (String name : names) {
            players.add(join(server, name));
        }
        return players;
    }

    /** Disconnects the same way a real player does, so the server's leave event fires. */
    /** Makes this player a server operator (level 4, like a real server's default). */
    static void op(MinecraftServer server, ServerPlayer player) {
        server.getPlayerList().op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.OWNER), Optional.of(false));
    }

    static void leave(ServerPlayer player) {
        Connection connection = CONNECTIONS.remove(player.getUUID());
        connection.disconnect(new DisconnectionDetails(Component.literal("Left the game")));
        connection.handleDisconnection();
    }

    /** Runs a command as this player. Returns its result, or -1 if it didn't parse (or isn't allowed). */
    static int run(ServerPlayer player, String command) {
        return run(player.createCommandSourceStack(), command);
    }

    /** Runs a command from the server console. */
    static int console(MinecraftServer server, String command) {
        return run(server.createCommandSourceStack(), command);
    }

    private static int run(CommandSourceStack source, String command) {
        try {
            return source.getServer().getCommands().getDispatcher().execute(command, source);
        } catch (CommandSyntaxException e) {
            return -1;
        }
    }

    /** Back to a clean server: no game, nobody online, default settings with short timers. */
    static void reset(MinecraftServer server) {
        if (GameManager.isRunning()) {
            GameManager.stop(server);
        }
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            server.getPlayerList().deop(player.nameAndId());
            leave(player);
        }
        // The test world defaults to creative; real games are played in survival
        server.setDefaultGameType(net.minecraft.world.level.GameType.SURVIVAL);
        server.setForceGameMode(false); // the default on a real server
        GameSettings.resetToDefaults();
        GameSettings.meetingX = 0;
        GameSettings.meetingZ = 0;
        GameSettings.gatherSeconds = 2;
        GameSettings.meetingSeconds = 2;
        GameSettings.voteSeconds = 5;
        GameSettings.guessSeconds = 5;
        GameSettings.totalRounds = 1;
        CustomWords.clear();
        CustomKit.clear();
        Hosts.load(null, Set.of());
        KitKeeper.clear();
        CHAT.clear();
    }

    static boolean chatHas(String text) {
        return CHAT.stream().anyMatch(line -> line.contains(text));
    }

    static long chatCount(String text) {
        return CHAT.stream().filter(line -> line.contains(text)).count();
    }

    static ServerPlayer imposter(List<ServerPlayer> players) {
        return players.stream().filter(GameManager::isImposter).findFirst().orElseThrow();
    }

    static List<ServerPlayer> crew(List<ServerPlayer> players) {
        return players.stream().filter(p -> !GameManager.isImposter(p)).toList();
    }

    static String name(ServerPlayer player) {
        return player.getName().getString();
    }

    static int stars(ServerPlayer player) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (GameItem.is(stack)) {
                n++;
            }
        }
        return n;
    }

    /** Throws a test failure (which thenWaitUntil retries) unless the condition holds. */
    static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            throw helper.assertionException(Component.literal(message));
        }
    }
}
