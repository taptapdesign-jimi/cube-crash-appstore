package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Canvas projection of the iOS bottle crossing paths and bubble cohorts. */
final class BoardBottleFinale {
    private static final String PACK = "assets/shop/bottle/bottle animation pack/";
    static final List<String> ASSETS = List.of(
            PACK + "botle1@2x.png", PACK + "botle2@2x.png", PACK + "botle3@2x.png",
            PACK + "bubble1@2x.png", PACK + "bubble2@2x.png", PACK + "bubble3@2x.png",
            PACK + "bubble4@2x.png", PACK + "bubble5@2x.png", PACK + "bubble6@2x.png");
    private record Layer(int asset, double width, double startY, double[] path) {}
    private record Bubble(int asset, double delay, double size, double x, double y, double travel,
                          double pop, double alpha, double scale, double[] pathX, double[] pathY) {}
    private record Trail(int asset, double delay, double size, double travel, double alpha, double port,
                         double startScale, double endScale, double push, double direction) {}
    private static final Layer[] LAYERS = {
            new Layer(0, .30, -.07, new double[]{23, 34, 48, 55, 60}),
            new Layer(0, .22, -.23, new double[]{43, 34, 39, 50, 58}),
            new Layer(1, .36, .03, new double[]{58, 57, 55, 50, 42}),
            new Layer(2, .22, -.17, new double[]{72, 74, 76, 82, 86}),
            new Layer(2, .27, .10, new double[]{81.8, 80, 76, 70, 64})
    };
    private static final int[] WAVE_SIZES = {6, 10, 7, 7, 5, 5};
    private static final double[] WAVE_STARTS = {0, .4, .9, 1.4, 1.9, 2.35};

    private final double width, height;
    private final double[][] angles = new double[LAYERS.length][5];
    private final Trail[][] trails = new Trail[LAYERS.length][12];
    private final List<Bubble> bubbles = new ArrayList<>(40);
    private final RectF ink = new RectF();

    BoardBottleFinale(double width, double height, Random random) {
        this.width = width;
        this.height = height;
        for (int i = 0; i < angles.length; i++) {
            double sign = random.nextBoolean() ? 1 : -1;
            angles[i][0] = sign * (6 + random.nextDouble() * 4) * 1.3;
            for (int j = 1; j < angles[i].length; j++) {
                angles[i][j] = (j % 2 == 0 ? sign : -sign) * (10 + random.nextDouble() * 4) * 1.3;
            }
            for (int j = 0; j < trails[i].length; j++) {
                double delay = (j * 5 + i) / 59.0 * (3.2 - .72);
                trails[i][j] = new Trail(3 + (i * 8 + j) % 6, delay, 8 + Math.pow(random.nextDouble(), .72) * 48,
                        .32 + random.nextDouble() * .18, .3 + random.nextDouble() * .5, .32 + j % 3 * .18,
                        .35 + random.nextDouble() * .2, .9 + random.nextDouble() * .25,
                        8 + random.nextDouble() * 14, random.nextBoolean() ? 1 : -1);
            }
        }
        for (int wave = 0; wave < WAVE_SIZES.length; wave++) {
            for (int slot = 0; slot < WAVE_SIZES[wave]; slot++) {
                double x = (.02 + .96 * (slot + .12 + random.nextDouble() * .76) / WAVE_SIZES[wave]) * width;
                double y = height * (1.03 + random.nextDouble() * .08) + slot % 4 * (50 + random.nextDouble() * 50);
                double size = 18 + Math.pow(random.nextDouble(), 1.6) * 30;
                double rise = y + size * (1.1 + random.nextDouble() * 1.4);
                double weave = Math.max(20, width * (.04 + random.nextDouble() * .16)) * (random.nextBoolean() ? 1 : -1);
                boolean pause = random.nextDouble() < .16;
                double travel = 1.45 + random.nextDouble() * .45;
                double delay = WAVE_STARTS[wave] + slot * (.045 + random.nextDouble() * .035);
                double naturalPop = .12 + travel * (pause ? .46 + random.nextDouble() * .18 : .68 + random.nextDouble() * .28);
                bubbles.add(new Bubble(3 + bubbles.size() % 6, delay, size, x, y, travel,
                        wave >= 4 ? Math.min(naturalPop, 3.75 - delay) : naturalPop, .3 + random.nextDouble() * .5,
                        .75 + random.nextDouble() * .35,
                        new double[]{0, .55 * weave, -.8 * weave, weave, -.7 * weave, .3 * weave},
                        new double[]{0, -.18 * rise, -(pause ? .43 : .38) * rise,
                                -(pause ? .49 : .6) * rise, -(pause ? .7 : .8) * rise, -rise}));
            }
        }
    }

    void draw(Canvas canvas, Paint paint, Map<String, Bitmap> images, double time) {
        if (time >= 5.4) return;
        for (int i = 0; i < LAYERS.length; i++) {
            Layer layer = LAYERS[i];
            Bitmap image = images.get(ASSETS.get(layer.asset()));
            if (image == null) continue;
            double w = width * layer.width();
            double h = w * image.getHeight() / image.getWidth();
            double p = unit((time - .3) / 3.2);
            for (Trail trail : trails[i]) drawTrail(canvas, paint, images, trail, layer, w, h, time);
            if (time < .3 || time >= 3.5) continue;
            double scale = .9 + .36 * p * p;
            double x = layer.path()[0] * width / 100;
            double y = centerY(layer, h, p);
            int saved = canvas.save();
            canvas.translate((float) x, (float) y);
            canvas.scale((float) scale, (float) scale);
            canvas.translate((float) ((crossing(layer.path(), p) - layer.path()[0]) * width / 100), (float) (h * .32));
            int segment = Math.min(3, (int) (p * 4));
            canvas.rotate((float) mix(angles[i][segment], angles[i][segment + 1], sine(p * 4 - segment)));
            ink.set((float) (-w / 2), (float) (-h * .82), (float) (w / 2), (float) (h * .18));
            canvas.drawBitmap(image, null, ink, paint);
            canvas.restoreToCount(saved);
        }
        for (Bubble bubble : bubbles) {
            double local = time - bubble.delay();
            if (local < 0 || local >= bubble.pop() + .14) continue;
            double p = unit((local - .12) / bubble.travel());
            double grow = ForestDragMotion.backOut((float) (local / .12), 2);
            double scale = bubble.scale() * grow, alpha = bubble.alpha() * unit(grow);
            if (local >= bubble.pop()) {
                double pop = local - bubble.pop();
                if (pop < .06) {
                    double step = 1 - Math.pow(1 - pop / .06, 3);
                    scale = mix(bubble.scale(), 1.2, step);
                    alpha = mix(bubble.alpha(), Math.min(.8, bubble.alpha() + .06), step);
                } else {
                    double collapse = unit((pop - .06) / .08);
                    scale = 1.2 * (1 - backIn(collapse));
                    alpha = Math.min(.8, bubble.alpha() + .06) * (1 - Math.pow(collapse, 3));
                }
            }
            drawBubble(canvas, paint, images.get(ASSETS.get(bubble.asset())),
                    bubble.x() + keys(bubble.pathX(), p), bubble.y() + keys(bubble.pathY(), p),
                    bubble.size() * scale, alpha);
        }
    }

    private void drawTrail(Canvas canvas, Paint paint, Map<String, Bitmap> images, Trail trail,
                           Layer layer, double w, double h, double time) {
        double local = time - .3 - trail.delay();
        if (local < 0 || local >= .06 + trail.travel()) return;
        double captured = trail.delay() / 3.2;
        double originX = crossing(layer.path(), captured) * width / 100 + (trail.port() - .5) * w;
        double originY = centerY(layer, h, captured) + .3 * h;
        double p = unit((local - .06) / trail.travel());
        double grow = ForestDragMotion.backOut((float) (local / .06), 2);
        double scale = local < .06 ? trail.startScale() * grow : mix(trail.startScale(), trail.endScale(), sine(p));
        double alpha = trail.alpha() * unit(grow);
        if (local >= trail.travel() - .02) {
            double collapse = unit((local - trail.travel() + .02) / .08);
            scale *= 1 - backIn(collapse);
            alpha *= 1 - Math.pow(collapse, 3);
        }
        drawBubble(canvas, paint, images.get(ASSETS.get(trail.asset())),
                originX + trail.direction() * Math.sin(sine(p) * Math.PI * 3) * 9,
                originY + trail.push() * Math.sin(Math.PI * p) - h * .2 * p, trail.size() * scale, alpha);
    }

    private double centerY(Layer layer, double h, double p) {
        return -.09 * height + h / 2 + mix(layer.startY(), 1.24, p * p) * height;
    }

    private void drawBubble(Canvas canvas, Paint paint, Bitmap image, double x, double y, double size, double alpha) {
        if (image == null || size <= 0 || alpha <= 0) return;
        float half = (float) size / 2;
        ink.set((float) x - half, (float) y - half, (float) x + half, (float) y + half);
        paint.setAlpha((int) Math.round(unit(alpha) * 255));
        canvas.drawBitmap(image, null, ink, paint);
        paint.setAlpha(255);
    }

    private static double crossing(double[] path, double progress) {
        double clock = progress * 4;
        int i = Math.min(3, (int) clock);
        double t = clock - i, a = path[Math.max(0, i - 1)], b = path[i], c = path[i + 1], d = path[Math.min(4, i + 2)];
        return .5 * (2 * b + (-a + c) * t + (2 * a - 5 * b + 4 * c - d) * t * t
                + (-a + 3 * b - 3 * c + d) * t * t * t);
    }

    private static double keys(double[] values, double p) {
        double clock = sine(p) * (values.length - 1);
        int i = Math.min(values.length - 2, (int) clock);
        return mix(values[i], values[i + 1], clock - i);
    }

    private static double unit(double p) { return Math.max(0, Math.min(1, p)); }
    private static double sine(double p) { return (1 - Math.cos(p * Math.PI)) / 2; }
    private static double mix(double a, double b, double p) { return a + (b - a) * p; }
    private static double backIn(double p) { return p * p * (4 * p - 3); }
}
