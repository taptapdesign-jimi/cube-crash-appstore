package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** One continuous paper texture underneath the card body and animated Close tab. */
final class BackpackModalPaper extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body = new Path();
    private final Path tab = new Path();
    private final Path silhouette = new Path();
    private final RectF tabBounds = new RectF();
    private final Matrix transform = new Matrix();
    private final Bitmap texture;
    private final View close;
    private final float density;
    private final boolean story;
    private final boolean archedBottom;
    private int paperTop;

    BackpackModalPaper(Context context, Bitmap texture, View close) {
        this(context, texture, close, false);
    }

    BackpackModalPaper(Context context, Bitmap texture, View close, boolean story) {
        this(context, texture, close, story, !story);
    }

    BackpackModalPaper(Context context, Bitmap texture, View close, boolean story, boolean archedBottom) {
        super(context);
        this.texture = texture;
        this.close = close;
        this.story = story;
        this.archedBottom = archedBottom;
        density = getResources().getDisplayMetrics().density;
        ink.setShader(new BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        shadow.setColor(0x20b89076);
        shadow.setShadowLayer((story ? 16.8f : 14) * density, 0, (story ? 13 : 9) * density,
                story ? 0x99b99177 : 0x66b89076);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        fitPaper(width, height);
    }

    void setPaperTop(int top) {
        if (top == paperTop) return;
        paperTop = top;
        fitPaper(getWidth(), getHeight());
    }

    private void fitPaper(int width, int height) {
        if (width <= 0 || height <= paperTop) return;
        float corner = 39 * density;
        body.reset();
        if (!archedBottom) {
            body.addRoundRect(0, paperTop, width, height, corner, corner, Path.Direction.CW);
        } else {
            float sag = 14.112f * width / 390;
            body.moveTo(corner, 0);
            body.lineTo(width - corner, 0);
            body.quadTo(width, 0, width, corner);
            body.lineTo(width, height - corner - sag);
            body.quadTo(width, height - sag, width - corner, height - sag);
            body.quadTo(width / 2f, height + sag, corner, height - sag);
            body.quadTo(0, height - sag, 0, height - corner - sag);
            body.lineTo(0, corner);
            body.quadTo(0, 0, corner, 0);
            body.close();
        }
        float textureUnit = story ? 1 : density;
        float inset = Math.min(28 * textureUnit, Math.min(texture.getWidth(), texture.getHeight()) * .075f);
        float usableWidth = texture.getWidth() - 2 * inset - 16 * textureUnit;
        float usableHeight = texture.getHeight() - 2 * inset - 12 * textureUnit;
        float scale = Math.max(width / usableWidth, (height - paperTop + 14 * density) / usableHeight);
        transform.reset();
        transform.setScale(scale, scale);
        transform.postTranslate((width - texture.getWidth() * scale) / 2,
                paperTop - (inset + 11 * textureUnit) * scale);
        ink.getShader().setLocalMatrix(transform);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        drawPaper(canvas);
    }

    void drawPaper(Canvas canvas) {
        if (close.getParent() instanceof JourneyCloseControl owner) {
            drawJoinedControl(canvas, owner);
            return;
        }
        canvas.drawPath(body, shadow);
        if (close.getScaleX() > 0) {
            tab.reset();
            tabBounds.set(0, 0, close.getWidth(), close.getHeight());
            tab.addRoundRect(tabBounds, 16 * density, 16 * density, Path.Direction.CW);
            transform.set(close.getMatrix());
            transform.postTranslate(close.getLeft(), close.getTop());
            tab.transform(transform);
            silhouette.rewind();
            silhouette.addPath(body);
            silhouette.addPath(tab);
            canvas.drawPath(silhouette, ink);
        } else {
            canvas.drawPath(body, ink);
        }
    }

    private void drawJoinedControl(Canvas canvas, JourneyCloseControl owner) {
        if (owner.getAlpha() <= 0 || owner.getScaleX() <= 0) {
            canvas.drawPath(body, shadow);
            canvas.drawPath(body, ink);
            return;
        }
        tab.reset();
        float radius = 16f * close.getWidth() / 52;
        tabBounds.set(0, 0, close.getWidth(), close.getHeight());
        tab.addRoundRect(tabBounds, radius, radius, Path.Direction.CW);
        transform.set(close.getMatrix());
        transform.postTranslate(close.getLeft(), close.getTop());
        transform.postConcat(owner.getMatrix());
        transform.postTranslate(owner.getLeft(), owner.getTop());
        tab.transform(transform);
        silhouette.rewind();
        silhouette.addPath(body);
        if (owner.getAlpha() >= 1) {
            silhouette.addPath(tab);
            canvas.drawPath(silhouette, shadow);
            canvas.drawPath(silhouette, ink);
        } else {
            canvas.drawPath(body, shadow);
            canvas.drawPath(body, ink);
            tab.op(body, Path.Op.DIFFERENCE);
            ink.setAlpha(Math.round(owner.getAlpha() * 255));
            canvas.drawPath(tab, ink);
            ink.setAlpha(255);
        }
    }
}
