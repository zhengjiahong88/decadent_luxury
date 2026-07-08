package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringIdentifiable;

public enum ServiceStaffState implements StringIdentifiable {
    IDLE("idle"),
    GOING_TO_STORAGE("going_to_storage"),
    FETCHING_ITEM("fetching_item"),
    GOING_TO_GUEST("going_to_guest"),
    DELIVERING("delivering"),
    RETURNING("returning");

    public static final Codec<ServiceStaffState> CODEC = StringIdentifiable.createCodec(ServiceStaffState::values);

    private final String id;

    ServiceStaffState(String id) {
        this.id = id;
    }

    @Override
    public String asString() {
        return id;
    }
}
