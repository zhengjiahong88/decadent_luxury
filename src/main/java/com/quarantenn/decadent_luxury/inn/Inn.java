package com.quarantenn.decadent_luxury.inn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class Inn {
    public static final Codec<Inn> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Uuids.CODEC.fieldOf("inn_id").forGetter(Inn::getInnId),
            Uuids.CODEC.optionalFieldOf("owner_id").forGetter(inn -> Optional.ofNullable(inn.getOwnerId())),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Inn::getName),
            BlockPos.CODEC.optionalFieldOf("counter_pos").forGetter(inn -> Optional.ofNullable(inn.getCounterPos())),
            BlockPos.CODEC.listOf().optionalFieldOf("entrance_path", List.of()).forGetter(Inn::getEntrancePath),
            InnRoomGroup.CODEC.listOf().optionalFieldOf("room_groups", List.of()).forGetter(Inn::getRoomGroups),
            InnStaffQuarters.CODEC.optionalFieldOf("staff_quarters").forGetter(inn -> Optional.ofNullable(inn.getStaffQuarters())),
            Uuids.CODEC.listOf().fieldOf("staff_ids").forGetter(inn -> List.copyOf(inn.getStaffIds())),
            InnEmployee.CODEC.listOf().optionalFieldOf("employees", List.of()).forGetter(Inn::getEmployees),
            InnRoom.CODEC.listOf().fieldOf("rooms").forGetter(Inn::getRooms),
            Codec.LONG.fieldOf("balance").forGetter(Inn::getBalance),
            Codec.LONG.optionalFieldOf("today_income", 0L).forGetter(Inn::getTodayIncome),
            InnLedgerEntry.CODEC.listOf().optionalFieldOf("ledger_entries", List.of()).forGetter(Inn::getLedgerEntries),
            Codec.LONG.optionalFieldOf("last_payroll_day", -1L).forGetter(Inn::getLastPayrollDay),
            Codec.LONG.optionalFieldOf("today_wage_expense", 0L).forGetter(Inn::getTodayWageExpense),
            Codec.BOOL.fieldOf("open").forGetter(Inn::isOpen)
    ).apply(instance, Inn::new));

    private final UUID innId;
    private UUID ownerId;
    private String name;
    private BlockPos counterPos;
    private final List<BlockPos> entrancePath;
    private final List<InnRoomGroup> roomGroups;
    private InnStaffQuarters staffQuarters;
    private final Set<UUID> staffIds;
    private final List<InnEmployee> employees;
    private final List<InnRoom> rooms;
    private long balance;
    private long todayIncome;
    private final List<InnLedgerEntry> ledgerEntries;
    private long lastPayrollDay, todayWageExpense;
    private boolean open;

    public Inn(UUID innId, Optional<UUID> ownerId, String name, Optional<BlockPos> counterPos, List<BlockPos> entrancePath, List<InnRoomGroup> roomGroups, Optional<InnStaffQuarters> staffQuarters, List<UUID> staffIds, List<InnEmployee> employees, List<InnRoom> rooms, long balance, long todayIncome, List<InnLedgerEntry> ledgerEntries, long lastPayrollDay, long todayWageExpense, boolean open) {
        this.innId = innId;
        this.ownerId = ownerId.orElse(null);
        this.name = name;
        this.counterPos = counterPos.orElse(null);
        this.entrancePath = new ArrayList<>(entrancePath);
        this.roomGroups = new ArrayList<>(roomGroups);
        this.staffQuarters = staffQuarters.orElse(null);
        this.staffIds = new LinkedHashSet<>(staffIds);
        this.employees = new ArrayList<>(employees);
        this.rooms = new ArrayList<>(rooms);
        this.balance = balance;
        this.todayIncome = todayIncome;
        this.ledgerEntries = new ArrayList<>(ledgerEntries);
        this.lastPayrollDay = lastPayrollDay;
        this.todayWageExpense = todayWageExpense;
        this.open = open;
    }

    public static Inn create() {
        return create(null);
    }

    public static Inn create(UUID ownerId) {
        return create("", ownerId);
    }

    public static Inn create(String name, UUID ownerId) {
        return new Inn(UUID.randomUUID(), Optional.ofNullable(ownerId), name, Optional.empty(), List.of(), List.of(), Optional.empty(), List.of(), List.of(), List.of(), 0L, 0L, List.of(), -1L, 0L, false);
    }

    public UUID getInnId() {
        return innId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(UUID ownerId) {
        this.ownerId = ownerId;
    }

    public String getName() {
        return name == null ? "" : name;
    }

    public String getDisplayName() {
        return getName().isBlank() ? "本店" : getName();
    }

    public void setName(String name) {
        this.name = name;
    }

    public BlockPos getCounterPos() {
        return counterPos;
    }

    public void setCounterPos(BlockPos counterPos) {
        this.counterPos = counterPos;
    }

    public BlockPos getEntrancePos() {
        return entrancePath.isEmpty() ? null : entrancePath.get(0);
    }

    public void setEntrancePos(BlockPos entrancePos) {
        this.entrancePath.clear();
        this.entrancePath.add(entrancePos);
    }

    public List<BlockPos> getEntrancePath() {
        return entrancePath;
    }

    public void addEntrancePathPoint(BlockPos entrancePos) {
        this.entrancePath.add(entrancePos);
    }

    public int toggleEntrancePathPoint(BlockPos entrancePos) {
        int index = this.entrancePath.indexOf(entrancePos);
        if (index >= 0) {
            this.entrancePath.remove(index);
            return -(index + 1);
        }

        this.entrancePath.add(entrancePos);
        return this.entrancePath.size();
    }

    public void clearEntrancePath() {
        this.entrancePath.clear();
    }

    public Set<UUID> getStaffIds() {
        return staffIds;
    }

    public List<InnEmployee> getEmployees() {
        return employees;
    }

    public Optional<InnEmployee> getEmployee(UUID staffId) {
        return employees.stream().filter(employee -> employee.getStaffId().equals(staffId)).findFirst();
    }

    public boolean hasEmployeeBed(BlockPos bedPos) {
        return employees.stream().anyMatch(employee -> bedPos.equals(employee.getBedPos()));
    }

    public void addEmployee(InnEmployee employee) {
        staffIds.add(employee.getStaffId());
        employees.removeIf(existing -> existing.getStaffId().equals(employee.getStaffId()));
        employees.add(employee);
    }

    public void removeEmployee(UUID staffId) {
        staffIds.remove(staffId);
        employees.removeIf(employee -> employee.getStaffId().equals(staffId));
    }

    public List<InnRoomGroup> getRoomGroups() {
        return roomGroups;
    }

    public Optional<InnRoomGroup> getRoomGroup(int groupId) {
        return roomGroups.stream().filter(group -> group.getGroupId() == groupId).findFirst();
    }

    public InnStaffQuarters getStaffQuarters() {
        return staffQuarters;
    }

    public void setStaffQuarters(InnStaffQuarters staffQuarters) {
        this.staffQuarters = staffQuarters;
    }

    public List<InnRoom> getRooms() {
        return rooms;
    }

    public long getBalance() {
        return balance;
    }

    public void addBalance(long amount) {
        this.balance += amount;
    }

    public long getTodayIncome() {
        return todayIncome;
    }

    public void addTodayIncome(long amount) {
        this.todayIncome += amount;
    }

    public void resetTodayIncome() {
        todayIncome = 0L;
    }

    public long getLastPayrollDay() {
        return lastPayrollDay;
    }

    public void setLastPayrollDay(long lastPayrollDay) {
        this.lastPayrollDay = lastPayrollDay;
    }

    public long getTodayWageExpense() {
        return todayWageExpense;
    }

    public void setTodayWageExpense(long todayWageExpense) {
        this.todayWageExpense = todayWageExpense;
    }

    public long getUnpaidWages() {
        return employees.stream().mapToLong(InnEmployee::getUnpaidWages).sum();
    }

    public List<InnLedgerEntry> getLedgerEntries() {
        return ledgerEntries;
    }

    public void addLedgerEntry(InnLedgerEntry entry) {
        ledgerEntries.add(0, entry);
        while (ledgerEntries.size() > 20) {
            ledgerEntries.remove(ledgerEntries.size() - 1);
        }
    }

    public boolean removeBalance(long amount) {
        if (amount < 0 || balance < amount) return false;
        balance -= amount;
        return true;
    }

    public boolean isOpen() {
        return open;
    }

    public void setOpen(boolean open) {
        this.open = open;
    }

    public int nextRoomId() {
        return rooms.stream().mapToInt(InnRoom::getRoomId).max().orElse(0) + 1;
    }

    public int nextRoomGroupId() {
        return roomGroups.stream().mapToInt(InnRoomGroup::getGroupId).max().orElse(0) + 1;
    }

    public Optional<InnRoom> getRoom(int roomId) {
        return rooms.stream().filter(room -> room.getRoomId() == roomId).findFirst();
    }
}
