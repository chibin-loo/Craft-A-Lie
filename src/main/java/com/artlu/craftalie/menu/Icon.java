package com.artlu.craftalie.menu;

import java.util.ArrayList;
import java.util.List;

import com.mojang.authlib.GameProfile;

import it.unimi.dsi.fastutil.objects.ReferenceSortedSets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Builds the item stacks shown as buttons in the settings menu: a name, some
 * lore lines, an optional glint, and none of the item's usual tooltip lines
 * (attack damage, enchantments and so on).
 */
public final class Icon {
    private final ItemStack stack;
    private final List<Component> lore = new ArrayList<>();
    private boolean hideTooltip = false;

    private Icon(Item item) {
        this.stack = new ItemStack(item);
    }

    public static Icon of(Item item) {
        return new Icon(item);
    }

    /** A pane (or other item) with no tooltip at all, for decoration. */
    public static ItemStack filler(Item item) {
        Icon icon = new Icon(item);
        icon.hideTooltip = true;
        return icon.build();
    }

    public Icon name(Component name) {
        // ITEM_NAME (not CUSTOM_NAME) so it isn't drawn in italics.
        stack.set(DataComponents.ITEM_NAME, name);
        return this;
    }

    public Icon name(String text, ChatFormatting... style) {
        return name(Component.literal(text).withStyle(style));
    }

    public Icon line(String text, ChatFormatting... style) {
        lore.add(text(text, style));
        return this;
    }

    public Icon line(Component line) {
        lore.add(line);
        return this;
    }

    public Icon blank() {
        lore.add(Component.empty());
        return this;
    }

    /** A player head showing this player's skin. */
    public static Icon head(ServerPlayer player) {
        Icon icon = new Icon(Items.PLAYER_HEAD);
        GameProfile profile = player.getGameProfile();
        icon.stack.set(DataComponents.PROFILE, profile.properties().isEmpty()
                ? ResolvableProfile.createUnresolved(profile.id())
                : ResolvableProfile.createResolved(profile));
        return icon;
    }

    public Icon glow(boolean glow) {
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glow);
        return this;
    }

    /** Shows a number on the icon, like a stack of items (1 to 99). */
    public Icon count(int count) {
        int shown = Math.max(1, Math.min(99, count));
        if (shown > stack.getMaxStackSize()) {
            stack.set(DataComponents.MAX_STACK_SIZE, 99);
        }
        stack.setCount(shown);
        return this;
    }

    public ItemStack build() {
        if (!lore.isEmpty()) {
            stack.set(DataComponents.LORE, new ItemLore(List.copyOf(lore)));
        }
        if (hideTooltip) {
            stack.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, ReferenceSortedSets.emptySet()));
        } else {
            // Keep our name and lore, hide everything else the item would normally show.
            TooltipDisplay display = TooltipDisplay.DEFAULT;
            for (TypedDataComponent<?> component : stack.getComponents()) {
                if (component.type() != DataComponents.ITEM_NAME && component.type() != DataComponents.LORE) {
                    display = display.withHidden(component.type(), true);
                }
            }
            stack.set(DataComponents.TOOLTIP_DISPLAY, display);
        }
        return stack;
    }

    /** Lore is purple and italic unless told otherwise, so every line sets both. */
    public static MutableComponent text(String text, ChatFormatting... style) {
        return Component.literal(text).withStyle(s -> s.withItalic(false)).withStyle(style);
    }
}
