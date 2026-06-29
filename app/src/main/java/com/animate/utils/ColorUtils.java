package com.animate.utils;

import android.graphics.Color;

public class ColorUtils {
    public static String colorToRGBA(int color) {
        return String.format("rgba(%d, %d, %d, %d)", Color.red(color), Color.green(color), Color.blue(color), Color.alpha(color));
    }

    public static String colorToHex(int color) {
        return String.format("#%06X", (0xFFFFFF & color));
    }

    public static float getColorAlpha(int color) {
        return (float) Color.alpha(color) / 255f;
    }
}
