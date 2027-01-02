package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;

/** The same original texture, projection and tint as NativeAppPaperSurface. */
final class AppPaperSurface extends View {
    private static final int WARM = 0xfffcecdf;
    private final Bitmap texture;
    private final boolean canonical;
    private final Paint gradient = new Paint();
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF textureFrame = new RectF();

    AppPaperSurface(Context context) {
        this(context, R.drawable.result_canonical_paper, 1, true);
    }

    static AppPaperSurface textureOnly(Context context, float opacity) {
        return new AppPaperSurface(context, R.drawable.paper, opacity, false);
    }

    private AppPaperSurface(Context context, int resource, float opacity, boolean canonical) {
        super(context);
        this.canonical = canonical;
        texture = ((BitmapDrawable) context.getDrawable(resource)).getBitmap();
        ink.setAlpha(Math.round(opacity * 255));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    static void fitTexture(RectF frame, Bitmap texture, int width, int height, float density) {
        // Match NativeAppPaperSurface: top aligned, centered, proportional, with 24dp below the viewport.
        float scale = Math.max(width / (float) texture.getWidth(),
                (height + 24 * density) / texture.getHeight());
        float halfWidth = texture.getWidth() * scale / 2;
        frame.set(width / 2f - halfWidth, 0, width / 2f + halfWidth, texture.getHeight() * scale);
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        if (width <= 0 || height <= 0) return;
        if (canonical) {
            gradient.setShader(new LinearGradient(0, 0, 0, height,
                    new int[]{getContext().getColor(R.color.app_paper_base), WARM, WARM}, new float[]{0, .6f, 1}, Shader.TileMode.CLAMP));
        }
        fitTexture(textureFrame, texture, width, height, getResources().getDisplayMetrics().density);
    }

    @Override protected void onDraw(Canvas canvas) {
        int saved = canvas.save();
        canvas.clipRect(0, 0, getWidth(), getHeight());
        if (canonical) canvas.drawRect(0, 0, getWidth(), getHeight(), gradient);
        canvas.drawBitmap(texture, null, textureFrame, ink);
        if (canonical) canvas.drawColor(0x66f3eee8);
        canvas.restoreToCount(saved);
    }
}
