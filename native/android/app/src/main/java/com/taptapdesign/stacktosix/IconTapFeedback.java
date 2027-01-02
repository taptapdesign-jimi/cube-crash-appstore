package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;

/** Finite iOS artwork contact, independent of the hit target and route transforms. */
final class IconTapFeedback {
    private final View artwork;
    private ValueAnimator clock;
    private float phase = 1;
    private boolean pressStarted;

    IconTapFeedback(View artwork) {
        this.artwork = artwork;
        artwork.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                pressStarted = false;
                stop();
            }
        });
    }

    void bind(View target, boolean touchDown, Runnable action) {
        if (touchDown) target.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN -> {
                    pressStarted = view.isEnabled();
                    if (pressStarted) play();
                }
                case MotionEvent.ACTION_CANCEL -> pressStarted = false;
                case MotionEvent.ACTION_UP -> {
                    if (event.getX() < 0 || event.getY() < 0
                            || event.getX() >= view.getWidth() || event.getY() >= view.getHeight()) pressStarted = false;
                }
                default -> { }
            }
            return false;
        });
        target.setOnClickListener(view -> {
            if (!pressStarted) play();
            pressStarted = false;
            action.run();
        });
    }

    void play() {
        if (!ValueAnimator.areAnimatorsEnabled() || !artwork.isShown() || !artwork.hasWindowFocus()) return;
        stop();
        ValueAnimator next = ReleaseMotion.contactClock(progress -> {
            if (!artwork.isShown() || !artwork.hasWindowFocus()) {
                stop();
                return;
            }
            phase = progress;
            artwork.invalidate();
        });
        clock = next;
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animator) {
                if (clock == animator) {
                    clock = null;
                    phase = 1;
                    artwork.invalidate();
                }
            }
        });
        next.start();
    }

    private void stop() {
        ValueAnimator old = clock;
        clock = null;
        phase = 1;
        if (old != null) {
            old.cancel();
            artwork.invalidate();
        }
    }

    void paint(Canvas canvas, float x, float y) {
        ReleaseMotion.applyContact(canvas, phase, x, y, artwork.getResources().getDisplayMetrics().density);
    }

    static final class Image extends ImageView {
        final IconTapFeedback contact = new IconTapFeedback(this);

        Image(Context context) { super(context); }

        @Override protected void onDraw(Canvas canvas) {
            int saved = canvas.save();
            contact.paint(canvas, getWidth() / 2f, getHeight() / 2f);
            super.onDraw(canvas);
            canvas.restoreToCount(saved);
        }
    }
}
