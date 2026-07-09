package com.quarantenn.decadent_luxury.inn;

import net.minecraft.entity.EntityType;
import net.minecraft.block.BedBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class InnStaffEntity extends PathAwareEntity {
    private static final double GUIDE_WAYPOINT_DISTANCE_SQUARED = 4.0D;
    private static final double GUIDE_ROOM_DISTANCE_SQUARED = 12.25D;

    private UUID innId;
    private StaffRole role = StaffRole.GENERAL_WORKER;
    private BlockPos workPos = BlockPos.ORIGIN;
    private BlockPos bedPos = BlockPos.ORIGIN;
    private ServiceStaffState serviceState = ServiceStaffState.IDLE;
    private UUID activeOrderId;
    private ItemStack carriedItem = ItemStack.EMPTY;
    private UUID guidedGuestId;
    private BlockPos guideTargetPos;
    private final List<BlockPos> guideRemainingTargets = new ArrayList<>();
    private final List<BlockPos> guideVisitedTargets = new ArrayList<>();
    private int guideTicks;
    private int guidePauseTicks;
    private boolean guideReturning;
    private BlockPos openedDoorPos;
    private BlockPos lastSafePos;
    private int idleReturnTicks;
    private final List<BlockPos> dutyTargets = new ArrayList<>();
    private int dutyTargetIndex;
    private boolean dutyGoingToBed;

    public InnStaffEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
        super(entityType, world);
        setPersistent();
        getNavigation().setCanOpenDoors(true);
        setPathfindingPenalty(PathNodeType.WATER, -1.0F);
        setPathfindingPenalty(PathNodeType.WATER_BORDER, -1.0F);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
        this.goalSelector.add(8, new LookAroundGoal(this));
    }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (hand != Hand.MAIN_HAND || !(player instanceof net.minecraft.server.network.ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        if (getRole() != StaffRole.INNKEEPER || getInnId().isEmpty()) {
            serverPlayer.sendMessage(Text.literal("此人並非本店掌櫃，恐怕問不得房。"), false);
            return ActionResult.SUCCESS_SERVER;
        }

        var inn = InnPersistentState.get(serverPlayer.getEntityWorld()).getInn(getInnId().get());
        if (inn.isEmpty() || !inn.get().isOpen()) {
            serverPlayer.sendMessage(Text.literal("掌櫃拱手道：小店尚未開張，客官請稍候。"), false);
            return ActionResult.SUCCESS_SERVER;
        }
        if (InnManager.getInnForGuest(serverPlayer.getEntityWorld(), serverPlayer.getUuid()).isPresent()) {
            serverPlayer.sendMessage(Text.literal("掌櫃道：客官已有房在身，若欲提前退宿，請點")
                    .append(Text.literal(" [是]")
                            .formatted(Formatting.RED)
                            .styled(style -> style.withClickEvent(new net.minecraft.text.ClickEvent.RunCommand("/inn confirmcheckout")))), false);
            return ActionResult.SUCCESS_SERVER;
        }

        InnRecommendationInput.start(serverPlayer, inn.get());
        return ActionResult.SUCCESS_SERVER;
    }

    @Override
    protected void mobTick(ServerWorld world) {
        super.mobTick(world);
        openedDoorPos = InnDoorService.tick(world, this, openedDoorPos);
        if (role == StaffRole.SERVER) {
            if (isTouchingWater() && lastSafePos != null) {
                getNavigation().stop();
                refreshPositionAndAngles(lastSafePos.getX() + 0.5D, lastSafePos.getY(), lastSafePos.getZ() + 0.5D, getYaw(), getPitch());
                if (guideTargetPos != null) moveTo(guideTargetPos);
            } else if (isOnGround()) lastSafePos = getBlockPos();
        }
        if (tickGuiding(world)) return;
        if (role == StaffRole.SERVER) {
            if (innId != null && age % 20 == 0)
                InnPersistentState.get(world).getInn(innId).ifPresent(inn -> InnServerServiceAi.tick(world, inn, this));
            return;
        }
        if (role != StaffRole.INNKEEPER || innId == null) return;
        InnPersistentState.get(world).getInn(innId).ifPresent(inn -> {
            var counterPos = inn.getCounterPos();
            if (counterPos == null) return;
            workPos = InnManager.getInnkeeperWorkPos(world, counterPos);
            holdCounterPosition(world, counterPos);
        });
    }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        view.putNullable("inn_id", Uuids.CODEC, innId);
        view.put("role", StaffRole.CODEC, role);
        view.put("work_pos", BlockPos.CODEC, workPos);
        view.put("bed_pos", BlockPos.CODEC, bedPos);
        view.put("service_state", ServiceStaffState.CODEC, serviceState);
        view.putNullable("active_order_id", Uuids.CODEC, activeOrderId);
        view.putNullable("carried_item", ItemStack.CODEC, carriedItem.isEmpty() ? null : carriedItem);
        view.putNullable("guided_guest_id", Uuids.CODEC, guidedGuestId);
        view.putNullable("guide_target_pos", BlockPos.CODEC, guideTargetPos);
        view.put("guide_remaining_targets", BlockPos.CODEC.listOf(), guideRemainingTargets);
        view.put("guide_visited_targets", BlockPos.CODEC.listOf(), guideVisitedTargets);
        view.putInt("guide_ticks", guideTicks);
        view.putInt("guide_pause_ticks", guidePauseTicks);
        view.putBoolean("guide_returning", guideReturning);
        view.putNullable("opened_door_pos", BlockPos.CODEC, openedDoorPos);
        view.putNullable("last_safe_pos", BlockPos.CODEC, lastSafePos);
        view.putInt("idle_return_ticks", idleReturnTicks);
        view.put("duty_targets", BlockPos.CODEC.listOf(), dutyTargets);
        view.putInt("duty_target_index", dutyTargetIndex);
        view.putBoolean("duty_going_to_bed", dutyGoingToBed);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        innId = view.read("inn_id", Uuids.CODEC).orElse(null);
        role = view.read("role", StaffRole.CODEC).orElse(StaffRole.GENERAL_WORKER);
        workPos = view.read("work_pos", BlockPos.CODEC).orElse(BlockPos.ORIGIN);
        bedPos = view.read("bed_pos", BlockPos.CODEC).orElse(BlockPos.ORIGIN);
        serviceState = view.read("service_state", ServiceStaffState.CODEC).orElse(ServiceStaffState.IDLE);
        activeOrderId = view.read("active_order_id", Uuids.CODEC).orElse(null);
        carriedItem = view.read("carried_item", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        guidedGuestId = view.read("guided_guest_id", Uuids.CODEC).orElse(null);
        guideTargetPos = view.read("guide_target_pos", BlockPos.CODEC).orElse(null);
        guideRemainingTargets.clear();
        guideRemainingTargets.addAll(view.read("guide_remaining_targets", BlockPos.CODEC.listOf()).orElse(List.of()));
        guideVisitedTargets.clear();
        guideVisitedTargets.addAll(view.read("guide_visited_targets", BlockPos.CODEC.listOf()).orElse(List.of()));
        guideTicks = view.getInt("guide_ticks", 0);
        guidePauseTicks = view.getInt("guide_pause_ticks", 0);
        guideReturning = view.getBoolean("guide_returning", false);
        openedDoorPos = view.read("opened_door_pos", BlockPos.CODEC).orElse(null);
        lastSafePos = view.read("last_safe_pos", BlockPos.CODEC).orElse(null);
        idleReturnTicks = view.getInt("idle_return_ticks", 0);
        dutyTargets.clear();
        dutyTargets.addAll(view.read("duty_targets", BlockPos.CODEC.listOf()).orElse(List.of()));
        dutyTargetIndex = view.getInt("duty_target_index", 0);
        dutyGoingToBed = view.getBoolean("duty_going_to_bed", false);
    }

    @Override
    public void onDeath(DamageSource damageSource) {
        if (!getEntityWorld().isClient() && getEntityWorld() instanceof ServerWorld serverWorld) {
            InnDoorService.closeTrackedDoor(serverWorld, openedDoorPos);
            if (!carriedItem.isEmpty()) {
                dropStack(serverWorld, carriedItem.copy());
                carriedItem = ItemStack.EMPTY;
            }
            if (role == StaffRole.SERVER && innId != null && activeOrderId != null) {
                InnPersistentState.get(serverWorld).getInn(innId)
                        .flatMap(inn -> InnOrderManager.getOrder(inn, activeOrderId).map(order -> new java.util.AbstractMap.SimpleEntry<>(inn, order)))
                        .ifPresent(entry -> InnOrderManager.cancelAndRefund(serverWorld, entry.getKey(), entry.getValue(), "server died"));
                clearServiceState();
            }
            if (innId != null) InnPersistentState.get(serverWorld).getInn(innId).ifPresent(inn -> {
                inn.removeEmployee(getUuid());
                InnPersistentState.get(serverWorld).markDirty();
                InnLedgerService.refreshCounterBook(serverWorld, inn);
            });
        }
        super.onDeath(damageSource);
    }

    public Optional<UUID> getInnId() {
        return Optional.ofNullable(innId);
    }

    public void setInnId(UUID innId) {
        this.innId = innId;
    }

    public StaffRole getRole() {
        return role;
    }

    public void setRole(StaffRole role) {
        this.role = role;
    }

    public BlockPos getWorkPos() {
        return workPos;
    }

    public void setWorkPos(BlockPos workPos) {
        this.workPos = workPos;
    }

    public BlockPos getBedPos() {
        return bedPos;
    }

    public void setBedPos(BlockPos bedPos) {
        this.bedPos = bedPos;
    }

    public ServiceStaffState getServiceState() {
        return serviceState;
    }

    public void setServiceState(ServiceStaffState serviceState) {
        this.serviceState = serviceState;
    }

    public UUID getActiveOrderId() {
        return activeOrderId;
    }

    public void setActiveOrderId(UUID activeOrderId) {
        this.activeOrderId = activeOrderId;
    }

    public ItemStack getCarriedItem() {
        return carriedItem;
    }

    public void setCarriedItem(ItemStack carriedItem) {
        this.carriedItem = carriedItem;
    }

    public boolean isServiceIdle() {
        return role == StaffRole.SERVER && serviceState == ServiceStaffState.IDLE && activeOrderId == null && carriedItem.isEmpty() && guidedGuestId == null;
    }

    public boolean isGuidingReturnTrip() {
        return guideReturning;
    }

    public void cancelGuidingGuest(UUID guestId) {
        if (guidedGuestId == null || !guidedGuestId.equals(guestId) || guideReturning) {
            return;
        }
        beginReturnAfterFailure();
    }

    public int getIdleReturnTicks() {
        return idleReturnTicks;
    }

    public void addIdleReturnTicks(int ticks) {
        idleReturnTicks += ticks;
    }

    public void resetIdleReturnTicks() {
        idleReturnTicks = 0;
    }

    public boolean hasValidBed(ServerWorld world) {
        return bedPos != null && !bedPos.equals(BlockPos.ORIGIN) && world.getBlockState(bedPos).getBlock() instanceof BedBlock;
    }

    public void moveToDutyPosition(ServerWorld world, BlockPos target, int elapsedTicks) {
        if (target == null || target.equals(BlockPos.ORIGIN)) {
            resetIdleReturnTicks();
            return;
        }
        if (getBlockPos().getSquaredDistance(target) <= 4.0D) {
            resetIdleReturnTicks();
            getNavigation().stop();
            return;
        }

        addIdleReturnTicks(elapsedTicks);
        if (idleReturnTicks >= 20 * 60) {
            var y = world.getBlockState(target).getBlock() instanceof BedBlock ? target.getY() + 1 : target.getY();
            refreshPositionAndAngles(target.getX() + 0.5D, y, target.getZ() + 0.5D, getYaw(), getPitch());
            resetIdleReturnTicks();
            return;
        }
        moveTo(target);
    }

    public void followDutyPath(ServerWorld world, List<BlockPos> targets, boolean goingToBed) {
        if (targets.isEmpty()) {
            resetIdleReturnTicks();
            return;
        }
        if (dutyGoingToBed != goingToBed || !dutyTargets.equals(targets)) {
            dutyTargets.clear();
            dutyTargets.addAll(targets);
            dutyTargetIndex = 0;
            dutyGoingToBed = goingToBed;
            resetIdleReturnTicks();
        }

        if (dutyTargetIndex >= dutyTargets.size()) dutyTargetIndex = dutyTargets.size() - 1;
        var target = dutyTargets.get(dutyTargetIndex);
        if (getBlockPos().getSquaredDistance(target) <= 4.0D) {
            resetIdleReturnTicks();
            if (dutyTargetIndex == dutyTargets.size() - 1) {
                getNavigation().stop();
                return;
            }
            target = dutyTargets.get(++dutyTargetIndex);
        }

        addIdleReturnTicks(20);
        if (idleReturnTicks >= 20 * 60) {
            var y = world.getBlockState(target).getBlock() instanceof BedBlock ? target.getY() + 1 : target.getY();
            refreshPositionAndAngles(target.getX() + 0.5D, y, target.getZ() + 0.5D, getYaw(), getPitch());
            resetIdleReturnTicks();
            return;
        }
        moveTo(target);
    }

    private void holdCounterPosition(ServerWorld world, BlockPos counterPos) {
        if (getBlockPos().getSquaredDistance(workPos) <= 0.25D) {
            resetIdleReturnTicks();
            getNavigation().stop();
            faceBlock(counterPos);
            return;
        }

        addIdleReturnTicks(1);
        if (idleReturnTicks >= 20 * 60) {
            refreshPositionAndAngles(workPos.getX() + 0.5D, workPos.getY(), workPos.getZ() + 0.5D, getYaw(), getPitch());
            resetIdleReturnTicks();
            faceBlock(counterPos);
            return;
        }
        if (age % 10 == 0) moveTo(workPos);
    }

    private void faceBlock(BlockPos target) {
        var x = target.getX() + 0.5D - getX();
        var z = target.getZ() + 0.5D - getZ();
        var yaw = (float) (Math.toDegrees(Math.atan2(z, x)) - 90.0D);
        setYaw(yaw);
        setBodyYaw(yaw);
        setHeadYaw(yaw);
    }

    public void clearServiceState() {
        serviceState = ServiceStaffState.IDLE;
        activeOrderId = null;
        carriedItem = ItemStack.EMPTY;
        getNavigation().stop();
    }

    public void startGuiding(UUID guestId, BlockPos targetPos) {
        startGuiding(guestId, List.of(targetPos));
    }

    public void startGuiding(UUID guestId, BlockPos firstTargetPos, BlockPos finalTargetPos) {
        startGuiding(guestId, firstTargetPos == null ? List.of(finalTargetPos) : List.of(firstTargetPos, finalTargetPos));
    }

    public void startGuiding(UUID guestId, List<BlockPos> targets) {
        if (targets.isEmpty()) {
            return;
        }
        guidedGuestId = guestId;
        if (!isTouchingWater()) lastSafePos = getBlockPos();
        guideTargetPos = targets.get(0);
        guideRemainingTargets.clear();
        guideRemainingTargets.addAll(targets.subList(1, targets.size()));
        guideVisitedTargets.clear();
        if (workPos != null && !workPos.equals(BlockPos.ORIGIN)) guideVisitedTargets.add(workPos);
        guideTicks = 20 * 90;
        guidePauseTicks = 0;
        guideReturning = false;
        resetIdleReturnTicks();
        if (role == StaffRole.SERVER) {
            serviceState = ServiceStaffState.GOING_TO_GUEST;
        }
        moveTo(guideTargetPos);
    }

    private boolean tickGuiding(ServerWorld world) {
        if (guidedGuestId == null || guideTargetPos == null) {
            return false;
        }

        guideTicks--;
        if (guidePauseTicks > 0) {
            guidePauseTicks--;
            if (world.getEntityAnyDimension(guidedGuestId) instanceof PlayerEntity guest) {
                getLookControl().lookAt(guest, 30.0F, 30.0F);
            }
            if (guidePauseTicks == 0) {
                removeLastVisitedTarget();
                moveToVisitedTarget();
            }
            return true;
        }

        if (age % 10 == 0) {
            if (world.getEntityAnyDimension(guidedGuestId) instanceof PlayerEntity guest) {
                getLookControl().lookAt(guest, 30.0F, 30.0F);
            }
            if (getBlockPos().getSquaredDistance(guideTargetPos) > getGuideArrivalDistanceSquared()) {
                moveTo(guideTargetPos);
            }
        }

        if (guideTicks <= 0) {
            if (guideReturning) {
                if (workPos != null && !workPos.equals(BlockPos.ORIGIN))
                    refreshPositionAndAngles(workPos.getX() + 0.5D, workPos.getY(), workPos.getZ() + 0.5D, getYaw(), getPitch());
                clearGuiding();
            } else beginReturnAfterFailure();
        } else if (getBlockPos().getSquaredDistance(guideTargetPos) <= getGuideArrivalDistanceSquared()) {
            if (!isTouchingWater()) lastSafePos = getBlockPos();
            if (!guideReturning
                    && world.getEntityAnyDimension(guidedGuestId) instanceof InnGuestEntity guest
                    && guest.getBlockPos().getSquaredDistance(guideTargetPos) > 9.0D) {
                getNavigation().stop();
                return true;
            }
            if (!guideReturning) {
                guideVisitedTargets.add(guideTargetPos);
            }
            if (!guideRemainingTargets.isEmpty()) {
                guideTargetPos = guideRemainingTargets.remove(0);
                moveTo(guideTargetPos);
            } else if (guideReturning) {
                removeLastVisitedTarget();
                moveToVisitedTarget();
                return true;
            } else if (!guideVisitedTargets.isEmpty()) {
                speakAtRoom(world);
                guideReturning = true;
                guidePauseTicks = 80;
                guideTicks = 20 * 90;
                if (role == StaffRole.SERVER) {
                    serviceState = ServiceStaffState.RETURNING;
                }
                getNavigation().stop();
            } else {
                clearGuiding();
            }
        }
        return true;
    }

    private double getGuideArrivalDistanceSquared() {
        if (!guideReturning && guideRemainingTargets.isEmpty()) {
            return GUIDE_ROOM_DISTANCE_SQUARED;
        }
        return GUIDE_WAYPOINT_DISTANCE_SQUARED;
    }

    private void speakAtRoom(ServerWorld world) {
        Entity guidedGuest = world.getEntityAnyDimension(guidedGuestId);
        if (guidedGuest instanceof InnGuestEntity guest) {
            guest.arriveAtRoom(guideTargetPos, List.copyOf(guideVisitedTargets));
            return;
        }
        if (world.getEntityAnyDimension(guidedGuestId) instanceof PlayerEntity guest) {
            getLookControl().lookAt(guest, 30.0F, 30.0F);
            if (guest != null) {
                guest.sendMessage(Text.literal("店小二躬身道：客官，下榻處已到。若有所需，回堂前喚掌櫃便是。"), false);
                return;
            }
            guest.sendMessage(Text.literal("掌櫃停步道：客官，下榻處已到。此處便是安歇之所，若無他事，小人先回櫃上。"), false);
        }
    }

    private void moveToVisitedTarget() {
        if (guideVisitedTargets.isEmpty()) {
            clearGuiding();
            return;
        }

        guideTargetPos = guideVisitedTargets.get(guideVisitedTargets.size() - 1);
        moveTo(guideTargetPos);
    }

    private void removeLastVisitedTarget() {
        if (!guideVisitedTargets.isEmpty()) guideVisitedTargets.remove(guideVisitedTargets.size() - 1);
    }

    private void moveTo(BlockPos target) {
        getNavigation().startMovingTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, 0.75D);
    }

    private void beginReturnAfterFailure() {
        guideRemainingTargets.clear();
        if (guideVisitedTargets.isEmpty() && workPos != null && !workPos.equals(BlockPos.ORIGIN))
            guideVisitedTargets.add(workPos);
        guideReturning = true;
        guidePauseTicks = 0;
        guideTicks = 20 * 90;
        if (role == StaffRole.SERVER) {
            serviceState = ServiceStaffState.RETURNING;
        }
        moveToVisitedTarget();
    }

    private void clearGuiding() {
        guidedGuestId = null;
        guideTargetPos = null;
        guideRemainingTargets.clear();
        guideVisitedTargets.clear();
        guideTicks = 0;
        guidePauseTicks = 0;
        guideReturning = false;
        if (role == StaffRole.SERVER && activeOrderId == null && carriedItem.isEmpty()) {
            serviceState = ServiceStaffState.IDLE;
        }
        getNavigation().stop();
    }

}
