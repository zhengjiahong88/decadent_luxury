package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringIdentifiable;

public enum StaffRole implements StringIdentifiable {
    INNKEEPER("innkeeper"),
    SERVER("server"),
    COOK("cook"),
    HOUSEKEEPER("housekeeper"),
    GENERAL_WORKER("general_worker");

    public static final Codec<StaffRole> CODEC = StringIdentifiable.createCodec(StaffRole::values);

    private final String id;

    StaffRole(String id) {
        this.id = id;
    }

    @Override
    public String asString() {
        return id;
    }
}
