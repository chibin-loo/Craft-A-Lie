package com.artlu.craftalie.game;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/**
 * The "Craft-A-Lie" item everyone carries during a game. Right-clicking it opens
 * the in-game menu (see GameEvents). Exactly one per player is kept in place:
 * lost ones come back, extras (picked up from someone else) are removed.
 */
public final class GameItem {
    private static final String TAG = "craftalie_menu";
    /** Hotbar slot it goes in if that slot is free (the kit leaves 5 and 6 empty). */
    private static final int PREFERRED_SLOT = 6;

    private GameItem() {
    }

    public static ItemStack create() {
        ItemStack stack = new ItemStack(Items.NETHER_STAR);
        stack.set(DataComponents.ITEM_NAME, Component.literal("Craft-A-Lie").withStyle(ChatFormatting.GOLD));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Right-click to open").withStyle(s -> s.withItalic(false))
                        .withStyle(ChatFormatting.YELLOW),
                Component.literal("In a game: your word, voting, skipping").withStyle(s -> s.withItalic(false))
                        .withStyle(ChatFormatting.GRAY),
                Component.literal("Between games (hosts): settings").withStyle(s -> s.withItalic(false))
                        .withStyle(ChatFormatting.GRAY))));
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(TAG, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static boolean is(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(TAG);
    }

    public static void give(ServerPlayer player) {
        if (count(player) > 0) {
            return;
        }
        if (player.getInventory().getItem(PREFERRED_SLOT).isEmpty()) {
            player.getInventory().setItem(PREFERRED_SLOT, create());
        } else {
            player.getInventory().placeItemBackInInventory(create(), Prediction.SERVER_ONLY);
        }
    }

    public static void removeFrom(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (is(player.getInventory().getItem(i))) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
        if (is(player.getItemBySlot(EquipmentSlot.OFFHAND))) {
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
    }

    public static void removeFromEveryone(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            removeFrom(player);
        }
    }

    /**
     * Once a second between games: hosts and co-hosts carry one (if the host
     * star setting is on), so they can open settings without a command.
     */
    public static void lobbyTick(MinecraftServer server) {
        if (GameManager.isRunning() || server.getTickCount() % 20 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean wants = GameSettings.hostStar && Hosts.canRun(player, server);
            int have = count(player);
            if (!wants) {
                if (have > 0) {
                    removeFrom(player);
                }
            } else if (!player.isDeadOrDying() && have != 1) {
                removeFrom(player);
                give(player);
            }
        }
    }

    /** Once a second during a game: participants have exactly one, nobody else has any. */
    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!GameManager.isParticipant(player)) {
                removeFrom(player);
                continue;
            }
            if (player.isDeadOrDying()) {
                continue;
            }
            int have = count(player);
            if (have == 0) {
                give(player);
            } else if (have > 1) {
                removeFrom(player);
                give(player);
            }
        }
    }

    private static int count(ServerPlayer player) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (is(player.getInventory().getItem(i))) {
                n++;
            }
        }
        return n;
    }
}
