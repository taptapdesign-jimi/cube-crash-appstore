package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.Region;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.widget.ScrollView;

/** The embedded iOS Box mask and its scroll-driven, center-weighted edge shadow. */
final class BoxScrollViewport extends FrameLayout {
    private final ScrollView scroll;
    private final Path clip = new Path();
    private final Region hitArea = new Region();
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final float density;
    private Bitmap shadow;

    BoxScrollViewport(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.setOnScrollChangeListener((view, x, y, oldX, oldY) -> invalidate());
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    ScrollView scroll() { return scroll; }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        clip.reset();
        shadow = null;
        if (width <= 0 || height <= 0) {
            hitArea.setEmpty();
            return;
        }
        float curve = Math.min(12 * density, height / 8f);
        clip.moveTo(0, 0);
        clip.quadTo(width / 2f, 2 * curve, width, 0);
        clip.lineTo(width, height - curve);
        clip.quadTo(width / 2f, height + curve, 0, height - curve);
        clip.close();
        hitArea.setPath(clip, new Region(new Rect(0, 0, width, height)));
        shadow = makeShadow(width, curve);
    }

    private Bitmap makeShadow(int width, float curve) {
        Bitmap bitmap = Bitmap.createBitmap(width, (int) Math.ceil(curve + 20 * density), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Path edge = new Path();
        edge.moveTo(0, 4 * density);
        edge.quadTo(width / 2f, 2 * curve + 4 * density, width, 4 * density);
        edge.lineTo(width, -20 * density);
        edge.lineTo(0, -20 * density);
        edge.close();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0x478a5230);
        paint.setMaskFilter(new BlurMaskFilter(5 * density, BlurMaskFilter.Blur.NORMAL));
        canvas.drawPath(edge, paint);
        paint.setMaskFilter(null);
        paint.setShader(new LinearGradient(0, 0, width, 0,
                new int[]{0, 0, 0x6bffffff, 0xffffffff, 0x6bffffff, 0, 0},
                new float[]{0, .14f, .3f, .5f, .7f, .86f, 1}, Shader.TileMode.CLAMP));
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        canvas.drawRect(0, 0, bitmap.getWidth(), bitmap.getHeight(), paint);
        return bitmap;
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        int saved = canvas.save();
        canvas.clipPath(clip);
        super.dispatchDraw(canvas);
        if (shadow != null && scroll.getScrollY() > 0) {
            shadowPaint.setAlpha(Math.round(255 * Math.min(1, scroll.getScrollY() / (12 * density))));
            canvas.drawBitmap(shadow, 0, 0, shadowPaint);
        }
        canvas.restoreToCount(saved);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                && !hitArea.contains((int) event.getX(), (int) event.getY())) return false;
        return super.dispatchTouchEvent(event);
    }
}
