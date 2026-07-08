package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringIdentifiable;

public enum RoomState implements StringIdentifiable {
    AVAILABLE("available"),
    OCCUPIED("occupied"),
    NEEDS_CLEANING("needs_cleaning"),
    OUT_OF_SERVICE("out_of_service");

    public static final Codec<RoomState> CODEC = StringIdentifiable.createCodec(RoomState::values);

    private final String id;

    RoomState(String id) {
        this.id = id;
    }

    @Override
    public String asString() {
        return id;
    }
}
