package com.taptapdesign.stacktosix;

/** Time and gesture sampling for the authored Journey card flight and rotor. */
final class JourneyStageCardMotion {
    static final int FLIGHT_MS = 531;
    static final int MANUAL_FLIP_MS = 460;
    static final int RETURN_SETTLE_MS = 180;
    static final int PINCH_RETURN_MS = 360;
    static final int CLOSE_POP_MS = 396;
    static final int GAMEPLAY_LAUNCH_MS = 102;
    static final int GAMEPLAY_TRAVEL_MS = 510;
    static final int OPEN_IMPACT_DELAY_MS = 318;
    static final int CLOSE_IMPACT_DELAY_MS = 549;
    static final int OPEN_IMPACT_MS = 700;
    static final int RETURN_IMPACT_MS = 500;
    static final int FACE_SETTLE_MS = 570;
    static final int RESIDENT_LANDING_MS = 790;
    static final float WIDTH = 326;
    static final float HEIGHT = 481.76f;

    private static final float CAMERA_DISTANCE_DP = 1050;
    private static final float EDGE_EPSILON = .001f;

    private static final float[] FLIGHT_TIMES = {0, .58f, .76f, .90f, 1};
    private static final float[] FLIGHT_POSES = {0, 1.105f, .965f, 1.022f, 1};
    private static final float[] OPEN_IMPACT_TIMES = {0, .12f, .24f, .38f, .54f, 1};
    private static final float[] RETURN_IMPACT_TIMES = {0, .16f, .32f, .50f, .70f, 1};
    private static final float[] IMPACT_X = {0, 1, -.85f, .55f, -.25f, 0};
    private static final float[] IMPACT_Y = {0, -.45f, .35f, -.25f, .12f, 0};
    private static final float[] LANDING_TIMES = {0, 100, 300, 430, 570, RESIDENT_LANDING_MS};
    private static final float[] LANDING_Y = {0, 1.5f, -11, 1, -2.5f, 0};
    private static final float[] LANDING_SQUASH_X = {1, 1.077f, 1.22f, .934f, .967f, 1};
    private static final float[] LANDING_SQUASH_Y = {1, .923f, .901f, 1.154f, 1.055f, 1};
    private static final float[] LANDING_STRETCH_X = {1, 1.077f, .912f, 1.165f, .967f, 1};
    private static final float[] LANDING_STRETCH_Y = {1, .923f, 1.231f, .868f, 1.055f, 1};

    record Impact(float x, float y) {}
    record Landing(float scaleX, float scaleY, float y, float tilt) {}

    private JourneyStageCardMotion() {}

    static float clamp(float value) { return Math.max(0, Math.min(1, value)); }

    static float mix(float from, float to, float progress) { return from + (to - from) * progress; }

    static float smooth(float value) {
        float t = clamp(value);
        return t * t * (3 - 2 * t);
    }

    static float spatial(float time, boolean returning) {
        if (returning) return 1 - spatial(1 - time, false);
        for (int i = 1; i < FLIGHT_TIMES.length; i++) {
            if (time <= FLIGHT_TIMES[i]) {
                float t = smooth((time - FLIGHT_TIMES[i - 1]) / (FLIGHT_TIMES[i] - FLIGHT_TIMES[i - 1]));
                return mix(FLIGHT_POSES[i - 1], FLIGHT_POSES[i], t);
            }
        }
        return 1;
    }

    static float flightRotor(float time) { return smooth((time - .32f) / .36f); }

    // NativeRewardMotion.infoCardLandingImpact moves the map and header in dp.
    static Impact mapImpact(float time, boolean returning) {
        float[] times = returning ? RETURN_IMPACT_TIMES : OPEN_IMPACT_TIMES;
        int i = segment(times, time);
        float t = clamp((time - times[i]) / (times[i + 1] - times[i]));
        float strength = (returning ? 3.96f : 6.6f) * 1.4f;
        return new Impact(strength * (returning ? -.6f : .6f) * mix(IMPACT_X[i], IMPACT_X[i + 1], t),
                strength * mix(IMPACT_Y[i], IMPACT_Y[i + 1], t));
    }

    // JimiV9Motion.selectedCTABounce, with the selection delay removed at contact.
    static float settledFaceScale(float elapsed) {
        if (elapsed < 180) return mix(1, 1.0325f, backOut(clamp(elapsed / 180), 1.55f));
        if (elapsed < 315) return mix(1.0325f, .9875f, cubeOut((elapsed - 180) / 135));
        return mix(.9875f, 1, backOut(clamp((elapsed - 315) / 255), 1.35f));
    }

    // JimiNativeWorldEffects.returnLanding starts on the resident map card after paint.
    static Landing residentLanding(float elapsed, boolean squash, float direction) {
        int i = segment(LANDING_TIMES, elapsed);
        float t = clamp((elapsed - LANDING_TIMES[i]) / (LANDING_TIMES[i + 1] - LANDING_TIMES[i]));
        float p = switch (i) {
            case 0, 2 -> t * t * t;
            case 1 -> backOut(t, 2.5f);
            case 3 -> cubeOut(t);
            default -> backOut(t, 1.7f);
        };
        float tilt = 1.35f * direction * (squash ? .72f : 1);
        float[] angles = {0, 0, tilt, -tilt * .22f, 1.35f * direction * .12f, 0};
        float[] x = squash ? LANDING_SQUASH_X : LANDING_STRETCH_X;
        float[] y = squash ? LANDING_SQUASH_Y : LANDING_STRETCH_Y;
        return new Landing(mix(x[i], x[i + 1], p), mix(y[i], y[i + 1], p),
                mix(LANDING_Y[i], LANDING_Y[i + 1], p), mix(angles[i], angles[i + 1], p));
    }

    private static int segment(float[] times, float time) {
        int i = 0;
        while (i + 2 < times.length && time > times[i + 1]) i++;
        return i;
    }

    static float backOut(float t, float strength) {
        float u = t - 1;
        return 1 + u * u * ((strength + 1) * u + strength);
    }

    private static float cubeOut(float t) {
        float u = 1 - t;
        return 1 - u * u * u;
    }

    static float manualRotor(float from, float target, float elapsed) {
        if (elapsed < 200) return mix(from, target, clamp(elapsed / 200));
        float overshoot = target + Math.copySign(12, target - from);
        if (elapsed < 298.8f) return mix(target, overshoot, smooth((elapsed - 200) / 98.8f));
        float tail = clamp((elapsed - 298.8f) / 161.2f);
        return mix(overshoot, target, 1 - (1 - tail) * (1 - tail) * (1 - tail));
    }

    static boolean isInfo(float angle) { return Math.cos(Math.toRadians(angle)) < 0; }

    /** Project the four local corners through the release camera, revealing one side of one plane. */
    static boolean projectCorners(float angle, float width, float height, float density,
                                  float carrierScaleX, float[] corners) {
        return projectCorners(angle, width, height, density, carrierScaleX, CAMERA_DISTANCE_DP, corners);
    }

    static boolean projectCorners(float angle, float width, float height, float density,
                                  float carrierScaleX, float cameraDistanceDp, float[] corners) {
        if (width <= 0 || height <= 0 || density <= 0 || !Float.isFinite(angle)) return false;
        double theta = Math.toRadians(angle);
        double horizontal = Math.cos(theta);
        if (Math.abs(horizontal) <= EDGE_EPSILON) return false;
        double depth = -Math.sin(theta);
        if (horizontal < 0) {
            // The info texture reads left-to-right on the reverse of the same plane.
            horizontal = -horizontal;
            depth = -depth;
        }

        double centerX = width * .5, centerY = height * .5;
        // The release camera sits outside the travelling carrier; a reduced carrier
        // puts less of its live plane toward the camera during the map flight.
        double distance = Math.max(cameraDistanceDp * density / Math.max(.01, Math.abs(carrierScaleX)), width);
        for (int corner = 0; corner < 4; corner++) {
            double x = corner == 0 || corner == 3 ? -centerX : centerX;
            double y = corner < 2 ? -centerY : centerY;
            double magnification = distance / (distance - x * depth);
            corners[corner * 2] = (float) (centerX + x * horizontal * magnification);
            corners[corner * 2 + 1] = (float) (centerY + y * magnification);
        }
        return corners[2] - corners[0] >= .75f;
    }

    static float flipDestination(float stableAngle, float scrubbedAngle, float direction) {
        float base = isInfo(stableAngle) ? 0 : 180;
        float center = base + 360 * Math.round((scrubbedAngle - base) / 360);
        if ((center - scrubbedAngle) * direction >= -.01f) return center;
        return center + Math.copySign(360, direction);
    }

    static float returnDestination(float angle, boolean frontDrag) {
        boolean back = isInfo(angle);
        float neutral = 360f * Math.round((angle + (back ? 180 : 0)) / 360);
        return frontDrag ? angle : back ? neutral : neutral - 360;
    }

    static float pinchScale(float spanRatio) {
        float raw = Math.max(1, spanRatio);
        if (raw <= 1.2f) return raw;
        float overshoot = (raw - 1.2f) * .9f;
        return 1.2f + .24f * overshoot / (.24f + overshoot);
    }

    static float scrubHorizontal(float dx, float width) {
        return Math.max(-180, Math.min(180, dx / Math.max(1, width) * 180));
    }

    static boolean commitsHorizontal(float dx, float dy, float width) {
        return Math.abs(dx) >= width * .10f && Math.abs(dx) > Math.abs(dy) * 1.15f;
    }

    static boolean dismissesVertical(float dy, float cardHeight, float density) {
        return Math.abs(dy) > Math.max(88 * density, Math.min(140 * density, cardHeight * .22f));
    }

    static float resistedVertical(float dy, float available) {
        float limit = Math.max(0, available) * .70f;
        float resistance = Math.abs(dy) * .72f;
        return limit > 0 ? Math.copySign(limit * resistance / (limit + resistance), dy) : 0;
    }
}
