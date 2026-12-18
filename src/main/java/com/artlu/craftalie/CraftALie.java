package com.artlu.craftalie;

import com.artlu.craftalie.game.Config;
import com.artlu.craftalie.game.GameEvents;
import com.artlu.craftalie.game.GameItem;
import com.artlu.craftalie.game.GameManager;
import com.artlu.craftalie.game.KitKeeper;
import com.artlu.craftalie.menu.Menus;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CraftALie implements ModInitializer {
    public static final String MOD_ID = "craftalie";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        CraftALieCommands.register();
        GameEvents.register();
        ServerLifecycleEvents.SERVER_STARTED.register(Config::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(Config::save);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            GameManager.reset();
            KitKeeper.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(GameManager::tick);
        ServerTickEvents.END_SERVER_TICK.register(KitKeeper::tick);
        ServerTickEvents.END_SERVER_TICK.register(Menus::tick);
        ServerTickEvents.END_SERVER_TICK.register(GameItem::lobbyTick);
        LOGGER.info("Craft-A-Lie loaded!");
    }
}