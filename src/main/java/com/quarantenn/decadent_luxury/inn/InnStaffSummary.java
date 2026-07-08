package com.quarantenn.decadent_luxury.inn;

import net.minecraft.block.BedBlock;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

public class InnStaffSummary {
    public static void send(ServerPlayerEntity player, Inn inn) {
        var world = player.getEntityWorld();
        var dirty = false;
        for (var entity : world.iterateEntities()) if (entity instanceof InnStaffEntity staff
                && staff.getInnId().filter(inn.getInnId()::equals).isPresent()
                && inn.getEmployee(staff.getUuid()).isEmpty()) {
            var bedPos = staff.getBedPos().equals(BlockPos.ORIGIN) ? null : staff.getBedPos();
            inn.addEmployee(new InnEmployee(staff.getUuid(), staff.getRole(), bedPos));
            dirty = true;
        }
        if (dirty) InnPersistentState.get(world).markDirty();

        if (inn.getEmployees().isEmpty()) {
            player.sendMessage(Text.literal("人事名冊：本店尚無人手登冊。"), false);
            return;
        }
        player.sendMessage(Text.literal("人事名冊："), false);
        for (var employee : inn.getEmployees()) {
            var entity = world.getEntityAnyDimension(employee.getStaffId());
            var loaded = entity instanceof InnStaffEntity;
            var position = loaded ? formatPos(entity.getBlockPos()) : "未載入";
            var bed = employee.getRole() == StaffRole.INNKEEPER
                    ? "不需床位"
                    : employee.getBedPos() == null
                    ? "尚未分配床位"
                    : world.getBlockState(employee.getBedPos()).getBlock() instanceof BedBlock
                    ? "床位 " + formatPos(employee.getBedPos())
                    : "床位已失";
            var wages = employee.getUnpaidWages() > 0 ? "欠薪 " + employee.getUnpaidWages() : "已付清";
            player.sendMessage(Text.literal(" - " + roleName(employee.getRole())
                    + "｜" + (loaded ? "在場 " : "離場 ") + position
                    + "｜" + bed
                    + "｜日薪 " + employee.getDailyWage()
                    + "｜" + wages), false);
        }
    }

    private static String roleName(StaffRole role) {
        return switch (role) {
            case INNKEEPER -> "掌櫃";
            case SERVER -> "店小二";
            case COOK -> "廚子";
            case HOUSEKEEPER -> "房務";
            case GENERAL_WORKER -> "雜役";
        };
    }

    private static String formatPos(BlockPos pos) {
        return "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }
}
