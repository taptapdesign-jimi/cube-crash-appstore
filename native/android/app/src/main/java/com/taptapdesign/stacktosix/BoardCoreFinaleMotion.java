package com.taptapdesign.stacktosix;

import java.util.Random;

/** Original Star radial field, Magnet bolt paths, and Juice PNG routes. */
final class BoardCoreFinaleMotion {
    record Pose(double x, double y, double scale, double alpha, double rotation) {}
    record Star(double x, double y, double size, double delay, double launch, double travel, Pose[] poses) {
        double end() { return delay + launch + travel; }
        Pose sample(double time) {
            double local = time - delay;
            if (local < 0 || time >= end()) return null;
            if (local < launch) return interpolate(poses[0], poses[1], local / launch);
            double clock = sine((local - launch) / travel) * 4;
            int index = Math.min(3, (int) clock);
            return interpolate(poses[index + 1], poses[index + 2], clock - index);
        }
    }

    record Bolt(int index, double x, double y, double size, double delay, double repeat,
                double[] durations, Pose[] poses) {
        Pose sample(double seconds) {
            double local = seconds - delay;
            if (local < 0) return null;
            double cycle = durations[0] + durations[1] + durations[2] + durations[3];
            double time = local % (cycle + repeat);
            if (time >= cycle) return null;
            double start = 0;
            for (int i = 0; i < durations.length; i++) {
                double end = start + durations[i];
                if (time < end) {
                    double p = (time - start) / durations[i];
                    return interpolate(poses[i], poses[i + 1], i == 0 ? cubicOut(p) : i == 3 ? p*p*p : p);
                }
                start = end;
            }
            return null;
        }
    }

    record Bubble(int index, double birth, double duration, double alpha, double initial, double finish,
                  double[] x, double[] y) {
        Pose sample(double seconds, double sizeCeiling) {
            double elapsed = seconds - birth;
            if (elapsed < 0 || elapsed >= duration) return null;
            double clock = sine(elapsed / duration) * 5, grow = clamp(elapsed / (duration * .45));
            int i = Math.min(4, (int) clock);
            double scale = mix(initial, finish, 1 - (1 - grow) * (1 - grow));
            return new Pose(mix(x[i], x[i + 1], clock - i), mix(y[i], y[i + 1], clock - i),
                    Math.min(sizeCeiling, scale), alpha, 0);
        }
    }

    record JuiceProp(double x, double startY, double endY, double size, double delay, double duration,
                     double accel, double drift, double amplitude, double cycles, double phase, int direction,
                     double secondaryCycles, double secondaryPhase, double rotationAmplitude, double rotationCycles,
                     double rotationPhase, int rotationDirection) {
        Pose sample(double time) {
            if (time < delay || time >= delay + duration) return null;
            double p = clamp((time - delay) / duration), upward = p + accel * p * (p - 1);
            double envelope = Math.sin(Math.min(1, p * 5) * Math.PI / 2);
            double main = Math.sin(phase + p * 2 * Math.PI * cycles);
            double secondary = Math.sin(secondaryPhase + p * 2 * Math.PI * secondaryCycles);
            return new Pose(x + drift * p + direction * amplitude * (main * .75 + secondary * .25) * envelope,
                    mix(startY, endY, upward), 1, 1,
                    rotationDirection * rotationAmplitude * Math.sin(rotationPhase + p * 2 * Math.PI * rotationCycles) * envelope);
        }
    }

    private BoardCoreFinaleMotion() {}

    static Star[] stars(double width, double height, Random r) {
        Star[] result = new Star[26];
        for (int i = 0; i < result.length; i++) result[i] = star(width, height, i, result.length, false, r);
        return result;
    }

    static Star star(double width, double height, int i, int count, boolean cloth, Random r) {
        width = Math.max(320, width);
        height = Math.max(520, height);
        double angle = (double) i / count * 2 * Math.PI + centered(r) * .95;
        double dx = Math.cos(angle), dy = Math.sin(angle), lane = 28 + r.nextDouble() * Math.min(105, width * .22);
        double x = width / 2 + dx * lane + centered(r) * 36, y = height / 2 + dy * lane + centered(r) * 36;
        double spread = Math.min(Math.max(width, height) * (.38 + r.nextDouble() * .28), 500 + r.nextDouble() * 190);
        double a = spread * (.22 + r.nextDouble() * .08), b = spread * (.54 + r.nextDouble() * .1);
        double boostDraw = r.nextDouble();
        double boost = cloth && boostDraw < .55 ? 1 + r.nextDouble() * .4 : 1;
        double size = (26 + r.nextDouble() * 42) * (1 - (double) i / (count - 1) * .24) * boost;
        double scale = .85 + r.nextDouble() * .5, alpha = .42 + r.nextDouble() * .58;
        double blink = Math.min(1, alpha + .22 + r.nextDouble() * .28), startRotation = centered(r) * 360;
        double exitRotation = startRotation + centered(r) * 28;
        double delay = Math.min(1.35, i * 1.3 / (count - 1) + r.nextDouble() * .05);
        boolean fast = r.nextDouble() < .55;
        double launch = fast ? .04 + r.nextDouble() * .02 : .06 + r.nextDouble() * .025;
        double travel = fast ? .58 + r.nextDouble() * .18 : .78 + r.nextDouble() * .24;
        double px = -dy, py = dx, wobbleA = sign(r) * (22 + r.nextDouble() * 42);
        double wobbleB = -wobbleA * (.45 + r.nextDouble() * .35), lift = centered(r) * 90;
        double x1 = dx * a + px * wobbleA, y1 = dy * a + py * wobbleA + lift * .35;
        double x2 = dx * b + px * wobbleB, y2 = dy * b + py * wobbleB - lift * .2;
        double exit = Math.hypot(width / 2, height / 2) + size + 110 + r.nextDouble() * 110;
        double x4 = dx * exit + px * centered(r) * 86, y4 = dy * exit + py * centered(r) * 86;
        double x3 = mix(x2, x4, .62) - px * wobbleB * .35, y3 = mix(y2, y4, .62) - py * wobbleB * .35;
        double low = alpha * (.38 + r.nextDouble() * .22), launchScale = scale * (1.04 + r.nextDouble() * .06);
        Pose[] poses = {new Pose(0, 0, 0, 0, startRotation),
                new Pose(dx * 14, dy * 14, launchScale, blink, exitRotation),
                new Pose(x1, y1, scale * .92, blink, exitRotation + centered(r) * 18),
                new Pose(x2, y2, scale * 1.02, blink, exitRotation + centered(r) * 28),
                new Pose(x3, y3, scale * .92, low, exitRotation + centered(r) * 24),
                new Pose(x4, y4, scale * .72, 0, exitRotation + centered(r) * 28)};
        double lifetime = cloth ? 1.55 : 1;
        return new Star(Math.round(x), Math.round(y), Math.round(size), delay, launch * lifetime, travel * lifetime, poses);
    }

    static Bolt[] bolts(double width, double height, Random r) {
        width = Math.max(320, width);
        height = Math.max(520, height);
        Bolt[] result = new Bolt[16];
        for (int i = 0; i < result.length; i++) {
            double radius = width * (i % 3 == 0 ? .24 : i % 3 == 1 ? .36 : .5);
            double angle = i / 16.0 * 2 * Math.PI + centered(r) * .75, jitter = .82 + r.nextDouble() * .42;
            r.nextDouble();
            r.nextDouble();
            double x = width / 2 + Math.cos(angle) * radius * jitter + centered(r) * 60;
            double y = height / 2 + Math.sin(angle) * radius * .62 * jitter + centered(r) * 46;
            double size = i % 5 == 0 ? 110 + r.nextDouble() * 52 : 64 + r.nextDouble() * 40;
            double dx = x - width / 2, dy = y - height / 2, length = Math.max(1, Math.hypot(dx, dy));
            double direction = (i % 2 == 0 ? -1 : 1) * -sign(r);
            double move = 54 + r.nextDouble() * 90, split = (22 + r.nextDouble() * 34) * direction;
            double driftX = dx / length * move + split + centered(r) * 14, driftY = dy / length * move * .78 + centered(r) * 11;
            double jitterX = (4 + r.nextDouble() * 8) * 1.3, jitterY = (3 + r.nextDouble() * 7) * 1.3;
            double scale = .72 + r.nextDouble() * .55, rotation = centered(r) * 52;
            double rotationA = centered(r) * 26, rotationB = centered(r) * 28.6, rotationDrift = centered(r) * 28;
            double alpha = .55 + r.nextDouble() * .35, delay = i * .04 + r.nextDouble() * .2;
            double repeat = .08 + r.nextDouble() * .25, scaleA = scale * (1 + r.nextDouble() * .15);
            double durationA = .09 + r.nextDouble() * .05;
            double xB = driftX * .35 + sign(r) * jitterX, yB = driftY * .35 + sign(r) * jitterY;
            double alphaB = alpha * (.6 + r.nextDouble() * .3), durationB = .05 + r.nextDouble() * .05;
            double xC = xB + sign(r) * jitterX * .8, yC = yB + sign(r) * jitterY * .8;
            double alphaC = alpha * (.45 + r.nextDouble() * .25);
            double durationC = .04 + r.nextDouble() * .04, durationD = .12 + r.nextDouble() * .08;
            Pose[] poses = {new Pose(0, 0, .2, 0, rotation),
                    new Pose(driftX * .35, driftY * .35, scaleA, alpha, rotation),
                    new Pose(xB, yB, scaleA, alphaB, rotation + rotationA),
                    new Pose(xC, yC, scaleA, alphaC, rotation + rotationA - rotationB),
                    new Pose(driftX, driftY, scale * .65, 0, rotation + rotationDrift)};
            result[i] = new Bolt(i % 8, Math.round(x), Math.round(y), Math.round(size), delay, repeat,
                    new double[]{durationA, durationB, durationC, durationD}, poses);
        }
        return result;
    }

    static Bubble bubble(double width, double height, double birth, Random r) {
        double select = r.nextDouble();
        int index = select < .2 ? 3 : select < .4 ? 4 : select < .5 ? 5 : select < .6 ? 6 : select < .7 ? 7 : (int)(r.nextDouble() * 3);
        double size = (r.nextDouble() < .5 ? 55 + r.nextDouble() * 35 : 18 + r.nextDouble() * 25)
                * (.75 + r.nextDouble() * .08) / 80;
        double x = centered(r) * width * 1.4 + width / 2, y = height * (.95 + r.nextDouble() * .2);
        double alpha = r.nextDouble() < .85 ? 1 : .8 + r.nextDouble() * .1;
        r.nextDouble();
        double scale = (.5 + r.nextDouble() * .4) * size, endY = -height * (.1 + r.nextDouble() * .15);
        double duration = Math.min(2.1, Math.max(1.1, 1.6 + centered(r) * .6));
        double drift = centered(r) * 100, weave = sign(r) * width * (.1 + r.nextDouble() * .08), travelY = endY - y;
        double[] xs = {x, x + drift * .18 + weave, x + drift * .38 - weave * .92, x + drift * .6 + weave * .78,
                x + drift * .8 - weave * .62, x + drift};
        double[] ys = {y, y + travelY * .18, y + travelY * .38, y + travelY * .6, y + travelY * .8, endY};
        double finish = (.65 + r.nextDouble() * .35) * size;
        return new Bubble(index, birth, duration, alpha, scale, birth >= 1.125 ? scale : finish, xs, ys);
    }

    private static int[] shuffle(Random r) {
        int[] values = {0, 1, 2};
        for (int i = 2; i > 0; i--) {
            int target = (int) (r.nextDouble() * (i + 1));
            int old = values[i];
            values[i] = values[target];
            values[target] = old;
        }
        return values;
    }

    static JuiceProp[] juiceProps(double width, double height, Random r) {
        int[] lanes = shuffle(r), order = shuffle(r);
        double[] sizes = {144, 135, 76}, heights = {1.11, 1.07, 1.025};
        JuiceProp[] result = new JuiceProp[3];
        for (int i = 0; i < result.length; i++) {
            double size = sizes[i], margin = Math.min(width / 2, size / 2 + 6);
            double x = Math.max(margin, Math.min(width - margin, width * (.25 + r.nextDouble() * .5)));
            double room = Math.max(0, Math.min(x - margin, width - margin - x));
            double drift = centered(r) * Math.min(width * .06, room * 2);
            double amplitude = Math.min(width * (.09 + r.nextDouble() * .035), Math.max(0, room - Math.abs(drift)));
            double rotation = 30 + r.nextDouble() * 10, endY = -height * (.15 + r.nextDouble() * .06);
            r.nextDouble();
            r.nextDouble();
            r.nextDouble();
            double cycles = 2 + r.nextDouble() * 2.1, phase = r.nextDouble() * 2 * Math.PI;
            int direction = sign(r);
            double secondary = .65 + r.nextDouble() * 1.35, secondaryPhase = r.nextDouble() * 2 * Math.PI;
            double rotationCycles = 2 + r.nextDouble() * 2, rotationPhase = r.nextDouble() * 2 * Math.PI;
            int rotationDirection = sign(r);
            double lane = .05 + lanes[i] * .4 + r.nextDouble() * .1;
            x = margin + Math.max(0, width - margin * 2) * lane;
            double laneRoom = Math.max(0, Math.min(x - margin, width - margin - x));
            drift = Math.max(-laneRoom * .25, Math.min(laneRoom * .25, drift));
            amplitude = Math.min(amplitude, laneRoom - Math.abs(drift));
            double delay = order[i] * .255 + r.nextDouble() * .04;
            double duration = 1.88 + order[i] * .46 + r.nextDouble() * .1;
            double acceleration = .12 + order[i] * .06 + r.nextDouble() * .04;
            result[i] = new JuiceProp(x, height * heights[i], endY, size, delay, duration, acceleration, drift,
                    amplitude, cycles, phase, direction, secondary, secondaryPhase, rotation, rotationCycles,
                    rotationPhase, rotationDirection);
        }
        return result;
    }

    static double centered(Random r) { return r.nextDouble() - .5; }
    static int sign(Random r) { return r.nextDouble() < .5 ? -1 : 1; }
    static double mix(double a, double b, double p) { return a + (b - a) * p; }
    static double clamp(double t) { return Math.min(1, Math.max(0, t)); }
    static double sine(double t) { return .5 - .5 * Math.cos(Math.PI * clamp(t)); }
    static double cubicOut(double t) { return 1 - Math.pow(1 - clamp(t), 3); }
    private static Pose interpolate(Pose a, Pose b, double p) {
        return new Pose(mix(a.x(), b.x(), p), mix(a.y(), b.y(), p), mix(a.scale(), b.scale(), p),
                mix(a.alpha(), b.alpha(), p), mix(a.rotation(), b.rotation(), p));
    }
}
