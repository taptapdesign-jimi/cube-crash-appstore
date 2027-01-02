package com.taptapdesign.stacktosix;

import java.util.Random;
import java.util.function.DoubleSupplier;

/** Per-die port of NativeHoneyIdleMotion, sampled only by the board paint clock. */
final class BoardHoneyIdleMotion {
    private static final double TAU = Math.PI * 2;
    private static final double SIZE = 128;
    private static final double[][] X_BANDS = {{.45, .48}, {.49, .52}, {.53, .55}};
    private static final double[][] Y_BANDS = {{.39, .43}, {.45, .48}, {.50, .53}};
    private static final double[][] DELAYS = {{.035, .075}, {.105, .165}, {.19, .27}};
    private static final double[] LANE_X = {-.30, .05, .34}, LANE_Y = {-.20, -.58, -.34};
    private static final double[] FAN = {-.58, .12, .62}, TURN = {.18, .43, .71};

    private record Profile(double turn, double direction, double revolutions, double radiusX, double radiusY,
                           double centerY, double wobblePhase, double wobble, double bounce, double cut,
                           double laps, double strength, double spring, double damping,
                           double laneX, double laneY, double fan, double pulse, double delay,
                           double curve, double curveRate, double curvePhase, double curveDirection,
                           double enterAt, double enterDuration, double size) {}

    static final class Bee {
        private final Profile profile;
        private double phase, trailX, trailY, vx, vy;
        private double depth = 1, orbitBlend = 1, chaseBlend, chaseDelay;
        private boolean reentry;
        double x, y, alpha, scale;
        int asset = 1;
        boolean front = true;

        private Bee(Profile profile, double phase) {
            this.profile = profile;
            this.phase = phase;
        }

        double size() { return SIZE * .435456 * profile.size(); }
    }

    final Bee[] bees = new Bee[3];
    private final DoubleSupplier random;
    private boolean dragging;
    private double elapsed, lastPaint = Double.NEGATIVE_INFINITY, dragScale = 1;
    private double offsetX, offsetY, perpendicularX, perpendicularY = 1, fanStrength;

    BoardHoneyIdleMotion(long seed) {
        this(new Random(seed)::nextDouble);
    }

    BoardHoneyIdleMotion(DoubleSupplier random) {
        this.random = random;
        for (int i = 0; i < bees.length; i++) {
            double phase = i / 3.0 * TAU + between(-.24, .24);
            double[] y = Y_BANDS[(i + 1) % 3];
            var profile = new Profile(TURN[i] + between(-.035, .035), random.getAsDouble() > .5 ? 1 : -1,
                    between(.19, .31), SIZE * between(X_BANDS[i][0], X_BANDS[i][1]),
                    SIZE * between(y[0], y[1]), SIZE * between(-.015, .015), between(0, TAU),
                    SIZE * between(.009, .016), SIZE * between(.008, .016), between(.08, .14),
                    between(2.2, 4.2), between(.58 + i * .17, .70 + i * .17),
                    between(19 + i * 3, 25 + i * 3), between(7.2, 9.4),
                    SIZE * (LANE_X[i] + between(-.035, .035)), SIZE * (LANE_Y[i] + between(-.04, .04)),
                    SIZE * (FAN[i] + between(-.04, .04)), between(.72, 1.28),
                    between(DELAYS[i][0], DELAYS[i][1]), SIZE * between(.16 + i * .035, .24 + i * .045),
                    between(.52 + i * .12, .78 + i * .16), between(0, TAU), i == 1 ? 1 : -1,
                    i * .055 + between(0, .025), between(.30, .40), between(.86, 1.14));
            bees[i] = new Bee(profile, phase);
        }
    }

    void setDragging(boolean active) {
        if (dragging == active) return;
        dragging = active;
        if (active) offsetX = offsetY = 0;
        for (Bee bee : bees) {
            bee.chaseDelay = active ? bee.profile.delay() : 0;
            if (!active) bee.reentry = true;
        }
    }

    void drag(double x, double y, double vx, double vy) {
        if (!dragging) return;
        double dx = x - offsetX, dy = y - offsetY, speed = Math.hypot(vx, vy);
        offsetX = x;
        offsetY = y;
        if (speed > .004) {
            perpendicularX = -vy / speed;
            perpendicularY = vx / speed;
        }
        fanStrength += (Math.min(1, speed / .32) - fanStrength) * .28;
        for (Bee bee : bees) {
            bee.chaseBlend = 1;
            bee.trailX -= dx;
            bee.trailY -= dy;
            bee.x -= dx;
            bee.y -= dy;
            limitTrail(bee);
        }
    }

    void advance(double step) {
        if (elapsed >= 3600) return;
        elapsed = Math.min(3600, elapsed + Math.max(0, step));
        if (elapsed == lastPaint || !dragging && elapsed >= .6 && elapsed - lastPaint < 1 / 30.0) return;
        double delta = elapsed - lastPaint;
        if (!Double.isFinite(delta)) delta = 1 / 60.0;
        delta = Math.min(.05, Math.max(1 / 240.0, delta));
        lastPaint = elapsed;
        dragScale += ((dragging ? 1.1 : 1) - dragScale) * .16;
        for (int i = 0; i < bees.length; i++) paint(bees[i], i, elapsed, delta);
    }

    private void paint(Bee bee, int index, double t, double dt) {
        Profile profile = bee.profile;
        bee.chaseBlend += ((dragging ? 1 : 0) - bee.chaseBlend) * (dragging ? .16 : .025);
        double pulse = .78 + Math.sin(t * TAU * profile.pulse() + profile.wobblePhase()) * .22;
        double reach = profile.fan() * fanStrength;
        double laneX = (profile.laneX() + perpendicularX * reach) * pulse * bee.chaseBlend;
        double laneY = (profile.laneY() + perpendicularY * reach) * pulse * bee.chaseBlend;
        bee.chaseDelay = Math.max(0, bee.chaseDelay - dt);
        double ax = laneX - bee.trailX, ay = laneY - bee.trailY;
        double length = Math.hypot(ax, ay);
        if (length == 0) length = 1;
        double wave = Math.sin(t * TAU * profile.curveRate() + profile.curvePhase());
        double offset = profile.curveDirection() * profile.curve() * Math.min(1, length / (SIZE * .42))
                * (.68 + Math.abs(wave) * .32);
        if (bee.chaseDelay == 0) {
            bee.vx += (laneX - ay / length * offset - bee.trailX) * profile.spring() * dt;
            bee.vy += (laneY + ax / length * offset - bee.trailY) * profile.spring() * dt;
        }
        double damping = Math.exp(-profile.damping() * dt);
        bee.vx *= damping;
        bee.vy *= damping;
        bee.trailX += bee.vx * dt;
        bee.trailY += bee.vy * dt;
        limitTrail(bee);
        double normalized = unit(Math.hypot(bee.trailX, bee.trailY) / (SIZE * .35));
        double blend = dragging ? .8 - normalized * .72 : 1 - unit(normalized / .46) * .92;
        bee.orbitBlend += (blend - bee.orbitBlend) * (dragging ? .16 : .09);
        if (bee.reentry && bee.orbitBlend < .24) {
            bee.phase += between(-Math.PI, Math.PI);
            bee.reentry = false;
        }
        double progress = profile.turn() + t * profile.revolutions() / profile.laps();
        int lap = (int) Math.floor(progress);
        progress -= lap;
        boolean forward = lap % 2 == 0;
        double eased = .5 - .5 * Math.cos(Math.PI * progress);
        double angle = bee.phase + (forward ? eased : 1 - eased) * TAU * profile.laps() * profile.direction();
        double sin = Math.sin(angle), cos = Math.cos(angle), cut = profile.cut(), wobblePhase = profile.wobblePhase();
        double ox = (cos * (1 - cut) + Math.cos(angle * 2.15 + wobblePhase) * cut) * profile.radiusX()
                + Math.sin(angle * 2.3 + wobblePhase) * profile.wobble();
        double oy = profile.centerY() + (sin * (1 - cut) + Math.sin(angle * 1.72 - wobblePhase) * cut)
                * profile.radiusY() + Math.sin(angle * 3.35 + wobblePhase) * profile.bounce();
        double velocity = Math.sin(Math.PI * progress) * (forward ? 1 : -1) * profile.direction();
        double heading = 1 - bee.orbitBlend;
        bee.asset = asset(velocity * -sin * profile.radiusX() * bee.orbitBlend - (bee.trailX + ox * bee.orbitBlend) * heading,
                velocity * cos * profile.radiusY() * bee.orbitBlend - (bee.trailY + oy * bee.orbitBlend) * heading,
                index % 2 == 0 ? 1 : 3);
        boolean trailMoving = Math.hypot(bee.vx, bee.vy) > .01;
        double vx = trailMoving ? bee.vx : -bee.trailX, vy = trailMoving ? bee.vy : -bee.trailY;
        double speed = Math.hypot(vx, vy);
        if (speed == 0) speed = 1;
        double flutter = Math.sin(t * TAU * (2.4 + index * .35) + wobblePhase) * SIZE * .022 * heading;
        bee.x = bee.trailX + ox * bee.orbitBlend - vy / speed * flutter
                + Math.sin(t * TAU * (4.8 + index * .7) + wobblePhase) * SIZE * .005;
        bee.y = bee.trailY + oy * bee.orbitBlend + vx / speed * flutter
                + Math.cos(t * TAU * (5.6 + index * .6) - wobblePhase) * SIZE * .004;
        bee.depth += ((sin >= 0 ? 1.2 : 1) - bee.depth) * .14;
        bee.alpha = unit((t - profile.enterAt()) / profile.enterDuration());
        double entry = bee.alpha - 1;
        double overshoot = 1 + 2.70158 * entry * entry * entry + 1.70158 * entry * entry;
        double wing = 1 + Math.sin(t * TAU * 2.7 + index) * .038 + Math.sin(t * TAU * 6.1 + wobblePhase) * .008;
        bee.scale = wing * dragScale * bee.depth * overshoot;
        bee.front = bee.alpha < 1 || sin >= 0;
    }

    private static void limitTrail(Bee bee) {
        double limit = SIZE * 2.4 * bee.profile.strength(), distance = Math.hypot(bee.trailX, bee.trailY);
        if (distance > limit) {
            bee.trailX *= limit / distance;
            bee.trailY *= limit / distance;
        }
    }

    private static int asset(double x, double y, int fallback) {
        double magnitude = Math.hypot(x, y);
        if (magnitude < .01) return fallback;
        if (Math.abs(x) < magnitude * .12) return y < 0 ? 5 : 7;
        double steepness = Math.abs(x) * .42;
        if (x > 0) return y < -steepness ? 2 : y > steepness ? 6 : 1;
        if (y < -steepness) return Math.abs(y) > Math.abs(x) * 1.35 ? 5 : 4;
        return y > steepness ? 7 : 3;
    }

    private static double unit(double value) { return Math.min(1, Math.max(0, value)); }

    private double between(double min, double max) { return min + (max - min) * random.getAsDouble(); }
}
