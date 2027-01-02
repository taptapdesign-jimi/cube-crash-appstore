package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Paints the preload divider and arched Special bar in their release coordinates. */
final class ForestTutorialHeader extends View {
    private static final float DESIGN_WIDTH = 390;
    private static final float METER_ORIGIN = 107.06736f;
    private static final float DIVIDER_BASELINE = 91.104f;
    private static final float DIVIDER_DROP = 20.3165f;
    private static final float DIVIDER_SHIFT = 4.785687f;
    private static final float DIVIDER_SCALE = .86f;
    private static final int DIVIDER_EDGE_HEIGHT = 2;

    /** Bottom of the painted arch, excluding the diffuse shadow, in dp. */
    static float phoneDividerBottom(float width) {
        return (DIVIDER_BASELINE + DIVIDER_SHIFT + DIVIDER_SCALE * (DIVIDER_DROP + DIVIDER_EDGE_HEIGHT))
                * width / DESIGN_WIDTH;
    }
    private final Bitmap paper;
    private final Bitmap shadow;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final float density;
    private ForestBoardGeometry geometry;
    private Bitmap chrome;
    private float scale = 1;
    private float ribbonLeft, ribbonWidth, ribbonRadius, ribbonDepth, ribbonCenter;
    private float dividerTop;
    private float revealFraction = 1, dividerAlpha = 1, dividerRise, dividerScale = 1;
    private float fill;
    private boolean fillingCarriedMeter;
    private float exitMeterScaleX = 1, exitMeterScaleY = 1, exitMeterY;
    private float exitMeterAlpha = 1;
    private boolean clearedExit;
    private android.animation.ValueAnimator gain;
    private static final int TRAIL_BIRTHS = 5;
    private final Paint trailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float trailTime = -1;
    private float trailStart, trailEnd;
    private final Path ribbon = new Path();
    private final Path filledRibbon = new Path();
    private final Path visibleRibbon = new Path();
    private final android.graphics.PathMeasure ribbonLength = new android.graphics.PathMeasure();
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ribbonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    ForestTutorialHeader(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        paper = BitmapFactory.decodeResource(getResources(), R.drawable.tutorial_navigation_paper);
        shadow = BitmapFactory.decodeResource(getResources(), R.drawable.navigation_shadow);
        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStrokeCap(Paint.Cap.ROUND);
        ribbonPaint.setColor(0xfff0e0d3);
        ribbonPaint.setStyle(Paint.Style.STROKE);
        ribbonPaint.setStrokeCap(Paint.Cap.ROUND);
        setContentDescription(getResources().getString(R.string.tutorial_special_bar));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setVisibility(INVISIBLE);
    }

    int place(int width, ForestBoardGeometry plan) {
        scale = width / DESIGN_WIDTH;
        if (!plan.equals(geometry) || width != getWidth()) {
            geometry = plan;
            ribbonWidth = plan.tablet() ? Math.max(1, plan.width() * density) : width * .88f;
            ribbonLeft = plan.tablet() ? plan.left() * density : (width - ribbonWidth) / 2;
            float ribbonScale = ribbonWidth / (DESIGN_WIDTH * .88f);
            ribbonRadius = (plan.tablet() ? plan.meterHeight() * density : 8.750637f * ribbonScale) / 2;
            ribbonDepth = 7.968184f * ribbonScale;
            ribbonCenter = plan.tablet() ? (plan.meterTop() + 5) * density : METER_ORIGIN * scale - ribbonRadius;
            dividerTop = plan.tablet() ? ribbonCenter + ribbonRadius - METER_ORIGIN * scale : 0;
            makeRibbon();
        }
        return Math.round(180 * scale + Math.max(0, dividerTop));
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (width <= 0 || height <= 0) return;
        chrome = Bitmap.createBitmap(width, Math.round(180 * scale), Bitmap.Config.ARGB_8888);
        Canvas target = new Canvas(chrome);
        target.scale(scale, scale);
        drawDivider(target);
    }

    private void drawDivider(Canvas target) {
        float width = 585, left = (DESIGN_WIDTH - width) / 2;
        float baseline = DIVIDER_BASELINE, depth = DIVIDER_DROP;
        int original = target.save();
        target.translate(196.0873f, DIVIDER_SHIFT + baseline);
        target.scale(DIVIDER_SCALE, DIVIDER_SCALE);
        target.translate(-195, -baseline);

        Path edge = new Path();
        edge.moveTo(left, 0);
        edge.lineTo(left + width, 0);
        edge.lineTo(left + width, baseline);
        edge.quadTo(195, baseline + 2 * depth, left, baseline);
        edge.close();
        int clipped = target.save();
        target.clipPath(edge);
        brush.setAlpha(Math.round(255 * .17f));
        target.drawBitmap(paper, null, new RectF(left, 0, left + width, baseline + depth), brush);
        target.restoreToCount(clipped);

        RectF ink = new RectF(width * .1f, 0, width * .9f, 49);
        for (int slice = 0; slice < 64; slice++) {
            float x0 = width * slice / 64f, x1 = width * (slice + 1) / 64f;
            float y0 = drop(x0 / width, depth), y1 = drop(x1 / width, depth);
            float slope = (y1 - y0) / (x1 - x0);
            int section = target.save();
            target.clipRect(left + x0, baseline, left + x1 + .02f, baseline + 49 + depth);
            target.translate(left, baseline + y0 - slope * x0);
            target.skew(0, slope);
            drawShadowBand(target, ink, width, 0, DIVIDER_EDGE_HEIGHT, 255);
            drawShadowBand(target, ink, width, DIVIDER_EDGE_HEIGHT, 49, Math.round(255 * .63f));
            target.restoreToCount(section);
        }
        target.restoreToCount(original);
    }

    private void drawShadowBand(Canvas canvas, RectF image, float width, int top, int bottom, int alpha) {
        int band = canvas.save();
        canvas.clipRect(0, top, width, bottom);
        brush.setAlpha(alpha);
        canvas.drawBitmap(shadow, null, image, brush);
        canvas.restoreToCount(band);
    }

    private static float drop(float x, float depth) {
        return 4 * depth * x * (1 - x);
    }

    private void makeRibbon() {
        ribbon.reset();
        for (int index = 0; index <= 128; index++) {
            float x = ribbonRadius + (ribbonWidth - 2 * ribbonRadius) * index / 128f;
            float y = ribbonY(x);
            if (index == 0) ribbon.moveTo(ribbonLeft + x, y);
            else ribbon.lineTo(ribbonLeft + x, y);
        }
        ribbonLength.setPath(ribbon, false);
        ribbonPaint.setStrokeWidth(2 * ribbonRadius);
        fillPaint.setStrokeWidth(2 * ribbonRadius);
        fillPaint.setShader(new LinearGradient(ribbonLeft, 0, ribbonLeft + ribbonWidth, 0,
                0xffea8b57, 0xffe7744a, Shader.TileMode.CLAMP));
    }

    private float ribbonY(float x) {
        return ribbonCenter - ribbonDepth + drop(x / ribbonWidth, ribbonDepth);
    }

    void paintBoardEntry(float seconds) {
        float elapsed = (seconds - ForestBoardHud.ENTRY_WAIT) * ForestBoardHud.NAVIGATION_SPEED - .56f;
        float progress = clamp(elapsed / .82f);
        float divider = clamp(elapsed / .56f);
        revealFraction = progress * progress * (3 - 2 * progress);
        dividerAlpha = divider * divider * (3 - 2 * divider);
        dividerRise = 16 * density * (float) (Math.cos(3 * Math.PI * progress) * Math.pow(1 - progress, 3));
        float wave = (float) Math.sin(Math.PI * divider);
        dividerScale = 1 + .025f * wave * wave;
        invalidate();
    }

    void reveal(float progress) {
        setAlpha(Math.max(0, Math.min(1, progress)));
        setScaleX(.96f + .04f * Math.max(0, progress));
        setScaleY(getScaleX());
        setTranslationY(14 * scale * (1 - progress));
    }

    float paintedMeter() { return fill; }

    void primeCarriedMeter(float level) {
        fillingCarriedMeter = false;
        if (gain != null) gain.cancel();
        trailTime = -1;
        fill = clamp(level);
        invalidate();
    }

    boolean fillingCarriedMeter() { return fillingCarriedMeter; }

    void fillCarriedMeter(float level, Runnable onSettled) {
        float target = clamp(level);
        if (!android.animation.ValueAnimator.areAnimatorsEnabled() || Math.abs(target - fill) < .000001f) {
            primeCarriedMeter(target);
            return;
        }
        fillingCarriedMeter = true;
        gain = android.animation.ValueAnimator.ofFloat(fill, target);
        gain.setDuration(1150);
        gain.setInterpolator(t -> t * t * (3 - 2 * t));
        gain.addUpdateListener(clock -> {
            fill = (float) clock.getAnimatedValue();
            invalidate();
        });
        gain.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (!fillingCarriedMeter || gain != animation) return;
                fillingCarriedMeter = false;
                onSettled.run();
            }
        });
        gain.start();
    }

    void setMeter(float level) {
        fillingCarriedMeter = false;
        float target = clamp(level);
        if (gain != null) gain.cancel();
        trailTime = -1;
        if (!android.animation.ValueAnimator.areAnimatorsEnabled() || !isShown()) {
            fill = target;
            invalidate();
            return;
        }
        float from = fill;
        float width = Math.max(1, ribbonWidth / density);
        boolean growing = (target - from) * width > .5f;
        boolean full = target >= .999f;
        float base = geometry != null && geometry.tablet() ? 320 : 400;
        float first = base * .68f, second = full ? 130 : 110, third = full ? 150 : 130;
        float fourth = full ? 260 : 220;
        float duration = growing ? first + second + third + fourth : base;
        // Width-only port of NativeWildMeterGainPlan. Production disables the vertical spring.
        float distance = Math.max(3.5f / width, target * .05f);
        float over = target + distance;
        float under = Math.max(0, target - Math.max(1.5f / width, distance * .36f));
        float secondOver = target + Math.max(2 / width, distance * .58f);
        trailStart = from;
        trailEnd = target;
        float clockDuration = growing ? 1450 : duration;
        gain = android.animation.ValueAnimator.ofFloat(0, clockDuration);
        gain.setInterpolator(new android.view.animation.LinearInterpolator());
        gain.setDuration(Math.round(clockDuration));
        gain.addUpdateListener(clock -> {
            float t = (float) clock.getAnimatedValue();
            trailTime = growing && t < clockDuration ? t : -1;
            if (t >= duration) fill = target;
            else if (!growing) fill = mix(from, target, 1 - (float) Math.pow(1 - t / base, 3));
            else if (t < first) fill = mix(from, over, 1 - (float) Math.pow(1 - t / first, 5));
            else if (t < first + second) {
                fill = mix(over, under, (float) (1 - Math.cos(Math.PI * (t - first) / second)) / 2);
            } else if (t < first + second + third) {
                fill = mix(under, secondOver, (float) Math.sin(Math.PI * (t - first - second) / (2 * third)));
            } else {
                float p = (t - first - second - third) / fourth;
                float q = p - 1;
                float ease = full ? (float) (Math.pow(2, -10 * p)
                        * Math.sin((p - .74 / 4) * 2 * Math.PI / .74) + 1)
                        : 1 + 2.15f * q * q * q + 1.15f * q * q;
                fill = mix(secondOver, target, ease);
            }
            fill = clamp(fill);
            invalidate();
        });
        gain.start();
    }

    private static float clamp(float x) { return Math.max(0, Math.min(1, x)); }
    private static float mix(float from, float to, float t) { return from + (to - from) * t; }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (gain == null || !gain.isStarted()) return;
        if (focused) gain.resume();
        else gain.pause();
    }

    @Override protected void onDetachedFromWindow() {
        fillingCarriedMeter = false;
        if (gain != null) {
            gain.cancel();
            gain = null;
        }
        super.onDetachedFromWindow();
    }

    void paintClearedExit(float seconds) {
        if (!clearedExit) {
            clearedExit = true;
            fillingCarriedMeter = false;
            if (gain != null) gain.cancel();
            trailTime = -1;
        }
        float lead = fill > 0 ? .10f : 0;
        float travel = (ClearedBoardDeparture.ELEMENT_SECONDS + 2 * ClearedBoardDeparture.STAGGER_SECONDS) / 1.3f;
        float u = clamp((seconds - lead) / travel);
        float reversed = 1 - u;
        revealFraction = reversed * reversed * (3 - 2 * reversed);
        float bar = ForestDragMotion.backOut(reversed, 1.8f);
        float tail = clamp((u - .68f) / .32f);
        float spring = (float) Math.sin(tail * Math.PI * 4) * (1 - tail) * (1 - tail);
        exitMeterScaleX = 1 + .045f * spring;
        exitMeterScaleY = (.65f + .35f * bar) * (1 - .12f * spring);
        exitMeterY = -(30 * (1 - bar) + 2.5f * spring) * density;
        exitMeterAlpha = 1 - clamp((u - .85f) / .15f);

        float delay = ClearedBoardDeparture.HUD_LEAD_SECONDS + 3 * ClearedBoardDeparture.STAGGER_SECONDS;
        float navU = clamp((seconds - delay) / ClearedBoardDeparture.ELEMENT_SECONDS);
        float nav = ForestDragMotion.backOut(1 - navU, 1.7f);
        dividerRise = -14.4f * density * (1 - nav);
        float wave = (float) Math.sin(Math.PI * navU);
        dividerScale = 1 + .025f * wave * wave;
        dividerAlpha = clamp(nav);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (chrome == null) return;
        int saved = canvas.save();
        canvas.translate(0, dividerTop + dividerRise);
        canvas.scale(dividerScale, dividerScale, getWidth() / 2f, METER_ORIGIN * scale + 6.294517f * scale);
        brush.setAlpha(Math.round(255 * dividerAlpha));
        canvas.drawBitmap(chrome, 0, 0, brush);
        canvas.restoreToCount(saved);
        if (revealFraction <= 0 || exitMeterAlpha <= 0) return;
        int meter = canvas.save();
        canvas.translate(0, exitMeterY);
        canvas.scale(exitMeterScaleX, exitMeterScaleY, ribbonLeft + ribbonWidth / 2, ribbonCenter);
        ribbonPaint.setAlpha(Math.round(255 * exitMeterAlpha));
        fillPaint.setAlpha(Math.round(255 * exitMeterAlpha));
        drawMeter(canvas);
        canvas.restoreToCount(meter);
    }

    private void drawMeter(Canvas canvas) {
        float length = ribbonLength.getLength();
        if (revealFraction >= 1) canvas.drawPath(ribbon, ribbonPaint);
        else {
            visibleRibbon.reset();
            if (ribbonLength.getSegment(0, length * revealFraction, visibleRibbon, true)) {
                canvas.drawPath(visibleRibbon, ribbonPaint);
            }
        }
        if (fill <= 0) return;
        filledRibbon.reset();
        if (ribbonLength.getSegment(0, length * Math.min(fill, revealFraction), filledRibbon, true)) {
            canvas.drawPath(filledRibbon, fillPaint);
        }
        drawGainTrail(canvas);
    }

    private void drawGainTrail(Canvas canvas) {
        if (trailTime < 0 || !isShown()) return;
        for (int i = 0; i < TRAIL_BIRTHS; i++) {
            float age = trailTime - 37 - 57 * i;
            float fraction = i / (TRAIL_BIRTHS - 1f);
            float duration = 1000 + 51 * i;
            if (age <= 0 || age >= duration) continue;
            float progress = age / duration;
            float travel = 1 - (1 - progress) * (1 - progress);
            float x = ribbonRadius + (ribbonWidth - 2 * ribbonRadius) * mix(trailStart, trailEnd, fraction);
            float y = ribbonY(x);
            float fadeIn = clamp(age / 120);
            float opacity = (1 - travel) * fadeIn * fadeIn * (3 - 2 * fadeIn);
            float tint = x / ribbonWidth;
            trailPaint.setColor(0xffe70000 | Math.round(mix(139, 116, tint)) << 8
                    | Math.round(mix(87, 74, tint)));
            trailPaint.setAlpha(Math.round(108 * opacity));
            float drift = (i - 2) * 2.1f * travel * scale;
            float rise = (15 + 2.1f * i) * travel * scale;
            float particle = (1.8f + (i % 3) * .75f) * scale;
            canvas.drawCircle(ribbonLeft + x + drift, y - rise, particle, trailPaint);
            if (i % 3 == 0) {
                canvas.drawCircle(ribbonLeft + x + drift + particle * 1.8f, y - rise - particle * .4f,
                        particle * .85f, trailPaint);
            }
        }
    }
}
