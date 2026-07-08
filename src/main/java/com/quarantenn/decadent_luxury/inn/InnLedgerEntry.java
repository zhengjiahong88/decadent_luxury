package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record InnLedgerEntry(String guestName, String roomName, int guestCount, int nights, int amount, long timeOfDay) {
    public static final Codec<InnLedgerEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("guest_name").forGetter(InnLedgerEntry::guestName),
            Codec.STRING.fieldOf("room_name").forGetter(InnLedgerEntry::roomName),
            Codec.INT.fieldOf("guest_count").forGetter(InnLedgerEntry::guestCount),
            Codec.INT.fieldOf("nights").forGetter(InnLedgerEntry::nights),
            Codec.INT.fieldOf("amount").forGetter(InnLedgerEntry::amount),
            Codec.LONG.fieldOf("time_of_day").forGetter(InnLedgerEntry::timeOfDay)
    ).apply(instance, InnLedgerEntry::new));
}
