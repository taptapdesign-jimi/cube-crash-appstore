package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;

/** Face-local gold and diffraction bands sampled by the World card's existing clocks. */
final class JourneyLegendaryCardFace extends ImageView {
    private static final long IDLE_DURATION_MS = 6800;
    private static final float IDLE_FADE_IN_MS = 740;
    private static final float IDLE_FADE_OUT_MS = 540;
    private static final float IDLE_OPACITY_SCALE = .54f;
    private static final float IDLE_BAND_WIDTH = .62f;
    private static final float[] IDLE_ANGLES = {0, -21.6f, 0, 21.6f, 0};
    private static final PathInterpolator IDLE_EASE = new PathInterpolator(.22f, 1, .36f, 1);
    private static final float[] GOLD_STOPS = {.16f, .32f, .43f, .50f, .60f, .67f, .82f};
    private static final float[] RAINBOW_STOPS = {.08f, .24f, .37f, .49f, .61f, .73f, .91f};
    private static final int[] GOLD = {0x00ffc545, 0x29ffcc70, 0x70fff9da, 0x61fffff8,
            0x38ffd580, 0x24ffbe56, 0x00ffc545};
    private static final int[] RAINBOW = {0x0080e0ff, 0x5280e0ff, 0x52a98bff, 0x5cff89d3,
            0x3bffe874, 0x577cffbe, 0x0080e0ff};

    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix bandTransform = new Matrix();
    private final RectF artwork = new RectF();
    private final LinearGradient gold = gradient(GOLD, GOLD_STOPS);
    private final LinearGradient rainbow = gradient(RAINBOW, RAINBOW_STOPS);
    private final LinearGradient idleGold = gradient(strengthen(GOLD), GOLD_STOPS);
    private final LinearGradient idleRainbow = gradient(strengthen(RAINBOW), RAINBOW_STOPS);
    private boolean idle;
    private float opacity, goldShift, rainbowShift;

    JourneyLegendaryCardFace(Context context) {
        super(context);
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    void sampleIdle(long elapsed) {
        if (elapsed >= IDLE_DURATION_MS) {
            clearFoil();
            return;
        }
        float phase = elapsed * 4f / IDLE_DURATION_MS;
        int segment = Math.min(3, (int) phase);
        float mix = IDLE_EASE.getInterpolation(phase - segment);
        float from = IDLE_ANGLES[segment], to = IDLE_ANGLES[segment + 1];
        // Keep the first settled frame clear and avoid a visible cut at either end.
        float fade = JourneyStageCardMotion.smooth(elapsed / IDLE_FADE_IN_MS)
                * JourneyStageCardMotion.smooth((IDLE_DURATION_MS - elapsed) / IDLE_FADE_OUT_MS);
        paintReflection(JourneyStageCardMotion.mix(from, to, mix),
                JourneyStageCardMotion.mix(idleOpacity(from), idleOpacity(to), mix) * fade, true);
    }

    void sampleDrag(float degrees) {
        float angle = degrees % 360;
        if (angle > 180) angle -= 360;
        if (angle < -180) angle += 360;
        paintReflection(angle, reflectionOpacity(angle), false);
    }

    void clearFoil() {
        if (opacity == 0) return;
        opacity = 0;
        invalidate();
    }

    private void paintReflection(float angle, float alpha, boolean auto) {
        if (alpha <= 0) {
            clearFoil();
            return;
        }
        opacity = alpha;
        idle = auto;
        goldShift = -angle / 72 * .60f * 1.8f;
        rainbowShift = angle / 72 * .48f * 1.2f;
        invalidate();
    }

    private static float idleOpacity(float angle) {
        return Math.max(.13f, reflectionOpacity(angle) * .68f)
                * (angle < 0 ? 1.12f : 1) * IDLE_OPACITY_SCALE;
    }

    private static float reflectionOpacity(float angle) {
        float magnitude = Math.abs(angle);
        if (magnitude >= 88) return 0;
        return (.104f + .39f * JourneyStageCardMotion.smooth(magnitude / 18))
                * JourneyStageCardMotion.smooth((88 - magnitude) / 20);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (opacity == 0 || !(getDrawable() instanceof BitmapDrawable drawable)) return;

        artwork.set(drawable.getBounds());
        getImageMatrix().mapRect(artwork);
        float width = artwork.width(), height = artwork.height();
        if (width <= 0 || height <= 0) return;
        int clip = canvas.save();
        canvas.clipRect(artwork);
        int coat = canvas.saveLayerAlpha(artwork, Math.round(255 * opacity));
        paintBand(canvas, idle ? idleRainbow : rainbow,
                artwork.left + (-.6f + rainbowShift) * width, artwork.top - .225f * height,
                2.2f * width, 1.45f * height, .62f, .38f);
        paintBand(canvas, idle ? idleGold : gold,
                artwork.left + (-.9f + goldShift) * width, artwork.top,
                2.8f * width, height, .38f, .62f);
        int image = canvas.save();
        canvas.concat(getImageMatrix());
        canvas.drawBitmap(drawable.getBitmap(), null, drawable.getBounds(), mask);
        canvas.restoreToCount(image);
        canvas.restoreToCount(coat);
        canvas.restoreToCount(clip);
    }

    private void paintBand(Canvas canvas, LinearGradient gradient, float x, float y,
                           float width, float height, float fromY, float toY) {
        float dy = (toY - fromY) * height;
        if (idle) {
            // Compress around the moving band center, keeping the diagonal and sweep path.
            float inset = (1 - IDLE_BAND_WIDTH) * .5f;
            x += width * inset;
            y += dy * inset;
            width *= IDLE_BAND_WIDTH;
            dy *= IDLE_BAND_WIDTH;
        }
        bandTransform.setScale((float) Math.hypot(width, dy), 1);
        bandTransform.postRotate((float) Math.toDegrees(Math.atan2(dy, width)));
        bandTransform.postTranslate(x, y + fromY * height);
        gradient.setLocalMatrix(bandTransform);
        band.setShader(gradient);
        canvas.drawRect(artwork, band);
    }

    private static LinearGradient gradient(int[] colors, float[] stops) {
        return new LinearGradient(0, 0, 1, 0, colors, stops, Shader.TileMode.CLAMP);
    }

    private static int[] strengthen(int[] input) {
        int[] output = new int[input.length];
        for (int i = 0; i < input.length; i++) {
            int color = input[i];
            int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
            float luminance = .213f * r + .715f * g + .072f * b;
            output[i] = Color.argb(Color.alpha(color), stronger(r, luminance),
                    stronger(g, luminance), stronger(b, luminance));
        }
        return output;
    }

    private static int stronger(int channel, float luminance) {
        return Math.round(255 * JourneyStageCardMotion.clamp(
                ((luminance + 1.72f * (channel - luminance)) / 255 - .5f) * 1.06f + .5f));
    }
}
