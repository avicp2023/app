package com.avicp2023.budgetmanager;

import java.time.LocalDate;
import java.time.YearMonth;

/** Calculates the user's monthly budget cycle for both budgeting and statistics. */
public final class BudgetCycle {
    private BudgetCycle() { }

    public static LocalDate startFor(LocalDate date,int startDay) {
        validate(startDay);
        YearMonth month=YearMonth.from(date);
        LocalDate start=atDay(month,startDay);
        if(date.isBefore(start))start=atDay(month.minusMonths(1),startDay);
        return start;
    }

    public static LocalDate endFor(LocalDate cycleStart,int startDay) {
        validate(startDay);
        YearMonth nextMonth=YearMonth.from(cycleStart).plusMonths(1);
        return atDay(nextMonth,startDay).minusDays(1);
    }

    public static LocalDate[] range(LocalDate date,int startDay) {
        LocalDate start=startFor(date,startDay);
        return new LocalDate[]{start,endFor(start,startDay)};
    }

    /** Returns the complete budget cycle immediately before the cycle containing date. */
    public static LocalDate[] previousRange(LocalDate date,int startDay) {
        LocalDate currentStart=startFor(date,startDay);
        LocalDate previousEnd=currentStart.minusDays(1);
        LocalDate previousStart=startFor(previousEnd,startDay);
        return new LocalDate[]{previousStart,endFor(previousStart,startDay)};
    }

    private static LocalDate atDay(YearMonth month,int requestedDay) {
        return month.atDay(Math.min(requestedDay,month.lengthOfMonth()));
    }

    private static void validate(int startDay) {
        if(startDay<1||startDay>31)throw new IllegalArgumentException("startDay must be between 1 and 31");
    }
}
