package com.artlu.craftalie.menu;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.MinecraftServer;

/**
 * Runs menu changes at the end of the tick. Opening a new menu in the middle
 * of handling a click in another one confuses the game, so moving between
 * menus (settings → custom words → back) goes through here.
 */
public final class Menus {
    private static final List<Runnable> LATER = new ArrayList<>();

    private Menus() {
    }

    public static void later(Runnable action) {
        LATER.add(action);
    }

    public static void tick(MinecraftServer server) {
        if (LATER.isEmpty()) {
            return;
        }
        List<Runnable> now = new ArrayList<>(LATER);
        LATER.clear();
        now.forEach(Runnable::run);
    }
}
