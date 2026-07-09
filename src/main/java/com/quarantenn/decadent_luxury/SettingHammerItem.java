package com.quarantenn.decadent_luxury;

import com.quarantenn.decadent_luxury.inn.Inn;
import com.quarantenn.decadent_luxury.inn.InnManager;
import com.quarantenn.decadent_luxury.inn.InnPersistentState;
import com.quarantenn.decadent_luxury.inn.InnRoom;
import com.quarantenn.decadent_luxury.inn.InnRoomGroup;
import com.quarantenn.decadent_luxury.inn.InnStaffEntity;
import com.quarantenn.decadent_luxury.inn.InnStaffQuarters;
import net.minecraft.block.AbstractSignBlock;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LecternBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.block.enums.BedPart;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

public class SettingHammerItem extends Item {
    public static final String MODE_INN = "inn";
    public static final String MODE_GROUP = "group";
    public static final String MODE_STAFF_QUARTERS = "staff_quarters";
    private static final String KEY_MODE = "decadent_luxury_mode";
    private static final String KEY_INN_ID = "decadent_luxury_inn_id";
    private static final String KEY_GROUP_ID = "decadent_luxury_group_id";

    public SettingHammerItem(Settings settings) {
        super(settings);
    }

    public static ItemStack createInnHammer(Inn inn) {
        ItemStack stack = new ItemStack(DecadentLuxury.SETTING_HAMMER);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("客棧槌"));
        NbtCompound nbt = new NbtCompound();
        nbt.putString(KEY_MODE, MODE_INN);
        nbt.putString(KEY_INN_ID, inn.getInnId().toString());
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
        return stack;
    }

    public static ItemStack createGroupHammer(Inn inn, InnRoomGroup group) {
        ItemStack stack = new ItemStack(DecadentLuxury.SETTING_HAMMER);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(group.getGroupName()));
        NbtCompound nbt = new NbtCompound();
        nbt.putString(KEY_MODE, MODE_GROUP);
        nbt.putString(KEY_INN_ID, inn.getInnId().toString());
        nbt.putInt(KEY_GROUP_ID, group.getGroupId());
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
        return stack;
    }

    public static ItemStack createStaffQuartersHammer(Inn inn) {
        ItemStack stack = new ItemStack(DecadentLuxury.SETTING_HAMMER);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("夥計房槌"));
        NbtCompound nbt = new NbtCompound();
        nbt.putString(KEY_MODE, MODE_STAFF_QUARTERS);
        nbt.putString(KEY_INN_ID, inn.getInnId().toString());
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
        return stack;
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        if (!(context.getWorld() instanceof ServerWorld world) || !(context.getPlayer() instanceof ServerPlayerEntity player)) {
            return ActionResult.SUCCESS;
        }

        var pos = context.getBlockPos();
        BlockState state = world.getBlockState(pos);
        HammerBinding binding = readBinding(context.getStack());
        if (binding == null) {
            player.sendMessage(Text.literal("此槌尚未入冊。請以 /inn create <店名> 或 /inn addgroup <組別名> 取得專用設定槌。"), false);
            return ActionResult.SUCCESS_SERVER;
        }

        var inn = InnPersistentState.get(world).getInn(binding.innId());
        if (inn.isEmpty()) {
            player.sendMessage(Text.literal("此槌所屬客棧名冊已失。"), false);
            return ActionResult.SUCCESS_SERVER;
        }
        if (!InnManager.canManage(player, inn.get())) {
            player.sendMessage(Text.literal("只有客棧東家才能更動客棧。"), false);
            return ActionResult.SUCCESS_SERVER;
        }
        if (MODE_STAFF_QUARTERS.equals(binding.mode())) {
            if (state.getBlock() instanceof BedBlock) {
                registerServerBed(world, player, inn.get(), pos, state);
                return ActionResult.SUCCESS_SERVER;
            }
            var quarters = inn.get().getStaffQuarters();
            if (quarters == null) {
                player.sendMessage(Text.literal("此槌所屬夥計房已不在名冊中。"), false);
                return ActionResult.SUCCESS_SERVER;
            }
            var changedIndex = quarters.togglePathPoint(pos);
            InnPersistentState.get(world).markDirty();
            if (changedIndex < 0)
                player.sendMessage(Text.literal("夥計房路第 " + -changedIndex + " 處已撤去：" + formatPos(pos)), false);
            else player.sendMessage(Text.literal("夥計房路第 " + changedIndex + " 處已記下：" + formatPos(pos)), false);
            return ActionResult.SUCCESS_SERVER;
        }
        if (MODE_GROUP.equals(binding.mode())) {
            if (state.getBlock() instanceof AbstractSignBlock) {
                registerRoomFromSign(world, player, inn.get(), pos, binding.groupId());
                return ActionResult.SUCCESS_SERVER;
            }
            addGroupPath(world, player, inn.get(), binding.groupId(), pos);
            return ActionResult.SUCCESS_SERVER;
        }

        if (state.isOf(Blocks.LECTERN) && state.get(LecternBlock.HAS_BOOK)) {
            InnStaffEntity staff = InnManager.setCounterAndSpawnInnkeeper(world, inn.get(), pos, player);
            if (staff == null) {
                player.sendMessage(Text.literal("櫃台已定，掌櫃卻未能現身。"), false);
                return ActionResult.SUCCESS_SERVER;
            }
            player.sendMessage(Text.literal("櫃台已定於 " + formatPos(pos) + "，掌櫃已在堂前候命。"), false);
            return ActionResult.SUCCESS_SERVER;
        }

        if (state.getBlock() instanceof BedBlock) {
            player.sendMessage(Text.literal("安置店小二須使用夥計房槌。"), false);
            return ActionResult.SUCCESS_SERVER;
        }

        if (state.getBlock() instanceof AbstractSignBlock) {
            var quarters = inn.get().getStaffQuarters();
            if (quarters == null) inn.get().setStaffQuarters(new InnStaffQuarters(pos));
            else quarters.setPos(pos);
            InnPersistentState.get(world).markDirty();
            var hammer = createStaffQuartersHammer(inn.get());
            if (!player.getInventory().insertStack(hammer)) player.dropItem(hammer, false);
            player.sendMessage(Text.literal("夥計房已立於 " + formatPos(pos) + "，並已取得夥計房槌。"), false);
            return ActionResult.SUCCESS_SERVER;
        }

        var changedIndex = inn.get().toggleEntrancePathPoint(pos);
        InnPersistentState.get(world).markDirty();
        if (changedIndex < 0) {
            player.sendMessage(Text.literal("迎客路第 " + -changedIndex + " 處已撤去：" + formatPos(pos)), false);
        } else {
            player.sendMessage(Text.literal("迎客路第 " + changedIndex + " 處已記下：" + formatPos(pos)), false);
        }
        return ActionResult.SUCCESS_SERVER;
    }

    public static HammerBinding readBinding(ItemStack stack) {
        NbtComponent component = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (component == null) {
            return null;
        }

        NbtCompound nbt = component.copyNbt();
        var mode = nbt.getString(KEY_MODE, "");
        var innIdText = nbt.getString(KEY_INN_ID, "");
        if (mode.isBlank() || innIdText.isBlank()) {
            return null;
        }

        try {
            var innId = UUID.fromString(innIdText);
            var groupId = nbt.getInt(KEY_GROUP_ID, 0);
            return new HammerBinding(mode, innId, groupId);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static void addGroupPath(ServerWorld world, ServerPlayerEntity player, Inn inn, int groupId, BlockPos pos) {
        var group = inn.getRoomGroup(groupId);
        if (group.isEmpty()) {
            player.sendMessage(Text.literal("此組別槌所屬房間組別已失。"), false);
            return;
        }

        var changedIndex = group.get().togglePathPoint(pos);
        InnPersistentState.get(world).markDirty();
        if (changedIndex < 0) {
            player.sendMessage(Text.literal("「" + group.get().getGroupName() + "」第 " + -changedIndex + " 處路點已撤去：" + formatPos(pos)), false);
        } else {
            player.sendMessage(Text.literal("「" + group.get().getGroupName() + "」第 " + changedIndex + " 處路點已記下：" + formatPos(pos)), false);
        }
    }

    private static void registerServerBed(ServerWorld world, ServerPlayerEntity player, Inn inn, BlockPos pos, BlockState state) {
        if (inn.getCounterPos() == null) {
            player.sendMessage(Text.literal("尚未立櫃台，無處安置店小二。"), false);
            return;
        }
        var bedPos = state.get(BedBlock.PART) == BedPart.HEAD ? pos : pos.offset(state.get(BedBlock.FACING));
        if (inn.hasEmployeeBed(bedPos)) {
            player.sendMessage(Text.literal("此榻已有店中人手安置。"), false);
            return;
        }
        var staff = InnManager.spawnServer(world, inn, player, bedPos);
        if (staff == null) {
            player.sendMessage(Text.literal("店小二未能前來，請稍後再試。"), false);
            return;
        }
        player.sendMessage(Text.literal("店小二已入冊，此榻便是他的宿處：" + formatPos(bedPos)), false);
    }

    private static void registerRoomFromSign(ServerWorld world, ServerPlayerEntity player, Inn inn, BlockPos pos, int groupId) {
        if (!(world.getBlockEntity(pos) instanceof SignBlockEntity sign)) {
            player.sendMessage(Text.literal("此牌無字可讀，客房無從入冊。"), false);
            return;
        }

        if (groupId > 0 && inn.getRoomGroup(groupId).isEmpty()) {
            player.sendMessage(Text.literal("此組別槌所屬房間組別已失。"), false);
            return;
        }

        var idText = readRoomIdText(sign);
        if (idText.isBlank()) {
            player.sendMessage(Text.literal("告示牌須寫上客房編號。"), false);
            return;
        }

        int roomId;
        try {
            roomId = Integer.parseInt(idText);
        } catch (NumberFormatException exception) {
            player.sendMessage(Text.literal("告示牌上的客房編號須為數字。"), false);
            return;
        }

        if (roomId < 1) {
            player.sendMessage(Text.literal("客房編號須為一以上。"), false);
            return;
        }

        if (inn.getRoom(roomId).isPresent()) {
            player.sendMessage(Text.literal("第 " + roomId + " 號客房已在名冊中，若要更動，請待房間管理介面完成後修改。"), false);
            return;
        }

        InnRoom room = InnRoom.create(roomId, "room" + roomId, "", pos, 1, 0);
        room.setGroupId(groupId);
        inn.getRooms().add(room);
        InnPersistentState.get(world).markDirty();
        if (groupId > 0) {
            player.sendMessage(Text.literal("客房已入冊，第 " + roomId + " 號，歸入「" + inn.getRoomGroup(groupId).get().getGroupName() + "」，位置為告示牌 " + formatPos(pos) + "。"), false);
        } else {
            player.sendMessage(Text.literal("客房已入冊，第 " + roomId + " 號，位置為告示牌 " + formatPos(pos) + "。"), false);
        }
    }

    private static String readRoomIdText(SignBlockEntity sign) {
        var frontText = readFirstNonBlankLine(sign.getFrontText());
        if (!frontText.isBlank()) {
            return frontText;
        }
        return readFirstNonBlankLine(sign.getBackText());
    }

    private static String readFirstNonBlankLine(SignText text) {
        for (int line = 0; line < 4; ++line) {
            var value = text.getMessage(line, false).getString().trim();
            if (!value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private static String formatPos(BlockPos pos) {
        return "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }

    public record HammerBinding(String mode, UUID innId, int groupId) {
        public boolean isInnHammer() {
            return MODE_INN.equals(mode);
        }

        public boolean isGroupHammer() {
            return MODE_GROUP.equals(mode);
        }

        public boolean isStaffQuartersHammer() {
            return MODE_STAFF_QUARTERS.equals(mode);
        }
    }
}
