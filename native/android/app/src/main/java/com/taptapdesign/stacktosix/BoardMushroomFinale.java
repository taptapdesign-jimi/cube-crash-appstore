package com.taptapdesign.stacktosix;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Original Mushroom growth rows and the bounded field of rising pollen. */
final class BoardMushroomFinale {
    private static final double SCALE = 1.86 / 2.86;
    private static final double[][] SLOTS = {
            {-.08,1.085,1,-1,94},{.08,1.075,.98,1,97},{.24,1.085,1,-1,99},{.40,1.075,.97,1,101},
            {.57,1.085,1,-1,102},{.74,1.075,.98,1,100},{.90,1.085,1,-1,98},{1.06,1.075,.98,1,95},
            {-.02,1.025,.98,1,74},{.13,1.015,1,-1,77},{.28,1.025,.97,1,79},{.43,1.015,1,-1,81},
            {.58,1.025,.98,1,82},{.73,1.015,1,-1,80},{.88,1.025,.97,1,78},{1.03,1.015,.99,-1,75},
            {.02,.965,.95,-1,55},{.18,.955,.98,1,58},{.34,.945,1,-1,60},{.50,.940,.98,1,62},
            {.66,.945,1,-1,61},{.82,.955,.97,1,59},{.98,.965,.96,-1,56},{.04,.925,.93,1,36},
            {.19,.905,.96,-1,39},{.34,.885,.99,1,41},{.50,.875,1,-1,43},{.66,.885,.99,1,42},
            {.81,.905,.96,-1,40},{.96,.925,.93,1,37}
    };
    private static final int[] SPORE_DEPTH = {140, 88, 68, 49, 30};
    private static final int[] SPORE_COLORS = {0xffffbb9f, 0xffffd0a5, 0xffffedc6, 0xfffff7e7, 0xffffebe8};

    record GrowthPose(double x, double y, double rotation, double alpha, double scaleX, double scaleY) {}
    record SporePose(double x, double y, double alpha, double scale) {}
    record Layer(double depth, Growth growth, Spore spore) {}
    record Growth(int index, double birth, double x, double y, double width, double rotation, double depth) {
        double hold() { return (.62 + (20 - index) * .075) * SCALE; }
        double end() { return birth + (.34 + .13 + .16) * .6 * SCALE + hold() + (.12 + .32) * SCALE; }

        GrowthPose sample(double time, double height, double aspect) {
            double local = time - birth;
            if (local < 0 || time >= end()) return null;
            double rise = .34*.6*SCALE, first = .21*.6*SCALE, second = .13*.6*SCALE, third = .16*.6*SCALE;
            double settled = rise + second + third, hold = hold(), anticipate = .12 * SCALE, exit = .32 * SCALE;
            double bitmapHeight = width * aspect, start = height + bitmapHeight * .45, end = height + bitmapHeight;
            double angle = rotation, py = y, alpha = 1, sx = 1, sy = 1;
            if (local < rise) {
                double p = backOut(local / rise, 2.5);
                py = mix(start, y, p);
                angle = rotation * (.25 + .75 * p);
                alpha = p;
            }
            if (local < first) {
                double p = BoardCoreFinaleMotion.cubicOut(local / first);
                sx = mix(.08, 1.14, p);
                sy = mix(.08, .88, p);
            } else if (local < rise) {
                sx = 1.14;
                sy = .88;
            } else if (local < rise + second) {
                double p = BoardCoreFinaleMotion.cubicOut((local - rise) / second);
                sx = mix(1.14, .94, p);
                sy = mix(.88, 1.08, p);
            } else if (local < settled) {
                double p = backOut((local - rise - second) / third, 2.1);
                sx = .94 + .06 * p;
                sy = 1.08 - .08 * p;
            } else if (local >= settled + hold && local < settled + hold + anticipate) {
                double raw = (local - settled - hold) / anticipate, p = 1 - (1 - raw) * (1 - raw);
                sx = 1 + .08 * p;
                sy = 1 - .08 * p;
            } else if (local >= settled + hold + anticipate) {
                double raw = (local - settled - hold - anticipate) / exit;
                double p = backIn(raw, 1.7), q = backIn(raw, 1.9);
                py = mix(y, end, p);
                angle = rotation * (1 - .65 * p);
                sx = mix(1.08, .06, q);
                sy = mix(.92, .06, q);
            }
            return new GrowthPose(x, py, angle, alpha, sx, sy);
        }
    }

    private record Profile(double start, double birth, double travel, double rise, double arrival,
                           double sway, double swaySpeed, double drift, int direction) {}

    static final class Spore {
        final double radius, x, y, target, phase, speed, opacity, rise, sway, drift;
        final Profile profile;
        final int color;
        private double arrived = -1, arrivalAlpha, arrivalScale, alpha, scale = .88;
        private boolean finished;

        Spore(Profile profile, double width, double height, int index, Random random) {
            this.profile = profile;
            radius = 3.2 + random.nextDouble() * 1.28;
            x = width * (.03 + random.nextDouble() * .94);
            y = height * (.70 + profile.start() * .30);
            target = y - height * profile.travel();
            phase = random.nextDouble() * Math.PI * 2;
            speed = 7.2 + random.nextDouble() * 4.8;
            opacity = .82 + random.nextDouble() * .18;
            rise = Math.max(1, (y - target) / profile.rise());
            sway = width * profile.sway();
            drift = width * profile.drift();
            color = SPORE_COLORS[index % SPORE_COLORS.length];
        }

        SporePose sample(double time, double width, double height) {
            double age = time - profile.birth();
            if (age <= 0 || finished) return null;
            double a = Math.sin(age * profile.swaySpeed() + phase) * sway;
            double b = Math.sin(age * profile.swaySpeed() * 1.83 + phase * .61) * sway * .38;
            double px = Math.max(-8, Math.min(width + 8, x + profile.direction() * drift * age + a + b));
            double risingY = y - rise * age + Math.sin(age * 3.4 + phase) * height * .012;
            if (risingY <= target) {
                if (arrived < 0) {
                    arrived = time;
                    arrivalAlpha = alpha;
                    arrivalScale = scale;
                }
                double p = BoardCoreFinaleMotion.clamp((time - arrived) / profile.arrival());
                double pulse = .22 + .78 * (.5 + .5 * Math.sin(p * Math.PI * 4 + phase));
                double flash = Math.exp(-Math.pow((p - .24) / .105, 2));
                alpha = BoardCoreFinaleMotion.clamp((arrivalAlpha * (.42 + pulse * .58) + flash * .52) * (1 - p));
                scale = arrivalScale * (.96 + pulse * .08 + flash * .34);
                if (p >= 1) {
                    finished = true;
                    return null;
                }
            } else {
                double sparkle = BoardCoreFinaleMotion.clamp(.5 + .34 * Math.sin(age * speed + phase)
                        + .16 * Math.sin(age * speed * 1.71 + phase * 1.37));
                alpha = Math.min(1, age / .16) * opacity * (.24 + sparkle * .76);
                scale = .80 + sparkle * .50;
            }
            return new SporePose(px, Math.max(target, risingY), alpha, scale);
        }
    }

    final List<Layer> layers = new ArrayList<>(93);
    private final double[] growthBirth = new double[21];
    private double sporeStart = -1;

    BoardMushroomFinale(double width, double height, Random random) {
        java.util.Arrays.fill(growthBirth, -1);
        for (int i = 0; i < 4; i++) addGrowth(i, width, height, random);
        Profile[] profiles = profiles(random);
        for (int i = 0; i < profiles.length; i++) {
            layers.add(new Layer(SPORE_DEPTH[i % SPORE_DEPTH.length], null, new Spore(profiles[i], width, height, i, random)));
        }
        for (int i = 4; i < 21; i++) addGrowth(i, width, height, random);
        layers.sort(Comparator.comparingDouble(Layer::depth));
    }

    GrowthPose growth(Growth plan, double time, double height, double aspect) {
        if (time < plan.birth()) return null;
        if (growthBirth[plan.index()] < 0) growthBirth[plan.index()] = time;
        return plan.sample(time - growthBirth[plan.index()] + plan.birth(), height, aspect);
    }

    double sporeTime(double time) {
        if (time < .055) return -1;
        if (sporeStart < 0) sporeStart = time;
        double age = time - sporeStart;
        return age >= 5 ? -1 : age;
    }

    boolean finished(double time) {
        if (sporeStart < 0) return false;
        boolean sporeSafetyReached = time - sporeStart >= 5;
        for (Layer layer : layers) {
            Growth plan = layer.growth();
            if (plan != null) {
                double started = growthBirth[plan.index()];
                if (started < 0 || time < started + plan.end() - plan.birth()) return false;
            } else if (!sporeSafetyReached && !layer.spore().finished) {
                return false;
            }
        }
        return true;
    }

    private void addGrowth(int i, double width, double height, Random random) {
        Growth plan = growthPlan(i, width, height, random);
        layers.add(new Layer(plan.depth(), plan, null));
    }

    static Growth growthPlan(int index, double width, double height, Random r) {
        for (int i = 0; i < 5; i++) r.nextDouble();
        if (r.nextDouble() >= .85) r.nextDouble();
        for (int i = 0; i < 4; i++) r.nextDouble();
        double[] slot = SLOTS[(int) Math.round(index * (SLOTS.length - 1) / 20.0)];
        double x = width * slot[0] + BoardCoreFinaleMotion.centered(r) * 12;
        double y = height * slot[1] + BoardCoreFinaleMotion.centered(r) * 8;
        double size = 160 + r.nextDouble() * 40 * slot[2];
        double direction = r.nextDouble() < .5 ? slot[3] : -slot[3];
        return new Growth(index, index * .025 * SCALE, x, y, size, direction * (8 + r.nextDouble() * 7), slot[4]);
    }

    private static Profile[] profiles(Random r) {
        int count = 72;
        int[] starts = ranks(count, r), travels = ranks(count, r);
        Profile[] result = new Profile[count];
        double timeScale = 5.0 / 7.2;
        for (int i = 0; i < count; i++) {
            double start = (starts[i] + r.nextDouble()) / count, travel = .16 + (travels[i] + r.nextDouble()) / count * .60;
            result[i] = new Profile(start, r.nextDouble() * .78 * timeScale, travel,
                    (1.25 + travel * 4.2 + r.nextDouble() * .85) * timeScale, (.20 + r.nextDouble() * .82) * timeScale,
                    .012 + r.nextDouble() * .098, 1.05 + r.nextDouble() * 3.15, .008 + r.nextDouble() * .048,
                    BoardCoreFinaleMotion.sign(r));
        }
        return result;
    }

    private static int[] ranks(int count, Random random) {
        int[] values = new int[count];
        for (int i = 0; i < count; i++) values[i] = i;
        for (int i = count - 1; i > 0; i--) {
            int pick = (int) (random.nextDouble() * (i + 1)), prior = values[i];
            values[i] = values[pick];
            values[pick] = prior;
        }
        return values;
    }

    private static double mix(double a, double b, double p) { return BoardCoreFinaleMotion.mix(a, b, p); }
    private static double backIn(double p, double overshoot) { return ((overshoot + 1) * p - overshoot) * p * p; }
    private static double backOut(double time, double overshoot) {
        double p = BoardCoreFinaleMotion.clamp(time) - 1;
        return 1 + p * p * ((overshoot + 1) * p + overshoot);
    }
}
