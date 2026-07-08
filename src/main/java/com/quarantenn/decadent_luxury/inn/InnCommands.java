package com.quarantenn.decadent_luxury.inn;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.quarantenn.decadent_luxury.SettingHammerItem;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Optional;
import java.util.UUID;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class InnCommands {
    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(literal("inn")
                .then(literal("create")
                        .then(argument("name", StringArgumentType.greedyString())
                                .executes(InnCommands::create)))
                .then(literal("status").executes(InnCommands::status))
                .then(literal("debugcheckout")
                        .requires(InnCommands::isOperator)
                        .then(argument("roomId", IntegerArgumentType.integer(1))
                                .executes(InnCommands::debugCheckout)))
                // 測試用：正式打包前移除。
                .then(literal("debugguest").requires(InnCommands::isOperator).executes(InnCommands::debugGuest))
                .then(literal("rent")
                        .then(argument("innId", StringArgumentType.word())
                                .then(argument("roomId", IntegerArgumentType.integer(1))
                                        .executes(InnCommands::rent))))
                .then(literal("book")
                        .then(argument("innId", StringArgumentType.word())
                                .then(argument("roomId", IntegerArgumentType.integer(1))
                                        .then(argument("guestCount", IntegerArgumentType.integer(1))
                                                .then(argument("nights", IntegerArgumentType.integer(1))
                                                        .executes(InnCommands::book))))))
                .then(literal("confirmcheckout").executes(InnCommands::confirmCheckout))));
    }

    private static int create(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
        var existing = InnManager.getInnOwnedBy(context.getSource().getWorld(), player);
        if (existing.isPresent()) {
            context.getSource().sendFeedback(() -> Text.literal("東家名下已有客棧：" + existing.get().getDisplayName()), false);
            context.getSource().sendFeedback(() -> Text.literal("請使用既有客棧槌與東家掌簿管理本店。"), false);
            return 0;
        }

        String name = StringArgumentType.getString(context, "name").trim();
        if (name.isBlank()) {
            context.getSource().sendError(Text.literal("客棧須有名號。"));
            return 0;
        }

        Inn inn = Inn.create(name, player.getUuid());
        InnPersistentState.get(context.getSource().getWorld()).addInn(inn);
        giveItem(player, SettingHammerItem.createInnHammer(inn));

        context.getSource().sendFeedback(() -> Text.literal("客棧名冊已開，編號：" + inn.getInnId()), false);
        context.getSource().sendFeedback(() -> Text.literal("已得客棧槌。持槌點有書講台可立櫃台，點門可增刪迎客路。"), false);
        return 1;
    }

    private static int status(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
        ServerWorld world = context.getSource().getWorld();
        Inn inn = ownedInnOrMessage(context, player);
        if (inn == null) {
            return 0;
        }

        int loadedStaff = countLoadedStaff(world, inn);
        context.getSource().sendFeedback(() -> Text.literal("人手：" + inn.getStaffIds().size() + " 名登冊，" + loadedStaff + " 名在場。"), false);
        sendLoadedStaffPositions(context, world, inn);
        return 1;
    }

    private static int debugGuest(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
        Inn inn = ownedInnOrMessage(context, player);
        if (inn == null) {
            return 0;
        }
        if (!InnGuestManager.spawnGuestNow(context.getSource().getWorld(), inn)) {
            String reason = InnGuestManager.getGuestSpawnFailure(context.getSource().getWorld(), inn).orElse("生成實體失敗。");
            context.getSource().sendError(Text.literal("此刻無法喚來旅客：" + reason));
            return 0;
        }
        context.getSource().sendFeedback(() -> Text.literal("測試旅客已在櫃台附近現身。此指令正式打包前要移除。"), false);
        return 1;
    }

    private static boolean isOperator(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            return player.isCreativeLevelTwoOp();
        } catch (CommandSyntaxException exception) {
            return true;
        }
    }

    private static int debugCheckout(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
        Inn inn = ownedInnOrMessage(context, player);
        if (inn == null) {
            return 0;
        }

        int roomId = IntegerArgumentType.getInteger(context, "roomId");
        var room = inn.getRoom(roomId);
        if (room.isEmpty()) {
            context.getSource().sendError(Text.literal("查無此客房。"));
            return 0;
        }
        if (room.get().getState() != RoomState.OCCUPIED || room.get().getCurrentGuestId() == null) {
            context.getSource().sendError(Text.literal("此房目前無人下榻。"));
            return 0;
        }
        if (!room.get().isNpcGuest()) {
            context.getSource().sendError(Text.literal("此房住的是玩家，不能以此令催促退宿。"));
            return 0;
        }

        room.get().setCheckoutTime(context.getSource().getWorld().getTime());
        InnPersistentState.get(context.getSource().getWorld()).markDirty();
        context.getSource().sendFeedback(() -> Text.literal("已請此房客官即刻辦理退宿。"), false);
        return 1;
    }

    private static int rent(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
        UUID innId;
        try {
            innId = UUID.fromString(StringArgumentType.getString(context, "innId"));
        } catch (IllegalArgumentException exception) {
            context.getSource().sendError(Text.literal("客棧編號不正確。"));
            return 0;
        }

        int roomId = IntegerArgumentType.getInteger(context, "roomId");
        return InnBookingInput.start(player, innId, roomId) ? 1 : 0;
    }

    private static int book(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
        UUID innId;
        try {
            innId = UUID.fromString(StringArgumentType.getString(context, "innId"));
        } catch (IllegalArgumentException exception) {
            context.getSource().sendError(Text.literal("客棧編號不正確。"));
            return 0;
        }

        int roomId = IntegerArgumentType.getInteger(context, "roomId");
        int guestCount = IntegerArgumentType.getInteger(context, "guestCount");
        int nights = IntegerArgumentType.getInteger(context, "nights");
        return InnkeeperInteractionHandler.rentRoom(player, innId, roomId, guestCount, nights) ? 1 : 0;
    }

    private static int confirmCheckout(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();

        var inn = InnManager.getInnForGuest(player.getEntityWorld(), player.getUuid());
        if (inn.isEmpty()) {
            player.sendMessage(Text.literal("客官尚未投宿，無房可退。"), false);
            return 0;
        }

        for (InnRoom room : inn.get().getRooms()) if (player.getUuid().equals(room.getCurrentGuestId())) {
            room.clearStay();
            room.setState(RoomState.AVAILABLE);
            InnLedgerService.recordCheckout(player.getEntityWorld(), inn.get());
            InnPersistentState.get(player.getEntityWorld()).markDirty();
            player.sendMessage(Text.literal("掌櫃點頭記下：已從「" + room.getRoomName() + "」提早退宿。"), false);
            return 1;
        }
        player.sendMessage(Text.literal("房簿之中尋不著客官的住處。"), false);
        return 0;
    }

    private static Inn ownedInnOrMessage(CommandContext<ServerCommandSource> context, ServerPlayerEntity player) {
        var inn = InnManager.getInnOwnedBy(context.getSource().getWorld(), player);
        if (inn.isEmpty()) {
            context.getSource().sendError(Text.literal("東家名下尚無客棧，請先用 /inn create <店名>。"));
            return null;
        }
        return inn.get();
    }

    private static void giveItem(ServerPlayerEntity player, ItemStack stack) {
        if (!player.getInventory().insertStack(stack)) player.dropItem(stack, false);
    }

    private static int countLoadedStaff(ServerWorld world, Inn inn) {
        return (int) java.util.stream.StreamSupport.stream(world.iterateEntities().spliterator(), false)
                .filter(entity -> entity instanceof InnStaffEntity)
                .map(entity -> (InnStaffEntity) entity)
                .filter(staff -> staff.getInnId().isPresent() && staff.getInnId().get().equals(inn.getInnId()))
                .count();
    }

    private static void sendLoadedStaffPositions(CommandContext<ServerCommandSource> context, ServerWorld world, Inn inn) {
        java.util.stream.StreamSupport.stream(world.iterateEntities().spliterator(), false)
                .filter(entity -> entity instanceof InnStaffEntity)
                .map(entity -> (InnStaffEntity) entity)
                .filter(staff -> staff.getInnId().isPresent() && staff.getInnId().get().equals(inn.getInnId()))
                .forEach(staff -> context.getSource().sendFeedback(() -> Text.literal(
                        " - " + roleName(staff.getRole())
                                + "：" + staff.getUuidAsString()
                                + " 在 " + formatPos(staff.getBlockPos())
                ), false));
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
