package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

/** Visible-body layout and floor plane shared by Backpack and Box detail cards. */
class CollectionDetailArtwork extends ImageView {
    record Paper(int width, int contentWidth, float unit, float density) {
        static Paper fit(int width, int height, float density) {
            boolean tablet = width >= 600 * density && height >= 850 * density && height > width;
            float unit = density * (tablet ? 1.4f : 1);
            int content = tablet ? Math.round(310 * unit)
                    : Math.max(1, Math.min(Math.round(390 * density), width - Math.round(80 * density)));
            return new Paper(Math.round(content * (tablet ? 1.2f : 1)), content, unit, density);
        }
    }

    record Layout(int top, int height, int cardHeight) { }

    private final String identity;
    private final String artworkId;
    private final Drawable fallback;
    private final Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF fallbackInk;
    private final float aspect;
    private final float density;
    private RectF liveInk;
    private BoardWildArtwork measuredArtwork;
    private float bodyHeight, envelopeHeight, projection;
    private Bitmap shadowRaster;
    private int rasterWidth, rasterHeight;
    private final RectF shadowDestination = new RectF();

    CollectionDetailArtwork(Context context, String identity, Drawable fallback) {
        super(context);
        this.identity = identity;
        this.artworkId = switch (identity) {
            case "wild-star" -> "wild";
            case "tnt" -> "wild-tnt";
            default -> identity;
        };
        this.fallback = fallback == null || fallback.getConstantState() == null ? fallback
                : fallback.getConstantState().newDrawable(getResources()).mutate();
        density = getResources().getDisplayMetrics().density;
        aspect = fallback == null ? 1 : (float) Math.max(1, fallback.getIntrinsicWidth())
                / Math.max(1, fallback.getIntrinsicHeight());
        fallbackInk = fallback instanceof BitmapDrawable bitmap
                ? BoxPreviewLayout.measureVisibleBounds(bitmap.getBitmap()) : new RectF(0, 0, 1, 1);
        shadowPaint.setFilterBitmap(true);
    }

    String artworkId() { return artworkId; }

    Layout layout(Paper paper, int copyBottom, int viewportHeight, int safeInsets) {
        float artScale = switch (identity) {
            case "cubero" -> 1.33f;
            case "wild-magnet" -> .8f;
            case "laser-gun" -> 1.15f;
            case "wild-juice", "fish", "beach-ball", "bottle", "coconut", "kite" -> .9f;
            default -> 1;
        };
        float offset = switch (identity) {
            case "beach-ball" -> -32;
            case "wild-star" -> -24;
            case "spaceship" -> -16;
            default -> 0;
        };
        float bottom = 96 * paper.unit();
        float gap = 48 * paper.unit();
        projection = paper.unit() / density;
        float space = Math.max(1, viewportHeight - safeInsets - 40 * paper.unit() - copyBottom - gap - bottom);
        // Alpha union of all 84 original Ball sheet cells (rows 4…205 vs. rest rows 17…145).
        float envelopeRatio = identity.equals("beach-ball") ? 202f / 129 : 1;
        float widthCap = paper.contentWidth() / aspect * (350f / 390) * artScale;
        bodyHeight = Math.min(Math.min(180 * paper.unit() * artScale, space / envelopeRatio),
                widthCap * fallbackInk.height());
        envelopeHeight = bodyHeight * envelopeRatio;
        int top = Math.round(copyBottom + gap + offset * paper.unit());
        int height = Math.round(envelopeHeight + bottom);
        return new Layout(top, height, top + height);
    }

    void paintArtwork(Canvas canvas, BoardWildArtwork artwork, double seconds, boolean animated) {
        if (bodyHeight <= 0) return;
        if (artwork != measuredArtwork && artwork != null && artwork.motionPreparationComplete(artworkId())) {
            liveInk = measureLiveArtwork(artwork);
            measuredArtwork = artwork;
        }
        boolean live = artwork != null && artwork == measuredArtwork && liveInk != null;
        float center = getWidth() / 2f;
        float floor = envelopeHeight;
        float bodyCenter = identity.equals("beach-ball") ? bodyHeight * (13f / 129 + .5f) : bodyHeight / 2;
        float lift = animated && live ? selectedLift(seconds) * density * projection : 0;
        float shift = animated && live && identity.equals("bloob-ball")
                ? (float) (2.4 * Math.sin(seconds * 2 * Math.PI / 3.8)) * density * projection : 0;
        float scale = live ? bodyHeight / liveInk.height() : 1;
        float bodyWidth = live ? liveInk.width() * scale
                : bodyHeight * aspect * fallbackInk.width() / fallbackInk.height();
        paintShadow(canvas, center + shift, floor, bodyWidth, lift, animated ? seconds : 6);
        int artworkCanvas = canvas.save();
        transformArtwork(canvas, center + shift, bodyCenter - lift);
        if (live) {
            int saved = canvas.save();
            canvas.translate(center + shift, bodyCenter - lift);
            canvas.rotate(animated ? selectedTilt(seconds) : 0);
            canvas.translate(-liveInk.centerX() * scale, -liveInk.centerY() * scale);
            artwork.drawCollection(canvas, imagePaint, artworkId, 128 * scale, seconds, animated);
            canvas.restoreToCount(saved);
        } else if (fallback != null) {
            float height = bodyHeight / fallbackInk.height();
            float width = height * aspect;
            int saved = canvas.save();
            canvas.translate(center - fallbackInk.centerX() * width, bodyCenter - fallbackInk.centerY() * height);
            fallback.setBounds(0, 0, Math.round(width), Math.round(height));
            fallback.draw(canvas);
            canvas.restoreToCount(saved);
        }
        canvas.restoreToCount(artworkCanvas);
    }

    protected void transformArtwork(Canvas canvas, float x, float y) {}

    private RectF measureLiveArtwork(BoardWildArtwork artwork) {
        Bitmap sample = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(sample);
            canvas.translate(128, 128);
            boolean includesIdleFrame = !identity.equals("honey") && !identity.equals("kanta");
            if (!artwork.drawCollection(canvas, imagePaint, artworkId, 128, 0, includesIdleFrame)) return null;
            RectF ink = BoxPreviewLayout.measureVisibleBounds(sample);
            return new RectF(ink.left * 256 - 128, ink.top * 256 - 128,
                    ink.right * 256 - 128, ink.bottom * 256 - 128);
        } finally {
            sample.recycle();
        }
    }

    private float selectedLift(double seconds) {
        return switch (identity) {
            case "laser-gun", "kanta", "tnt", "wild-magnet", "bottle", "kite" ->
                    (float) (10 * (1 - Math.cos(seconds * 2 * Math.PI / 3.6)));
            case "bloob-ball" -> (float) (12 * (1 - Math.cos(seconds * 2 * Math.PI / 3.8)));
            case "honey", "spaceship" -> (float) (8 * Math.pow(
                    Math.sin(Math.PI * Math.min(1, (seconds % 2.32) / .52)), 2));
            default -> 0;
        };
    }

    private float selectedTilt(double seconds) {
        float sway = (float) Math.sin(seconds * 2 * Math.PI / 3.6);
        return switch (identity) {
            case "laser-gun" -> -20 - 3.15f * sway - 1.05f * sway * sway;
            case "kanta", "tnt", "wild-magnet", "bottle", "kite" -> -14 * sway;
            case "bloob-ball" -> (float) (-5 * Math.sin(seconds * 2 * Math.PI / 3.8));
            default -> 0;
        };
    }

    private void paintShadow(Canvas canvas, float x, float floor, float bodyWidth, float lift, double seconds) {
        float width = 228f * getWidth() / 342;
        float height = width / 1.11f * .15f;
        float footprint = switch (identity) {
            case "kanta" -> bodyWidth * 1.595f;
            case "wild-star" -> width * .81f;
            case "spaceship" -> width * .96f;
            case "bottle", "tnt", "wild-magnet", "baloon" -> width * .476f;
            case "bloob-ball" -> width * .85f;
            case "beach-ball", "wild-juice", "robo-cube" -> width * .8f;
            default -> width;
        };
        float unit = density * projection;
        floor += switch (identity) {
            case "fish", "spaceship", "bee", "flower", "laser-gun" -> 8 * unit + height / 2;
            case "honey", "kanta" -> -4 * unit;
            case "bloob-ball" -> 16 * unit;
            default -> 0;
        };
        float proximity = Math.max(.4f, 32 * unit / (32 * unit + lift));
        float motion = switch (identity) {
            case "kanta" -> .5f;
            case "bloob-ball" -> .7f;
            case "laser-gun" -> .9f;
            default -> 1;
        };
        float strength = switch (identity) {
            case "kanta" -> .5f;
            case "bloob-ball", "laser-gun" -> .65f;
            default -> 1;
        };
        float shrink = 1 + (proximity - 1) * motion;
        float alpha = 1 + (.5f + (proximity - .4f) / .7f * .5f - 1) * strength;
        float scaleX = shrink, scaleY = shrink;
        if (identity.equals("wild-juice") || identity.equals("barell")) {
            float contact = Math.max(0, Math.min(1, (proximity - .4f) / .6f));
            scaleX *= 1 - .2f * contact * contact * (3 - 2 * contact);
        }
        if (identity.equals("kite")) {
            float pulse = seconds < 6 ? (float) Math.pow(Math.sin(Math.PI * seconds / 3), 2) : 0;
            scaleX = 1 + .04f * pulse;
            scaleY = 1 + .03f * pulse;
            alpha = .92f + .06f * pulse;
        }
        int shadowWidth = Math.max(1, Math.round(footprint / unit));
        int shadowHeight = Math.max(1, Math.round(height / unit));
        if (shadowRaster == null || rasterWidth != shadowWidth || rasterHeight != shadowHeight) {
            rasterWidth = shadowWidth;
            rasterHeight = shadowHeight;
            shadowRaster = CollectionGroundShadow.raster(shadowWidth, shadowHeight);
        }
        float rx = shadowRaster.getWidth() * unit * scaleX / 2;
        float ry = shadowRaster.getHeight() * unit * scaleY / 2;
        shadowDestination.set(x - rx, floor - ry, x + rx, floor + ry);
        shadowPaint.setAlpha(Math.round(255 * alpha));
        canvas.drawBitmap(shadowRaster, null, shadowDestination, shadowPaint);
    }
}
