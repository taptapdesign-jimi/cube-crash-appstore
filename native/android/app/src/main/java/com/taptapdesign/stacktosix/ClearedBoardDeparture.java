package com.taptapdesign.stacktosix;

import java.util.concurrent.ThreadLocalRandom;

/** The iOS board departure gives cells, upper HUD and bottom decor independent tracks. */
final class ClearedBoardDeparture {
    static final int CHROME_HOLD_MS = 1200;
    static final float ELEMENT_SECONDS = .56f / ForestBoardHud.NAVIGATION_SPEED;
    static final float STAGGER_SECONDS = .13f / ForestBoardHud.NAVIGATION_SPEED;
    static final float HUD_LEAD_SECONDS = .05f;

    record Cell(float delay, float settle, float compress, float collapse, float peak) {
        float end() { return delay + settle + compress + collapse; }

        float scale(float age) {
            float t = age - delay;
            if (t <= 0) return 1;
            if (t < settle) return mix(1, .88f, backIn(t / settle, 1.5f));
            t -= settle;
            if (t < compress) return mix(.88f, peak, cube(t / compress));
            return mix(peak, 0, backIn(clamp((t - compress) / collapse), 2));
        }

        float alpha(float age) {
            return 1 - clamp((age - delay - settle) / Math.max(.12f, collapse * .68f));
        }
    }

    private ClearedBoardDeparture() {}

    static Cell[] cells(int count) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int[] order = new int[count];
        for (int i = 0; i < count; i++) order[i] = i;
        for (int index = count - 1; index > 0; index--) {
            int target = random.nextInt(index + 1);
            int previous = order[index];
            order[index] = order[target];
            order[target] = previous;
        }
        Cell[] result = new Cell[count];
        for (int i = 0; i < count; i++) {
            float step = .020f + random.nextFloat() * .010f;
            float burst = random.nextFloat() < .22f ? -random.nextFloat() * .16f : 0;
            float delay = Math.max(0, i * step * .55f + random.nextFloat() * .18f + burst);
            float duration = .55f + random.nextFloat() * .20f;
            float peak = 1.08f + random.nextFloat() * .07f;
            float collapse = Math.max(.10f, (.18f + random.nextFloat() * .08f) * duration);
            float compress = Math.max(.08f, (.12f + random.nextFloat() * .05f) * duration);
            float settle = Math.max(.08f, (.10f + random.nextFloat() * .06f) * duration);
            result[order[i]] = new Cell(delay, settle, compress, collapse, peak);
        }
        return result;
    }

    static double audioDuration(Cell[] cells) {
        float end = 0;
        for (Cell cell : cells) end = Math.max(end, cell.end());
        return end > 0 ? end + .03 : 0;
    }

    static double duration(double cellSeconds) {
        return Math.max(cellSeconds, HUD_LEAD_SECONDS + 3 * STAGGER_SECONDS + ELEMENT_SECONDS);
    }

    static float chromeAge(int elapsed, Cell[] cells) {
        float ready = CHROME_HOLD_MS / 1000f;
        for (Cell cell : cells) ready = Math.max(ready, cell.end());
        return Math.max(0, elapsed / 1000f - ready);
    }

    static float footerProgress(float age) { return cube(clamp(age / .44f)); }
    static float roundProgress(float age) { return cube(clamp(age / .30f)); }
    private static float backIn(float t, float strength) { return t * t * ((strength + 1) * t - strength); }
    private static float cube(float t) { return t * t * t; }
    private static float clamp(float t) { return Math.max(0, Math.min(1, t)); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
}
