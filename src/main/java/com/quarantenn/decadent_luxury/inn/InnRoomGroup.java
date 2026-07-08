package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public class InnRoomGroup {
    public static final Codec<InnRoomGroup> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("group_id").forGetter(InnRoomGroup::getGroupId),
            Codec.STRING.optionalFieldOf("group_name", "").forGetter(InnRoomGroup::getGroupName),
            BlockPos.CODEC.listOf().optionalFieldOf("path", List.of()).forGetter(InnRoomGroup::getPath)
    ).apply(instance, InnRoomGroup::new));

    private final int groupId;
    private String groupName;
    private final List<BlockPos> path;

    public InnRoomGroup(int groupId, String groupName, List<BlockPos> path) {
        this.groupId = groupId;
        this.groupName = groupName;
        this.path = new ArrayList<>(path);
    }

    public static InnRoomGroup create(int groupId, String groupName) {
        return new InnRoomGroup(groupId, groupName, List.of());
    }

    public int getGroupId() {
        return groupId;
    }

    public String getGroupName() {
        return groupName.isBlank() ? "group" + groupId : groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public List<BlockPos> getPath() {
        return path;
    }

    public void addPathPoint(BlockPos pos) {
        path.add(pos);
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

    public void clearPath() {
        path.clear();
    }
}
