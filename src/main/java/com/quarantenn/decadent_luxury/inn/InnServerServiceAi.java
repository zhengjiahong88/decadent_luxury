package com.quarantenn.decadent_luxury.inn;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;

public class InnServerServiceAi {
    public static void tick(ServerWorld world, Inn inn, InnStaffEntity staff) {
        if (!staff.isServiceIdle()) {
            staff.resetIdleReturnTicks();
            return;
        }
        var time = world.getTimeOfDay() % 24000L;
        var goingToBed = time >= 13000L && staff.hasValidBed(world);
        var quarters = inn.getStaffQuarters();
        if (quarters == null) {
            staff.moveToDutyPosition(world, goingToBed ? staff.getBedPos() : staff.getWorkPos(), 20);
            return;
        }

        var targets = new ArrayList<BlockPos>();
        if (goingToBed) {
            targets.addAll(quarters.getPath());
            if (quarters.getPos() != null) targets.add(quarters.getPos());
            targets.add(staff.getBedPos());
        } else {
            if (quarters.getPos() != null) targets.add(quarters.getPos());
            for (int index = quarters.getPath().size() - 1; index >= 0; --index)
                targets.add(quarters.getPath().get(index));
            targets.add(staff.getWorkPos());
        }
        staff.followDutyPath(world, targets, goingToBed);
    }
}
