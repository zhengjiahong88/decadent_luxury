package com.quarantenn.decadent_luxury.inn;

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InnBookingInput {
    private static final Map<UUID, PendingBooking> PENDING_BOOKINGS = new ConcurrentHashMap<>();

    public static void register() {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
            String text = message.getContent().getString();
            return !handleChat(sender, text);
        });
    }

    public static boolean start(ServerPlayerEntity player, UUID innId, int roomId) {
        if (InnManager.getInnForGuest(player.getEntityWorld(), player.getUuid()).isPresent()) {
            player.sendMessage(Text.literal("客官已有住處。若要提早退宿，請右鍵掌櫃相商。"), false);
            return false;
        }

        PENDING_BOOKINGS.put(player.getUuid(), new PendingBooking(innId, roomId));
        player.sendMessage(Text.literal("掌櫃拱手道：客官若改了主意，輸入「作罷」即可。"), false);
        player.sendMessage(Text.literal("敢問同行幾人？"), false);
        return true;
    }

    private static boolean handleChat(ServerPlayerEntity player, String text) {
        PendingBooking pending = PENDING_BOOKINGS.get(player.getUuid());
        if (pending == null) {
            return false;
        }

        String value = text.trim();
        if (isCancel(value)) {
            PENDING_BOOKINGS.remove(player.getUuid());
            player.sendMessage(Text.literal("此樁訂房便先作罷。"), false);
            return true;
        }

        switch (pending.step) {
            case GUEST_COUNT -> {
                Integer guestCount = parsePositiveInt(player, value, "人數");
                if (guestCount == null) {
                    return true;
                }
                pending.guestCount = guestCount;
                pending.step = Step.NIGHTS;
                player.sendMessage(Text.literal("客官打算住幾晚？"), false);
            }
            case NIGHTS -> {
                Integer nights = parsePositiveInt(player, value, "晚數");
                if (nights == null) {
                    return true;
                }
                PENDING_BOOKINGS.remove(player.getUuid());
                InnkeeperInteractionHandler.rentRoom(player, pending.innId, pending.roomId, pending.guestCount, nights);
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

    private enum Step {
        GUEST_COUNT,
        NIGHTS
    }

    private static class PendingBooking {
        private final UUID innId;
        private final int roomId;
        private Step step = Step.GUEST_COUNT;
        private int guestCount = 1;

        private PendingBooking(UUID innId, int roomId) {
            this.innId = innId;
            this.roomId = roomId;
        }
    }
}
