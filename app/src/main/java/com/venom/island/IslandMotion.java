package com.venom.island;

/** All geometry is in dp, with the top centre as a fixed origin. */
final class IslandMotion {
    static final float SMALL_W = 94, SMALL_H = 30, W = 304, H = 132;
    static final float TRACK_LEFT = 20, TRACK_RIGHT = W - 20, TRACK_Y = 72;
    static final float BUTTON_Y = 103, GAP = 54;

    static float clamp(float x) { return Math.max(0, Math.min(1, x)); }
    static float mix(float a, float b, float t) { return a + (b - a) * t; }

    static float smooth(float start, float end, float t) {
        float p = clamp((t - start) / (end - start));
        return p * p * (3 - 2 * p);
    }

    static float width(float t) { return mix(SMALL_W, W, smooth(0, .86f, t)); }
    static float height(float t) { return mix(SMALL_H, H, smooth(.18f, 1, t)); }
    static float radius(float t) { return mix(15, 26, smooth(.18f, 1, t)); }
    static float contentAlpha(float t) { return smooth(.42f, .94f, t); }

    static float seekFraction(float x) {
        return clamp((x - TRACK_LEFT) / (TRACK_RIGHT - TRACK_LEFT));
    }

    static long position(long base, long updated, float speed, boolean playing, long now, long duration) {
        long elapsed = playing && updated > 0 ? Math.max(0, now - updated) : 0;
        long value = Math.max(0, base + (long)(elapsed * (double)speed));
        return duration > 0 ? Math.min(value, duration) : value;
    }

    static int button(float x, float y) {
        if (Math.abs(y - BUTTON_Y) > 20) return 0;
        for (int i = 1; i <= 3; i++)
            if (Math.abs(x - (W / 2 + (i - 2) * GAP)) <= 24) return i;
        return 0;
    }

    static boolean settle(boolean startedOpen, float dy, float progress) {
        if (Math.abs(dy) > 22) return dy > 0;
        return Math.abs(dy) < 8 ? startedOpen : progress >= .5f;
    }

    private IslandMotion() {}
}
