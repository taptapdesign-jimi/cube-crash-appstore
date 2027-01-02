package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;

/** Source wild shimmer for the settled or carried core Magnet face. */
final class BoardMagnetShimmer {
    private static final float UNIT_DIAGONAL = (float) Math.sqrt(.5);
    private static final float[] STOPS = {0, .2f, .4f, .5f, .6f, .8f, 1};
    private static final int[] GRADIENT = {
            0x00ffffff, 0x00ffffff, 0x99ffffff, 0xe6ffffff, 0x99ffffff, 0x00ffffff, 0x00ffffff
    };
    private final Bitmap mask;
    private final BitmapShader face;
    private final LinearGradient stripe = new LinearGradient(-UNIT_DIAGONAL, -UNIT_DIAGONAL,
            UNIT_DIAGONAL, UNIT_DIAGONAL, GRADIENT, STOPS, Shader.TileMode.CLAMP);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix transform = new Matrix();
    private final RectF maskBounds = new RectF();

    BoardMagnetShimmer(Bitmap art) {
        int width = art.getWidth(), height = art.getHeight();
        int[] pixels = new int[width * height];
        art.getPixels(pixels, 0, width, 0, 0, width, height);
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            // Pixi's SpriteMaskFilter uses red times alpha, including translucent edges.
            int alpha = Math.round(Color.red(pixel) * Color.alpha(pixel) / 255f);
            pixels[i] = Color.argb(alpha, 255, 255, 255);
        }
        mask = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888);
        mask.prepareToDraw();
        face = new BitmapShader(mask, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        paint.setShader(new ComposeShader(stripe, face, PorterDuff.Mode.DST_IN));
    }

    void draw(Canvas canvas, RectF bounds, double seconds, int opacity) {
        if (!(seconds > 0) || seconds >= BoardMagnetShimmerMotion.DURATION) return;
        double progress = BoardMagnetShimmerMotion.position(seconds);
        double alpha = BoardMagnetShimmerMotion.alpha(seconds);
        if (!bounds.equals(maskBounds)) {
            maskBounds.set(bounds);
            transform.setScale(bounds.width() / mask.getWidth(), bounds.height() / mask.getHeight());
            transform.postTranslate(bounds.left, bounds.top);
            face.setLocalMatrix(transform);
        }
        // The source captures logical face dimensions (before the scene scale).
        transform.setScale(bounds.width(), bounds.height());
        transform.postTranslate(bounds.centerX() + (float) progress * bounds.width(),
                bounds.centerY() + (float) progress * bounds.height());
        stripe.setLocalMatrix(transform);
        paint.setAlpha((int) Math.round(opacity * alpha));
        canvas.drawRect(bounds, paint);
    }
}
