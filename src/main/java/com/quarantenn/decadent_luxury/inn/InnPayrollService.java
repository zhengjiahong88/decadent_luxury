package com.quarantenn.decadent_luxury.inn;

import net.minecraft.server.world.ServerWorld;

public class InnPayrollService {
    public static void tick(ServerWorld world) {
        if (world.getTime() % 200L != 0L) return;
        var day = world.getTime() / 24000L;
        var state = InnPersistentState.get(world);

        for (var inn : state.getInns()) {
            if (inn.getLastPayrollDay() < 0L) {
                inn.setLastPayrollDay(day);
                state.markDirty();
                continue;
            }
            if (day <= inn.getLastPayrollDay()) continue;

            var elapsedDays = (int) Math.min(Integer.MAX_VALUE, day - inn.getLastPayrollDay());
            inn.resetTodayIncome();
            inn.setTodayWageExpense(0L);
            for (var employee : inn.getEmployees())
                employee.addUnpaidWages(employee.getDailyWage() * elapsedDays);

            var wagesDue = inn.getUnpaidWages();
            if (wagesDue > 0L && inn.removeBalance(wagesDue)) {
                for (var employee : inn.getEmployees()) employee.clearUnpaidWages();
                inn.setTodayWageExpense(wagesDue);
            }
            inn.setLastPayrollDay(day);
            InnLedgerService.refreshCounterBook(world, inn);
            state.markDirty();
        }
    }
}
