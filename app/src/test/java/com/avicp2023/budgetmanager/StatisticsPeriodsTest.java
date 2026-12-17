package com.avicp2023.budgetmanager;

import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.assertEquals;

public class StatisticsPeriodsTest {
    private final LocalDate today=LocalDate.of(2026,12,17);

    @Test public void dailyRangeContainsOnlySelectedDay() {
        LocalDate[] range=StatisticsPeriods.range(today,StatisticsPeriods.DAY,15);
        assertEquals(LocalDate.of(2026,12,17),range[0]);
        assertEquals(range[0],range[1]);
        LocalDate[] previous=StatisticsPeriods.previousRange(today,StatisticsPeriods.DAY,15);
        assertEquals(LocalDate.of(2026,12,16),previous[0]);
        assertEquals(previous[0],previous[1]);
    }

    @Test public void weeklyComparisonUsesTwoAdjacentSevenDayWeeks() {
        LocalDate[] current=StatisticsPeriods.range(today,StatisticsPeriods.WEEK,15);
        LocalDate[] previous=StatisticsPeriods.previousRange(today,StatisticsPeriods.WEEK,15);
        assertEquals(LocalDate.of(2026,12,14),current[0]);
        assertEquals(LocalDate.of(2026,12,20),current[1]);
        assertEquals(LocalDate.of(2026,12,7),previous[0]);
        assertEquals(LocalDate.of(2026,12,13),previous[1]);
        assertEquals(7,java.time.temporal.ChronoUnit.DAYS.between(current[0],current[1])+1);
        assertEquals(7,java.time.temporal.ChronoUnit.DAYS.between(previous[0],previous[1])+1);
    }

    @Test public void monthlyRangeFollowsConfiguredBudgetCycle() {
        LocalDate[] current=StatisticsPeriods.range(today,StatisticsPeriods.MONTH,15);
        LocalDate[] previous=StatisticsPeriods.previousRange(today,StatisticsPeriods.MONTH,15);
        assertEquals(LocalDate.of(2026,12,15),current[0]);
        assertEquals(LocalDate.of(2027,1,14),current[1]);
        assertEquals(LocalDate.of(2026,11,15),previous[0]);
        assertEquals(LocalDate.of(2026,12,14),previous[1]);
    }

    @Test public void yearlyComparisonUsesCalendarYears() {
        LocalDate[] current=StatisticsPeriods.range(today,StatisticsPeriods.YEAR,15);
        LocalDate[] previous=StatisticsPeriods.previousRange(today,StatisticsPeriods.YEAR,15);
        assertEquals(LocalDate.of(2026,1,1),current[0]);
        assertEquals(LocalDate.of(2026,12,31),current[1]);
        assertEquals(LocalDate.of(2025,1,1),previous[0]);
        assertEquals(LocalDate.of(2025,12,31),previous[1]);
    }
    @Test public void allTimeRangeStartsAtFirstEnteredTransaction() {
        LocalDate dataStart=LocalDate.of(2026,11,19);
        LocalDate[] all=StatisticsPeriods.range(today,StatisticsPeriods.ALL,15,dataStart);
        assertEquals(dataStart,all[0]);
        assertEquals(today,all[1]);
    }

    @Test public void allTimeRangeDoesNotStartBeforeTodayWhenThereAreNoTransactions() {
        LocalDate[] all=StatisticsPeriods.range(today,StatisticsPeriods.ALL,15,today.plusDays(5));
        assertEquals(today,all[0]);
        assertEquals(today,all[1]);
    }

}
