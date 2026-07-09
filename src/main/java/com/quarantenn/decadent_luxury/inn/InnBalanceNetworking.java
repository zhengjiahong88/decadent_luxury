package com.quarantenn.decadent_luxury.inn;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.UUID;

public class InnBalanceNetworking {
    public static void registerServer() {
        PayloadTypeRegistry.playS2C().register(BalancePayload.ID, BalancePayload.CODEC);
    }

    public static void tick(ServerWorld world) {
        if (world.getTime() % 20L != 0L) return;
        for (var player : world.getPlayers()) {
            var inn = InnManager.getInnOwnedBy(world, player);
            ServerPlayNetworking.send(player, inn
                    .map(value -> new BalancePayload(value.getInnId(), value.getBalance()))
                    .orElseGet(() -> new BalancePayload(null, 0L)));
        }
    }

    public record BalancePayload(UUID innId, long balance) implements CustomPayload {
        public static final CustomPayload.Id<BalancePayload> ID = new CustomPayload.Id<>(Identifier.of(InnMod.MOD_ID, "owner_balance"));
        public static final PacketCodec<RegistryByteBuf, BalancePayload> CODEC = CustomPayload.codecOf(BalancePayload::write, BalancePayload::read);

        private static void write(BalancePayload payload, PacketByteBuf buf) {
            buf.writeBoolean(payload.innId() != null);
            if (payload.innId() != null) {
                buf.writeUuid(payload.innId());
                buf.writeLong(payload.balance());
            }
        }

        private static BalancePayload read(PacketByteBuf buf) {
            return buf.readBoolean() ? new BalancePayload(buf.readUuid(), buf.readLong()) : new BalancePayload(null, 0L);
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}
