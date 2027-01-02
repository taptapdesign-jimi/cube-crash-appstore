package com.taptapdesign.stacktosix;

/** Native Flower and Cubero spline tracks evaluated from the board's visible clock. */
final class BoardWildMotion {
    private static final double[] EASE = {.42, 0, .58, 1};
    private static final double[] SPRING = {.18, .65, .35, 1};
    private static final double[] FLOWER_Y_TIMES = {0, .15, .43, .79, .87, .95, 1};
    private static final double[] FLOWER_Y = {0, 0, -10, 0, -2, 0, 0};
    private static final double[][] FLOWER_Y_EASES = {EASE, SPRING, {.45, 0, .8, .4}, SPRING, {.4, 0, .8, .6}, EASE};
    private static final double[] FLOWER_SCALE_TIMES = {0, .15, .25, .39, .72, .8, .89, 1};
    private static final double[] FLOWER_X_SCALE = {1, 1.08, .95, 1, 1, 1.065, .985, 1};
    private static final double[] FLOWER_Y_SCALE = {1, .87, 1.07, 1, 1, .91, 1.025, 1};
    private static final double[][] FLOWER_SCALE_EASES = {EASE, SPRING, EASE, EASE, EASE, SPRING, EASE};
    private static final double[] FLOWER_ROTATION_TIMES = {0, .15, .43, .69, .95, 1};
    private static final double[] FLOWER_ROTATION = {0, -4, -20, 20, 0, 0};
    private static final double[][] FLOWER_ROTATION_EASES = {EASE, SPRING, EASE, {.25, .1, .5, 1}, EASE};
    private static final double[] CUBERO_Y_TIMES = {0, .12, .4, .52, .82, .9, 1};
    private static final double[] CUBERO_Y = {0, 7, -55, -65, 0, 8, 0};
    private static final double[][] CUBERO_Y_EASES = {{.4,0,.6,1},{.16,.65,.3,1},{.3,0,.7,1},
            {.65,0,.9,.6},{.2,0,.4,1},{.2,0,.4,1}};
    private static final double[] CUBERO_SCALE_TIMES = {0, .12, .25, .52, .8, .9, 1};
    private static final double[] CUBERO_X_SCALE = {1, 1.04, .98, 1, .99, 1.05, 1};
    private static final double[] CUBERO_Y_SCALE = {1, .96, 1.025, 1, 1.02, .95, 1};
    private static final double[][] CUBERO_SCALE_EASES = {{.4,0,.6,1},{.2,0,.4,1},{.3,0,.7,1},
            {.4,0,.7,1},{.2,0,.4,1},{.15,0,.4,1}};

    private static final double[] FISH_TIMES = {0, .14, .3, .45, .6, .74, .88, 1};
    private static final double[] FISH_X = {0, 5, 8, 3, -5, -8, -4, 0};
    private static final double[] FISH_Y = {0, -8, -3, 6, -5, -9, 4, 0};
    private static final double[] FISH_ROTATION = {0, -6, 4, 7, -3, -7, 4, 0};
    private static final double[] FISH_SCALE_X = {1, 1.005, 1.045, 1.085, 1.067, 1.02, 1.03, 1};
    private static final double[] FISH_SCALE_Y = {1, 1.03, 1.028, 1.056, 1.088, 1.065, .991, 1};
    private static final double[] FISH_EASE = {.35, 0, .35, 1};
    private static final double[][] FISH_EASES = {FISH_EASE, FISH_EASE, FISH_EASE, FISH_EASE, FISH_EASE, FISH_EASE, FISH_EASE};

    static BoardWildArtwork.Pose fish(double time) {
        double phase = time % 1.125 / 1.125;
        return new BoardWildArtwork.Pose(
                track(phase, FISH_TIMES, FISH_X, FISH_EASES, 48) * 128 / 224,
                track(phase, FISH_TIMES, FISH_Y, FISH_EASES, 48) * 128 / 224,
                track(phase, FISH_TIMES, FISH_ROTATION, FISH_EASES, 48),
                track(phase, FISH_TIMES, FISH_SCALE_X, FISH_EASES, 48),
                track(phase, FISH_TIMES, FISH_SCALE_Y, FISH_EASES, 48));
    }

    private static final double KANTA_CYCLE = 4.79;
    private static final double[] KANTA_KEYS = {0, 1.2, 2.4, 2.5, 2.7, 2.83, 2.97, 3.19};
    private static final float[][] KANTA_SQUASH = {
            {1, 1}, {.992f, 1.012f}, {1, 1}, {1.0175f, .9825f},
            {1.05f, .9775f}, {.985f, 1.035f}, {.9925f, 1.0125f}, {1, 1}
    };
    private static final float[][] KANTA_STRETCH = {
            {1, 1}, {.992f, 1.012f}, {1, 1}, {1.0175f, .9825f},
            {.98f, 1.0525f}, {1.0375f, .97f}, {.9925f, 1.0125f}, {1, 1}
    };

    /** Native Kanta's bottom-pivot breath and accent on the existing board clock. */
    static void kanta(double time, int seed, float[] scales) {
        long cycle = (long) (time / KANTA_CYCLE);
        double age = time - cycle * KANTA_CYCLE;
        if (age >= KANTA_KEYS[KANTA_KEYS.length - 1]) {
            scales[0] = scales[1] = 1;
            return;
        }
        int key = 0;
        while (age > KANTA_KEYS[key + 1]) key++;
        double phase = (age - KANTA_KEYS[key]) / (KANTA_KEYS[key + 1] - KANTA_KEYS[key]);
        float t = (float) phase;
        float eased = switch (key) {
            case 0, 1 -> (float) ((1 - Math.cos(Math.PI * phase)) / 2);
            case 2, 4 -> t * t;
            case 3 -> ForestDragMotion.backOut(t, 2.5f);
            case 5 -> 1 - (1 - t) * (1 - t);
            default -> ForestDragMotion.backOut(t, 1.7f);
        };
        float[][] poses = ((seed + cycle) & 1) == 0 ? KANTA_SQUASH : KANTA_STRETCH;
        scales[0] = ForestDragMotion.mix(poses[key][0], poses[key + 1][0], eased);
        scales[1] = ForestDragMotion.mix(poses[key][1], poses[key + 1][1], eased);
    }

    private BoardWildMotion() {}

    static BoardWildArtwork.Pose flower(double time) {
        double phase = time % 1.6 / 1.6;
        return new BoardWildArtwork.Pose(0, track(phase, FLOWER_Y_TIMES, FLOWER_Y, FLOWER_Y_EASES, 18),
                track(phase, FLOWER_ROTATION_TIMES, FLOWER_ROTATION, FLOWER_ROTATION_EASES, 18),
                track(phase, FLOWER_SCALE_TIMES, FLOWER_X_SCALE, FLOWER_SCALE_EASES, 18),
                track(phase, FLOWER_SCALE_TIMES, FLOWER_Y_SCALE, FLOWER_SCALE_EASES, 18));
    }

    static BoardWildArtwork.Pose cubero(double time) {
        double cycle = 1.5 / 1.3;
        double phase = time % cycle / cycle;
        return new BoardWildArtwork.Pose(0,
                64 + track(phase, CUBERO_Y_TIMES, CUBERO_Y, CUBERO_Y_EASES, 30) * (128f/360.5f), 0,
                track(phase, CUBERO_SCALE_TIMES, CUBERO_X_SCALE, CUBERO_SCALE_EASES, 30) * 1.3248f,
                track(phase, CUBERO_SCALE_TIMES, CUBERO_Y_SCALE, CUBERO_SCALE_EASES, 30) * 1.3248f);
    }

    private static float track(double phase, double[] times, double[] values, double[][] splines, int passes) {
        int key = 0;
        while (key < times.length - 2 && phase > times[key + 1]) key++;
        double progress = (phase - times[key]) / (times[key + 1] - times[key]);
        double[] spline = splines[key];
        double low = 0, high = 1;
        for (int i = 0; i < passes; i++) {
            double mid = (low + high) / 2;
            if (cubic(mid, spline[0], spline[2]) < progress) low = mid;
            else high = mid;
        }
        double t = cubic((low + high) / 2, spline[1], spline[3]);
        return (float) (values[key] + (values[key + 1] - values[key]) * t);
    }

    private static double cubic(double t, double first, double second) {
        double inverse = 1 - t;
        return 3 * inverse * inverse * t * first + 3 * inverse * t * t * second + t * t * t;
    }
}
