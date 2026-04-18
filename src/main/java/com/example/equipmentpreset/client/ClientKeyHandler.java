package com.example.equipmentpreset.client;

import com.example.equipmentpreset.EquipmentPresetMod;
import com.example.equipmentpreset.network.CyclePresetPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EquipmentPresetMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientKeyHandler {
    public static final KeyMapping CYCLE_PRESET_KEY = new KeyMapping(
            "key.onekey_loadout.cycle",
            InputConstants.KEY_R,
            "key.categories.gameplay"
    );

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(CYCLE_PRESET_KEY);
    }

    @Mod.EventBusSubscriber(modid = EquipmentPresetMod.MOD_ID, value = Dist.CLIENT)
    public static class ClientRuntimeEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }

            while (CYCLE_PRESET_KEY.consumeClick()) {
                EquipmentPresetMod.NETWORK.sendToServer(new CyclePresetPacket());
            }
        }
    }
}
