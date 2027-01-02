package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

/** The iOS Beach Ball floor drop, rebound, and offscreen exit. */
final class BoardBeachBallFinale {
    static final List<String> ASSETS = IntStream.rangeClosed(1, 6)
            .mapToObj(i -> "assets/shop/ball/ball" + i + "@2x.png").collect(java.util.stream.Collectors.toList());
    private record Ball(int asset, double birth, double scale, double alpha, double duration, double rotation,
                        double x, double y, double x1, double floor, double x2, double bounce, double x3, double exit) {
        double lifetime() { return duration * 1.2 + .015; }
    }
    private final List<Ball> balls = new ArrayList<>(21);
    private final RectF ink = new RectF();
    private final double width, height;
    private final Random random;
    private int born, frames;
    private double lastUpdate, lastPaint = -1, budget;
    static final double DURATION = 5.2;

    BoardBeachBallFinale(double width, double height, Random random) {
        this.width = width;
        this.height = height;
        this.random = random;
    }

    private Ball birth(double time) {
        int asset = (int) (random.nextDouble() * 6);
        double base = random.nextDouble() < .2 ? 55 + random.nextDouble() * 25 : 18 + random.nextDouble() * 25;
        double size = base * (.75 + random.nextDouble() * .08);
        double x = (random.nextDouble() - .5) * width * 1.4 + width * .5;
        double y = height * (-.15 - random.nextDouble() * .20);
        double alpha = random.nextDouble() < .85 ? 1 : .8 + random.nextDouble() * .1;
        random.nextDouble(); // Common Mushroom-size draw before the source's Ball branch.
        double scale = (.5 + random.nextDouble() * .4) * size / 80;
        random.nextDouble(); // Common end Y, overwritten by the Ball exit.
        double duration = 1.05 + random.nextDouble() * .24, drift = (random.nextDouble() - .5) * 100;
        double floor = height * (.93 + random.nextDouble() * .07);
        double bounce = Math.max(height * .38, floor - height * (.18 + random.nextDouble() * .20));
        double exit = height * (1.18 + random.nextDouble() * .18);
        double side = random.nextDouble() < .5 ? -1 : 1;
        double x1 = x + drift * .28, x2 = x1 + side * width * (.10 + random.nextDouble() * .22)
                + (random.nextDouble() - .5) * 42;
        double x3 = x2 + side * width * (.05 + random.nextDouble() * .12) + (random.nextDouble() - .5) * 56;
        double rotation = (random.nextDouble() < .5 ? -1 : 1) * (.12 + random.nextDouble() * .16);
        return new Ball(asset, time, scale, alpha, duration, rotation, x, y, x1, floor, x2, bounce, x3, exit);
    }

    private void update(double time) {
        if (time <= lastPaint) return;
        lastPaint = time;
        for (int index = balls.size() - 1; index >= 0; index--) {
            Ball item = balls.get(index);
            if (time >= item.birth() + item.lifetime()) balls.remove(index);
        }
        if (++frames % 2 != 0 || born == 29) return;
        budget += 29 / 1.3 * Math.max(.001, time - lastUpdate);
        lastUpdate = time;
        int attempts = Math.min(2, (int) budget);
        budget -= attempts;
        for (int count = 0; count < attempts && born < 29 && balls.size() < 21; count++) {
            balls.add(birth(time));
            born++;
        }
    }

    boolean finished() { return born == 29 && balls.isEmpty(); }

    void draw(Canvas canvas, Paint paint, Map<String, Bitmap> images, double time) {
        update(time);
        for (Ball ball : balls) {
            double age = time - ball.birth(), d = ball.duration();
            Bitmap image = images.get(ASSETS.get(ball.asset()));
            if (image == null) continue;
            double fall = d * .52, bounceStart = fall + .015, bounceEnd = bounceStart + d * .26;
            double x, y, angle;
            if (age < bounceStart) {
                double p = powerIn(age / fall);
                x = mix(ball.x(), ball.x1(), p);
                y = mix(ball.y(), ball.floor(), p);
                angle = ball.rotation() * powerOut((age - .01) / .045);
            } else if (age < bounceEnd) {
                double p = powerOut((age - bounceStart) / (d * .26));
                x = mix(ball.x1(), ball.x2(), p);
                y = mix(ball.floor(), ball.bounce(), p);
                angle = mix(ball.rotation(), ball.rotation() * -.55, p);
            } else {
                double p = powerIn((age - bounceEnd) / (d * .42));
                x = mix(ball.x2(), ball.x3(), p);
                y = mix(ball.bounce(), ball.exit(), p);
                angle = mix(ball.rotation() * -.55, ball.rotation() * -1.25, p);
            }
            double impact = age - fall, sx = 1, sy = 1;
            if (impact >= 0 && impact < .015) {
                double p = powerOut(impact / .015);
                sx = mix(1, 1.26, p);
                sy = mix(1, .70, p);
            } else if (impact >= .015 && impact < .070) {
                double p = powerOut((impact - .015) / .055);
                sx = mix(1.26, .84, p);
                sy = mix(.70, 1.18, p);
            } else if (impact >= .070 && impact < .160) {
                double p = ForestDragMotion.backOut((float) ((impact - .070) / .090), 1.7f);
                sx = mix(.84, 1, p);
                sy = mix(1.18, 1, p);
            }
            int saved = canvas.save();
            canvas.translate((float) x, (float) y);
            canvas.rotate((float) Math.toDegrees(angle));
            float w = (float) (image.getWidth() * .25 * ball.scale() * sx);
            float h = (float) (image.getHeight() * .25 * ball.scale() * sy);
            ink.set(-w, -h, w, h);
            paint.setAlpha((int) Math.round(ball.alpha() * 255));
            canvas.drawBitmap(image, null, ink, paint);
            canvas.restoreToCount(saved);
        }
        paint.setAlpha(255);
    }

    private static double powerIn(double p) { return Math.pow(BoardCoreFinaleMotion.clamp(p), 3); }
    private static double powerOut(double p) { return 1 - powerIn(1 - p); }
    private static double mix(double a, double b, double p) { return a + (b - a) * p; }
}
