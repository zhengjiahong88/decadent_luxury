package com.quarantenn.decadent_luxury.inn;

import net.minecraft.server.world.ServerWorld;

public class InnServerServiceAi {
    public static void tick(ServerWorld world, Inn inn, InnStaffEntity staff) {
        if (!staff.isServiceIdle()) {
            staff.resetIdleReturnTicks();
            return;
        }
        var time = world.getTimeOfDay() % 24000L;
        var target = time >= 13000L && staff.hasValidBed(world) ? staff.getBedPos() : staff.getWorkPos();
        staff.moveToDutyPosition(world, target, 20);
    }
}
