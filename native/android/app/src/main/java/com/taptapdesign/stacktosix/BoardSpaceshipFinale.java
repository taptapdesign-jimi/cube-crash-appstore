package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The iOS saucer rig, staggered tractor beams and decorative cargo intake. */
final class BoardSpaceshipFinale {
    private static final String PACK = "assets/shop/spaceship/";
    private static final String LEFT = "leftbeam@2x.png", RIGHT = "rightbeam@2x.png";
    private record Pose(double x, double y, double rotation, double sx, double sy) {}
    private record Cargo(String art, int value, double x, double y, double c1, double c2, double size,
                         double order, double delay, double rotation, double wobble, double drift, int depth,
                         boolean side, boolean copied, double spin) {}
    private record Intake(Cargo cargo, double x, double y, double c1, double c2, double drift,
                          double rotation, double dieRotation, int atlasColumn) {}
    private record BeamStep(double start, double duration, double target, int ease) {}
    private static final double[] KNOTS = {0,0.1290625,0.258125,0.36875,0.4978125,0.6453125,0.8296875,0.995625,1.18};
    private static final double[] EXIT_X = {0.0,0.008,0.035,0.09,0.20,0.42,0.78,1.12,1.12};
    private static final double[] EXIT_XT = {0.0,0.12,0.30,0.58,1.05,1.75,2.20,0,0};
    private static final double[] EXIT_Y = {0.05,0.045,0.025,-0.015,-0.10,-0.28,-0.58,-0.84,-0.84};
    private static final double[] EXIT_YT = {0.0,-0.08,-0.22,-0.48,-0.90,-1.45,-1.85,0,0};
    private static final double[] EXIT_R = {0.0,1.5,4,7,11,15,19,20,20};
    private static final double[] EXIT_RT = {0.0,14,20,24,24,20,10,0,0};
    private static final double[] EXIT_SX = {1.0,0.998,0.994,0.989,0.982,0.974,0.964,0.96,0.96};
    private static final double[] EXIT_SXT = {0.0,-0.02,-0.03,-0.04,-0.05,-0.06,-0.04,0,0};
    private static final double[] EXIT_SY = {1.0,0.997,0.991,0.983,0.973,0.96,0.945,0.94,0.94};
    private static final double[] EXIT_SYT = {0.0,-0.03,-0.05,-0.06,-0.08,-0.09,-0.06,0,0};
    private static final double[][] ENTER_LANES = {{-1,-0.44,-0.34,-0.34,-0.12,0.10,-0.035,-12},{1,0.44,-0.34,0.34,-0.12,-0.10,-0.035,12},{-1,-0.62,-0.16,-0.43,-0.23,0.075,-0.015,-12},{1,0.62,-0.16,0.43,-0.23,-0.075,-0.015,12}};
    private static final double[] DRIFT_TIMES = {0.45,0.95,1.45,1.95,2.40,2.62};
    private static final double[][] DRIFT_POSES = {{0,0.04,0},{-24,0.06,-10},{18,0.02,12},{-12,0.07,-8},{14,0.03,10},{0,0.05,0}};
    private static final double[] INTAKE_RATIOS = {0.46,0.50,0.54};
    private static final List<Cargo> ORIGINAL = List.of(
            new Cargo("rock1@2x.png", 0, 22, 112, 14, 38, 108, 0, 0, -12, 8, 22, 3, false, false, 0),
            new Cargo("kanta1@2x.png", 0, 44, 116, 51, 39, 132, 2, 0, 10, -10, -16, 1, false, false, 0),
            new Cargo("rock2@2x.png", 0, 70, 120, 80, 57, 112, 1, 0, 8, -7, -22, 3, false, false, 0),
            new Cargo("rock3@2x.png", 0, 39, 124, 31, 45, 116, 3, 0, -7, 8, 14, 1, false, false, 0),
            new Cargo("kanta2@2x.png", 0, 72, 128, 82, 62, 128, 4, 0, -9, 9, 18, 1, false, false, 0),
            new Cargo("rock4@2x.png", 0, 14, 132, 5, 35, 104, 5, 0, 11, -10, -26, 3, false, false, 0),
            new Cargo("rock5@2x.png", 0, 50, 136, 59, 44, 114, 7, 0, -8, 7, 18, 3, false, false, 0),
            new Cargo("kanta3@2x.png", 0, 18, 140, 7, 38, 126, 6, 0, 12, -9, -28, 3, false, false, 0),
            new Cargo("rock6@2x.png", 0, 78, 144, 90, 60, 109, 9, 0, 9, -8, -24, 1, false, false, 0),
            new Cargo("kanta4@2x.png", 0, 86, 148, 97, 66, 134, 8, 0, -10, 8, 24, 1, false, false, 0),
            new Cargo("rock7@2x.png", 0, 48, 152, 37, 55, 111, 11, 0, -11, 10, 20, 1, false, false, 0),
            new Cargo("kanta5@2x.png", 0, 52, 156, 63, 45, 130, 10, 0, 7, -9, -18, 3, false, false, 0),
            new Cargo("rock1@2x.png", 0, 4, 129, -2, 30, 88, 2.5, 0, 95, -24, 28, 1, false, true, 0),
            new Cargo("rock1@2x.png", 0, 96, 145, 103, 68, 121, 7.25, 0, -95, 31, -30, 3, false, true, 0),
            new Cargo("rock3@2x.png", 0, 10, 151, -1, 34, 94, 5.5, 0, -95, 27, 32, 3, false, true, 0),
            new Cargo("rock3@2x.png", 0, 88, 136, 100, 63, 126, 8.5, 0, 95, -29, -34, 1, false, true, 0),
            new Cargo("rock3@2x.png", 0, 3, 166, -6, 37, 76, 10.75, 0, 95, -34, 36, 1, false, true, 0),
            new Cargo(null, 3, 3, 116, -4, 34, 52, 12, 0.08, -22, 52, 30, 0, false, false, 0),
            new Cargo(null, 2, 95, 121, 103, 64, 52, 1.5, 0, 18, -60, -32, 4, false, false, 0),
            new Cargo(null, 4, 10, 128, -1, 37, 52, 3.5, 0, 25, -48, -30, 4, false, false, 0),
            new Cargo(null, 1, 97, 134, 105, 66, 52, 4.5, 0, -17, 56, 34, 0, false, false, 0),
            new Cargo(null, 2, 1, 142, -7, 32, 52, 6.5, 0, 14, -55, 36, 0, false, false, 0),
            new Cargo(null, 5, 94, 149, 102, 67, 52, 7.5, 0, -24, 60, -38, 4, false, false, 0),
            new Cargo(null, 4, 7, 158, -3, 36, 52, 9.5, 0, -16, 46, 34, 4, false, false, 0),
            new Cargo(null, 3, 91, 164, 101, 62, 52, 13, 0.14, 21, -58, -36, 0, false, false, 0)
    );
    static final List<String> ASSETS = assets();
    private final double width, height, rigWidth, rigHeight, lane;
    private final int entry;
    private final List<Intake> cargo = new ArrayList<>(61);
    private final List<BeamStep> leftBeam, rightBeam;
    private final double intakeShakeEnd;
    private final RectF ink = new RectF();
    private final Rect face = new Rect();

    private static List<String> assets() {
        List<String> result = new ArrayList<>();
        result.add(PACK + LEFT);
        result.add(PACK + RIGHT);
        for (int i = 1; i <= 4; i++) result.add(PACK + saucer(i));
        for (Cargo item : ORIGINAL) {
            if (item.art() != null && !result.contains(PACK + item.art())) result.add(PACK + item.art());
        }
        return List.copyOf(result);
    }

    BoardSpaceshipFinale(double width, double height, Random random) {
        this.width = width;
        this.height = height;
        rigWidth = Math.min(width * .76, 297);
        rigHeight = rigWidth * 202 / 297;
        entry = random.nextInt(4);
        lane = random.nextBoolean() ? 1 : -1;
        for (Cargo item : ORIGINAL) prepare(item, random);
        rightBeam = beamSteps(false, random);
        leftBeam = beamSteps(true, random);
        List<Cargo> rocks = new ArrayList<>();
        for (Cargo item : ORIGINAL) {
            if (item.art() != null && item.art().startsWith("rock")) rocks.add(item);
        }
        for (int i = 0; i < 21; i++) {
            Cargo rock = rocks.get(i % rocks.size());
            boolean left = i % 2 == 0;
            double inset = 24 + i * 2 % 3 * 5, sign = left ? 1 : -1;
            prepare(new Cargo(rock.art(), 0, left ? inset : 100 - inset, 62 + i / 7 * 18 + i * 11 % 13,
                    left ? 18 : 82, left ? 36 : 64, rock.size() * (.4 + i * 5 % 11 * .05),
                    i * 7 % 15, 0, i * 37 % 190 - 95, 24 * sign, 28 * sign,
                    i % 5 == 0 ? 4 : i % 3 == 0 ? 1 : 3, true, true,
                    i % 5 < 2 ? sign * (120 + i * 17 % 100) : 0), random);
        }
        for (int i = 0; i < 15; i++) {
            boolean die = i < 10, left = i % 2 == 0;
            prepare(new Cargo(die ? null : "kanta" + (i - 9) + "@2x.png", die ? i % 5 + 1 : 0,
                    left ? 26 : 74, 68 + i * 13 % 64, left ? 18 : 82, left ? 36 : 64,
                    die ? 52 : 78 + i % 3 * 8, i * 7 % 15, 0, 0, left ? 24 : -24, left ? 28 : -28,
                    i % 4 == 0 ? 4 : die ? 0 : i % 3 == 0 ? 1 : 3, true, true, 0), random);
        }
        cargo.sort(Comparator.comparingInt(item -> item.cargo().depth()));
        double lastIntake = 0;
        for (Intake item : cargo) {
            Cargo plan = item.cargo();
            lastIntake = Math.max(lastIntake, plan.delay() + 1.95 + plan.order() * .04 - .25);
        }
        intakeShakeEnd = Math.min(3.8, lastIntake);
    }

    void translateIntake(Canvas canvas, double time, double density) {
        if (time <= 0 || time >= intakeShakeEnd) return;
        double fraction = time / intakeShakeEnd;
        double amplitude = Math.min(5.5, Math.min(width, height) * .014)
                * 1.20 * Math.min(1, time / .035) * Math.pow(1 - fraction, .9);
        double cycles = 3 * time - .9 * time * time / intakeShakeEnd
                + 18 * .055 * (1 - Math.exp(-time / .055));
        double phase = 2 * Math.PI * cycles, scale = density * amplitude / 1.1;
        canvas.translate((float) (scale * Math.sin(phase)),
                (float) (scale * .45 * Math.sin(phase * .82 + .7)));
    }

    private void prepare(Cargo item, Random random) {
        double x = clamp(50 + (item.x() - 50) * 1.5 + (random.nextDouble() * 2 - 1) * 3, -6, 106);
        double c1 = clamp(50 + (item.c1() - 50) * 1.5 + (random.nextDouble() * 2 - 1) * 5, -15, 115);
        double c2 = clamp(50 + (item.c2() - 50) * 1.5 + (random.nextDouble() * 2 - 1) * 5, -15, 115);
        double y = item.y() + random.nextDouble() * 8;
        double drift = Math.copySign(clamp(Math.abs(item.drift()) * (1.4 + random.nextDouble() * .2), 18, 58), item.drift());
        double rotation = item.copied() ? item.rotation() : clamp(item.rotation() + random.nextDouble() * 24 - 12, -35, 35);
        double dieRotation = item.value() > 0 ? random.nextDouble() * 80 - 40 : 0;
        cargo.add(new Intake(item, x, y, c1, c2, drift, rotation, dieRotation, cargo.size() % 6));
    }

    void draw(Canvas canvas, Paint paint, Map<String, Bitmap> images, Bitmap wood, double time) {
        Pose pose = rig(time);
        double x = width / 2 + pose.x(), y = rigHeight * .45 + pose.y();
        for (Intake item : cargo) {
            if (item.cargo().depth() < 2) drawCargo(canvas, paint, images, wood, pose, x, y, item, time + .25);
        }
        int saved = canvas.save();
        canvas.translate((float) x, (float) y);
        canvas.rotate((float) pose.rotation());
        canvas.scale((float) pose.sx(), (float) pose.sy());
        drawBeam(canvas, paint, images.get(PACK + LEFT), -.40, 1.32, beamAlpha(leftBeam, time));
        drawBeam(canvas, paint, images.get(PACK + RIGHT), -.0225, 1.455, beamAlpha(rightBeam, time));
        canvas.restoreToCount(saved);
        for (Intake item : cargo) {
            if (item.cargo().depth() >= 2) drawCargo(canvas, paint, images, wood, pose, x, y, item, time + .25);
        }
        saved = canvas.save();
        canvas.translate((float) x, (float) y);
        canvas.rotate((float) pose.rotation());
        canvas.scale((float) pose.sx(), (float) pose.sy());
        int frame = time < .2 ? 1 : 1 + (int) ((time - .2) / .11) % 4;
        double tabletScale = width >= 600 && height >= 850 && height > width ? .8 : 1;
        drawFit(canvas, paint, images.get(PACK + saucer(frame)), 0, rigHeight * .05,
                rigWidth * tabletScale, rigHeight * tabletScale, 1);
        canvas.restoreToCount(saved);
    }

    private void drawBeam(Canvas canvas, Paint paint, Bitmap image, double left, double width, double alpha) {
        if (image == null || alpha <= 0) return;
        double w = width * rigWidth, h = w * image.getHeight() / image.getWidth() * .96;
        double x = (left - .5) * rigWidth, y = rigHeight * .21 - 40;
        ink.set((float) x, (float) y, (float) (x + w), (float) (y + h));
        paint.setAlpha((int) Math.round(255 * alpha));
        canvas.drawBitmap(image, null, ink, paint);
        paint.setAlpha(255);
    }

    private void drawCargo(Canvas canvas, Paint paint, Map<String, Bitmap> images, Bitmap wood, Pose pose,
                           double rigX, double rigY, Intake item, double time) {
        Cargo spec = item.cargo();
        double age = time - spec.delay(), travel = 1.95 + spec.order() * .04;
        if (age < 0 || age >= travel + .01) return;
        double p = unit(age / travel), m = .14 * p + .86 * p * p;
        double heading = Math.toRadians(pose.rotation());
        double intakeX = (rigWidth * (INTAKE_RATIOS[(int) spec.order() % 3] - .5) + .5) * pose.sx();
        double intakeY = (rigHeight * .33 + .5) * pose.sy();
        double targetX = rigX + intakeX * Math.cos(heading) - intakeY * Math.sin(heading);
        double targetY = rigY + intakeX * Math.sin(heading) + intakeY * Math.cos(heading);
        double wobble = Math.sin(p * Math.PI * 2 * (2.2 + spec.order() % 4 * .32)) * Math.sin(Math.PI * m);
        double margin = spec.size() + 66;
        double startX = spec.side() ? (spec.x() < 50 ? -margin : width + margin) : width * item.x() / 100;
        double x = bezier(startX, width * item.c1() / 100, width * item.c2() / 100, targetX, m);
        double y = mix(height * item.y() / 100, targetY, m);
        double size = spec.size() * (1.4 - .8 * Math.pow(m, 1.18));
        double alpha = spec.side() || spec.delay() == 0 ? 1 : 1 - Math.pow(1 - unit(age / .12), 2);
        double rotation = item.rotation() * (1 - m) + spec.wobble() * wobble + spec.spin() * Math.sin(Math.PI * m);
        if (spec.value() > 0) rotation = clamp(item.dieRotation() * Math.sin(Math.PI * p)
                + item.dieRotation() * .35 * Math.sin(3 * Math.PI * p) * Math.sin(Math.PI * p), -40, 40);
        int saved = canvas.save();
        canvas.translate((float) (x + item.drift() * wobble), (float) y);
        canvas.rotate((float) rotation);
        if (spec.value() == 0) {
            drawFit(canvas, paint, images.get(PACK + spec.art()), 0, 0, size, size, alpha);
        } else if (wood != null) {
            double squeeze = .2 * Math.sin(4 * Math.PI * p) * Math.sin(Math.PI * p);
            canvas.scale((float) (1 + squeeze), (float) (1 / (1 + squeeze)));
            int left = item.atlasColumn() * 152, top = (spec.value() - 1) * 152;
            face.set(left, top, left + 152, top + 152);
            float half = (float) size / 2;
            ink.set(-half, -half, half, half);
            paint.setAlpha((int) Math.round(255 * alpha));
            canvas.drawBitmap(wood, face, ink, paint);
            paint.setAlpha(255);
        }
        canvas.restoreToCount(saved);
    }

    private void drawFit(Canvas canvas, Paint paint, Bitmap image, double x, double y,
                         double maxWidth, double maxHeight, double alpha) {
        if (image == null) return;
        double scale = Math.min(maxWidth / image.getWidth(), maxHeight / image.getHeight());
        double w = image.getWidth() * scale / 2, h = image.getHeight() * scale / 2;
        ink.set((float) (x - w), (float) (y - h), (float) (x + w), (float) (y + h));
        paint.setAlpha((int) Math.round(255 * alpha));
        canvas.drawBitmap(image, null, ink, paint);
        paint.setAlpha(255);
    }

    private Pose rig(double time) {
        if (time >= 2.62) {
            double t = time - 2.62;
            return new Pose(lane * width * hermite(EXIT_X, EXIT_XT, t), height * hermite(EXIT_Y, EXIT_YT, t),
                    lane * hermite(EXIT_R, EXIT_RT, t), hermite(EXIT_SX, EXIT_SXT, t), hermite(EXIT_SY, EXIT_SYT, t));
        }
        Pose pose;
        if (time < .45) {
            pose = entry(time);
        } else {
            int i = 0;
            while (i < DRIFT_TIMES.length - 2 && time >= DRIFT_TIMES[i + 1]) i++;
            double p = sine((time - DRIFT_TIMES[i]) / (DRIFT_TIMES[i + 1] - DRIFT_TIMES[i]));
            pose = new Pose(mix(DRIFT_POSES[i][0], DRIFT_POSES[i + 1][0], p),
                    height * mix(DRIFT_POSES[i][1], DRIFT_POSES[i + 1][1], p),
                    mix(DRIFT_POSES[i][2], DRIFT_POSES[i + 1][2], p), 1, 1);
        }
        if (time < .3 || time >= .9) return pose;
        double a = Math.toRadians(entry(.3).rotation());
        double measured = Math.abs(rigWidth * Math.sin(a)) + Math.abs(rigHeight * Math.cos(a));
        double q = (time - .3) / .6, spring = 18 * (1 - q) * Math.sin(3 * Math.PI * q) * rigHeight / measured;
        return new Pose(pose.x(), pose.y() + spring, pose.rotation(), 1, 1);
    }

    private Pose entry(double time) {
        double[] l = ENTER_LANES[entry];
        double f = 1 - Math.pow(1 - unit(time / .45), 3), e = Math.pow(1 - f, 1.35) * Math.sin(Math.PI * f);
        return new Pose(width * (bezier(l[1], l[3], l[5], 0, f) + l[0] * .018 * Math.sin(5 * Math.PI * f) * e),
                height * (bezier(l[2], l[4], l[6], .04, f) + .01 * Math.sin(4 * Math.PI * f) * e),
                l[7] * (1 - f) + l[0] * 4 * Math.sin(4 * Math.PI * f) * e, 1, 1);
    }

    private static double hermite(double[] values, double[] slopes, double t) {
        int i = 0;
        while (i < KNOTS.length - 2 && t >= KNOTS[i + 1]) i++;
        double d = KNOTS[i + 1] - KNOTS[i], p = unit((t - KNOTS[i]) / d), p2 = p * p, p3 = p2 * p;
        return (2 * p3 - 3 * p2 + 1) * values[i] + (p3 - 2 * p2 + p) * d * slopes[i]
                + (-2 * p3 + 3 * p2) * values[i + 1] + (p3 - p2) * d * slopes[i + 1];
    }

    private static List<BeamStep> beamSteps(boolean left, Random random) {
        List<BeamStep> steps = new ArrayList<>();
        double cursor = .34;
        if (left) {
            steps.add(new BeamStep(cursor, .20, 1, 1));
            cursor = .54;
        } else {
            for (double level : new double[]{.5, .6, .4, 1}) {
                steps.add(new BeamStep(cursor, .068, level, 0));
                cursor += .075;
            }
        }
        while (cursor <= 2.78) {
            double[] cycle = {1, .9, .5, .6, .3};
            for (int i = cycle.length - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                double hold = cycle[i];
                cycle[i] = cycle[j];
                cycle[j] = hold;
            }
            for (double level : cycle) {
                if (cursor > 2.78) break;
                steps.add(new BeamStep(cursor, .068, level, 0));
                cursor += .075;
            }
        }
        double[] levels = left ? new double[]{1, 0, .85, 0, .65, 0, .4, 0}
                : new double[]{0, 1, 0, .75, 0, .55, 0, 0};
        for (int i = 0; i < levels.length; i++) steps.add(new BeamStep(2.855 + i * .011, .009, levels[i], i == 7 ? 3 : 2));
        return steps;
    }

    private static double beamAlpha(List<BeamStep> steps, double time) {
        if (time >= 2.94) return 0;
        double from = 0;
        for (BeamStep step : steps) {
            if (time < step.start()) break;
            double p = unit((time - step.start()) / step.duration());
            double eased = switch (step.ease()) {
                case 1 -> p * p * p;
                case 2 -> p < .5 ? 2 * p * p : 1 - Math.pow(-2 * p + 2, 2) / 2;
                case 3 -> 1 - Math.pow(1 - p, 3);
                default -> p;
            };
            if (p < 1) return mix(from, step.target(), eased);
            from = step.target();
        }
        return from;
    }

    private static String saucer(int frame) { return "saucer" + frame + "@2x.png"; }
    private static double unit(double p) { return clamp(p, 0, 1); }
    private static double clamp(double p, double min, double max) { return Math.max(min, Math.min(max, p)); }
    private static double mix(double a, double b, double p) { return a + (b - a) * p; }
    private static double sine(double p) { return (1 - Math.cos(Math.PI * unit(p))) / 2; }
    private static double bezier(double a, double b, double c, double d, double p) {
        double q = 1 - p;
        return q * q * q * a + 3 * q * q * p * b + 3 * q * p * p * c + p * p * p * d;
    }
}
