package com.quarantenn.decadent_luxury.inn;

import net.minecraft.server.world.ServerWorld;

public class InnStayManager {
    private static final long TICKS_PER_NIGHT = 24000L;

    public static long checkoutTime(ServerWorld world, int nights) {
        return world.getTime() + nights * TICKS_PER_NIGHT;
    }

    public static void tick(ServerWorld world) {
        if (world.getTime() % 200L != 0L) return;

        InnPersistentState state = InnPersistentState.get(world);
        boolean dirty = false;
        for (Inn inn : state.getInns()) {
            for (InnRoom room : inn.getRooms()) {
                if (room.getState() != RoomState.OCCUPIED || room.getCheckoutTime() <= 0L || room.isNpcGuest()) continue;
                if (world.getTime() < room.getCheckoutTime()) continue;

                room.clearStay();
                room.setState(RoomState.AVAILABLE);
                InnLedgerService.recordCheckout(world, inn);
                dirty = true;
            }
        }

        if (dirty) state.markDirty();
    }
}
