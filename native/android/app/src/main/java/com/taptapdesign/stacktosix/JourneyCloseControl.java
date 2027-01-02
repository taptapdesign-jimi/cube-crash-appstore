package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.widget.FrameLayout;

/** One finite iPhone artwork contact on a stable button hit area. */
final class JourneyCloseControl extends FrameLayout {
    final FrameLayout artwork;
    private Runnable repaint = () -> {};
    private ValueAnimator contact;
    private boolean pressedOnce;

    JourneyCloseControl(Context context, int description, Runnable accepted) {
        super(context);
        artwork = new FrameLayout(context);
        addView(artwork, new LayoutParams(-1, -1));
        artwork.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setContentDescription(getResources().getText(description));
        setFocusable(true);
        setSoundEffectsEnabled(false);
        setOnClickListener(v -> accepted.run());
    }

    void onPoseChanged(Runnable repaint) { this.repaint = repaint; }

    @Override public CharSequence getAccessibilityClassName() { return android.widget.Button.class.getName(); }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && isEnabled()) {
            pressedOnce = true;
            bounce();
        }
        boolean delivered = super.onTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP
                && (event.getX() < 0 || event.getY() < 0 || event.getX() > getWidth() || event.getY() > getHeight())) {
            pressedOnce = false;
        }
        return delivered;
    }

    void accepted() {
        if (!pressedOnce) bounce();
        pressedOnce = false;
    }

    private void bounce() {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        float startX = artwork.getScaleX(), startY = artwork.getScaleY(), startShift = artwork.getTranslationY();
        if (contact != null) contact.cancel();
        contact = ReleaseMotion.contactClock(phase -> {
            float inherited = ReleaseMotion.contactStartBlend(phase);
            float density = getResources().getDisplayMetrics().density;
            artwork.setScaleX(ReleaseMotion.contactScaleX(phase, 1) + inherited * (startX - 1));
            artwork.setScaleY(ReleaseMotion.contactScaleY(phase, 1) + inherited * (startY - 1));
            artwork.setTranslationY(ReleaseMotion.contactOffset(phase) * density + inherited * startShift);
            repaint.run();
        });
        contact.start();
    }

    void suspendFeedback() {
        if (contact != null && contact.isStarted()) contact.pause();
    }

    void resumeFeedback() {
        if (contact != null && contact.isPaused()) contact.resume();
    }

    @Override protected void onDetachedFromWindow() {
        if (contact != null) {
            contact.cancel();
            contact = null;
        }
        super.onDetachedFromWindow();
    }
}
