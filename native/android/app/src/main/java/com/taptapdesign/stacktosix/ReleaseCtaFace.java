package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/** The iOS primary CTA contour and material. Paint once for the button's layout size. */
final class ReleaseCtaFace extends Drawable {
    private static final int RASTER_SCALE = 2;
    private static final float DEPTH = 8.64f;
    private static final float[] FACE_STOPS = {0, .42f, 1};
    private static final float[] GLINT_OPACITY = {0, 0, .62f, .62f, 0, 0, 0, .52f, .52f, 0, 0, 0};
    private static final float[] GLINT_TIMES = {0, .12f, .12f + .04f / 1.3f, .12f + .15f / 1.3f,
            .12f + .20f / 1.3f, .33f, .38f, .38f + .04f / 1.3f, .38f + .15f / 1.3f,
            .38f + .20f / 1.3f, .59f, 1};
    private static final float[] SWEEP_POSITIONS = {-.85f, -.85f, 1.85f, -.85f, -.85f, 1.85f, 1.85f};
    private static final float[] SWEEP_TIMES = {0, .12f, .12f + .20f / 1.3f, .33f, .38f, .38f + .20f / 1.3f, 1};
    private final Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint glintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path silhouette = new Path();
    private final Matrix glintTransform = new Matrix();
    private final Matrix materialTransform = new Matrix();
    private final float density;
    private final boolean drawsShimmer;
    private final Bitmap preparedFace;
    private Bitmap face;
    private LinearGradient glint;
    private int faceWidth, faceHeight;
    private float glintPosition;
    private int glintAlpha;

    ReleaseCtaFace(float density) {
        this(density, false);
    }

    ReleaseCtaFace(float density, boolean drawsShimmer) {
        this(density, drawsShimmer, null);
    }

    ReleaseCtaFace(float density, boolean drawsShimmer, Bitmap preparedFace) {
        this.density = density;
        this.drawsShimmer = drawsShimmer;
        this.preparedFace = preparedFace;
    }

    @Override protected void onBoundsChange(Rect bounds) {
        int width = bounds.width();
        int height = bounds.height();
        if (width <= 0 || height <= 0) {
            face = null;
            imagePaint.setShader(null);
            glint = null;
            return;
        }
        if (face != null && faceWidth == width && faceHeight == height) return;
        face = preparedFace == null ? rasterize(width, height, density) : preparedFace;
        if (face == null) return;
        faceWidth = width;
        faceHeight = height;
        BitmapShader material = new BitmapShader(face, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        materialTransform.setScale(width / (float) face.getWidth(), height / (float) face.getHeight());
        material.setLocalMatrix(materialTransform);
        imagePaint.setShader(material);

        trace(silhouette, width / density, height / density, 0, DEPTH);
        materialTransform.setScale(density, density);
        silhouette.transform(materialTransform);
        if (!drawsShimmer) return;
        float halfBand = width * .81f;
        // NativeCTAShimmer's cream tint is masked by its soft seven-stop band.
        glint = new LinearGradient(-halfBand, 0, halfBand, 0,
                new int[]{0x00ffe1bd, 0x08ffe1bd, 0x31ffe1bd, 0x8cffe1bd, 0x31ffe1bd, 0x08ffe1bd, 0x00ffe1bd},
                new float[]{0, .18f, .38f, .5f, .62f, .82f, 1}, Shader.TileMode.CLAMP);
        glintPaint.setShader(glint);
    }

    void sampleShimmer(long elapsedMs) {
        float phase = (elapsedMs % 10000) / 10000f;
        int alpha = Math.round(255 * ReleaseMotion.idleSample(phase, GLINT_TIMES, GLINT_OPACITY));
        float position = alpha == 0 ? 0 : ReleaseMotion.idleSample(phase, SWEEP_TIMES, SWEEP_POSITIONS);
        if (glintAlpha == alpha && glintPosition == position) return;
        glintAlpha = alpha;
        glintPosition = position;
        invalidateSelf();
    }

    static Drawable bundled(Context context, int resource) {
        BitmapDrawable drawable = (BitmapDrawable) context.getDrawable(resource).mutate();
        drawable.setAntiAlias(true);
        drawable.setFilterBitmap(true);
        drawable.setMipMap(true);
        return drawable;
    }

    /** Render the static material at 2× display pixels for filtered sampling. */
    static Bitmap rasterize(int width, int height, float density) {
        if (Thread.currentThread().isInterrupted()) return null;
        Bitmap result = Bitmap.createBitmap(width * RASTER_SCALE, height * RASTER_SCALE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.scale(density * RASTER_SCALE, density * RASTER_SCALE);
        paintFace(canvas, width / density, height / density);
        result.setHasMipMap(true);
        return Thread.currentThread().isInterrupted() ? null : result;
    }

    private static void paintFace(Canvas canvas, float width, float height) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path contour = new Path();
        int core = tone(239, 147, 106);
        Ramp wall = new Ramp(new float[] {0, .24f, .66f, .81f, 1},
                tone(222, 128, 89), tone(207, 113, 79), tone(211, 123, 87),
                tone(214, 128, 92), tone(203, 115, 82));
        // Extend the material across the outline so the live path is its only alpha edge.
        trace(contour, width, height, 0, DEPTH);
        paint.setColor(wall.at(1));
        paint.setStyle(Paint.Style.FILL_AND_STROKE);
        paint.setStrokeWidth(3);
        paint.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(contour, paint);
        paint.setStyle(Paint.Style.FILL);
        for (int step = 48; step >= 0; step--) {
            if (Thread.currentThread().isInterrupted()) return;
            float t = step / 48f;
            trace(contour, width, height, 0, DEPTH * t);
            paint.setColor(wall.at(t));
            canvas.drawPath(contour, paint);
        }

        float highlightInset = height * .01f + 1;
        float[] shoulder = {0, .65f + highlightInset, 1.35f + highlightInset,
                2.1f + highlightInset, 3.5f + highlightInset, 6.5f};
        int[] shoulderColors = {tone(235, 143, 101), tone(248, 181, 132), tone(255, 205, 157),
                tone(251, 187, 137), tone(244, 163, 115), core};
        Ramp top = new Ramp(shoulder, shoulderColors);
        Ramp bottom = new Ramp(new float[] {0, 1, 2.4f, 4.5f, 5.5f},
                tone(219, 125, 86), tone(224, 129, 89), tone(235, 140, 98), core, core);
        for (int step = 0; step <= 60; step++) {
            if (Thread.currentThread().isInterrupted()) return;
            float inset = step / 8f;
            trace(contour, width, height, inset, 0);
            paint.setShader(new LinearGradient(1, 1, 1, height - 1 - DEPTH,
                    new int[] {top.at(inset), core, bottom.at(inset)}, FACE_STOPS, Shader.TileMode.CLAMP));
            canvas.drawPath(contour, paint);
            int left = top.at(Math.max(0, inset - 1));
            paint.setShader(new LinearGradient(1, 0, 15, 0,
                    (left & 0x00ffffff) | 0xb3000000, left & 0x00ffffff, Shader.TileMode.CLAMP));
            canvas.drawPath(contour, paint);
        }
    }

    private static void trace(Path path, float width, float height, float inset, float depth) {
        float origin = 1 + inset;
        float w = width - 2 * origin;
        float h = height - 2 * origin - DEPTH;
        path.rewind();
        path.moveTo(origin + .135f * w, origin + .025f * h);
        path.cubicTo(origin + .35f * w, origin - .012f * h, origin + .66f * w, origin + .002f * h,
                origin + .862f * w, origin + .022f * h);
        path.cubicTo(origin + .963f * w, origin + .022f * h, origin + .994f * w, origin + .105f * h,
                origin + .993f * w, origin + .39f * h);
        path.cubicTo(origin + 1.001f * w, origin + .77f * h + .5f * depth,
                origin + .979f * w, origin + .927f * h + depth, origin + .864f * w, origin + .953f * h + depth);
        path.cubicTo(origin + .685f * w, origin + 1.007f * h + depth,
                origin + .309f * w, origin + 1.009f * h + depth, origin + .132f * w, origin + .956f * h + depth);
        path.cubicTo(origin + .023f * w, origin + .941f * h + depth,
                origin + .002f * w, origin + .785f * h + .5f * depth, origin + .008f * w, origin + .49f * h);
        path.cubicTo(origin + .009f * w, origin + .177f * h, origin + .037f * w, origin + .042f * h,
                origin + .135f * w, origin + .025f * h);
        path.close();
    }

    private static int tone(int red, int green, int blue) {
        return Color.rgb(channel(red, 239, 238), channel(green, 147, 129), channel(blue, 106, 88));
    }

    private static int channel(int value, int reference, int target) {
        return Math.round(value <= reference ? target * value / (float) reference
                : target + (255 - target) * (value - reference) / (float) (255 - reference));
    }

    private record Ramp(float[] stops, int... colors) {
        int at(float position) {
            for (int i = 1; i < stops.length; i++) {
                if (position <= stops[i]) {
                    float t = (position - stops[i - 1]) / (stops[i] - stops[i - 1]);
                    int start = colors[i - 1];
                    int end = colors[i];
                    return Color.rgb(Math.round(ForestDragMotion.mix(Color.red(start), Color.red(end), t)),
                            Math.round(ForestDragMotion.mix(Color.green(start), Color.green(end), t)),
                            Math.round(ForestDragMotion.mix(Color.blue(start), Color.blue(end), t)));
                }
            }
            return colors[colors.length - 1];
        }
    }

    @Override public void draw(Canvas canvas) {
        if (face == null) return;
        Rect bounds = getBounds();
        int saved = canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.drawPath(silhouette, imagePaint);
        if (glint != null && glintAlpha > 0) {
            glintTransform.setRotate(-20);
            glintTransform.postTranslate(glintPosition * bounds.width(), bounds.height() / 2f);
            glint.setLocalMatrix(glintTransform);
            glintPaint.setAlpha(glintAlpha * imagePaint.getAlpha() / 255);
            canvas.drawPath(silhouette, glintPaint);
        }
        canvas.restoreToCount(saved);
    }

    @Override public void setAlpha(int alpha) { imagePaint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { imagePaint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
