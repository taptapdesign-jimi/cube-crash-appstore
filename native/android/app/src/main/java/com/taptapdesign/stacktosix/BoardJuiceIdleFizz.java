package com.taptapdesign.stacktosix;

import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Source pastel fizz for plain Juice and Beach Ball, sampled by the board clock. */
final class BoardJuiceIdleFizz {
    private static final int[] COLORS = {0xffffe6e1, 0xfffff2e9, 0xffffd5d6};
    private static final double[] Y_SEGMENTS = {.16, .37, .58, .79, 1};
    private record Bubble(double born, double duration, double radius, int color, double x,
                          double startScale, double startAlpha, double scaleX, double scaleY, double[] xSegments) {}
    private final Random random;
    private final List<Bubble> bubbles = new ArrayList<>(6);
    private double nextBirth;

    BoardJuiceIdleFizz(long seed) {
        random = new Random(seed);
    }

    private void update(double time) {
        for (int i = bubbles.size() - 1; i >= 0; i--) {
            Bubble bubble = bubbles.get(i);
            if (time - bubble.born() >= bubble.duration()) bubbles.remove(i);
        }
        if (time < nextBirth || bubbles.size() >= 6) return;
        double radius = (15 + random.nextDouble() * 25) / 2;
        int color = COLORS[(int) (random.nextDouble() * COLORS.length)];
        double x = BoardCoreFinaleMotion.centered(random) * 128 * .8;
        double startScale = .2 + random.nextDouble() * .2, alpha = .7 + random.nextDouble() * .3;
        double end = x + BoardCoreFinaleMotion.centered(random) * 20;
        double duration = (.8 + random.nextDouble() * .7) * 1.4;
        double scaleX = .6 + random.nextDouble() * .4, scaleY = .6 + random.nextDouble() * .4;
        double direction = BoardCoreFinaleMotion.sign(random), distance = (12 + random.nextDouble() * 10) * .7;
        double last = end - direction * distance * (.2 + random.nextDouble() * .25);
        double[] xSegments = {x + direction * distance * .7, x - direction * distance,
                x + direction * distance * .85, x - direction * distance * .65, last};
        bubbles.add(new Bubble(time, duration, radius, color, x, startScale, alpha, scaleX, scaleY, xSegments));
        nextBirth = time + (.3 + random.nextDouble() * .3) * 1.4;
    }

    void draw(Canvas canvas, Paint paint, int opacity, double time) {
        update(time);
        for (Bubble bubble : bubbles) {
            double progress = (time - bubble.born()) / bubble.duration();
            double growth = BoardCoreFinaleMotion.cubicOut(progress / .3);
            double alpha = bubble.startAlpha() * (1 - Math.pow(BoardCoreFinaleMotion.clamp((progress - .6) / .4), 3));
            double clock = BoardCoreFinaleMotion.sine(progress) * Y_SEGMENTS.length;
            int segment = Math.min(Y_SEGMENTS.length - 1, (int) clock);
            double position = Math.min(1, clock - segment);
            double x = BoardCoreFinaleMotion.mix(segment == 0 ? bubble.x() : bubble.xSegments()[segment - 1],
                    bubble.xSegments()[segment], position);
            double y = 64 - 128 * 1.3 * BoardCoreFinaleMotion.mix(segment == 0 ? 0 : Y_SEGMENTS[segment - 1],
                    Y_SEGMENTS[segment], position);
            double xScale = BoardCoreFinaleMotion.mix(bubble.startScale(), bubble.scaleX(), growth);
            double yScale = BoardCoreFinaleMotion.mix(bubble.startScale(), bubble.scaleY(), growth);
            int saved = canvas.save();
            canvas.translate((float) x, (float) y);
            canvas.scale((float) xScale, (float) yScale);
            float radius = (float) bubble.radius();
            paint.setColor(bubble.color());
            paint.setAlpha((int) Math.round(opacity * .6 * alpha));
            canvas.drawCircle(0, 0, radius, paint);
            paint.setAlpha((int) Math.round(opacity * .8 * alpha));
            canvas.drawCircle(-radius * .2f, -radius * .2f, radius * .3f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1);
            paint.setAlpha((int) Math.round(opacity * .4 * alpha));
            canvas.drawCircle(0, 0, radius, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.restoreToCount(saved);
        }
    }

    static boolean supports(String face) {
        return "wild-juice".equals(face) || "beach-ball".equals(face);
    }
}
