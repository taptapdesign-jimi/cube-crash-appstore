package com.taptapdesign.stacktosix;

import java.util.Random;

/** NativeSourceWildShimmerMotion, retained per die and advanced by its board clock. */
final class BoardMagnetShimmerMotion {
    static final double DURATION = 2.56;
    private final Random random;
    private double age, latest = Double.POSITIVE_INFINITY, next;

    BoardMagnetShimmerMotion(long seed) {
        random = new Random(seed);
        next = interval();
    }

    void advance(double elapsed) {
        age += elapsed;
        if (age >= next) {
            latest = next;
            // Native schedules the next delay at the start of the sweep.
            next += interval();
        }
    }

    double local() { return age - latest; }

    private double interval() { return 4 + random.nextDouble() * 4; }

    static double alpha(double t) {
        double seconds = Math.max(0, Math.min(DURATION, t));
        if (seconds < .28) return .3 * (1 - Math.pow(1 - seconds / .28, 3));
        if (seconds < 2.28) return .3;
        return .3 * (1 - Math.pow((seconds - 2.28) / .28, 3));
    }

    static double position(double seconds) {
        double u = Math.max(0, Math.min(1, (seconds - .28) / 2));
        double eased = u < .5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2;
        return -.8 + 1.6 * eased;
    }
}
