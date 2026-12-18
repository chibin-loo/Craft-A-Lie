package com.artlu.craftalie.game;

import com.artlu.craftalie.menu.GameMenu;
import com.artlu.craftalie.menu.SettingsMenu;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public final class GameEvents {
    private GameEvents() {
    }

    public static void register() {
        // Return false = cancel the damage
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(
                (entity, source, amount) -> GameManager.allowDamage(entity, source));

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer player) {
                KitKeeper.beforeDeath(player);
            }
            return true; // always let the death happen normally
        });

        // Right-clicking the Craft-A-Lie star opens the game menu (in the air or at a block)
        UseItemCallback.EVENT.register((player, level, hand) -> openGameMenu(player, hand));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> openGameMenu(player, hand));

        ServerPlayConnectionEvents.JOIN.register(
                (listener, sender, server) -> GameManager.onJoin(listener.getPlayer(), server));
        ServerPlayConnectionEvents.DISCONNECT.register(
                (listener, server) -> GameManager.onLeave(listener.getPlayer(), server));
    }

    /**
     * Only acts on the server. On the host's own client (where the mod is also
     * installed) it passes, so the click still gets sent to the server.
     */
    private static InteractionResult openGameMenu(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer) || !GameItem.is(player.getItemInHand(hand))) {
            return InteractionResult.PASS;
        }
        MinecraftServer server = serverPlayer.level().getServer();
        if (server != null) {
            if (GameManager.isRunning()) {
                GameMenu.open(serverPlayer, server);
            } else {
                SettingsMenu.open(serverPlayer, server);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
