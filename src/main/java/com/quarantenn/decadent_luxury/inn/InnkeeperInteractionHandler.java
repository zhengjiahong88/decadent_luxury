package com.quarantenn.decadent_luxury.inn;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

public class InnkeeperInteractionHandler {
    public static boolean rentRoom(ServerPlayerEntity player, UUID innId, int roomId, int guestCount, int nights) {
        var inn = InnPersistentState.get(player.getEntityWorld()).getInn(innId);
        if (inn.isEmpty()) {
            player.sendMessage(Text.literal("掌櫃尋不著這家客棧的簿冊。"), false);
            return false;
        }
        if (!inn.get().isOpen()) {
            player.sendMessage(Text.literal("掌櫃拱手道：小店尚未開張。"), false);
            return false;
        }
        var room = inn.get().getRoom(roomId);
        if (room.isEmpty() || room.get().getState() != RoomState.AVAILABLE) {
            player.sendMessage(Text.literal("此房眼下不可投宿。"), false);
            return false;
        }
        if (InnManager.getInnForGuest(player.getEntityWorld(), player.getUuid()).isPresent()) {
            player.sendMessage(Text.literal("客官已有住處，若要另投他房，須先退了舊房。"), false);
            return false;
        }
        if (guestCount > room.get().getBedNumber()) {
            player.sendMessage(Text.literal("同行人數過多，此房僅有 " + room.get().getBedNumber() + " 張床。"), false);
            return false;
        }

        int totalPrice = room.get().getPrice() * nights;
        if (!InnEconomy.removeEmeralds(player, totalPrice)) {
            player.sendMessage(Text.literal("客官囊中銀兩不足，房錢共需 " + totalPrice + " 枚。"), false);
            return false;
        }

        room.get().setState(RoomState.OCCUPIED);
        room.get().setCurrentGuestId(player.getUuid());
        room.get().setGuestCount(guestCount);
        room.get().setNights(nights);
        room.get().setCheckoutTime(InnStayManager.checkoutTime(player.getEntityWorld(), nights));
        inn.get().addBalance(totalPrice);
        InnLedgerService.recordCheckIn(player.getEntityWorld(), inn.get(), player.getName().getString(), room.get(), guestCount, nights, totalPrice);
        InnPersistentState.get(player.getEntityWorld()).markDirty();

        InnRoom bookedRoom = room.get();
        BlockPos roomPos = bookedRoom.getRoomPos();
        player.sendMessage(Text.literal("掌櫃收下房錢，笑道：已為客官定下「" + room.get().getRoomName()
                + "」，同行 " + guestCount
                + " 人，住 " + nights
                + " 晚，共 " + totalPrice
                + " 枚銀兩。下榻處在 " + formatPos(roomPos)), false);

        ServerWorld world = player.getEntityWorld();
        var server = InnGuideService.findIdleServer(world, inn.get(), player.getBlockPos());
        if (server.isEmpty()) {
            player.sendMessage(Text.literal("掌櫃拱手道：店中小二此刻皆有差遣。客官的下榻處已留妥，請先循座標前往：" + formatPos(bookedRoom.getRoomPos())), false);
            return true;
        }

        server.get().startGuiding(player.getUuid(), InnGuideService.buildTargets(inn.get(), bookedRoom));
        player.sendMessage(Text.literal("掌櫃喚道：小二，領這位客官往下榻處去。"), false);
        return true;
    }

    private static String formatPos(BlockPos pos) {
        return "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }
}
