package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** BIBI–RIBI head poses and neon entrance, orbit, and fall. */
final class BoardRoboFinale {
    private static final String PACK = "assets/shop/robo/";
    static final double SAFETY_DURATION = 6;
    private static final double HEAD_EXIT = 1.906, HEAD_END = 2.506, NEON_EXIT = 1.706;
    static final List<String> ASSETS = assets();
    private record Neon(int asset, int order, double x, double y, double width, double direction,
                        double phase, double alpha, double scatterX, double scatterY, double entryDrift) {}
    private record Orbit(double x, double y, double rotation, double scale, double pulse) {}
    private record Exit(Orbit origin, double elapsed, double drift, double direction) {}
    private final Neon[] neons = new Neon[30];
    private final Exit[] exits = new Exit[30];
    private final double[] priorScale = new double[30];
    private final Random random;
    private final double width, height, drift;
    private int exitFrame;
    private int previousExitFrame;
    private boolean capturedExit;
    private double motionStart = -1, lastMotionAge, exitMotionAge;
    private final RectF ink = new RectF();

    private static List<String> assets() {
        List<String> paths = new ArrayList<>();
        for (int i = 1; i <= 12; i++) paths.add(headAsset(i));
        for (int i = 1; i <= 4; i++) paths.add(neonAsset(i));
        return List.copyOf(paths);
    }

    BoardRoboFinale(double width, double height, Random random) {
        this.width = width;
        this.height = height;
        this.random = random;
        drift = (random.nextDouble() * 2 - 1) * 40;
        int[] arts = new int[neons.length], sizeOrder = new int[neons.length];
        for (int i = 0; i < arts.length; i++) {
            arts[i] = i < 5 ? 1 : i < 7 ? i - 3 : random.nextDouble() < .2 ? 4 : 2 + (int) (random.nextDouble() * 2);
            sizeOrder[i] = i;
        }
        sourceComparatorOrder(arts, random);
        sourceComparatorOrder(sizeOrder, random);
        boolean[] enlarged = new boolean[neons.length];
        for (int i = 0; i < 15; i++) enlarged[sizeOrder[i]] = true;
        double lastPistolDirection = 0;
        for (int i = 0; i < neons.length; i++) {
            double w = Math.min(52, width * (.105 + i % 3 * .012)) * (enlarged[i] ? 1.4 : 1);
            double radius = w * .64, margin = radius + 6, top = height * .14 + radius;
            double bottom = height * .91 - radius;
            double x = margin + random.nextDouble() * Math.max(1, width - margin * 2);
            double y = top + random.nextDouble() * Math.max(1, bottom - top);
            double best = Double.NEGATIVE_INFINITY;
            for (int attempt = 0; attempt < 120; attempt++) {
                double cx = margin + random.nextDouble() * Math.max(1, width - margin * 2);
                double cy = top + random.nextDouble() * Math.max(1, bottom - top);
                double clearance = Double.POSITIVE_INFINITY;
                for (int j = 0; j < i; j++) {
                    Neon n = neons[j];
                    clearance = Math.min(clearance, Math.hypot(n.x() - cx, n.y() - cy) - radius - n.width() * .64 - 16);
                }
                if (clearance > best) {
                    x = cx;
                    y = cy;
                    best = clearance;
                }
                if (clearance >= 0) break;
            }
            int asset = arts[i];
            double alpha = .75 + random.nextDouble() * .2;
            double direction = BoardCoreFinaleMotion.sign(random);
            if (asset == 4) {
                if (lastPistolDirection != 0) direction = -lastPistolDirection;
                lastPistolDirection = direction;
            }
            double angle = random.nextDouble() * Math.PI * 2, scatter = 20 + random.nextDouble() * 32;
            double entryDrift = (random.nextDouble() * 2 - 1) * 34, phase = random.nextDouble() * Math.PI * 2;
            neons[i] = new Neon(asset, 0, x, y, w, direction, phase, alpha,
                    Math.cos(angle) * scatter, Math.sin(angle) * scatter, entryDrift);
            priorScale[i] = 1.04;
        }
        int[] order = new int[neons.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        for (int i = order.length - 1; i > 0; i--) {
            int swap = (int) (random.nextDouble() * (i + 1));
            int value = order[i];
            order[i] = order[swap];
            order[swap] = value;
        }
        for (int i = 0; i < order.length; i++) {
            int index = order[i];
            Neon n = neons[index];
            neons[index] = new Neon(n.asset(), i, n.x(), n.y(), n.width(), n.direction(), n.phase(), n.alpha(),
                    n.scatterX(), n.scatterY(), n.entryDrift());
        }
    }

    /** Preserve the native tiny-array sort's random comparator and draw order. */
    private static void sourceComparatorOrder(int[] values, Random random) {
        boolean descending = random.nextDouble() < .5;
        int run = 2;
        while (run < values.length && (random.nextDouble() < .5) == descending) run++;
        if (descending) {
            for (int low = 0, high = run - 1; low < high; low++, high--) {
                int value = values[low];
                values[low] = values[high];
                values[high] = value;
            }
        }
        for (int index = run; index < values.length; index++) {
            int pivot = values[index], low = 0, high = index;
            while (low < high) {
                int middle = (low + high) / 2;
                if (random.nextDouble() < .5) high = middle;
                else low = middle + 1;
            }
            System.arraycopy(values, low, values, low + 1, index - low);
            values[low] = pivot;
        }
    }

    void draw(Canvas canvas, Paint paint, Map<String, Bitmap> images, double time) {
        if (motionStart < 0 && time >= .75) motionStart = time;
        double motionAge = motionStart < 0 ? 0 : Math.min(1.67, time - motionStart);
        if (!capturedExit && time >= NEON_EXIT) {
            capturedExit = true;
            exitMotionAge = lastMotionAge;
            for (int i = 0; i < neons.length; i++) {
                exits[i] = new Exit(orbit(neons[i], i, exitMotionAge), exitMotionAge + neons[i].order() * .006,
                        (random.nextDouble() * 2 - 1) * 34, BoardCoreFinaleMotion.sign(random));
            }
        }
        if (motionAge < 1.67) {
            for (int i = 0; i < neons.length; i++) drawNeon(canvas, paint, images, i, time, motionAge);
        }
        lastMotionAge = motionAge;
        if (time >= HEAD_END) return;
        double size = Math.min(width * .576, 288), x = width / 2, y = height * .7;
        double sign = Math.copySign(1, drift), angle = 0, sx = 1, sy = 1;
        if (time < .5) {
            double p = out(time / .5);
            x += drift * (1 - .88 * p);
            y = mix(height + size, y - 30, p);
            angle = sign * (-.20 + .25 * p);
        } else if (time < .6) {
            double p = Math.pow((time - .5) / .1, 3);
            x += drift * .12 * (1 - p);
            y -= 30 * (1 - p);
            angle = sign * .05 * (1 - p);
        }
        if (time >= .7) {
            int index = Math.min(9, Math.max(0, (int) ((time - .7) / .12)));
            double age = time - (.7 + index * .12);
            double pulse = age < .024 ? Math.pow(Math.max(0, age) / .024, 2) : age < .076 ? 1 - out((age - .024) / .052) : 0;
            sx += .035 * pulse;
            sy -= .015 * pulse;
        }
        if (time >= HEAD_EXIT && time < HEAD_EXIT + .1) {
            double p = out((time - HEAD_EXIT) / .1);
            x += drift * .12 * p;
            y -= 30 * p;
            angle = sign * .18 * p;
        } else if (time >= HEAD_EXIT + .1) {
            double p = Math.pow(unit((time - HEAD_EXIT - .1) / .5), 3);
            x += drift * (.12 + .88 * p);
            y = mix(y - 30, height + size, p);
            angle = sign * (.18 + 1.42 * p);
        }
        int frame = time < .724 ? 1 : Math.min(11, 2 + (int) ((time - .724) / .12));
        if (time >= HEAD_EXIT + .1 && exitFrame == 0) {
            List<Integer> candidates = new ArrayList<>(11);
            for (int i = 1; i <= 12; i++) {
                if (i != frame && i != previousExitFrame) candidates.add(i);
            }
            exitFrame = candidates.get((int) (random.nextDouble() * candidates.size()));
        }
        if (exitFrame != 0) frame = exitFrame;
        drawImage(canvas, paint, images.get(headAsset(frame)), x, y, size, angle, sx, sy, 1);
    }

    void setPreviousExitFrame(int frame) { previousExitFrame = frame; }
    int currentExitFrame() { return exitFrame; }
    boolean finished(double time) {
        return time >= HEAD_END && motionStart >= 0 && time >= motionStart + 1.67;
    }

    private void drawNeon(Canvas canvas, Paint paint, Map<String, Bitmap> images, int i, double time, double motionAge) {
        Neon n = neons[i];
        Bitmap image = images.get(neonAsset(n.asset()));
        if (image == null) return;
        double local = time - .02 - i * .016;
        if (local < 0) return;
        double x = n.x(), y = n.y(), angle, scale, alpha = 1;
        if (motionStart < 0) {
            if (local < .44) {
                double p = out(local / .44), below = height + n.width() * 1.28;
                x += n.entryDrift() * (1 - .88 * p);
                y = mix(below, y - 24, p);
                angle = n.direction() * (-1.55 + 1.73 * p);
                scale = 1.04;
            } else {
                double p = unit((local - .44) / .1), q = p * p * p;
                x += n.entryDrift() * .12 * (1 - q);
                y -= 24 * (1 - q);
                angle = n.direction() * .18 * (1 - q);
                scale = 1.04 - .04 * (p < .5 ? 4 * q : 1 - Math.pow(-2 * p + 2, 3) / 2);
            }
        } else {
            Orbit orbit = orbit(n, i, motionAge);
            x += orbit.x();
            y += orbit.y();
            angle = orbit.rotation();
            scale = orbit.scale();
            alpha = mix(n.alpha(), 1, orbit.pulse());
            double age = capturedExit ? motionAge - exits[i].elapsed() : 0;
            if (age > .1) {
                double p = unit((age - .1) / .44);
                if (p >= 1) return;
                double fromY = n.y() + exits[i].origin().y() - 24;
                y += -24 + (height + Math.max(80, n.width() * image.getHeight() / image.getWidth() * priorScale[i]) - fromY) * p * p;
                x += exits[i].drift() * (.12 + p * .88);
                angle += exits[i].direction() * (.18 + p * 1.55);
                scale *= 1.04;
            } else if (age > 0) {
                double p = 1 - Math.pow(1 - age / .1, 2);
                x += exits[i].drift() * .12 * p;
                y -= 24 * p;
                angle += exits[i].direction() * .18 * p;
                scale *= 1 + .04 * p;
            }
        }
        priorScale[i] = scale;
        drawImage(canvas, paint, image, x, y, n.width(), angle, scale, scale, alpha);
    }

    private static Orbit orbit(Neon neon, int i, double age) {
        double clock = Math.PI * 4 / .85 * age, wave = clock + neon.phase(), turn = clock * .5 + neon.phase();
        double radius = 8 + i % 4 * 2.5;
        double scatter = Math.max(0, (unit(age / (HEAD_EXIT - .75)) - .62) / .38);
        double pulse = (Math.sin(wave * 1.31) + 1) / 2;
        double rotation = (neon.asset() == 2 || neon.asset() == 3 ? turn * 1.35 : Math.sin(turn * .82) * .24) * neon.direction();
        return new Orbit(Math.cos(wave) * radius + neon.scatterX() * scatter * scatter,
                Math.sin(wave * .92) * radius * .65 + neon.scatterY() * scatter * scatter,
                rotation, .92 + pulse * .14, pulse);
    }

    private void drawImage(Canvas canvas, Paint paint, Bitmap art, double x, double y, double width,
                           double angle, double sx, double sy, double alpha) {
        if (art == null) return;
        int saved = canvas.save();
        canvas.translate((float) x, (float) y);
        canvas.rotate((float) Math.toDegrees(angle));
        canvas.scale((float) sx, (float) sy);
        float w = (float) width / 2, h = w * art.getHeight() / art.getWidth();
        ink.set(-w, -h, w, h);
        paint.setAlpha((int) Math.round(255 * alpha));
        canvas.drawBitmap(art, null, ink, paint);
        paint.setAlpha(255);
        canvas.restoreToCount(saved);
    }

    private static String headAsset(int frame) { return PACK + "robo" + frame + "@2x.png"; }
    private static String neonAsset(int frame) { return PACK + "neon" + frame + "@2x.png"; }
    private static double unit(double p) { return BoardCoreFinaleMotion.clamp(p); }
    private static double mix(double a, double b, double p) { return a + (b - a) * p; }
    private static double out(double p) { return 1 - Math.pow(1 - unit(p), 3); }
}
