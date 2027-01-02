package com.taptapdesign.stacktosix;

import java.util.Random;

/** NativeHoneyFinaleMotion's paired departures, curved hover, and bounded spacing passes. */
final class BoardHoneyFinale {
    record Pose(double x, double y, double scale, double alpha, double rotation) {}
    record Plan(int asset, double x, double y, double size, double delay, double enter, double travel, double exit,
                double startRotation, double buzzA, double buzzB, Pose[] waypoints,
                double edgeX, double edgeY, double outsideX, double outsideY) {
        double end() { return delay + enter + .08 + travel + .09 + exit; }
        Pose sample(double seconds) {
            double t = seconds - delay;
            if (t < 0 || seconds >= end()) return new Pose(x, y, 0, 0, 0);
            Pose pose;
            if (t < enter) {
                pose = interpolate(new Pose(0, 0, .2, 0, startRotation), new Pose(0, 0, 1.24, 1, buzzA),
                        backOut(t / enter, 2.8));
            } else if (t < enter + .08) {
                pose = interpolate(new Pose(0, 0, 1.24, 1, buzzA), waypoints[0], backOut((t - enter) / .08, 1.8));
            } else if (t < enter + .08 + travel) {
                double age = t - enter - .08, progress = age / travel;
                double clock = BoardCoreFinaleMotion.sine(progress) * 5;
                int index = Math.min(4, (int) clock);
                double p = clock - index, u = p * p * (3 - 2 * p);
                Pose a = waypoints[index], b = waypoints[index + 1], before = waypoints[Math.max(0, index - 1)];
                Pose after = waypoints[Math.min(5, index + 2)];
                pose = interpolate(a, b, p);
                double envelope = Math.pow(Math.sin(Math.PI * progress), 2);
                double phase = x * .017 + y * .023 + size * .11 + asset * 1.73;
                double hoverX = (Math.sin(age * 2.9 + phase) * 28 + Math.sin(age * 5.3 + phase * .7) * 12) * envelope;
                double hoverY = (Math.sin(age * 3.7 + phase) * 55 + Math.sin(age * 6.1 + phase * 1.3) * 25) * envelope;
                pose = new Pose(axis(a.x(), b.x(), before.x(), after.x(), u) + hoverX,
                        axis(a.y(), b.y(), before.y(), after.y(), u) + hoverY,
                        pose.scale(), pose.alpha(), pose.rotation() + Math.sin(age * 3.2 + phase) * 4 * envelope);
            } else if (t < enter + .08 + travel + .09) {
                pose = interpolate(waypoints[5], new Pose(edgeX * .96, edgeY * .96, 1.16, 1, buzzB),
                        BoardCoreFinaleMotion.cubicOut((t - enter - .08 - travel) / .09));
            } else {
                double p = BoardCoreFinaleMotion.clamp((t - enter - .08 - travel - .09) / exit);
                pose = interpolate(new Pose(edgeX * .96, edgeY * .96, 1.16, 1, buzzB),
                        new Pose(outsideX, outsideY, 0, 0, buzzA), (3.4 * p - 2.4) * p * p);
            }
            return new Pose(x + pose.x(), y + pose.y(), pose.scale(),
                    BoardCoreFinaleMotion.clamp(pose.alpha()), pose.rotation());
        }
    }

    private static final double[] ANGLES = {.25, -.25, 1, -.75, -.56, .08, .75};
    private static final double[] PAIRS = {.2, .2, .1, .05, .1, .2, .15};
    private static final double[] FLIGHT_SWERVE = {70, 105, 120, 105, 72};
    private static final double[] FLIGHT_FRACTIONS = {.2, .38, .56, .72, .86};
    private static final double[] FLIGHT_SCALES = {1.03, 1.08, 1.13, 1.18, 1.24};
    final Plan[] plans;
    final Pose[] poses;
    final double[] offsetX, offsetY;
    private final int[] visible;

    BoardHoneyFinale(double width, double height, Random random) {
        plans = make(width, height, random);
        poses = new Pose[plans.length];
        offsetX = new double[plans.length];
        offsetY = new double[plans.length];
        visible = new int[plans.length];
    }

    static Plan[] make(double width, double height, Random r) {
        width = Math.max(320, width);
        height = Math.max(520, height);
        final int count = 16;
        int[] assets = new int[count];
        for (int i = 0; i < count; i++) assets[i] = i % 7 + 1;
        for (int i = count - 1; i > 0; i--) {
            int pick = (int) (r.nextDouble() * (i + 1)), prior = assets[i];
            assets[i] = assets[pick];
            assets[pick] = prior;
        }
        Plan[] result = new Plan[count];
        for (int i = 0; i < count; i++) {
            int asset = assets[i];
            double theta = Math.PI * ANGLES[asset - 1] + centered(r) * .16;
            r.nextDouble();
            double forward = 18 + r.nextDouble() * 88, lateral = centered(r) * 190;
            double dx = Math.cos(theta), dy = Math.sin(theta);
            double x = width / 2 + dx * forward - dy * lateral, y = height / 2 + dy * forward + dx * lateral;
            double size = 58 + r.nextDouble() * 17;
            for (int draw = 0; draw < 5; draw++) r.nextDouble();
            double jitterX = (2.5 + r.nextDouble() * 5) * 1.05, jitterY = (2 + r.nextDouble() * 4) * 1.05;
            double startRotation = centered(r) * 20;
            for (int draw = 0; draw < 4; draw++) r.nextDouble();
            double pair = 0;
            for (int j = 0; j < i / 2; j++) pair += PAIRS[j];
            double delay = pair * .72 + i % 2 * .018 + r.nextDouble() * .008;
            double side = BoardCoreFinaleMotion.sign(r);
            double[] bends = new double[5], rotations = new double[5];
            for (int j = 0; j < 5; j++) bends[j] = centered(r) * FLIGHT_SWERVE[j] * 2;
            for (int j = 0; j < 5; j++) rotations[j] = centered(r) * 15;
            double margin = size * .72;
            double horizontal = dx > .001 ? (width + margin - x) / dx : dx < -.001 ? (-margin - x) / dx : Double.POSITIVE_INFINITY;
            double vertical = dy > .001 ? (height + margin - y) / dy : dy < -.001 ? (-margin - y) / dy : Double.POSITIVE_INFINITY;
            double distance = Math.max(120, Math.min(horizontal, vertical));
            double edgeX = dx * distance, edgeY = dy * distance;
            double outside = distance + size * (.72 + r.nextDouble() * .35);
            double buzzA = side * (6 + r.nextDouble() * 2.5), buzzB = -side * (6 + r.nextDouble() * 2.5);
            double enter = .13 + r.nextDouble() * .035;
            Pose[] waypoints = new Pose[6];
            waypoints[0] = new Pose(0, 0, 1, 1, buzzB);
            for (int j = 0; j < 5; j++) {
                double sign = j % 2 == 0 ? 1 : -1;
                double jx = j == 4 ? 0 : sign * side * jitterX;
                double jy = j == 4 ? 0 : -sign * side * jitterY;
                waypoints[j + 1] = new Pose(edgeX * FLIGHT_FRACTIONS[j] - dy * bends[j] + jx,
                        edgeY * FLIGHT_FRACTIONS[j] + dx * bends[j] + jy, FLIGHT_SCALES[j], 1, rotations[j]);
            }
            double travel = 1.2 + r.nextDouble() * .12, exit = .2 + r.nextDouble() * .04;
            result[i] = new Plan(asset, Math.round(x), Math.round(y), size, delay, enter, travel, exit,
                    startRotation, buzzA, buzzB, waypoints, edgeX, edgeY, dx * outside, dy * outside);
        }
        return result;
    }

    void sample(double time) {
        int count = 0;
        for (int i = 0; i < plans.length; i++) {
            poses[i] = plans[i].sample(time);
            if (poses[i].alpha() > .02) visible[count++] = i;
            offsetX[i] *= .9;
            offsetY[i] *= .9;
        }
        for (int pass = 0; pass < 8; pass++) {
            for (int i = 0; i < count; i++) {
                int first = visible[i];
                double x = poses[first].x() + offsetX[first], y = poses[first].y() + offsetY[first];
                for (int j = i + 1; j < count; j++) {
                    int second = visible[j];
                    double min = (plans[first].size() * Math.max(0, poses[first].scale())
                            + plans[second].size() * Math.max(0, poses[second].scale())) * .5 * 1.6;
                    double dx = poses[second].x() + offsetX[second] - x;
                    double dy = poses[second].y() + offsetY[second] - y, distance = Math.hypot(dx, dy);
                    if (distance >= min) continue;
                    if (distance < .001) {
                        double angle = i * 2.399963229728653 + j * .71;
                        dx = Math.cos(angle);
                        dy = Math.sin(angle);
                        distance = 1;
                    }
                    double correction = (min - distance) * .51;
                    double cx = dx / distance * correction, cy = dy / distance * correction;
                    offsetX[first] -= cx;
                    offsetY[first] -= cy;
                    offsetX[second] += cx;
                    offsetY[second] += cy;
                }
            }
        }
    }

    private static double centered(Random r) { return BoardCoreFinaleMotion.centered(r); }

    private static double axis(double a, double b, double before, double after, double u) {
        double u2 = u * u, u3 = u2 * u;
        return (2*u3 - 3*u2 + 1)*a + (u3 - 2*u2 + u)*(b - before)*.5
                + (-2*u3 + 3*u2)*b + (u3 - u2)*(after - a)*.5;
    }

    private static double backOut(double time, double overshoot) {
        double p = BoardCoreFinaleMotion.clamp(time) - 1;
        return 1 + p * p * ((overshoot + 1) * p + overshoot);
    }

    private static Pose interpolate(Pose a, Pose b, double t) {
        return new Pose(BoardCoreFinaleMotion.mix(a.x(), b.x(), t), BoardCoreFinaleMotion.mix(a.y(), b.y(), t),
                BoardCoreFinaleMotion.mix(a.scale(), b.scale(), t), BoardCoreFinaleMotion.mix(a.alpha(), b.alpha(), t),
                BoardCoreFinaleMotion.mix(a.rotation(), b.rotation(), t));
    }
}
