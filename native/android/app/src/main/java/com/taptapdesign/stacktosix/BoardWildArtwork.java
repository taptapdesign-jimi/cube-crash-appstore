package com.taptapdesign.stacktosix;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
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
    private static final int[] CUBERO_FRAME_ORDER = {0, 1, 2, 3, 4, 3, 2, 1, 5, 6, 0};

    private static int frameIndex(double time, double[] starts) {
        int i = 0;
        while (i + 1 < starts.length && starts[i + 1] <= time) i++;
        return i;
    }

    private record Art(Bitmap fallback, Bitmap atlas, Bitmap[] frames) {}
    record Pose(float x, float y, float rotation, float scaleX, float scaleY) {
        private static final Pose REST = new Pose(0, 0, 0, 1, 1);
    }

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
    private BoardLaserRelay.Art laserArt;
    private BoardMagnetShimmer magnetShimmer;

    BoardWildArtwork(AssetManager assets, Runnable repaint) {
        this.assets = assets;
        this.repaint = repaint;
    }

    void retain(Set<String> live) {
        if (closed) return;
        if (!live.contains("laser-gun")) laserArt = null;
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
        main.post(() -> {
            if (pending.get(id) != ticket) return;
            if (preparedLaser != null && preparedLaser.ready()) laserArt = preparedLaser;
            if (preparedMagnet != null) magnetShimmer = preparedMagnet;
            artwork.put(id, new Art(fallback, null, null));
            if (!SHEETS.containsKey(id) && !id.equals("bee") && !id.equals("spaceship") && !id.equals("flower") && !id.equals("honey") && !id.equals("kanta")) {
                pending.remove(id);
            } else {
                decoder.execute(() -> prepareMotion(id, ticket, fallback));
            }
            repaint.run();
        });
    }

    BoardLaserRelay.Art laserArt() { return laserArt; }

    private void prepareMotion(String id, Ticket ticket, Bitmap fallback) {
        if (ticket.cancelled) return;
        Sheet sheet = SHEETS.get(id);
        Bitmap atlas = sheet == null ? null : sheet.path().endsWith(".svg")
                ? BoardEmbeddedArtwork.load(assets, sheet.path()) : decode(sheet.path());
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
        Bitmap[] completedFrames = frames;
        main.post(() -> {
            if (pending.get(id) != ticket) return;
            pending.remove(id);
            artwork.put(id, new Art(fallback, atlas, completedFrames));
            repaint.run();
        });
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
        float boardScale = board ? switch (id) {
            case "beach-ball" -> .90f;
            case "honey", "coconut", "cubero" -> .95f;
            case "fish", "bee" -> 1.10f;
            default -> 1;
        } : 1;
        boolean boardCoconut = board && id.equals("coconut");
        float scale = side / 128 * boardScale;
        boolean embeddedPoseReady = !(id.equals("cubero") || id.equals("fish")) || art.atlas() != null;
        Pose pose = animate && embeddedPoseReady
                && (!moving || id.equals("cubero") || id.equals("fish") || id.equals("spaceship"))
                ? pose(id, seconds) : Pose.REST;
        if (animate && id.equals("bloob-ball") && art.atlas() != null) {
            var gas = BoardGasIdleMotion.sample(seconds, board && (!moving || delivery));
            pose = new Pose(gas.x(), gas.y(), gas.rotation(), gas.scaleX(), gas.scaleY());
        }
        canvas.translate(pose.x() * scale, (pose.y() + (board && id.equals("baloon") ? 4 : 0)) * scale);
        canvas.rotate(pose.rotation());
        canvas.scale(pose.scaleX() * (faceLeft && !id.equals("kanta") ? -1 : 1), pose.scaleY());
        if (board && animate && !moving && id.equals("mushroom")) {
            drawMushroomSmoke(canvas, brush.getAlpha(), scale, seconds);
        }
        Sheet sheet = SHEETS.get(id);
        if (art.atlas() != null && (boardCoconut || animate && (delivery || !moving || sheet.drag()))) {
            double phase = seconds % sheet.cycle() / sheet.cycle();
            int frame = switch (id) {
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
                Bitmap sample = art.frames()[(int) (seconds / period) % art.frames().length];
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
        return true;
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
