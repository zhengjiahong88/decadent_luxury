package com.quarantenn.decadent_luxury.inn;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

public final class InnDoorService {
    private static final double CLOSE_DISTANCE_SQUARED = 6.25D;

    private InnDoorService() {
    }

    public static BlockPos tick(ServerWorld world, PathAwareEntity entity, BlockPos openedDoorPos) {
        BlockPos trackedDoor = normalizeDoorPos(world, openedDoorPos);
        if (trackedDoor != null && shouldCloseDoor(world, entity, trackedDoor)) {
            closeDoor(world, trackedDoor);
            trackedDoor = null;
        }

        if (trackedDoor != null) return trackedDoor;

        BlockPos nearestDoor = findNearestClosedDoor(world, entity);
        if (nearestDoor != null) setDoorOpen(world, nearestDoor, true);
        return nearestDoor;
    }

    public static void closeTrackedDoor(ServerWorld world, BlockPos openedDoorPos) {
        BlockPos doorPos = normalizeDoorPos(world, openedDoorPos);
        if (doorPos != null) closeDoor(world, doorPos);
    }

    private static BlockPos findNearestClosedDoor(ServerWorld world, PathAwareEntity entity) {
        BlockPos center = entity.getBlockPos();
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (BlockPos candidate : BlockPos.iterate(center.add(-1, -1, -1), center.add(1, 1, 1))) {
            BlockPos doorPos = normalizeDoorPos(world, candidate);
            if (doorPos == null) continue;
            BlockState state = world.getBlockState(doorPos);
            if (!DoorBlock.canOpenByHand(state) || state.get(DoorBlock.OPEN)) continue;
            double distance = entity.getBlockPos().getSquaredDistance(doorPos);
            if (distance < nearestDistance) {
                nearest = doorPos.toImmutable();
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private static boolean shouldCloseDoor(ServerWorld world, PathAwareEntity entity, BlockPos doorPos) {
        if (entity.getBlockPos().getSquaredDistance(doorPos) <= CLOSE_DISTANCE_SQUARED) return false;
        Box doorway = new Box(doorPos).expand(1.25D);
        return world.getOtherEntities(entity, doorway, other ->
                other instanceof InnStaffEntity || other instanceof InnGuestEntity).isEmpty();
    }

    private static BlockPos normalizeDoorPos(ServerWorld world, BlockPos pos) {
        if (pos == null) return null;
        BlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock)) {
            return null;
        }
        return state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.down() : pos;
    }

    private static void closeDoor(ServerWorld world, BlockPos doorPos) {
        BlockState state = world.getBlockState(doorPos);
        if (state.getBlock() instanceof DoorBlock && state.get(DoorBlock.OPEN)) {
            setDoorOpen(world, doorPos, false);
        }
    }

    private static void setDoorOpen(ServerWorld world, BlockPos lowerPos, boolean open) {
        setDoorHalfOpen(world, lowerPos, open);
        setDoorHalfOpen(world, lowerPos.up(), open);
    }

    private static void setDoorHalfOpen(ServerWorld world, BlockPos pos, boolean open) {
        BlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock && state.get(DoorBlock.OPEN) != open) {
            world.setBlockState(pos, state.with(DoorBlock.OPEN, open), Block.NOTIFY_ALL);
        }
    }
}
