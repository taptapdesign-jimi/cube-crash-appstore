package com.taptapdesign.stacktosix;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.CompoundButton;

final class ReleaseSettingsToggle extends CompoundButton {
    private static final PathInterpolator SLIDE = new PathInterpolator(.42f, 0, .58f, 1);
    private static final ArgbEvaluator COLORS = new ArgbEvaluator();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pill = new RectF();
    private final float density;
    private LinearGradient knobGradient;
    private LinearGradient trackGradient;
    private ValueAnimator motion;
    private float knobPosition;
    private float trackColor;
    private float contactPhase = 1;

    ReleaseSettingsToggle(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setButtonDrawable((android.graphics.drawable.Drawable) null);
        setBackground(null);
        setFocusable(true);
        setClickable(true);
    }

    @Override public CharSequence getAccessibilityClassName() {
        return android.widget.Switch.class.getName();
    }

    @Override public void setChecked(boolean checked) {
        super.setChecked(checked);
        if (motion != null && isAttachedToWindow()) return;
        knobPosition = trackColor = checked ? 1 : 0;
        trackGradient = null;
        invalidate();
    }

    @Override public void toggle() {
        boolean next = !isChecked();
        if (!isAttachedToWindow() || !ValueAnimator.areAnimatorsEnabled()) {
            cancelMotion();
            setChecked(next);
            return;
        }
        float startKnob = knobPosition;
        float startColor = trackColor;
        cancelMotion();
        float destination = next ? 1 : 0;
        ValueAnimator animation = ValueAnimator.ofFloat(0, 400);
        motion = animation;
        animation.setDuration(400);
        animation.setInterpolator(new LinearInterpolator());
        super.setChecked(next);
        animation.addUpdateListener(clock -> {
            float ms = (float) clock.getAnimatedValue();
            float t = SLIDE.getInterpolation(Math.min(1, ms / 300));
            knobPosition = startKnob + (destination - startKnob) * t;
            trackColor = startColor + (destination - startColor) * t;
            trackGradient = null;
            contactPhase = ms / 400;
            invalidate();
        });
        animation.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animator) {
                if (motion == animator) {
                    motion = null;
                    snapToChecked();
                }
            }
        });
        animation.start();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        float halfWidth = 25.5f * density, halfHeight = 15.5f * density;
        pill.set(width / 2f - halfWidth, height / 2f - halfHeight,
                width / 2f + halfWidth, height / 2f + halfHeight);
        trackGradient = null;
        float diameter = 27 * density;
        knobGradient = new LinearGradient(0, 0, diameter, diameter,
                0xfffffdf4, 0xfff6ead8, Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (trackGradient == null) {
            trackGradient = new LinearGradient(pill.left, pill.top, pill.right, pill.bottom,
                    (int) COLORS.evaluate(trackColor, 0xffdac2ae, 0xffff803e),
                    (int) COLORS.evaluate(trackColor, 0xffe1ccb8, 0xffff6928), Shader.TileMode.CLAMP);
        }
        int save = canvas.save();
        ReleaseMotion.applyContact(canvas, contactPhase, pill.centerX(), pill.centerY(), density);
        fill.setShader(trackGradient);
        fill.setShadowLayer(2 * density, 0, 2 * density, 0x246e3e22);
        canvas.drawRoundRect(pill, pill.height() / 2, pill.height() / 2, fill);
        canvas.translate(pill.left + (2 + 20 * knobPosition) * density, pill.top + 2 * density);
        fill.setShader(knobGradient);
        fill.setShadowLayer(2 * density, 0, 2 * density, 0x526e3e22);
        float radius = 13.5f * density;
        canvas.drawCircle(radius, radius, radius, fill);
        fill.clearShadowLayer();
        canvas.restoreToCount(save);
    }

    @Override protected void onDetachedFromWindow() {
        cancelMotion();
        snapToChecked();
        super.onDetachedFromWindow();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) {
            cancelMotion();
            snapToChecked();
        }
    }

    private void cancelMotion() {
        ValueAnimator previous = motion;
        motion = null;
        if (previous != null) previous.cancel();
    }

    private void snapToChecked() {
        knobPosition = trackColor = isChecked() ? 1 : 0;
        contactPhase = 1;
        trackGradient = null;
        invalidate();
    }
}
