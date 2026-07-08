package com.quarantenn.decadent_luxury.inn;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

public class InnEconomy {
    public static boolean removeEmeralds(ServerPlayerEntity player, int amount) {
        int total = 0;
        for (int slot = 0; slot < player.getInventory().size(); ++slot) {
            var stack = player.getInventory().getStack(slot);
            if (stack.isOf(Items.EMERALD)) total += stack.getCount();
        }
        if (total < amount) return false;

        int remaining = amount;
        for (int slot = 0; slot < player.getInventory().size() && remaining > 0; ++slot) {
            var stack = player.getInventory().getStack(slot);
            if (!stack.isOf(Items.EMERALD)) continue;
            var removed = Math.min(remaining, stack.getCount());
            stack.decrement(removed);
            remaining -= removed;
        }
        player.getInventory().markDirty();
        return true;
    }

    public static void refundEmeralds(ServerPlayerEntity player, int amount) {
        giveEmeralds(player, amount);
    }

    public static void giveEmeralds(ServerPlayerEntity player, int amount) {
        int remaining = amount;
        while (remaining > 0) {
            var count = Math.min(remaining, Items.EMERALD.getMaxCount());
            var stack = new ItemStack(Items.EMERALD, count);
            if (!player.giveItemStack(stack)) player.dropItem(stack, false);
            remaining -= count;
        }
    }
}
