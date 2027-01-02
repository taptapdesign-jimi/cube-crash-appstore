package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** The shared iOS alert pose, painted inside the route or collection transform. */
final class BackpackAlertView extends ImageView {
    private static final long CYCLE_MS = 2400;
    private static final float[] TIMES = {0, .10f, .22f, .34f, .46f, .58f, 1};
    private static final float[] SCALE_X = {1, 1.16f, .88f, 1.08f, .97f, 1, 1};
    private static final float[] SCALE_Y = {1, .82f, 1.14f, .92f, 1.03f, 1, 1};
    private static final float[] OFFSET = {0, 3, -7, 1, -2, 0, 0};
    private static final float[] ANGLE_WEIGHT = {0, .35f, 1, .55f, .2f, 0, 0};
    private static final PathInterpolator EASE = new PathInterpolator(.42f, 0, .58f, 1);

    private final boolean right;
    private final float rotationOffset, bounceScale, density;
    private final boolean gameplay;
    private boolean active;
    private boolean unread;
    private ValueAnimator clock;
    private boolean dismissing;
    private float dismissalScale = 1;
    private long cycle = -1;
    private float phase, cycleAngle;

    BackpackAlertView(Context context, int resource, boolean right, float rotationOffset, float bounceScale) {
        super(context);
        this.right = right;
        this.rotationOffset = rotationOffset;
        this.bounceScale = bounceScale;
        gameplay = bounceScale == .4f;
        density = getResources().getDisplayMetrics().density;
        setImageResource(resource);
        ReleaseMotion.filter(getDrawable());
        setScaleType(ScaleType.FIT_CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(INVISIBLE);
    }

    FrameLayout.LayoutParams cellPosition(int side) {
        float authoredScale = side / 153f;
        int size = Math.round(63.8f * authoredScale);
        int inset = Math.round(14 * authoredScale - size / 2f);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size,
                Gravity.TOP | (right ? Gravity.RIGHT : Gravity.LEFT));
        params.topMargin = inset;
        if (right) params.rightMargin = inset;
        else params.leftMargin = inset;
        return params;
    }

    boolean isUnread() { return unread; }

    void setUnread(boolean value) {
        if (unread == value) return;
        unread = value;
        if (dismissing) stopMotion();
        setVisibility(value ? VISIBLE : INVISIBLE);
        reconcile();
    }

    void dismissFromHud() {
        if (!unread || !active || !isShown() || !hasWindowFocus() || !ValueAnimator.areAnimatorsEnabled()) {
            setUnread(false);
            return;
        }
        unread = false;
        if (clock != null) clock.cancel();
        dismissing = true;
        ValueAnimator exit = ValueAnimator.ofFloat(0, 1);
        clock = exit;
        exit.setInterpolator(new LinearInterpolator());
        exit.setDuration(160);
        exit.addUpdateListener(frame -> {
            float t = (float) frame.getAnimatedValue();
            dismissalScale = 1 - t * t * (2.7f * t - 1.7f);
            setAlpha(1 - t * t * (3 - 2 * t));
            invalidate();
        });
        exit.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (clock == animation) stopMotion();
            }
        });
        exit.start();
    }

    void setMotionActive(boolean active) {
        this.active = active;
        reconcile();
    }

    private void reconcile() {
        if (dismissing && isAttachedToWindow() && isShown()
                && hasWindowFocus() && ValueAnimator.areAnimatorsEnabled()) return;
        if (!unread || !active || !isAttachedToWindow() || !isShown()
                || !hasWindowFocus() || !ValueAnimator.areAnimatorsEnabled()) {
            stopMotion();
            return;
        }
        if (clock != null) return;
        clock = ReleaseMotion.idleClock(CYCLE_MS, frame -> {
            long elapsed = frame.getCurrentPlayTime();
            long nextCycle = elapsed / CYCLE_MS;
            if (cycle != nextCycle) {
                cycle = nextCycle;
                cycleAngle = (float) java.util.concurrent.ThreadLocalRandom.current().nextDouble(5, 10);
            }
            phase = (elapsed % CYCLE_MS) / (float) CYCLE_MS;
            invalidate();
        });
        clock.start();
    }

    private void stopMotion() {
        if (clock == null) return;
        ValueAnimator stopped = clock;
        clock = null;
        stopped.cancel();
        if (dismissing) {
            dismissing = false;
            setAlpha(1);
            dismissalScale = 1;
            if (!unread) setVisibility(INVISIBLE);
        }
        phase = 0;
        cycle = -1;
        invalidate();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        reconcile();
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (visible) reconcile();
        else stopMotion();
    }

    @Override protected void onDetachedFromWindow() {
        stopMotion();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        int segment = 0;
        while (segment < TIMES.length - 2 && phase >= TIMES[segment + 1]) segment++;
        float progress = (phase - TIMES[segment]) / (TIMES[segment + 1] - TIMES[segment]);
        float t = gameplay ? progress * progress * (3 - 2 * progress) : EASE.getInterpolation(progress);
        float angle = 10 + (cycleAngle - 10) * sample(ANGLE_WEIGHT, segment, t);
        float x = getWidth() / 2f, y = getHeight() / 2f;
        float scale = gameplay ? getWidth() / (23 * density) : 1;
        int saved = canvas.save();
        canvas.translate(0, density * bounceScale * scale * sample(OFFSET, segment, t));
        canvas.rotate(rotationOffset + (right ? angle : -angle), x, y);
        canvas.scale(sample(SCALE_X, segment, t) * dismissalScale,
                sample(SCALE_Y, segment, t) * dismissalScale, x, y);
        super.onDraw(canvas);
        canvas.restoreToCount(saved);
    }

    private static float sample(float[] values, int segment, float t) {
        return ForestDragMotion.mix(values[segment], values[segment + 1], t);
    }
}
