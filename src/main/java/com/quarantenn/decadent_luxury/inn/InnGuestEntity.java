package com.quarantenn.decadent_luxury.inn;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.block.AbstractSignBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.WallHangingSignBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class InnGuestEntity extends PathAwareEntity {
    private UUID targetInnId;
    private int guestCount = 1;
    private int nights = 1;
    private int budget;
    private int selectedRoomId;
    private UUID assignedStaffId;
    private long followStartedTime;
    private GuestState state = GuestState.GOING_TO_COUNTER;
    private BlockPos roomEntryTarget;
    private int roomEntryTicks;
    private BlockPos openedDoorPos;
    private BlockPos checkoutTarget;
    private final List<BlockPos> checkoutRemainingTargets = new ArrayList<>();
    private int checkoutTravelTicks;
    private long waitingSince;
    private BlockPos leavingTarget;
    private int leavingTicks;
    private int remainingDays = -1;

    public InnGuestEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
        super(entityType, world);
        setPersistent();
        getNavigation().setCanOpenDoors(true);
        refreshGuestDisplayName();
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
        this.goalSelector.add(8, new LookAroundGoal(this));
    }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        view.putNullable("target_inn_id", Uuids.CODEC, targetInnId);
        view.putInt("guest_count", guestCount);
        view.putInt("nights", nights);
        view.putInt("budget", budget);
        view.putInt("selected_room_id", selectedRoomId);
        view.putNullable("assigned_staff_id", Uuids.CODEC, assignedStaffId);
        view.putLong("follow_started_time", followStartedTime);
        view.put("guest_state", GuestState.CODEC, state);
        view.putNullable("room_entry_target", BlockPos.CODEC, roomEntryTarget);
        view.putInt("room_entry_ticks", roomEntryTicks);
        view.putNullable("opened_door_pos", BlockPos.CODEC, openedDoorPos);
        view.putNullable("checkout_target", BlockPos.CODEC, checkoutTarget);
        view.put("checkout_remaining_targets", BlockPos.CODEC.listOf(), checkoutRemainingTargets);
        view.putInt("checkout_travel_ticks", checkoutTravelTicks);
        view.putLong("waiting_since", waitingSince);
        view.putNullable("leaving_target", BlockPos.CODEC, leavingTarget);
        view.putInt("leaving_ticks", leavingTicks);
        view.putInt("remaining_days", remainingDays);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        targetInnId = view.read("target_inn_id", Uuids.CODEC).orElse(null);
        guestCount = clamp(view.getInt("guest_count", 1), 1, 4);
        nights = Math.max(1, view.getInt("nights", 1));
        budget = Math.max(0, view.getInt("budget", 0));
        selectedRoomId = Math.max(0, view.getInt("selected_room_id", 0));
        assignedStaffId = view.read("assigned_staff_id", Uuids.CODEC).orElse(null);
        followStartedTime = view.getLong("follow_started_time", 0L);
        state = view.read("guest_state", GuestState.CODEC).orElse(GuestState.GOING_TO_COUNTER);
        roomEntryTarget = view.read("room_entry_target", BlockPos.CODEC).orElse(null);
        roomEntryTicks = view.getInt("room_entry_ticks", 0);
        openedDoorPos = view.read("opened_door_pos", BlockPos.CODEC).orElse(null);
        checkoutTarget = view.read("checkout_target", BlockPos.CODEC).orElse(null);
        checkoutRemainingTargets.clear();
        checkoutRemainingTargets.addAll(view.read("checkout_remaining_targets", BlockPos.CODEC.listOf()).orElse(List.of()));
        checkoutTravelTicks = view.getInt("checkout_travel_ticks", 0);
        waitingSince = view.getLong("waiting_since", 0L);
        leavingTarget = view.read("leaving_target", BlockPos.CODEC).orElse(null);
        leavingTicks = view.getInt("leaving_ticks", 0);
        remainingDays = view.getInt("remaining_days", -1);
        refreshGuestDisplayName();
    }

    @Override
    protected void mobTick(ServerWorld world) {
        super.mobTick(world);
        openedDoorPos = InnDoorService.tick(world, this, openedDoorPos);
        if (state == GuestState.ENTERING_ROOM) {
            tickEnteringRoom(world);
            return;
        }
        if (state != GuestState.FOLLOWING_SERVER || assignedStaffId == null || age % 10 != 0) {
            return;
        }
        if (world.getEntityAnyDimension(assignedStaffId) instanceof InnStaffEntity staff) {
            getLookControl().lookAt(staff, 30.0F, 30.0F);
            double distance = getBlockPos().getSquaredDistance(staff.getBlockPos());
            if (distance > 144.0D) {
                getNavigation().startMovingTo(staff, 1.35D);
            } else if (distance > 9.0D) {
                getNavigation().startMovingTo(staff, 1.15D);
            } else if (distance > 4.0D) {
                getNavigation().startMovingTo(staff, 0.9D);
            }
        }
    }

    @Override
    public void onDeath(DamageSource damageSource) {
        if (getEntityWorld() instanceof ServerWorld world) {
            InnDoorService.closeTrackedDoor(world, openedDoorPos);
            if (targetInnId != null && selectedRoomId > 0) {
                var state = InnPersistentState.get(world);
                state.getInn(targetInnId)
                        .flatMap(inn -> inn.getRoom(selectedRoomId))
                        .filter(room -> getUuid().equals(room.getCurrentGuestId()))
                        .ifPresent(room -> {
                            room.clearStay();
                            room.setState(RoomState.AVAILABLE);
                            state.markDirty();
                        });
            }
            java.util.stream.StreamSupport.stream(world.iterateEntities().spliterator(), false)
                    .filter(entity -> entity instanceof InnStaffEntity)
                    .map(entity -> (InnStaffEntity) entity)
                    .forEach(staff -> staff.cancelGuidingGuest(getUuid()));
        }
        super.onDeath(damageSource);
    }

    public Optional<UUID> getTargetInnId() {
        return Optional.ofNullable(targetInnId);
    }

    public void setTargetInnId(UUID targetInnId) {
        this.targetInnId = targetInnId;
    }

    public int getGuestCount() {
        return guestCount;
    }

    public void setGuestCount(int guestCount) {
        this.guestCount = clamp(guestCount, 1, 4);
        refreshGuestDisplayName();
    }

    public int getNights() {
        return nights;
    }

    public void setNights(int nights) {
        this.nights = Math.max(1, nights);
    }

    public int getBudget() {
        return budget;
    }

    public void setBudget(int budget) {
        this.budget = Math.max(0, budget);
    }

    public int getSelectedRoomId() {
        return selectedRoomId;
    }

    public void setSelectedRoomId(int selectedRoomId) {
        this.selectedRoomId = Math.max(0, selectedRoomId);
    }

    public Optional<UUID> getAssignedStaffId() {
        return Optional.ofNullable(assignedStaffId);
    }

    public void setAssignedStaffId(UUID assignedStaffId) {
        this.assignedStaffId = assignedStaffId;
    }

    public long getFollowStartedTime() {
        return followStartedTime;
    }

    public void setFollowStartedTime(long followStartedTime) {
        this.followStartedTime = followStartedTime;
    }

    public long getWaitingSince() {
        return waitingSince;
    }

    public void setWaitingSince(long waitingSince) {
        this.waitingSince = waitingSince;
    }

    public GuestState getGuestState() {
        return state;
    }

    public void setGuestState(GuestState state) {
        this.state = state == null ? GuestState.GOING_TO_COUNTER : state;
        refreshGuestDisplayName();
    }

    public void updateRemainingDays(long checkoutTime, long currentTime) {
        var remainingTicks = checkoutTime - currentTime;
        remainingDays = Math.max(1, (int) ((remainingTicks + 23999L) / 24000L));
        refreshGuestDisplayName();
    }

    public void arriveAtRoom() {
        assignedStaffId = null;
        followStartedTime = 0L;
        state = GuestState.STAYING;
        refreshGuestDisplayName();
        getNavigation().stop();
    }

    public void arriveAtRoom(BlockPos roomPos) {
        assignedStaffId = null;
        followStartedTime = 0L;
        roomEntryTarget = findRoomEntryTarget(roomPos);
        roomEntryTicks = 20 * 20;
        state = GuestState.ENTERING_ROOM;
        refreshGuestDisplayName();
        getNavigation().startMovingTo(
                roomEntryTarget.getX() + 0.5D,
                roomEntryTarget.getY(),
                roomEntryTarget.getZ() + 0.5D,
                0.9D
        );
    }

    public void startCheckingOut(List<BlockPos> returnTargets) {
        state = GuestState.CHECKING_OUT;
        refreshGuestDisplayName();
        checkoutRemainingTargets.clear();
        checkoutRemainingTargets.addAll(returnTargets);
        moveToNextCheckoutTarget();
    }

    public void startLeaving(BlockPos origin) {
        state = GuestState.LEAVING;
        remainingDays = -1;
        refreshGuestDisplayName();
        Direction direction = Direction.fromHorizontalQuarterTurns(Math.floorMod(getUuid().hashCode(), 4));
        leavingTarget = origin.offset(direction, 12);
        leavingTicks = 20 * 30;
        getNavigation().startMovingTo(
                leavingTarget.getX() + 0.5D,
                leavingTarget.getY(),
                leavingTarget.getZ() + 0.5D,
                0.9D
        );
    }

    public boolean tickLeaving() {
        if (leavingTarget == null) {
            return true;
        }
        leavingTicks -= 20;
        if (getBlockPos().getSquaredDistance(leavingTarget) <= 4.0D || leavingTicks <= 0) {
            return true;
        }
        getNavigation().startMovingTo(
                leavingTarget.getX() + 0.5D,
                leavingTarget.getY(),
                leavingTarget.getZ() + 0.5D,
                0.9D
        );
        return false;
    }

    public boolean tickCheckingOut(ServerWorld world) {
        if (checkoutTarget == null) {
            return true;
        }

        checkoutTravelTicks -= 20;
        var arrived = getBlockPos().getSquaredDistance(checkoutTarget) <= 4.0D;
        if (!arrived && checkoutTravelTicks <= 0) {
            refreshPositionAndAngles(
                    checkoutTarget.getX() + 0.5D,
                    checkoutTarget.getY(),
                    checkoutTarget.getZ() + 0.5D,
                    getYaw(),
                    getPitch()
            );
            arrived = true;
        }
        if (!arrived) {
            getNavigation().startMovingTo(
                    checkoutTarget.getX() + 0.5D,
                    checkoutTarget.getY(),
                    checkoutTarget.getZ() + 0.5D,
                    0.9D
            );
            return false;
        }

        if (!checkoutRemainingTargets.isEmpty()) {
            moveToNextCheckoutTarget();
            return false;
        }

        InnDoorService.closeTrackedDoor(world, openedDoorPos);
        openedDoorPos = null;
        checkoutTarget = null;
        checkoutRemainingTargets.clear();
        checkoutTravelTicks = 0;
        getNavigation().stop();
        return true;
    }

    private void moveToNextCheckoutTarget() {
        checkoutTarget = checkoutRemainingTargets.isEmpty() ? null : checkoutRemainingTargets.remove(0);
        if (checkoutTarget == null) {
            getNavigation().stop();
            return;
        }
        checkoutTravelTicks = 20 * 60;
        getNavigation().startMovingTo(
                checkoutTarget.getX() + 0.5D,
                checkoutTarget.getY(),
                checkoutTarget.getZ() + 0.5D,
                0.9D
        );
    }

    private void tickEnteringRoom(ServerWorld world) {
        if (roomEntryTarget == null) {
            arriveAtRoom();
            return;
        }

        roomEntryTicks--;
        if (getBlockPos().getSquaredDistance(roomEntryTarget) <= 2.25D) {
            finishEnteringRoom(world, false);
            return;
        }
        if (roomEntryTicks <= 0) {
            finishEnteringRoom(world, true);
            return;
        }
        if (age % 10 == 0) {
            getNavigation().startMovingTo(
                    roomEntryTarget.getX() + 0.5D,
                    roomEntryTarget.getY(),
                    roomEntryTarget.getZ() + 0.5D,
                    0.9D
            );
        }
    }

    private void finishEnteringRoom(ServerWorld world, boolean teleport) {
        if (teleport) {
            refreshPositionAndAngles(
                    roomEntryTarget.getX() + 0.5D,
                    roomEntryTarget.getY(),
                    roomEntryTarget.getZ() + 0.5D,
                    getYaw(),
                    getPitch()
            );
        }
        InnDoorService.closeTrackedDoor(world, openedDoorPos);
        openedDoorPos = null;
        roomEntryTarget = null;
        roomEntryTicks = 0;
        arriveAtRoom();
    }

    private BlockPos findRoomEntryTarget(BlockPos roomPos) {
        BlockState signState = getEntityWorld().getBlockState(roomPos);
        Direction facing = null;
        if (signState.getBlock() instanceof WallSignBlock) {
            facing = signState.get(WallSignBlock.FACING);
        } else if (signState.getBlock() instanceof WallHangingSignBlock) {
            facing = signState.get(WallHangingSignBlock.FACING);
        } else if (signState.getBlock() instanceof AbstractSignBlock signBlock) {
            facing = Direction.fromHorizontalDegrees(signBlock.getRotationDegrees(signState));
        }
        return facing == null ? roomPos : roomPos.offset(facing.getOpposite(), 4);
    }

    private void refreshDisplayName() {
        setCustomName(Text.literal("旅客一行 " + guestCount + " 人"));
        setCustomNameVisible(true);
    }

    private void refreshGuestDisplayName() {
        String name = "旅客一行 " + guestCount + " 人";
        if (state == GuestState.CHECKING_OUT) {
            name += "｜正在退宿";
        } else if (state == GuestState.LEAVING) {
            name += "｜正在離店";
        } else if (remainingDays > 0 && (state == GuestState.FOLLOWING_SERVER
                || state == GuestState.ENTERING_ROOM
                || state == GuestState.STAYING)) {
            name += "｜尚餘 " + remainingDays + " 日";
        }
        setCustomName(Text.literal(name));
        setCustomNameVisible(true);
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }
}
