package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class InnPersistentState extends PersistentState {
    public static final Codec<InnPersistentState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Inn.CODEC.listOf().fieldOf("inns").forGetter(InnPersistentState::getInns)
    ).apply(instance, InnPersistentState::new));

    private static final PersistentStateType<InnPersistentState> TYPE = new PersistentStateType<>(
            "decadent_luxury_inns",
            InnPersistentState::new,
            CODEC,
            null
    );

    private final List<Inn> inns;

    public InnPersistentState() {
        this(List.of());
    }

    public InnPersistentState(List<Inn> inns) {
        this.inns = new ArrayList<>(inns);
    }

    public static InnPersistentState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE);
    }

    public List<Inn> getInns() {
        return inns;
    }

    public Optional<Inn> getInn(UUID innId) {
        return inns.stream().filter(inn -> inn.getInnId().equals(innId)).findFirst();
    }

    public void addInn(Inn inn) {
        inns.add(inn);
        markDirty();
    }
}
