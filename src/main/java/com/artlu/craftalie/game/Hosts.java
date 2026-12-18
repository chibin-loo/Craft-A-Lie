package com.artlu.craftalie.game;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Who runs the game.
 *
 * <ul>
 * <li>The <b>host</b>: one person. Until someone hands it over, that's the world
 * owner (singleplayer / Essential) or any server operator.</li>
 * <li><b>Co-hosts</b>: any number of people the host adds. They can do
 * everything the host can, except manage who the hosts are.</li>
 * </ul>
 * The world owner and operators can always take the host role back with
 * /craftalie host claim, so nobody gets locked out.
 */
public final class Hosts {
    public enum Role {
        HOST, CO_HOST, PLAYER
    }

    /** null = nobody has been handed host yet, so the owner/operators are the host. */
    private static UUID host = null;
    private static final Set<UUID> CO_HOSTS = new LinkedHashSet<>();

    private Hosts() {
    }

    public static Role roleOf(ServerPlayer player, MinecraftServer server) {
        if (host == null ? isOwnerOrOp(player, server) : host.equals(player.getUUID())) {
            return Role.HOST;
        }
        return CO_HOSTS.contains(player.getUUID()) ? Role.CO_HOST : Role.PLAYER;
    }

    /** Host or co-host: can change settings, start, stop and skip. */
    public static boolean canRun(ServerPlayer player, MinecraftServer server) {
        return roleOf(player, server) != Role.PLAYER;
    }

    /** Only the host can add/remove co-hosts and hand over the host role. */
    public static boolean isMainHost(ServerPlayer player, MinecraftServer server) {
        return roleOf(player, server) == Role.HOST;
    }

    public static boolean isOwnerOrOp(ServerPlayer player, MinecraftServer server) {
        return server.isSingleplayerOwner(player.nameAndId())
                || Commands.LEVEL_GAMEMASTERS.check(player.createCommandSourceStack().permissions());
    }

    /** Adds or removes a co-host. Returns true if they're a co-host now. */
    public static boolean toggleCoHost(UUID id) {
        if (CO_HOSTS.remove(id)) {
            return false;
        }
        CO_HOSTS.add(id);
        return true;
    }

    public static boolean addCoHost(UUID id) {
        return CO_HOSTS.add(id);
    }

    public static boolean removeCoHost(UUID id) {
        return CO_HOSTS.remove(id);
    }

    /** Makes this player the host. The old host becomes a regular player. */
    public static void transferTo(UUID id) {
        host = id;
        CO_HOSTS.remove(id);
    }

    public static UUID host() {
        return host;
    }

    public static Set<UUID> coHosts() {
        return Collections.unmodifiableSet(CO_HOSTS);
    }

    /** For loading from the config file. */
    public static void load(UUID savedHost, Set<UUID> savedCoHosts) {
        host = savedHost;
        CO_HOSTS.clear();
        CO_HOSTS.addAll(savedCoHosts);
    }

    // ---------- Actions (shared by the menu and commands) ----------
    // Each returns an error message, or null if it worked.

    /** The host adds or removes a co-host. Co-hosts may remove themselves. */
    public static String setCoHost(MinecraftServer server, ServerPlayer by, ServerPlayer target, boolean add) {
        boolean self = by.getUUID().equals(target.getUUID());
        if (!isMainHost(by, server) && !(self && !add)) {
            return "Only the host can add or remove co-hosts.";
        }
        if (roleOf(target, server) == Role.HOST) {
            return target.getName().getString() + " is already the host.";
        }
        String name = target.getName().getString();
        if (add) {
            if (!addCoHost(target.getUUID())) {
                return name + " is already a co-host.";
            }
            announce(server, name + " is now a co-host.");
            ScreenText.title(target, Component.literal("CO-HOST").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("You can change settings and run the game"), 10, 50, 15);
            Sounds.becameHost(target);
        } else {
            if (!removeCoHost(target.getUUID())) {
                return name + " isn't a co-host.";
            }
            announce(server, self ? name + " stepped down as co-host." : name + " is no longer a co-host.");
        }
        Config.save(server);
        return null;
    }

    /** The host hands the host role to someone else and becomes a regular player. */
    public static String handOver(MinecraftServer server, ServerPlayer by, ServerPlayer target) {
        if (!isMainHost(by, server)) {
            return "Only the host can hand over hosting.";
        }
        if (by.getUUID().equals(target.getUUID())) {
            return "You're already the host.";
        }
        transferTo(target.getUUID());
        announce(server, by.getName().getString() + " handed host over to " + target.getName().getString() + ".");
        ScreenText.title(target, Component.literal("YOU'RE THE HOST").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.literal("Open /craftalie menu to set up the game"), 10, 60, 15);
        Sounds.becameHost(target);
        Config.save(server);
        return null;
    }

    /** The world owner or an operator takes the host role back. */
    public static String claim(MinecraftServer server, ServerPlayer by) {
        if (!isOwnerOrOp(by, server)) {
            return "Only the world owner or an operator can claim host.";
        }
        if (isMainHost(by, server)) {
            return "You're already the host.";
        }
        transferTo(by.getUUID());
        announce(server, by.getName().getString() + " took over as host.");
        Sounds.becameHost(by);
        Config.save(server);
        return null;
    }

    private static void announce(MinecraftServer server, String message) {
        server.getPlayerList().broadcastSystemMessage(
                Component.literal("[Craft-A-Lie] " + message).withStyle(ChatFormatting.YELLOW), false);
    }

    /** Short text that changes whenever the host list does (menus use it to know when to redraw). */
    public static String fingerprint() {
        return host + "/" + CO_HOSTS;
    }
}
