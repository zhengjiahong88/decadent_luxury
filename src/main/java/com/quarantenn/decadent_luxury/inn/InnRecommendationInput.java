package com.quarantenn.decadent_luxury.inn;

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InnRecommendationInput {
    private static final Map<UUID, PendingRecommendation> PENDING_RECOMMENDATIONS = new ConcurrentHashMap<>();

    public static void register() {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
            String text = message.getContent().getString();
            return !handleChat(sender, text);
        });
    }

    public static boolean start(ServerPlayerEntity player, Inn inn) {
        if (InnManager.getInnForGuest(player.getEntityWorld(), player.getUuid()).isPresent()) {
            player.sendMessage(Text.literal("客官已有住處。若要提早退宿，請右鍵掌櫃相商。"), false);
            return false;
        }

        PENDING_RECOMMENDATIONS.put(player.getUuid(), new PendingRecommendation(inn.getInnId()));
        player.sendMessage(Text.literal("掌櫃拱手道：客官，歡迎來到「" + inn.getDisplayName() + "」。"), false);
        player.sendMessage(Text.literal("掌櫃拱手道：客官若改了主意，輸入「作罷」即可。"), false);
        player.sendMessage(Text.literal("幾位投宿？"), false);
        return true;
    }

    private static boolean handleChat(ServerPlayerEntity player, String text) {
        PendingRecommendation pending = PENDING_RECOMMENDATIONS.get(player.getUuid());
        if (pending == null) {
            return false;
        }

        String value = text.trim();
        if (isCancel(value)) {
            PENDING_RECOMMENDATIONS.remove(player.getUuid());
            player.sendMessage(Text.literal("此樁投宿便先作罷。"), false);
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
                player.sendMessage(Text.literal("欲住幾晚？"), false);
            }
            case NIGHTS -> {
                Integer nights = parsePositiveInt(player, value, "晚數");
                if (nights == null) {
                    return true;
                }
                PENDING_RECOMMENDATIONS.remove(player.getUuid());
                showRecommendedRooms(player, pending.innId, pending.guestCount, nights);
            }
        }
        return true;
    }

    private static void showRecommendedRooms(ServerPlayerEntity player, UUID innId, int guestCount, int nights) {
        Inn inn = InnPersistentState.get(player.getEntityWorld()).getInn(innId).orElse(null);
        if (inn == null || !inn.isOpen()) {
            player.sendMessage(Text.literal("掌櫃尋不著房簿，或小店尚未開張。"), false);
            return;
        }

        var recommendedRooms = inn.getRooms().stream()
                .filter(room -> room.getState() == RoomState.AVAILABLE)
                .filter(room -> room.getBedNumber() >= guestCount)
                .toList();

        if (recommendedRooms.isEmpty()) {
            player.sendMessage(Text.literal("掌櫃翻過房簿，歉然道：合乎人數的空房已無。"), false);
            return;
        }

        player.sendMessage(Text.literal("掌櫃略一沉吟，道：依客官人數與晚數，這幾間最合適："), false);
        for (InnRoom room : recommendedRooms) {
            int totalPrice = room.getPrice() * nights;
            var roomLine = Text.literal(" - #" + room.getRoomId()
                    + " " + room.getRoomName()
                    + " / 床位=" + room.getBedNumber()
                    + " / 共 " + totalPrice + " 枚銀兩");
            if (!room.getIntroduction().isBlank()) {
                roomLine.append(Text.literal(" / " + room.getIntroduction()));
            }
            roomLine.append(Text.literal(" [投宿]")
                    .formatted(Formatting.GREEN)
                    .styled(style -> style.withClickEvent(new ClickEvent.RunCommand("/inn book " + innId + " " + room.getRoomId() + " " + guestCount + " " + nights))));
            player.sendMessage(roomLine, false);
        }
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

    private static class PendingRecommendation {
        private final UUID innId;
        private Step step = Step.GUEST_COUNT;
        private int guestCount = 1;

        private PendingRecommendation(UUID innId) {
            this.innId = innId;
        }
    }
}
