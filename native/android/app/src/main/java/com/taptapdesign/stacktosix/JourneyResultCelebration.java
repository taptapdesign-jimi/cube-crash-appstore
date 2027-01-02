package com.taptapdesign.stacktosix;

import android.content.Context;
import android.graphics.PointF;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Rect;
import android.view.View;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Bounded, visual-only projection of the native Journey result confetti planner. */
final class JourneyResultCelebration extends View {
    private static final double END = 9.8;
    private static final double TWO_PI = Math.PI * 2;
    private static final int[] CONFETTI = {0xfffbc559, 0xfff7a94b, 0xffffe099, 0xfff18545, 0xffedb45c, 0xffffedaa};
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    private final long seed = new Random().nextLong();
    private final float density;
    private final int world;
    private final BoardHudCoinFlight arcadeCoinArtwork;
    private final Rect coinFrame = new Rect();
    private final List<Coin> coins = new ArrayList<>();
    private final List<Leaf> leaves = new ArrayList<>();
    private final List<Bubble> bubbles = new ArrayList<>();
    private final List<Chip> chips = new ArrayList<>();
    private Bitmap[] artwork;
    private Bitmap ship;
    private ShipPlan behind, front;
    private final View foreground;
    private Thread loader;
    private boolean retired;
    private double seconds = -1;

    private record Coin(double birth, double life, double size, double x, double target,
                        double lane, double spin, double phase, int art) {}
    private record Leaf(double birth, double life, double x, double y, double vx, double vy,
                        double gravity, double flutter, double spin, double scale, double alpha,
                        double width, double height, int art) {}
    private record Bubble(double birth, double life, double x, double y, double rise, double direction,
                          double weave, double cycles, double size, double scale, double alpha, int art) {}
    private record Chip(double birth, double x, double y, double endX, double endY, double width,
                        double height, double radius, double rotation, int color) {}

    JourneyResultCelebration(Context context, int board, BoardHudCoinFlight arcadeCoinArtwork) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        this.arcadeCoinArtwork = arcadeCoinArtwork;
        world = (board - 1) / 10;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        foreground = arcadeCoinArtwork == null && world == 2 ? new View(context) {
            @Override protected void onDraw(Canvas canvas) {
                if (retired || ship == null || seconds < 0 || seconds >= ShipPlan.DURATION) return;
                int saved = canvas.save();
                canvas.scale(density, density);
                drawShip(canvas, front);
                canvas.restoreToCount(saved);
            }
        } : null;
        if (foreground != null) foreground.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    View foreground() { return foreground; }

    void prepare() {
        if (arcadeCoinArtwork != null || loader != null || artwork != null || retired) return;
        String path = world == 0 ? "assets/shop/bee/leaf" : "assets/shop/bottle/bottle animation pack/bubble";
        loader = new Thread(() -> {
            if (world == 2) {
                Bitmap prepared = BitmapFactory.decodeResource(getResources(), R.drawable.result_area_ship);
                if (prepared != null) prepared.prepareToDraw();
                post(() -> {
                    if (retired) return;
                    ship = prepared;
                    invalidate();
                    foreground.invalidate();
                });
                return;
            }
            Bitmap[] prepared = new Bitmap[6];
            for (int i = 0; i < prepared.length; i++) {
                if (Thread.currentThread().isInterrupted()) return;
                try (var stream = getContext().getAssets().open(path + (i + 1) + "@2x.png")) {
                    prepared[i] = BitmapFactory.decodeStream(stream);
                    if (prepared[i] != null) prepared[i].prepareToDraw();
                } catch (IOException missingArt) {
                    return;
                }
            }
            post(() -> {
                if (!retired) {
                    artwork = prepared;
                    invalidate();
                }
            });
        }, "journey-result-confetti");
        loader.start();
    }

    void paint(double time) {
        if (retired) return;
        seconds = time;
        invalidate();
        if (foreground != null) foreground.invalidate();
    }

    void retire() {
        retired = true;
        if (loader != null) loader.interrupt();
        loader = null;
        artwork = null;
        ship = null;
        behind = front = null;
        if (foreground != null) foreground.invalidate();
        leaves.clear();
        bubbles.clear();
        chips.clear();
        coins.clear();
        invalidate();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (retired) return;
        leaves.clear();
        bubbles.clear();
        chips.clear();
        coins.clear();
        double w = width / density, h = height / density;
        Random random = new Random(seed);
        if (arcadeCoinArtwork != null) {
            for (int i = 0; i < 24; i++) {
                double size = 40 + random.nextDouble() * 56;
                double available = Math.max(0, w - size);
                coins.add(new Coin(i / 3.6, 2.75 + random.nextDouble() * .5, size,
                        size / 2 + random.nextDouble() * available,
                        size / 2 + random.nextDouble() * available,
                        (random.nextDouble() - .5) * w * .52,
                        (random.nextBoolean() ? 1 : -1) * (35 + random.nextDouble() * 55),
                        random.nextDouble() * 360, i % 6));
            }
            return;
        }
        switch (world) {
            case 0 -> seedLeaves(w, h, random);
            case 1 -> seedBubbles(w, h, random);
            default -> {
                seedChips(w, h, random);
                float zoom = w >= 600 && h >= 850 && h > w ? (float) (w / 390) : 1;
                behind = new ShipPlan(true, w / zoom, h / zoom, zoom, random);
                front = new ShipPlan(false, w / zoom, h / zoom, zoom, random);
            }
        }
    }

    private static double leafLife(int index) {
        int wave = index / 3, slot = index % 3;
        double oldBirth = index < 12 ? slot * .018 + wave * .028 : wave * (2.9 / 13) + slot * .018;
        return Math.min(1.18 + (index % 5) * .09, 3.86 - oldBirth);
    }

    private void seedLeaves(double width, double height, Random random) {
        double lastEnd = Math.max(leafLife(39), Math.max(.018 + leafLife(40), .036 + leafLife(41)));
        double phase = random.nextDouble() * TWO_PI;
        for (int i = 0; i < 42; i++) {
            double life = leafLife(i), birth = (i / 3) / 13.0 * (END - lastEnd) + i % 3 * .018;
            double unit = (Math.sin((i + 1) * 91.731 + phase * 13.17) + 1) * .5;
            double angle = (i * 2.399963229728653 + unit * .9) % TWO_PI;
            double x = (i + .5) / 42 * width + Math.cos(angle) * (12 + i % 4 * 9);
            double boost = i < 12 ? 2 : i % 5 == 0 ? 1.5 : unit > .78 ? 2 : 1;
            double w = (16 + Math.round((unit * 17 + i * 7.31) % 1 * 22)) * boost;
            double h = (14 + Math.round((Math.sin((i + 3) * 47.17 + phase * 5.3) + 1) * 14)) * boost;
            double y = -h * .6 - i % 3 * 8, scatter = width * (.476 + unit * .714);
            double vx = Math.cos(angle) * scatter / life, vy = Math.sin(angle) * scatter / life - 90 - i % 3 * 18;
            double gravity = Math.max(320, 2 * (Math.max(120, height - y + 110) - vy * life) / (life * life));
            leaves.add(new Leaf(birth, life, x, y, vx, vy, gravity, i * 1.73,
                    (i % 2 == 1 ? 1 : -1) * (260 + i % 6 * 48), i % 3 != 0 ? 1.08 : .88,
                    i % 3 != 0 ? 1 : .86, w, h, i % 6));
        }
    }

    private void seedBubbles(double width, double height, Random random) {
        double[] alphas = new double[40];
        for (int i = 0; i < alphas.length; i++) alphas[i] = .2 + (int) ((i + random.nextDouble()) / 8) * .1;
        for (int i = 39; i > 0; i--) {
            int other = random.nextInt(i + 1);
            double swap = alphas[i];
            alphas[i] = alphas[other];
            alphas[other] = swap;
        }
        int[] waves = {6, 10, 7, 7, 5, 5};
        int ordinal = 0;
        for (int wave = 0; wave < waves.length; wave++) for (int slot = 0; slot < waves[wave]; slot++, ordinal++) {
            double lane = (slot + .12 + random.nextDouble() * .76) / waves[wave];
            double y = height * (1.03 + random.nextDouble() * .08) + (slot % 4) * (50 + random.nextDouble() * 50);
            double size = (18 + Math.pow(random.nextDouble(), 1.6) * 42) * (ordinal >= 25 ? 1.08 : 2.4);
            double rise = y + size * (1.1 + random.nextDouble() * 1.4);
            int direction = random.nextBoolean() ? 1 : -1;
            double weave = Math.max(16, width * (.03 + random.nextDouble() * .09));
            double cycles = 1.35 + random.nextDouble() * .3;
            double life = 1.65 + random.nextDouble() * .5;
            double delay = slot * (.045 + random.nextDouble() * .035);
            bubbles.add(new Bubble(wave / 5.0 * 7.33 + (ordinal == 39 ? .32 : delay),
                    ordinal == 39 ? 2.15 : life, (.02 + lane * .96) * width, y, rise, direction,
                    weave, cycles, size, .75 + random.nextDouble() * .35, alphas[ordinal], ordinal % 6));
        }
    }

    private void seedChips(double width, double height, Random random) {
        double[] origins = {-.3, 1.3, .25, .75};
        double[] angles = {Math.PI / 4, Math.PI * .75, Math.PI / 2 - .3, Math.PI / 2 + .3};
        double[] minimum = {120, 150, 180}, maximum = {180, 220, 280};
        for (int burst = 0; burst < 5; burst++) {
            double batch = burst == 0 ? 0 : random.nextDouble() * .2;
            for (int origin = 0; origin < origins.length; origin++) for (int i = 0; i < 15; i++) {
                double angle = angles[origin] + (random.nextDouble() - .5) * .25;
                int category = i % 3;
                double velocity = minimum[category] + random.nextDouble() * (maximum[category] - minimum[category]);
                double x = width * origins[origin] + (origin % 2 == 0 ? 1 : -1) * random.nextDouble() * 150;
                double y = -height * .3 + random.nextDouble() * 50;
                double wiggle = 80 + random.nextDouble() * 120, phase = random.nextDouble() * TWO_PI;
                double endX = x + Math.cos(angle) * velocity * 2 + Math.sin(phase + 1) * wiggle;
                double birth = burst + batch + Math.max(0, random.nextDouble() * 3 - .4);
                boolean strip = i % 2 == 0;
                chips.add(new Chip(birth, x, y, endX, y + height * 1.3,
                        strip ? 3 + random.nextDouble() : 4 + random.nextDouble() * 2,
                        strip ? 8 + random.nextDouble() * 7 : 6 + random.nextDouble() * 4,
                        strip ? 2 : 1, 360 + random.nextDouble() * 720, CONFETTI[i % CONFETTI.length]));
            }
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        if (retired || seconds < 0 || seconds >= END) return;
        int pixelSpace = canvas.save();
        canvas.scale(density, density);
        if (arcadeCoinArtwork != null) drawArcadeCoins(canvas);
        else if (world == 2) {
            if (ship != null && seconds < ShipPlan.DURATION) drawShip(canvas, behind);
            drawChips(canvas);
        }
        else if (artwork != null && world == 0) drawLeaves(canvas);
        else if (artwork != null) drawBubbles(canvas);
        canvas.restoreToCount(pixelSpace);
    }

    private void drawArcadeCoins(Canvas canvas) {
        double height = getHeight() / density;
        for (Coin coin : coins) {
            double age = seconds - coin.birth();
            if (age < 0 || age >= coin.life()) continue;
            double t = (1 - Math.cos(Math.PI * age / coin.life())) / 2;
            float x = (float) (coin.x() + (coin.target() - coin.x()) * t + coin.lane() * Math.sin(Math.PI * t));
            float y = (float) (height + coin.size() + 8 - (height + 2.5 * coin.size() + 16) * t);
            float radius = (float) (coin.size() * (1 - .5 * unit((height - y) / height)) / 2);
            rect.set(x - radius, y - radius, x + radius, y + radius);
            int saved = canvas.save();
            canvas.rotate((float) (coin.phase() + age * coin.spin()), x, y);
            arcadeCoinArtwork.paintCoin(canvas, coin.art(), (float) (age * 1000), rect, brush, coinFrame);
            canvas.restoreToCount(saved);
        }
    }

    private void drawLeaves(Canvas canvas) {
        for (Leaf p : leaves) {
            double age = seconds - p.birth();
            if (age < 0 || age >= p.life()) continue;
            double progress = age / p.life(), enter = unit(age / .07);
            double scale = p.scale() * (.45 + enter * .7) * (1 - progress * .18);
            double x = p.x() + p.vx() * age + Math.sin(age * 8.5 + p.flutter()) * (18 + 28 * progress);
            double y = p.y() + p.vy() * age + p.gravity() * age * age * .5
                    + Math.cos(age * 10.5 + p.flutter()) * (14 + 19 * progress);
            int saved = canvas.save();
            canvas.translate((float) x, (float) y);
            canvas.rotate((float) (p.spin() * age + Math.sin(age * 11 + p.flutter()) * 16));
            canvas.scale((float) scale, (float) scale);
            canvas.skew((float) Math.tan(Math.toRadians(Math.sin(age * 13 + p.flutter()) * 9)), 0);
            canvas.scale((float) (.96 + Math.sin(age * 12 + p.flutter()) * .07),
                    (float) (1.01 - Math.sin(age * 12 + p.flutter()) * .06));
            drawImage(canvas, p.art(), p.width(), p.height(), p.alpha() * enter * unit((1 - progress) / .28));
            canvas.restoreToCount(saved);
        }
    }

    private void drawBubbles(Canvas canvas) {
        for (Bubble p : bubbles) {
            double age = seconds - p.birth();
            if (age < 0 || age >= p.life()) continue;
            double progress = age / p.life(), enter = unit(age / .12);
            double scale = p.scale() * (.35 + (.5 - Math.cos(Math.PI * enter) * .5) * .65) * (.96 + progress * .12);
            double x = p.x() + p.direction() * p.weave() * Math.sin(progress * TWO_PI * p.cycles());
            double y = p.y() - progress * p.rise();
            int saved = canvas.save();
            canvas.translate((float) x, (float) y);
            double size = p.size() * scale;
            drawImage(canvas, p.art(), size, size, p.alpha() * enter * unit((1 - progress) / .08));
            canvas.restoreToCount(saved);
        }
    }

    private void drawChips(Canvas canvas) {
        for (Chip p : chips) {
            double age = seconds - p.birth();
            if (age < 0 || age >= 3) continue;
            float progress = AREA_EASE.getInterpolation((float) age / 3);
            int saved = canvas.save();
            canvas.translate((float) (p.x() + (p.endX() - p.x()) * progress),
                    (float) (p.y() + (p.endY() - p.y()) * progress));
            canvas.rotate((float) p.rotation() * progress);
            footprint(p.width(), p.height());
            brush.setColor(p.color());
            brush.setAlpha(230);
            canvas.drawRoundRect(rect, (float) p.radius(), (float) p.radius(), brush);
            canvas.restoreToCount(saved);
        }
    }

    private static final android.view.animation.PathInterpolator AREA_EASE =
            new android.view.animation.PathInterpolator(0, 0, .58f, 1);

    private void drawImage(Canvas canvas, int index, double width, double height, double alpha) {
        Bitmap image = artwork[index];
        if (image == null) return;
        footprint(width, height);
        brush.setAlpha((int) Math.round(unit(alpha) * 255));
        canvas.drawBitmap(image, null, rect, brush);
    }

    private void footprint(double width, double height) {
        rect.set((float) (-width / 2), (float) (-height / 2), (float) (width / 2), (float) (height / 2));
    }

    private void drawShip(Canvas canvas, ShipPlan plan) {
        if (plan == null) return;
        double sample = seconds / ShipPlan.DURATION * (ShipPlan.SAMPLES - 1);
        int i = Math.min(ShipPlan.SAMPLES - 2, (int) sample);
        double t = sample - i;
        double width = plan.size, height = width * ship.getHeight() / ship.getWidth();
        double x = plan.sample(plan.x, i, t) + width / 2;
        double y = plan.sample(plan.y, i, t) + height / 2;
        int saved = canvas.save();
        canvas.translate((float) x, (float) y);
        canvas.rotate((float) plan.sample(plan.rotation, i, t));
        float scale = (float) plan.sample(plan.scale, i, t);
        canvas.scale(scale, scale);
        footprint(width, height);
        brush.setAlpha(plan.opacity);
        canvas.drawBitmap(ship, null, rect, brush);
        canvas.restoreToCount(saved);
    }

    /** The iOS NativeResultArea55FlightPlan's sampled viewport paths. */
    private static final class ShipPlan {
        static final double DURATION = 6.7;
        static final int SAMPLES = 202;
        final double[] x = new double[SAMPLES], y = new double[SAMPLES];
        final double[] rotation = new double[SAMPLES], scale = new double[SAMPLES];
        final double size;
        final int opacity;

        ShipPlan(boolean left, double width, double height, double zoom, Random random) {
            size = (left ? 62 : 74) * zoom;
            opacity = left ? 179 : 230;
            int startEdge = random.nextInt(3);
            int endEdge = (startEdge + 1 + random.nextInt(2)) % 3;
            PointF start = edge(startEdge, left, width, height, random);
            PointF end = edge(endEdge, left, width, height, random);
            double amplitude = draw(random, 30, 60), phaseX = draw(random, 0, TWO_PI);
            double phaseY = draw(random, 0, TWO_PI), bank = draw(random, .8, 1.2);
            double driftX = left ? draw(random, .55, .72) : draw(random, .82, .99);
            double driftY = left ? draw(random, .48, .66) : draw(random, .72, .91);
            double hoverX = left ? draw(random, 3, 3.7) : draw(random, 4.1, 4.9);
            double hoverY = left ? draw(random, 3.8, 4.5) : draw(random, 4.8, 5.6);
            double direction = random.nextBoolean() ? 1 : -1;
            java.util.function.DoubleUnaryOperator sampleX = time -> {
                double t = unit(time), motion = t * DURATION / END;
                double center = width * ((left ? .16 : .70) + .08 * Math.sin(direction * motion * TWO_PI * driftX + phaseX))
                        + Math.min(amplitude * .45, width * .027) * Math.sin(motion * TWO_PI * hoverX + phaseY);
                return position(t, start.x, center, end.x);
            };
            for (int i = 0; i < SAMPLES; i++) {
                double t = (double) i / (SAMPLES - 1), motion = t * DURATION / END;
                double centerY = height * ((left ? .34 : .58) + .15 * Math.sin(motion * TWO_PI * driftY + phaseY))
                        + Math.min(amplitude * .75, height * .045) * Math.sin(motion * TWO_PI * hoverY + phaseX);
                double velocity = (sampleX.applyAsDouble(t + .0001) - sampleX.applyAsDouble(t - .0001)) / (.0002 * DURATION);
                x[i] = rounded(sampleX.applyAsDouble(t)) * zoom;
                y[i] = rounded(position(t, start.y, centerY, end.y)) * zoom;
                rotation[i] = rounded(Math.max(-30, Math.min(30, 6 * Math.tanh(velocity / 110)
                        + 24 * Math.sin(motion * TWO_PI * bank + phaseX))));
                scale[i] = rounded((1 + .025 * Math.sin(motion * TWO_PI * hoverX + phaseY)) * (left ? .92 : 1.04));
            }
        }

        double sample(double[] values, int i, double progress) {
            return values[i] + progress * (values[i + 1] - values[i]);
        }

        private static PointF edge(int edge, boolean left, double width, double height, Random random) {
            double x = left ? draw(random, width * .06, width * .22) : draw(random, width * .68, width * .82);
            return switch (edge) {
                case 0 -> new PointF((float) x, -112);
                case 1 -> new PointF(left ? -112 : (float) (width + 112), (float) draw(random, 0, height));
                default -> new PointF((float) x, (float) (height + 112));
            };
        }

        private static double position(double t, double start, double center, double end) {
            double enter = smooth(t / .16), leave = smooth((t - .76) / .24);
            return (start + (center - start) * enter) * (1 - leave) + end * leave;
        }

        private static double smooth(double value) {
            double t = unit(value);
            return t * t * t * (t * (t * 6 - 15) + 10);
        }

        private static double draw(Random random, double min, double max) {
            return min + random.nextDouble() * (max - min);
        }

        private static double rounded(double value) { return Math.round(value * 1000) / 1000.0; }
    }

    private static double unit(double value) { return Math.min(1, Math.max(0, value)); }
}
