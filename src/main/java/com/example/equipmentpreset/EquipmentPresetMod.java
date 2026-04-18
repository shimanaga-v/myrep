package com.example.equipmentpreset;

import com.example.equipmentpreset.network.CyclePresetPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod(EquipmentPresetMod.MOD_ID)
public class EquipmentPresetMod {
    public static final String MOD_ID = "onekey_loadout";
    private static final String PROTOCOL_VERSION = "1";
    private static int packetId = 0;

    public static final SimpleChannel NETWORK = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "network"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    public EquipmentPresetMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::onCommonSetup);
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> NETWORK.messageBuilder(CyclePresetPacket.class, packetId++)
                .encoder(CyclePresetPacket::encode)
                .decoder(CyclePresetPacket::decode)
                .consumerMainThread(CyclePresetPacket::handle)
                .add());
    }
}
