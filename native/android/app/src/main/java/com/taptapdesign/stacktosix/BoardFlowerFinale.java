package com.taptapdesign.stacktosix;

import java.util.Random;

/** Nine original Flower canopy layers and three authored petal bursts. */
final class BoardFlowerFinale {
    private static final double[][] DEPTHS = {{.5,2.5,4.5,6.5,7.5,3.5,5.5,1.5,4.5},
            {1.5,3.5,5.5,7.5,6.5,4.5,2.5,5.5,3.5},{2.5,4.5,6.5,7.5,5.5,3.5,1.5,6.5,4.5}};
    private static final double[][] ORIGINS = {{-34,12},{28,-18},{-22,-32},{38,20},{-42,-6},{18,30},{6,-38},{44,-10}};
    private static final double[] WAVES = {.1, .905, 1.71};

    record Pose(double x, double y, double rotation, double scale, double alpha, double depth) {}
    record Petal(int asset, double depth, double size, double angle, double distance, double curve,
                 double x, double y, double rotation, double spin, double turns, double phase,
                 double swirl, double delay) {
        Pose sample(double time) {
            double p = (time - delay) / (1.12 * .92);
            if (p < 0 || p >= 1) return null;
            double wind = Math.sin(Math.PI * p), oscillation = Math.sin(p * Math.PI * 2 * turns + phase);
            double side = wind * curve + oscillation * swirl * wind;
            double enter = Math.min(1, p / .14), exit = Math.max(0, (p - .78) / .22);
            return new Pose(x + Math.cos(angle) * distance * p - Math.sin(angle) * side,
                    y + Math.sin(angle) * distance * p + Math.cos(angle) * side,
                    Math.toDegrees(rotation + spin * p + oscillation * .16),
                    (.82 + enter * .36) * (1 - exit * .36), Math.min(1, p / .1) * (1 - exit),
                    p >= .28 ? 8.5 : depth);
        }
    }

    record Bush(int index, double rotation, double size, double bounce, double drop) {
        Pose sample(double time) {
            double enter = .07 + index * .04, settle = enter + .24, exit = 1.01 + index * .04;
            if (time < enter || time >= exit + .30 || index < 2 && time >= 1.01) return null;
            double scale, y = 0, alpha = 1;
            if (time < settle) {
                double p = (time - enter) / .24 - 1;
                alpha = 1 + p * p * (3 * p + 2);
                scale = size * 1.2 * alpha;
            } else if (time < settle + .1) {
                scale = size * (1.2 - .2 * BoardCoreFinaleMotion.cubicOut((time - settle) / .1));
            } else {
                double phase = Math.max(0, Math.min(time, exit) - settle - .1) % .8 / .4;
                double p = elastic(phase <= 1 ? phase : 2 - phase);
                scale = BoardCoreFinaleMotion.mix(size, bounce, p);
                y = drop * p;
                if (time >= exit + .13) {
                    double t = (time - exit - .13) / .17;
                    alpha = 1 - t * t * (3 * t - 2);
                    scale *= alpha;
                }
            }
            return new Pose(0, y, rotation, scale, alpha, index);
        }
    }

    final Petal[] petals;
    final Bush[] canopy = new Bush[9];
    final Pose[] poses = new Pose[27];

    BoardFlowerFinale(Random r) {
        petals = petals(r);
        for (int i = 0; i < canopy.length; i++) {
            double rotation = BoardCoreFinaleMotion.centered(r) * 20;
            double size = (1 + r.nextDouble() * .52) * .9775;
            canopy[i] = new Bush(i, rotation, size, size * (1.02 + r.nextDouble() * .06),
                    BoardCoreFinaleMotion.centered(r) * 4);
        }
    }

    static Petal[] petals(Random r) {
        Petal[] result = new Petal[27];
        for (int wave = 0; wave < WAVES.length; wave++) {
            for (int i = 0; i < 9; i++) {
                int asset = (int) (r.nextDouble() * 6) + 1;
                double depth = DEPTHS[wave][i];
                double[] origin = ORIGINS[(int) Math.round(depth - .5)];
                double size = (26 + r.nextDouble() * 42) * 1.428;
                double angle = Math.PI * 2 * i / 9 + BoardCoreFinaleMotion.centered(r) * .9;
                double distance = 190 + r.nextDouble() * 260;
                double curve = BoardCoreFinaleMotion.sign(r) * (28 + r.nextDouble() * 58);
                double x = origin[0] + BoardCoreFinaleMotion.centered(r) * 30;
                double y = origin[1] + BoardCoreFinaleMotion.centered(r) * 24;
                double rotation = BoardCoreFinaleMotion.centered(r) * .48, spin = BoardCoreFinaleMotion.centered(r) * 1.05;
                double turns = 1.15 + r.nextDouble() * .85, phase = r.nextDouble() * Math.PI * 2;
                double swirl = 13 + r.nextDouble() * 24, delay = WAVES[wave] + i * (.035 + r.nextDouble() * .01);
                result[wave * 9 + i] = new Petal(asset, depth, size, angle, distance, curve, x, y,
                        rotation, spin, turns, phase, swirl, delay);
            }
        }
        return result;
    }

    void sample(double time) {
        for (int i = 0; i < petals.length; i++) poses[i] = petals[i].sample(time);
    }

    private static double elastic(double p) {
        return p < .5 ? (1 - elasticOut(1 - p * 2)) / 2 : .5 + elasticOut((p - .5) * 2) / 2;
    }

    private static double elasticOut(double p) {
        return p == 0 || p == 1 ? p : Math.pow(2, -10 * p) * Math.sin((p - .25 / 4) * Math.PI * 2 / .25) + 1;
    }
}
