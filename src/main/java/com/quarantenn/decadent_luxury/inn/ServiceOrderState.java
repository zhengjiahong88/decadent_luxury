package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringIdentifiable;

public enum ServiceOrderState implements StringIdentifiable {
    PENDING("pending"),
    ASSIGNED("assigned"),
    FETCHED("fetched"),
    DELIVERED("delivered"),
    CANCELED("canceled");

    public static final Codec<ServiceOrderState> CODEC = StringIdentifiable.createCodec(ServiceOrderState::values);

    private final String id;

    ServiceOrderState(String id) {
        this.id = id;
    }

    @Override
    public String asString() {
        return id;
    }
}
