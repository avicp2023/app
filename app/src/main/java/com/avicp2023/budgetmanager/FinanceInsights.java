package com.avicp2023.budgetmanager;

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

    public static int budgetUsagePercent(long used,long budget) {
        if(budget<=0)return 0;
        return (int)Math.max(0,Math.min(100,Math.round(used*100.0/budget)));
    }
}
