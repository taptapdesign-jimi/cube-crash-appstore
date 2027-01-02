package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.WeakHashMap;

/** The iOS crate cell artwork envelope, shared by both Arcade Box grids. */
final class BoxPreviewLayout {
    private static final float REFERENCE_HOLDER = 153f;
    private static final WeakHashMap<Bitmap, RectF> barrelBounds = new WeakHashMap<>();

    private BoxPreviewLayout() {}

    static void apply(ImageView artwork, String id, int holderSide, FrameLayout.LayoutParams position) {
        float iconScale = switch (id) {
            case "wild-magnet" -> .8f;
            case "tnt", "mushroom" -> .95f;
            case "barell" -> .855f;
            case "honey", "bloob-ball" -> .85f;
            case "wild-star", "wild-juice", "beach-ball" -> .9f;
            default -> 1f;
        };
        float envelope = (id.equals("laser-gun") ? 144f : 120f) * holderSide / REFERENCE_HOLDER;
        float width = envelope * iconScale;
        float height = width;
        int offsetX = 0;
        int offsetY = 0;
        if (id.equals("barell") && artwork.getDrawable() instanceof BitmapDrawable drawable) {
            Bitmap bitmap = drawable.getBitmap();
            RectF visible = barrelBounds.computeIfAbsent(bitmap, BoxPreviewLayout::measureVisibleBounds);
            height /= visible.height();
            width = height * bitmap.getWidth() / bitmap.getHeight();
            offsetX = Math.round((.5f - visible.centerX()) * width);
            offsetY = Math.round((.5f - visible.centerY()) * height);
        }
        position.width = Math.max(1, Math.round(width));
        position.height = Math.max(1, Math.round(height));
        position.leftMargin = Math.max(0, offsetX);
        position.rightMargin = Math.max(0, -offsetX);
        position.topMargin = Math.max(0, offsetY);
        position.bottomMargin = Math.max(0, -offsetY);
    }

    static RectF measureVisibleBounds(Bitmap source) {
        float scale = Math.min(1f, 256f / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) (source.getWidth() * scale));
        int height = Math.max(1, (int) (source.getHeight() * scale));
        Bitmap sample = Bitmap.createScaledBitmap(source, width, height, true);
        int[] pixels = new int[width * height];
        sample.getPixels(pixels, 0, width, 0, 0, width, height);
        if (sample != source) sample.recycle();
        int left = width, top = height, right = -1, bottom = -1;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if ((pixels[y * width + x] >>> 24) > 8) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = y;
                }
            }
        }
        if (bottom < 0) return new RectF(0, 0, 1, 1);
        return new RectF((float) left / width, (float) top / height,
                (right + 1f) / width, (bottom + 1f) / height);
    }
}
