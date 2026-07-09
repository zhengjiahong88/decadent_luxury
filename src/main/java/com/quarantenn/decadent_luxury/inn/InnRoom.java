package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;

import java.util.Optional;
import java.util.UUID;

public class InnRoom {
    public static final Codec<InnRoom> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("room_id").forGetter(InnRoom::getRoomId),
            Codec.STRING.optionalFieldOf("room_name", "").forGetter(InnRoom::getRoomName),
            Codec.STRING.optionalFieldOf("introduction", "").forGetter(InnRoom::getIntroduction),
            BlockPos.CODEC.optionalFieldOf("room_pos").forGetter(room -> Optional.of(room.getRoomPos())),
            BlockPos.CODEC.optionalFieldOf("door_pos").forGetter(room -> Optional.empty()),
            Codec.INT.fieldOf("bed_number").forGetter(InnRoom::getBedNumber),
            Codec.INT.fieldOf("price").forGetter(InnRoom::getPrice),
            Codec.INT.optionalFieldOf("group_id", 0).forGetter(InnRoom::getGroupId),
            RoomState.CODEC.fieldOf("state").forGetter(InnRoom::getState),
            Uuids.CODEC.optionalFieldOf("current_guest_id").forGetter(room -> Optional.ofNullable(room.getCurrentGuestId())),
            Codec.INT.optionalFieldOf("guest_count", 0).forGetter(InnRoom::getGuestCount),
            Codec.INT.optionalFieldOf("nights", 0).forGetter(InnRoom::getNights),
            Codec.LONG.optionalFieldOf("checkout_time", 0L).forGetter(InnRoom::getCheckoutTime),
            Codec.BOOL.optionalFieldOf("npc_guest", false).forGetter(InnRoom::isNpcGuest)
    ).apply(instance, InnRoom::new));

    private final int roomId;
    private String roomName;
    private String introduction;
    private BlockPos roomPos;
    private int bedNumber;
    private int price;
    private int groupId;
    private RoomState state;
    private UUID currentGuestId;
    private int guestCount;
    private int nights;
    private long checkoutTime;
    private boolean npcGuest;

    public InnRoom(int roomId, String roomName, String introduction, Optional<BlockPos> roomPos, Optional<BlockPos> legacyDoorPos, int bedNumber, int price, int groupId, RoomState state, Optional<UUID> currentGuestId, int guestCount, int nights, long checkoutTime, boolean npcGuest) {
        this.roomId = roomId;
        this.roomName = roomName;
        this.introduction = introduction;
        this.roomPos = roomPos.orElseGet(() -> legacyDoorPos.orElse(BlockPos.ORIGIN));
        this.bedNumber = bedNumber;
        this.price = price;
        this.groupId = groupId;
        this.state = state;
        this.currentGuestId = currentGuestId.orElse(null);
        this.guestCount = guestCount;
        this.nights = nights;
        this.checkoutTime = checkoutTime;
        this.npcGuest = npcGuest;
    }

    public static InnRoom create(int roomId, String roomName, String introduction, BlockPos roomPos, int bedNumber, int price) {
        return new InnRoom(roomId, roomName, introduction, Optional.of(roomPos), Optional.empty(), bedNumber, price, 0, RoomState.AVAILABLE, Optional.empty(), 0, 0, 0L, false);
    }

    public int getRoomId() {
        return roomId;
    }

    public String getRoomName() {
        return roomName.isBlank() ? "room" + roomId : roomName;
    }

    public void setRoomName(String roomName) {
        this.roomName = roomName;
    }

    public String getIntroduction() {
        return introduction;
    }

    public void setIntroduction(String introduction) {
        this.introduction = introduction;
    }

    public BlockPos getRoomPos() {
        return roomPos;
    }

    public void setRoomPos(BlockPos roomPos) {
        this.roomPos = roomPos;
    }

    public int getBedNumber() {
        return bedNumber;
    }

    public void setBedNumber(int bedNumber) {
        this.bedNumber = bedNumber;
    }

    public int getPrice() {
        return price;
    }

    public void setPrice(int price) {
        this.price = price;
    }

    public int getGroupId() {
        return groupId;
    }

    public void setGroupId(int groupId) {
        this.groupId = groupId;
    }

    public RoomState getState() {
        return state;
    }

    public void setState(RoomState state) {
        this.state = state;
    }

    public UUID getCurrentGuestId() {
        return currentGuestId;
    }

    public void setCurrentGuestId(UUID currentGuestId) {
        this.currentGuestId = currentGuestId;
    }

    public int getGuestCount() {
        return guestCount;
    }

    public void setGuestCount(int guestCount) {
        this.guestCount = guestCount;
    }

    public int getNights() {
        return nights;
    }

    public void setNights(int nights) {
        this.nights = nights;
    }

    public long getCheckoutTime() {
        return checkoutTime;
    }

    public void setCheckoutTime(long checkoutTime) {
        this.checkoutTime = checkoutTime;
    }

    public boolean isNpcGuest() {
        return npcGuest;
    }

    public void setNpcGuest(boolean npcGuest) {
        this.npcGuest = npcGuest;
    }

    public void clearStay() {
        currentGuestId = null;
        guestCount = 0;
        nights = 0;
        checkoutTime = 0L;
        npcGuest = false;
        state = RoomState.AVAILABLE;
    }
}
