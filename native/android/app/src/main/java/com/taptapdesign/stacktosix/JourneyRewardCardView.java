package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;

/** Draws the reward cover's warm light and the Legendary front's masked foil. */
final class JourneyRewardCardView extends ImageView {
    static final float COVER_SCALE = 1.06f;
    private static final long COVER_CYCLE_MS = 3000;
    private static final long IDLE_DELAY_MS = 3000;
    private static final long IDLE_TURN_MS = 6800;
    private static final float MAX_DRAG_YAW = 28.8f;
    private static final float[] COVER_ROLL = {0, 1.35f, -1.15f, .3f, 0};
    private static final float[] COVER_PITCH = {0, -2.3f, 1.65f, -.4f, 0};
    private static final float[] COVER_YAW = {0, 2.6f, -2.35f, .7f, 0};
    private static final float[] COVER_POINTS = {0, .28f, .58f, .78f, 1};
    private static final float[] TURN = {0, -21.6f, 0, 21.6f, 0};
    private static final PathInterpolator TURN_EASE = new PathInterpolator(.42f, 0, .58f, 1);
    private static final PorterDuffXfermode MASK = new PorterDuffXfermode(PorterDuff.Mode.DST_IN);
    private static final int SPARKLE_COUNT = 32;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Matrix shaderPose = new Matrix();
    private final Matrix yawProjection = new Matrix();
    private final float[] flatCorners = new float[8];
    private final float[] turnedCorners = new float[8];
    private final float density;
    private final RectF area = new RectF();
    private final RectF maskBounds = new RectF();
    private final RadialGradient glow = new RadialGradient(0, 0, 1,
            new int[]{0xbafff9d0, 0x53fff0a5, 0x00ffda82}, new float[]{0, .48f, 1}, Shader.TileMode.CLAMP);
    // NativeRewardFoil: countertravelling gold and diffraction bands.
    private final LinearGradient gold = new LinearGradient(-.5f, 0, .5f, 0,
            new int[]{0x00ffc545, 0x29ffcc70, 0x70fff9da, 0x61fffff8, 0x38ffd580, 0x24ffbe56, 0x00ffc545},
            new float[]{.16f, .32f, .43f, .50f, .60f, .67f, .82f}, Shader.TileMode.CLAMP);
    private final LinearGradient rainbow = new LinearGradient(-.5f, 0, .5f, 0,
            new int[]{0x0080e0ff, 0x5280e0ff, 0x52a98bff, 0x5cff89d3, 0x3bffe874, 0x577cffbe, 0x0080e0ff},
            new float[]{.08f, .24f, .37f, .49f, .61f, .73f, .91f}, Shader.TileMode.CLAMP);
    private final float[] sparkX = new float[SPARKLE_COUNT];
    private final float[] sparkY = new float[SPARKLE_COUNT];
    private final float[] sparkPhase = new float[SPARKLE_COUNT];
    private final float[] sparkSize = new float[SPARKLE_COUNT];
    private ValueAnimator effects;
    private float phase;
    private float restTilt;
    private float yaw;
    private float reflectionAngle;
    private boolean backFace;
    private final Runnable beginIdleTurn = this::startIdleTurn;
    private boolean cover = true;
    private boolean legendary;
    private boolean effectRequested;

    JourneyRewardCardView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        // The View only carries the shallow fixed pitch. Yaw has one
        // explicitly projected 1050 dp camera, shared by art and foil.
        setCameraDistance(6000 * density);
        java.util.Random random = new java.util.Random(37);
        for (int i = 0; i < SPARKLE_COUNT; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = Math.sqrt(random.nextDouble());
            sparkX[i] = .5f + (float) (Math.cos(angle) * radius * .43);
            sparkY[i] = .48f + (float) (Math.sin(angle) * radius * .35);
            sparkPhase[i] = random.nextFloat();
            sparkSize[i] = .0025f + random.nextFloat() * .0075f;
        }
    }

    void setFaceMode(boolean cover, boolean legendary) {
        stopEffect();
        this.cover = cover;
        this.legendary = legendary;
        updateEffect();
        invalidate();
    }

    void setEffectActive(boolean active) {
        effectRequested = active;
        updateEffect();
    }

    void setRestTilt(float tilt) {
        restTilt = tilt;
    }

    float yaw() { return yaw; }
    float reflectionAngle() { return reflectionAngle; }

    void paintYaw(float angle) {
        yaw = angle;
        invalidate();
    }

    void dragYaw(float start, float deltaX, int viewportWidth) {
        paintReflection(Math.max(-MAX_DRAG_YAW, Math.min(MAX_DRAG_YAW,
                start + deltaX / Math.max(1, viewportWidth * .4f) * MAX_DRAG_YAW)));
    }

    void settleDrag() {
        if (!canAnimate()) {
            paintReflection(0);
            return;
        }
        ValueAnimator settle = ValueAnimator.ofFloat(reflectionAngle, 0);
        effects = settle;
        settle.setDuration(260);
        settle.setInterpolator(new PathInterpolator(.22f, 1, .36f, 1));
        settle.addUpdateListener(frame -> paintReflection((float) frame.getAnimatedValue()));
        finishThenIdle(settle);
        settle.start();
    }

    private void paintReflection(float angle) {
        reflectionAngle = angle;
        paintYaw(restTilt + angle);
    }

    void setCoverArtwork() {
        setImageResource(R.drawable.result_reward_cover);
        if (getDrawable() instanceof BitmapDrawable drawable) {
            Bitmap source = drawable.getBitmap();
            // The cover has repeated, high-contrast lines. Pre-filter that face
            // once before it is turned, where display resampling compounds aliasing.
            int width = Math.min(source.getWidth(), Math.max(source.getWidth() / 2,
                    getResources().getDisplayMetrics().widthPixels / 2));
            if (width < source.getWidth()) {
                int height = Math.round((float) source.getHeight() * width / source.getWidth());
                setImageBitmap(Bitmap.createScaledBitmap(source, width, height, true));
            }
        }
        configureArtworkSampling();
    }

    void setFrontArtwork(Bitmap front) {
        setImageBitmap(front);
        configureArtworkSampling();
    }

    void setBackFace(boolean show, Bitmap front) {
        if (backFace == show) return;
        backFace = show;
        if (show) {
            setImageResource(R.drawable.result_reward_back);
            configureArtworkSampling();
        } else {
            setFrontArtwork(front);
        }
    }

    private void configureArtworkSampling() {
        Drawable artwork = getDrawable();
        ReleaseMotion.filter(artwork);
        // The engraved texture needs a minification filter through the live
        // yaw and scale, in addition to filtering the transparent contour.
        if (artwork instanceof BitmapDrawable bitmap) bitmap.setMipMap(true);
    }

    private boolean canAnimate() {
        return effectRequested && isAttachedToWindow() && ValueAnimator.areAnimatorsEnabled();
    }

    private void updateEffect() {
        if (!canAnimate()) {
            removeCallbacks(beginIdleTurn);
            if (effects != null && !effects.isPaused()) effects.pause();
            return;
        }
        if (effects != null) {
            if (effects.isPaused()) effects.resume();
            return;
        }
        if (!cover) {
            removeCallbacks(beginIdleTurn);
            postDelayed(beginIdleTurn, IDLE_DELAY_MS);
            return;
        }
        effects = ReleaseMotion.idleClock(COVER_CYCLE_MS, clock -> {
            phase = (float) clock.getAnimatedValue();
            float floatProgress = TURN_EASE.getInterpolation(1 - Math.abs(phase * 2 - 1));
            setTranslationY(-8 * density * floatProgress);
            float scale = COVER_SCALE * (1 + .02f * floatProgress);
            setScaleX(scale);
            setScaleY(scale);
            setRotation(sampleCover(COVER_ROLL));
            setRotationX(sampleCover(COVER_PITCH));
            paintYaw(sampleCover(COVER_YAW));
        });
        effects.start();
    }

    private float sampleCover(float[] samples) {
        int segment = 0;
        while (segment < COVER_POINTS.length - 2 && phase > COVER_POINTS[segment + 1]) segment++;
        float progress = (phase - COVER_POINTS[segment]) / (COVER_POINTS[segment + 1] - COVER_POINTS[segment]);
        return ForestDragMotion.mix(samples[segment], samples[segment + 1], TURN_EASE.getInterpolation(progress));
    }

    private void startIdleTurn() {
        if (!canAnimate() || cover || effects != null) return;
        ValueAnimator next = ValueAnimator.ofFloat(0, 1);
        effects = next;
        next.setDuration(IDLE_TURN_MS);
        next.setInterpolator(TURN_EASE);
        next.addUpdateListener(clock -> {
            float progress = (float) clock.getAnimatedValue() * 4;
            int index = Math.min(3, (int) progress);
            paintReflection(ForestDragMotion.mix(TURN[index], TURN[index + 1], progress - index));
        });
        finishThenIdle(next);
        next.start();
    }

    private void finishThenIdle(ValueAnimator next) {
        next.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animator) {
                if (effects != next) return;
                effects = null;
                if (canAnimate()) postDelayed(beginIdleTurn, IDLE_DELAY_MS);
            }
        });
    }

    void stopEffect() {
        removeCallbacks(beginIdleTurn);
        ValueAnimator previous = effects;
        effects = null;
        if (previous != null) previous.cancel();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateEffect();
    }

    @Override protected void onDetachedFromWindow() {
        stopEffect();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        int saved = canvas.save();
        if (yaw != 0 && getWidth() > 0 && getHeight() > 0) {
            float halfWidth = getWidth() / 2f, halfHeight = getHeight() / 2f;
            double radians = Math.toRadians(yaw);
            float cosine = (float) Math.cos(radians), sine = (float) Math.sin(radians);
            // At edge-on there is no face to project. Avoid the singular matrix
            // falling back to an unturned frame during the collect flip.
            if (Math.abs(cosine) < .001f) {
                canvas.restoreToCount(saved);
                return;
            }
            float distance = 1050 * density;
            for (int corner = 0; corner < 4; corner++) {
                float x = (corner & 1) == 0 ? -halfWidth : halfWidth;
                float y = corner < 2 ? -halfHeight : halfHeight;
                float projection = distance / (distance + x * sine);
                int offset = 2 * corner;
                flatCorners[offset] = halfWidth + x;
                flatCorners[offset + 1] = halfHeight + y;
                turnedCorners[offset] = halfWidth + x * cosine * projection;
                turnedCorners[offset + 1] = halfHeight + y * projection;
            }
            if (yawProjection.setPolyToPoly(flatCorners, 0, turnedCorners, 0, 4)) {
                canvas.concat(yawProjection);
            }
        }
        super.onDraw(canvas);
        if (ValueAnimator.areAnimatorsEnabled()) drawEffects(canvas);
        canvas.restoreToCount(saved);
    }

    private void drawEffects(Canvas canvas) {
        Drawable art = getDrawable();
        if (art == null || (!cover && (!legendary || backFace))) return;
        if (art.getIntrinsicWidth() <= 0 || art.getIntrinsicHeight() <= 0) return;
        float scale = Math.min((float) getWidth() / art.getIntrinsicWidth(),
                (float) getHeight() / art.getIntrinsicHeight());
        if (scale <= 0) return;
        float w = art.getIntrinsicWidth() * scale;
        float h = art.getIntrinsicHeight() * scale;
        area.set((getWidth() - w) / 2, (getHeight() - h) / 2, (getWidth() + w) / 2, (getHeight() + h) / 2);
        if (cover) paintCover(canvas, w, h);
        else if (art instanceof BitmapDrawable bitmap) paintFoil(canvas, bitmap, w, h);
    }

    private void paintCover(Canvas canvas, float w, float h) {
        int layer = canvas.save();
        canvas.clipRect(area.left + w * .07f, area.top + h * .09f, area.right - w * .07f, area.bottom - h * .09f);
        float pulse = (float) Math.sin(phase * 2 * Math.PI);
        float x = area.centerX(), y = area.top + h * .47f;
        shaderPose.setScale(w * (.36f + .018f * pulse), h * (.31f + .015f * pulse));
        shaderPose.postTranslate(x, y);
        glow.setLocalMatrix(shaderPose);
        ink.setShader(glow);
        ink.setAlpha(222);
        canvas.drawRect(area, ink);
        ink.setShader(null);
        for (int i = 0; i < SPARKLE_COUNT; i++) {
            float wave = (float) Math.sin((sparkPhase[i] + phase * (i % 3 + 1)) * 2 * Math.PI);
            float light = .12f + .88f * Math.max(0, wave);
            float sx = area.left + w * sparkX[i], sy = area.top + h * sparkY[i];
            float size = w * sparkSize[i] * (.6f + .6f * light);
            ink.setColor(0xfffffae9);
            ink.setAlpha(Math.round(225 * light));
            canvas.drawCircle(sx, sy, size * .29f, ink);
            float rayOpacity = smooth((light - .46f) / .16f);
            if (rayOpacity > 0) {
                ink.setAlpha(Math.round(225 * light * rayOpacity));
                ink.setStrokeWidth(Math.max(1, size * .20f));
                canvas.drawLine(sx - size, sy, sx + size, sy, ink);
                canvas.drawLine(sx, sy - size, sx, sy + size, ink);
            }
        }
        canvas.restoreToCount(layer);
    }

    private void paintFoil(Canvas canvas, BitmapDrawable art, float width, float height) {
        float tilt = Math.abs(reflectionAngle);
        float opacity = Math.max(.12f, (.104f + .39f * smooth(tilt / 18)) * smooth((88 - tilt) / 20) * .58f);
        int layer = canvas.saveLayerAlpha(area, Math.round(255 * opacity));
        paintBand(canvas, rainbow, 76, width * 2.2f, height * 1.45f,
                reflectionAngle / 72 * .48f * width * 1.2f);
        paintBand(canvas, gold, 104, width * 2.8f, height,
                -reflectionAngle / 72 * .60f * width * 1.8f);
        maskBounds.set(area);
        maskBounds.inset(width * .025f, height * .025f);
        maskBounds.offset(0, -4 * getResources().getDisplayMetrics().density);
        ink.setAlpha(255);
        ink.setXfermode(MASK);
        canvas.drawBitmap(art.getBitmap(), null, maskBounds, ink);
        // DST_IN only touches the bitmap rectangle. Clear the surrounding ink.
        ink.setXfermode(null);
        int edge = canvas.save();
        canvas.clipOutRect(maskBounds);
        canvas.drawColor(0, PorterDuff.Mode.CLEAR);
        canvas.restoreToCount(edge);
        canvas.restoreToCount(layer);
    }

    private void paintBand(Canvas canvas, LinearGradient gradient, double angle, float width,
                           float height, float offset) {
        double radians = Math.toRadians(angle - 90);
        float extent = (float) (Math.abs(width * Math.cos(radians)) + Math.abs(height * Math.sin(radians)));
        shaderPose.setScale(extent, 1);
        shaderPose.postRotate((float) Math.toDegrees(radians));
        shaderPose.postTranslate(area.centerX() + offset, area.centerY());
        gradient.setLocalMatrix(shaderPose);
        ink.setShader(gradient);
        ink.setAlpha(255);
        canvas.drawRect(area, ink);
        ink.setShader(null);
    }

    private static float smooth(float input) {
        float t = Math.max(0, Math.min(1, input));
        return t * t * (3 - 2 * t);
    }
}
