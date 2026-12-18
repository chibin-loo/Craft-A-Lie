package com.artlu.craftalie.game;

import java.util.Arrays;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The host's own kit, edited in the kit editor menu.
 * Slots 0-8 hotbar, 9-35 main inventory, 36-39 helmet/chestplate/leggings/boots, 40 off-hand.
 */
public final class CustomKit {
    public static final int SIZE = 41;
    public static final EquipmentSlot[] EQUIPMENT = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND };

    private static final ItemStack[] SLOTS = new ItemStack[SIZE];

    static {
        clear();
    }

    private CustomKit() {
    }

    public static ItemStack get(int slot) {
        return SLOTS[slot];
    }

    public static void set(int slot, ItemStack stack) {
        SLOTS[slot] = stack == null ? ItemStack.EMPTY : stack.copy();
    }

    public static void clear() {
        Arrays.fill(SLOTS, ItemStack.EMPTY);
    }

    public static boolean isEmpty() {
        for (ItemStack stack : SLOTS) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static int itemCount() {
        int n = 0;
        for (ItemStack stack : SLOTS) {
            if (!stack.isEmpty()) {
                n++;
            }
        }
        return n;
    }

    /** Total rockets in the kit, used for topping up each round. */
    public static int rocketCount() {
        int n = 0;
        for (ItemStack stack : SLOTS) {
            if (stack.is(Items.FIREWORK_ROCKET)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    /** For slots 36-40: which equipment slot they stand for. */
    public static EquipmentSlot equipmentFor(int slot) {
        return slot >= 36 && slot < SIZE ? EQUIPMENT[slot - 36] : null;
    }
}
