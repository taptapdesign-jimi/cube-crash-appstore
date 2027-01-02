package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

import java.util.concurrent.ThreadLocalRandom;

import static com.taptapdesign.stacktosix.JourneyStageCardMotion.clamp;

/** The resident card's finite white smoke and halo from JimiNativeWorldEffects.returnLanding. */
final class JourneyLandingSmoke extends View {
    static final int REMINDER_DURATION_MS = 630;
    private final boolean landing;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    final int bleed;
    private final int width, height;
    private final float corner;
    private final float haloInset;
    private final Puff[] puffs;
    private float elapsed;

    JourneyLandingSmoke(Context context, int width, int height, float scale) {
        this(context, width, height, scale, true);
    }

    JourneyLandingSmoke(Context context, int width, int height, float scale, boolean landing) {
        super(context);
        this.landing = landing;
        this.width = width;
        this.height = height;
        corner = 16 * scale;
        float side = landing ? Math.max(width, height) : Math.min(width, height);
        bleed = Math.round(side * (landing ? .32f : .45f));
        haloInset = side * (.22f + .05f * 1.65f) * .52f;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int originalCount = random.nextInt(24, 33);
        if (landing) originalCount = Math.max(4, (int) Math.round(originalCount * random.nextDouble(1.55, 1.75) * .28));
        int reducedCount = Math.round(originalCount * .8f);
        int count = landing ? Math.round(reducedCount * 1.5f) : reducedCount;
        puffs = new Puff[count];
        for (int i = 0; i < count; i++) {
            double tangent = (i % 4 - 1) * Math.PI / 2 + random.nextDouble(-.45, .45);
            float margin = side * .02f;
            float acrossX = (float) random.nextDouble() * Math.max(0, width - 2 * margin) + margin;
            float acrossY = (float) random.nextDouble() * Math.max(0, height - 2 * margin) + margin;
            float x = i % 4 == 1 ? width * .8f - margin : i % 4 == 3 ? margin : acrossX;
            float y = i % 4 == 0 ? margin : i % 4 == 2 ? height * .8f - margin : acrossY;
            float radiusScale = landing ? .54f : 1;
            float minRadius = Math.max(6 * scale, side * .051f * radiusScale);
            float maxRadius = Math.max(18 * scale, side * .24f * radiusScale);
            float radius = (float) random.nextDouble(minRadius, maxRadius);
            if (!landing) radius = Math.min(radius, side * .18f);
            radius *= .49f;
            float travel = side * (float) random.nextDouble(.15, .34) * (landing ? .58f : 1);
            float center = 1 - Math.min(1, (float) Math.hypot((x - width / 2f) / (width / 2f),
                    (y - height / 2f) / (height / 2f)) / 1.25f);
            float alpha = Math.max(.3f, clamp(.34f + center * .64f + (float) random.nextDouble(-.08, .08))) * (landing ? .6f : .95f);
            boolean ellipse = random.nextDouble() < .62;
            puffs[i] = new Puff(x, y, travel * (float) Math.cos(tangent), travel * (float) Math.sin(tangent),
                    radius, ellipse ? radius * (float) random.nextDouble(.58, 1.42) : radius,
                    ellipse ? random.nextInt(360) : 0, alpha,
                    i / ((count + 3) / 4) * 40 + (landing ? random.nextInt(18) : 0), random.nextInt(18, 41),
                    random.nextInt(160, 281), random.nextInt(20, 51), random.nextInt(80, 141));
        }
        ink.setColor(Color.WHITE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void paint(float milliseconds, float residentWaveY) {
        elapsed = milliseconds - (landing ? 430 : 0);
        setTranslationY(residentWaveY);
        if (elapsed >= 0) invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (elapsed <= 0) return;
        canvas.save();
        canvas.translate(bleed, bleed);
        if (landing) {
            float pulse = Math.min(clamp(elapsed / 80), clamp((460 - elapsed) / 280));
            ink.setAlpha(Math.round(34 * pulse));
            canvas.drawRoundRect(-haloInset, -haloInset, width + haloInset, height + haloInset, corner, corner, ink);
        }
        for (Puff puff : puffs) {
            float age = elapsed - puff.delay();
            float tail = puff.rise() + puff.travel() + puff.hold();
            float alpha = Math.min(clamp(age / puff.rise()), clamp(1 - (age - tail) / puff.fade()));
            if (alpha <= 0) continue;
            float travel = clamp((age - puff.rise()) / puff.travel());
            canvas.save();
            canvas.translate(puff.x() + travel * puff.dx(), puff.y() + travel * puff.dy());
            canvas.rotate(puff.rotation());
            ink.setAlpha(Math.round(255 * alpha * puff.alpha()));
            canvas.drawOval(-puff.radius(), -puff.height(), puff.radius(), puff.height(), ink);
            canvas.restore();
        }
        canvas.restore();
    }

    private record Puff(float x, float y, float dx, float dy, float radius, float height, float rotation,
                        float alpha, int delay, int rise, int travel, int hold, int fade) {}
}
