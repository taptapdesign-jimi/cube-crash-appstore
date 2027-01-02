package com.taptapdesign.stacktosix;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Board-space samples adapted from the release's NativeTileOuterMotion and shared smoke. */
final class ForestDragMotion {
    static final int PICKUP = 130;
    static final int CONTACT = 80;
    static final int RETURN = 285;
    static final int STACK_TAIL = 500;
    static final int SIX_TAIL = 640;
    static final int SIX_FINAL_TAIL = 900;
    static final int SIX_DESTINATION_CLEANUP = 100;
    static final int STACK_POSTCHECK = 100;
    static final int ORDINARY_REFILL_FIRST = 100;
    static final int ORDINARY_REFILL_SPACING = 100;
    static final int ORDINARY_REFILL_TAIL = 560;
    private ForestDragMotion() {}

    static float unit(float value) {
        return Math.max(0, Math.min(1, value));
    }

    static float mix(float from, float to, float t) {
        return from + (to - from) * t;
    }

    static float cubicOut(float value) {
        float t = 1 - unit(value);
        return 1 - t * t * t;
    }

    static float backOut(float value, float amount) {
        float t = unit(value) - 1;
        return 1 + t * t * ((amount + 1) * t + amount);
    }

    private static float sineInOut(float value) {
        return (float) ((1 - Math.cos(Math.PI * unit(value))) / 2);
    }

    /** NativeSourceAppSpawnBounceOwner fresh-face timeline. */
    static float ordinaryRefillScale(long milliseconds) {
        if (milliseconds < 180) return mix(0, 1.08f, sineInOut(milliseconds / 180f));
        if (milliseconds < 300) return mix(1.08f, .96f, sineInOut((milliseconds - 180) / 120f));
        if (milliseconds < 420) return mix(.96f, 1.02f, sineInOut((milliseconds - 300) / 120f));
        return mix(1.02f, 1, sineInOut((milliseconds - 420) / 140f));
    }

    static float ordinaryRefillRotation(long milliseconds, int direction) {
        float angle;
        if (milliseconds < 120) angle = mix(0, .035f, cubicOut(milliseconds / 120f));
        else if (milliseconds < 280) angle = mix(.035f, -.021f, sineInOut((milliseconds - 120) / 160f));
        else angle = mix(-.021f, 0, sineInOut((milliseconds - 280) / 200f));
        return (float) Math.toDegrees(angle * direction);
    }

    static float pickupScale(float ms, boolean horizontal) {
        float peak = horizontal ? 1.13f : 1.09f;
        if (ms <= 55) {
            float t = 1 - unit(ms / 55);
            return mix(1, peak, 1 - t * t * t * t);
        }
        return mix(peak, 1.105f, backOut((ms - 55) / 75, 2.2f));
    }

    static float returnScale(float ms, float start, boolean horizontal) {
        float squash = horizontal ? 1.035f : .965f;
        if (ms < 130) {
            float t = unit(ms / 130);
            return mix(start, squash, t * t * t);
        }
        if (ms <= 180) return squash;
        return mix(squash, 1, backOut((ms - 180) / 105, 2.5f));
    }

    /** NativeSourceMergeSixHeroOwner, applied only to the destination Six. */
    static float sixHeroScale(float ms) {
        return ms < 105 ? mix(1, 1.159f, backOut(ms / 105, 2.5f))
                : mix(1.159f, 1, backOut((ms - 105) / 170, 1.9f));
    }

    /** NativeMergeImpactMotion: distinct squash/stretch axes, four authored segments. */
    record StackImpact(boolean squash, float variation) {
        private static final float[] TIMES = {0, 65, 155, 285, 465};
        private static final float[] SQUASH_X = {1, .95f, 1.1f, .985f, 1};
        private static final float[] SQUASH_Y = {1, 1.055f, .96f, 1.025f, 1};
        private static final float[] STRETCH_X = {1, 1.06f, .965f, 1.025f, 1};
        private static final float[] STRETCH_Y = {1, .95f, 1.1f, .985f, 1};

        float scale(float ms, boolean horizontal) {
            float time = unit(ms / (465 * variation)) * 465;
            int from = time < 65 ? 0 : time < 155 ? 1 : time < 285 ? 2 : 3;
            int to = from + 1;
            float fraction = (time - TIMES[from]) / (TIMES[to] - TIMES[from]);
            float eased = from == 1 ? backOut(fraction, 1.65f) : from == 3 ? backOut(fraction, 1.9f) : cubicOut(fraction);
            float[] channels = horizontal ? (squash ? SQUASH_X : STRETCH_X) : (squash ? SQUASH_Y : STRETCH_Y);
            return 1 + (mix(channels[from], channels[to], eased) - 1) * 1.3f;
        }
    }

    /** Source contact bump of up to four adjacent ordinary dice. */
    record StackNeighbor(float x, float y) {
        float amount(float ms) {
            return ms <= 55 ? cubicOut(ms / 55) : 1 - backOut((ms - 55) / 105, 2);
        }
    }

    /** NativeRegularIdleMotion's 520 ms keyframe profile. */
    record IdleBounce(boolean squash, float tilt) {
        private static final float[] TIMES = {0, 90, 230, 350, 520};
        private static final float[] NORMAL_X = {1, 1.035f, .975f, 1.02f, 1};
        private static final float[] SQUASH_X = {1, .97f, 1.085f, .99f, 1};
        private static final float[] TILT_SCALE = {0, 1, -.32f, 0, 0};

        record Pose(float x, float y, float rotation) {}

        Pose sample(float ms) {
            int from = ms < 90 ? 0 : ms < 230 ? 1 : ms < 350 ? 2 : 3;
            int to = from + 1;
            float fraction = unit((ms - TIMES[from]) / (TIMES[to] - TIMES[from]));
            float t = switch (from) {
                case 1 -> backOut(fraction, 1.65f);
                case 3 -> backOut(fraction, 1.9f);
                default -> cubicOut(fraction);
            };
            float[] x = squash ? SQUASH_X : NORMAL_X;
            float[] y = squash ? NORMAL_X : SQUASH_X;
            return new Pose(mix(x[from], x[to], t), mix(y[from], y[to], t),
                    tilt * mix(TILT_SCALE[from], TILT_SCALE[to], t));
        }
    }

    /** NativeShortWildBoardBlastPlan's unheld Star/Juice wave. */
    record BlastTarget(String id, float x, float y, double direction, float distance) {}

    record Blast(float dx, float dy, float wave, float out, float back, float elastic) {
        float amount(float ms) {
            if (ms <= wave + out) return backOut((ms - wave) / out, 2.9f);
            float t = unit((ms - wave - out - 100) / back);
            if (t <= 0) return 1;
            if (t >= 1) return 0;
            return (float) (-Math.pow(2, -10 * t) * Math.sin((t - elastic / 4) * Math.PI * 2 / elastic));
        }

        float end() { return wave + out + 100 + back; }

        float heldAmount(float elapsed, float returnAt) {
            float outward = backOut((Math.min(elapsed, returnAt) - wave) / out, 2.9f);
            return elapsed < returnAt ? outward
                    : outward * (1 - SixMultiplier.elasticOut((elapsed - returnAt) / back, elastic));
        }
    }

    static BlastTarget blastTarget(String id, float x, float y, float centerX, float centerY, Random random) {
        float dx = x - centerX, dy = y - centerY;
        float distance = (float) Math.hypot(dx, dy);
        float draw = random.nextFloat();
        double direction = distance < 1 ? draw * Math.PI * 2 : Math.atan2(dy, dx) + (draw - .5f) * .58;
        return new BlastTarget(id, x, y, direction, distance);
    }

    static Blast blast(BlastTarget target, float maximum, float side, Random random) {
        float wave = target.distance() / maximum * 260 + random.nextFloat() * 35;
        float travel = side * .52f * (.86f + random.nextFloat() * .52f);
        float out = 400 * (.88f + random.nextFloat() * .22f);
        float back = 640 * (.9f + random.nextFloat() * .22f);
        return new Blast((float) Math.cos(target.direction()) * travel,
                (float) Math.sin(target.direction()) * travel, wave, out, back, .30f + random.nextFloat() * .12f);
    }

    /** Core TNT returns from the live blast pose when the sixth smoke frame enters. */
    record TntBlast(float dx, float dy, float outward, float back, float elastic) {
        private static final int RETURN_START = 510;

        float end() { return RETURN_START + back; }

        float amount(float time) {
            return amount(time, .6f);
        }

        float amount(float time, float returnAmplitude) {
            float peak = elasticOut(RETURN_START / outward, 1);
            if (time <= RETURN_START) return elasticOut(time / outward, 1);
            if (time >= end()) return 0;
            return peak * (1 - elasticOut((time - RETURN_START) / back, returnAmplitude));
        }

        private float elasticOut(float fraction, float amplitude) {
            if (fraction <= 0) return 0;
            if (fraction >= 1) return 1;
            // The iOS GSAP curve widens the period for amplitudes below one.
            return 1 - (float) (Math.pow(2, -10 * fraction)
                    * Math.cos(fraction * Math.PI * 2 * amplitude / elastic));
        }
    }

    static TntBlast tntBlast(float dx, float dy, float side, Random random) {
        double angle = Math.hypot(dx, dy) < 1 ? random.nextDouble() * 2 * Math.PI : Math.atan2(dy, dx);
        double travel = side * .4 * (1 + random.nextDouble() * .3);
        float back = 580 + random.nextFloat() * 120;
        float elastic = .14f + random.nextFloat() * .08f;
        float outward = 620 + random.nextFloat() * 140;
        return new TntBlast((float) (Math.cos(angle) * travel), (float) (Math.sin(angle) * travel),
                outward, back, elastic);
    }

    /** NativeMagnetPullMotion uses a reverse wind-up before converging at contact. */
    record MagnetPull(float startX, float startY, float awayX, float awayY, float x, float y,
                      float angle, float delay) {
        record Pose(float x, float y, float angle, float scale, boolean converged) {}

        static MagnetPull make(float startX, float startY, float x, float y, float side,
                               int index, int count, Random random) {
            float dx = startX - x, dy = startY - y;
            float distance = (float) Math.hypot(dx, dy), travel = distance == 0 ? 0 : side * .63f / distance;
            float angle = (10 + random.nextFloat() * 20) * (random.nextBoolean() ? 1 : -1);
            float delay = Math.max(0, 300 + index * 40 - (index == count - 1 ? 150 : 0));
            return new MagnetPull(startX, startY, startX + dx * travel, startY + dy * travel, x, y, angle, delay);
        }

        float end() { return delay + 415; }

        Pose sample(float ms) {
            float local = Math.max(0, ms - delay);
            float windUp = cubicOut(local / 50);
            float progress = cubicInOut((local - 65) / 350);
            float back = cubicInOut((local - 135) / 350);
            float currentX = local < 65 ? mix(startX, awayX, windUp) : mix(awayX, x, progress);
            float currentY = local < 65 ? mix(startY, awayY, windUp) : mix(awayY, y, progress);
            float rotation = local < 65 ? angle * windUp : angle * (1 - back);
            float initial = (float) Math.hypot(startX - x, startY - y);
            float current = (float) Math.hypot(currentX - x, currentY - y);
            float scale = 1 - .6f * cubicInOut((local - 135) / 280);
            return new Pose(currentX, currentY, rotation, scale, local > 0 && current <= initial * .25f);
        }

        private static float cubicInOut(float fraction) {
            float p = unit(fraction);
            return p < .5f ? 4 * p * p * p : 1 - (float) Math.pow(-2 * p + 2, 3) / 2;
        }
    }

    /** Inner receiver motion at native iOS Magnet main contact. */
    record MagnetImpact(float x, float y, float degrees) {
        static float pivotX(float angle, float radius) {
            return (float) (-Math.sin(Math.toRadians(angle)) * radius);
        }

        static float pivotY(float angle, float radius) {
            return (float) ((Math.cos(Math.toRadians(angle)) - 1) * radius);
        }

        static MagnetImpact sample(float elapsed) {
            float t = Math.max(0, elapsed);
            float sx, sy;
            if (t < 80) {
                float p = cubicOut(t / 80);
                sx = mix(.88f, 1.30f, p);
                sy = mix(.88f, .74f, p);
            } else if (t < 280) {
                float p = backOut((t - 80) / 200, 3);
                sx = mix(1.30f, 1.24f, p);
                sy = mix(.74f, 1.24f, p);
            } else if (t < 430) {
                float p = cubicOut((t - 280) / 150);
                sx = mix(1.24f, .96f, p);
                sy = mix(1.24f, 1.04f, p);
            } else {
                float p = SixMultiplier.elasticOut((t - 430) / 220, .7f);
                sx = mix(.96f, 1, p);
                sy = mix(1.04f, 1, p);
            }
            float rotation;
            if (t < 100) rotation = 0;
            else if (t < 200) rotation = .18f * (float) Math.sin((t - 100) / 100 * Math.PI / 2);
            else if (t < 650) rotation = .18f;
            else if (t < 770) rotation = mix(.18f, -.144f, sineInOut((t - 650) / 120));
            else if (t < 910) rotation = mix(-.144f, .09f, sineInOut((t - 770) / 140));
            else rotation = mix(.09f, 0, backOut((t - 910) / 180, 2.2f));
            return new MagnetImpact(sx, sy, (float) Math.toDegrees(rotation));
        }
    }

    /** Same captured-root ordering as the iOS NativeSixSourceMultiplierGraph. */
    static final class SixMultiplier {
        private float backStart = Float.NaN;
        private float shrinkStart = Float.NaN;
        float scale, alpha, rotation;

        void advance(float ms) {
            scale = .12f + 1.14f * elasticOut(ms / 180, .55f);
            alpha = cubicOut(ms / 60);
            rotation = 0;
            if (ms >= 120) {
                if (Float.isNaN(backStart)) backStart = scale;
                scale = mix(backStart, 1, backOut((ms - 120) / 100, 3));
                float local = Math.min(160, ms - 120);
                float r = (local <= 80 ? local : 160 - local) / 80;
                rotation = .025f * (1 - (float) Math.cos(Math.PI * r));
            }
            if (ms >= 420) {
                if (Float.isNaN(shrinkStart)) shrinkStart = scale;
                scale = shrinkStart * elasticOut(1 - (ms - 420) / 220, .6f);
                float fade = unit((ms - 420) / 160);
                alpha = 1 - fade * fade;
            }
        }

        static float elasticOut(float fraction, float period) {
            float t = unit(fraction);
            if (t == 0 || t == 1) return t;
            return (float) (Math.pow(2, -10 * t) * Math.sin((t - period / 4) * Math.PI * 2 / period) + 1);
        }
    }

    record Puff(float startX, float startY, float endX, float endY, float radius,
                float aspect, float angle, float delay, float fadeIn, float travel,
                float hold, float fadeOut, float opacity) {
        float progress(float elapsed) {
            return (float) Math.sin(unit((elapsed - delay - fadeIn) / travel) * Math.PI / 2);
        }

        float alpha(float elapsed) {
            float time = elapsed - delay;
            if (time < 0) return 0;
            if (time < fadeIn) return opacity * cubicOut(time / fadeIn);
            float fade = unit((time - fadeIn - travel - hold) / fadeOut);
            return opacity * (1 - fade * fade);
        }
    }

    /** Normalized tile-space copy of the release's edge and organic radial profiles. */
    static List<Puff> smoke(boolean six, long visualSeed) {
        Random random = new Random(visualSeed);
        int bursts = six ? 5 : 3;
        int perBurst = six ? 12 : 7;
        float duration = six ? .9f : .84f;
        float distanceScale = six ? 1.2f : 1.04f;
        List<Puff> result = new ArrayList<>(bursts * perBurst);
        for (int burst = 0; burst < bursts; burst++) {
            for (int i = 0; i < perBurst; i++) {
                float radius = Math.min(.18f, mix(.052f, six ? .328f : .266f, random.nextFloat())
                        * (random.nextFloat() < (six ? .2f : .26f) ? 1.3f : 1));
                boolean ellipse = random.nextFloat() < (six ? .62f : .35f);
                float aspect = ellipse ? mix(six ? .58f : .85f, six ? 1.42f : 1.15f, random.nextFloat()) : 1;
                float angle = ellipse ? random.nextFloat() * 360 : 0;
                float sx, sy, dx, dy;
                if (six) {
                    double direction = random.nextFloat() * Math.PI * 2;
                    double startRadius = Math.pow(random.nextFloat(), 1.35) * .62;
                    double travelAngle = direction + (random.nextFloat() - .5f) * 1.35;
                    float distance = mix(.06f, .46f, random.nextFloat()) * distanceScale;
                    float lateral = (random.nextFloat() - .5f) * .16f * distanceScale;
                    sx = (float) (Math.cos(direction) * startRadius);
                    sy = (float) (Math.sin(direction) * startRadius);
                    dx = sx + (float) (Math.cos(travelAngle) * distance - Math.sin(travelAngle) * lateral);
                    dy = sy + (float) (Math.sin(travelAngle) * distance + Math.cos(travelAngle) * lateral);
                } else {
                    int edge = (i + burst) % 4;
                    float along = mix(-.48f, .48f, random.nextFloat());
                    sx = edge == 1 ? .48f : edge == 3 ? -.48f : along;
                    sy = edge == 0 ? -.48f : edge == 2 ? .48f : along;
                    double direction = (edge - 1) * Math.PI / 2 + (random.nextFloat() - .5f) * .9f;
                    float distance = mix(.15f, .34f, random.nextFloat()) * distanceScale;
                    dx = sx + (float) Math.cos(direction) * distance;
                    dy = sy + (float) Math.sin(direction) * distance;
                }
                float opacity = six ? Math.max(.3f, .98f - .64f * unit((float) Math.hypot(sx, sy) / .625f)
                        + (random.nextFloat() - .5f) * .16f) : .72f * .82f;
                result.add(new Puff(sx, sy, dx, dy, radius, aspect, angle,
                        burst * (six ? 35 : 22) + random.nextFloat() * 18,
                        mix(18, 40, random.nextFloat()) * duration, mix(160, 280, random.nextFloat()) * duration,
                        mix(20, 50, random.nextFloat()) * duration, mix(80, 140, random.nextFloat()) * duration,
                        opacity));
            }
        }
        return result;
    }

    // First release NativeRegularShardTemplates pattern, in board-space units.
    private static final float[][] SIX_SHARDS = {
            {0f, 0.08f, 1.3f, 1f},
            {60f, 0.1f, 1.2f, 0.95f},
            {120f, 0.09f, 1.4f, 1.05f},
            {180f, 0.11f, 1.1f, 0.9f},
            {240f, 0.1f, 1.3f, 1f},
            {300f, 0.08f, 1.2f, 0.95f},
            {30f, 0.2f, 1f, 1.1f},
            {90f, 0.24f, 1.1f, 1.15f},
            {150f, 0.18f, 0.9f, 1f},
            {210f, 0.22f, 1f, 1.1f},
            {270f, 0.2f, 1.1f, 1.05f},
            {330f, 0.23f, 0.95f, 1.1f}
    };

    // Remaining patterns from NativeRegularShardTemplates, in source order.
    private static final float[][][] SIX_SHARD_PATTERNS = {
        SIX_SHARDS,
        {
            {75f, 0.12f, 1.4f, 1.2f},
            {90f, 0.2f, 1.5f, 1.3f},
            {105f, 0.12f, 1.3f, 1.2f},
            {90f, 0.1f, 1.2f, 1f},
            {30f, 0.15f, 1.1f, 1f},
            {150f, 0.15f, 1.1f, 1f},
            {330f, 0.18f, 1f, 1.1f},
            {210f, 0.18f, 1f, 1.1f},
            {255f, 0.12f, 1f, 0.9f},
            {270f, 0.18f, 1.1f, 1f},
            {285f, 0.12f, 1f, 0.9f},
            {270f, 0.1f, 0.9f, 0.85f}
        },
        {
            {0f, 0.08f, 1.4f, 1f},
            {30f, 0.12f, 1.3f, 1.05f},
            {60f, 0.16f, 1.2f, 1.1f},
            {90f, 0.2f, 1.1f, 1.15f},
            {120f, 0.22f, 1f, 1.2f},
            {150f, 0.24f, 0.95f, 1.25f},
            {180f, 0.08f, 1.3f, 1f},
            {210f, 0.12f, 1.2f, 1.05f},
            {240f, 0.16f, 1.1f, 1.1f},
            {270f, 0.2f, 1f, 1.15f},
            {300f, 0.22f, 0.95f, 1.2f},
            {330f, 0.24f, 0.9f, 1.25f}
        }
    };

    record Shard(float[] vertices, float rotation, float dx, float dy, float travel, float fadeStart) {}

    static List<Shard> shards(long seed) {
        return shards(new Random(seed), 0);
    }

    static List<Shard> shards(Random random, int pattern) {
        float[][] definitions = SIX_SHARD_PATTERNS[pattern % SIX_SHARD_PATTERNS.length];
        List<Shard> shards = new ArrayList<>(definitions.length);
        for (float[] definition : definitions) {
            float width = (8 + 10 * random.nextFloat()) * definition[2] * 2.4f * 1.18f;
            float height = width * (.8f + 1.4f * random.nextFloat());
            int count = 4 + random.nextInt(4);
            float[] vertices = new float[count * 2];
            for (int i = 0; i < count; i++) {
                double angle = i * Math.PI * 2 / count + (random.nextFloat() - .5) * .8;
                double radius = (.3 + .7 * random.nextFloat()) * Math.min(width, height) / 2;
                vertices[i * 2] = (float) (Math.cos(angle) * radius);
                vertices[i * 2 + 1] = (float) (Math.sin(angle) * radius);
            }
            double angle = Math.toRadians(definition[0]);
            double x = Math.copySign(Math.pow(Math.abs(Math.cos(angle)), .75), Math.cos(angle));
            double y = Math.copySign(Math.pow(Math.abs(Math.sin(angle)), .75), Math.sin(angle));
            double distance = definition[1] * 96 * 2.5 * 1.2 / Math.max(Math.abs(x), Math.abs(y));
            shards.add(new Shard(vertices, random.nextFloat() * 180, (float) (x * distance),
                    (float) (y * distance), 350 * definition[3], 150 + 100 * random.nextFloat()));
        }
        return shards;
    }
}
