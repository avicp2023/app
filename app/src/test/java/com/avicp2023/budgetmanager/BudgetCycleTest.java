package com.avicp2023.budgetmanager;

import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.assertEquals;

public class BudgetCycleTest {
    @Test public void fifteenthStartsCycleThroughFourteenthOfNextMonth() {
        LocalDate[] range=BudgetCycle.range(LocalDate.of(2026,12,10),15);
        assertEquals(LocalDate.of(2026,11,15),range[0]);
        assertEquals(LocalDate.of(2026,12,14),range[1]);
    }

    @Test public void cycleStartsOnSelectedDay() {
        LocalDate[] range=BudgetCycle.range(LocalDate.of(2026,12,15),15);
        assertEquals(LocalDate.of(2026,12,15),range[0]);
        assertEquals(LocalDate.of(2027,1,14),range[1]);
    }

    @Test public void dayThirtyOneClampsForShortMonthsAndRestoresNextMonth() {
        LocalDate[] february=BudgetCycle.range(LocalDate.of(2026,2,28),31);
        assertEquals(LocalDate.of(2026,2,28),february[0]);
        assertEquals(LocalDate.of(2026,3,30),february[1]);
        LocalDate[] march=BudgetCycle.range(LocalDate.of(2026,3,31),31);
        assertEquals(LocalDate.of(2026,3,31),march[0]);
        assertEquals(LocalDate.of(2026,4,29),march[1]);
    }

    @Test public void previousCycleUsesTheSameFifteenthDayBoundary() {
        LocalDate[] current=BudgetCycle.range(LocalDate.of(2026,12,10),15);
        LocalDate[] previous=BudgetCycle.previousRange(LocalDate.of(2026,12,10),15);
        assertEquals(LocalDate.of(2026,11,15),current[0]);
        assertEquals(LocalDate.of(2026,12,14),current[1]);
        assertEquals(LocalDate.of(2026,10,15),previous[0]);
        assertEquals(LocalDate.of(2026,11,14),previous[1]);
        assertEquals(current[0].minusDays(1),previous[1]);
    }

    @Test public void previousCalendarCycleWhenStartDayIsOne() {
        LocalDate[] previous=BudgetCycle.previousRange(LocalDate.of(2026,12,10),1);
        assertEquals(LocalDate.of(2026,11,1),previous[0]);
        assertEquals(LocalDate.of(2026,11,30),previous[1]);
    }

    @Test public void defaultFirstDayPreservesCalendarMonths() {
        LocalDate[] range=BudgetCycle.range(LocalDate.of(2026,12,10),1);
        assertEquals(LocalDate.of(2026,12,1),range[0]);
        assertEquals(LocalDate.of(2026,12,31),range[1]);
    }
}
