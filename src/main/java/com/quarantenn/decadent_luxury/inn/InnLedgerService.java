package com.quarantenn.decadent_luxury.inn;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LecternBlock;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.WrittenBookContentComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.RawFilteredPair;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class InnLedgerService {
    public static void recordCheckIn(ServerWorld world, Inn inn, String guestName, InnRoom room, int guestCount, int nights, int amount) {
        inn.addTodayIncome(amount);
        inn.addLedgerEntry(new InnLedgerEntry(guestName, room.getRoomName(), guestCount, nights, amount, world.getTimeOfDay()));
        refreshCounterBook(world, inn);
    }

    public static void recordCheckout(ServerWorld world, Inn inn) {
        refreshCounterBook(world, inn);
    }

    public static void recordWithdraw(ServerWorld world, Inn inn) {
        refreshCounterBook(world, inn);
    }

    public static void refreshCounterBook(ServerWorld world, Inn inn) {
        var counterPos = inn.getCounterPos();
        if (counterPos == null) {
            return;
        }

        BlockState state = world.getBlockState(counterPos);
        if (!state.isOf(Blocks.LECTERN) || !state.get(LecternBlock.HAS_BOOK)) {
            return;
        }
        if (!(world.getBlockEntity(counterPos) instanceof LecternBlockEntity lectern)) {
            return;
        }

        var book = lectern.getBook();
        if (book.isEmpty()) {
            return;
        }

        var ledger = new ItemStack(Items.WRITTEN_BOOK);
        ledger.set(DataComponentTypes.WRITTEN_BOOK_CONTENT, new WrittenBookContentComponent(
                RawFilteredPair.of(inn.getDisplayName() + "帳冊"),
                "掌櫃",
                0,
                pages(inn),
                true
        ));
        lectern.setBook(ledger);
        lectern.markDirty();
    }

    private static List<RawFilteredPair<Text>> pages(Inn inn) {
        var pages = new ArrayList<RawFilteredPair<Text>>();
        pages.add(RawFilteredPair.of(Text.literal(summaryPage(inn))));
        pages.add(RawFilteredPair.of(Text.literal(recentEntriesPage(inn))));
        return pages;
    }

    private static String summaryPage(Inn inn) {
        return inn.getDisplayName() + "帳冊\n\n"
                + "今日收入：" + inn.getTodayIncome() + "\n"
                + "今日薪資：" + inn.getTodayWageExpense() + "\n"
                + "累積欠薪：" + inn.getUnpaidWages() + "\n"
                + "帳上銀兩：" + inn.getBalance() + "\n"
                + "目前住客：" + occupiedRoomCount(inn) + " 間\n\n"
                + "近來入住：\n"
                + (inn.getLedgerEntries().isEmpty() ? "尚無紀錄" : "詳見後頁");
    }

    private static int occupiedRoomCount(Inn inn) {
        int count = 0;
        for (InnRoom room : inn.getRooms()) {
            if (room.getState() == RoomState.OCCUPIED) {
                ++count;
            }
        }
        return count;
    }

    private static String recentEntriesPage(Inn inn) {
        StringBuilder builder = new StringBuilder("近來入住\n\n");
        if (inn.getLedgerEntries().isEmpty()) {
            builder.append("尚無紀錄");
            return builder.toString();
        }

        int count = 0;
        for (InnLedgerEntry entry : inn.getLedgerEntries()) {
            builder.append(entry.guestName())
                    .append(" 入住 ")
                    .append(entry.roomName())
                    .append("\n")
                    .append(entry.guestCount())
                    .append("人 ")
                    .append(entry.nights())
                    .append("晚 ")
                    .append(entry.amount())
                    .append("枚銀兩\n\n");
            ++count;
            if (count >= 6) {
                break;
            }
        }
        return builder.toString();
    }
}
