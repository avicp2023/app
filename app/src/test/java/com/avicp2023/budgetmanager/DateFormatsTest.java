package com.avicp2023.budgetmanager;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class DateFormatsTest {
    @Test public void convertsTwoDigitDisplayDateToIso() {
        assertEquals("2026-12-09",DateFormats.toIso("09/12/26"));
    }
    @Test public void acceptsFourDigitDisplayDate() {
        assertEquals("2026-12-09",DateFormats.toIso("09/12/2026"));
    }
    @Test public void formatsIsoDateForDisplay() {
        assertEquals("09/12/26",DateFormats.display("2026-12-09"));
    }
    @Test public void rejectsInvalidCalendarDates() {
        assertNull(DateFormats.toIso("31/02/26"));
    }
    @Test public void normalizesDateUsedInTransactionSearch() {
        assertEquals("2026-12-09",DateFormats.toIso("09/12/26"));
        assertEquals("2026-12-09",DateFormats.toIso("9/12/26"));
        assertEquals("2026-12-09",DateFormats.toIso("09.12.26"));
    }
    @Test public void acceptsHyphenAndMixedDateSeparators() {
        assertEquals("2026-12-09",DateFormats.toIso("9-12-26"));
        assertEquals("2026-12-09",DateFormats.toIso("9.12-26"));
        assertEquals("2026-12-09",DateFormats.toIso("09-12/2026"));
    }
    @Test public void acceptsYearlessHyphenDate() {
        assertEquals("2026-12-09",DateFormats.toIso("9-12",2026));
    }
    @Test public void acceptsDateWithoutYearUsingCurrentYear() {
        assertEquals("2026-12-09",DateFormats.toIso("9/12",2026));
        assertEquals("2026-12-09",DateFormats.toIso("09.12",2026));
    }
    @Test public void acceptsDateWithoutYearUsingSystemCurrentYear() {
        String expected=java.time.LocalDate.of(java.time.LocalDate.now().getYear(),12,9).toString();
        assertEquals(expected,DateFormats.toIso("09/12"));
    }
    @Test public void rejectsInvalidDateWithoutYear() {
        assertNull(DateFormats.toIso("31/02",2026));
    }
    @Test public void normalizesIsoDateSearchWithoutChangingIt() {
        assertEquals("2026-12-09",DateFormats.toIso("2026-12-09"));
    }
}
