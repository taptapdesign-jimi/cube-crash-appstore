package com.taptapdesign.stacktosix;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Source text bubbles take two independent rises above the Juice title. */
final class BoardJuiceTextBubble {
    private static final int POSITION = 3, APPEARANCE = 12, ALL = 15, POSITION_ALPHA = 11;
    private static final int CUBIC_OUT = 0, SINE_OUT = 1, QUAD_OUT = 2, QUAD_IN = 3;
    private record Pose(double x, double y, double scale, double alpha) {}
    private static final class Track {
        final double start, duration;
        final Pose target;
        final int fields, ease;
        final boolean relative;
        Pose from;
        boolean finished;

        Track(double start, double duration, Pose target, int fields, int ease, boolean relative) {
            this.start = start;
            this.duration = duration;
            this.target = target;
            this.fields = fields;
            this.ease = ease;
            this.relative = relative;
        }
    }

    final int asset;
    final double baseX, baseY, size;
    private final double delay;
    private final List<Track> tracks = new ArrayList<>(9);
    private double cursor, x, y, scale, alpha;

    BoardJuiceTextBubble(int index, double width, double height, Random random) {
        asset = index % 8;
        double w = Math.max(320, width), h = Math.max(520, height);
        int ring = index % 3;
        double rx = w * (ring == 0 ? .14 : ring == 1 ? .24 : .33);
        double ry = h * (ring == 0 ? .07 : ring == 1 ? .11 : .16);
        double angle = index / 14.0 * 2 * Math.PI + centered(random) * .8;
        baseX = Math.round(w / 2 + Math.cos(angle) * rx + centered(random) * 34);
        baseY = Math.round(h * .56 + Math.sin(angle) * ry + centered(random) * 28);
        size = Math.round((index % 6 == 0 ? (42 + random.nextDouble() * 20) * 1.25
                : 20 + random.nextDouble() * 18) * 1.3);
        double rise = 44 + random.nextDouble() * 86, sway = centered(random) * 30;
        double startScale = .2 + random.nextDouble() * .2, peak = .72 + random.nextDouble() * .58;
        scale = startScale;
        delay = Math.max(0, index * .028 + random.nextDouble() * .2 - .1);
        double riseA = .2 + random.nextDouble() * .1, riseB = .16 + random.nextDouble() * .1;
        double popA = .04 + random.nextDouble() * .025, popB = .035 + random.nextDouble() * .02;
        Pose reset = new Pose(0, 0, startScale, 0);

        double alphaA = .6 + random.nextDouble() * .28, enterA = .12 + random.nextDouble() * .06;
        add(new Pose(0, 0, peak, alphaA), APPEARANCE, enterA, CUBIC_OUT, cursor, false);
        add(new Pose(sway, -rise, 1, .5 + random.nextDouble() * .3),
                POSITION_ALPHA, riseA, SINE_OUT, cursor, false);
        double extraY = 8 + random.nextDouble() * 14, extraX = centered(random) * 18;
        double extraAlpha = .35 + random.nextDouble() * .2, extraDuration = .12 + random.nextDouble() * .08;
        add(new Pose(extraX, -extraY, 1, extraAlpha), POSITION_ALPHA, extraDuration, QUAD_OUT, cursor, true);
        add(new Pose(0, 0, peak * (1.12 + random.nextDouble() * .12), 0),
                APPEARANCE, popA, QUAD_IN, cursor, false);
        add(reset, ALL, 0, QUAD_OUT, cursor, false);
        double alphaB = .58 + random.nextDouble() * .26, scaleB = peak * (.92 + random.nextDouble() * .14);
        double enterB = .1 + random.nextDouble() * .05;
        add(new Pose(0, 0, scaleB, alphaB), APPEARANCE, enterB, CUBIC_OUT, cursor - .06, false);
        double yB = -rise * (.78 + random.nextDouble() * .26), xB = sway * (.65 + random.nextDouble() * .45);
        double opacityB = .45 + random.nextDouble() * .28;
        add(new Pose(xB, yB, 1, opacityB), POSITION_ALPHA, riseB, SINE_OUT, cursor, false);
        add(new Pose(0, 0, peak * (1.06 + random.nextDouble() * .1), 0),
                APPEARANCE, popB, QUAD_IN, cursor, false);
        add(reset, ALL, 0, QUAD_OUT, cursor, false);
        tracks.sort(Comparator.comparingDouble(track -> track.start));
    }

    private void add(Pose target, int fields, double duration, int ease, double start, boolean relative) {
        tracks.add(new Track(start, duration, target, fields, ease, relative));
        cursor = start + duration;
    }

    void sample(double seconds) {
        double time = seconds - delay;
        if (time < 0 || time > cursor + .1) {
            alpha = 0;
            return;
        }
        for (Track track : tracks) {
            if (time < track.start || track.finished) continue;
            if (track.from == null) track.from = new Pose(x, y, scale, alpha);
            Pose from = track.from, target = track.target;
            double progress = track.duration == 0 ? 1 : ease((time - track.start) / track.duration, track.ease);
            if ((track.fields & POSITION) != 0) {
                x = mix(from.x(), target.x() + (track.relative ? from.x() : 0), progress);
                y = mix(from.y(), target.y() + (track.relative ? from.y() : 0), progress);
            }
            if ((track.fields & 4) != 0) scale = mix(from.scale(), target.scale(), progress);
            if ((track.fields & 8) != 0) alpha = mix(from.alpha(), target.alpha(), progress);
            track.finished = time >= track.start + track.duration;
        }
    }

    double x() { return baseX + x; }
    double y() { return baseY + y; }
    double scale() { return scale; }
    double alpha() { return alpha; }

    static String asset(int index) { return "assets/animations/bubble" + (index + 1) + ".png"; }

    private static double ease(double raw, int curve) {
        double t = BoardCoreFinaleMotion.clamp(raw);
        return switch (curve) {
            case CUBIC_OUT -> 1 - Math.pow(1 - t, 3);
            case SINE_OUT -> Math.sin(t * Math.PI / 2);
            case QUAD_OUT -> 1 - (1 - t) * (1 - t);
            default -> t * t;
        };
    }

    private static double mix(double a, double b, double p) { return BoardCoreFinaleMotion.mix(a, b, p); }
    private static double centered(Random random) { return BoardCoreFinaleMotion.centered(random); }
}
