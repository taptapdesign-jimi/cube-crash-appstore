package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Canvas projection of the native iOS Kite formation, departures and flag field. */
final class BoardKiteFinale {
    static final String HERO = "assets/shop/kite/green kite 2.svg";
    static final String BACKGROUND = "assets/shop/kite/kite2.svg";
    static final List<String> ASSETS = List.of(HERO, BACKGROUND,
            flag(1), flag(2), flag(3), flag(4), "assets/shop/kite/kite-green@2x.png");
    static final double DURATION = 4.7;
    private static final double HERO_SIZE = 390;
    private static final double[] WIND_TIMES = {0, .19, .43, .64, .83, 1};
    private static final double[] WIND_X = {0, 56, 22, -57, -26, 0}, WIND_Y = {0, -27, 19, -12, 23, 0};
    private static final double[] WIND_ROTATION = {-3, 10, 4, -11, -6, -3};
    private static final double[] WIND_SCALE_X = {1, 1.025, .985, 1.02, .99, 1};
    private static final double[] WIND_SCALE_Y = {1, .975, 1.015, .98, 1.01, 1};
    private static final double[] SCALE_TIMES = {0, .155, .285, .415, .585}, SCALE = {1.4, .86, 1.07, .97, 1};
    private static final double[] STRETCH_TIMES = {0, .11, .225, .38, .51, .64, .81};
    private static final double[] STRETCH = {.86, .82, 1.18, .9, 1.06, .98, 1};
    private record Point(double x, double y) {}
    private record Pose(Point point, double bank, double scale, int facing) {}
    private record Flag(BoardBeeFinale.Leaf leaf, double angle) {}
    private enum Role { LOWER, HERO, UPPER }

    private record Wind(double x, double y, double phaseX, double phaseY, double rateX, double rateY) {
        Wind(Random random) {
            this(90 + 210 * random.nextDouble(), 70 + 130 * random.nextDouble(),
                    random.nextDouble() * 2 * Math.PI, random.nextDouble() * 2 * Math.PI,
                    .85 + .45 * random.nextDouble(), .95 + .50 * random.nextDouble());
        }

        Point offset(double time) {
            double fade = smooth(time / .65);
            return new Point((Math.sin(time * rateX + phaseX) - Math.sin(phaseX)) * x * .5 * fade,
                    (Math.sin(time * rateY + phaseY) - Math.sin(phaseY)) * y * .5 * fade);
        }
    }

    private static final class Departure {
        final Role role;
        final double start, duration, rise, phase, drift, tempo, padding;
        final int style;

        Departure(Role role, int forcedStyle, double forcedStart, Random random) {
            this.role = role;
            double timing = random.nextDouble(), travel = random.nextDouble();
            double floatTime = random.nextDouble(), lift = random.nextDouble();
            double naturalStart = switch (role) {
                case LOWER -> 2.12 + .12 * timing;
                case HERO -> 2.65 + .10 * timing;
                case UPPER -> 3.15 + .12 * timing;
            };
            start = Double.isNaN(forcedStart) ? naturalStart : forcedStart;
            duration = switch (role) {
                case LOWER -> 1.24 + .16 * travel + .24 + .11 * floatTime;
                case HERO -> 1.05 + .13 * travel + .17 + .08 * floatTime;
                case UPPER -> .88 + .12 * travel + .10 + .07 * floatTime;
            };
            rise = switch (role) {
                case LOWER -> 100 + 25 * lift;
                case HERO -> 120 + 25 * lift;
                case UPPER -> 95 + 25 * lift;
            };
            phase = random.nextDouble() * 2 * Math.PI;
            style = forcedStyle < 0 ? (int) (phase / (2 * Math.PI) * 3) : forcedStyle;
            drift = 18 + 24 * random.nextDouble();
            tempo = .88 + .28 * random.nextDouble() + role.ordinal() * .13;
            random.nextDouble(); // Native departure captures bank amplitude before padding.
            padding = 40 * random.nextDouble();
        }

        Point point(Point anchor, Point velocity, double target, double elapsed) {
            double p = unit(elapsed / duration), ease = smooth(Math.pow(p, tempo));
            double tangent = p * (1 - p) * (1 - p) * duration;
            double envelope = Math.pow(Math.sin(Math.PI * p), 2);
            double bend = switch (style) {
                case 0 -> drift * Math.sin(2 * Math.PI * p + phase) * envelope;
                case 1 -> drift * Math.sin(3 * Math.PI * p + phase) * envelope;
                default -> drift * (-1 + .4 * Math.sin(3 * Math.PI * p + phase)) * envelope;
            };
            double lift = switch (style) {
                case 0 -> 18 * Math.sin(Math.PI * p) * envelope;
                case 1 -> -14 * Math.sin(2 * Math.PI * p) * envelope;
                default -> -22 * Math.sin(Math.PI * p) * envelope;
            };
            return new Point(mix(anchor.x(), target, ease) + velocity.x() * tangent + bend,
                    Math.max(anchor.y() - 150, anchor.y() - rise * ease + velocity.y() * tangent + lift));
        }

        double bank(double initial, double elapsed) {
            double p = unit(elapsed);
            double turn = smooth(p / .65);
            double rebound = 2.5 * Math.sin(3 * Math.PI * p) * Math.pow(Math.sin(Math.PI * p), 2);
            return Math.copySign(Math.min(20, Math.max(3, mix(Math.abs(initial), 19, turn) + rebound)), initial);
        }

        double stretch(double elapsed) {
            if (elapsed <= 0 || elapsed >= 1) return 1;
            double envelope = Math.pow(Math.sin(Math.PI * elapsed), 2);
            return 1 + (role == Role.HERO ? .085 : .14) * Math.sin(3 * Math.PI * elapsed) * envelope;
        }
    }

    private final class Companion {
        final int side, index;
        final double phase, delay, size;
        final Wind wind;
        final Departure departure;
        final Pose anchor;
        final Point velocity;

        Companion(int index, int oppositeSide, Random random) {
            this.index = index;
            double draw = random.nextDouble();
            side = index == 0 ? (draw < .5 ? -1 : 1) : oppositeSide;
            phase = draw * .12;
            delay = .45 + index * .2;
            size = index == 0 ? 228 : 288;
            double timing = random.nextDouble();
            departure = new Departure(index == 0 ? Role.UPPER : Role.LOWER, (heroDeparture.style + index + 1) % 3,
                    index == 0 ? heroDeparture.start + .4 + .1 * timing : Double.NaN, random);
            wind = new Wind(random);
            anchor = formation(departure.start);
            velocity = tangent(formation(departure.start - .001).point(), formation(departure.start + .001).point());
        }

        Pose formation(double time) {
            double local = Math.max(0, time - delay);
            Point drift = wind.offset(local);
            double gap = (index == 0 ? 150 : 280) + drift.y() * drift.y() / 200;
            double inset = Math.min(size * .56, Math.min(width, height) * .46);
            double x = index == 0 ? width * .5 + side * (45 + Math.sqrt(drift.x() * drift.x() + 16) - 4)
                    : width * .5 + drift.x();
            double arrival = smooth(local / 1.15);
            double targetY = contained(hover(time).y() + (index == 0 ? -gap : gap), height, inset);
            double targetX = contained(x, width, inset);
            Point point = index == 0
                    ? new Point(mix(side > 0 ? -size * .55 : width + size * .55, targetX, arrival),
                            mix(height * .5, targetY, arrival))
                    : new Point(targetX, mix(Math.max(height + size * .7, targetY), targetY, arrival));
            return new Pose(point, side * (5 + Math.sin(local * Math.PI / 1.8 + phase) * 1.5),
                    entrance(local, .275), -side);
        }

        Pose pose(double time) {
            if (time <= departure.start) return formation(time);
            double edge = size * .75 + departure.padding;
            double elapsed = time - departure.start;
            Point point = departure.point(anchor.point(), velocity, side < 0 ? -edge : width + edge, elapsed);
            return new Pose(point, departure.bank(anchor.bank(), elapsed), anchor.scale(), -side);
        }

        double stretch(double time) {
            return fabric(time - delay) * departure.stretch(time - departure.start);
        }
    }

    private final double width, height, verticalDirection, phase;
    private final int facing;
    private final Point origin, anchor, velocity;
    private final Departure heroDeparture;
    private final Wind heroWind;
    private final Companion[] companions;
    private final List<Flag> mainFlags = new ArrayList<>(84);
    private final List<Flag> companionFlags = new ArrayList<>(16);
    private final Rect frame = new Rect();
    private final RectF ink = new RectF();

    BoardKiteFinale(double width, double height, double x, double y, Random random) {
        this.width = width;
        this.height = height;
        origin = new Point(Math.min(width - 56, Math.max(56, x)), Math.min(height - 120, Math.max(120, y)));
        phase = random.nextDouble() * 2 * Math.PI;
        facing = phase < Math.PI ? 1 : -1;
        heroDeparture = new Departure(Role.HERO, -1, Double.NaN, random);
        heroWind = new Wind(random);
        verticalDirection = random.nextDouble() < .5 ? -1 : 1;
        anchor = hover(heroDeparture.start);
        velocity = tangent(hover(heroDeparture.start - .001), hover(heroDeparture.start + .001));
        Companion first = new Companion(0, 0, random);
        companions = new Companion[]{first, new Companion(1, -first.side, random)};
        prepareFlags(random);
    }

    private Point hover(double time) {
        double t = Math.max(0, time), fade = smooth(t / .45);
        double inset = Math.min(HERO_SIZE * .5 + 26, width * .5);
        double center = Math.min(width - inset, Math.max(inset, origin.x()));
        Point drift = heroWind.offset(t);
        double dx = wind(WIND_X, t) * .035 * fade;
        double dy = wind(WIND_Y, t) * .025 * fade;
        double first = height * (verticalDirection > 0 ? .85 : .15);
        double y = t <= 1.1 ? mix(origin.y(), first, smooth(t / 1.1))
                : mix(first, height - first, smooth((t - 1.1) / (heroDeparture.start - 1.1)));
        return new Point(mix(origin.x(), center, 1 - Math.pow(1 - unit(t / .85), 3)) + drift.x() + dx, y + dy);
    }

    private Point heroPoint(double time) {
        if (time <= heroDeparture.start) return hover(time);
        double edge = HERO_SIZE * .9 + heroDeparture.padding;
        return heroDeparture.point(anchor, velocity, facing < 0 ? -edge : width + edge, time - heroDeparture.start);
    }

    private Pose heroPose(double time) {
        double angle = facing * 15;
        if (time <= heroDeparture.start) {
            double vx = (heroPoint(Math.min(DURATION, time + .01)).x() - heroPoint(Math.max(0, time - .01)).x()) / .02;
            double windAngle = (vx * .018 + wind(WIND_ROTATION, time) * .08) * smooth(time / .45);
            double start = facing * Math.min(15, Math.max(4, Math.abs(windAngle)));
            angle = mix(start, angle, smooth((time - heroDeparture.start + .45) / .45));
        } else {
            angle = heroDeparture.bank(angle, time - heroDeparture.start);
        }
        return new Pose(heroPoint(time), angle, entrance(time, .225), facing);
    }

    private double heroStretch(double time) {
        return fabric(time) * heroDeparture.stretch(time - heroDeparture.start);
    }

    private void prepareFlags(Random random) {
        List<BoardBeeFinale.Leaf> mainLeaves = new ArrayList<>(84);
        List<BoardBeeFinale.Leaf> extras = new ArrayList<>(16);
        for (int batch = 0; batch < 2; batch++) {
            double seed = phase + batch * 1.7;
            for (int index = 0; index < 42; index++) {
                int lane = index % 3, burst = index / 3;
                boolean merge = index < 12;
                double time = merge ? lane * .018 + burst * .028 : burst * (3.15 / 13) + lane * .018;
                double life = Math.min(1.18 + index % 5 * .09, DURATION - time);
                double unit = (Math.sin((index + 1) * 91.731 + seed * 13.17) + 1) * .5;
                double angle = index * 2.399963229728653 + unit * .9;
                double scatter = width * (.476 + unit * .714);
                double vx = Math.cos(angle) * scatter / life, vy = Math.sin(angle) * scatter / life - 90 - lane * 18;
                double boost = merge ? 2 : index % 5 == 0 ? 1.5 : unit > .78 ? 2 : 1;
                double w = (16 + Math.round((unit * 17 + index * 7.31) % 1 * 22)) * boost;
                double h = (14 + Math.round((Math.sin((index + 3) * 47.17 + seed * 5.3) + 1) * .5 * 28)) * boost;
                Point point = flagOrigin(heroPose(time), HERO_SIZE, heroStretch(time));
                mainLeaves.add(leaf(2 + random.nextInt(2), w * .6, h * .6, lane != 0, time, life, point,
                        vx, vy, index * 1.73, (index % 2 == 1 ? 1 : -1) * (260 + index % 6 * 48),
                        lane != 0 ? 1.08 : .88, lane != 0 ? 1 : .86));
            }
        }
        for (Companion companion : companions) {
            int[] flags = {1, 2, 3, 4};
            for (int i = 3; i >= 1; i--) {
                int slot = random.nextInt(i + 1);
                int prior = flags[i]; flags[i] = flags[slot]; flags[slot] = prior;
            }
            for (int index = 0; index < 8; index++) {
                double time = companion.delay + .6 + index * .3 + random.nextDouble() * .075;
                double life = Math.min(1.5, DURATION - time);
                Point point = flagOrigin(companion.pose(time), companion.size, companion.stretch(time));
                BoardBeeFinale.Leaf reference = mainLeaves.get(companion.index * 8 + index);
                extras.add(leaf(flags[index % 4], reference.width() * .5, reference.height() * .5,
                        true, time, life, point, -companion.side * (24 + random.nextDouble() * 30),
                        15, random.nextDouble() * 6, (random.nextDouble() - .5) * 180, reference.scale(), .9));
            }
        }
        for (var leaf : mainLeaves) mainFlags.add(new Flag(leaf, random.nextDouble() * 360));
        for (var leaf : extras) companionFlags.add(new Flag(leaf, random.nextDouble() * 360));
    }

    private BoardBeeFinale.Leaf leaf(int art, double w, double h, boolean front, double time, double life,
                                    Point point, double vx, double vy, double flutter, double spin,
                                    double scale, double opacity) {
        double gravity = Math.max(320, 2 * (Math.max(120, height - point.y() + 110) - vy * life) / (life * life));
        return new BoardBeeFinale.Leaf(art, w, h, front, time, life, point.x(), point.y(), vx, vy,
                gravity, flutter, spin, scale, opacity);
    }

    void draw(Canvas canvas, Paint paint, Map<String, Bitmap> images, double time) {
        double t = Math.min(time, DURATION);
        drawFlags(canvas, paint, images, mainFlags, time);
        for (Companion companion : companions) {
            if (time >= companion.delay) {
                drawCarrier(canvas, paint, images, companion.pose(t), companion.stretch(time),
                        companion.size, time - companion.delay, false);
            }
        }
        drawFlags(canvas, paint, images, companionFlags, time);
        drawCarrier(canvas, paint, images, heroPose(t), heroStretch(t), HERO_SIZE, t, true);
    }

    private void drawCarrier(Canvas canvas, Paint paint, Map<String, Bitmap> images, Pose pose,
                             double stretch, double size, double local, boolean hero) {
        int saved = canvas.save();
        canvas.translate((float) pose.point().x(), (float) pose.point().y());
        canvas.rotate((float) pose.bank());
        canvas.scale((float) (pose.scale() * stretch * pose.facing()), (float) (pose.scale() / stretch));
        Bitmap atlas = images.get(hero ? HERO : BACKGROUND);
        paint.setAlpha(255);
        if (atlas != null) {
            double sourceTime = hero ? local * 1.3 : local * 2;
            double duration = hero ? 2.55 : 1.6;
            int columns = hero ? 5 : 8, rows = hero ? 8 : 12;
            int count = columns * rows;
            int cell = Math.min(count - 1, (int) (sourceTime % duration / duration * count));
            int left = (cell % columns) * atlas.getWidth() / columns;
            int top = (cell / columns) * atlas.getHeight() / rows;
            frame.set(left, top, (cell % columns + 1) * atlas.getWidth() / columns,
                    (cell / columns + 1) * atlas.getHeight() / rows);
            float half = (float) (size * (hero ? .75 : 1) / 2);
            if (hero) {
                canvas.translate((float) (green(GREEN_X, sourceTime) * size / 640),
                        (float) (green(GREEN_Y, sourceTime) * size / 640));
                canvas.rotate((float) green(GREEN_ROTATION, sourceTime));
                float scale = (float) green(GREEN_SCALE, sourceTime);
                canvas.scale(scale, scale);
            } else {
                canvas.scale((float) wind(WIND_SCALE_X, local), (float) wind(WIND_SCALE_Y, local));
            }
            ink.set(-half, -half, half, half);
            canvas.drawBitmap(atlas, frame, ink, paint);
        } else {
            Bitmap fallback = images.get(ASSETS.get(6));
            if (fallback != null) {
                float half = (float) size * .3f;
                ink.set(-half, -half, half, half);
                canvas.drawBitmap(fallback, null, ink, paint);
            }
        }
        canvas.restoreToCount(saved);
    }

    private void drawFlags(Canvas canvas, Paint paint, Map<String, Bitmap> images, List<Flag> flags, double time) {
        for (Flag flag : flags) {
            BoardBeeFinale.Leaf leaf = flag.leaf();
            var pose = leaf.sample(time);
            if (pose == null || pose.opacity() <= 0) continue;
            Bitmap image = images.get(flag(leaf.index()));
            if (image == null) continue;
            int saved = canvas.save();
            canvas.translate((float) pose.x(), (float) pose.y());
            canvas.rotate((float) (pose.rotation() + flag.angle()));
            canvas.scale((float) pose.scale(), (float) pose.scale());
            canvas.skew((float) Math.tan(Math.toRadians(pose.skew())), 0);
            canvas.scale((float) pose.imageScaleX(), (float) pose.imageScaleY());
            double fit = Math.min(leaf.width() / image.getWidth(), leaf.height() / image.getHeight()) / 2;
            float w = (float) (image.getWidth() * fit), h = (float) (image.getHeight() * fit);
            ink.set(-w, -h, w, h);
            paint.setAlpha((int) Math.round(255 * pose.opacity()));
            canvas.drawBitmap(image, null, ink, paint);
            canvas.restoreToCount(saved);
        }
        paint.setAlpha(255);
    }

    private static Point flagOrigin(Pose pose, double size, double stretch) {
        double tail = size * .34 * pose.scale() / stretch;
        double angle = Math.toRadians(pose.bank());
        return new Point(pose.point().x() - Math.sin(angle) * tail, pose.point().y() + Math.cos(angle) * tail);
    }

    private static Point tangent(Point before, Point after) {
        return new Point((after.x() - before.x()) / .002, (after.y() - before.y()) / .002);
    }

    private static double contained(double value, double extent, double inset) {
        double half = Math.max(1, extent * .5 - inset);
        return extent * .5 + half * Math.tanh((value - extent * .5) / half);
    }

    private static double entrance(double time, double rise) {
        return time <= rise ? .35 + 1.05 * smooth(time / rise) : sample(SCALE_TIMES, SCALE, time - rise);
    }

    private static double fabric(double time) {
        double t = Math.max(0, time);
        return sample(STRETCH_TIMES, STRETCH, t)
                * (1 + (Math.sin(t * 2.2) * .008 + Math.sin(t * 1.1) * .006) * smooth(t / .45));
    }

    private static String flag(int index) { return "assets/shop/kite/zastavica" + index + ".png"; }
    private static double unit(double p) { return Math.min(1, Math.max(0, p)); }
    private static double smooth(double value) { double p = unit(value); return p * p * (3 - 2 * p); }
    private static double mix(double a, double b, double p) { return a + (b - a) * p; }
    private static double sample(double[] times, double[] values, double t) {
        for (int i = 1; i < times.length; i++) {
            if (t <= times[i]) return mix(values[i - 1], values[i], smooth((t - times[i - 1]) / (times[i] - times[i - 1])));
        }
        return values[values.length - 1];
    }

    private static double wind(double[] values, double time) {
        double phase = time * 2 % 2.8 / 2.8;
        int i = 0;
        while (i + 2 < WIND_TIMES.length && phase > WIND_TIMES[i + 1]) i++;
        double p = (phase - WIND_TIMES[i]) / (WIND_TIMES[i + 1] - WIND_TIMES[i]);
        return mix(values[i], values[i + 1], spline(p, .42, .58));
    }

    private static double green(double[] values, double time) {
        double position = time % 2.55 / 2.55 * 32;
        int i = Math.min(31, (int) position);
        return mix(values[i], values[i + 1], spline(position - i, .33, .67));
    }

    private static double spline(double progress, double a, double b) {
        double low = 0, high = 1;
        for (int i = 0; i < 40; i++) {
            double t = (low + high) / 2, q = 1 - t;
            double x = 3 * q * q * t * a + 3 * q * t * t * b + t * t * t;
            if (x < progress) low = t;
            else high = t;
        }
        return smooth((low + high) / 2);
    }

    // Original green kite SVG transforms retained by NativeKiteArt.
    private static final double[] GREEN_X = {
            -13.79, -6.86, -0.44, 4.97, 9.04, 11.7, 13.08, 13.47, 13.29, 13, 12.97,
            13.48, 14.6, 16.24, 18.09, 19.72, 20.65, 20.39, 18.57, 15.02, 9.74, 3.03,
            -4.64, -12.61, -20.15, -26.52, -31.1, -33.46, -33.39, -30.97, -26.52, -20.57, -13.79
    };
    private static final double[] GREEN_Y = {
            18.85, 21.02, 22.47, 22.79, 21.62, 18.74, 14.07, 7.76, 0.15, -8.24, -16.78,
            -24.79, -31.62, -36.74, -39.76, -40.55, -39.15, -35.86, -31.11, -25.43, -19.39, -13.49,
            -8.13, -3.55, 0.15, 3.08, 5.42, 7.43, 9.39, 11.49, 13.82, 16.34, 18.85
    };
    private static final double[] GREEN_ROTATION = {
            -4.28, -2.14, 0.04, 2.11, 3.96, 5.55, 6.89, 8.01, 8.97, 9.85, 10.72,
            11.58, 12.45, 13.24, 13.89, 14.26, 14.23, 13.7, 12.59, 10.89, 8.65, 5.96,
            2.99, -0.04, -2.92, -5.42, -7.35, -8.58, -9.05, -8.75, -7.77, -6.22, -4.28
    };
    private static final double[] GREEN_SCALE = {
            1, 1, 1, 0.9974, 0.9903, 0.9811, 0.9702, 0.9585, 0.9466, 0.9352, 0.925,
            0.9163, 0.9097, 0.9051, 0.9027, 0.9022, 0.9034, 0.906, 0.9097, 0.9143, 0.9196, 0.9255,
            0.932, 0.939, 0.9466, 0.9547, 0.9632, 0.9719, 0.9804, 0.9883, 0.9951, 1, 1
    };
}
