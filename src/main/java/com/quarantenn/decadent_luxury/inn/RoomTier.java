package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringIdentifiable;

public enum RoomTier implements StringIdentifiable {
    TINY("tiny"),
    STANDARD("standard"),
    DELUXE("deluxe"),
    SUITE("suite"),
    PREMIUM("premium");

    public static final Codec<RoomTier> CODEC = StringIdentifiable.createCodec(RoomTier::values);

    private final String id;

    RoomTier(String id) {
        this.id = id;
    }

    @Override
    public String asString() {
        return id;
    }
}
