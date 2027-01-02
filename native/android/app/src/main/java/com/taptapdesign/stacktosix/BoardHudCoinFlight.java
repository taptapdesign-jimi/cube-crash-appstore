package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

/** Finite HUD coin flights. Reaching the trophy retires the sprite before delivering its receipt. */
final class BoardHudCoinFlight extends View {
    record Receipt(String id, int ordinal, PointF origin, boolean gentleLaunch) {}
    record Arrival(String id, float sizeFraction) {}

    private static final String[] SHEET_NAMES = {
            "upright-0", "left-35", "right-35",
            "back-forth-diagonal-15", "back-forth-left-50", "back-forth-right-50"
    };
    private static final int COLUMNS = 10;
    private static final int[] SIZES = {56, 42, 30};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect frame = new Rect();
    private final RectF ink = new RectF();
    private final LinkedHashMap<String, Flight> flights = new LinkedHashMap<>();
    private final Map<String, Arrival> arrived = new LinkedHashMap<>();
    private final Consumer<List<Arrival>> onArrivals;
    private final Runnable onTntLaunch;
    private final Set<String> soundedTntBatches = new HashSet<>();
    private final float density;
    private Bitmap coin;
    private Bitmap[] sheets;
    private boolean active;
    private long previousFrame;
    private final Runnable deliver = this::deliverArrivals;

    BoardHudCoinFlight(Context context, Consumer<List<Arrival>> onArrivals, Runnable onTntLaunch) {
        super(context);
        this.onArrivals = onArrivals;
        this.onTntLaunch = onTntLaunch;
        density = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    static Bitmap[] prepareSheets(AssetManager assets) {
        Bitmap[] result = new Bitmap[SHEET_NAMES.length];
        for (int i = 0; i < result.length; i++) {
            if (Thread.currentThread().isInterrupted()) return null;
            try (InputStream stream = assets.open("assets/hud/native-coin-animation/coin-" + SHEET_NAMES[i] + ".webp")) {
                result[i] = BitmapFactory.decodeStream(stream);
                if (result[i] != null) result[i].prepareToDraw();
            } catch (IOException ignored) {
                // A failed decode uses the bundled HUD coin for that flight.
            }
        }
        return result;
    }

    void setArtwork(Bitmap coin, Bitmap[] sheets) {
        this.coin = coin;
        this.sheets = sheets;
    }

    void synchronize(List<Receipt> receipts, PointF target) {
        Set<String> live = new HashSet<>();
        Map<String, Batch> batches = new HashMap<>();
        for (Receipt receipt : receipts) {
            String id = receipt.id();
            live.add(id);
            String group = id.substring(0, id.lastIndexOf(':'));
            Batch batch = batches.computeIfAbsent(group, ignored -> new Batch());
            if (arrived.containsKey(id)) continue;
            Flight flight = flights.computeIfAbsent(id, ignored -> new Flight(receipt, target, group, batch));
            flight.target.set(target);
            batch.sourceArrival = flight.sourceArrival;
            if (batch.firstFlight == 0) batch.firstFlight = flight.baseDuration;
        }
        boolean removedFlight = flights.keySet().retainAll(live);
        arrived.keySet().retainAll(live);
        soundedTntBatches.retainAll(batches.keySet());
        if (removedFlight || !flights.isEmpty()) postInvalidateOnAnimation();
    }

    void setActive(boolean active) {
        this.active = active;
        previousFrame = 0;
        removeCallbacks(deliver);
        if (active && !arrived.isEmpty()) postOnAnimation(deliver);
        if (active && !flights.isEmpty()) postInvalidateOnAnimation();
    }

    void retire() {
        setActive(false);
        flights.clear();
        arrived.clear();
        soundedTntBatches.clear();
        invalidate();
    }

    private void deliverArrivals() {
        if (!active || arrived.isEmpty()) return;
        List<Arrival> captured = new ArrayList<>(arrived.values());
        arrived.clear();
        onArrivals.accept(captured);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = SystemClock.uptimeMillis();
        float elapsed = !active || previousFrame == 0 ? 0 : Math.min(34, now - previousFrame);
        previousFrame = now;
        boolean reduceMotion = !ValueAnimator.areAnimatorsEnabled();
        var iterator = flights.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            Flight flight = entry.getValue();
            flight.time += elapsed;
            boolean reachedTrophy = reduceMotion || flight.time >= flight.delay + flight.duration;
            if (active && flight.tnt && (reduceMotion || flight.time >= flight.delay)
                    && soundedTntBatches.add(flight.group)) onTntLaunch.run();
            if (active && reachedTrophy) {
                // Record the endpoint frame without the arrived sprite. A hardware
                // display list can otherwise keep drawing it after the clock stops.
                arrived.put(entry.getKey(), new Arrival(entry.getKey(), flight.sizeFraction));
                iterator.remove();
            } else if (!reachedTrophy && flight.time >= flight.delay) {
                drawFlight(canvas, flight);
            }
        }
        if (active && !flights.isEmpty()) postInvalidateOnAnimation();
        else previousFrame = 0;
        if (active && !arrived.isEmpty()) {
            removeCallbacks(deliver);
            postOnAnimation(deliver);
        }
    }

    boolean paintCoin(Canvas canvas, int artwork, float elapsedMs, RectF bounds, Paint brush, Rect source) {
        Bitmap sheet = sheets == null ? null : sheets[artwork];
        if (sheet != null) {
            int rows = artwork < 3 ? 3 : 12;
            int index = (int) (elapsedMs * .06) % (rows * COLUMNS);
            int width = sheet.getWidth() / COLUMNS, height = sheet.getHeight() / rows;
            int left = index % COLUMNS * width, top = index / COLUMNS * height;
            source.set(left, top, left + width, top + height);
            canvas.drawBitmap(sheet, source, bounds, brush);
            return true;
        }
        if (coin == null) return false;
        canvas.drawBitmap(coin, null, bounds, brush);
        return true;
    }

    private void drawFlight(Canvas canvas, Flight flight) {
        float elapsed = flight.time - flight.delay;
        float motion = elapsed;
        if (motion > flight.accelerationStart) {
            float tail = flight.duration - flight.accelerationStart;
            float q = (motion - flight.accelerationStart) / tail;
            motion = flight.accelerationStart + tail * (q + .40f * q * q * q / 3);
        }
        float raw = ForestDragMotion.unit(motion / flight.baseDuration);
        float t = (float) Math.pow(raw, flight.power);
        float fan = (float) (Math.sin(Math.PI * Math.pow(t, flight.bend)) * Math.pow(1 - t, .35));
        float size = ForestDragMotion.mix(flight.size, 28 * density, ForestDragMotion.unit((t - .7f) / .3f));
        float margin = size * .5f;
        float x = flight.target.x;
        float y = flight.target.y;
        if (t < 1) {
            x = withinViewport(ForestDragMotion.mix(flight.x, x, t) + flight.lane * fan, size, getWidth());
            y = withinViewport(ForestDragMotion.mix(flight.y, y, t), size, getHeight());
        }
        ink.set(x - margin, y - margin, x + margin, y + margin);
        canvas.save();
        float spin = Math.min(1, raw / .98f);
        canvas.rotate(flight.angle * (1 - (float) Math.cos(spin * Math.PI)) * .5f, x, y);
        if (!paintCoin(canvas, flight.artwork, elapsed, ink, paint, frame)) {
            paint.setColor(0xffe6a444);
            canvas.drawCircle(x, y, margin * .76f, paint);
        }
        canvas.restore();
    }

    private float withinViewport(float position, float size, int dimension) {
        float margin = Math.min(Math.min(getWidth(), getHeight()) / 2f, size * .75f + 2 * density);
        return Math.max(margin, Math.min(dimension - margin, position));
    }

    private static final class Batch {
        float firstFlight, sourceArrival;
    }

    private final class Flight {
        final PointF target;
        final String group;
        final boolean tnt;
        final float x, y, duration, delay, size, angle, bend, lane;
        final float baseDuration, accelerationStart, power, sourceArrival, sizeFraction;
        final int artwork;
        float time;

        Flight(Receipt receipt, PointF target, String group, Batch schedule) {
            this.target = new PointF(target.x, target.y);
            this.group = group;
            tnt = receipt.gentleLaunch();
            Random random = new Random(receipt.id().hashCode());
            int ordinal = receipt.ordinal();
            float direction = ordinal % 2 == 0 ? -1 : 1;
            float viewportWidth = getWidth() / density, viewportHeight = getHeight() / density;
            float sizeMultiplier = viewportWidth >= 600 && viewportHeight >= 850 && viewportHeight > viewportWidth
                    ? 2.028f : 1.20f;
            Random batch = new Random(group.hashCode());
            int[] sizes = SIZES.clone();
            for (int i = 1; i < sizes.length; i++) {
                int value = sizes[i];
                int j = i;
                while (j > 0 && batch.nextBoolean()) {
                    sizes[j] = sizes[j - 1];
                    j--;
                }
                sizes[j] = value;
            }
            float sourceSize = sizes[ordinal % sizes.length] + (random.nextFloat() - .5f) * 2.5f;
            size = sourceSize * sizeMultiplier * density;
            // iOS uses the authored width before display scaling and trophy shrink.
            sizeFraction = ForestDragMotion.unit((sourceSize - 28.75f) / (57.25f - 28.75f));
            double offsetAngle = random.nextDouble() * 2 * Math.PI;
            float radius = random.nextFloat() * 5 * density;
            float startX = receipt.origin().x + (float) Math.cos(offsetAngle) * radius;
            float startY = receipt.origin().y + (float) Math.sin(offsetAngle) * radius;
            x = withinViewport(startX, size, getWidth());
            y = withinViewport(startY, size, getHeight());
            float distance = (float) Math.hypot(target.x - x, target.y - y);
            angle = (random.nextBoolean() ? 1 : -1) * (12 + random.nextFloat() * 20);
            float variation = (float) Math.abs(Math.sin(Math.toRadians(angle) * 17.13 + sourceSize * .731 + ordinal * 2.399));
            float factor = Math.min(1, Math.max(.6f, (float) Math.hypot(target.x - startX, target.y - startY) / (800 * density)));
            float sourceDelay = ordinal == 0 ? random.nextFloat() * 15
                    : (ordinal == 1 ? 55 : 125) + random.nextFloat() * 30;
            float sourceDuration = 1397.5f * factor + 60 + random.nextFloat() * 280 + ordinal * 60;
            sourceDuration = Math.max(sourceDuration, schedule.sourceArrival + 120 - sourceDelay);
            sourceArrival = sourceDelay + sourceDuration;
            baseDuration = sourceDuration * (1.25f * 1.30f / (.60f * 1.20f * 2 * .90f))
                    * (.82f + variation * .36f) * (receipt.gentleLaunch() ? 1 : .82f);
            power = receipt.gentleLaunch() ? 1.8f : 1.35f;
            accelerationStart = baseDuration * (float) Math.pow(.8, 1 / power);
            duration = accelerationStart + (baseDuration - accelerationStart) / (1 + .40f / 3);
            float firstFlight = schedule.firstFlight > 0 ? schedule.firstFlight : baseDuration;
            delay = ordinal == 0 ? 0 : ordinal / 2 * .12f * firstFlight + ordinal % 2 * 28 + variation * 40;
            artwork = random.nextInt(SHEET_NAMES.length);
            lane = direction * Math.min(150 * density, distance * .42f) * (.70f + variation * .30f) * 1.20f;
            bend = .75f + variation * .50f;
        }
    }
}
