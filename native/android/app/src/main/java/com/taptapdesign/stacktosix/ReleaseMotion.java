package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;

final class ReleaseMotion {
    private ReleaseMotion() {}

    private static final android.view.animation.PathInterpolator IDLE_EASE =
            new android.view.animation.PathInterpolator(.42f, 0, .58f, 1);
    private static final float[] BOUNCE_X = {1, 1.16f, .88f, 1.08f, .97f, 1};
    private static final float[] BOUNCE_Y = {1, .82f, 1.14f, .92f, 1.03f, 1};
    private static final float[] BOUNCE_OFFSET = {0, 3, -7, 1, -2, 0};
    private static final float[] ARCADE_CONTACT_LEAN = {0, -3, 3, -1.5f, .6f, 0};
    private static final float[] BOUNCE_PHASES = {0, .10f/.58f, .22f/.58f, .34f/.58f, .46f/.58f, 1};

    static android.animation.ValueAnimator idleClock(long duration,
            java.util.function.Consumer<android.animation.ValueAnimator> paint) {
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofFloat(0, 1);
        animator.setDuration(duration);
        animator.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(paint::accept);
        return animator;
    }

    static float idlePeak(float phase, float peak) {
        return IDLE_EASE.getInterpolation(phase <= peak ? phase / peak : (1 - phase) / (1 - peak));
    }

    static float idleSample(float phase, float[] times, float[] values) {
        int segment = 0;
        while (segment < times.length - 2 && phase >= times[segment + 1]) segment++;
        float progress = (phase - times[segment]) / (times[segment + 1] - times[segment]);
        float eased = IDLE_EASE.getInterpolation(Math.max(0, Math.min(1, progress)));
        return values[segment] + (values[segment + 1] - values[segment]) * eased;
    }

    static Animator idlePose(View view, long duration, float peak, float x, float y,
                             float rotation, float grow, float baseY, float baseRotation, float mirror) {
        return idleClock(duration, clock -> {
            float t = idlePeak((float) clock.getAnimatedValue(), peak);
            view.setTranslationX(x * t);
            view.setTranslationY(baseY + y * t);
            view.setRotation(baseRotation + rotation * t);
            view.setScaleX(mirror * (1 + grow * t));
            view.setScaleY(1 + grow * t);
        });
    }

    static android.animation.ValueAnimator ctaIdle(View view, long duration, float peak, float x, float y,
                            float rotation, float grow, float density) {
        return idleClock(duration, clock -> {
            float t = idlePeak((float) clock.getAnimatedValue(), peak);
            long elapsed = clock.getCurrentPlayTime();
            float bounce = elapsed < 5000 ? 1 : Math.min(1, (elapsed % 5000) / 400f);
            float sx = 1 + (idleSample(bounce, BOUNCE_PHASES, BOUNCE_X) - 1) * .5f;
            float sy = 1 + (idleSample(bounce, BOUNCE_PHASES, BOUNCE_Y) - 1) * .5f;
            view.setTranslationX(x * t);
            view.setTranslationY(y * t + idleSample(bounce, BOUNCE_PHASES, BOUNCE_OFFSET) * density * .5f);
            view.setRotation(rotation * t);
            view.setScaleX((1 + grow * t) * sx);
            view.setScaleY((1 + grow * t) * sy);
        });
    }

    static void applyContact(android.graphics.Canvas canvas, float phase, float x, float y, float density) {
        if (phase >= 1) return;
        canvas.translate(0, contactOffset(phase) * density);
        canvas.scale(contactScaleX(phase, 1), contactScaleY(phase, 1), x, y);
    }

    static float contactOffset(float phase) {
        return idleSample(phase, BOUNCE_PHASES, BOUNCE_OFFSET);
    }

    static float contactScaleX(float phase, float strength) {
        return 1 + (idleSample(phase, BOUNCE_PHASES, BOUNCE_X) - 1) * strength;
    }

    static float contactScaleY(float phase, float strength) {
        return 1 + (idleSample(phase, BOUNCE_PHASES, BOUNCE_Y) - 1) * strength;
    }

    static float arcadeIslandLean(float phase) {
        return idleSample(phase, BOUNCE_PHASES, ARCADE_CONTACT_LEAN);
    }

    static float contactStartBlend(float phase) {
        return 1 - IDLE_EASE.getInterpolation(Math.min(1, phase / BOUNCE_PHASES[1]));
    }

    static android.animation.ValueAnimator contactClock(java.util.function.Consumer<Float> paint) {
        android.animation.ValueAnimator animation = android.animation.ValueAnimator.ofFloat(0, 1);
        animation.setDuration(400);
        animation.setInterpolator(new LinearInterpolator());
        animation.addUpdateListener(clock -> paint.accept((float) clock.getAnimatedValue()));
        return animation;
    }

    static void filter(android.graphics.drawable.Drawable drawable) {
        if (drawable instanceof android.graphics.drawable.BitmapDrawable bitmap) {
            bitmap.setFilterBitmap(true);
            bitmap.setAntiAlias(true);
        }
    }

    static float selectionScale(float elapsed) {
        if (elapsed < 240 || elapsed >= 810) return 1;
        if (elapsed < 420) {
            return 1 + .065f * SELECTION_RISE.getInterpolation((elapsed - 240) / 180);
        }
        if (elapsed < 555) {
            float remaining = 1 - (elapsed - 420) / 135;
            return .975f + .09f * remaining * remaining * remaining;
        }
        return .975f + .025f * SELECTION_SETTLE.getInterpolation((elapsed - 555) / 255);
    }

    private static final OvershootInterpolator SELECTION_RISE = new OvershootInterpolator(1.55f);
    private static final OvershootInterpolator SELECTION_SETTLE = new OvershootInterpolator(1.35f);

    static Animator homeLogoPiece(View view, boolean enter, float mirror) {
        if (enter) {
            view.setScaleX(0);
            view.setScaleY(0);
        }
        ObjectAnimator motion = ObjectAnimator.ofPropertyValuesHolder(view,
                PropertyValuesHolder.ofFloat(View.SCALE_X, view.getScaleX(), enter ? mirror : 0),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, view.getScaleY(), enter ? 1 : 0));
        motion.setDuration(enter ? 650 : 460);
        motion.setStartDelay(enter ? 45 : 210);
        motion.setInterpolator(enter ? new android.view.animation.PathInterpolator(.175f, .885f, .32f, 1.275f)
                : new android.view.animation.PathInterpolator(.60f, -.28f, .735f, .045f));
        return motion;
    }

    static Animator homeCloudCascade(View view, boolean enter, int index, float opacity) {
        long delay = 100 + 14L * index;
        if (!enter) {
            Animator exit = islandExit(view, true, delay);
            return exit;
        }
        view.setAlpha(opacity);
        view.setScaleX(0);
        view.setScaleY(0);
        ObjectAnimator motion = ObjectAnimator.ofPropertyValuesHolder(view,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0, 1),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0, 1));
        motion.setDuration(650);
        motion.setStartDelay(delay + 45);
        motion.setInterpolator(new android.view.animation.PathInterpolator(.175f, .885f, .32f, 1.275f));
        return motion;
    }

    static Animator cloudCascade(View view, boolean enter, int index, float opacity, long delay) {
        float distance = (enter ? 30 : 28) * view.getResources().getDisplayMetrics().density;
        float startX = view.getTranslationX();
        float startY = view.getTranslationY();
        float startScale = view.getScaleX();
        float startAlpha = view.getAlpha();
        android.animation.ValueAnimator clock = android.animation.ValueAnimator.ofFloat(0, 1);
        clock.setDuration(enter ? 560 : 480);
        clock.setStartDelay(delay + 100 + 14L * index);
        clock.setInterpolator(new LinearInterpolator());
        android.animation.ValueAnimator.AnimatorUpdateListener pose = frame -> {
            float t = (float) frame.getAnimatedValue();
            float hidden = cloudHidden(t, enter);
            float scale = enter ? 1 - .35f * hidden : startScale + (.65f - startScale) * hidden;
            view.setScaleX(scale);
            view.setScaleY(scale);
            view.setTranslationX(enter ? 0 : startX * (1 - hidden));
            view.setTranslationY(enter ? distance * hidden : startY + (distance - startY) * hidden);
            view.setAlpha((enter ? opacity : startAlpha) * Math.max(0, Math.min(1, 1 - hidden)));
        };
        if (enter) {
            view.setScaleX(.65f);
            view.setScaleY(.65f);
            view.setTranslationY(distance);
            view.setAlpha(0);
        }
        clock.addUpdateListener(pose);
        return clock;
    }

    static float cloudHidden(float t, boolean enter) {
        float progress = enter ? 1 - t : t;
        float tension = enter ? 1.8f : 1.25f;
        return progress * progress * ((tension + 1) * progress - tension);
    }

    static Animator fade(View view, boolean enter, long duration, long delay) {
        if (enter) {
            view.setAlpha(0);
        }
        ObjectAnimator motion = ObjectAnimator.ofFloat(view, View.ALPHA, view.getAlpha(), enter ? 1 : 0);
        motion.setDuration(duration);
        motion.setStartDelay(delay);
        motion.setInterpolator(new LinearInterpolator());
        return motion;
    }

    static Animator offset(View view, float from, float to, long duration, long delay) {
        ObjectAnimator motion = ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, from, to);
        motion.setDuration(duration);
        motion.setStartDelay(delay);
        return motion;
    }

    static long remainingHeaderHandoff(java.util.List<Animator> departure) {
        long duration = 0;
        for (Animator track : departure) duration = Math.max(duration, track.getTotalDuration());
        return Math.max(0, 671 - duration);
    }

    static Animator headerCaption(View view, boolean enter, long delay) {
        float rise = 30 * view.getResources().getDisplayMetrics().density;
        return spring(view, enter, 0.65f, rise, 359, delay, 1.8f);
    }

    static Animator spring(View view, boolean enter, float hiddenScale, float offset,
                           long duration, long delay, float tension) {
        return spring(view, enter, hiddenScale, offset, duration, delay, tension, 1);
    }

    static Animator spring(View view, boolean enter, float hiddenScale, float offset,
                           long duration, long delay, float tension, float opacity) {
        if (enter) {
            view.setScaleX(hiddenScale);
            view.setScaleY(hiddenScale);
            view.setTranslationY(offset);
            view.setAlpha(0);
        }
        float scale = enter ? 1 : hiddenScale;
        ObjectAnimator motion = ObjectAnimator.ofPropertyValuesHolder(view,
                PropertyValuesHolder.ofFloat(View.SCALE_X, view.getScaleX(), scale),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, view.getScaleY(), scale),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, view.getTranslationY(), enter ? 0 : offset),
                PropertyValuesHolder.ofFloat(View.ALPHA, view.getAlpha(), enter ? opacity : 0));
        motion.setDuration(duration);
        motion.setStartDelay(delay);
        motion.setInterpolator(enter ? new OvershootInterpolator(tension)
                : input -> 1 - new OvershootInterpolator(tension).getInterpolation(1 - input));
        return motion;
    }

    static Animator islandExit(View island, boolean selected, long delay) {
        return islandExit(island, selected, delay, false);
    }

    static Animator islandExit(View island, boolean selected, long delay, boolean hub) {
        ObjectAnimator anticipation = ObjectAnimator.ofPropertyValuesHolder(island,
                PropertyValuesHolder.ofFloat(View.SCALE_X, island.getScaleX(), selected ? 1.18f : 1.144f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, island.getScaleY(), selected ? 1.15f : 1.12f));
        anticipation.setDuration(180);
        anticipation.setInterpolator(input -> hub ? input * input * input : input * input);
        ObjectAnimator collapse = ObjectAnimator.ofPropertyValuesHolder(island,
                PropertyValuesHolder.ofFloat(View.SCALE_X, selected ? 1.18f : 1.144f, 0),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, selected ? 1.15f : 1.12f, 0));
        collapse.setDuration(336);
        OvershootInterpolator curve = new OvershootInterpolator(1.7f);
        collapse.setInterpolator(input -> 1 - curve.getInterpolation(1 - input));
        AnimatorSet motion = new AnimatorSet();
        motion.playSequentially(anticipation, collapse);
        motion.setStartDelay(delay);
        return motion;
    }
}
