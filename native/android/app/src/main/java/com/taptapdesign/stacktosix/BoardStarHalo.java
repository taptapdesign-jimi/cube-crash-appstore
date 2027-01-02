package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Random;

/** One Journey plain-Star orbit sampled by the board's existing visible draw clock. */
final class BoardStarHalo {
    private static final double FRAME_MILLIS = 1000.0 / 60;
    private static final class Particle {
        final double direction, speed, radius, jitter, jitterSpeed, pulseSpeed, phase, baseScale;
        final double rotationSpeed, rotationPhase, rotationAmount;
        double angle;

        Particle(int index, int count, Random random) {
            direction = index == 0 ? 1 : -1;
            speed = .4 + random.nextDouble() * .3;
            radius = .6 + random.nextDouble() * .17;
            jitter = .05 + random.nextDouble() * .04;
            jitterSpeed = .85 + random.nextDouble() * .6;
            pulseSpeed = 1.1 + random.nextDouble() * .3;
            phase = random.nextDouble() * 2 * Math.PI;
            baseScale = .9 + random.nextDouble() * .15;
            rotationSpeed = .5 + random.nextDouble() * .3;
            rotationPhase = random.nextDouble() * 2 * Math.PI;
            rotationAmount = 4 + random.nextDouble() * 4;
            angle = 2 * Math.PI * index / count + phase;
        }
    }

    private final Particle[] stars;
    private final boolean bounce;
    private final RectF ink = new RectF();
    private double lastFrame = -FRAME_MILLIS, visibleTime;
    private long serial;
    private float x, y, angle, scaleX, scaleY, alpha;

    BoardStarHalo(Random random, boolean bounce) {
        this.bounce = bounce;
        stars = new Particle[1 + (int) (random.nextDouble() * 3)];
        for (int i = 0; i < stars.length; i++) stars[i] = new Particle(i, stars.length, random);
    }

    void capture(long frame, float x, float y, float angle, float scaleX, float scaleY, float alpha) {
        serial = frame;
        this.x = x;
        this.y = y;
        this.angle = angle;
        this.scaleX = scaleX;
        this.scaleY = scaleY;
        this.alpha = alpha;
    }

    void draw(Canvas canvas, Paint paint, Bitmap bitmap, float dieSize, long frame, long now) {
        if (serial != frame) {
            lastFrame = now;
            return;
        }
        double elapsed = lastFrame < 0 ? FRAME_MILLIS : Math.max(0, now - lastFrame);
        lastFrame = now;
        double step = elapsed == 0 ? 0 : Math.max(.55, Math.min(2, elapsed / FRAME_MILLIS));
        visibleTime += elapsed / 1000;
        double time = now / 1000.0;
        int saved = canvas.save();
        canvas.translate(x, y);
        canvas.scale(scaleX, scaleY);
        canvas.rotate(angle);
        canvas.scale(dieSize / 128, dieSize / 128);
        paint.setAlpha(Math.round(alpha * 255));
        for (int i = 0; i < stars.length; i++) {
            Particle star = stars[i];
            star.angle += star.speed * star.direction * step * .04;
            double local = visibleTime - i * .5;
            if (bounce && local < 0) continue;
            double wobble = Math.sin(time * star.jitterSpeed + star.phase) * star.jitter;
            double radius = 128 * .6 * (star.radius + wobble);
            float sx = (float) (Math.cos(star.angle) * radius);
            float sy = (float) (Math.sin(star.angle) * radius);
            double scale = bounce && local < .48 ? intro(local)
                    : .92 + Math.sin(time * star.pulseSpeed + star.phase) * .1;
            float w = (float) (56 * star.baseScale * scale / 2);
            float h = w * bitmap.getHeight() / bitmap.getWidth();
            int rotated = canvas.save();
            canvas.rotate((float) (Math.sin(time * star.rotationSpeed + star.rotationPhase) * star.rotationAmount), sx, sy);
            ink.set(sx - w, sy - h, sx + w, sy + h);
            canvas.drawBitmap(bitmap, null, ink, paint);
            canvas.restoreToCount(rotated);
        }
        paint.setAlpha(255);
        canvas.restoreToCount(saved);
    }

    private static double intro(double time) {
        if (time <= .18) {
            double t = time / .18 - 1;
            return .12 + (1.26 - .12) * (1 + 4.4 * t * t * t + 3.4 * t * t);
        }
        if (time <= .26) {
            double t = (time - .18) / .08;
            double easing = t < .5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
            return 1.26 + (.86 - 1.26) * easing;
        }
        double t = (time - .26) / .22;
        double easing = Math.pow(2, -10 * t) * Math.sin((t - .68 / 4) * Math.PI * 2 / .68) + 1;
        return .86 + (1 - .86) * easing;
    }

    void suspend() {
        lastFrame = -FRAME_MILLIS;
    }
}
