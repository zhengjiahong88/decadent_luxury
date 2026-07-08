package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Uuids;

import java.util.Optional;
import java.util.UUID;

public class ServiceOrder {
    public static final Codec<ServiceOrder> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Uuids.CODEC.fieldOf("order_id").forGetter(ServiceOrder::getOrderId),
            Uuids.CODEC.fieldOf("inn_id").forGetter(ServiceOrder::getInnId),
            Uuids.CODEC.fieldOf("guest_id").forGetter(ServiceOrder::getGuestId),
            Codec.INT.fieldOf("room_id").forGetter(ServiceOrder::getRoomId),
            Codec.STRING.fieldOf("menu_item").forGetter(ServiceOrder::getMenuItem),
            Codec.INT.fieldOf("price").forGetter(ServiceOrder::getPrice),
            ServiceOrderState.CODEC.optionalFieldOf("state", ServiceOrderState.PENDING).forGetter(ServiceOrder::getState),
            Uuids.CODEC.optionalFieldOf("assigned_staff_id").forGetter(order -> Optional.ofNullable(order.getAssignedStaffId())),
            Codec.LONG.optionalFieldOf("created_time", 0L).forGetter(ServiceOrder::getCreatedTime),
            Codec.LONG.optionalFieldOf("updated_time", 0L).forGetter(ServiceOrder::getUpdatedTime),
            Codec.BOOL.optionalFieldOf("refunded", false).forGetter(ServiceOrder::isRefunded)
    ).apply(instance, ServiceOrder::new));

    private final UUID orderId;
    private final UUID innId;
    private final UUID guestId;
    private final int roomId;
    private final String menuItem;
    private final int price;
    private ServiceOrderState state;
    private UUID assignedStaffId;
    private final long createdTime;
    private long updatedTime;
    private boolean refunded;

    public ServiceOrder(UUID orderId, UUID innId, UUID guestId, int roomId, String menuItem, int price, ServiceOrderState state, Optional<UUID> assignedStaffId, long createdTime, long updatedTime, boolean refunded) {
        this.orderId = orderId;
        this.innId = innId;
        this.guestId = guestId;
        this.roomId = roomId;
        this.menuItem = menuItem;
        this.price = price;
        this.state = state;
        this.assignedStaffId = assignedStaffId.orElse(null);
        this.createdTime = createdTime;
        this.updatedTime = updatedTime;
        this.refunded = refunded;
    }

    public static ServiceOrder create(UUID innId, UUID guestId, int roomId, String menuItem, int price, long time) {
        return new ServiceOrder(UUID.randomUUID(), innId, guestId, roomId, menuItem, price, ServiceOrderState.PENDING, Optional.empty(), time, time, false);
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getInnId() {
        return innId;
    }

    public UUID getGuestId() {
        return guestId;
    }

    public int getRoomId() {
        return roomId;
    }

    public String getMenuItem() {
        return menuItem;
    }

    public int getPrice() {
        return price;
    }

    public ServiceOrderState getState() {
        return state;
    }

    public void setState(ServiceOrderState state, long time) {
        this.state = state;
        this.updatedTime = time;
    }

    public UUID getAssignedStaffId() {
        return assignedStaffId;
    }

    public void setAssignedStaffId(UUID assignedStaffId, long time) {
        this.assignedStaffId = assignedStaffId;
        this.updatedTime = time;
    }

    public long getCreatedTime() {
        return createdTime;
    }

    public long getUpdatedTime() {
        return updatedTime;
    }

    public boolean isRefunded() {
        return refunded;
    }

    public void setRefunded(boolean refunded) {
        this.refunded = refunded;
    }
}
