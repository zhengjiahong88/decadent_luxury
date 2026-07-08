package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringIdentifiable;

public enum GuestState implements StringIdentifiable {
    GOING_TO_COUNTER("going_to_counter"),
    WAITING_FOR_ROOM("waiting_for_room"),
    FOLLOWING_SERVER("following_server"),
    ENTERING_ROOM("entering_room"),
    STAYING("staying"),
    CHECKING_OUT("checking_out"),
    LEAVING("leaving");

    public static final Codec<GuestState> CODEC = StringIdentifiable.createCodec(GuestState::values);

    private final String id;

    GuestState(String id) {
        this.id = id;
    }

    @Override
    public String asString() {
        return id;
    }
}
