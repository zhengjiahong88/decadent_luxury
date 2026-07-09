package com.quarantenn.decadent_luxury.inn;

import com.quarantenn.decadent_luxury.DecadentLuxury;
import com.quarantenn.decadent_luxury.SettingHammerItem;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Optional;

public class SettingHammerPathParticles {
    private static final int INTERVAL_TICKS = 10;
    private static final int MAX_POINTS_PER_TICK = 96;

    public static void tick(ServerWorld world) {
        if (world.getTime() % INTERVAL_TICKS != 0) {
            return;
        }

        for (ServerPlayerEntity player : world.getPlayers()) {
            showHeldHammerPath(world, player);
        }
    }

    private static void showHeldHammerPath(ServerWorld world, ServerPlayerEntity player) {
        if (showHammerPath(world, player, player.getMainHandStack())) {
            return;
        }
        showHammerPath(world, player, player.getOffHandStack());
    }

    private static boolean showHammerPath(ServerWorld world, ServerPlayerEntity player, ItemStack stack) {
        if (!stack.isOf(DecadentLuxury.SETTING_HAMMER)) {
            return false;
        }

        SettingHammerItem.HammerBinding binding = SettingHammerItem.readBinding(stack);
        if (binding == null) {
            return true;
        }

        var inn = InnPersistentState.get(world).getInn(binding.innId());
        if (inn.isEmpty() || !InnManager.canManage(player, inn.get())) {
            return true;
        }

        if (binding.isInnHammer()) {
            spawnPathParticles(world, player, inn.get().getEntrancePath(), ParticleTypes.HAPPY_VILLAGER);
            return true;
        }

        if (binding.isGroupHammer()) {
            inn.get().getRoomGroup(binding.groupId())
                    .ifPresent(group -> spawnPathParticles(world, player, group.getPath(), ParticleTypes.END_ROD));
            return true;
        }

        if (binding.isStaffQuartersHammer()) {
            var quarters = inn.get().getStaffQuarters();
            if (quarters != null) spawnPathParticles(world, player, quarters.getPath(), ParticleTypes.COMPOSTER);
            return true;
        }

        return true;
    }

    private static void spawnPathParticles(ServerWorld world, ServerPlayerEntity player, List<BlockPos> path, ParticleEffect particle) {
        int count = Math.min(path.size(), MAX_POINTS_PER_TICK);
        for (int index = 0; index < count; ++index) {
            BlockPos pos = path.get(index);
            world.spawnParticles(player, particle, true, true,
                    pos.getX() + 0.5D,
                    pos.getY() + 1.15D,
                    pos.getZ() + 0.5D,
                    2,
                    0.12D,
                    0.08D,
                    0.12D,
                    0.0D);
        }
    }
}
