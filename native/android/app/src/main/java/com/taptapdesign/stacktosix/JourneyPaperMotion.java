package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.graphics.Matrix;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import static com.taptapdesign.stacktosix.JourneyStageCardMotion.clamp;

/** Shared paper motion from JimiNativeModalV10 for history and the Stage info below it. */
final class JourneyPaperMotion {
    static final int DURATION_MS = 650;
    static final float CLOSE_DURATION_MS = 380f / 1.6f / .6f;
    static final float CLOSE_DELAY_MS = DURATION_MS - CLOSE_DURATION_MS * .8f;
    static final int COMPLETE_MS = (int) Math.ceil(CLOSE_DELAY_MS + CLOSE_DURATION_MS);
    private static final float[] ENTER_TIMES = {0, .55f, .76f, 1};
    private static final float[] ENTER_Y = {88, -10, 4, 0};
    private static final float[] ENTER_SCALE = {.72f, 1.07f, .98f, 1};
    private static final float[] ENTER_TILT = {-2, .8f, -.35f, 0};
    private static final float[] CLOSE_TIMES = {0, .42f, .64f, .82f, 1};
    private static final float[] CLOSE_X = {0, 1.32f, .87f, 1.07f, 1};
    private static final float[] CLOSE_Y = {0, .86f, 1.16f, .96f, 1};
    private static final float[] CLOSE_SHIFT = {22, -6, 2, -1, 0};
    private static final PathInterpolator ENTER_EASE = new PathInterpolator(.22f, 1.18f, .36f, 1);
    private static final PathInterpolator FLIP_EASE = new PathInterpolator(.16f, 1, .3f, 1);
    private static final PathInterpolator EXIT_EASE = new PathInterpolator(.4f, 0, .2f, 1);
    private static final PathInterpolator FADE = new PathInterpolator(0, 0, .58f, 1);
    private static final Interpolator CLOSE_EASE = t -> {
        float u = 1 - t;
        return 1 - u * u * u;
    };

    record Pose(float scale, float y, float tilt, float planeY, float z, float pitch, float yaw, float planeScale) {}

    static final int IDLE_MS = 6800;
    private static final float[] IDLE_TIMES = {0, .18f, .38f, .58f, .76f, .84f, .89f, .94f, 1};
    private static final float[] IDLE_Y = {0, -3, 0, -3.75f, 0, -4, 1, -1, 0};
    private static final float[] IDLE_SCALE = {1, 1.003f, 1, 1.004f, 1, 1.015f, .995f, 1.006f, 1};
    private static final float[] IDLE_DEPTH = {0, 3, 0, 4, 0, 8, 0, 3, 0};

    static float idleY(float phase) { return sample(phase, IDLE_TIMES, IDLE_Y, t -> t); }

    static float idleScale(float phase) {
        float scale = sample(phase, IDLE_TIMES, IDLE_SCALE, t -> t);
        return scale / (1 - sample(phase, IDLE_TIMES, IDLE_DEPTH, t -> t) / 920);
    }

    static float settledBounce(long elapsed, long duration) {
        float onset = clamp((float) elapsed / duration) * 570;
        if (onset < 180) return ForestDragMotion.mix(1, 1.0325f, backOut(onset / 180, 1.55f));
        if (onset < 315) {
            float rest = 1 - (onset - 180) / 135;
            return ForestDragMotion.mix(1.0325f, .9875f, 1 - rest * rest * rest);
        }
        return ForestDragMotion.mix(.9875f, 1, backOut((onset - 315) / 255, 1.35f));
    }

    private static float backOut(float phase, float strength) {
        float t = phase - 1;
        return 1 + t * t * ((strength + 1) * t + strength);
    }

    /** Owned by the modal from settle until drag, replacement, exit or detachment. */
    static final class Idle {
        private ValueAnimator clock;

        void start(View paper, int duration, float travel, boolean rigid, boolean bounce) {
            start(paper, duration, travel, rigid, bounce, null);
        }

        void start(View paper, int duration, float travel, boolean rigid, boolean bounce,
                   java.util.function.LongConsumer onFrame) {
            if (clock != null || !paper.isAttachedToWindow() || !ValueAnimator.areAnimatorsEnabled()) return;
            float baseY = paper.getTranslationY();
            float baseScaleX = paper.getScaleX(), baseScaleY = paper.getScaleY();
            clock = ReleaseMotion.idleClock(duration, animation -> {
                long elapsed = animation.getCurrentPlayTime();
                float phase = (elapsed % duration) / (float) duration;
                float scale = rigid ? 1 : idleScale(phase);
                if (bounce) scale += settledBounce(elapsed, 970) - 1;
                paper.setTranslationY(baseY + idleY(phase) * travel);
                paper.setScaleX(baseScaleX * scale);
                paper.setScaleY(baseScaleY * scale);
                if (onFrame != null) onFrame.accept(elapsed);
            });
            clock.start();
            setForeground(paper.hasWindowFocus());
        }

        void setForeground(boolean focused) {
            if (clock == null) return;
            if (focused && clock.isPaused()) clock.resume();
            else if (!focused) clock.pause();
        }

        void stop() {
            if (clock == null) return;
            clock.cancel();
            clock = null;
        }
    }

    private JourneyPaperMotion() {}

    static Pose enter(float t) {
        float remaining = 1 - FLIP_EASE.getInterpolation(t);
        return new Pose(sample(t, ENTER_TIMES, ENTER_SCALE, ENTER_EASE),
                sample(t, ENTER_TIMES, ENTER_Y, ENTER_EASE), sample(t, ENTER_TIMES, ENTER_TILT, ENTER_EASE),
                88 * remaining, -180 * remaining, 17 * remaining, -88 * remaining, 1 - .28f * remaining);
    }

    static Pose exit(float t) {
        if (t <= .18f) {
            float p = EXIT_EASE.getInterpolation(t / .18f);
            return new Pose(1 + .012f * p, -p, -.25f * p, -.5f * p, 12 * p, 1.25f * p, -7 * p, 1 + .008f * p);
        }
        float p = EXIT_EASE.getInterpolation((t - .18f) / .82f);
        return new Pose(1.012f * (1 - p), -1 + 25 * p, -.25f + 2.25f * p,
                -.5f + 20.5f * p, 12 - 200 * p, 1.25f - 16.25f * p, -7 + 119 * p, 1.008f * (1 - p));
    }

    static void paintClose(View close, float elapsed, float unit) {
        float t = clamp(elapsed / CLOSE_DURATION_MS);
        close.setAlpha(FADE.getInterpolation(clamp(elapsed / (200 / 1.6f / .6f))));
        close.setScaleX(sample(t, CLOSE_TIMES, CLOSE_X, CLOSE_EASE));
        close.setScaleY(sample(t, CLOSE_TIMES, CLOSE_Y, CLOSE_EASE));
        close.setTranslationY(unit * sample(t, CLOSE_TIMES, CLOSE_SHIFT, CLOSE_EASE));
    }

    private static float sample(float time, float[] phases, float[] values, Interpolator ease) {
        int i = 0;
        while (i < phases.length - 2 && time >= phases[i + 1]) i++;
        float p = ease.getInterpolation(clamp((time - phases[i]) / (phases[i + 1] - phases[i])));
        return values[i] + (values[i + 1] - values[i]) * p;
    }

    static final class Plane {
        private final Matrix transform = new Matrix();
        private final float[] flat = new float[8], projected = new float[8];
        private boolean visible = true;

        void pose(Pose pose, float width, float height, float unit, float camera, float anchorY) {
            if (width <= 0 || height <= 0) return;
            double rx = Math.toRadians(pose.pitch()), ry = Math.toRadians(pose.yaw());
            double cosX = Math.cos(rx), cosY = Math.cos(ry), sinX = Math.sin(rx), sinY = Math.sin(ry);
            visible = cosX * cosY > .001 && pose.planeScale() > .001;
            if (!visible) return;
            float cx = width / 2, cy = height * anchorY;
            for (int i = 0; i < 4; i++) {
                int j = i * 2;
                flat[j] = (i == 1 || i == 2) ? width : 0;
                flat[j + 1] = i >= 2 ? height : 0;
                float x = (flat[j] - cx) * pose.planeScale(), y = (flat[j + 1] - cy) * pose.planeScale();
                double depth = pose.z() * unit + y * sinX - x * sinY * cosX;
                double f = camera / (camera - depth);
                projected[j] = (float) (cx + x * cosY * f);
                projected[j + 1] = (float) (cy + (pose.planeY() * unit + y * cosX + x * sinY * sinX) * f);
            }
            visible = transform.setPolyToPoly(flat, 0, projected, 0, 4);
        }

        Matrix transform() { return transform; }
        boolean visible() { return visible; }
    }
}
