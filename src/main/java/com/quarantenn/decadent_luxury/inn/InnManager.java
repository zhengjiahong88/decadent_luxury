package com.quarantenn.decadent_luxury.inn;

import net.minecraft.entity.SpawnReason;
import net.minecraft.block.LecternBlock;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

public class InnManager {
    public static Optional<Inn> getNearestInn(ServerWorld world, BlockPos pos) {
        return InnPersistentState.get(world).getInns().stream()
                .min(Comparator.comparingDouble(inn -> {
                    BlockPos anchor = inn.getCounterPos() != null ? inn.getCounterPos() : inn.getEntrancePos();
                    if (anchor == null) return 0D;
                    return anchor.getSquaredDistance(pos);
                }));
    }

    public static Optional<Inn> getInnForGuest(ServerWorld world, UUID guestId) {
        return InnPersistentState.get(world).getInns().stream()
                .filter(inn -> inn.getRooms().stream().anyMatch(room -> guestId.equals(room.getCurrentGuestId())))
                .findFirst();
    }

    public static Optional<Inn> getInnOwnedBy(ServerWorld world, UUID ownerId) {
        return InnPersistentState.get(world).getInns().stream()
                .filter(inn -> ownerId.equals(inn.getOwnerId()))
                .findFirst();
    }

    public static Optional<Inn> getInnOwnedBy(ServerWorld world, ServerPlayerEntity player) {
        return getInnOwnedBy(world, player.getUuid());
    }

    public static boolean canManage(ServerPlayerEntity player, Inn inn) {
        return player.getUuid().equals(inn.getOwnerId());
    }

    public static Optional<String> getOpenFailure(Inn inn) {
        if (inn.getCounterPos() == null) return Optional.of("尚未設櫃台；請以設定槌右鍵有書講台。");
        if (inn.getRooms().stream().noneMatch(room -> room.getState() == RoomState.AVAILABLE))
            return Optional.of("尚無可住房間；請先建立房間組別，再以組別設定槌右鍵寫有房號的告示牌登記客房。");
        if (inn.getStaffIds().isEmpty()) return Optional.of("尚無掌櫃坐鎮；請以設定槌右鍵有書講台。");
        return Optional.empty();
    }

    public static InnStaffEntity setCounterAndSpawnInnkeeper(ServerWorld world, Inn inn, BlockPos counterPos, ServerPlayerEntity player) {
        inn.setCounterPos(counterPos);
        var facing = world.getBlockState(counterPos).get(LecternBlock.FACING);
        BlockPos spawnPos = counterPos.offset(facing);
        var lookDirection = facing.getOpposite();
        var yaw = (float) (Math.toDegrees(Math.atan2(lookDirection.getOffsetZ(), lookDirection.getOffsetX())) - 90.0D);
        return spawnStaff(world, inn, spawnPos, yaw, StaffRole.INNKEEPER, spawnPos, null, "掌櫃");
    }

    public static BlockPos getInnkeeperWorkPos(ServerWorld world, BlockPos counterPos) {
        var state = world.getBlockState(counterPos);
        return state.getBlock() instanceof LecternBlock
                ? counterPos.offset(state.get(LecternBlock.FACING))
                : counterPos;
    }

    public static InnStaffEntity spawnServer(ServerWorld world, Inn inn, ServerPlayerEntity player, BlockPos bedPos) {
        if (inn.getCounterPos() == null) return null;

        BlockPos spawnPos = bedPos.up();
        return spawnStaff(world, inn, spawnPos, player.getYaw(), StaffRole.SERVER, inn.getCounterPos(), bedPos, "店小二");
    }

    private static InnStaffEntity spawnStaff(ServerWorld world, Inn inn, BlockPos spawnPos, float yaw, StaffRole role, BlockPos workPos, BlockPos bedPos, String name) {
        InnStaffEntity staff = InnMod.INN_STAFF.create(world, SpawnReason.COMMAND);
        if (staff == null) return null;

        staff.refreshPositionAndAngles(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, yaw, 0.0F);
        staff.setInnId(inn.getInnId());
        staff.setRole(role);
        staff.setWorkPos(workPos);
        staff.setBedPos(bedPos);
        staff.setCustomName(Text.literal(name));
        staff.setCustomNameVisible(true);
        world.spawnEntity(staff);

        inn.addEmployee(new InnEmployee(staff.getUuid(), role, bedPos));
        InnPersistentState.get(world).markDirty();
        return staff;
    }
}
