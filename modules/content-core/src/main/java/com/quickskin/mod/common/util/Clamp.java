package com.quickskin.mod.common.util;

/**
 * Clamps a value into a range, as Minecraft's {@code Mth.clamp} did until 26.4 removed it: a value
 * below {@code min} becomes {@code min}, one above {@code max} becomes {@code max}. Unlike
 * {@code Math.clamp}, which Java 17 targets lack, it never throws when {@code min > max}.
 */
public final class Clamp {
    private Clamp() {
    }

    public static int clamp(int value, int min, int max) {
        return value < min ? min : Math.min(value, max);
    }

    public static long clamp(long value, long min, long max) {
        return value < min ? min : Math.min(value, max);
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : Math.min(value, max);
    }

    public static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }
}
