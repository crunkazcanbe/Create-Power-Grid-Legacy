package org.patryk3211.powergrid.utility;

/** The parts of 1.20 net.minecraft.util.Mth that Power Grid uses, for 1.12 (which has MathHelper without lerp etc). */
public final class Mth {
    private Mth() {}
    public static int clamp(int v, int min, int max) { return v < min ? min : Math.min(v, max); }
    public static long clamp(long v, long min, long max) { return v < min ? min : Math.min(v, max); }
    public static float clamp(float v, float min, float max) { return v < min ? min : Math.min(v, max); }
    public static double clamp(double v, double min, double max) { return v < min ? min : Math.min(v, max); }
    public static float lerp(float t, float a, float b) { return a + t * (b - a); }
    public static double lerp(double t, double a, double b) { return a + t * (b - a); }
    public static int lerpInt(float t, int a, int b) { return a + (int) Math.floor(t * (b - a)); }
    public static int floor(float v) { int i = (int) v; return v < i ? i - 1 : i; }
    public static int floor(double v) { int i = (int) v; return v < i ? i - 1 : i; }
    public static int ceil(float v) { int i = (int) v; return v > i ? i + 1 : i; }
    public static int ceil(double v) { int i = (int) v; return v > i ? i + 1 : i; }
    public static int abs(int v) { return Math.abs(v); }
    public static float abs(float v) { return Math.abs(v); }
    public static double abs(double v) { return Math.abs(v); }
    public static float map(float v, float a0, float a1, float b0, float b1) { return lerp((v - a0) / (a1 - a0), b0, b1); }
    public static double map(double v, double a0, double a1, double b0, double b1) { return lerp((v - a0) / (a1 - a0), b0, b1); }
    public static float sqrt(float v) { return (float) Math.sqrt(v); }
    public static float sin(float v) { return (float) Math.sin(v); }
    public static float cos(float v) { return (float) Math.cos(v); }
    public static int hsvToRgb(float h, float s, float v) { return java.awt.Color.HSBtoRGB(h, s, v) & 0xFFFFFF; }
}
