package com.quarantenn.decadent_luxury.inn;

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InnRoomSetupInput {
    private static final Map<UUID, PendingRoom> PENDING_ROOMS = new ConcurrentHashMap<>();

    public static void register() {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
            String text = message.getContent().getString();
            return !handleChat(sender, text);
        });
    }

    public static void start(ServerPlayerEntity player, Inn inn, BlockPos roomPos) {
        PENDING_ROOMS.put(player.getUuid(), new PendingRoom(inn.getInnId(), roomPos));
        player.sendMessage(Text.literal("開始登記客房。若要作罷，輸入「作罷」。"), false);
        player.sendMessage(Text.literal("房名："), false);
    }

    private static boolean handleChat(ServerPlayerEntity player, String text) {
        PendingRoom pending = PENDING_ROOMS.get(player.getUuid());
        if (pending == null) {
            return false;
        }

        String value = text.trim();
        if (isCancel(value)) {
            PENDING_ROOMS.remove(player.getUuid());
            player.sendMessage(Text.literal("客房登記已作罷。"), false);
            return true;
        }

        switch (pending.step) {
            case NAME -> {
                if (value.isBlank()) {
                    player.sendMessage(Text.literal("房名不可空白。"), false);
                    player.sendMessage(Text.literal("房名："), false);
                    return true;
                }
                pending.roomName = value;
                pending.step = Step.INTRODUCTION;
                player.sendMessage(Text.literal("房間簡介："), false);
            }
            case INTRODUCTION -> {
                pending.introduction = value;
                pending.step = Step.BED_NUMBER;
                player.sendMessage(Text.literal("床位數："), false);
            }
            case BED_NUMBER -> {
                Integer bedNumber = parsePositiveInt(player, value, "床位數");
                if (bedNumber == null) {
                    return true;
                }
                pending.bedNumber = bedNumber;
                pending.step = Step.PRICE;
                player.sendMessage(Text.literal("每晚房錢："), false);
            }
            case PRICE -> {
                Integer price = parsePositiveInt(player, value, "房錢");
                if (price == null) {
                    return true;
                }
                finish(player, pending, price);
            }
        }

        return true;
    }

    private static Integer parsePositiveInt(ServerPlayerEntity player, String value, String label) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 1) {
                player.sendMessage(Text.literal(label + "至少須為一。"), false);
                player.sendMessage(Text.literal(label + "："), false);
                return null;
            }
            return parsed;
        } catch (NumberFormatException exception) {
            player.sendMessage(Text.literal(label + "須寫成數字。"), false);
            player.sendMessage(Text.literal(label + "："), false);
            return null;
        }
    }

    private static boolean isCancel(String value) {
        return value.equals("作罷") || value.equalsIgnoreCase("cancel");
    }

    private static void finish(ServerPlayerEntity player, PendingRoom pending, int price) {
        ServerWorld world = player.getEntityWorld();
        Inn inn = InnPersistentState.get(world).getInn(pending.innId).orElse(null);
        if (inn == null) {
            PENDING_ROOMS.remove(player.getUuid());
            player.sendMessage(Text.literal("客棧名冊已失，客房無從登記。"), false);
            return;
        }

        InnRoom room = InnRoom.create(inn.nextRoomId(), pending.roomName, pending.introduction, pending.roomPos, pending.bedNumber, price);
        inn.getRooms().add(room);
        InnPersistentState.get(world).markDirty();
        PENDING_ROOMS.remove(player.getUuid());
        player.sendMessage(Text.literal("客房已入冊，第 " + room.getRoomId() + " 號："
                + " " + room.getRoomName()
                + "，床位=" + room.getBedNumber()
                + "，每晚=" + room.getPrice() + " 枚銀兩"
                + "，下榻處=" + formatPos(room.getRoomPos())), false);
    }

    private static String formatPos(BlockPos pos) {
        return "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }

    private enum Step {
        NAME,
        INTRODUCTION,
        BED_NUMBER,
        PRICE
    }

    private static class PendingRoom {
        private final UUID innId;
        private final BlockPos roomPos;
        private Step step = Step.NAME;
        private String roomName = "";
        private String introduction = "";
        private int bedNumber = 1;

        private PendingRoom(UUID innId, BlockPos roomPos) {
            this.innId = innId;
            this.roomPos = roomPos;
        }
    }
}
