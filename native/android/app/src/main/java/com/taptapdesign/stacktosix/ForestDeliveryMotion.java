package com.taptapdesign.stacktosix;

import android.view.animation.PathInterpolator;

/** Time sampling for the release Journey meter drop and its held tutorial carrier. */
final class ForestDeliveryMotion {
    static final int CARRIER_JUMP_MS = 1260;
    static final int CARRIER_ENTER_MS = 280;
    static final int REVEAL_MS = 505;
    static final int TRAVEL_START_MS = 865;
    static final int TRAVEL_MS = 540;
    static final int IMPACT_MS = 430;
    static final int HANDOFF_MS = 140;
    static final int OPEN_TO_HANDOFF_MS = TRAVEL_START_MS + TRAVEL_MS + IMPACT_MS + HANDOFF_MS;

    private static final PathInterpolator SOFT_CONTACT = new PathInterpolator(.37f, 0, .63f, 1);
    private static final float[] JUMP_MARKS = {0, 70, 270, 370, 630, 750};
    private static final float[] JUMP_Y = {0, .025f, -.884f, -1.04f, .005f, 0};
    private static final float[] SCALE_X = {1, 1.20f, .76f, 1.08f, 1.12f, 1};
    private static final float[] SCALE_Y = {1, .78f, 1.42f, 1.18f, .90f, 1};
    private static final float[] ENTER_TIMES = {0, 110, 200, 290};
    private static final float[] ENTER_DURATIONS = {130, 100, 100, 160};
    private static final float[] ENTER_X = {1.18f, .90f, 1.05f, 1};
    private static final float[] ENTER_Y = {.84f, 1.12f, .97f, 1};

    record CarrierPose(float y, float scaleX, float scaleY) {}
    record OpeningPose(float y, float scaleX, float scaleY, float alpha) {}
    record RevealPose(float offsetY, float scaleX, float scaleY, float alpha) {}

    static int backpackFrame(float openingMillis) {
        float frameAt = CARRIER_ENTER_MS;
        int frame = 0;
        for (int index = 0; index < 20 && openingMillis >= frameAt; index++) {
            frame = index;
            frameAt += index >= 10 ? 22.5f : 37.5f;
            if (index == 9) frameAt += 200;
        }
        return frame;
    }

    static OpeningPose sampleOpening(float millis, boolean guided, float bottomAnchor,
                                     float viewHeight, float dieSize) {
        if (millis >= 1080) {
            float t = ForestDragMotion.unit((millis - 1080) / 300);
            float exit = t * t * (2.5f * t - 1.5f);
            return new OpeningPose(ForestDragMotion.mix(bottomAnchor, viewHeight + dieSize * 3, exit),
                    1, 1, 1 - ForestDragMotion.unit((millis - 1340) / 40));
        }
        if (guided && millis <= 450) return new OpeningPose(bottomAnchor, 1, 1, 1);
        float fromX = .82f, fromY = .82f;
        float x = fromX, y = fromY;
        for (int i = 0; i < ENTER_TIMES.length && millis >= ENTER_TIMES[i]; i++) {
            if (i > 0) {
                float previous = entryEase(i - 1, (ENTER_TIMES[i] - ENTER_TIMES[i - 1]) / ENTER_DURATIONS[i - 1]);
                fromX = ForestDragMotion.mix(fromX, ENTER_X[i - 1], previous);
                fromY = ForestDragMotion.mix(fromY, ENTER_Y[i - 1], previous);
            }
            float progress = entryEase(i, (millis - ENTER_TIMES[i]) / ENTER_DURATIONS[i]);
            x = ForestDragMotion.mix(fromX, ENTER_X[i], progress);
            y = ForestDragMotion.mix(fromY, ENTER_Y[i], progress);
        }
        float enter = ForestDragMotion.backOut(millis / CARRIER_ENTER_MS, 2.3f);
        float anchor = ForestDragMotion.mix(bottomAnchor + dieSize * 2.2f, bottomAnchor, enter);
        return new OpeningPose(anchor, x, y, ForestDragMotion.cubicOut(millis / 80));
    }

    private static float entryEase(int segment, float fraction) {
        return switch (segment) {
            case 1 -> cubicInOut(fraction);
            case 3 -> elasticOut(fraction, .72f);
            default -> ForestDragMotion.cubicOut(fraction);
        };
    }

    static RevealPose sampleReveal(float millis) {
        float progress = ForestDragMotion.unit((millis - REVEAL_MS) / (TRAVEL_START_MS - REVEAL_MS));
        float alpha = ForestDragMotion.unit(progress / .28f);
        if (progress < .34f) {
            float ease = sineInOut(progress / .34f);
            return new RevealPose(ForestDragMotion.mix(16, 2, ease), ForestDragMotion.mix(.5f, .62f, ease),
                    ForestDragMotion.mix(.5f, .58f, ease), alpha);
        }
        if (progress < .78f) {
            float ease = ForestDragMotion.backOut((progress - .34f) / .44f, 2.45f);
            return new RevealPose(ForestDragMotion.mix(2, -24, ease), ForestDragMotion.mix(.62f, .9f, ease),
                    ForestDragMotion.mix(.58f, .82f, ease), alpha);
        }
        float ease = sineInOut((progress - .78f) / .22f);
        return new RevealPose(ForestDragMotion.mix(-24, -14, ease), ForestDragMotion.mix(.9f, .8f, ease),
                ForestDragMotion.mix(.82f, .8f, ease), alpha);
    }

    private static float sineInOut(float value) {
        return .5f - .5f * (float) Math.cos(ForestDragMotion.unit(value) * Math.PI);
    }

    private static float cubicInOut(float value) {
        float t = ForestDragMotion.unit(value);
        if (t < .5f) return 4 * t * t * t;
        float remaining = 1 - t;
        return 1 - 4 * remaining * remaining * remaining;
    }

    private static float elasticOut(float value, float period) {
        float t = ForestDragMotion.unit(value);
        if (t <= 0 || t >= 1) return t;
        return 1 + (float) (Math.pow(2, -10 * t) * Math.sin((t - period / 4) * 2 * Math.PI / period));
    }

    static CarrierPose sampleJump(float millis) {
        for (int i = 1; i < JUMP_MARKS.length; i++) {
            if (millis >= JUMP_MARKS[i]) continue;
            float fraction = ForestDragMotion.unit((millis - JUMP_MARKS[i - 1])
                    / (JUMP_MARKS[i] - JUMP_MARKS[i - 1]));
            float t = switch (i) {
                case 1 -> fraction * fraction * fraction;
                case 2, 3 -> ForestDragMotion.cubicOut(fraction);
                default -> SOFT_CONTACT.getInterpolation(fraction);
            };
            return new CarrierPose(ForestDragMotion.mix(JUMP_Y[i - 1], JUMP_Y[i], t),
                    ForestDragMotion.mix(SCALE_X[i - 1], SCALE_X[i], t),
                    ForestDragMotion.mix(SCALE_Y[i - 1], SCALE_Y[i], t));
        }
        float t = (millis - 750) / 1160;
        float rebound = ForestDragMotion.unit((t - .015f) / .13f);
        float fall = SOFT_CONTACT.getInterpolation(ForestDragMotion.unit((t - .145f) / .135f));
        float y = -.18f * ForestDragMotion.cubicOut(rebound) * (1 - fall);
        float contact = t < .28f ? t : t - .28f;
        float strength = t < .28f ? .40f : .20f;
        return new CarrierPose(y, contactScale(contact, strength, true),
                contactScale(contact, strength, false));
    }

    private static float contactScale(float seconds, float strength, boolean horizontal) {
        float squash = horizontal ? 1.26f : .70f;
        float rebound = horizontal ? .84f : 1.18f;
        float scale;
        if (seconds < .015f) {
            scale = ForestDragMotion.mix(1, squash, ForestDragMotion.cubicOut(seconds / .015f));
        } else if (seconds < .070f) {
            scale = ForestDragMotion.mix(squash, rebound, ForestDragMotion.cubicOut((seconds - .015f) / .055f));
        } else {
            scale = ForestDragMotion.mix(rebound, 1, ForestDragMotion.backOut((seconds - .070f) / .09f, 1.7f));
        }
        return ForestDragMotion.mix(1, scale, strength);
    }

    static float travelProgress(float millis) {
        float t = ForestDragMotion.unit((millis - TRAVEL_START_MS) / TRAVEL_MS);
        float side = t < .5f ? t : 1 - t;
        float eased = 8 * side * side * side * side;
        return t < .5f ? eased : 1 - eased;
    }

    static float impactScale(float millis) {
        if (millis < 120) return ForestDragMotion.mix(.76f, 1.18f, ForestDragMotion.backOut(millis / 120, 3));
        if (millis < 190) return ForestDragMotion.mix(1.18f, .9f, cubicInOut((millis - 120) / 70));
        if (millis < 270) return ForestDragMotion.mix(.9f, 1.06f, ForestDragMotion.cubicOut((millis - 190) / 80));
        return ForestDragMotion.mix(1.06f, 1, elasticOut((millis - 270) / 160, .7f));
    }

    private ForestDeliveryMotion() {}
}
