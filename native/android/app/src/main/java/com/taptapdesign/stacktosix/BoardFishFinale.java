package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

/** Android sampler for NativeFishFinaleMotion, using the original swimmer sheet. */
final class BoardFishFinale {
    static final String SHEET = "assets/shop/fish/fish.svg";
    static final String FACE = "assets/shop/fish/fish.png";
    static final double DURATION = 2.4;
    private static final double WIDTH = 272.0 * 128 / 224 * .975;
    private static final double HEIGHT = 280.0 * 128 / 224 * .975;

    private final double x, y, endX, endY, direction;
    private final Rect frame = new Rect();
    private final RectF ink = new RectF();

    BoardFishFinale(double x, double y, double viewportWidth, double viewportHeight) {
        this.x = x;
        this.y = y;
        direction = x <= viewportWidth / 2 ? 1 : -1;
        endX = direction == 1 ? viewportWidth + WIDTH / 2 + 24 : -WIDTH / 2 - 24;
        endY = y <= viewportHeight / 2 ? viewportHeight + HEIGHT / 2 + 24 : -HEIGHT / 2 - 24;
    }

    void draw(Canvas canvas, Paint paint, Bitmap atlas, Bitmap fallback, double time) {
        if (time >= DURATION || (atlas == null && fallback == null)) return;
        double p = time / DURATION;
        double before = Math.max(0, p - .002), after = Math.min(1, p + .002);
        double dx = (endX - x) * (curve(after, .20, .72) - curve(before, .20, .72));
        double dy = (endY - y) * (curve(after, .08, .90) - curve(before, .08, .90));
        double heading = Math.toDegrees(Math.atan2(dy, dx));
        double relative = direction == 1 ? heading : heading >= 0 ? heading - 180 : heading + 180;
        double pulse = Math.sin(time * Math.PI * 2 / .5625) * .035 * Math.sin(Math.PI * p);
        float scale = (float) Math.max(.18, .18 + .82 * ForestDragMotion.backOut((float) (time / .22), 1.70158f) + pulse);
        int saved = canvas.save();
        canvas.translate((float) (x + (endX - x) * curve(p, .20, .72)),
                (float) (y + (endY - y) * curve(p, .08, .90)));
        canvas.rotate((float) Math.max(-20, Math.min(20, relative * .55 + pulse * 55)));
        canvas.scale((float) direction * scale, scale);
        paint.setAlpha((int) Math.round(255 * Math.min(1, (DURATION - time) / .12)));
        if (atlas != null) {
            int index = (int) (time * 128) % 72;
            int left = index % 9 * 224, top = index / 9 * 224;
            frame.set(left, top, left + 224, top + 224);
            float pixelScale = (float) (128.0 / 224 * .975);
            // The original swimmer movie uses the SVG body tracks at 2x.
            // Retain their 137×112 pivot relative to the centered 224-pixel cell.
            BoardWildArtwork.Pose body = BoardWildMotion.fish(time * 2);
            canvas.translate(body.x() * .975f + 25 * pixelScale, body.y() * .975f);
            canvas.rotate(body.rotation());
            canvas.scale(body.scaleX(), body.scaleY());
            canvas.translate(-25 * pixelScale, 0);
            float half = 112 * pixelScale;
            ink.set(-half, -half, half, half);
            canvas.drawBitmap(atlas, frame, ink, paint);
        } else {
            float halfW = (float) WIDTH / 2;
            float halfH = halfW * fallback.getHeight() / fallback.getWidth();
            ink.set(-halfW, -halfH, halfW, halfH);
            canvas.drawBitmap(fallback, null, ink, paint);
        }
        paint.setAlpha(255);
        canvas.restoreToCount(saved);
    }

    private static double curve(double t, double a, double b) {
        double r = 1 - t;
        return 3 * r * r * t * a + 3 * r * t * t * b + t * t * t;
    }
}
