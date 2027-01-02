package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;

/** The iOS modal touch-down bounce, inside the existing press and route poses. */
class ModalCtaButton extends Button {
    private final float density;
    private float pressScale = 1, pressY, cartoonPhase = 1;
    private boolean trackingTouch, pressedPose, releasedTouch;
    private ValueAnimator pressClock, cartoonClock;

    ModalCtaButton(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                trackingTouch = isEnabled() && ValueAnimator.areAnimatorsEnabled();
                releasedTouch = false;
                if (trackingTouch) {
                    cartoon();
                    press(true);
                }
            }
            case MotionEvent.ACTION_MOVE -> {
                if (trackingTouch) {
                    float x = event.getX(), y = event.getY();
                    press(x >= 0 && x < getWidth() && y >= 0 && y < getHeight());
                }
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                releasedTouch = trackingTouch && event.getActionMasked() == MotionEvent.ACTION_UP;
                trackingTouch = false;
                press(false);
            }
        }
        return super.onTouchEvent(event);
    }

    void accepted() {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        if (!releasedTouch && !trackingTouch) cartoon();
        releasedTouch = false;
        press(false);
        if (pressScale > .95f) {
            pressScale = .92f;
            pressY = 2 * density;
            animatePress(false);
        }
    }

    /** Arcade's accepted collapse owns the .84 press pose while the outer bounce continues. */
    void acceptedIntoCollapse() {
        if (ValueAnimator.areAnimatorsEnabled() && !releasedTouch && !trackingTouch) cartoon();
        releasedTouch = trackingTouch = pressedPose = false;
        resetPress();
    }

    private void press(boolean pressed) {
        if (pressedPose == pressed) return;
        pressedPose = pressed;
        if (ValueAnimator.areAnimatorsEnabled()) animatePress(pressed);
        else resetPress();
    }

    private void animatePress(boolean pressed) {
        if (pressClock != null) pressClock.cancel();
        float fromScale = pressScale, fromY = pressY;
        float toScale = pressed ? .84f : 1, toY = pressed ? 4 * density : 0;
        ValueAnimator next = ValueAnimator.ofFloat(0, 1);
        pressClock = next;
        next.setDuration(pressed ? 120 : 260);
        next.setInterpolator(pressed ? p -> 1 - (1 - p) * (1 - p) : new OvershootInterpolator(2.1f));
        next.addUpdateListener(frame -> {
            float t = (float) frame.getAnimatedValue();
            pressScale = fromScale + (toScale - fromScale) * t;
            pressY = fromY + (toY - fromY) * t;
            invalidate();
        });
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (pressClock == animation) pressClock = null;
            }
        });
        next.start();
    }

    private void cartoon() {
        if (cartoonClock != null) cartoonClock.cancel();
        cartoonClock = ReleaseMotion.contactClock(phase -> {
            cartoonPhase = phase;
            invalidate();
        });
        cartoonClock.start();
    }

    @Override public void draw(Canvas canvas) {
        int saved = canvas.save();
        float x = getWidth() / 2f, y = getHeight() / 2f;
        ReleaseMotion.applyContact(canvas, cartoonPhase, x, y, density);
        canvas.translate(0, pressY);
        canvas.scale(pressScale, pressScale, x, y);
        super.draw(canvas);
        canvas.restoreToCount(saved);
    }

    private void resetPress() {
        if (pressClock != null) pressClock.cancel();
        pressClock = null;
        pressScale = 1;
        pressY = 0;
        invalidate();
    }

    void resetContact() {
        trackingTouch = pressedPose = releasedTouch = false;
        resetPress();
        if (cartoonClock != null) cartoonClock.cancel();
        cartoonClock = null;
        cartoonPhase = 1;
        invalidate();
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (!visible) resetContact();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) resetContact();
    }

    @Override protected void onDetachedFromWindow() {
        resetContact();
        super.onDetachedFromWindow();
    }
}
