package com.quarantenn.decadent_luxury.inn;

import net.minecraft.entity.SpawnReason;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Collections;
import java.util.Comparator;
import java.util.Optional;

public class InnGuestManager {
    private static final long SPAWN_INTERVAL_TICKS = 400L;
    private static final int FOLLOW_TIMEOUT_AGE = 20 * 240;
    private static final long WAIT_TIMEOUT_TICKS = 20 * 60L;
    private static final Direction[] HORIZONTAL_DIRECTIONS = {
            Direction.NORTH,
            Direction.SOUTH,
            Direction.EAST,
            Direction.WEST
    };

    public static void tick(ServerWorld world) {
        if (world.getTime() % 20L == 0L) {
            tickGuests(world);
        }
        if (world.getTime() % SPAWN_INTERVAL_TICKS == 0L) {
            spawnGuests(world);
        }
    }

    private static void spawnGuests(ServerWorld world) {
        for (Inn inn : InnPersistentState.get(world).getInns()) {
            if (!canSpawnGuest(world, inn)) {
                continue;
            }
            if (world.getRandom().nextFloat() > 0.65F) {
                continue;
            }

            InnGuestEntity guest = InnMod.INN_GUEST.create(world, SpawnReason.EVENT);
            if (guest == null) {
                continue;
            }

            int guestCount = 1 + world.getRandom().nextInt(4),
                    nights = 1 + world.getRandom().nextInt(3),
                    budget = 8 + world.getRandom().nextInt(57);
            if (!hasSuitableRoom(inn, guestCount, nights, budget)) {
                continue;
            }
            var spawnPos = nearbyCounterPos(inn.getCounterPos(), world);

            guest.setTargetInnId(inn.getInnId());
            guest.setGuestCount(guestCount);
            guest.setNights(nights);
            guest.setBudget(budget);
            guest.setWaitingSince(world.getTime());
            guest.setGuestState(GuestState.WAITING_FOR_ROOM);
            guest.refreshPositionAndAngles(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, world.getRandom().nextFloat() * 360.0F, 0.0F);
            world.spawnEntity(guest);
        }
    }

    public static boolean spawnGuestNow(ServerWorld world, Inn inn) {
        if (!canSpawnGuest(world, inn)) {
            return false;
        }

        int guestCount = 0, nights = 0, budget = 0;
        for (int attempt = 0; attempt < 16; ++attempt) {
            int candidateCount = 1 + world.getRandom().nextInt(4),
                    candidateNights = 1 + world.getRandom().nextInt(3),
                    candidateBudget = 8 + world.getRandom().nextInt(57);
            if (hasSuitableRoom(inn, candidateCount, candidateNights, candidateBudget)) {
                guestCount = candidateCount;
                nights = candidateNights;
                budget = candidateBudget;
                break;
            }
        }
        if (guestCount == 0) return false;

        InnGuestEntity guest = InnMod.INN_GUEST.create(world, SpawnReason.COMMAND);
        if (guest == null) return false;
        var spawnPos = nearbyCounterPos(inn.getCounterPos(), world);

        guest.setTargetInnId(inn.getInnId());
        guest.setGuestCount(guestCount);
        guest.setNights(nights);
        guest.setBudget(budget);
        guest.setWaitingSince(world.getTime());
        guest.setGuestState(GuestState.WAITING_FOR_ROOM);
        guest.refreshPositionAndAngles(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, world.getRandom().nextFloat() * 360.0F, 0.0F);
        return world.spawnEntity(guest);
    }

    public static Optional<String> getGuestSpawnFailure(ServerWorld world, Inn inn) {
        if (!inn.isOpen()) {
            return Optional.of("客棧尚未開張。");
        }
        if (inn.getCounterPos() == null) {
            return Optional.of("尚未設櫃台。");
        }
        if (!hasLoadedInnkeeper(world, inn)) {
            return Optional.of("找不到已載入的掌櫃。請用 /inn status 看掌櫃是否在場。");
        }
        if (inn.getRooms().stream().noneMatch(room -> room.getState() == RoomState.AVAILABLE)) {
            return Optional.of("沒有 AVAILABLE 空房。");
        }
        return Optional.empty();
    }

    private static boolean canSpawnGuest(ServerWorld world, Inn inn) {
        if (!inn.isOpen() || inn.getCounterPos() == null) {
            return false;
        }
        if (inn.getRooms().stream().noneMatch(room -> room.getState() == RoomState.AVAILABLE)) {
            return false;
        }
        return hasLoadedInnkeeper(world, inn);
    }

    private static boolean hasLoadedInnkeeper(ServerWorld world, Inn inn) {
        return java.util.stream.StreamSupport.stream(world.iterateEntities().spliterator(), false)
                .filter(entity -> entity instanceof InnStaffEntity)
                .map(entity -> (InnStaffEntity) entity)
                .anyMatch(staff -> staff.getRole() == StaffRole.INNKEEPER
                        && staff.getInnId().isPresent()
                        && staff.getInnId().get().equals(inn.getInnId()));
    }


    private static BlockPos nearbyCounterPos(BlockPos counterPos, ServerWorld world) {
        Direction direction = HORIZONTAL_DIRECTIONS[world.getRandom().nextInt(HORIZONTAL_DIRECTIONS.length)];
        var pos = counterPos.offset(direction, 2);
        if (!world.getBlockState(pos).isAir()) {
            pos = counterPos.offset(direction);
        }
        if (!world.getBlockState(pos).isAir()) {
            pos = counterPos.up();
        }
        return pos;
    }

    private static void tickGuests(ServerWorld world) {
        java.util.stream.StreamSupport.stream(world.iterateEntities().spliterator(), false)
                .filter(entity -> entity instanceof InnGuestEntity)
                .map(entity -> (InnGuestEntity) entity)
                .toList()
                .forEach(guest -> tickGuest(world, guest));
    }

    private static void tickGuest(ServerWorld world, InnGuestEntity guest) {
        var inn = guest.getTargetInnId().flatMap(id -> InnPersistentState.get(world).getInn(id));
        if (inn.isEmpty()) {
            guest.discard();
            return;
        }

        refreshGuestStayDisplay(world, inn.get(), guest);

        if (guest.getGuestState() == GuestState.WAITING_FOR_ROOM) {
            tryBookRoom(world, inn.get(), guest);
            return;
        }
        if (guest.getGuestState() == GuestState.FOLLOWING_SERVER) {
            tickFollowingServer(world, inn.get(), guest);
            return;
        }
        if (guest.getGuestState() == GuestState.STAYING) {
            tickStaying(world, inn.get(), guest);
            return;
        }
        if (guest.getGuestState() == GuestState.CHECKING_OUT) {
            tickCheckingOut(world, inn.get(), guest);
            return;
        }
        if (guest.getGuestState() == GuestState.LEAVING) {
            if (guest.tickLeaving()) {
                guest.discard();
            }
        }
    }

    private static void tryBookRoom(ServerWorld world, Inn inn, InnGuestEntity guest) {
        if (InnGuideService.findIdleServer(world, inn, guest.getBlockPos()).isEmpty()) {
            if (guest.getWaitingSince() == 0L) {
                guest.setWaitingSince(world.getTime());
            } else if (world.getTime() - guest.getWaitingSince() >= WAIT_TIMEOUT_TICKS) {
                guest.startLeaving(inn.getCounterPos());
            }
            return;
        }

        var room = chooseRoom(inn, guest);
        if (room.isEmpty()) {
            guest.startLeaving(inn.getCounterPos());
            return;
        }

        InnRoom bookedRoom = room.get();
        var totalPrice = bookedRoom.getPrice() * guest.getNights();
        bookedRoom.setState(RoomState.OCCUPIED);
        bookedRoom.setCurrentGuestId(guest.getUuid());
        bookedRoom.setGuestCount(guest.getGuestCount());
        bookedRoom.setNights(guest.getNights());
        bookedRoom.setCheckoutTime(InnStayManager.checkoutTime(world, guest.getNights()));
        bookedRoom.setNpcGuest(true);
        inn.addBalance(totalPrice);

        var server = InnGuideService.findIdleServer(world, inn, guest.getBlockPos());
        if (server.isEmpty()) {
            bookedRoom.clearStay();
            bookedRoom.setState(RoomState.AVAILABLE);
            guest.setGuestState(GuestState.WAITING_FOR_ROOM);
            return;
        }

        server.get().startGuiding(guest.getUuid(), InnGuideService.buildTargets(inn, bookedRoom));
        guest.setSelectedRoomId(bookedRoom.getRoomId());
        guest.setAssignedStaffId(server.get().getUuid());
        guest.setFollowStartedTime(world.getTime());
        guest.setGuestState(GuestState.FOLLOWING_SERVER);

        InnLedgerService.recordCheckIn(world, inn, guest.getName().getString(), bookedRoom, guest.getGuestCount(), guest.getNights(), totalPrice);
        InnPersistentState.get(world).markDirty();
    }

    private static void refreshGuestStayDisplay(ServerWorld world, Inn inn, InnGuestEntity guest) {
        if (guest.getGuestState() != GuestState.FOLLOWING_SERVER
                && guest.getGuestState() != GuestState.ENTERING_ROOM
                && guest.getGuestState() != GuestState.STAYING) {
            return;
        }
        inn.getRoom(guest.getSelectedRoomId())
                .filter(room -> guest.getUuid().equals(room.getCurrentGuestId()))
                .filter(room -> room.getCheckoutTime() > 0L)
                .ifPresent(room -> guest.updateRemainingDays(room.getCheckoutTime(), world.getTime()));
    }

    private static boolean hasSuitableRoom(Inn inn, int guestCount, int nights, int budget) {
        return inn.getRooms().stream()
                .anyMatch(room -> room.getState() == RoomState.AVAILABLE
                        && room.getBedNumber() >= guestCount
                        && room.getPrice() * nights <= budget);
    }

    private static Optional<InnRoom> chooseRoom(Inn inn, InnGuestEntity guest) {
        return inn.getRooms().stream()
                .filter(room -> room.getState() == RoomState.AVAILABLE)
                .filter(room -> room.getBedNumber() >= guest.getGuestCount())
                .filter(room -> room.getPrice() * guest.getNights() <= guest.getBudget())
                .min(Comparator
                        .comparingInt((InnRoom room) -> room.getBedNumber() - guest.getGuestCount())
                        .thenComparingInt(InnRoom::getPrice));
    }

    private static void tickFollowingServer(ServerWorld world, Inn inn, InnGuestEntity guest) {
        var room = inn.getRoom(guest.getSelectedRoomId());
        if (room.isEmpty() || !guest.getUuid().equals(room.get().getCurrentGuestId())) {
            guest.startLeaving(inn.getCounterPos());
            return;
        }

        if (guest.getBlockPos().getSquaredDistance(room.get().getRoomPos()) <= 25.0D) {
            guest.arriveAtRoom(room.get().getRoomPos());
            return;
        }

        if (guest.getAssignedStaffId().isPresent()
                && world.getEntityAnyDimension(guest.getAssignedStaffId().get()) instanceof InnStaffEntity staff
                && staff.isGuidingReturnTrip()) {
            guest.arriveAtRoom(room.get().getRoomPos());
            return;
        }

        if (guest.getFollowStartedTime() > 0L && world.getTime() - guest.getFollowStartedTime() > FOLLOW_TIMEOUT_AGE) {
            guest.arriveAtRoom(room.get().getRoomPos());
            return;
        }

        if (guest.getAssignedStaffId().isEmpty() || world.getEntityAnyDimension(guest.getAssignedStaffId().get()) == null) {
            guest.arriveAtRoom(room.get().getRoomPos());
        }
    }

    private static void tickStaying(ServerWorld world, Inn inn, InnGuestEntity guest) {
        var room = inn.getRoom(guest.getSelectedRoomId());
        if (room.isEmpty() || !guest.getUuid().equals(room.get().getCurrentGuestId())) {
            guest.startLeaving(inn.getCounterPos());
            return;
        }
        if (room.get().getCheckoutTime() > 0L && world.getTime() >= room.get().getCheckoutTime()) {
            var targets = InnGuideService.buildTargets(inn, room.get());
            Collections.reverse(targets);
            if (targets.isEmpty() || !targets.getLast().equals(inn.getCounterPos())) targets.add(inn.getCounterPos());
            guest.startCheckingOut(targets);
        }
    }

    private static void tickCheckingOut(ServerWorld world, Inn inn, InnGuestEntity guest) {
        var room = inn.getRoom(guest.getSelectedRoomId());
        if (room.isEmpty() || !guest.getUuid().equals(room.get().getCurrentGuestId())) {
            guest.startLeaving(inn.getCounterPos());
            return;
        }
        if (!guest.tickCheckingOut(world)) return;

        room.get().clearStay();
        room.get().setState(RoomState.AVAILABLE);
        InnLedgerService.recordCheckout(world, inn);
        InnPersistentState.get(world).markDirty();
        guest.startLeaving(inn.getCounterPos());
    }
}
