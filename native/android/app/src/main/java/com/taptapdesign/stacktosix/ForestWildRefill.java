package com.taptapdesign.stacktosix;

/** Paint clock for the release's numbered arrivals and locked bonus holders. */
final class ForestWildRefill {
    enum Kind { NUMBER, HOLDER, IMPACT, IN_PLACE_IMPACT }

    static final int NUMBER_DURATION = 560;
    private static final int HOLDER_DURATION = 480;
    private static final int IMPACT_TAIL = 330;
    private static final int MAX_FRAME_STEP = 33;

    final Kind kind;
    private final ForestWildRefill predecessor;
    private final int delay;
    private final boolean staggerFromStart;
    private long firstFrame = -1;
    private long availableAt;
    private long lastFrame = -1;
    private int age;

    ForestWildRefill(Kind kind, ForestWildRefill predecessor, long start, int delay) {
        this(kind, predecessor, start, delay, false);
    }

    static ForestWildRefill ordinary(Kind kind, ForestWildRefill predecessor, long start) {
        int delay = predecessor == null ? ForestDragMotion.ORDINARY_REFILL_FIRST
                : ForestDragMotion.ORDINARY_REFILL_SPACING;
        return new ForestWildRefill(kind, predecessor, start, delay, true);
    }

    private ForestWildRefill(Kind kind, ForestWildRefill predecessor, long start, int delay, boolean staggerFromStart) {
        this.kind = kind;
        this.staggerFromStart = staggerFromStart;
        this.predecessor = predecessor;
        this.delay = delay;
        availableAt = predecessor == null ? start + delay : -1;
    }

    void paint(long time) {
        if (done()) return;
        if (availableAt < 0) {
            if (staggerFromStart && predecessor.started()) {
                // A late frame cannot start several unopened faces on the same paint.
                availableAt = (predecessor.firstFrame >= 0 ? predecessor.firstFrame : time) + delay;
            } else if (!staggerFromStart && predecessor.done()) {
                availableAt = time + delay;
            }
        }
        if (availableAt < 0 || time < availableAt) return;
        if (lastFrame >= 0) {
            long delta = Math.max(0, time - lastFrame);
            // Impact entries share wall time with the Blossom and delivery clocks.
            // A late frame must advance the arrival instead of prolonging its old holder.
            boolean impact = kind == Kind.IMPACT || kind == Kind.IN_PLACE_IMPACT;
            age += (int) Math.min(impact ? NUMBER_DURATION : MAX_FRAME_STEP, delta);
        }
        if (firstFrame < 0) firstFrame = time;
        lastFrame = time;
    }

    void shift(long pause) {
        if (availableAt >= 0) availableAt += pause;
        if (lastFrame >= 0) lastFrame += pause;
        if (firstFrame >= 0) firstFrame += pause;
    }

    boolean started() { return lastFrame >= 0; }
    boolean done() {
        if (!started()) return false;
        return age >= switch (kind) {
            case HOLDER -> HOLDER_DURATION;
            case IN_PLACE_IMPACT -> IMPACT_TAIL;
            default -> NUMBER_DURATION;
        };
    }

    boolean usable() {
        return started() && (kind == Kind.IN_PLACE_IMPACT || age > 0);
    }

    void finishEarly() {
        lastFrame = 0;
        age = NUMBER_DURATION;
    }

    float scale() {
        if (!started()) return 0;
        if (kind == Kind.IN_PLACE_IMPACT) return 1;
        if (kind != Kind.HOLDER) return ForestDragMotion.ordinaryRefillScale(age);
        if (age < 160) return ForestDragMotion.mix(0, 1.08f, ForestDragMotion.backOut(age / 160f, 2.1f));
        if (age < 260) {
            float t = (age - 160) / 100f;
            float ease = t < .5f ? 4 * t * t * t : 1 - (float) Math.pow(2 - 2 * t, 3) / 2;
            return ForestDragMotion.mix(1.08f, .96f, ease);
        }
        if (age < 360) return ForestDragMotion.mix(.96f, 1.02f, ForestDragMotion.cubicOut((age - 260) / 100f));
        return ForestDragMotion.mix(1.02f, 1, ForestDragMotion.backOut((age - 360) / 120f, 2));
    }

    float rotation(int direction) {
        if (kind == Kind.IN_PLACE_IMPACT) return 0;
        if (kind != Kind.HOLDER) return ForestDragMotion.ordinaryRefillRotation(age, direction);
        float angle;
        if (age < 100) angle = ForestDragMotion.mix(0, .035f, ForestDragMotion.cubicOut(age / 100f));
        else if (age < 220) angle = ForestDragMotion.mix(.035f, -.021f,
                ForestDragMotion.cubicOut((age - 100) / 120f));
        else angle = ForestDragMotion.mix(-.021f, 0, ForestDragMotion.cubicOut((age - 220) / 140f));
        return (float) Math.toDegrees(angle * direction);
    }

    float impact() {
        return started() && (kind == Kind.IMPACT || kind == Kind.IN_PLACE_IMPACT)
                ? (float) age / IMPACT_TAIL : -1;
    }

    static int impactDelay(String variant, int index) {
        int interval = index * 200;
        return switch (variant) {
            case "barell", "coconut", "bloob-ball" -> 1000 + interval;
            case "flower" -> 700 + interval;
            // First Laser shot cocks during entry. Later shots preflight
            // after the preceding beam lands, then finish entry and fire.
            case "laser-gun" -> 420 + index * 900;
            case "beach-ball" -> switch (index) {
                case 0 -> 0;
                case 1 -> 260;
                case 2 -> 560;
                default -> 900 + (index - 3) * 200;
            };
            default -> interval;
        };
    }

    static int impactMeterDelay(int index) {
        return index < 2 ? 0 : 400 + (index - 2) * 100;
    }

    static int impactPrelude(String variant) {
        // Core TNT reserves its bonuses after the initial burst's frame-six return.
        return variant.isEmpty() ? 510 : 0;
    }
}
