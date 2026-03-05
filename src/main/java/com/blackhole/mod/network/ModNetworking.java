package com.blackhole.mod.network;

import com.blackhole.mod.BlackHoleMod;
import com.blackhole.mod.item.ModItems;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public class ModNetworking {
    public static final Identifier SPAWN_WAND_PACKET_ID = Identifier.of(BlackHoleMod.MOD_ID, "spawn_wand");

    public record SpawnWandPayload() implements CustomPayload {
        public static final Id<SpawnWandPayload> ID = new Id<>(SPAWN_WAND_PACKET_ID);
        public static final PacketCodec<RegistryByteBuf, SpawnWandPayload> CODEC = PacketCodec.unit(new SpawnWandPayload());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void registerServerPackets() {
        PayloadTypeRegistry.playC2S().register(SpawnWandPayload.ID, SpawnWandPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SpawnWandPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();

            context.server().execute(() -> {
                // Check if player already has the wand
                boolean hasWand = false;
                for (int i = 0; i < player.getInventory().size(); i++) {
                    if (player.getInventory().getStack(i).isOf(ModItems.BLACK_HOLE_WAND)) {
                        hasWand = true;
                        break;
                    }
                }

                if (!hasWand) {
                    // Give the player the wand
                    ItemStack wand = new ItemStack(ModItems.BLACK_HOLE_WAND);
                    player.giveItemStack(wand);
                    BlackHoleMod.LOGGER.info("Gave Black Hole Wand to " + player.getName().getString());
                }
            });
        });
    }
}
