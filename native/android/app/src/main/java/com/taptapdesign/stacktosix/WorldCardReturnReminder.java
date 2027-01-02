package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.ImageView;

import static com.taptapdesign.stacktosix.JourneyStageCardMotion.*;

final class WorldCardReturnReminder extends View {
    private static final float LAUNCH_MS = 180;
    private static final float TRAVEL_MS = 520;
    private static final float LAND_MS = 790;
    static final int DURATION_MS = (int) (LAUNCH_MS + TRAVEL_MS + LAND_MS);

    private static final float[][] LAUNCH = {
            {0, 1, 1, 0}, {.28f, 1.035f, .965f, 1.5f}, {.68f, .96f, 1.105f, -7.92f}, {1, 1, 1, 0}
    };
    private static final float[][] TRAVEL = {
            {0, 1, 1, 0}, {.08f, 1.035f, .965f, 0}, {.22f, .96f, 1.105f, 0}, {.42f, 1, 1, 0},
            {.58f, 1, 1, 0}, {.78f, .96f, 1.105f, 0}, {.92f, 1.075f, .94f, 0}, {1, 1, 1, 0}
    };
    private static final float[][] LAND = {
            {0, 1, 1, 0}, {100 / LAND_MS, 1.077f, .923f, 1.5f}, {300 / LAND_MS, .912f, 1.231f, -11},
            {430 / LAND_MS, 1.165f, .868f, 1}, {570 / LAND_MS, .967f, 1.055f, -2.5f}, {1, 1, 1, 0}
    };

    private final ImageView resident;
    private final Bitmap front;
    private final Bitmap back;
    private final RectF origin;
    private final RectF apex;
    private final float density;
    private final float dx;
    private final float dy;
    private final float distance;
    private final RectF frontFit = new RectF();
    private final RectF backFit = new RectF();
    private final RectF projectedFit = new RectF();
    private final Matrix projection = new Matrix();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final float[] corners = new float[8];
    private final float[] sourceCorners;
    private final float[] squash = new float[3];
    private float elapsed;

    WorldCardReturnReminder(Context context, ImageView resident, Bitmap front, Bitmap back,
                            RectF origin, RectF apex) {
        super(context);
        this.resident = resident;
        this.front = front;
        this.back = back;
        this.origin = origin;
        this.apex = apex;
        density = getResources().getDisplayMetrics().density;
        dx = apex.centerX() - origin.centerX();
        dy = apex.centerY() - origin.centerY();
        distance = (float) Math.hypot(dx, dy);
        float width = origin.width();
        float height = origin.height();
        sourceCorners = new float[] {0, 0, width, 0, width, height, 0, height};
        fit(frontFit, front, width, height);
        fit(backFit, back, width, height);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private static void fit(RectF bounds, Bitmap image, float width, float height) {
        float scale = Math.min(width / image.getWidth(), height / image.getHeight());
        float imageWidth = image.getWidth() * scale;
        float imageHeight = image.getHeight() * scale;
        bounds.set((width - imageWidth) / 2, (height - imageHeight) / 2,
                (width + imageWidth) / 2, (height + imageHeight) / 2);
    }

    void paint(float milliseconds) {
        elapsed = milliseconds;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cycle = clamp((elapsed - LAUNCH_MS) / TRAVEL_MS);
        float leg = smooth(1 - Math.abs(2 * cycle - 1));
        float angle = -360 * smooth(cycle);
        float width = origin.width();
        float height = origin.height();
        float scaleX = mix(1, apex.width() / width, leg);
        float scaleY = mix(1, apex.height() / height, leg);
        if (!projectCorners(angle, width, height, density, scaleX, 900, corners)) return;
        projection.setPolyToPoly(sourceCorners, 0, corners, 0, 4);

        float x = dx * leg;
        float y = dy * leg;
        if (distance >= density) {
            float arc = Math.min(34 * density, Math.max(14 * density, distance * .075f))
                    * (float) Math.sin(Math.PI * leg) * Math.copySign(1, dx);
            x -= dy / distance * arc;
            y += dx / distance * arc;
        }
        if (elapsed < LAUNCH_MS) {
            sample(LAUNCH, elapsed / LAUNCH_MS);
        } else if (elapsed <= LAUNCH_MS + TRAVEL_MS) {
            sample(TRAVEL, cycle);
        } else {
            sample(LAND, (elapsed - LAUNCH_MS - TRAVEL_MS) / LAND_MS);
        }

        canvas.save();
        canvas.translate(origin.centerX() - getLeft() + x,
                origin.centerY() - getTop() + y + resident.getTranslationY());
        canvas.rotate(resident.getRotation() * (1 - leg));
        canvas.scale(scaleX, scaleY);
        canvas.translate(0, squash[2] * density);
        canvas.scale(squash[0], squash[1]);
        canvas.translate(-width / 2, -height / 2);
        canvas.concat(projection);
        boolean reverse = isInfo(angle);
        projectedFit.set(reverse ? backFit : frontFit);
        paint.setAlpha(Math.round(resident.getAlpha() * 255));
        canvas.drawBitmap(reverse ? back : front, null, projectedFit, paint);
        canvas.restore();
    }

    private void sample(float[][] frames, float progress) {
        for (int i = 1; i < frames.length; i++) {
            float[] start = frames[i - 1];
            float[] end = frames[i];
            if (progress > end[0] && i + 1 < frames.length) continue;
            float fraction = clamp((progress - start[0]) / (end[0] - start[0]));
            if (frames != LAND) fraction = smooth(fraction);
            else if (i == 1 || i == 3) fraction *= fraction;
            else if (i == 4) fraction = 1 - (1 - fraction) * (1 - fraction);
            else fraction = backOut(fraction, i == 2 ? 2.5f : 1.7f);
            for (int component = 0; component < squash.length; component++) {
                squash[component] = mix(start[component + 1], end[component + 1], fraction);
            }
            return;
        }
    }

    private static float backOut(float fraction, float amount) {
        float tail = fraction - 1;
        return 1 + (amount + 1) * tail * tail * tail + amount * tail * tail;
    }
}
