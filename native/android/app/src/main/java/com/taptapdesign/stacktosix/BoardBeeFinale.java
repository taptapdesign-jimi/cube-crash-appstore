package com.taptapdesign.stacktosix;

/** Android sampling of NativeBeeFinaleMotion and NativeBeeLeafPlan in viewport points. */
final class BoardBeeFinale {
    record Point(double x, double y) {}
    record Pose(Point point, double rotation, double scaleX, double scaleY, boolean left) {}
    record LeafPose(double x, double y, double opacity, double scale, double rotation, double skew,
                    double imageScaleX, double imageScaleY) {}
    record Leaf(int index, double width, double height, boolean front, double birth, double lifetime,
                double x, double y, double vx, double vy, double gravity, double flutter, double spin,
                double scale, double opacity) {
        LeafPose sample(double seconds) {
            double age = seconds - birth;
            if (age < 0 || age > lifetime) return null;
            double progress = clamp(age / lifetime), enter = clamp(age / .07);
            double exit = progress > .72 ? clamp((1 - progress) / .28) : 1;
            return new LeafPose(x + vx * age + Math.sin(age * 8.5 + flutter) * (18 + 28 * progress),
                    y + vy * age + gravity * age * age * .5 + Math.cos(age * 10.5 + flutter) * (14 + 19 * progress),
                    opacity * enter * exit, scale * (.45 + enter * .7) * (1 - progress * .18),
                    spin * age + Math.sin(age * 11 + flutter) * 16, Math.sin(age * 13 + flutter) * 9,
                    .96 + Math.sin(age * 12 + flutter) * .07, 1.01 - Math.sin(age * 12 + flutter) * .06);
        }
    }

    private record Ambient(double startX, double startY, double endX, double endY, double wave, double frequency,
                           double phase, double scale) {}
    private static final Ambient[] AMBIENT = {
            new Ambient(-.12, .20, 1.12, .34, 38, 2.1, .2, .78),
            new Ambient(1.10, .28, -.12, .46, 31, 2.6, 1.4, .64),
            new Ambient(-.14, .58, 1.14, .67, 44, 2.3, 2.5, .90),
            new Ambient(1.12, .72, -.10, .61, 35, 2.8, 3.2, .70),
            new Ambient(.08, .88, .88, .12, 28, 2.4, 4.1, .82),
            new Ambient(.92, .10, .18, .86, 33, 2.7, 5, .60)
    };
    private static final double[] KEYS = {0, .10, .19, .34, .50, .62, .76};
    private final double width, height, radius, seed;
    private final Point origin, exit;
    private final Point[] points = new Point[7], outgoing = new Point[6], incoming = new Point[6];
    final Leaf[] leaves = new Leaf[42];

    BoardBeeFinale(double width, double height, double x, double y, double seed) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.seed = seed;
        origin = new Point(clamp(x, 56, width - 56), clamp(y, 120, height - 120));
        double dx = origin.x() - width * .5, dy = origin.y() - height * .5;
        boolean right = Math.abs(dx) > width * .12 ? dx < 0 : Math.cos(seed) >= 0;
        boolean top = Math.abs(dy) > height * .12 ? dy > 0 : Math.sin(seed) >= 0;
        exit = new Point(right ? width * 1.2 : -width * .2, top ? -height * .2 : height * 1.2);
        radius = Math.min(width * .128, 56) + 3;
        double safeW = Math.max(1, width - radius * 2), safeH = Math.max(1, height - radius * 2);
        Point start = new Point(right ? (origin.x() - radius) / safeW : 1 - (origin.x() - radius) / safeW,
                top ? (origin.y() - radius) / safeH : 1 - (origin.y() - radius) / safeH);
        double first = clamp(start.x() + .24, .43, .72), far = clamp(first + .18, .7, .94);
        double low = clamp(start.y() + .08, .66, .94);
        Point[] canonical = {start, new Point(first, start.y()), new Point(far, low),
                new Point(clamp(.18 + jitter(3, .025), .15, .21), clamp(low - .03 + jitter(4, .018), .64, .90)),
                new Point(clamp(.24 + jitter(5, .022), .21, .27), clamp(.28 + jitter(6, .026), .24, .32)),
                new Point(clamp(.5 + jitter(7, .03), .46, .54), clamp(.5 + jitter(8, .03), .46, .54)),
                new Point(clamp(.78 + jitter(9, .026), .74, .82), clamp(.52 + jitter(10, .034), .47, .57))};
        for (int i = 0; i < points.length; i++) {
            Point p = canonical[i];
            points[i] = new Point(radius + (right ? p.x() : 1 - p.x()) * safeW,
                    radius + (top ? p.y() : 1 - p.y()) * safeH);
        }
        for (int i = 0; i < outgoing.length; i++) {
            Point p = points[i], end = points[i + 1], before = i > 0 ? points[i - 1] : p;
            Point after = i + 2 < points.length ? points[i + 2] : end;
            outgoing[i] = contain(new Point(p.x() + (end.x() - before.x()) * .13, p.y() + (end.y() - before.y()) * .13));
            incoming[i] = contain(new Point(end.x() - (after.x() - p.x()) * .13, end.y() - (after.y() - p.y()) * .13));
        }
        for (int i = 0; i < leaves.length; i++) leaves[i] = leaf(i);
    }

    private static double clamp(double value) { return clamp(value, 0, 1); }
    private static double clamp(double value, double minimum, double maximum) {
        return Math.min(maximum, Math.max(minimum, value));
    }
    private static double sine(double value) { return .5 - Math.cos(Math.PI * clamp(value)) * .5; }

    private double jitter(int index, double amount) {
        return Math.sin(seed * 1.73 + origin.x() * .009 + origin.y() * .006 + index * 2.41) * amount;
    }
    private Point contain(Point p) {
        return new Point(clamp(p.x(), radius, width - radius), clamp(p.y(), radius, height - radius));
    }
    private static Point cubic(double p, Point start, Point a, Point b, Point end) {
        double q = 1 - p;
        return new Point(q*q*q*start.x() + 3*q*q*p*a.x() + 3*q*p*p*b.x() + p*p*p*end.x(),
                q*q*q*start.y() + 3*q*q*p*a.y() + 3*q*p*p*b.y() + p*p*p*end.y());
    }
    private Point raw(double progress) {
        double route = clamp(progress, 0, .76);
        int i = 0;
        while (i < KEYS.length - 2 && route > KEYS[i + 1]) i++;
        Point point = cubic((route - KEYS[i]) / Math.max(.001, KEYS[i + 1] - KEYS[i]),
                points[i], outgoing[i], incoming[i], points[i + 1]);
        return new Point(point.x(), point.y() + Math.sin(progress * Math.PI * 18) * Math.sin(progress * Math.PI) * 3);
    }
    private Point position(double time) {
        double p = clamp(time / 3);
        if (p >= 1) return exit;
        if (p < .76) return contain(raw(p));
        Point corner = new Point(exit.x() >= width * .5 ? width - radius : radius,
                exit.y() >= height * .5 ? height - radius : radius);
        double distance = Math.max(1, Math.hypot(exit.x() - corner.x(), exit.y() - corner.y()));
        double ux = (exit.x() - corner.x()) / distance, uy = (exit.y() - corner.y()) / distance;
        double inset = Math.min(44, Math.max(24, Math.min(width, height) * .075));
        Point gate = new Point(corner.x() - ux * inset, corner.y() - uy * inset);
        Point start = contain(raw(.76)), before = contain(raw(.748));
        double guide = Math.max(1, Math.hypot(gate.x() - start.x(), gate.y() - start.y()));
        double incoming = Math.max(.001, Math.hypot(start.x() - before.x(), start.y() - before.y()));
        double firstDistance = Math.min(48, guide * .28);
        Point first = contain(new Point(start.x() + (start.x() - before.x()) / incoming * firstDistance,
                start.y() + (start.y() - before.y()) / incoming * firstDistance));
        double lead = Math.min(guide * .32, Math.max(24, Math.min(width, height) * .11));
        Point second = new Point(gate.x() - ux * lead, gate.y() - uy * lead);
        if (p <= .9) return cubic(clamp((p - .76) / .14), start, first, second, gate);
        double t = clamp((p - .9) / .1), slope = clamp(3 * lead * .1 / (.14 * distance), .12, .9);
        double squared = t * t, cubed = squared * t;
        double progress = (cubed - 2 * squared + t) * slope - 2 * cubed + 3 * squared + (cubed - squared) * 2;
        return new Point(gate.x() + (exit.x() - gate.x()) * progress, gate.y() + (exit.y() - gate.y()) * progress);
    }
    private static Point hover(double seconds, double phase, double strength) {
        double t = Math.max(0, seconds) * .6;
        return new Point((Math.sin(t * 2.9 + phase) * 28 + Math.sin(t * 5.3 + phase * .7) * 12) * strength,
                (Math.sin(t * 3.7 + phase) * 55 + Math.sin(t * 6.1 + phase * 1.3) * 25) * strength);
    }
    private Point hero(double seconds) {
        Point base = position(seconds);
        if (seconds <= 0 || seconds >= 2.28) return base;
        Point hover = hover(seconds * 1.25, seed, .8);
        double tx = Math.sin(seconds * 9.1 + seed) * 6 + Math.sin(seconds * 14.3 + seed * 1.7) * 3;
        double ty = Math.sin(seconds * 10.7 + seed * .8) * 9 + Math.sin(seconds * 16.1 + seed * 1.3) * 4;
        double envelope = Math.pow(Math.sin(Math.PI * seconds / 2.28), 2);
        return contain(new Point(base.x() + (hover.x() + tx) * envelope, base.y() + (hover.y() + ty) * envelope));
    }
    Pose sample(double t) {
        Point point = hero(t), before = hero(Math.max(0, t - .004)), after = hero(Math.min(4, t + .004));
        double dx = after.x() - before.x(), dy = after.y() - before.y();
        boolean left = dx < -.01;
        double heading = Math.toDegrees(Math.atan2(dy, dx));
        double relative = !left ? heading : heading >= 0 ? heading - 180 : heading + 180;
        double angle = clamp(relative * .55 + Math.sin(t * Math.PI * 3.5 + seed) * 4 + Math.sin(t * Math.PI * 7 + seed), -20, 20);
        double scale = .86 + Math.sin(t * Math.PI * 6 + seed) * .055;
        return new Pose(point, angle, scale, scale, left);
    }
    private Point ambientBase(Ambient p, double t) {
        double base = sine(t / 4), envelope = Math.sin(base * Math.PI);
        double progress = clamp(base + Math.sin(base * Math.PI * (p.frequency() * 2.15 + 1.35) + p.phase() * 1.41) * .052 * envelope);
        double x = (p.startX() + (p.endX() - p.startX()) * progress) * width;
        double y = (p.startY() + (p.endY() - p.startY()) * progress) * height;
        double main = Math.sin(progress * Math.PI * (p.frequency() + .9) + p.phase()) * p.wave();
        double nervous = Math.sin(progress * Math.PI * (p.frequency() * 3.2 + 1.1) + p.phase() * 1.73) * p.wave() * .56;
        double cross = Math.cos(progress * Math.PI * (p.frequency() * 2.55 + .7) + p.phase() * 1.19) * p.wave() * .68;
        double launch = sine(t / .55), hoverEnvelope = Math.pow(Math.sin(Math.PI * clamp(t / 4)), 2);
        Point hover = hover(t, p.phase(), 1);
        return new Point(origin.x() + (x + cross * envelope - origin.x()) * launch + hover.x() * hoverEnvelope,
                origin.y() + (y + (main + nervous) * envelope - origin.y()) * launch + hover.y() * hoverEnvelope);
    }
    private Point ambientPosition(Ambient plan, double time) {
        if (time <= 3) return ambientBase(plan, time);
        Point start = ambientBase(plan, 3), before = ambientBase(plan, 2.99);
        boolean right = plan.endX() >= .5;
        Point outside = new Point(right ? width + 110 : -110, plan.endY() * height);
        Point first = new Point(start.x() + (start.x() - before.x()) * 20, start.y() + (start.y() - before.y()) * 20);
        Point second = new Point(outside.x() + (right ? -70 : 70), outside.y());
        return cubic(clamp((time - 3) / .9), start, first, second, outside);
    }
    Pose ambient(int index, double t) {
        Ambient p = AMBIENT[index];
        Point point = ambientPosition(p, t), before = ambientPosition(p, Math.max(0, t - .004));
        Point after = ambientPosition(p, Math.min(4, t + .004));
        double bounce = Math.sin(t * Math.PI * 7.4 + p.phase()) * .064 + Math.sin(t * Math.PI * 12.6 + p.phase() * 1.67) * .026;
        double tilt = Math.sin(t * Math.PI * 5.2 + p.phase()) * 9 + Math.sin(t * Math.PI * 10.8 + p.phase() * 1.43) * 4;
        return new Pose(point, tilt, 63 * p.scale() * (1 + bounce), 63 * p.scale() * (1 - bounce * .78),
                after.x() < before.x());
    }
    private Leaf leaf(int i) {
        int burst = i / 3, lane = i % 3;
        boolean merge = i < 12, front = lane != 0;
        double start = merge ? lane * .018 + burst * .028 : burst * (2.9 / 13) + lane * .018;
        Point center = merge ? origin : position(start);
        double unit = (Math.sin((i + 1) * 91.731 + seed * 13.17) + 1) * .5;
        double angle = (i * 2.399963229728653 + unit * .9) % (2 * Math.PI), distance = 12 + i % 4 * 9;
        double x = center.x() + Math.cos(angle) * distance, y = center.y() + Math.sin(angle) * distance;
        double lifetime = Math.min(1.18 + i % 5 * .09, 3.86 - start), scatter = width * (.476 + unit * .714);
        double vx = Math.cos(angle) * scatter / lifetime, vy = Math.sin(angle) * scatter / lifetime - 90 - lane * 18;
        double gravity = Math.max(320, 2 * (Math.max(120, height - y + 110) - vy * lifetime) / (lifetime * lifetime));
        double boost = merge ? 2 : i % 5 == 0 ? 1.5 : unit > .78 ? 2 : 1;
        double w = (16 + Math.round(((unit * 17 + i * 7.31) % 1) * 22)) * boost;
        double h = (14 + Math.round((Math.sin((i + 3) * 47.17 + seed * 5.3) + 1) * .5 * 28)) * boost;
        return new Leaf(i % 6, w, h, front, start, lifetime, x, y, vx, vy, gravity, i * 1.73,
                (i % 2 == 1 ? 1 : -1) * (260 + i % 6 * 48), front ? 1.08 : .88, front ? 1 : .86);
    }
}
