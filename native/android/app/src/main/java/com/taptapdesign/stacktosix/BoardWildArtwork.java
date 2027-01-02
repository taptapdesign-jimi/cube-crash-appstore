package com.taptapdesign.stacktosix;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Board-owned release faces and authored bitmap idle tracks. One decoder serves the live cohort. */
final class BoardWildArtwork {
    private static final String SHOP = "assets/shop/";
    private static final int[] MUSHROOM_SMOKE_COLORS = {0xfffff1e5, 0xffffe1d2, 0xfff7c8b7};
    private static final Map<String, String> FACES = Map.ofEntries(
            Map.entry("wild", "assets/wild.png"), Map.entry("wild-juice", "assets/wild-juice.png"),
            Map.entry("wild-magnet", "assets/wild-magnet.png"), Map.entry("wild-tnt", SHOP + "explosion pack/tnt.png"),
            Map.entry("baloon", SHOP + "baloon/baloon.png"), Map.entry("fish", SHOP + "fish/fish.png"),
            Map.entry("kanta", SHOP + "kanta/04.png"), Map.entry("bloob", SHOP + "bloob/bloob.png"),
            Map.entry("kite", SHOP + "kite/kite-green@2x.png"), Map.entry("bee", SHOP + "bee/bee1@2x.png"),
            Map.entry("bloob-ball", SHOP + "bloog ball/bloob-ball@2x.png"),
            Map.entry("laser-gun", SHOP + "gun/right gun@2x.png"),
            Map.entry("spaceship", SHOP + "spaceship/spaceship@2x.png"), Map.entry("bottle", SHOP + "bottle/glass bottle@2x.png"),
            Map.entry("honey", SHOP + "honey/honey.png"), Map.entry("flower", SHOP + "bush/flower.png"),
            Map.entry("coconut", SHOP + "coconut/coconut.png"), Map.entry("barell", SHOP + "barell/barell-static.png"),
            Map.entry("mushroom", SHOP + "mushroom/mushroom.png"), Map.entry("robo-cube", SHOP + "robo/robo-cube1.png"),
            Map.entry("cubero", SHOP + "cubero/cubero.png"), Map.entry("beach-ball", SHOP + "ball/ball.png"));

    private record Sheet(String path, int width, int height, int columns, int count,
                         double cycle, double active, int loops, double rest,
                         float anchorX, float anchorY, float scale, boolean drag) {
        int frame(double seconds) {
            double run = cycle * loops;
            double local = seconds % (run + rest);
            if (local >= run) return 0;
            local %= cycle;
            return local >= active ? 0 : Math.min(count - 1, (int) (local / active * count));
        }
    }

    private static final Map<String, Sheet> SHEETS = Map.ofEntries(
            Map.entry("wild", new Sheet(SHOP + "star/star-pixi-sheet.webp", 151, 147, 27, 120,
                    2, 2, 1, 0, .5f, 86.39f/147, 1, true)),
            Map.entry("wild-juice", new Sheet(SHOP + "juice/juice-pixi-sheet.webp", 129, 187, 31, 84,
                    2, 1.4, 1, 0, 67.326f/129, 119.38f/187, 1, true)),
            Map.entry("mushroom", new Sheet(SHOP + "mushroom/mushroom-pixi-sheet.webp", 133, 152, 30, 120,
                    2, 2, 1, 0, 69f/133, 86f/152, 1, false)),
            Map.entry("robo-cube", new Sheet(SHOP + "robo/robo-pixi-sheet.webp", 151, 172, 27, 144,
                    2.4, 2.4, 1, 0, 79.5f/151, 104.5f/172, 1, false)),
            Map.entry("beach-ball", new Sheet(SHOP + "ball/ball-pixi-sheet.webp", 176, 210, 23, 84,
                    1.4, 1.4, 1, 0, 88.5f/176, 149.65f/210, 1, false)),
            Map.entry("barell", new Sheet(SHOP + "barell/barell-pixi-sheet.webp", 270, 351, 9, 54,
                    .821428571, .821428571, 2, 1, .5f, 221f/351, 115.2f/194, true)),
            Map.entry("kite", new Sheet(SHOP + "kite/green kite 2.svg", 240, 240, 5, 40,
                    2.55/1.3, 2.55/1.3, 1, 0, .5f, .5f, 128f/240, true)),
            Map.entry("coconut", new Sheet(SHOP + "coconut/coconut.svg", 192, 192, 8, 128,
                    4.032, 4.032, 1, 0, .5f, .5f, 2f/3, true)),
            Map.entry("bloob", new Sheet(SHOP + "bloob/bloob.svg", 256, 256, 8, 40,
                    1.635865961197037, 1.635865961197037, 1, 0, .5f, .5f, .5f, true)),
            Map.entry("bloob-ball", new Sheet(SHOP + "bloog ball/bloob ball.svg", 256, 256, 8, 32,
                    .355555555557, .355555555557, 1, 0, .5f, .5f, .5f, true)),
            Map.entry("cubero", new Sheet(SHOP + "cubero/cubero.svg", 480, 540, 7, 7,
                    1.5/1.3, 1.5/1.3, 1, 0, .5f, 480f/540, 128f/360.5f, true)),
            Map.entry("fish", new Sheet(SHOP + "fish/fish.svg", 224, 224, 9, 72,
                    1.125, 1.125, 1, 0, 137f/224, .5f, 128f/224, true)));

    private static final double[] BLOOB_FRAME_STARTS = {0, 2/64., 3/64., 5/64., 6/64., 8/64., 10/64., 11/64.,
            13/64., 14/64., 16/64., 18/64., 19/64., 21/64., 22/64., 24/64., 26/64., 27/64., 29/64., 30/64.,
            32/64., 34/64., 35/64., 37/64., 38/64., 40/64., 42/64., 43/64., 45/64., 46/64., 48/64.,
            50/64., 51/64., 53/64., 54/64., 56/64., 58/64., 59/64., 61/64., 62/64.};
    private static final double[] ORB_FRAME_STARTS = {0, .017919921875, .047265625, .084228515625,
            .125, .165771484375, .202734375, .232080078125, .25, .267919921875, .297265625, .334228515625,
            .375, .415771484375, .452734375, .482080078125, .5, .517919921875, .547265625, .584228515625,
            .625, .665771484375, .702734375, .732080078125, .75, .767919921875, .797265625, .834228515625,
            .875, .915771484375, .952734375, .982080078125};
    private static final double[] CUBERO_FRAME_STARTS = {0, .09, .18, .27, .36, .54, .63, .72, .81, .9, 1};
    private static final int[] BEE_COLLECTION_ORDER = {0, 1, 3, 2};
    private static final int[] CUBERO_FRAME_ORDER = {0, 1, 2, 3, 4, 3, 2, 1, 5, 6, 0};

    private static int frameIndex(double time, double[] starts) {
        int i = 0;
        while (i + 1 < starts.length && starts[i + 1] <= time) i++;
        return i;
    }

    private record Art(Bitmap fallback, Bitmap atlas, Bitmap[] frames,
                       RectF stillInk, RectF[] frameInk, RectF[] atlasInk) {}
    record Pose(float x, float y, float rotation, float scaleX, float scaleY) {
        private static final Pose REST = new Pose(0, 0, 0, 1, 1);
    }

    private final boolean collectionDetail;
    private final Matrix collectionBodyPose = new Matrix();
    private final AssetManager assets;
    private final Runnable repaint;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private final Map<String, Art> artwork = new HashMap<>();
    private static final class Ticket {
        volatile boolean cancelled;
    }

    private final Map<String, Ticket> pending = new HashMap<>();
    private final Rect source = new Rect();
    private final RectF target = new RectF();
    private final float[] kantaScales = new float[2];
    private static final double KANTA_BUBBLE_CYCLE = 3.60;
    // At most three overlapping emissions, including the short double.
    private static final double[] KANTA_BUBBLE_BIRTH = {0, .85, 1.73, 2.61, 2.73};
    private boolean closed;
    private BoardJuiceIdleFizz collectionFizz;
    private LaserIdleCycle[] collectionLaserRoute;
    private BoardLaserRelay.Art laserArt;
    private BoardMagnetShimmer magnetShimmer;

    BoardWildArtwork(AssetManager assets, Runnable repaint) {
        this(assets, repaint, false);
    }

    BoardWildArtwork(AssetManager assets, Runnable repaint, boolean collectionDetail) {
        this.collectionDetail = collectionDetail;
        this.assets = assets;
        this.repaint = repaint;
    }

    void retain(Set<String> live) {
        if (closed) return;
        if (!live.contains("laser-gun")) {
            laserArt = null;
            collectionLaserRoute = null;
        } else if (collectionDetail && collectionLaserRoute == null) {
            collectionLaserRoute = prepareCollectionLaserRoute();
        }
        if (!live.contains("wild-magnet")) magnetShimmer = null;
        artwork.keySet().retainAll(live);
        pending.entrySet().removeIf(entry -> {
            if (live.contains(entry.getKey())) return false;
            entry.getValue().cancelled = true;
            return true;
        });
        for (String id : live) {
            if (artwork.containsKey(id) || pending.containsKey(id) || !FACES.containsKey(id)) continue;
            Ticket ticket = new Ticket();
            pending.put(id, ticket);
            decoder.execute(() -> prepare(id, ticket));
        }
    }

    boolean initialFacesPrepared(Set<String> live) {
        for (String id : live) {
            if (FACES.containsKey(id) && !artwork.containsKey(id)) return false;
        }
        return true;
    }

    boolean motionPreparationComplete(String id) {
        return !closed && !pending.containsKey(id);
    }

    private Bitmap decode(String path) {
        try (InputStream input = assets.open(path)) {
            return BitmapFactory.decodeStream(input);
        } catch (IOException ignored) {
            return null;
        }
    }

    private void prepare(String id, Ticket ticket) {
        if (ticket.cancelled) return;
        Bitmap fallback = decode(FACES.get(id));
        BoardLaserRelay.Art laser = null;
        if ("laser-gun".equals(id)) {
            Bitmap[] frames = new Bitmap[6];
            for (int i = 0; i < frames.length; ++i) {
                if (ticket.cancelled) return;
                frames[i] = decode(SHOP + "gun/lasergun" + (i + 1) + "@2x.png");
            }
            laser = new BoardLaserRelay.Art(frames, decode(SHOP + "gun/left laser@2x.png"),
                    decode(SHOP + "gun/right laser@2x.png"));
        }
        if (ticket.cancelled || Thread.currentThread().isInterrupted()) return;
        if (fallback != null) fallback.prepareToDraw();
        if (laser != null && laser.ready()) laser.prepareToDraw();
        BoardMagnetShimmer preparedMagnet = "wild-magnet".equals(id) && fallback != null
                ? new BoardMagnetShimmer(fallback) : null;
        BoardLaserRelay.Art preparedLaser = laser;
        RectF stillInk = collectionDetail ? measureStill(fallback) : null;
        main.post(() -> {
            if (pending.get(id) != ticket) return;
            if (preparedLaser != null && preparedLaser.ready()) laserArt = preparedLaser;
            if (preparedMagnet != null) magnetShimmer = preparedMagnet;
            artwork.put(id, new Art(fallback, null, null, stillInk, null, null));
            if (!SHEETS.containsKey(id) && !id.equals("bee") && !id.equals("spaceship") && !id.equals("flower") && !id.equals("honey") && !id.equals("kanta")) {
                pending.remove(id);
            } else {
                decoder.execute(() -> prepareMotion(id, ticket, fallback, stillInk));
            }
            repaint.run();
        });
    }

    BoardLaserRelay.Art laserArt() { return laserArt; }

    private void prepareMotion(String id, Ticket ticket, Bitmap fallback, RectF stillInk) {
        if (ticket.cancelled) return;
        Sheet sheet = SHEETS.get(id);
        String path = sheet == null ? null : collectionDetail && id.equals("cubero")
                ? SHOP + "cubero/cubero-animation.svg" : sheet.path();
        Bitmap atlas = path == null ? null : path.endsWith(".svg")
                ? BoardEmbeddedArtwork.load(assets, path) : decode(path);
        Bitmap[] frames = null;
        if (id.equals("bee") || id.equals("spaceship")) {
            frames = new Bitmap[4];
            for (int i = 0; i < frames.length; i++) {
                if (Thread.currentThread().isInterrupted()) return;
                frames[i] = decode(id.equals("bee") ? SHOP + "bee/bee" + (i + 1) + "@2x.png"
                        : SHOP + "spaceship/spaceship-idle" + (i + 1) + ".png");
            }
        }
        switch (id) {
            case "wild" -> frames = new Bitmap[]{decode("assets/small-star@3x.png")};
            case "flower" -> frames = new Bitmap[]{decode(SHOP + "bush/flower-pixi-source.png")};
            case "kanta" -> frames = new Bitmap[]{decode(SHOP + "kanta/02.png")};
            case "honey" -> {
                frames = new Bitmap[7];
                for (int i = 0; i < frames.length; i++) frames[i] = decode(SHOP + "honey/bee" + (i + 1) + "@2x.png");
            }
            default -> { }
        }
        if (ticket.cancelled || Thread.currentThread().isInterrupted()) return;
        RectF[] atlasInk = collectionDetail ? measureAtlas(atlas, sheet, ticket) : null;
        RectF[] frameInk = collectionDetail && frames != null ? new RectF[frames.length] : null;
        if (frameInk != null) {
            for (int i = 0; i < frames.length && !ticket.cancelled; i++) {
                if (id.equals("bee") || id.equals("spaceship") || id.equals("flower")) {
                    frameInk[i] = measureStill(frames[i]);
                }
            }
        }
        Bitmap[] completedFrames = frames;
        main.post(() -> {
            if (pending.get(id) != ticket) return;
            pending.remove(id);
            artwork.put(id, new Art(fallback, atlas, completedFrames, stillInk, frameInk, atlasInk));
            repaint.run();
        });
    }

    private static RectF measureStill(Bitmap bitmap) {
        if (bitmap == null) return null;
        int width = bitmap.getWidth(), height = bitmap.getHeight();
        return measureBody(bitmap, 0, 0, width, height, new int[width * height]);
    }

    private static RectF[] measureAtlas(Bitmap atlas, Sheet sheet, Ticket ticket) {
        if (atlas == null) return null;
        int width = sheet.width(), height = sheet.height();
        int[] pixels = new int[width * height];
        RectF[] frames = new RectF[sheet.count()];
        for (int i = 0; i < frames.length && !ticket.cancelled; i++) {
            int x = i % sheet.columns() * width, y = i / sheet.columns() * height;
            if (x + width <= atlas.getWidth() && y + height <= atlas.getHeight()) {
                frames[i] = measureBody(atlas, x, y, width, height, pixels);
            }
        }
        return frames;
    }

    private static RectF measureBody(Bitmap bitmap, int left, int top, int width, int height, int[] pixels) {
        bitmap.getPixels(pixels, 0, width, left, top, width, height);
        int x0 = width, y0 = height, x1 = -1, y1 = -1;
        for (int y = 0; y < height; y++) {
            int row = y * width;
            int first = 0;
            while (first < width && (pixels[row + first] >>> 24) <= 8) first++;
            if (first == width) continue;
            int last = width - 1;
            while (last > first && (pixels[row + last] >>> 24) <= 8) last--;
            x0 = Math.min(x0, first);
            y0 = Math.min(y0, y);
            x1 = Math.max(x1, last);
            y1 = y;
        }
        return x1 < 0 ? null : new RectF((float) x0 / width, (float) y0 / height,
                (float) (x1 + 1) / width, (float) (y1 + 1) / height);
    }

    /** Body ink at a 128px draw size. Effect layers and particles are excluded. */
    boolean collectionBodyBounds(String id, double seconds, boolean animate, Matrix projection, RectF bounds) {
        Art art = artwork.get(id);
        if (art == null || art.stillInk() == null) return false;
        Pose pose = collectionPose(id, art, seconds, animate);
        Sheet sheet = SHEETS.get(id);
        RectF ink = art.stillInk();
        float width = 128, height = 128, anchorX = .5f, anchorY = .5f;
        if (animate && art.atlasInk() != null) {
            ink = art.atlasInk()[collectionAtlasFrame(id, sheet, seconds)];
            if (ink == null) return false;
            width = sheet.width() * sheet.scale();
            height = sheet.height() * sheet.scale();
            anchorX = sheet.anchorX();
            anchorY = sheet.anchorY();
        } else {
            switch (id) {
                case "wild-magnet" -> width = height = 122.88f;
                case "kanta" -> width = 128f * 128 / 171;
                case "laser-gun" -> width = height = 184.32f;
                case "spaceship" -> width = height = 147.456f;
                case "barell" -> { width = 160.2f; height = 207.9f; anchorY = 221f / 351; }
                case "cubero" -> width = 170;
                default -> { }
            }
            if (animate && art.frameInk() != null) {
                int frame = switch (id) {
                    case "bee" -> BEE_COLLECTION_ORDER[(int) (seconds * .4356 / .04) % art.frameInk().length];
                    case "spaceship" -> (int) (seconds / .18) % art.frameInk().length;
                    default -> 0;
                };
                if (art.frameInk()[frame] != null) ink = art.frameInk()[frame];
            }
        }
        bounds.set((ink.left - anchorX) * width, (ink.top - anchorY) * height,
                (ink.right - anchorX) * width, (ink.bottom - anchorY) * height);
        collectionBodyPose.setTranslate(pose.x(), pose.y());
        collectionBodyPose.preRotate(pose.rotation());
        collectionBodyPose.preScale(pose.scaleX(), pose.scaleY());
        if (id.equals("kanta")) {
            float correction = -(8 - width * .25f) * .5f;
            float pivot = height / 2;
            if (projection == null) bounds.offset(8 + correction, 0);
            else {
                BoardWildMotion.kanta(seconds, 0, kantaScales);
                float bodyX = 8 + correction + bounds.centerX() * kantaScales[0];
                float bodyY = pivot + (bounds.bottom - pivot) * kantaScales[1];
                bounds.set(bodyX, bodyY, bodyX, bodyY);
            }
        }
        if (projection != null) collectionBodyPose.postConcat(projection);
        collectionBodyPose.mapRect(bounds);
        return true;
    }

    float collectionVerticalOffset(String id, double seconds) {
        Art art = artwork.get(id);
        return art == null ? 0 : collectionPose(id, art, seconds, true).y();
    }

    boolean needsFrame(String id) {
        Art loaded = artwork.get(id);
        if (loaded == null) return false;
        return loaded.atlas() != null || loaded.frames() != null
                || switch (id) {
                    case "bee", "kite", "laser-gun", "bottle", "baloon", "spaceship", "wild-tnt", "wild-magnet" -> true;
                    default -> false;
                };
    }

    boolean drawStoryStar(Canvas canvas, Paint brush, int size, double seconds) {
        Art star = artwork.get("wild");
        if (star == null || star.atlas() == null) return false;
        Sheet sheet = SHEETS.get("wild");
        int frame = sheet.frame(seconds);
        int left = frame % sheet.columns() * sheet.width();
        int top = frame / sheet.columns() * sheet.height();
        source.set(left, top, left + sheet.width(), top + sheet.height());
        target.set(0, 0, size, size);
        canvas.drawBitmap(star.atlas(), source, target, brush);
        return true;
    }

    Bitmap plainStarHaloTexture() {
        Art star = artwork.get("wild");
        return star == null || star.frames() == null ? null : star.frames()[0];
    }

    boolean draw(Canvas canvas, Paint brush, String id, String archetype, float side, double seconds,
                 boolean animate, boolean moving, boolean faceLeft) {
        return draw(canvas, brush, id, archetype, side, seconds, animate, moving, faceLeft, 0, false);
    }

    boolean draw(Canvas canvas, Paint brush, String id, String archetype, float side, double seconds,
                 boolean animate, boolean moving, boolean faceLeft, int seed, boolean board) {
        return draw(canvas, brush, id, archetype, side, seconds, animate, moving, faceLeft, seed, board ? Surface.BOARD : Surface.PREVIEW, null, -1);
    }

    boolean drawBoardHoney(Canvas canvas, Paint brush, float side, boolean animate, BoardHoneyIdleMotion idle) {
        return draw(canvas, brush, "honey", "wild-magnet", side, 0,
                animate, false, false, 0, Surface.BOARD, idle, -1);
    }

    boolean drawCollection(Canvas canvas, Paint brush, String id, float side, double seconds, boolean animate) {
        return draw(canvas, brush, id, id, side, seconds, animate, false, false, 0, Surface.COLLECTION, null, -1);
    }

    private final Map<String, BoardJuiceIdleFizz> boardFizz = new HashMap<>();

    boolean drawBoard(Canvas canvas, Paint brush, String tile, String id, String archetype, float side,
                      double seconds, boolean animate, boolean moving, boolean faceLeft, int seed,
                      double shimmerAge) {
        int opacity = brush.getAlpha();
        boolean painted = draw(canvas, brush, id, archetype, side, seconds, animate, moving,
                faceLeft, seed, Surface.BOARD, null, shimmerAge);
        if (moving) boardFizz.remove(tile);
        if (painted && animate && !moving && BoardJuiceIdleFizz.supports(id)) {
            int saved = canvas.save();
            canvas.scale(side / 128, side / 128);
            BoardJuiceIdleFizz fizz = boardFizz.computeIfAbsent(tile, key -> new BoardJuiceIdleFizz(key.hashCode()));
            fizz.draw(canvas, effects, opacity, seconds);
            canvas.restoreToCount(saved);
        }
        return painted;
    }

    void retainBoardFizz(Set<String> live) {
        boardFizz.keySet().retainAll(live);
    }

    private enum Surface { PREVIEW, BOARD, COLLECTION, DELIVERY }

    boolean drawDelivery(Canvas canvas, Paint brush, String id, String archetype, float side,
                         double seconds, boolean faceLeft) {
        return draw(canvas, brush, id, archetype, side, seconds, true, true, faceLeft, 0,
                Surface.DELIVERY, null, -1);
    }

    private boolean draw(Canvas canvas, Paint brush, String id, String archetype, float side, double seconds,
                         boolean animate, boolean moving, boolean faceLeft, int seed, Surface surface,
                         BoardHoneyIdleMotion honeyIdle, double shimmerAge) {
        Art art = artwork.get(id);
        if (art == null || art.fallback() == null) return false;
        int saved = canvas.save();
        boolean delivery = surface == Surface.DELIVERY;
        boolean board = surface == Surface.BOARD || delivery;
        boolean collection = surface == Surface.COLLECTION;
        double collectionSeconds = seconds;
        if (collection && id.equals("bee")) seconds *= .4356;
        float boardScale = board ? switch (id) {
            case "beach-ball" -> .90f;
            case "honey", "coconut", "cubero" -> .95f;
            case "fish", "bee" -> 1.10f;
            default -> 1;
        } : 1;
        boolean boardCoconut = board && id.equals("coconut");
        float scale = side / 128 * boardScale;
        boolean embeddedPoseReady = !(id.equals("cubero") || id.equals("fish")) || art.atlas() != null;
        Pose pose = collection ? collectionPose(id, art, collectionSeconds, animate)
                : animate && embeddedPoseReady
                && (!moving || id.equals("cubero") || id.equals("fish") || id.equals("spaceship"))
                ? pose(id, seconds) : Pose.REST;
        if (!collection && animate && id.equals("bloob-ball") && art.atlas() != null) {
            var gas = BoardGasIdleMotion.sample(seconds, board && (!moving || delivery));
            pose = new Pose(gas.x(), gas.y(), gas.rotation(), gas.scaleX(), gas.scaleY());
        }
        if (collection && animate) drawCollectionEffects(canvas, brush.getAlpha(), id, scale, collectionSeconds, true);
        canvas.translate(pose.x() * scale, (pose.y() + (board && id.equals("baloon") ? 4 : 0)) * scale);
        canvas.rotate(pose.rotation());
        canvas.scale(pose.scaleX() * (faceLeft && !id.equals("kanta") ? -1 : 1), pose.scaleY());
        if ((board || collection) && animate && !moving && id.equals("mushroom")) {
            drawMushroomSmoke(canvas, brush.getAlpha(), scale, seconds);
        }
        Sheet sheet = SHEETS.get(id);
        if (art.atlas() != null && (boardCoconut || animate && (delivery || !moving || sheet.drag()))) {
            double phase = seconds % sheet.cycle() / sheet.cycle();
            int frame = collection ? collectionAtlasFrame(id, sheet, collectionSeconds) : switch (id) {
                case "coconut" -> boardCoconut && (moving || !animate) ? 0 : sheet.frame(seconds);
                case "bloob" -> frameIndex(phase, BLOOB_FRAME_STARTS);
                case "bloob-ball" -> frameIndex(phase, ORB_FRAME_STARTS);
                case "cubero" -> CUBERO_FRAME_ORDER[frameIndex(phase, CUBERO_FRAME_STARTS)];
                default -> delivery && !sheet.drag() ? 0 : sheet.frame(seconds);
            };
            int left = frame % sheet.columns() * sheet.width();
            int top = frame / sheet.columns() * sheet.height();
            source.set(left, top, left + sheet.width(), top + sheet.height());
            // The iOS board enlarges these sheets independently of their base artwork.
            float sheetSize = board ? switch (id) {
                case "coconut" -> 1.56f;
                case "bloob" -> 1.44f;
                // Match the visible iPhone kite across the sampled idle frames.
                case "kite" -> moving && !delivery ? 1 : 1.16f;
                default -> 1;
            } : 1;
            float sheetScale = sheet.scale() * scale * sheetSize;
            setTarget(sheet.width() * sheetScale, sheet.height() * sheetScale, sheet.anchorX(), sheet.anchorY());
            if (boardCoconut) target.offset(0, -10 * scale);
            canvas.drawBitmap(art.atlas(), source, target, brush);
        } else {
            Bitmap face = art.fallback();
            if (animate && art.frames() != null && (id.equals("bee") || id.equals("spaceship"))) {
                double period = id.equals("bee") ? (moving ? .032 : .04) : .18;
                int frame = (int) (seconds / period) % art.frames().length;
                if (collection && id.equals("bee")) frame = BEE_COLLECTION_ORDER[frame];
                Bitmap sample = art.frames()[frame];
                if (sample != null) face = sample;
            }
            if (animate && !moving && id.equals("flower") && art.frames() != null && art.frames()[0] != null) {
                face = art.frames()[0];
            }
            boolean plainMagnet = id.equals("wild-magnet");
            float magnetSize = board && (!moving || delivery) && plainMagnet ? .90f : 1;
            float width = archetype.equals("wild-magnet") ? 122.88f * magnetSize : 128;
            float height = width;
            float anchorY = .5f;
            switch (id) {
                case "kanta" -> { width = 128f * 128 / 171; height = 128; }
                case "laser-gun" -> width = height = 184.32f;
                case "spaceship" -> width = height = 147.456f;
                case "barell" -> { width = 160.2f; height = 207.9f; anchorY = 221f / 351; }
                case "cubero" -> { width = 170; height = 128; }
                default -> { }
            }
            if (animate && !moving && id.equals("bottle")) {
                canvas.translate(0, height * scale * .5f);
                anchorY = 1;
            }
            if (id.equals("kanta") && art.frames() != null && art.frames()[0] != null) {
                drawKanta(canvas, brush, face, art.frames()[0], width, height, scale, seconds,
                        animate && !moving, faceLeft, seed, collection);
            } else {
                if (animate && id.equals("honey") && art.frames() != null) {
                    drawHoneyBees(canvas, brush, art.frames(), seconds, scale, false, honeyIdle);
                }
                if (animate && id.equals("spaceship")) drawSpaceshipEngine(canvas, brush.getAlpha(), scale, seconds);
                if (boardCoconut) {
                    // Match the static PNG's painted bounds to frame zero's
                    // painted bounds while the Coconut atlas is still loading.
                    float frameScale = SHEETS.get(id).scale() * 1.56f * scale;
                    float left = (40.5f - 96) * frameScale;
                    float top = (51.3f - 96) * frameScale - 10 * scale;
                    float extent = 111.3f * frameScale;
                    source.set(5, 7, 123, 122);
                    target.set(left, top, left + extent, top + extent);
                    canvas.drawBitmap(face, source, target, brush);
                } else {
                    setTarget(width * scale, height * scale, .5f, anchorY);
                    if (board && animate && !moving && (id.equals("wild-tnt") || id.equals("wild-magnet"))) {
                        int body = canvas.save();
                        Pose rock = bottleRock(seconds, false);
                        canvas.translate(0, rock.y() * scale);
                        canvas.rotate(rock.rotation(), 0, target.bottom);
                        canvas.drawBitmap(face, null, target, brush);
                        if (plainMagnet && magnetShimmer != null) {
                            magnetShimmer.draw(canvas, target, shimmerAge, brush.getAlpha());
                        }
                        canvas.restoreToCount(body);
                    } else {
                        canvas.drawBitmap(face, null, target, brush);
                        if (board && plainMagnet && animate && magnetShimmer != null) {
                            magnetShimmer.draw(canvas, target, shimmerAge, brush.getAlpha());
                        }
                    }
                }
                if (animate && id.equals("honey") && art.frames() != null) {
                    drawHoneyBees(canvas, brush, art.frames(), seconds, scale, true, honeyIdle);
                }
            }
            if (!collection && animate && !moving && id.equals("wild-tnt")) drawFuse(canvas, brush, scale, seconds);
        }
        canvas.restoreToCount(saved);
        if (collection && animate) drawCollectionEffects(canvas, brush.getAlpha(), id, scale, collectionSeconds, false);
        return true;
    }

    private static final int[] POLLEN_COLORS = {0xfffff16b, 0xffffe246, 0xffffce34};

    private void drawCollectionEffects(Canvas canvas, int opacity, String id, float scale, double seconds, boolean behind) {
        if (id.equals("fish") || id.equals("bottle") || BoardJuiceIdleFizz.supports(id)) {
            if (collectionFizz == null) collectionFizz = new BoardJuiceIdleFizz(id.hashCode(), id.equals("bottle"));
            int layer = canvas.save();
            canvas.scale(scale, scale);
            collectionFizz.drawCollection(canvas, effects, opacity, seconds, behind);
            canvas.restoreToCount(layer);
        } else if (id.equals("honey")) {
            int slot = behind ? 0 : 1;
            double age = (seconds + slot * 2.4) % 4.8;
            double progress = age / 4.8;
            double travel = 1 - (1 - progress) * (1 - progress);
            double alpha = .65 * (1 - Math.pow(Math.max(0, (progress - .6) / .4), 3));
            double growth = BoardCoreFinaleMotion.cubicOut(progress / .3);
            double wave = Math.sin(age * Math.PI * 3.2) * Math.min(1, age / .12);
            double spring = 1 + .12 * Math.exp(-3.5 * age) * Math.sin(age * Math.PI * 5);
            float x = (float) BoardCoreFinaleMotion.mix(slot * 8 - 4, behind ? -12 : 14, travel);
            float y = (float) (BoardCoreFinaleMotion.mix(64, 4, travel) - 108 - 2.2 * wave);
            float radius = behind ? 7 : 9;
            int layer = canvas.save();
            canvas.translate(x * scale, y * scale);
            canvas.scale((float) (BoardCoreFinaleMotion.mix(.2, .8, growth) * (1 + .14 * wave) * spring),
                    (float) (BoardCoreFinaleMotion.mix(.2, .9, growth) / (1 + .14 * wave) * spring));
            effects.setColor(0xfff7d58a);
            effects.setAlpha((int) Math.round(opacity * .6 * alpha));
            canvas.drawCircle(0, 0, radius * scale, effects);
            effects.setStyle(Paint.Style.STROKE);
            effects.setStrokeWidth(scale);
            effects.setAlpha((int) Math.round(opacity * .4 * alpha));
            canvas.drawCircle(0, 0, radius * scale, effects);
            effects.setStyle(Paint.Style.FILL);
            canvas.restoreToCount(layer);
        } else if (id.equals("flower") && !behind) {
            for (int index = 0; index < 12; index++) {
                double age = (seconds - index / 4 * .76) % 2.28;
                if (age < 0 || age >= 2) continue;
                double p = age / 2;
                double side = index % 4 - 1.5;
                double arc = Math.sin(Math.PI * p);
                float x = (float) (side * 22 * p + Math.sin(p * 2 * Math.PI + index) * 8 * arc);
                float y = (float) -(2 + 16 * arc - side * 6 * p);
                effects.setColor(POLLEN_COLORS[index % POLLEN_COLORS.length]);
                effects.setAlpha((int) Math.round(opacity * .8 * Math.min(1, p / .16) * Math.min(1, (1 - p) / .28)));
                int grain = canvas.save();
                canvas.translate(x * scale, y * scale);
                canvas.rotate((float) -Math.toDegrees(side * (.4 + p)));
                canvas.drawOval(-4 * scale, -2 * scale, 4 * scale, 2 * scale, effects);
                canvas.restoreToCount(grain);
            }
        }
    }

    private void drawSpaceshipEngine(Canvas canvas, int opacity, float scale, double time) {
        double phaseTime = time % 1.8 / 1.8;
        for (int index = 0; index < 9; index++) {
            double phase = index / 9.0;
            double local = (phaseTime + phase) % 1;
            boolean even = index % 2 == 0;
            double visibility = Math.min(Math.min(1, local / .16), Math.min(1, (1 - local) / .30));
            double alpha = opacity * (even ? .60 : .78) * visibility;
            double lane = (index % 5 - 2) * 3.2;
            float x = scale * (float) (lane * (.32 + local * .68)
                    + Math.sin(local * Math.PI * 2 + phase * Math.PI) * 2.2
                    + (even ? -1 : 1) * local * 1.8);
            float y = scale * (float) (27 + local * (12 + index % 4 * 3));
            float radius = scale * (float) ((1.45 + index % 3 * .55) * (.72 + (1 - local) * .48));
            effects.setColor(0xff4debff);
            effects.setAlpha((int) Math.round(alpha * .2));
            canvas.drawCircle(x, y, radius * 1.9f, effects);
            effects.setColor(even ? 0xff77f4ff : 0xff35cfea);
            effects.setAlpha((int) Math.round(alpha));
            canvas.drawCircle(x, y, radius, effects);
        }
    }

    private void drawKanta(Canvas canvas, Paint brush, Bitmap front, Bitmap rear, float width,
                           float height, float scale, double time, boolean idle, boolean faceLeft, int seed, boolean collection) {
        float correction = -(8 - width * .25f) * .5f;
        float frontX = scale * (8 + correction);
        float floor = height * scale / 2;
        double phase = time + Math.floorMod(seed, 31) * .07;
        kantaScales[0] = kantaScales[1] = 1;
        if (idle) BoardWildMotion.kanta(phase, seed, kantaScales);
        float sx = kantaScales[0], sy = kantaScales[1];
        float rearX = (correction - width * .4f * (2 - sx)) * scale;
        float rearY = floor - height * scale * .14f;

        if (!collection) {
            int rearPose = canvas.save();
            canvas.translate(rearX, rearY);
            float tilt = 3 + Math.floorMod(seed, 8);
            canvas.rotate(faceLeft ? -tilt : tilt);
            canvas.scale(2 - sx, 2 - sy);
            setTarget(width * scale * .7f, height * scale * .7f, .5f, 1);
            canvas.drawBitmap(rear, null, target, brush);
            canvas.restoreToCount(rearPose);
            if (idle) drawKantaBubbles(canvas, brush.getAlpha(), rearX,
                    rearY - height * scale * .7f * .75f * (2 - sy) + 3 * scale,
                    width, height, scale, phase, true, seed);
        }

        int saved = canvas.save();
        canvas.translate(frontX, floor);
        canvas.scale(sx, sy);
        setTarget(width * scale, height * scale, .5f, 1);
        canvas.drawBitmap(front, null, target, brush);
        canvas.restoreToCount(saved);
        if (idle) drawKantaBubbles(canvas, brush.getAlpha(), frontX,
                floor - height * scale * .75f * sy + 3 * scale,
                width, height, scale, phase, false, seed);
    }

    private void drawKantaBubbles(Canvas canvas, int tileAlpha, float originX, float originY,
                                  float width, float height, float scale, double phase, boolean rear, int seed) {
        double clock = phase % KANTA_BUBBLE_CYCLE;
        int cycle = (int) (phase / KANTA_BUBBLE_CYCLE);
        for (int i = 0; i < KANTA_BUBBLE_BIRTH.length; i++) {
            if ((i % 3 == 1) != rear) continue;
            double age = clock - KANTA_BUBBLE_BIRTH[i];
            int emissionCycle = cycle;
            if (age < 0) {
                if (cycle == 0) continue;
                age += KANTA_BUBBLE_CYCLE;
                emissionCycle--;
            }
            int pick = seed ^ (emissionCycle * 31 + i * 19);
            double duration = 1.1 + Math.floorMod(pick, 41) * .01;
            if (age >= duration) continue;
            float p = (float) (age / duration);
            float drift = (6 + Math.floorMod(pick, 7)) * sine(p * Math.PI * 3) * (1 - p * .3f);
            float lane = (Math.floorMod(pick, 37) / 36f - .5f) * width * (rear ? .7f : 1) * .62f;
            float x = originX + (lane + ((pick & 1) == 0 ? drift : -drift)) * scale;
            float y = originY + (6 - height * .552f * p) * scale;
            float size = p < .42f ? ForestDragMotion.mix(.32f, 1.1f, p / .42f)
                    : p < .88f ? 1.1f : ForestDragMotion.mix(1.1f, 1.48f, (p - .88f) / .12f);
            float radius = (3.8f + i % 3 * .9f) * size * scale;
            int alpha = Math.round(tileAlpha * (.82f + Math.floorMod(pick, 19) * .01f)
                    * (p < .9f ? 1 : (1 - p) / .1f));
            effects.setColor(0xff06f4ff);
            effects.setAlpha(alpha);
            canvas.drawCircle(x, y, radius, effects);
            effects.setColor(Color.WHITE);
            effects.setAlpha(Math.round(alpha * .86f));
            canvas.drawCircle(x - radius * .2f, y - radius * .2f, radius * .3f, effects);
        }
    }

    private void drawHoneyBees(Canvas canvas, Paint brush, Bitmap[] frames, double time, float scale, boolean front,
                              BoardHoneyIdleMotion idle) {
        if (idle != null) {
            int alpha = brush.getAlpha();
            for (BoardHoneyIdleMotion.Bee bee : idle.bees) {
                if (bee.front != front || bee.alpha <= 0) continue;
                Bitmap image = frames[bee.asset - 1];
                if (image == null) continue;
                float x = (float) bee.x * scale, y = (float) bee.y * scale;
                float half = (float) (bee.size() * bee.scale) * scale / 2;
                target.set(x - half, y - half, x + half, y + half);
                brush.setAlpha(Math.round(alpha * (float) bee.alpha));
                canvas.drawBitmap(image, null, target, brush);
            }
            brush.setAlpha(alpha);
            return;
        }
        for (int i = 0; i < 3; i++) {
            // Use the midpoint profiles of NativeHoneyIdleMotion for the
            // reversing orbit, heading artwork and staggered entry.
            double position = HONEY_TURN[i] + time * .25 / 3.2;
            double lap = Math.floor(position);
            double progress = position - lap;
            double direction = (int) lap % 2 == 0 ? 1 : -1;
            double travel = direction > 0 ? BoardCoreFinaleMotion.sine(progress) : 1 - BoardCoreFinaleMotion.sine(progress);
            double angle = 2 * Math.PI * (i / 3.0 + travel * 3.2);
            double sin = Math.sin(angle), cos = Math.cos(angle);
            double entrance = BoardCoreFinaleMotion.clamp((time - .0125 - i * .055) / .35);
            boolean inFront = entrance < 1 || sin >= 0;
            if (inFront != front || entrance <= 0) continue;
            float x = (float) ((cos * .89 + Math.cos(angle * 2.15 + Math.PI) * .11) * HONEY_RADIUS_X[i]
                    + Math.sin(angle * 2.3 + Math.PI) * 1.6) * scale;
            float y = (float) ((sin * .89 + Math.sin(angle * 1.72 - Math.PI) * .11) * HONEY_RADIUS_Y[i]
                    + Math.sin(angle * 3.35 + Math.PI) * 1.54) * scale;
            double vx = -sin * HONEY_RADIUS_X[i] * direction;
            double vy = cos * HONEY_RADIUS_Y[i] * direction;
            double steepness = Math.abs(vx) * .42;
            int heading;
            if (Math.abs(vx) < Math.hypot(vx, vy) * .12) heading = vy < 0 ? 5 : 7;
            else if (vx > 0) heading = vy < -steepness ? 2 : vy > steepness ? 6 : 1;
            else heading = vy < -steepness ? (Math.abs(vy) > Math.abs(vx) * 1.35 ? 5 : 4) : vy > steepness ? 7 : 3;
            Bitmap bee = frames[heading - 1];
            if (bee == null) continue;
            float extent = (float) (128 * .435456 * (sin >= 0 ? 1.2 : 1)
                    * (1 + Math.sin(time * 2 * Math.PI * 2.7 + i) * .038)
                    * ForestDragMotion.backOut((float) entrance, 1.70158f)) * scale;
            float wing = (int) (time * 30) % 2 == 0 ? .94f : 1.04f;
            int alpha = brush.getAlpha();
            brush.setAlpha(Math.round(alpha * (float) entrance));
            target.set(x - extent / 2, y - extent * wing / 2, x + extent / 2, y + extent * wing / 2);
            canvas.drawBitmap(bee, null, target, brush);
            brush.setAlpha(alpha);
        }
    }

    private static final double[] HONEY_TURN = {.18, .43, .71};
    private static final double[] HONEY_RADIUS_X = {59.52, 64.64, 69.12};
    private static final double[] HONEY_RADIUS_Y = {59.52, 65.92, 52.48};

    private static final int[] FUSE = {0xE85C3A, 0xEB7A5A, 0xF09880, 0xF5B6A6, 0xFFD966, 0xFFE699};
    private final Paint effects = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] mushroomSmoke = mushroomSmokePaths();

    private static Path[] mushroomSmokePaths() {
        Path[] puffs = new Path[3];
        for (int i = 0; i < puffs.length; i++) {
            float radius = 3.4f + i * .75f;
            Path puff = new Path();
            puff.addCircle(-radius * .7f, 0, radius * .72f, Path.Direction.CW);
            puff.addCircle(0, -radius * .28f, radius, Path.Direction.CW);
            puff.addCircle(radius * .78f, radius * .04f, radius * .66f, Path.Direction.CW);
            puffs[i] = puff;
        }
        return puffs;
    }

    private void drawMushroomSmoke(Canvas canvas, int opacity, float scale, double time) {
        for (int i = 0; i < mushroomSmoke.length; i++) {
            double age = time - i * .24;
            if (age < 0) continue;
            double local = age % 1.36;
            if (local >= .70) continue;
            float y = 11 + i * 1.5f, x = (i - 1) * 8;
            float drift = (i - 1) * 4 + (i == 1 ? 2 : 0);
            float alpha, sx, sy;
            if (local < .22) {
                float fraction = (float) (1 - Math.pow(1 - local / .22, 2));
                x += drift * fraction;
                y -= 5 * fraction;
                alpha = .3f * fraction;
                sx = .35f + .47f * fraction;
                sy = .35f + .31f * fraction;
            } else {
                float fraction = sine((local - .22) / .48 * Math.PI / 2);
                x += drift * (1 + .5f * fraction);
                y -= 5 + 6 * fraction;
                alpha = .3f * (1 - fraction);
                sx = .82f + .34f * fraction;
                sy = .66f + .24f * fraction;
            }
            int saved = canvas.save();
            canvas.translate(x * scale, y * scale);
            canvas.scale(sx * scale, sy * scale);
            effects.setColor(MUSHROOM_SMOKE_COLORS[i]);
            effects.setAlpha(Math.round(opacity * alpha));
            canvas.drawPath(mushroomSmoke[i], effects);
            canvas.restoreToCount(saved);
        }
    }
    private final java.util.Random fuseRandom = new java.util.Random();

    private void drawFuse(Canvas canvas, Paint brush, float scale, double time) {
        long emission = (long) (time / .2);
        for (long birth = Math.max(0, emission - 2); birth <= emission; birth++) {
            double age = time - birth * .2;
            fuseRandom.setSeed(birth);
            for (int i = 0; i < 3; i++) {
                int color = FUSE[fuseRandom.nextInt(FUSE.length)];
                float width = (12 + fuseRandom.nextFloat() * 12) * .55f * scale;
                float height = (16 + fuseRandom.nextFloat() * 16) * .55f * scale;
                double direction = fuseRandom.nextDouble() * 2 * Math.PI;
                float distance = 96 * (.1f + fuseRandom.nextFloat() * .6f) * .2f;
                float rotation = -fuseRandom.nextFloat() * 360;
                double endAngle = direction + fuseRandom.nextFloat() - .5;
                float endDistance = distance * (1.5f + fuseRandom.nextFloat() * .5f);
                float turn = -(fuseRandom.nextFloat() - .5f) * 360;
                double life = .3 + fuseRandom.nextFloat() * .3;
                if (age >= life) continue;
                float t = ForestDragMotion.unit((float) (age / life));
                float ease = 1 - (1 - t) * (1 - t);
                float x = (38.4f + ForestDragMotion.mix((float) Math.cos(direction) * distance,
                        (float) Math.cos(endAngle) * endDistance, ease)) * scale;
                float y = (-48 - ForestDragMotion.mix(sine(direction) * distance, sine(endAngle) * endDistance, ease)) * scale;
                effects.setColor(0xff000000 | color);
                effects.setAlpha(Math.round(brush.getAlpha() * (1 - ease)));
                int saved = canvas.save();
                canvas.rotate(rotation + turn * ease, x, y);
                canvas.drawRect(x - width / 2, y - height / 2, x + width / 2, y + height / 2, effects);
                canvas.restoreToCount(saved);
            }
        }
    }

    private void setTarget(float width, float height, float anchorX, float anchorY) {
        target.set(-width * anchorX, -height * anchorY, width * (1 - anchorX), height * (1 - anchorY));
    }

    private static float sine(double phase) {
        return (float) Math.sin(phase);
    }

    private Pose collectionPose(String id, Art art, double seconds, boolean animate) {
        if (!animate || ((id.equals("cubero") || id.equals("fish")) && art.atlas() == null)) return Pose.REST;
        return switch (id) {
            case "kite" -> Pose.REST;
            case "bee" -> pose(id, seconds * .4356);
            case "fish" -> pose(id, seconds * 1.625);
            case "laser-gun" -> collectionLaserPose(seconds);
            case "wild-tnt", "wild-magnet" -> collectionSpring(seconds % 2.52, 1, -1,
                    -4 * sine(seconds * Math.PI * 2 / 3));
            case "honey", "spaceship" -> {
                Pose body = pose(id, seconds);
                Pose spring = collectionSpring(seconds % 2.32, .5f, -.5f, 0);
                yield new Pose(body.x(), body.y(), body.rotation() + spring.rotation(),
                        body.scaleX() * spring.scaleX(), body.scaleY() * spring.scaleY());
            }
            case "bottle" -> {
                Pose rock = bottleRock(seconds, true);
                yield new Pose(rock.x(), rock.y() - 4 * sine(seconds * Math.PI * 2 / 3),
                        rock.rotation(), 1, 1);
            }
            case "bloob-ball" -> {
                var gas = BoardGasIdleMotion.sample(seconds, false);
                yield new Pose(gas.x(), gas.y(), gas.rotation(), gas.scaleX(), gas.scaleY());
            }
            default -> pose(id, seconds);
        };
    }

    private static final float[] SPRING_SCALE_X = {1, .97f, 1.085f, .99f, 1};
    private static final float[] SPRING_SCALE_Y = {1, 1.035f, .975f, 1.02f, 1};
    private static final float[] SPRING_STRETCH_X = {1, 1.035f, .975f, 1.02f, 1};
    private static final float[] SPRING_STRETCH_Y = {1, .97f, 1.085f, .99f, 1};
    private static final float[] SPRING_ROTATION = {0, 1.35f, -.432f, 0, 0};
    private static final double[] SPRING_TIMES = {0, .09, .23, .35, .52};

    private static Pose collectionSpring(double elapsed, float strength, float tiltStrength, float y) {
        return collectionSpring(elapsed, strength, tiltStrength, y, true);
    }

    private static Pose collectionSpring(double elapsed, float strength, float tiltStrength, float y, boolean squash) {
        if (elapsed >= SPRING_TIMES[4]) return new Pose(0, y, 0, 1, 1);
        int leg = frameIndex(elapsed, SPRING_TIMES);
        double p = (elapsed - SPRING_TIMES[leg]) / (SPRING_TIMES[leg + 1] - SPRING_TIMES[leg]);
        double remaining = p - 1;
        double rebound = leg == 1 ? 1.65 : 1.9;
        float eased = (float) (leg % 2 == 0 ? 1 - remaining * remaining
                : 1 + (rebound + 1) * remaining * remaining * remaining + rebound * remaining * remaining);
        float[] x = squash ? SPRING_SCALE_X : SPRING_STRETCH_X;
        float[] scaleY = squash ? SPRING_SCALE_Y : SPRING_STRETCH_Y;
        return new Pose(0, y, ForestDragMotion.mix(SPRING_ROTATION[leg], SPRING_ROTATION[leg + 1], eased) * tiltStrength,
                1 + (ForestDragMotion.mix(x[leg], x[leg + 1], eased) - 1) * strength,
                1 + (ForestDragMotion.mix(scaleY[leg], scaleY[leg + 1], eased) - 1) * strength);
    }

    private record LaserIdleCycle(double start, double end, boolean squash, float tiltStrength) {}

    private static LaserIdleCycle[] prepareCollectionLaserRoute() {
        var random = new Random();
        var route = new LaserIdleCycle[24];
        double start = 0;
        for (int i = 0; i < route.length; i++) {
            boolean squash = random.nextBoolean();
            float direction = random.nextBoolean() ? 1 : -1;
            float tiltStrength = .6f * direction * (.82f + random.nextFloat() * .36f);
            double end = start + 2 + random.nextDouble() * 2;
            route[i] = new LaserIdleCycle(start, end, squash, tiltStrength);
            start = end;
        }
        return route;
    }

    private Pose collectionLaserPose(double seconds) {
        if (seconds < 4 || collectionLaserRoute == null) return Pose.REST;
        double time = (seconds - 4) % collectionLaserRoute[collectionLaserRoute.length - 1].end();
        for (LaserIdleCycle cycle : collectionLaserRoute) {
            if (time < cycle.end()) {
                return collectionSpring(time - cycle.start(), 1, cycle.tiltStrength(), 0, cycle.squash());
            }
        }
        return Pose.REST;
    }

    private record BloobSegment(double from, double to, double end) {}
    private BloobSegment[] collectionBloobRoute;

    private double collectionBloobSourceTime(double clock, double cycle) {
        if (collectionBloobRoute == null) {
            var random = new Random();
            collectionBloobRoute = new BloobSegment[16];
            double from = 0;
            double end = 0;
            for (int i = 0; i < collectionBloobRoute.length; i++) {
                double fraction = switch (i % 4) {
                    case 0 -> 1;
                    case 1 -> random.nextDouble() * .35;
                    case 2 -> .65 + random.nextDouble() * .35;
                    default -> 0;
                };
                double to = fraction * cycle;
                end += Math.abs(to - from);
                collectionBloobRoute[i] = new BloobSegment(from, to, end);
                from = to;
            }
        }
        double local = clock % collectionBloobRoute[collectionBloobRoute.length - 1].end();
        double begin = 0;
        for (BloobSegment segment : collectionBloobRoute) {
            if (local < segment.end()) {
                double sourceTime = segment.from() + Math.copySign(local - begin, segment.to() - segment.from());
                return Math.max(0, Math.min(Math.nextDown(cycle), sourceTime));
            }
            begin = segment.end();
        }
        return 0;
    }

    private int collectionAtlasFrame(String id, Sheet sheet, double seconds) {
        return switch (id) {
            case "bloob" -> {
                double boosted = Math.max(0, seconds - 2);
                double phase = boosted % 2;
                double clock = Math.min(seconds, 2) + Math.floor(boosted / 2) * 2.7
                        + Math.min(phase, 1) * 1.7 + Math.max(0, phase - 1);
                yield frameIndex(collectionBloobSourceTime(clock, sheet.cycle()) / sheet.cycle(), BLOOB_FRAME_STARTS);
            }
            case "bloob-ball" -> frameIndex(seconds % sheet.cycle() / sheet.cycle(), ORB_FRAME_STARTS);
            case "cubero" -> CUBERO_FRAME_ORDER[frameIndex(seconds % sheet.cycle() / sheet.cycle(), CUBERO_FRAME_STARTS)];
            case "fish" -> sheet.frame(seconds * 1.625);
            default -> sheet.frame(seconds);
        };
    }

    private static Pose pose(String id, double time) {
        double pi = Math.PI;
        return switch (id) {
            case "bee" -> {
                float scale = 1 + sine(time * pi * 2.6 + pi * .6) * .018f;
                double angle = .025 * Math.sin(time * pi * 1.9 + pi * .2);
                float x = 2.8f * sine(time * pi * 1.7) - 64 * sine(angle);
                float y = 5 * sine(time * pi * 2.3 + pi * .35) + (float) (64 * (Math.cos(angle) - 1));
                yield new Pose(x, y, (float) Math.toDegrees(angle), scale, scale);
            }
            case "kite" -> {
                double phase = time * pi * 2 / 2.2;
                yield new Pose(sine(phase * .73) * 5, -sine(phase) * 12, -sine(phase * .8) * 15, 1, 1);
            }
            case "laser-gun" -> {
                double phase = time * pi * 2 / 2.4;
                float admission = (float) Math.min(1, time / .3);
                yield new Pose(sine(phase * .7) * 2.1f * admission,
                        -(sine(phase) + .22f * sine(phase * 2)) * 4.2f * admission,
                        -(float) (.5 - .5 * Math.cos(phase * .8)) * 27 * admission, 1, 1);
            }
            case "bottle" -> bottleRock(time, true);
            case "baloon" -> {
                double idle = time * 1.3 * 1.4 * 1.2;
                Pose rock = bottleRock(idle, false);
                float lift = sine(idle * pi * 2 / 3), stretch = 1 + lift * .03042f;
                yield new Pose(0, -7 + rock.y() - lift * 4, rock.rotation(), 1 / stretch, stretch);
            }
            case "flower" -> BoardWildMotion.flower(time);
            case "fish" -> BoardWildMotion.fish(time);
            case "cubero" -> BoardWildMotion.cubero(time);
            case "spaceship" -> rocking(time, 1.1, 4.52, -5, -3, 5, 3, 15, false);
            default -> Pose.REST;
        };
    }

    private static Pose bottleRock(double seconds, boolean pivot) {
        return rocking(seconds, 1.8, 7.32, 0, -3, 0, 2, 4.8f, pivot);
    }

    private static Pose rocking(double seconds, double leg, double duration,
                                float leftX, float leftY, float rightX, float rightY, float angle, boolean pivot) {
        double time = seconds % duration;
        if (time >= leg * 4) return Pose.REST;

        int index = time < leg ? 0 : time < leg * 3 ? 1 : 2;
        double start = index == 0 ? 0 : index == 1 ? leg : leg * 3;
        float t = (float) (.5 - .5 * Math.cos(Math.PI * (time - start) / (index == 1 ? leg * 2 : leg)));
        float rotation = ForestDragMotion.mix(index == 0 ? 0 : index == 1 ? -angle : angle,
                index == 0 ? -angle : index == 1 ? angle : 0, t);
        float x = ForestDragMotion.mix(index == 0 ? 0 : index == 1 ? leftX : rightX,
                index == 0 ? leftX : index == 1 ? rightX : 0, t);
        float y = ForestDragMotion.mix(index == 0 ? 0 : index == 1 ? leftY : rightY,
                index == 0 ? leftY : index == 1 ? rightY : 0, t);
        if (pivot) {
            // Rotation remains grounded at the bottom of the settled Bottle.
            x += (float) Math.sin(Math.toRadians(rotation)) * 61.44f;
            y += 61.44f * (1 - (float) Math.cos(Math.toRadians(rotation)));
        }
        return new Pose(x, y, rotation, 1, 1);
    }

    private Ticket pendingDirectFinale;

    void prepareDirectFinale(BoardWildFinale finale, Runnable ready) {
        cancelDirectFinale();
        if (closed) return;
        Ticket ticket = new Ticket();
        pendingDirectFinale = ticket;
        Map<String, Bitmap> selectedAtlases = new HashMap<>();
        retainFinaleAtlas(selectedAtlases, "fish", BoardFishFinale.SHEET, finale);
        retainFinaleAtlas(selectedAtlases, "kite", BoardKiteFinale.HERO, finale);
        retainFinaleAtlas(selectedAtlases, "bloob", BoardBloobFinale.SHEET, finale);
        decoder.execute(() -> {
            Map<String, Bitmap> prepared = new HashMap<>();
            for (String path : finale.assets()) {
                if (ticket.cancelled || Thread.currentThread().isInterrupted()) return;
                Bitmap image = selectedAtlases.get(path);
                if (image == null) image = path.endsWith(".svg") ? BoardEmbeddedArtwork.load(assets, path) : decode(path);
                if (image != null) {
                    image.prepareToDraw();
                    prepared.put(path, image);
                }
            }
            BoardFishBubbles fishBubbles = finale.usesFishBubbles() && !ticket.cancelled
                    ? BoardFishBubbles.load(assets) : null;
            BoardBloobReverse bloobReverse = finale.usesBloobReverse() && !ticket.cancelled
                    ? BoardBloobReverse.load(assets) : null;
            BoardWildFinale.Halo[] halos = finale.prepareCaptionHalos(
                    () -> ticket.cancelled || Thread.currentThread().isInterrupted());
            if (halos == null) return;
            main.post(() -> {
                if (pendingDirectFinale != ticket || ticket.cancelled) return;
                pendingDirectFinale = null;
                finale.install(prepared, halos, fishBubbles, bloobReverse);
                ready.run();
            });
        });
    }

    private void retainFinaleAtlas(Map<String, Bitmap> selected, String identity, String path, BoardWildFinale finale) {
        Art loaded = artwork.get(identity);
        if (loaded != null && loaded.atlas() != null && finale.assets().contains(path)) {
            selected.put(path, loaded.atlas());
        }
    }

    void cancelDirectFinale() {
        if (pendingDirectFinale != null) pendingDirectFinale.cancelled = true;
        pendingDirectFinale = null;
    }

    void close() {
        closed = true;
        boardFizz.clear();
        laserArt = null;
        magnetShimmer = null;
        cancelDirectFinale();
        for (Ticket ticket : pending.values()) ticket.cancelled = true;
        pending.clear();
        artwork.clear();
        decoder.shutdownNow();
    }
}
