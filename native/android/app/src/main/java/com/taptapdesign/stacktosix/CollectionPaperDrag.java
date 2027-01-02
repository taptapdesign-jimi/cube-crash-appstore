package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Vertical paper pan. Collection and detail screens retain their normal close owners. */
class CollectionPaperDrag extends FrameLayout {
    private static final PathInterpolator RETURN_EASE = new PathInterpolator(.34f, 1.56f, .64f, 1);
    private static final PathInterpolator EXIT_EASE = new PathInterpolator(.4f, 0, .2f, 1);
    private final Rect exclusion = new Rect();
    private final int slop;
    private final float density;
    private BooleanSupplier canDrag = () -> false;
    private Runnable dismiss = () -> {};
    private Consumer<Boolean> holdIdle = held -> {};
    private View closeControl;
    private int gridTop, gridBottom;
    private boolean tracking, dragging, held;
    private float downX, downY, baseY, baseRotation, paperTop, paperBottom, startOffset;
    private float dragY, dragRoll, dragPitch, dragYaw;
    private ValueAnimator spring;

    record Release(float y, float roll, float pitch, float yaw) {
        void paint(View paper, float progress) {
            float travelRemaining = progress <= .18f ? 1
                    : 1 - EXIT_EASE.getInterpolation(Math.min(1, (progress - .18f) / .82f));
            float rollRemaining = 1 - EXIT_EASE.getInterpolation(Math.min(1, progress / .18f));
            paper.setTranslationY(paper.getTranslationY() + y * travelRemaining);
            paper.setRotation(paper.getRotation() + roll * rollRemaining);
            paper.setRotationX(pitch * travelRemaining);
            paper.setRotationY(yaw * travelRemaining);
        }
    }

    CollectionPaperDrag(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setCameraDistance(950 * density);
    }

    void configureDrag(BooleanSupplier enabled, Runnable close, Consumer<Boolean> idle,
                       View closeControl) {
        canDrag = enabled;
        dismiss = close;
        holdIdle = idle;
        this.closeControl = closeControl;
    }

    void protectGrid(int top, int height) {
        gridTop = top;
        gridBottom = top + height;
    }

    boolean dragHoldsIdle() { return held; }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> beginTracking(event);
            case MotionEvent.ACTION_MOVE -> {
                if (updateDrag(event)) return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    tracking = false;
            default -> { }
        }
        return super.onInterceptTouchEvent(event);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE -> {
                if (updateDrag(event)) return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                tracking = false;
                if (dragging) {
                    dragging = false;
                    settle();
                    return true;
                }
            }
            case MotionEvent.ACTION_UP -> {
                tracking = false;
                if (dragging) {
                    dragging = false;
                    float dx = event.getRawX() - downX;
                    float dy = event.getRawY() - downY;
                    if (canDrag.getAsBoolean() && ModalVerticalDrag.shouldDismiss(dx, dy, density)) dismiss.run();
                    else settle();
                    return true;
                }
            }
            default -> { }
        }
        return super.onTouchEvent(event);
    }

    private void beginTracking(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        tracking = canDrag.getAsBoolean() && !(y >= gridTop && y < gridBottom)
                && !hits(closeControl, x, y);
        if (!tracking) return;
        downX = event.getRawX();
        downY = event.getRawY();
    }

    private boolean hits(View child, float x, float y) {
        if (child == null || child.getVisibility() != VISIBLE) return false;
        child.getHitRect(exclusion);
        return exclusion.contains((int) x, (int) y);
    }

    private boolean updateDrag(MotionEvent event) {
        if (!tracking) return false;
        if (!canDrag.getAsBoolean()) {
            cancelDrag();
            return false;
        }
        float dx = event.getRawX() - downX, dy = event.getRawY() - downY;
        if (!dragging) {
            if (Math.max(Math.abs(dx), Math.abs(dy)) <= slop) return false;
            if (!ModalVerticalDrag.isVertical(dx, dy)) {
                tracking = false;
                return false;
            }
            stopSpring();
            dragging = true;
            setPressed(false);
            if (!held) {
                baseY = getTranslationY();
                baseRotation = getRotation();
                held = true;
                holdIdle.accept(true);
            }
            startOffset = dragY;
            paperTop = getTop() + baseY + (1 - getScaleY()) * getPivotY();
            paperBottom = paperTop + getHeight() * getScaleY();
        }
        float offset = startOffset + ModalVerticalDrag.resisted(dy, paperTop, paperBottom,
                ((View) getParent()).getHeight());
        paintDrag(offset, ModalVerticalDrag.lean(offset, density), ModalVerticalDrag.pitch(dy, density),
                ModalVerticalDrag.yaw(dx, density));
        return true;
    }

    private void paintDrag(float y, float roll, float pitch, float yaw) {
        dragY = y;
        dragRoll = roll;
        dragPitch = pitch;
        dragYaw = yaw;
        setTranslationY(baseY + y);
        setRotation(baseRotation + roll);
        setRotationX(pitch);
        setRotationY(yaw);
    }

    private void settle() {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            cancelDrag();
            return;
        }
        stopSpring();
        Release release = new Release(dragY, dragRoll, dragPitch, dragYaw);
        spring = ValueAnimator.ofFloat(1, 0);
        spring.setDuration(280);
        spring.setInterpolator(RETURN_EASE);
        spring.addUpdateListener(frame -> {
            float t = (float) frame.getAnimatedValue();
            paintDrag(release.y * t, release.roll * t, release.pitch * t, release.yaw * t);
        });
        spring.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (spring != animation) return;
                spring = null;
                cancelDrag();
            }
        });
        spring.start();
    }

    private void stopSpring() {
        ValueAnimator ret = spring;
        spring = null;
        if (ret != null) ret.cancel();
    }

    Release releaseForClose() {
        Release release = new Release(dragY, dragRoll, dragPitch, dragYaw);
        stopSpring();
        tracking = dragging = held = false;
        dragY = dragRoll = dragPitch = dragYaw = 0;
        return release;
    }

    void cancelDrag() {
        tracking = dragging = false;
        stopSpring();
        if (!held) return;
        paintDrag(0, 0, 0, 0);
        held = false;
        holdIdle.accept(false);
    }

    @Override protected void onDetachedFromWindow() {
        cancelDrag();
        super.onDetachedFromWindow();
    }
}
