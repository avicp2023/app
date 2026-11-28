package com.avicp2023.budgetmanager;

/**
 * Generates a deterministic, non-repeating sequence of vivid chart colors.
 * The golden-angle hue step spreads adjacent categories around the color wheel,
 * while small saturation/value variations help maintain separation.
 */
public final class CategoryColorPalette {
    private static final double GOLDEN_ANGLE = 137.50776405003785d;

    private CategoryColorPalette() { }

    public static int colorForIndex(int index) {
        int safeIndex = Math.max(0, index);
        double hue = (safeIndex * GOLDEN_ANGLE) % 360.0d;
        double saturation = 0.72d + (safeIndex % 3) * 0.08d;
        double value = 0.86d + (safeIndex % 2) * 0.10d;
        return hsvToArgb(hue, saturation, value);
    }

    private static int hsvToArgb(double hue, double saturation, double value) {
        double chroma = value * saturation;
        double sector = hue / 60.0d;
        double x = chroma * (1.0d - Math.abs((sector % 2.0d) - 1.0d));
        double r=0,g=0,b=0;
        if (sector < 1.0d) { r=chroma; g=x; }
        else if (sector < 2.0d) { r=x; g=chroma; }
        else if (sector < 3.0d) { g=chroma; b=x; }
        else if (sector < 4.0d) { g=x; b=chroma; }
        else if (sector < 5.0d) { r=x; b=chroma; }
        else { r=chroma; b=x; }
        double match=value-chroma;
        int red=(int)Math.round((r+match)*255.0d);
        int green=(int)Math.round((g+match)*255.0d);
        int blue=(int)Math.round((b+match)*255.0d);
        return 0xFF000000 | (red<<16) | (green<<8) | blue;
    }
}
