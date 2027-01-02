package com.taptapdesign.stacktosix;

import android.view.animation.PathInterpolator;

/** Source pose samples for the independent gameplay backdrop and Backpack impact. */
final class GameplayModalMotion {
    static final float BACKPACK_LANDING_MS = JourneyPaperMotion.DURATION_MS * .55f;
    static final int SHAKE_MS = 480;
    static final float BACKPACK_HUD_CLOSE_MS = JourneyPaperMotion.DURATION_MS * .60f;
    private static final PathInterpolator FADE = new PathInterpolator(.42f, 0, .58f, 1);
    private static final float[] TIMES = {0, .12f, .24f, .38f, .54f, 1};
    private static final float[] X = {0, 2.772f, -2.3562f, 1.5246f, -.693f, 0};
    private static final float[] Y = {0, -2.079f, 1.617f, -1.155f, .5544f, 0};

    private GameplayModalMotion() {}

    static float backdropEnter(float elapsed) { return FADE.getInterpolation(ForestDragMotion.unit(elapsed / 500)); }
    static float backdropExit(float elapsed) { return 1 - FADE.getInterpolation(ForestDragMotion.unit(elapsed / 200)); }
    static float shakeX(float phase) { return sample(phase, X); }
    static float shakeY(float phase) { return sample(phase, Y); }

    private static float sample(float phase, float[] values) {
        int i = 0;
        while (i < TIMES.length - 2 && phase >= TIMES[i + 1]) i++;
        return ForestDragMotion.mix(values[i], values[i + 1],
                ForestDragMotion.unit((phase - TIMES[i]) / (TIMES[i + 1] - TIMES[i])));
    }
}
