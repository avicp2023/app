package com.avicp2023.budgetmanager;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class FinanceInsightsTest {
    @Test public void freeToSpendIsLimitedByCashAndBudget() {
        assertEquals(25000,FinanceInsights.freeToSpend(80000,10000,60000,35000));
    }

    @Test public void freeToSpendNeverGoesBelowZero() {
        assertEquals(0,FinanceInsights.freeToSpend(-5000,1000,0,0));
        assertEquals(0,FinanceInsights.freeToSpend(10000,12000,0,0));
    }

    @Test public void monthEndForecastIncludesRecurringAndVariableCosts() {
        assertEquals(73000,FinanceInsights.projectedEndBalance(100000,20000,15000,4000,8));
    }

    @Test public void futureRecurringIncomeIncreasesProjectedBalance() {
        assertEquals(150000,FinanceInsights.projectedEndBalance(100000,50000,0,0,10));
    }

    @Test public void futureRecurringExpensesDecreaseProjectedBalance() {
        assertEquals(70000,FinanceInsights.projectedEndBalance(100000,0,30000,0,10));
    }

    @Test public void projectedBalanceAddsIncomeAndSubtractsExpenses() {
        assertEquals(118000,FinanceInsights.projectedEndBalance(100000,25000,5000,200,10));
    }

    @Test public void variableExpenseForecastUsesExactAverageAndRemainingDays() {
        assertEquals(1603371,FinanceInsights.projectedVariableExpenses(1185100,17,23));
    }

    @Test public void recurringForecastExcludesVariableExpenseEstimates() {
        assertEquals(105000,FinanceInsights.projectedBalanceFromRecurring(100000,20000,15000));
    }

    @Test public void variableEstimateIsAppliedOnlyInSeparateCombinedScenario() {
        long recurringOnly=FinanceInsights.projectedBalanceFromRecurring(100000,20000,15000);
        assertEquals(95000,FinanceInsights.projectedEndBalanceWithVariableExpenses(
                recurringOnly,0,0,10000));
    }

    @Test public void endBalanceForecastBreakdownMatchesDisplayedComponents() {
        assertEquals(-2234194,FinanceInsights.projectedEndBalanceWithVariableExpenses(
                -978670,1373700,1004300,1624924));
    }

    @Test public void variableForecastIsZeroWhenNoDaysRemainOrNoSpendRecorded() {
        assertEquals(0,FinanceInsights.projectedVariableExpenses(10000,10,0));
        assertEquals(0,FinanceInsights.projectedVariableExpenses(0,10,10));
    }

    @Test public void budgetUsageIsBounded() {
        assertEquals(80,FinanceInsights.budgetUsagePercent(80000,100000));
        assertEquals(100,FinanceInsights.budgetUsagePercent(120000,100000));
        assertEquals(0,FinanceInsights.budgetUsagePercent(10,0));
    }
}
