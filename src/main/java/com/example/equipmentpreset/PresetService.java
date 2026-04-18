package com.example.equipmentpreset;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Optional;

public final class PresetService {
    private static final String PRESET_TAG = EquipmentPresetMod.MOD_ID + ".selected_preset";

    private static final List<EquipmentPreset> PRESETS = List.of(
            new EquipmentPreset(
                    id("minecraft:diamond_helmet"),
                    id("minecraft:diamond_chestplate"),
                    id("minecraft:diamond_leggings"),
                    id("minecraft:diamond_boots"),
                    id("minecraft:diamond_sword"),
                    id("minecraft:shield")
            ),
            new EquipmentPreset(
                    id("minecraft:netherite_helmet"),
                    id("minecraft:netherite_chestplate"),
                    id("minecraft:netherite_leggings"),
                    id("minecraft:netherite_boots"),
                    id("minecraft:netherite_sword"),
                    id("minecraft:shield")
            ),
            new EquipmentPreset(
                    id("minecraft:iron_helmet"),
                    id("minecraft:iron_chestplate"),
                    id("minecraft:iron_leggings"),
                    id("minecraft:iron_boots"),
                    id("minecraft:iron_sword"),
                    id("minecraft:totem_of_undying")
            )
    );

    private PresetService() {
    }

    public static void cycleAndApply(Player player) {
        int next = (player.getPersistentData().getInt(PRESET_TAG) + 1) % PRESETS.size();
        player.getPersistentData().putInt(PRESET_TAG, next);
        applyPreset(player, PRESETS.get(next));
    }

    private static void applyPreset(Player player, EquipmentPreset preset) {
        switchSlot(player, EquipmentSlot.HEAD, preset.head());
        switchSlot(player, EquipmentSlot.CHEST, preset.chest());
        switchSlot(player, EquipmentSlot.LEGS, preset.legs());
        switchSlot(player, EquipmentSlot.FEET, preset.feet());
        switchSlot(player, EquipmentSlot.MAINHAND, preset.mainHand());
        switchSlot(player, EquipmentSlot.OFFHAND, preset.offHand());
    }

    private static void switchSlot(Player player, EquipmentSlot slot, ResourceLocation targetItemId) {
        Item targetItem = ForgeRegistries.ITEMS.getValue(targetItemId);
        if (targetItem == null || targetItem == Items.AIR) {
            return;
        }

        ItemStack equipped = player.getItemBySlot(slot);
        if (equipped.is(targetItem)) {
            return;
        }

        Optional<ItemStack> pulled = InventoryUtil.pullOneMatching(player, stack -> stack.is(targetItem));
        if (pulled.isEmpty()) {
            return;
        }

        if (!equipped.isEmpty()) {
            player.getInventory().placeItemBackInInventory(equipped.copy(), true);
        }

        player.setItemSlot(slot, pulled.get());
    }

    private static ResourceLocation id(String value) {
        return ResourceLocation.parse(value);
    }

    private record EquipmentPreset(
            ResourceLocation head,
            ResourceLocation chest,
            ResourceLocation legs,
            ResourceLocation feet,
            ResourceLocation mainHand,
            ResourceLocation offHand
    ) {
    }
}

