package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** The native Bloob charge, reverse, and independent scatter carriers on the existing finale clock. */
final class BoardBloobFinale {
    static final String SHEET = "assets/shop/bloob/bloob.svg";
    static final List<String> ASSETS = List.of(SHEET, "assets/shop/bloob/bloob.png");
    private static final int CARRIERS = 66;
    private static final int DICE = 24;
    private static final double GROWTH = .52;
    private static final double ANTICIPATION = 1;
    private static final double REVERSE = GROWTH + ANTICIPATION;
    private static final double REVERSE_RATE = 1.6;
    static final double BURST = heroEvent(BoardBloobReverse.BURST_OFFSET);
    static final double REACTION_START = BURST - ANTICIPATION - .2;
    private static final double END = heroEvent(BoardBloobReverse.DURATION);
    private static final double CYCLE = 1.635865961197037;
    private static final double[] SPEED_ENDS = {.2, .4, .55, .75, 1};
    private static final double[] SPEEDS = {.5, 2, .25, 3.5, 5};
    private static final int[] FRAME_STARTS = {0, 2, 3, 5, 6, 8, 10, 11, 13, 14, 16, 18, 19, 21, 22, 24,
            26, 27, 29, 30, 32, 34, 35, 37, 38, 40, 42, 43, 45, 46, 48, 50, 51, 53, 54, 56, 58, 59, 61, 62};
    private static final int[] DIE_DEPTHS = {2, 5, 9};

    private static final class Point {
        double x, y;
        void set(double x, double y) { this.x = x; this.y = y; }
    }

    private record Tail(double start, double x, double y, double vx, double vy, double gravity) {
        void position(double time, Point out) {
            double age = Math.max(0, time - start);
            out.set(x + vx * age, y + vy * age + .5 * gravity * age * age);
        }
    }

    private record PlaybackRoute(double[] times, double[] targets) {
        static PlaybackRoute make(double phase, double size) {
            long state = Double.doubleToRawLongBits(phase) ^ Double.doubleToRawLongBits(size);
            double[] ends = new double[16], targets = new double[16];
            ends[0] = targets[0] = CYCLE;
            for (int i = 1; i < targets.length; i++) {
                state = state * 6364136223846793005L + 1;
                double draw = (state >>> 11) / 9007199254740991.0;
                double fraction;
                if (i % 4 == 0) fraction = 1;
                else if (i % 4 == 3) fraction = 0;
                else fraction = i % 2 == 0 ? .65 + draw * .35 : draw * .35;
                targets[i] = fraction * CYCLE;
                ends[i] = ends[i - 1] + Math.abs(targets[i] - targets[i - 1]);
            }
            return new PlaybackRoute(ends, targets);
        }

        double seconds(double elapsed) {
            double time = Math.max(0, elapsed) % times[times.length - 1];
            int i = 0;
            while (i < times.length - 1 && time >= times[i]) i++;
            double begin = i == 0 ? 0 : times[i - 1];
            double from = i == 0 ? 0 : targets[i - 1];
            return Math.min(Math.nextDown(CYCLE), Math.max(0, from + (targets[i] > from ? 1 : -1) * (time - begin)));
        }
    }

    private static final class Flight {
        final double x, y, dx, dy, size, phase, playbackRate, playbackPhase;
        final double rotation, frequencyX, frequencyY, flightDuration, bendX, bendY;
        final int style;
        final boolean front, mirrored;
        final PlaybackRoute route;
        double exit;
        Tail tail;

        Flight(double x, double y, double dx, double dy, double size, int style, boolean front, Random random) {
            this.x = x;
            this.y = y;
            this.dx = dx;
            this.dy = dy;
            this.size = size;
            this.style = style;
            this.front = front;
            phase = random.nextDouble() * 2 * Math.PI;
            playbackRate = 1.3 + random.nextDouble() * 1.5;
            playbackPhase = random.nextDouble() * 2 * Math.PI;
            rotation = random.nextDouble() * 360;
            frequencyX = 1.5 + random.nextDouble() * .8;
            frequencyY = 1.4 + random.nextDouble() * .8;
            flightDuration = .65 + random.nextDouble() * 1.15;
            bendX = (random.nextDouble() - .5) * 160;
            bendY = (random.nextDouble() - .5) * 180;
            mirrored = random.nextDouble() < .5;
            route = PlaybackRoute.make(phase, size);
        }

        double radius() { return size * .86 + 4; }

        void position(double age, Point out) {
            double p = unit(age / flightDuration), envelope = Math.sin(Math.PI * p);
            double px = x + dx * p, py = y + dy * p;
            switch (style) {
                case 0 -> py += .5 * (600 + frequencyY * 180) * flightDuration * flightDuration * (p * p - p);
                case 1 -> {
                    px = x + dx * Math.pow(p, .85);
                    py += Math.sin(p * 3 * Math.PI + phase) * Math.abs(bendY) * envelope;
                }
                case 2 -> {
                    px += bendX * envelope;
                    py -= (100 + Math.abs(bendY) * 2) * 4 * p * (1 - p);
                }
                case 3 -> {
                    px += Math.sin(p * 7 * Math.PI + phase) * bendX * envelope;
                    py += Math.sin(p * 5 * Math.PI + playbackPhase) * bendY * envelope;
                }
                default -> {
                    px = x + dx * p * p + bendX * envelope;
                    py = y + dy * p * p + bendY * Math.sin(p * 2 * Math.PI) * envelope;
                }
            }
            out.set(px, py);
        }
    }

    private record Die(Flight flight, int value, int depth, int index) {}
    private final double originX, originY, targetX, targetY, size, width, height, timeScale;
    private final Flight hero;
    private final List<Flight> carriers = new ArrayList<>(CARRIERS);
    private final List<Die> dice = new ArrayList<>(DICE);
    private final Point point = new Point();
    private final Rect frame = new Rect();
    private final RectF ink = new RectF();
    final double duration;
    private BoardBloobReverse reverse;

    BoardBloobFinale(double width, double height, double x, double y, Random random) {
        this.width = width;
        this.height = height;
        originX = x;
        originY = y;
        size = Math.min(320, Math.min(width, height) - 32);
        double margin = size / 2 + 12, dx = width / 2 - x, dy = height / 2 - y;
        double distance = Math.max(1, Math.hypot(dx, dy)), travel = Math.min(180, Math.max(80, distance * .7));
        targetX = Math.min(width - margin, Math.max(margin, x + dx / distance * travel));
        targetY = Math.min(height - margin, Math.max(margin, y + dy / distance * travel));
        hero = new Flight(targetX, targetY, 0, 0, size, 0, true, random);
        double last = 0;
        for (int i = 0; i < CARRIERS; i++) {
            double direction = random.nextDouble() * Math.PI * 2, reach = Math.hypot(width, height) + 400;
            double bucket = random.nextDouble(), scale = random.nextDouble();
            double childSize = bucket < .34 ? 24 + scale * 24 : bucket < .72 ? 52 + scale * 48 : 110 + scale * 80;
            Flight flight = new Flight(targetX, targetY, Math.cos(direction) * reach, Math.sin(direction) * reach,
                    childSize, (int) (random.nextDouble() * 5), random.nextDouble() < .5, random);
            flight.exit = firstExit(flight);
            last = Math.max(last, flight.exit);
            carriers.add(flight);
        }
        for (int i = 0; i < DICE; i++) {
            double insideAngle = random.nextDouble() * Math.PI * 2, insideRadius = random.nextDouble() * 38;
            double px = targetX + Math.cos(insideAngle) * insideRadius, py = targetY + Math.sin(insideAngle) * insideRadius;
            double direction = random.nextDouble() * Math.PI * 2, reach = Math.hypot(width, height) + 500;
            Flight flight = new Flight(px, py, Math.cos(direction) * reach, Math.sin(direction) * reach,
                    36 + random.nextDouble() * 32, (int) (random.nextDouble() * 5), true, random);
            flight.exit = firstExit(flight);
            last = Math.max(last, flight.exit / 1.2);
            dice.add(new Die(flight, 1 + (int) (random.nextDouble() * 6),
                    DIE_DEPTHS[(int) (random.nextDouble() * 3)], i));
        }
        double scatter = Math.max(.001, last);
        timeScale = (scatter + 1) / scatter;
        List<Flight> slowest = new ArrayList<>(carriers);
        slowest.sort(Comparator.comparingDouble((Flight flight) -> flight.exit).reversed());
        for (Flight flight : carriers) flight.exit = BURST + flight.exit * timeScale;
        for (int i = 0; i < CARRIERS / 3; i++) addGravity(slowest.get(i));
        double end = END;
        for (Flight flight : carriers) end = Math.max(end, flight.exit);
        for (Die die : dice) {
            Flight flight = die.flight();
            flight.exit = BURST + flight.exit * timeScale / 2.4;
            end = Math.max(end, flight.exit);
        }
        duration = end;
    }

    void install(BoardBloobReverse recipe) { reverse = recipe; }

    void translateCharge(Canvas canvas, double time, double density) {
        double charge = time - REACTION_START;
        if (charge <= 0 || time >= BURST) return;
        double limit = Math.min(9, Math.min(width, height) * .025);
        chargeOffset(charge, limit * density, point);
        canvas.translate((float) point.x, (float) point.y);
    }

    private static void chargeOffset(double age, double limit, Point out) {
        double strength = limit * Math.min(1, age / .02) * (.3 + .7 * unit(age / 1.2));
        double x = Math.sin(2 * Math.PI * (25 * age + 15 * age * age));
        double y = Math.sin(2 * Math.PI * (31 * age + 17 * age * age));
        double norm = Math.max(1, Math.hypot(x, y));
        out.set(strength * x / norm, strength * y / norm);
    }

    private boolean outside(double radius) {
        return point.x + radius < 0 || point.y + radius < 0 || point.x - radius > width || point.y - radius > height;
    }

    private double firstExit(Flight flight) {
        double previous = 0, radius = flight.radius();
        for (int step = 1; step <= 240; step++) {
            double age = flight.flightDuration * step / 240;
            flight.position(age, point);
            if (outside(radius)) {
                double low = previous, high = age;
                for (int i = 0; i < 12; i++) {
                    double middle = (low + high) / 2;
                    flight.position(middle, point);
                    if (outside(radius)) high = middle; else low = middle;
                }
                return high;
            }
            previous = age;
        }
        return flight.flightDuration;
    }

    private void addGravity(Flight flight) {
        double deadline = flight.exit, start = mix(BURST, deadline, .55);
        double age = (start - BURST) / timeScale, delta = .0001 / timeScale;
        flight.position(age, point);
        double x = point.x, y = point.y;
        flight.position(age - delta, point);
        double beforeX = point.x, beforeY = point.y;
        flight.position(age + delta, point);
        double vx = (point.x - beforeX) / .0002, vy = (point.y - beforeY) / .0002;
        double remaining = Math.max(.001, deadline - start), radius = flight.radius();
        double gravity = Math.max(height * 1.5, 2 * (height + radius + 8 - y - vy * remaining) / (remaining * remaining));
        flight.tail = new Tail(start, x, y, vx, vy, gravity);
        double previous = start;
        for (int step = 1; step <= 240; step++) {
            double time = mix(start, deadline, step / 240.0);
            flight.tail.position(time, point);
            if (outside(radius)) {
                double low = previous, high = time;
                for (int i = 0; i < 16; i++) {
                    double middle = (low + high) / 2;
                    flight.tail.position(middle, point);
                    if (outside(radius)) high = middle; else low = middle;
                }
                flight.exit = high;
                return;
            }
            previous = time;
        }
    }

    private static double baseClock(double time) { return Math.min(time, 1) * 1.7 + Math.max(0, time - 1); }

    private static double heroEvent(double svgSeconds) {
        double clock = baseClock(GROWTH) + svgSeconds / REVERSE_RATE;
        return ANTICIPATION + (clock <= 1.7 ? clock / 1.7 : 1 + clock - 1.7);
    }

    private static double heroClock(double time) {
        double clock = baseClock(time), anticipation = unit(time - GROWTH), previous = 0;
        for (int i = 0; i < SPEEDS.length; i++) {
            clock += Math.max(0, Math.min(anticipation, SPEED_ENDS[i]) - previous) * SPEEDS[i];
            previous = SPEED_ENDS[i];
        }
        return clock;
    }

    void draw(Canvas canvas, Paint paint, Bitmap atlas, Bitmap fallback, Bitmap wood, double time) {
        if (time >= BURST) {
            drawDice(canvas, paint, wood, 2, time);
            drawCarriers(canvas, paint, atlas, fallback, false, time);
            drawDice(canvas, paint, wood, 5, time);
            drawCarriers(canvas, paint, atlas, fallback, true, time);
        }
        drawHero(canvas, paint, atlas, fallback, time);
        if (time >= BURST) drawDice(canvas, paint, wood, 9, time);
    }

    private void drawHero(Canvas canvas, Paint paint, Bitmap atlas, Bitmap fallback, double time) {
        if (time >= END) return;
        double grow = 1 - Math.pow(1 - unit(time / GROWTH), 3);
        double x = mix(originX, targetX, grow), y = mix(originY, targetY, grow);
        double charge = time - REACTION_START;
        if (charge > 0 && time < BURST) {
            chargeOffset(charge, size * .05, point);
            x += point.x;
            y += point.y;
        }
        double scale = (.2 + .8 * grow) * (1 + .5 * unit((time - REVERSE) / .1));
        double clock = hero.route.seconds(heroClock(time) * hero.playbackRate + hero.playbackPhase);
        double reverseTime = 0;
        if (time >= REVERSE) {
            reverseTime = (baseClock(time - ANTICIPATION) - baseClock(GROWTH)) * REVERSE_RATE;
            clock = hero.route.seconds(heroClock(REVERSE) * hero.playbackRate + hero.playbackPhase)
                    + reverseTime * CYCLE / BoardBloobReverse.BODY_CYCLE;
        }
        if (atlas == null || reverse == null) {
            if (time < BURST) drawOrb(canvas, paint, atlas, fallback, x, y, size * scale, 0, clock,
                    hero.mirrored ? -1 : 1, 1);
            return;
        }
        int saved = canvas.save();
        canvas.translate((float) x, (float) y);
        float fit = (float) (size * scale / 640);
        canvas.scale(hero.mirrored ? -fit : fit, fit);
        reverse.draw(canvas, paint, atlas, artworkFrame(clock), reverseTime, time < BURST);
        canvas.restoreToCount(saved);
    }

    private void drawCarriers(Canvas canvas, Paint paint, Bitmap atlas, Bitmap fallback, boolean front, double time) {
        double age = (time - BURST) / timeScale;
        for (Flight flight : carriers) {
            if (flight.front != front || time >= flight.exit) continue;
            if (flight.tail != null && time >= flight.tail.start) flight.tail.position(time, point);
            else flight.position(age, point);
            double scale = .45 + .55 * unit(age / .08);
            double rotation = flight.rotation + age * (flight.style == 2 ? 390 : 90) * Math.sin(flight.phase);
            double progress = unit((time - BURST) / (flight.exit - BURST));
            double deformation = stretch(progress);
            double clock = flight.route.seconds(time * flight.playbackRate + flight.playbackPhase);
            drawOrb(canvas, paint, atlas, fallback, point.x, point.y, flight.size * scale, rotation, clock,
                    (flight.mirrored ? -1 : 1) * (1 - .2 * deformation), 1 + .2 * deformation);
        }
    }

    private void drawDice(Canvas canvas, Paint paint, Bitmap wood, int depth, double time) {
        if (wood == null) return;
        double age = (time - BURST) * 2.4 / timeScale;
        for (Die die : dice) {
            Flight flight = die.flight;
            if (die.depth != depth || time >= flight.exit) continue;
            flight.position(age, point);
            double scale = .4 + .6 * unit(age / .1);
            double rotation = flight.rotation + age * (180 + flight.frequencyX * 100);
            int left = die.index % 6 * 152, top = (die.value - 1) * 152;
            frame.set(left, top, left + 152, top + 152);
            drawSprite(canvas, paint, wood, frame, point.x, point.y, flight.size * scale, rotation, 1, 1);
        }
    }

    private static double stretch(double p) {
        if (p < .4 || p >= .8) return 0;
        if (p < .5) return smooth((p - .4) / .1);
        if (p < .65) return 1 - 2 * smooth((p - .5) / .15);
        return -1 + smooth((p - .65) / .15);
    }

    private static int artworkFrame(double clock) {
        double phase = Math.max(0, clock) % CYCLE / CYCLE * 64;
        int i = 0;
        while (i < FRAME_STARTS.length - 1 && phase >= FRAME_STARTS[i + 1]) i++;
        return i;
    }

    private void drawOrb(Canvas canvas, Paint paint, Bitmap atlas, Bitmap fallback, double x, double y,
                         double size, double angle, double clock, double sx, double sy) {
        if (atlas == null) {
            if (fallback != null) drawSprite(canvas, paint, fallback, null, x, y, size, angle, sx, sy);
            return;
        }
        int index = artworkFrame(clock);
        int left = index % 8 * 256, top = index / 8 * 256;
        frame.set(left, top, left + 256, top + 256);
        drawSprite(canvas, paint, atlas, frame, x, y, size, angle, sx, sy);
    }

    private void drawSprite(Canvas canvas, Paint paint, Bitmap art, Rect src, double x, double y,
                            double size, double angle, double sx, double sy) {
        int saved = canvas.save();
        canvas.translate((float) x, (float) y);
        canvas.rotate((float) angle);
        canvas.scale((float) sx, (float) sy);
        float half = (float) size / 2;
        ink.set(-half, -half, half, half);
        paint.setAlpha(255);
        canvas.drawBitmap(art, src, ink, paint);
        canvas.restoreToCount(saved);
    }

    private static double unit(double p) { return Math.min(1, Math.max(0, p)); }
    private static double mix(double a, double b, double p) { return a + (b - a) * p; }
    private static double smooth(double p) { double t = unit(p); return t * t * (3 - 2 * t); }
}
