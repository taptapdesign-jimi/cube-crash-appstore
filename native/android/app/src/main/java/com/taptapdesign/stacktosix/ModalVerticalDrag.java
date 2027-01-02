package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.graphics.Matrix;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.PathInterpolator;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

final class ModalVerticalDrag {
    private static final PathInterpolator RETURN = new PathInterpolator(.34f, 1.56f, .64f, 1);
    private final View viewport, card;
    private final BooleanSupplier eligible;
    private final Predicate<MotionEvent> blocked;
    private final Consumer<Boolean> onDragging;
    private final Runnable dismiss;
    private final float density, slop;
    private final Matrix inverse = new Matrix();
    private final float[] point = new float[2];
    private int pointer = -1;
    private boolean dragging, captured;
    private float downX, downY, startY, startRotation, startTop, startBottom;
    private ValueAnimator settle;

    ModalVerticalDrag(View viewport, View card, BooleanSupplier eligible,
                      Predicate<MotionEvent> blocked, Consumer<Boolean> onDragging, Runnable dismiss) {
        this.viewport = viewport;
        this.card = card;
        this.eligible = eligible;
        this.blocked = blocked;
        this.onDragging = onDragging;
        this.dismiss = dismiss;
        density = viewport.getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(viewport.getContext()).getScaledTouchSlop();
    }

    static float returnWeight(float phase) { return 1 - RETURN.getInterpolation(phase); }

    static boolean isVertical(float dx, float dy) {
        return Math.abs(dy) > Math.abs(dx) * 1.15f;
    }

    static boolean shouldDismiss(float dx, float dy, float density) {
        return Math.abs(dy) >= 96 * density && isVertical(dx, dy);
    }

    static float resisted(float dy, float top, float bottom, float viewportHeight) {
        float available = dy < 0 ? Math.max(0, top) : Math.max(0, viewportHeight - bottom);
        float limit = .7f * available, force = .72f * Math.abs(dy);
        return limit > 0 && force > 0 ? Math.copySign(limit * force / (limit + force), dy) : 0;
    }

    static float lean(float value, float unit) { return bounded(value / unit / 54, 1.15f); }
    static float pitch(float dy, float unit) { return bounded(-dy / unit / 90 * 1.3f, 3.64f * .72f); }
    static float yaw(float dx, float unit) { return bounded(dx / unit / 42 * 1.3f, 3.64f); }

    static boolean hits(View target, MotionEvent event) {
        int[] location = new int[2];
        target.getLocationOnScreen(location);
        return target.isShown() && event.getRawX() >= location[0]
                && event.getRawX() <= location[0] + target.getWidth()
                && event.getRawY() >= location[1] && event.getRawY() <= location[1] + target.getHeight();
    }

    boolean dispatch(MotionEvent event, Predicate<MotionEvent> forward) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            pointer = eligible.getAsBoolean() && hitCard(event) && !blocked.test(event)
                    ? event.getPointerId(0) : -1;
            downX = event.getX();
            downY = event.getY();
        }
        if (pointer < 0) return forward.test(event);
        int index = event.findPointerIndex(pointer);
        boolean cancelled = index < 0 || !eligible.getAsBoolean()
                || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN;
        float dx = index < 0 ? 0 : event.getX(index) - downX;
        float dy = index < 0 ? 0 : event.getY(index) - downY;
        if (!dragging && !cancelled && action == MotionEvent.ACTION_MOVE
                && Math.max(Math.abs(dx), Math.abs(dy)) > slop) {
            if (!isVertical(dx, dy)) {
                pointer = -1;
                return forward.test(event);
            }
            begin();
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            forward.test(cancel);
            cancel.recycle();
        }
        if (!dragging) {
            if (cancelled || action == MotionEvent.ACTION_UP) pointer = -1;
            return forward.test(event);
        }
        if (!cancelled) paint(dy);
        if (cancelled || action == MotionEvent.ACTION_UP) {
            dragging = false;
            pointer = -1;
            if (!cancelled && shouldDismiss(dx, dy, density)) dismiss.run();
            else restore(true);
        }
        return true;
    }

    private boolean hitCard(MotionEvent event) {
        if (!card.getMatrix().invert(inverse)) return false;
        point[0] = event.getX() - card.getLeft();
        point[1] = event.getY() - card.getTop();
        inverse.mapPoints(point);
        return point[0] >= 0 && point[0] <= card.getWidth() && point[1] >= 0 && point[1] <= card.getHeight();
    }

    private void begin() {
        cancelSettle();
        dragging = true;
        if (!captured) {
            captured = true;
            startY = card.getTranslationY();
            startRotation = card.getRotation();
            int[] screen = new int[2];
            viewport.getLocationOnScreen(screen);
            startTop = screen[1] + card.getTop() + startY;
            startBottom = startTop + card.getHeight();
        }
        onDragging.accept(true);
    }

    private void paint(float dy) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        float height = Math.max(startBottom, viewport.getResources().getDisplayMetrics().heightPixels);
        float offset = resisted(dy, startTop, startBottom, height);
        card.setTranslationY(startY + offset);
        card.setRotation(startRotation + lean(offset, density));
    }

    boolean isHoldingPose() { return captured; }

    void cancel(boolean preservePose) {
        dragging = false;
        pointer = -1;
        if (preservePose) {
            cancelSettle();
            captured = false;
        } else restore(false);
    }

    private void restore(boolean animated) {
        cancelSettle();
        if (!captured) return;
        if (!animated || !ValueAnimator.areAnimatorsEnabled()) {
            finishRestore();
            return;
        }
        float y = card.getTranslationY(), rotation = card.getRotation();
        ValueAnimator next = ValueAnimator.ofFloat(1, 0);
        settle = next;
        next.setDuration(280);
        next.setInterpolator(RETURN);
        next.addUpdateListener(frame -> {
            float weight = (float) frame.getAnimatedValue();
            card.setTranslationY(startY + (y - startY) * weight);
            card.setRotation(startRotation + (rotation - startRotation) * weight);
        });
        next.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (settle == animation) {
                    settle = null;
                    finishRestore();
                }
            }
        });
        next.start();
    }

    private void finishRestore() {
        captured = false;
        card.setTranslationY(startY);
        card.setRotation(startRotation);
        onDragging.accept(false);
    }

    private void cancelSettle() {
        ValueAnimator previous = settle;
        settle = null;
        if (previous != null) previous.cancel();
    }

    private static float bounded(float value, float limit) {
        return Math.max(-limit, Math.min(limit, value));
    }
}
