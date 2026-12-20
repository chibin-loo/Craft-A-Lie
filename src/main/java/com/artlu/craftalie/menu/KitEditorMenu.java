package com.artlu.craftalie.menu;

import com.artlu.craftalie.game.Config;
import com.artlu.craftalie.game.CustomKit;
import com.artlu.craftalie.game.GameItem;
import com.artlu.craftalie.game.GameManager;
import com.artlu.craftalie.game.GameSettings;
import com.artlu.craftalie.game.Hosts;
import com.artlu.craftalie.game.Sounds;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Build the custom kit by putting real items where they should go.
 *
 * <pre>
 *  rows 0-2  main inventory (kit slots 9-35)
 *  row 3     hotbar (kit slots 0-8)
 *  row 4     [helmet][chestplate][leggings][boots][off-hand] [info] . . .
 *  row 5     [back] . [copy my inventory] . [info] . [clear] . [close]
 * </pre>
 *
 * It saves when you close it. Items put in become the kit template; they
 * don't go back to your inventory (in creative, middle-click to copy items).
 */
public final class KitEditorMenu extends ButtonMenu {
    private static final int EDIT_SLOTS = 41;
    private static final int SLOT_INFO = 41;
    private static final int SLOT_BACK = 45;
    private static final int SLOT_COPY = 47;
    private static final int SLOT_SAVE_INFO = 49;
    private static final int SLOT_CLEAR = 51;
    private static final int SLOT_CLOSE = 53;

    private final boolean editable;

    public static void open(ServerPlayer player, MinecraftServer server) {
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, p) -> new KitEditorMenu(containerId, inventory, player, server),
                Component.literal("Custom Kit Editor")));
    }

    private KitEditorMenu(int containerId, Inventory inventory, ServerPlayer viewer, MinecraftServer server) {
        super(containerId, inventory, new SimpleContainer(SIZE), viewer, server);
        this.editable = Hosts.canRun(viewer, server) && !GameManager.isRunning();
        for (int chestSlot = 0; chestSlot < EDIT_SLOTS; chestSlot++) {
            set(chestSlot, CustomKit.get(kitSlot(chestSlot)).copy());
        }
        redraw();
    }

    /** Chest slot → kit slot: the top three rows are the main inventory, row 4 is the hotbar. */
    static int kitSlot(int chestSlot) {
        if (chestSlot < 27) {
            return chestSlot + 9;
        }
        if (chestSlot < 36) {
            return chestSlot - 27;
        }
        return chestSlot; // 36-40: armor and off-hand line up already
    }

    @Override
    protected boolean isEditable(int slot) {
        return editable && slot < EDIT_SLOTS;
    }

    @Override
    protected boolean allowsItemMoves() {
        return editable;
    }

    // ---------- Clicks ----------

    @Override
    protected void onButton(int slot, Click click) {
        if (slot == SLOT_CLOSE) {
            Sounds.uiClick(viewer);
            requestClose();
            return;
        }
        if (slot == SLOT_BACK) {
            Sounds.uiTab(viewer);
            switchTo(() -> SettingsMenu.open(viewer, server, SettingsMenu.Tab.KIT));
            return;
        }
        if (!editable) {
            deny(Hosts.canRun(viewer, server) ? "The kit is locked while a game is running"
                    : "Only hosts can edit the kit");
            return;
        }
        if (slot == SLOT_COPY) {
            copyInventory();
            Sounds.uiClick(viewer);
            tell("Copied your inventory into the kit", ChatFormatting.GREEN);
        } else if (slot == SLOT_CLEAR) {
            if (!click.shift()) {
                deny("Shift-click to empty the whole kit");
                return;
            }
            for (int i = 0; i < EDIT_SLOTS; i++) {
                set(i, ItemStack.EMPTY);
            }
            Sounds.uiClick(viewer);
        }
    }

    private void copyInventory() {
        for (int chestSlot = 0; chestSlot < 36; chestSlot++) {
            ItemStack stack = viewer.getInventory().getItem(kitSlot(chestSlot));
            set(chestSlot, GameItem.is(stack) ? ItemStack.EMPTY : stack.copy());
        }
        for (int slot = 36; slot < EDIT_SLOTS; slot++) {
            set(slot, viewer.getItemBySlot(CustomKit.equipmentFor(slot)).copy());
        }
    }

    @Override
    protected void onClosed() {
        if (!editable) {
            return;
        }
        for (int chestSlot = 0; chestSlot < EDIT_SLOTS; chestSlot++) {
            ItemStack stack = buttons.getItem(chestSlot);
            CustomKit.set(kitSlot(chestSlot), GameItem.is(stack) ? ItemStack.EMPTY : stack);
        }
        int items = CustomKit.itemCount();
        String message = "Custom kit saved (" + items + " item" + (items == 1 ? "" : "s") + ")";
        if (items > 0 && GameSettings.kitMode == GameSettings.KitMode.STANDARD) {
            GameSettings.kitMode = GameSettings.KitMode.CUSTOM;
            message += ". Kit type switched to Custom.";
        }
        Config.save(server);
        viewer.sendSystemMessage(Component.literal("[Craft-A-Lie] " + message).withStyle(ChatFormatting.GREEN));
        Sounds.saved(viewer);
    }

    // ---------- Drawing ----------

    @Override
    protected String state() {
        return String.valueOf(editable);
    }

    @Override
    protected void render() {
        ItemStack gray = Icon.filler(Items.STAINED_GLASS_PANE.gray());
        ItemStack black = Icon.filler(Items.STAINED_GLASS_PANE.black());
        for (int i = EDIT_SLOTS; i < SIZE; i++) {
            set(i, (i < 45 ? gray : black).copy());
        }
        set(SLOT_INFO, Icon.of(Items.ARMOR_STAND).name("◀ Armor and off-hand", ChatFormatting.WHITE)
                .line("The five slots to the left are:", ChatFormatting.GRAY)
                .line("helmet, chestplate, leggings,", ChatFormatting.GRAY)
                .line("boots, off-hand", ChatFormatting.GRAY)
                .blank()
                .line("The row above them is the hotbar;", ChatFormatting.GRAY)
                .line("the top three rows are the rest", ChatFormatting.GRAY)
                .line("of the inventory.", ChatFormatting.GRAY).build());
        set(SLOT_BACK, Icon.of(Items.ARROW).name("Back to settings", ChatFormatting.WHITE)
                .line("Saves the kit first", ChatFormatting.GRAY).build());
        set(SLOT_COPY, Icon.of(Items.HOPPER).name("Copy my inventory", ChatFormatting.AQUA)
                .line("Fill the kit from what you're", ChatFormatting.GRAY)
                .line("carrying and wearing right now", ChatFormatting.GRAY)
                .blank().line("Click to copy", ChatFormatting.YELLOW).build());
        Icon info = Icon.of(Items.CHEST).name("Custom kit", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .line("Everyone gets exactly this,", ChatFormatting.GRAY)
                .line("slot for slot, when the kit type", ChatFormatting.GRAY)
                .line("is set to Custom.", ChatFormatting.GRAY)
                .blank()
                .line("Saves when you close this menu.", ChatFormatting.GREEN)
                .line("Tip: in creative, middle-click items", ChatFormatting.DARK_GRAY)
                .line("to copy them in.", ChatFormatting.DARK_GRAY);
        if (!editable) {
            info.blank().line("✖ View only", ChatFormatting.RED);
        }
        set(SLOT_SAVE_INFO, info.build());
        set(SLOT_CLEAR, Icon.of(Items.LAVA_BUCKET).name("Clear kit", ChatFormatting.RED)
                .line("Empties every slot", ChatFormatting.GRAY)
                .blank().line("Shift-click to clear", ChatFormatting.YELLOW).build());
        set(SLOT_CLOSE, Icon.of(Items.BARRIER).name("Save and close", ChatFormatting.RED).build());
    }
}
