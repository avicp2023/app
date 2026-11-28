package com.avicp2023.budgetmanager;

import org.junit.Test;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

public class CategoryColorPaletteTest {
    @Test public void generatesDifferentColorsForManyCategories() {
        Set<Integer> colors=new HashSet<>();
        for(int i=0;i<250;i++) {
            assertTrue("Duplicate color at category index "+i,
                    colors.add(CategoryColorPalette.colorForIndex(i)));
        }
    }

    @Test public void colorForIndexIsDeterministic() {
        assertEquals(CategoryColorPalette.colorForIndex(17),
                CategoryColorPalette.colorForIndex(17));
    }

    @Test public void colorsAreOpaqueAndHaveRgbChannels() {
        int color=CategoryColorPalette.colorForIndex(0);
        assertEquals(0xFF000000,color&0xFF000000);
        assertTrue(((color>>16)&0xFF)>0);
        assertTrue(((color>>8)&0xFF)>0);
        assertTrue((color&0xFF)>0);
    }
}
