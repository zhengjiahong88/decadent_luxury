package com.quarantenn.decadent_luxury.inn;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class InnGuideService {
    public static List<BlockPos> buildTargets(Inn inn, InnRoom room) {
        var targets = new ArrayList<>(inn.getEntrancePath());
        inn.getRoomGroup(room.getGroupId()).ifPresent(group -> targets.addAll(group.getPath()));
        targets.add(room.getRoomPos());
        return targets;
    }

    public static Optional<InnStaffEntity> findIdleServer(ServerWorld world, Inn inn, BlockPos nearPos) {
        return java.util.stream.StreamSupport.stream(world.iterateEntities().spliterator(), false)
                .filter(entity -> entity instanceof InnStaffEntity)
                .map(entity -> (InnStaffEntity) entity)
                .filter(staff -> staff.getRole() == StaffRole.SERVER)
                .filter(staff -> staff.getInnId().isPresent() && staff.getInnId().get().equals(inn.getInnId()))
                .filter(InnStaffEntity::isServiceIdle)
                .min(Comparator.comparingDouble(staff -> staff.getBlockPos().getSquaredDistance(nearPos)));
    }
}
