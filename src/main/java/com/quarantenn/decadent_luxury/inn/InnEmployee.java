package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;

import java.util.Optional;
import java.util.UUID;

public class InnEmployee {
    public static final Codec<InnEmployee> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Uuids.CODEC.fieldOf("staff_id").forGetter(InnEmployee::getStaffId),
            StaffRole.CODEC.fieldOf("role").forGetter(InnEmployee::getRole),
            BlockPos.CODEC.optionalFieldOf("bed_pos").forGetter(employee -> Optional.ofNullable(employee.getBedPos())),
            Codec.INT.optionalFieldOf("unpaid_wages", 0).forGetter(InnEmployee::getUnpaidWages)
    ).apply(instance, InnEmployee::new));

    private final UUID staffId;
    private final StaffRole role;
    private BlockPos bedPos;
    private int unpaidWages;

    public InnEmployee(UUID staffId, StaffRole role, Optional<BlockPos> bedPos, int unpaidWages) {
        this.staffId = staffId;
        this.role = role;
        this.bedPos = bedPos.orElse(null);
        this.unpaidWages = Math.max(0, unpaidWages);
    }

    public InnEmployee(UUID staffId, StaffRole role, BlockPos bedPos) {
        this(staffId, role, Optional.ofNullable(bedPos), 0);
    }

    public UUID getStaffId() {
        return staffId;
    }

    public StaffRole getRole() {
        return role;
    }

    public BlockPos getBedPos() {
        return bedPos;
    }

    public void setBedPos(BlockPos bedPos) {
        this.bedPos = bedPos;
    }

    public int getDailyWage() {
        return switch (role) {
            case INNKEEPER -> 6;
            case SERVER -> 2;
            default -> 0;
        };
    }

    public int getUnpaidWages() {
        return unpaidWages;
    }

    public void addUnpaidWages(int amount) {
        unpaidWages += Math.max(0, amount);
    }

    public void clearUnpaidWages() {
        unpaidWages = 0;
    }
}
