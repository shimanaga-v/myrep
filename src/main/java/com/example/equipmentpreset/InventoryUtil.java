package com.example.equipmentpreset;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.function.Predicate;

public final class InventoryUtil {
    private InventoryUtil() {
    }

    public static Optional<ItemStack> pullOneMatching(Player player, Predicate<ItemStack> matcher) {
        Inventory inventory = player.getInventory();

        for (int i = 0; i < inventory.items.size(); i++) {
            ItemStack stack = inventory.items.get(i);
            if (stack.isEmpty() || !matcher.test(stack)) {
                continue;
            }
            return Optional.of(extractOne(inventory.items, i));
        }

        for (int i = 0; i < inventory.armor.size(); i++) {
            ItemStack stack = inventory.armor.get(i);
            if (stack.isEmpty() || !matcher.test(stack)) {
                continue;
            }
            return Optional.of(extractOne(inventory.armor, i));
        }

        for (int i = 0; i < inventory.offhand.size(); i++) {
            ItemStack stack = inventory.offhand.get(i);
            if (stack.isEmpty() || !matcher.test(stack)) {
                continue;
            }
            return Optional.of(extractOne(inventory.offhand, i));
        }

        return Optional.empty();
    }

    private static ItemStack extractOne(net.minecraft.core.NonNullList<ItemStack> source, int index) {
        ItemStack inSlot = source.get(index);
        ItemStack result = inSlot.copyWithCount(1);
        inSlot.shrink(1);
        if (inSlot.isEmpty()) {
            source.set(index, ItemStack.EMPTY);
        }
        return result;
    }
}
