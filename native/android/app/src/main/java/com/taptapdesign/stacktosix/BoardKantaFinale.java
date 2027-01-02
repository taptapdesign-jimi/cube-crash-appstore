package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The iOS Kanta can pickups, crossing robots and grouped exit. */
final class BoardKantaFinale {
    private static final String PACK = "assets/shop/kanta/";
    private static final String LEFT = "assets/journey assets/robo/robo1.png";
    private static final String RIGHT = "assets/journey assets/robo/robo frontalni.png";
    static final List<String> ASSETS = List.of(LEFT, RIGHT, PACK + "01.png", PACK + "03.png", PACK + "04.png",
            PACK + "kante-ljevo.png", PACK + "kante-sredina.png", PACK + "kante-desno.png");
    static final double SCENE_DURATION = 2.18;
    static final double EXIT_START = 1.56;
    static final double EXIT_DURATION = .58;
    private static final double PICKUP = .32 / .60;
    private static final double[][] SLOTS = {
            {-105, 128, -13, 45, 7}, {-35, 132, 8, 48, 7}, {35, 126.6, -6, 47, 7}, {105, 127.6, 14, 45, 7},
            {-120, 51, -18, 54, 8}, {-60, 70, 10, 58, 8}, {0, 77, -4, 62, 8}, {60, 66, 11, 57, 8},
            {120, 47, 17, 52, 8}, {-78, 3, -11, 65, 9}, {0, 0, 3, 72, 10}
    };
    private record Robot(int direction, double width, double restY, double entry, double phase, double rotation) {}
    private record Can(int index, double width, double height, double x, double y, double rotation,
                       double pickupStart, double pickupSpin, double targetX, int depth) {}
    private record Candidate(int index, double earliest, double desired) {}
    private final double width, height, centerX, centerY;
    private final double viewportScale, artworkScale, artworkOffsetY;
    private final Robot[] robots = new Robot[4];
    private final List<Can> cans = new ArrayList<>(11);
    final double[] pickupStarts;
    private final RectF ink = new RectF();

    BoardKantaFinale(double width, double height, Random random) {
        boolean tablet = width >= 600 && height >= 850 && height > width;
        viewportScale = tablet ? width / 390 : 1;
        artworkScale = tablet ? .85 : 1;
        artworkOffsetY = tablet ? 60 : 0;
        centerX = width / 2;
        centerY = height / 2;
        this.width = Math.max(320, width / viewportScale);
        this.height = Math.max(520, height / viewportScale);
        int direction = random.nextBoolean() ? 1 : -1;
        double[] raises = {.1, .15, .05, .05 + random.nextDouble() * .05};
        List<Integer> owners = new ArrayList<>(List.of(0, 1, 2, 3));
        Collections.shuffle(owners, random);
        List<Integer> extra = new ArrayList<>(List.of(0, 1, 2, 3, 0, 1, 2));
        Collections.shuffle(extra, random);
        owners.addAll(extra);
        List<Double> lanes = new ArrayList<>(List.of(-.34, -.26, -.18, -.10, 0., 0., 0., .10, .18, .26, .34));
        Collections.shuffle(lanes, random);
        for (int i = 0; i < robots.length; i++) {
            double w = (direction < 0 ? 92 : 108) * 3.78;
            double rest = this.height * .5 - w * .51 - w * .22 + w * .35 - 2
                    + direction * 34 + (i < 2 ? -8 : 8) - w * raises[i];
            robots[i] = new Robot(direction, w, rest, i * .7 / 3, random.nextDouble() * Math.PI * 2,
                    5 + random.nextDouble() * 5);
            direction = -direction;
        }
        pickupStarts = pickupStarts(owners, random);
        for (int i = 0; i < SLOTS.length; i++) {
            double[] slot = SLOTS[i];
            boolean upper = i < 4, featured = i == 6;
            double w = slot[3] * (4 / 2.3) * 2 * .60 * 1.24 * (featured ? .85 * .9 : 1);
            double h = w * 171 / 128, max = this.width * .5 - w * 1.2 * .4;
            double y = this.height * .6 - h * .52 - slot[1] * 1.7 + (upper ? h * .1 : -h * .4)
                    + (featured ? h * .35 : 0);
            double rotation = slot[2] + (upper ? random.nextDouble() * 10 - 5 : 0);
            double spin = (random.nextBoolean() ? 1 : -1) * (16 + random.nextDouble() * 28);
            cans.add(new Can(i, w, h, slot[0] + (featured ? 20 : 0), y, rotation, pickupStarts[i], spin,
                    Math.min(max, Math.max(-max, this.width * lanes.get(i))), (int) slot[4] - (featured ? 1 : 0)));
        }
        cans.sort(Comparator.comparingInt(Can::depth));
    }

    private double[] pickupStarts(List<Integer> owners, Random random) {
        List<Candidate> candidates = new ArrayList<>();
        for (int i = 0; i < owners.size(); i++) {
            double earliest = i * .026 + .36;
            candidates.add(new Candidate(i, earliest,
                    Math.max(earliest, robots[owners.get(i)].entry() + .34 + random.nextDouble() * .18)));
        }
        candidates.sort(Comparator.comparingDouble(Candidate::desired));
        double[] proposed = new double[owners.size()], earliest = new double[owners.size()], result = new double[owners.size()];
        for (int i = 0; i < proposed.length; i++) {
            Candidate candidate = candidates.get(i);
            double prior = i == 0 ? Double.NEGATIVE_INFINITY : proposed[i - 1];
            proposed[i] = Math.max(candidate.desired(), prior + .11 + random.nextDouble() * .07);
            earliest[i] = i == 0 ? candidate.earliest() : Math.max(candidate.earliest(), earliest[i - 1] + .11);
        }
        int last = proposed.length - 1;
        double start = Math.min(Math.max(proposed[last] - .15, earliest[last]), SCENE_DURATION - PICKUP - .02);
        for (int i = last; i >= 0; i--) {
            if (i < last) start = Math.max(earliest[i], Math.min(proposed[i], start - .11));
            result[candidates.get(i).index()] = start;
        }
        return result;
    }

    void draw(Canvas canvas, Paint paint, Map<String, Bitmap> images, double time) {
        if (time >= SCENE_DURATION) return;
        // The caption shares this paint and leaves its per-glyph opacity behind.
        paint.setAlpha(255);
        for (Can can : cans) if (time < can.pickupStart()) drawCan(canvas, paint, images, can, time);
        for (Robot r : robots) {
            double age = time - r.entry();
            if (age < 0 || age >= 1.48) continue;
            double edge = width * .5 + r.width() * .65;
            double wave = Math.sin(age * 6.2 + r.phase()), scale = .82 + smooth(age / .18) * .18;
            drawImage(canvas, paint, images.get(r.direction() < 0 ? LEFT : RIGHT),
                    r.direction() * mix(-edge, edge, unit(age / 1.48)), r.restY() - Math.abs(wave) * 10,
                    r.width(), wave * r.rotation() + r.direction() * 3, scale, scale);
        }
        drawGroup(canvas, paint, images, 0, time);
        drawGroup(canvas, paint, images, 2, time);
        drawGroup(canvas, paint, images, 1, time);
        for (Can can : cans) if (time >= can.pickupStart()) drawCan(canvas, paint, images, can, time);
    }

    private void drawCan(Canvas canvas, Paint paint, Map<String, Bitmap> images, Can c, double time) {
        double local = time - c.index() * .026, pickup = time - c.pickupStart();
        if (local < 0 || pickup >= PICKUP) return;
        double entry = back(local / .36, 1.70158), p = unit(pickup / PICKUP);
        double phase = (c.index() % 3 - 1) * .16;
        double sway = Math.sin(Math.max(0, time - .36) * 2.8 + phase) * 3 * (1 - p);
        double x = c.x() * entry + sway, y = c.y() + 225 * (1 - entry);
        double anticipation = pickup > 0 && pickup < .2 ? Math.sin(pickup / .2 * Math.PI) * .1 : 0;
        double scale = 1, rotation = c.rotation() + sway * .22;
        if (pickup >= 0) {
            double fromX = c.x() + Math.sin(Math.max(0, c.pickupStart() - .36) * 2.8 + phase) * 3;
            double targetY = height * .5 + c.height() * .4, apex = Math.min(c.y(), targetY) - height * .12;
            double descent = (p - .42) / .58;
            x = mix(fromX, c.targetX(), smooth(p));
            y = p <= .42 ? mix(c.y(), apex, back(p / .42, 1.9))
                    : mix(apex, targetY, descent <= .78 ? Math.pow(descent / .78, 2) * .86
                    : .86 + back((descent - .78) / .22, 1.8) * .14);
            scale = 1 + .2 * (1 - Math.pow(1 - p, 3));
            rotation += c.pickupSpin() * Math.sin(p * Math.PI);
        }
        drawImage(canvas, paint, images.get(ASSETS.get(2 + c.index() % 3)), x, y, c.width(), rotation,
                (.72 + entry * .28 + anticipation) * scale, (.72 + entry * .28 - anticipation * .65) * scale);
    }

    private void drawGroup(Canvas canvas, Paint paint, Map<String, Bitmap> images, int i, double time) {
        double w = i == 1 ? 495 : 315, h = w * (i == 1 ? 219.0 / 390 : .75);
        double restY = height * (i == 1 ? .60 : .55) - h * .5;
        double entry = back(time / .76, 2.65), localExit = time - EXIT_START, p = unit(localExit / EXIT_DURATION);
        double exit = p * p * (2.70158 * p - 1.70158);
        if (exit >= .98) return;
        double sway = Math.sin(Math.max(0, time - .76) * 2.8) * 2 * (1 - p);
        double anticipation = localExit > 0 && localExit < .2 ? Math.sin(localExit / .2 * Math.PI) * .1 : 0;
        drawImage(canvas, paint, images.get(ASSETS.get(5 + i)), (i - 1) * 105 * entry + sway,
                restY + 125 * (1 - entry) + (height * .72 + 180 - restY) * exit, w, 0,
                .72 + entry * .28 + anticipation, .72 + entry * .28 - anticipation * .65);
    }

    private void drawImage(Canvas canvas, Paint paint, Bitmap art, double x, double y, double width,
                           double angle, double sx, double sy) {
        if (art == null) return;
        int saved = canvas.save();
        double imageHeight = width * art.getHeight() / art.getWidth();
        double scale = viewportScale * artworkScale;
        // Match the native image layer: scene-relative pose, then rotation and scale about its bottom edge.
        canvas.translate((float) (centerX + x * scale),
                (float) (centerY + (y + imageHeight / 2) * scale + artworkOffsetY));
        canvas.rotate((float) angle);
        float w = (float) (width * sx * scale) / 2;
        float h = (float) (imageHeight * sy * scale);
        ink.set(-w, -h, w, 0);
        canvas.drawBitmap(art, null, ink, paint);
        canvas.restoreToCount(saved);
    }

    private static double unit(double p) { return BoardCoreFinaleMotion.clamp(p); }
    private static double mix(double a, double b, double p) { return a + (b - a) * p; }
    private static double smooth(double value) { double p = unit(value); return p * p * (3 - 2 * p); }
    private static double back(double value, double strength) {
        double p = unit(value) - 1;
        return 1 + p * p * ((strength + 1) * p + strength);
    }
}
