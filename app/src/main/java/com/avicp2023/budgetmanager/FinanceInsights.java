package com.avicp2023.budgetmanager;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Small, deterministic calculations used by the dashboard finance insights. */
public final class FinanceInsights {
    private FinanceInsights() { }

    public static long freeToSpend(long balance,long futureCommittedExpenses,
                                   long monthlyBudget,long projectedMonthExpenses) {
        long cashAvailable=balance-futureCommittedExpenses;
        long budgetAvailable=monthlyBudget>0?monthlyBudget-projectedMonthExpenses:Long.MAX_VALUE;
        return Math.max(0,Math.min(cashAvailable,budgetAvailable));
    }

    public static long projectedEndBalance(long currentBalance,long futureRecurringIncome,
                                            long futureRecurringExpenses,long averageDailyVariableSpend,
                                            int remainingDays) {
        long recurringNetChange=futureRecurringIncome-futureRecurringExpenses;
        long remainingVariableExpenses=Math.max(0,averageDailyVariableSpend)*Math.max(0,remainingDays);
        return currentBalance+recurringNetChange-remainingVariableExpenses;
    }

    /** Projects remaining non-recurring variable expenses using the exact average (in cents). */
    public static long projectedVariableExpenses(long nonRecurringExpensesToDate,
                                                 int elapsedDays,int remainingDays) {
        if(nonRecurringExpensesToDate<=0||elapsedDays<=0||remainingDays<=0)return 0;
        return BigDecimal.valueOf(nonRecurringExpensesToDate)
                .multiply(BigDecimal.valueOf(remainingDays))
                .divide(BigDecimal.valueOf(elapsedDays),0,RoundingMode.HALF_UP)
                .longValue();
    }

    /** Forecasts only known recurring instructions, keeping estimates out of this figure. */
    public static long projectedBalanceFromRecurring(long currentBalance,
                                                      long futureRecurringIncome,
                                                      long futureRecurringExpenses) {
        return currentBalance+futureRecurringIncome-futureRecurringExpenses;
    }

    /** Transparent month-end formula: balance + future income - future expenses - variable estimate. */
    public static long projectedEndBalanceWithVariableExpenses(long currentBalance,
                                                               long futureRecurringIncome,
                                                               long futureRecurringExpenses,
                                                               long remainingVariableExpenses) {
        return currentBalance+futureRecurringIncome-futureRecurringExpenses-
                Math.max(0,remainingVariableExpenses);
    }

    public static int budgetUsagePercent(long used,long budget) {
        if(budget<=0)return 0;
        return (int)Math.max(0,Math.min(100,Math.round(used*100.0/budget)));
    }
}
