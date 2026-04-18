package com.example.equipmentpreset.network;

import com.example.equipmentpreset.PresetService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CyclePresetPacket {
    public static void encode(CyclePresetPacket message, FriendlyByteBuf buffer) {
    }

    public static CyclePresetPacket decode(FriendlyByteBuf buffer) {
        return new CyclePresetPacket();
    }

    public static void handle(CyclePresetPacket message, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                PresetService.cycleAndApply(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
