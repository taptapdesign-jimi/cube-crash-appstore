package com.taptapdesign.stacktosix;

import java.util.Random;

/** Cubero's cloth field shares the original radial paths and per-cloth deformation. */
final class BoardCuberoFinale {
    record WavePose(double skew, double xScale, double yScale, double rotation, double x) {}
    record Cloth(BoardCoreFinaleMotion.Star burst, double delay, double duration, int repeats, WavePose target) {
        WavePose sample(double time) {
            double elapsed = time - delay, tail = .14 * 1.05, cycle = duration + tail;
            if (elapsed < 0 || elapsed >= cycle * (repeats + 1)) return new WavePose(0, 1, 1, 0, 0);
            int iteration = (int) (elapsed / cycle);
            double clock = elapsed - iteration * cycle;
            if (iteration % 2 == 1) clock = cycle - clock;
            double p = clock < duration ? BoardCoreFinaleMotion.sine(clock / duration)
                    : 1 - Math.sin((clock - duration) / tail * Math.PI / 2);
            return new WavePose(target.skew() * p, 1 + (target.xScale() - 1) * p,
                    1 + (target.yScale() - 1) * p, target.rotation() * p, target.x() * p);
        }
    }

    final Cloth[] cloths = new Cloth[14];
    final double duration;

    BoardCuberoFinale(double width, double height, Random random) {
        double end = 0;
        for (int i = 0; i < cloths.length; i++) {
            var burst = BoardCoreFinaleMotion.star(width, height, i, cloths.length, true, random);
            double delay = burst.delay() + random.nextDouble() * .16;
            double lifetime = burst.launch() + burst.travel();
            int repeats = Math.max(1, Math.min(7, (int) Math.round(lifetime / (.36 * 1.05))));
            double skew = BoardCoreFinaleMotion.sign(random) * (5 + random.nextDouble() * 5) * 1.35;
            double waveX = 1 - (.045 + random.nextDouble() * .035) * 1.35;
            double waveY = 1 + (.035 + random.nextDouble() * .045) * 1.35;
            double rotation = BoardCoreFinaleMotion.sign(random) * (2 + random.nextDouble() * 3) * 1.35;
            double translation = BoardCoreFinaleMotion.sign(random) * (1 + random.nextDouble() * 2) * 1.35;
            double time = (.24 + random.nextDouble() * .12) * 1.05;
            cloths[i] = new Cloth(burst, delay, time, repeats, new WavePose(skew, waveX, waveY, rotation, translation));
            end = Math.max(end, burst.end());
        }
        duration = Math.max(1.2, end + .45) + .05;
    }
}
