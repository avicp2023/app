package com.avicp2023.budgetmanager;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

public class CategoryIdentityTest {
    @Test public void idKeepsCategoryTogetherAfterNameOrIconChange() {
        assertEquals(CategoryIdentity.key(14,"השקעות","📈"),
                CategoryIdentity.key(14,"השקעות","💹"));
        assertEquals(CategoryIdentity.key(14,"השקעות","📈"),
                CategoryIdentity.key(14,"השקעות וחסכונות","📈"));
    }
    @Test public void legacyRowsWithoutIdsUseNameAndIcon() {
        assertEquals(CategoryIdentity.key(0,"מזון","🛒"),
                CategoryIdentity.key(0,"מזון","🛒"));
        assertNotEquals(CategoryIdentity.key(0,"מזון","🛒"),
                CategoryIdentity.key(0,"מזון","🥦"));
    }
}
