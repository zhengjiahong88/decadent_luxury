package com.quarantenn.decadent_luxury.inn;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.Optional;
import java.util.UUID;

public class InnOrderManager {
    public static boolean placeOrder(ServerPlayerEntity player, String menuItemId) {
        player.sendMessage(Text.literal("本店暫不備送餐，酒菜之事容後再議。"), false);
        return false;
    }

    public static Optional<InnStaffEntity> findIdleServer(ServerWorld world, Inn inn) {
        return Optional.empty();
    }

    public static Optional<ServiceOrder> getOrder(Inn inn, UUID orderId) {
        return Optional.empty();
    }

    public static void cancelAndRefund(ServerWorld world, Inn inn, ServiceOrder order, String reason) {
    }

    public static void processPendingRefunds(ServerWorld world) {
    }
}
