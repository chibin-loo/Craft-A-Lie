package com.artlu.craftalie.menu;

import com.artlu.craftalie.game.Sounds;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A 6-row chest whose items are buttons. Subclasses say what to draw
 * (render), when it needs redrawing (state), and what clicks do (onButton).
 * Everything happens on the server, so players don't need the mod installed.
 */
public abstract class ButtonMenu extends ChestMenu {
    protected static final int SIZE = 54;

    public enum Click {
        LEFT, RIGHT, SHIFT_LEFT, SHIFT_RIGHT;

        public boolean right() {
            return this == RIGHT || this == SHIFT_RIGHT;
        }

        public boolean shift() {
            return this == SHIFT_LEFT || this == SHIFT_RIGHT;
        }
    }

    protected final ServerPlayer viewer;
    protected final MinecraftServer server;
    protected final SimpleContainer buttons;

    private boolean closeRequested = false;
    private String renderedState = null;

    protected ButtonMenu(int containerId, Inventory inventory, SimpleContainer buttons, ServerPlayer viewer,
            MinecraftServer server) {
        super(MenuType.GENERIC_9x6, containerId, inventory, buttons, 6);
        this.buttons = buttons;
        this.viewer = viewer;
        this.server = server;
    }

    /** Draws every button. Called when first opened and whenever state() changes. */
    protected abstract void render();

    /** Text that changes whenever the menu needs redrawing. */
    protected abstract String state();

    protected abstract void onButton(int slot, Click click);

    /** Slots the player can put real items into (only the kit editor has any). */
    protected boolean isEditable(int slot) {
        return false;
    }

    /** Whether the player can move items around their own inventory while this is open. */
    protected boolean allowsItemMoves() {
        return false;
    }

    /** Called when the menu closes, for whatever reason. */
    protected void onClosed() {
    }

    // ---------- Plumbing ----------

    @Override
    public final void clicked(int slotId, int clickData, ContainerInput input, Player player) {
        if (closeRequested) {
            return;
        }
        if (slotId >= 0 && slotId < SIZE && !isEditable(slotId)) {
            Click click = switch (input) {
                case PICKUP -> clickData == 1 ? Click.RIGHT : Click.LEFT;
                case QUICK_MOVE -> clickData == 1 ? Click.SHIFT_RIGHT : Click.SHIFT_LEFT;
                default -> null; // number keys, drop, middle-click, double-click, dragging: ignore
            };
            if (click != null) {
                onButton(slotId, click);
            }
            return;
        }
        if (allowsItemMoves()) {
            super.clicked(slotId, clickData, input, player);
        }
    }

    /** Called every tick while open: redraw if anything changed. */
    @Override
    public void broadcastChanges() {
        if (renderedState == null || !state().equals(renderedState)) {
            redraw();
        }
        super.broadcastChanges();
    }

    protected final void redraw() {
        render();
        renderedState = state();
    }

    /** The game closes the menu on the next tick (see stillValid). */
    protected final void requestClose() {
        closeRequested = true;
    }

    @Override
    public boolean stillValid(Player player) {
        return !closeRequested;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        onClosed();
    }

    // ---------- Helpers for subclasses ----------

    protected final void set(int slot, ItemStack stack) {
        buttons.setItem(slot, stack);
    }

    /** Black top and bottom rows, empty middle (except editable slots, left alone). */
    protected final void drawFrame() {
        ItemStack black = Icon.filler(Items.STAINED_GLASS_PANE.black());
        for (int i = 0; i < SIZE; i++) {
            if (isEditable(i)) {
                continue;
            }
            buttons.setItem(i, (i < 9 || i >= 45) ? black.copy() : ItemStack.EMPTY);
        }
    }

    protected final ItemStack closeButton() {
        return Icon.of(Items.BARRIER).name("Close", ChatFormatting.RED).build();
    }

    protected final void deny(String message) {
        viewer.sendOverlayMessage(Component.literal(message).withStyle(ChatFormatting.RED));
        Sounds.uiDeny(viewer);
    }

    protected final void tell(String message, ChatFormatting color) {
        viewer.sendOverlayMessage(Component.literal(message).withStyle(color));
    }

    /** Opens another menu at the end of this tick (it replaces this one). */
    protected final void switchTo(Runnable open) {
        Menus.later(open);
    }

    protected static String formatTime(int seconds) {
        if (seconds < 60) {
            return seconds + "s";
        }
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
