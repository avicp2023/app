package com.avicp2023.budgetmanager;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Shared date ranges for daily, weekly, budget-cycle, yearly and all-time statistics. */
public final class StatisticsPeriods {
    public static final int DAY=0, WEEK=1, MONTH=2, YEAR=3, ALL=4;
    private StatisticsPeriods() { }

    public static LocalDate[] range(LocalDate date,int period,int budgetCycleStartDay) {
        return range(date,period,budgetCycleStartDay,LocalDate.of(1900,1,1));
    }

    public static LocalDate[] range(LocalDate date,int period,int budgetCycleStartDay,LocalDate dataStartDate) {
        switch(period) {
            case DAY:
                return new LocalDate[]{date,date};
            case WEEK: {
                LocalDate start=date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                return new LocalDate[]{start,start.plusDays(6)};
            }
            case MONTH:
                return BudgetCycle.range(date,budgetCycleStartDay);
            case YEAR: {
                LocalDate start=date.withDayOfYear(1);
                return new LocalDate[]{start,start.withDayOfYear(start.lengthOfYear())};
            }
            case ALL:
                LocalDate start=dataStartDate==null?date:dataStartDate;
                if(start.isAfter(date))start=date;
                return new LocalDate[]{start,date};
            default:
                throw new IllegalArgumentException("Unknown statistics period: "+period);
        }
    }

    public static LocalDate[] previousRange(LocalDate date,int period,int budgetCycleStartDay) {
        switch(period) {
            case DAY: {
                LocalDate previous=date.minusDays(1);
                return new LocalDate[]{previous,previous};
            }
            case WEEK: {
                LocalDate start=date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
                return new LocalDate[]{start,start.plusDays(6)};
            }
            case MONTH:
                return BudgetCycle.previousRange(date,budgetCycleStartDay);
            case YEAR: {
                LocalDate start=LocalDate.of(date.getYear()-1,1,1);
                return new LocalDate[]{start,LocalDate.of(date.getYear()-1,12,31)};
            }
            default:
                throw new IllegalArgumentException("Previous range is not defined for period: "+period);
        }
    }

    public static String periodCaption(int period) {
        switch(period) {
            case DAY:return "היום";
            case WEEK:return "השבוע";
            case MONTH:return "במחזור התקציב";
            case YEAR:return "השנה";
            default:return "בתקופה";
        }
    }

    public static String comparisonTitle(int period) {
        switch(period) {
            case DAY:return "השוואה ליום הקודם";
            case WEEK:return "השוואה לשבוע הקודם";
            case MONTH:return "השוואה למחזור התקציב הקודם";
            case YEAR:return "השוואה לשנה הקודמת";
            default:return "השוואה לתקופה הקודמת";
        }
    }
}
