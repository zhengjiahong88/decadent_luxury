package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class InnStaffQuarters {
    public static final Codec<InnStaffQuarters> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.optionalFieldOf("pos").forGetter(quarters -> Optional.ofNullable(quarters.getPos())),
            BlockPos.CODEC.listOf().optionalFieldOf("path", List.of()).forGetter(InnStaffQuarters::getPath)
    ).apply(instance, InnStaffQuarters::new));

    private BlockPos pos;
    private final List<BlockPos> path;

    public InnStaffQuarters(Optional<BlockPos> pos, List<BlockPos> path) {
        this.pos = pos.orElse(null);
        this.path = new ArrayList<>(path);
    }

    public InnStaffQuarters(BlockPos pos) {
        this(Optional.of(pos), List.of());
    }

    public BlockPos getPos() {
        return pos;
    }

    public void setPos(BlockPos pos) {
        this.pos = pos;
    }

    public List<BlockPos> getPath() {
        return path;
    }

    public int togglePathPoint(BlockPos pos) {
        int index = path.indexOf(pos);
        if (index >= 0) {
            path.remove(index);
            return -(index + 1);
        }
        path.add(pos);
        return path.size();
    }
}
