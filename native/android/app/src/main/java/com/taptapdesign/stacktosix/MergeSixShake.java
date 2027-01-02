package com.taptapdesign.stacktosix;

import java.util.Random;

/** Board translation from the iOS NativeSixSourceShakeGraph, sampled by the contact clock. */
final class MergeSixShake {
    private final float step, duration, recovery;
    private final boolean sinusoidal;
    private final float[] horizontal, vertical;

    private MergeSixShake(float strength, int duration, int steps, boolean sinusoidal, long seed) {
        this(strength, duration, steps, sinusoidal, 1, seed);
    }

    private MergeSixShake(float strength, int duration, int steps, boolean sinusoidal, float verticalScale, long seed) {
        this.duration = duration;
        this.step = (float) duration / steps;
        this.recovery = Math.min(120, duration * .45f);
        this.sinusoidal = sinusoidal;
        horizontal = new float[steps + 2];
        vertical = new float[steps + 2];
        Random random = new Random(seed);
        for (int i = 0; i < steps; i++) {
            float remaining = 1 - (float) i / steps;
            float amplitude = strength * remaining * remaining;
            horizontal[i + 1] = (random.nextFloat() * 2 - 1) * amplitude;
            vertical[i + 1] = (random.nextFloat() * 2 - 1) * amplitude * verticalScale;
        }
    }

    static MergeSixShake ordinary(int depth, long seed) {
        int strength = Math.round(Math.min(24, 10 + Math.max(1, depth) * 3) * .45f);
        return new MergeSixShake(strength, 320, 18, false, seed);
    }

    static MergeSixShake wild(String archetype, boolean terminal, int targets, long seed) {
        boolean explosive = "wild-tnt".equals(archetype);
        boolean longer = "wild".equals(archetype) || "wild-juice".equals(archetype);
        int multiplier = terminal ? 0 : explosive ? Math.min(4, targets + 1) : 2;
        int strength = Math.min(28, 12 + Math.max(1, multiplier) * 4);
        if (explosive) strength = Math.round(Math.min(100, strength * 5) * .4f);
        if (longer) strength = Math.round(strength * 1.25f);
        return new MergeSixShake(strength, longer ? 520 : 260, longer ? 32 : 16, true, seed);
    }

    static MergeSixShake meterLanding(long seed) {
        return new MergeSixShake(14, 380, 18, false, .85f, seed);
    }

    static MergeSixShake magnetPull(long seed) {
        return new MergeSixShake(28, 360, 28, true, seed);
    }

    static MergeSixShake laserImpact(int index, long seed) {
        float strength = (index < 2 ? 8 : index == 2 ? 11.25f : 15) * 1.92f;
        return new MergeSixShake(strength, index == 3 ? 220 : 180, index == 3 ? 12 : 10,
                false, .72f, seed);
    }

    float duration() { return duration + recovery; }
    float x(float age) { return sample(age, horizontal, false); }
    float y(float age) { return sample(age, vertical, false); }
    float decorY(float age) { return sample(age, vertical, true); }

    private float sample(float age, float[] keys, boolean decor) {
        if (age <= 0 || age >= duration + recovery) return 0;
        int index = Math.min(keys.length - 2, (int) (age / step));
        boolean returning = index == keys.length - 2;
        float phase = returning ? (age - duration) / recovery : (age - index * step) / step;
        float progress = sinusoidal && !returning
                ? (float) ((1 - Math.cos(Math.PI * phase)) / 2)
                : ForestDragMotion.cubicOut(phase);
        float from = keys[index];
        float to = keys[index + 1];
        // Source clamps each decor waypoint, before tweening the interval.
        if (decor) {
            from = Math.max(0, from * .8f);
            to = Math.max(0, to * .8f);
        }
        return ForestDragMotion.mix(from, to, progress);
    }
}
