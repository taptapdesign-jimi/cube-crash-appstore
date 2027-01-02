package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PointF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;

final class TutorialHudPointer extends View {
    private static final float[] COMBO_TIMES = {0, .25f, .5f, .75f, 1};
    private static final float[] COMBO_DIRECTIONS = {0, -1, 0, 1, 0};
    private static final float[] BAG_TIMES = {0, .32f, .46f, .65f, 1};
    private static final float[] BAG_DIRECTIONS = {0, 1, 1, 0, 0};
    private static final float[] BAG_SCALES = {1, 1, .9f, 1, 1};
    private final ForestBoardHud hud;
    private final Drawable hand;
    private final float density;
    private ValueAnimator clock;
    private boolean collection;
    private boolean requested;
    private boolean exiting;
    private float phase;
    private float entryScale = 1;
    private float exitScale = 1;
    private float opacity = 1;

    TutorialHudPointer(Context context, ForestBoardHud hud) {
        super(context);
        this.hud = hud;
        density = getResources().getDisplayMetrics().density;
        hand = context.getDrawable(R.drawable.tutorial_drag_hand).mutate();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(INVISIBLE);
    }

    void show(boolean visible, boolean collection) {
        if (requested == visible && (!visible || this.collection == collection)) return;
        requested = visible;
        if (visible) {
            this.collection = collection;
            stopClock();
            resetPose();
            setVisibility(VISIBLE);
            reconcile();
        } else if (canAnimate() && opacity > 0) {
            beginExit();
        } else {
            hide();
        }
        invalidate();
    }

    private boolean canAnimate() {
        return isAttachedToWindow() && isShown() && hasWindowFocus() && ValueAnimator.areAnimatorsEnabled();
    }

    private void reconcile() {
        if (!canAnimate()) {
            if (exiting) hide();
            else {
                stopClock();
                resetPose();
            }
            return;
        }
        if (!requested || clock != null) return;
        clock = ReleaseMotion.idleClock(1400, frame -> {
            long elapsed = frame.getCurrentPlayTime();
            phase = (elapsed % 1400) / 1400f;
            float t = Math.min(1, elapsed / 490f) - 1;
            entryScale = 1 + 2.8f * t * t * t + 1.8f * t * t;
            opacity = Math.min(1, elapsed / 80f);
            invalidate();
        });
        clock.start();
    }

    private void beginExit() {
        stopClock();
        exiting = true;
        float startOpacity = opacity;
        ValueAnimator exit = ValueAnimator.ofFloat(0, 1);
        clock = exit;
        exit.setDuration(200);
        exit.setInterpolator(new LinearInterpolator());
        exit.addUpdateListener(frame -> {
            float t = (float) frame.getAnimatedValue();
            exitScale = 1 - t * t * (2.7f * t - 1.7f);
            opacity = startOpacity * Math.min(1, (1 - t) / .6f);
            invalidate();
        });
        exit.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (clock == animation) hide();
            }
        });
        exit.start();
    }

    private void stopClock() {
        ValueAnimator previous = clock;
        clock = null;
        if (previous != null) previous.cancel();
    }

    private void resetPose() {
        exiting = false;
        phase = 0;
        entryScale = 1;
        exitScale = 1;
        opacity = 1;
    }

    private void hide() {
        stopClock();
        resetPose();
        setVisibility(INVISIBLE);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        reconcile();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        reconcile();
    }

    @Override protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (hud != null) reconcile();
    }

    @Override protected void onDetachedFromWindow() {
        stopClock();
        resetPose();
        if (!requested) setVisibility(INVISIBLE);
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        PointF target = hud.tutorialTarget(collection);
        if (target == null) return;
        float width = Math.min(getWidth() * .34f, 190 * density) * .7f;
        float height = width * hand.getIntrinsicHeight() / hand.getIntrinsicWidth();
        float[] times = collection ? BAG_TIMES : COMBO_TIMES;
        float direction = sample(times, collection ? BAG_DIRECTIONS : COMBO_DIRECTIONS);
        float excursion = direction * width * .05f;
        float x = target.x + (collection ? -width * .12f - 20 * density : width * .56f + 20 * density)
                + excursion;
        float y = target.y + height * .10f + (collection ? -excursion : excursion);
        int save = canvas.save();
        if (collection) {
            float scale = sample(times, BAG_SCALES);
            canvas.scale(scale, scale, x, y);
            canvas.scale(-1, 1, x - width * .22f, y);
        }
        canvas.scale(entryScale * exitScale, entryScale * exitScale,
                x - width * .22f, y + height * .28f);
        hand.setAlpha(Math.round(opacity * 255));
        hand.setBounds(Math.round(x - width * .72f), Math.round(y - height * .22f),
                Math.round(x + width * .28f), Math.round(y + height * .78f));
        hand.draw(canvas);
        canvas.restoreToCount(save);
    }

    private float sample(float[] times, float[] values) {
        int segment = 0;
        while (segment < times.length - 2 && phase > times[segment + 1]) segment++;
        float t = (phase - times[segment]) / (times[segment + 1] - times[segment]);
        float eased = t * t * (3 - 2 * t);
        return values[segment] + eased * (values[segment + 1] - values[segment]);
    }
}
