package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;

/** One finite Canvas layer for the release's core finale families and WeeBee's authored route. */
final class BoardWildFinale {
    private static final String BEE = "assets/shop/bee/";
    private static final String JUICE = "assets/shop/juice/";
    private static final String TNT = "assets/shop/explosion pack/animation/";
    private static final String GAS = "assets/shop/bloog ball/gas animation/";
    private static final String BUSH = "assets/shop/bush/";
    private static final String MUSHROOM = "assets/shop/mushroom/mushroom";
    private static final String[] JUICE_PROPS = {JUICE + "casa.png", JUICE + "poklopac.png", JUICE + "slamka.png"};
    private static final String[] JUICE_PROP_CUES = {"juice-cup", "juice-lid", "juice-straw"};
    private static final int[][] LETTER_SIZES = {{92, 98, 104}, {66, 72, 80}, {30, 36, 44, 50}, {66, 72, 80},
            {92, 98, 104}, {30, 36, 44, 50}, {66, 72, 80}, {30, 36, 44, 50}, {92, 98, 104}};
    // NativeSplashGlyphField composites from the broad halo to the bright edge.
    private static final float[] GLOW_RADII = {48, 30, 14, 6};
    private static final int[] GLOW_ALPHA = {158, 209, 242, 250};
    private static final int[] CYAN_GLOW = {0xff06f4ff, 0xff58eefa, 0xff99fcff, 0xfff0ffff};
    private static final PorterDuffXfermode SCREEN = new PorterDuffXfermode(PorterDuff.Mode.SCREEN);

    private enum Lane { STAR, JUICE, MAGNET, TNT, WEEBEE, FLOWER, HONEY, MUSHROOM, CUBERO, FISH, BOTTLE, COCONUT, BARREL, GAS, BEACH_BALL, SPACESHIP, ROBO, KANTA, KITE, BALOON, BLOOB, LASER, LASER_ZERO }
    private record Letter(String text, float x, float size, int glow, float bounce, float exitAngle) {}
    record Halo(Bitmap bitmap, float left, float top) {}
    private record Smoke(double scale, double rotation, double bounce, double drop,
                         double travel, double phase, double opacityFloor, double opacityPeriod) {}
    private record Die(int value, double size, double x, double y, double angle, double distance, double curve,
                       double rotation, double turn, double startScale, double peak, double endScale,
                       double delay, double duration) {}

    private final Lane lane;
    private final List<String> assets;
    private final double width, height, density;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final Rect source = new Rect();
    private final Random random;
    private final Letter[] letters;
    private Halo[] captionHalos;
    private final double totalTextWidth, titleTilt;
    private final Bitmap wood;
    private final Map<String, Bitmap> images = new HashMap<>();
    private BoardCoreFinaleMotion.Star[] stars;
    private BoardCoreFinaleMotion.Bolt[] bolts;
    private BoardCoreFinaleMotion.JuiceProp[] props;
    private BoardJuiceTextBubble[] textBubbles;
    private BoardJuiceBubbleField juice;
    private double juicePropsEnd;
    private BoardBeeFinale bee;
    private BoardFlowerFinale flower;
    private BoardHoneyFinale honey;
    private BoardMushroomFinale mushroom;
    private BoardCuberoFinale cubero;
    private BoardFishFinale fish;
    private BoardFishBubbles fishBubbles;
    private BoardBottleFinale bottle;
    private Map<String, ForestDragMotion.Blast> bottleReaction = Map.of();
    private float bottleReturnAt = Float.POSITIVE_INFINITY;
    private BoardCoconutFinale coconut;
    private AndroidGameAudio coconutAudio;
    private BoardBeachBallFinale beachBall;
    private BoardSpaceshipFinale spaceship;
    private BoardRoboFinale robo;
    private BoardKantaFinale kanta;
    private AndroidGameAudio.KantaFade kantaFade;
    private BoardKiteFinale kite;
    private BoardBalloonFinale balloon;
    private BoardBloobFinale bloob;
    private Map<String, BloobReaction> bloobReactions = Map.of();
    private double laserOriginX, laserOriginY, laserScale;
    private static final double LASER_FAKEOUT_START = .0182;
    private Smoke[] smoke;
    private List<TntLayer> tntLayers = List.of();
    private record TntLayer(double depth, int cloud, Die die, int atlasIndex, int woodSource) {}
    private record TntPose(double x, double y, double size, double angle, double alpha) {}
    private int juiceAudioFrames = 1;
    private boolean juiceIntroPlayed, visualComplete;
    private int lastBeeDirection = 1, proposedBeeDirection = 1;
    private double proposedBeeAt;
    private final boolean[] ambientLeft = new boolean[6], priorAmbientLeft = new boolean[6], ambientCandidate = new boolean[6];
    private final double[] candidateAmbientAt = new double[6], ambientChangedAt = new double[6];
    private final int duration;
    private final boolean tabletBlossom, tabletRobo, tabletBarrel, tabletTnt;
    private static final double BARREL_SMOKE_BASELINE = 1.694 * 1.15 * 1.30 * 1.20 * .85;

    static BoardWildFinale make(String archetype, String variant, float widthPx, float heightPx, float density,
                                float x, float y, float boardDieSidePx, long seed, Typeface font, Bitmap wood) {
        Lane lane = switch (variant) {
            case "bee" -> Lane.WEEBEE;
            case "flower" -> Lane.FLOWER;
            case "honey" -> Lane.HONEY;
            case "mushroom" -> Lane.MUSHROOM;
            case "cubero" -> Lane.CUBERO;
            case "fish" -> Lane.FISH;
            case "bottle" -> Lane.BOTTLE;
            case "coconut" -> Lane.COCONUT;
            case "barell" -> Lane.BARREL;
            case "bloob-ball" -> Lane.GAS;
            case "beach-ball" -> Lane.BEACH_BALL;
            case "spaceship" -> Lane.SPACESHIP;
            case "robo-cube" -> Lane.ROBO;
            case "kanta" -> Lane.KANTA;
            case "kite" -> Lane.KITE;
            case "baloon" -> Lane.BALOON;
            case "bloob" -> Lane.BLOOB;
            case "laser-gun" -> Lane.LASER;
            case "laser-gun-zero" -> Lane.LASER_ZERO;
            case "" -> switch (archetype) {
                case "wild" -> Lane.STAR;
                case "wild-juice" -> Lane.JUICE;
                case "wild-magnet" -> Lane.MAGNET;
                case "wild-tnt" -> Lane.TNT;
                default -> null;
            };
            default -> null;
        };
        float width = widthPx / density, height = heightPx / density;
        boolean tablet = width >= 600 && height >= 850 && height > width;
        if (tablet && (lane == Lane.HONEY || lane == Lane.JUICE || lane == Lane.ROBO
                || lane == Lane.MUSHROOM || lane == Lane.BALOON || lane == Lane.BEACH_BALL || lane == Lane.BARREL)) {
            density *= width / 390;
        }
        return lane == null ? null : new BoardWildFinale(lane, widthPx / density, heightPx / density,
                density, x / density, y / density, boardDieSidePx / density, seed, font, wood, tablet);
    }

    private BoardWildFinale(Lane lane, double width, double height, double density, double x, double y,
                            float boardDieSide, long seed, Typeface font, Bitmap wood, boolean tablet) {
        this.lane = lane;
        this.width = width;
        this.height = height;
        this.density = density;
        this.wood = wood;
        tabletBlossom = lane == Lane.FLOWER && width >= 600 && height >= 850 && height > width;
        tabletRobo = lane == Lane.ROBO && tablet;
        tabletBarrel = lane == Lane.BARREL && tablet;
        tabletTnt = lane == Lane.TNT && tablet;
        random = new Random(seed);
        // Honey captures its flight cohort before drawing caption entropy.
        if (lane == Lane.HONEY) honey = new BoardHoneyFinale(width, height, random);
        if (lane == Lane.CUBERO) cubero = new BoardCuberoFinale(width, height, random);
        assets = assetPaths(lane);
        text.setTypeface(font);
        text.setTextAlign(Paint.Align.CENTER);
        String caption = switch (lane) {
            case WEEBEE -> "WEEEE!";
            case STAR -> "SPARKLE";
            case JUICE -> "BUBBLY";
            case MAGNET -> "SWOOP";
            case TNT -> "BOOM";
            case FLOWER -> "BLOSSOM";
            case HONEY -> "BUZZING!";
            case MUSHROOM -> "SHROOMY";
            case CUBERO -> "Hiyaa!";
            case FISH -> "FISHY";
            case BOTTLE -> "S.O.S.";
            case COCONUT -> "COCO LOCO";
            case BARREL -> "POOOF";
            case GAS -> "GASSS!";
            case BEACH_BALL -> "Boooing";
            case SPACESHIP -> "WOOMBUU";
            case ROBO -> "BIBI - RIBI";
            case KANTA -> "CLANK!";
            case KITE -> "FLY AWAY";
            case BALOON -> "BALOONEY";
            case BLOOB -> "BLOOB";
            case LASER -> "ZAP - ZAP";
            case LASER_ZERO -> "ZAPED OUT";
        };
        letters = new Letter[caption.length()];
        titleTilt = centered() * 30;
        int offset = random.nextInt(LETTER_SIZES.length);
        float spacing = 0;
        for (int i = 0; i < letters.length; i++) {
            int[] sizes = LETTER_SIZES[(i + offset) % LETTER_SIZES.length];
            String letter = caption.substring(i, i + 1);
            int minimum = i == 0 || lane == Lane.COCONUT && i == 5 ? 75 : 28;
            if ((lane == Lane.FLOWER || lane == Lane.KITE) && !letter.equals(" ")) {
                minimum = Math.max(minimum, tabletBlossom ? 96 : 72);
            }
            float size = (float) Math.max(minimum, sizes[random.nextInt(sizes.length)] + centered() * 10);
            boolean roboDivider = lane == Lane.ROBO && letter.equals("-");
            if (i > 0) spacing += roboDivider ? 3 : tabletBlossom ? -8.4f : -4.2f;
            text.setTextSize(size);
            float advance = text.measureText(letter);
            letters[i] = new Letter(letter, spacing + advance / 2, size, glow(i),
                    (float) (1.02 + random.nextDouble() * .06), (float) (12 + random.nextDouble() * 8));
            spacing += advance + (roboDivider ? 7 : 0);
        }
        totalTextWidth = spacing;
        double seconds;
        switch (lane) {
            case WEEBEE -> {
                bee = new BoardBeeFinale(width, height, x, y, random.nextDouble() * Math.PI * 2);
                for (int i = 0; i < ambientChangedAt.length; i++) ambientChangedAt[i] = -1;
                seconds = 4.05;
            }
            case STAR -> {
                stars = BoardCoreFinaleMotion.stars(width, height, random);
                seconds = Math.max(2.15, captionDuration());
                for (var star : stars) seconds = Math.max(seconds, star.end() + .5);
            }
            case JUICE -> {
                textBubbles = new BoardJuiceTextBubble[14];
                for (int i = 0; i < textBubbles.length; i++) {
                    textBubbles[i] = new BoardJuiceTextBubble(i, width, height, random);
                }
                props = BoardCoreFinaleMotion.juiceProps(width, height, random);
                for (var prop : props) juicePropsEnd = Math.max(juicePropsEnd, prop.delay() + prop.duration());
                juice = new BoardJuiceBubbleField(width, height, random);
                seconds = BoardJuiceBubbleField.SAFETY_DURATION;
            }
            case MAGNET -> {
                bolts = BoardCoreFinaleMotion.bolts(width, height, random);
                seconds = captionDuration();
            }
            case TNT, BARREL, GAS -> {
                prepareTnt();
                seconds = 4.2;
            }
            case FLOWER -> {
                flower = new BoardFlowerFinale(random);
                seconds = 4.2;
            }
            case HONEY -> seconds = 3.16;
            case MUSHROOM -> {
                mushroom = new BoardMushroomFinale(width, height, random);
                seconds = 5.4;
            }
            case CUBERO -> seconds = Math.max(captionDuration(), cubero.duration);
            case FISH -> {
                fish = new BoardFishFinale(x, y, width, height);
                seconds = Math.max(BoardFishFinale.DURATION, captionDuration());
            }
            case KITE -> {
                kite = new BoardKiteFinale(width, height, x, y, random);
                seconds = Math.max(4.7, captionDuration()) + .05;
            }
            case BALOON -> {
                balloon = new BoardBalloonFinale(width, height, x, y);
                seconds = 5.4;
            }
            case BLOOB -> {
                bloob = new BoardBloobFinale(width, height, x, y, random);
                seconds = Math.max(bloob.duration, captionDuration());
            }
            case LASER -> seconds = .385 + captionDuration();
            case LASER_ZERO -> {
                laserOriginX = x;
                laserOriginY = y;
                laserScale = 1 - .125 * random.nextInt(3);
                seconds = LASER_FAKEOUT_START + .72;
            }
            case KANTA -> {
                kanta = new BoardKantaFinale(width, height, random);
                seconds = Math.max(2.23, captionDuration());
            }
            case ROBO -> {
                robo = new BoardRoboFinale(width, height, random);
                seconds = BoardRoboFinale.SAFETY_DURATION;
            }
            case SPACESHIP -> {
                spaceship = new BoardSpaceshipFinale(width, height, random);
                seconds = 3.8;
            }
            case BEACH_BALL -> {
                beachBall = new BoardBeachBallFinale(width, height, random);
                seconds = BoardBeachBallFinale.DURATION;
            }
            case COCONUT -> {
                coconut = new BoardCoconutFinale(width, height, boardDieSide, random);
                seconds = Math.max(coconut.duration, captionDuration());
            }
            case BOTTLE -> {
                bottle = new BoardBottleFinale(width, height, random);
                seconds = 5.7;
            }
            default -> throw new IllegalStateException();
        }
        duration = (int) Math.ceil(seconds * 1000);
    }

    private static List<String> assetPaths(Lane lane) {
        List<String> paths = new ArrayList<>();
        switch (lane) {
            case FISH -> paths.addAll(List.of(BoardFishFinale.SHEET, BoardFishFinale.FACE));
            case BOTTLE -> paths.addAll(BoardBottleFinale.ASSETS);
            case STAR -> paths.add("assets/small-star.png");
            case WEEBEE -> {
                for (int i = 1; i <= 4; i++) paths.add(BEE + "bee" + i + "@2x.png");
                for (int i = 1; i <= 6; i++) paths.add(BEE + "leaf" + i + ".png");
                paths.add("assets/shop/honey/bee1.png");
                paths.add("assets/shop/honey/bee3.png");
            }
            case JUICE -> {
                for (int i = 0; i < 8; i++) {
                    paths.add(juiceBubble(i));
                    paths.add(BoardJuiceTextBubble.asset(i));
                }
                paths.addAll(List.of(JUICE_PROPS));
            }
            case MAGNET -> {
                for (int i = 1; i <= 8; i++) paths.add("assets/animations/bolt" + i + ".png");
            }
            case TNT, BARREL, GAS -> {
                for (int i = 1; i <= 12; i++) paths.add(smokeAsset(lane, i));
                if (lane != Lane.TNT) {
                    for (int i = 1; i <= 6; i++) paths.add(barrelWood(i));
                }
            }
            case COCONUT -> paths.addAll(BoardCoconutFinale.ASSETS);
            case BEACH_BALL -> paths.addAll(BoardBeachBallFinale.ASSETS);
            case SPACESHIP -> paths.addAll(BoardSpaceshipFinale.ASSETS);
            case ROBO -> paths.addAll(BoardRoboFinale.ASSETS);
            case KANTA -> paths.addAll(BoardKantaFinale.ASSETS);
            case KITE -> paths.addAll(BoardKiteFinale.ASSETS);
            case BALOON -> paths.addAll(BoardBalloonFinale.ASSETS);
            case BLOOB -> paths.addAll(BoardBloobFinale.ASSETS);
            case LASER -> { }
            case LASER_ZERO -> {
                for (int i = 1; i <= 3; i++) paths.add(laserGunFrame(i));
            }
            case FLOWER -> {
                for (int i = 1; i <= 9; i++) paths.add(BUSH + "bush" + i + "@2x.png");
                for (int i = 1; i <= 6; i++) paths.add(BUSH + "flowr" + i + "@2x.png");
            }
            case HONEY -> {
                for (int i = 1; i <= 7; i++) paths.add("assets/shop/honey/bee" + i + "@2x.png");
            }
            case MUSHROOM -> {
                for (int i = 0; i < 6; i++) paths.add(mushroomAsset(i));
            }
            case CUBERO -> {
                for (int i = 1; i <= 7; i++) paths.add("assets/shop/cubero/krpa" + i + ".png");
            }
        }
        return paths;
    }

    int duration() { return duration; }
    boolean finishesFromPaint() { return juice != null || beachBall != null || robo != null || mushroom != null; }
    boolean visualComplete() { return visualComplete; }
    boolean usesFishBubbles() { return lane == Lane.FISH; }
    boolean usesBloobReverse() { return lane == Lane.BLOOB; }
    boolean usesBloobBoardReaction() { return lane == Lane.BLOOB || lane == Lane.GAS; }

    record BloobReaction(ForestDragMotion.Blast wave, double phase) {
        void sample(double time, double start, double release, float vibrationSize, float[] offset) {
            double age = time - start;
            double returnDuration = wave.back() / 1000.0;
            if (age <= 0 || time >= release + returnDuration) {
                offset[0] = offset[1] = 0;
                return;
            }
            double outwardAge = time >= release ? release - start - .000001 : age;
            float outward = ForestDragMotion.backOut((float) (outwardAge * 1000 - wave.wave()) / wave.out(), 2.9f);
            double x = Math.sin(2 * Math.PI * (25 * outwardAge + 15 * outwardAge * outwardAge) + phase);
            double y = Math.sin(2 * Math.PI * (31 * outwardAge + 17 * outwardAge * outwardAge) + phase);
            double strength = vibrationSize * Math.min(1, outwardAge / .08) / Math.max(1, Math.hypot(x, y));
            double follow = time < release ? 1 : 1 - ForestDragMotion.SixMultiplier.elasticOut(
                    (float) ((time - release) / returnDuration), wave.elastic());
            offset[0] = (float) ((wave.dx() * outward + x * strength) * follow);
            offset[1] = (float) ((wave.dy() * outward - y * strength) * follow);
        }
    }

    void bindBloobBoardReaction(Map<String, BloobReaction> targets) {
        bloobReactions = Map.copyOf(targets);
    }

    void sampleBloobBoardReaction(String tileID, double time, float[] offset) {
        BloobReaction reaction = bloobReactions.get(tileID);
        if (reaction == null) {
            offset[0] = offset[1] = 0;
        } else if (lane == Lane.GAS) {
            reaction.sample(time, .07, 1.45, 0, offset);
        } else {
            reaction.sample(time, BoardBloobFinale.REACTION_START, BoardBloobFinale.BURST,
                    (float) (4 * density), offset);
        }
    }
    void setPreviousRoboExitFrame(int frame) {
        if (robo != null) robo.setPreviousExitFrame(frame);
    }

    int currentRoboExitFrame() {
        return robo == null ? 0 : robo.currentExitFrame();
    }

    boolean isBottle() { return lane == Lane.BOTTLE; }

    void bindBottleReaction(Map<String, ForestDragMotion.Blast> targets, boolean pullConverged) {
        bottleReaction = Map.copyOf(targets);
        if (pullConverged) bottlePullConverged(0);
    }

    void bottlePullConverged(double seconds) {
        if (isBottle() && !Float.isFinite(bottleReturnAt)) {
            bottleReturnAt = Math.max(750, (float) seconds * 1000);
        }
    }

    ForestDragMotion.Blast bottleReaction(String id) { return bottleReaction.get(id); }

    float bottleReturnAt() { return bottleReturnAt; }

    void translateFinaleImpact(Canvas canvas, double time) {
        if (spaceship != null) spaceship.translateIntake(canvas, time, density);
        if (coconut != null) coconut.translateImpact(canvas, time, density);
        if (bloob != null) bloob.translateCharge(canvas, time, density);
    }
    boolean usesSharedTntBonus() {
        return lane == Lane.TNT || lane == Lane.BARREL || lane == Lane.FLOWER
                || lane == Lane.COCONUT || lane == Lane.GAS;
    }
    void startKantaContact(android.view.View board, AndroidGameAudio audio) {
        kantaFade = audio.playKantaContact(board);
    }

    void retireAudio() {
        if (kantaFade != null) kantaFade.sample(1);
        if (coconutAudio != null) {
            coconutAudio.stopOwner(coconut);
            coconutAudio = null;
        }
    }
    List<String> assets() { return assets; }
    Halo[] prepareCaptionHalos(BooleanSupplier cancelled) {
        Halo[] halos = new Halo[letters.length];
        // The soft layer needs less resolution than the separately drawn text.
        Paint glyph = new Paint(text);
        Paint blur = new Paint(Paint.ANTI_ALIAS_FLAG);
        BlurMaskFilter[] filters = new BlurMaskFilter[GLOW_RADII.length];
        for (int layer = 0; layer < filters.length; layer++) {
            filters[layer] = new BlurMaskFilter(GLOW_RADII[layer], BlurMaskFilter.Blur.NORMAL);
        }
        Path path = new Path();
        RectF ink = new RectF();
        for (int i = 0; i < letters.length; i++) {
            if (cancelled.getAsBoolean()) return null;
            Letter letter = letters[i];
            if (letter.text().equals(" ")) continue;
            glyph.setTextSize(letter.size());
            path.reset();
            glyph.getTextPath(letter.text(), 0, letter.text().length(), 0, captionBaseline(glyph), path);
            path.computeBounds(ink, true);
            ink.inset(-96, -96);
            int left = (int) Math.floor(ink.left), top = (int) Math.floor(ink.top);
            Bitmap bitmap = Bitmap.createBitmap((int) Math.ceil(ink.right) - left,
                    (int) Math.ceil(ink.bottom) - top, Bitmap.Config.ARGB_8888);
            bitmap.setDensity(Bitmap.DENSITY_NONE);
            Canvas raster = new Canvas(bitmap);
            raster.translate(-left, -top);
            for (int layer = 0; layer < filters.length; layer++) {
                blur.setColor(haloColor(letter, layer));
                blur.setAlpha(GLOW_ALPHA[layer]);
                blur.setMaskFilter(filters[layer]);
                raster.drawPath(path, blur);
            }
            bitmap.prepareToDraw();
            halos[i] = new Halo(bitmap, left, top);
        }
        return halos;
    }

    private int haloColor(Letter letter, int layer) {
        return switch (lane) {
            case BLOOB, GAS -> CYAN_GLOW[layer];
            case KANTA -> layer % 2 == 0 ? 0xffe5b687 : 0xffa78b77;
            case FLOWER -> layer % 2 == 0 ? 0xffff9cab : 0xfffde9b1;
            case COCONUT -> glow(layer);
            default -> letter.glow();
        };
    }

    private static float captionBaseline(Paint glyph) {
        return -.5f * (glyph.ascent() + glyph.descent());
    }

    void install(Map<String, Bitmap> prepared, Halo[] halos, BoardFishBubbles preparedFishBubbles,
                 BoardBloobReverse preparedBloobReverse) {
        fishBubbles = preparedFishBubbles;
        captionHalos = halos;
        images.putAll(prepared);
        if (bloob != null) bloob.install(preparedBloobReverse);
        if (balloon != null) balloon.install(images, random);
    }
    private static String mushroomAsset(int i) {
        return MUSHROOM + (i == 0 ? "" : Integer.toString(i)) + "@2x.png";
    }

    private static String juiceBubble(int i) {
        return JUICE + "bubbles pack/" + (i == 0 ? "bubble1.png" : "bubble " + (i + 1) + ".png");
    }

    private double captionDuration() {
        return .3 + (letters.length - 1) * .05 + .54 + (letters.length - 1) * .06 + .60 + .05;
    }

    private int glow(int i) {
        return switch (lane) {
            case WEEBEE -> i < 3 ? 0xffdb7654 : 0xffffd978;
            case STAR -> 0xffffcb81;
            case JUICE -> i < 3 ? 0xffffb6af : 0xfff9dea1;
            case MAGNET -> 0xffff9472;
            case TNT -> 0xfff18453;
            case BARREL -> 0xfff48d59;
            case GAS -> 0xffab8b77;
            case SPACESHIP -> i < 3 ? 0xff75c4c3 : 0xff58d9ea;
            case ROBO -> i < 6 ? 0xffa3e9ec : 0xff20e7f7;
            case KANTA -> i < 3 ? 0xffe5b687 : 0xffa78b77;
            case KITE -> i < 3 ? 0xff8fd593 : 0xffdfeb89;
            case BALOON -> switch (i / 2) {
                case 0 -> 0xfffcb0d0;
                case 1 -> 0xff8ac3f7;
                case 2 -> 0xffb0e3a6;
                default -> 0xfffcbb87;
            };
            case BLOOB -> 0xffa78b77;
            case LASER -> i < 4 ? 0xfff3a654 : 0xffee9343;
            case LASER_ZERO -> i < 6 ? 0xfff3a654 : 0xffee9343;
            case BEACH_BALL -> switch (i / 2) {
                case 0 -> 0xffdd94eb;
                case 1 -> 0xfffdeb8c;
                case 2 -> 0xff4bc9fc;
                default -> 0xfffd979d;
            };
            case COCONUT -> i % 2 == 0 ? 0xff65771e : 0xff829424;
            case FLOWER -> i % 2 == 0 ? 0xffff9cab : 0xfffde9b1;
            case HONEY -> i < 4 ? 0xffffc14f : 0xffd0784d;
            case MUSHROOM -> 0xfffd7d5f;
            case CUBERO -> 0xfffe9130;
            case FISH -> i < 3 ? 0xfffd7c41 : 0xfffca470;
            case BOTTLE -> 0xffb3d9bf;
        };
    }

    void sampleAudio(android.view.View board, double previous, double time) {
        switch (lane) {
            case BOTTLE -> {
                cue(board, previous, time, 0, "bottle-water-waves");
                cue(board, previous, time, .30, "bottle-bottle1");
                cue(board, previous, time, .94, "bottle-bottle2");
                cue(board, previous, time, 1.26, "bottle-bublesi");
                cue(board, previous, time, 2.06, "bottle-cling");
                cue(board, previous, time, 2.70, "bottle-cling2");
            }
            case JUICE -> {
                cue(board, previous, time, 0, "juice-bubble");
                for (int i = 0; i < props.length; i++) {
                    cue(board, previous, time, props[i].delay(), JUICE_PROP_CUES[i]);
                }
                if (++juiceAudioFrames % 2 == 0 && time >= .8 && !juiceIntroPlayed) {
                    juiceIntroPlayed = true;
                    AndroidGameAudio.cue(board, "juice-introBubble");
                }
            }
            case BALOON -> cue(board, previous, time, 0, "baloonStart");
            case WEEBEE -> cue(board, previous, time, 1.6, "beeFinale");
            case HONEY -> cue(board, previous, time, 0, "honeyPost");
            case FLOWER, COCONUT -> {
                double leaves = lane == Lane.FLOWER ? 1.63 * .9 : 1.77 * .9 + 1;
                double spark = lane == Lane.FLOWER ? 1.63 : 2.77;
                cue(board, previous, time, leaves, "flowerLeaves");
                cue(board, previous, time, spark, "flowerSpark");
                if (coconut != null) {
                    coconutAudio = AndroidGameAudio.from(board);
                    coconut.sampleAudio(board, coconut, previous, time);
                }
            }
            case BARREL -> cue(board, previous, time, .91, "barrelSmoke");
            case GAS -> {
                if (crossed(previous, time, 0)) AndroidWildAudio.gasRise(board);
                if (crossed(previous, time, .91)) AndroidWildAudio.gasBurst(board);
            }
            case SPACESHIP -> {
                cue(board, previous, time, 0, "spaceshipStart");
                cue(board, previous, time, .34, "spaceshipBeam");
                cue(board, previous, time, 2.62, "spaceshipExit");
            }
            case KANTA -> {
                AndroidGameAudio audio = AndroidGameAudio.from(board);
                if (audio != null) {
                    if (crossed(previous, time, 0)) kantaFade = audio.playKantaWalking(board, kantaFade);
                    for (double pickup : kanta.pickupStarts) {
                        if (crossed(previous, time, pickup)) playKantaExit(board, audio);
                    }
                    if (crossed(previous, time, BoardKantaFinale.EXIT_START)) {
                        for (int pile = 0; pile < 3; pile++) playKantaExit(board, audio);
                    }
                }
                double fadeStart = BoardKantaFinale.SCENE_DURATION - .5;
                if (time >= fadeStart && kantaFade != null) kantaFade.sample((time - fadeStart) / .5);
            }
            case BLOOB -> {
                if (crossed(previous, time, .4)) {
                    AndroidGameAudio audio = AndroidGameAudio.from(board);
                    if (audio != null) audio.clip(board, "assets/sound/Board transitions/Area 55/beams.wav", .45f, 0);
                }
            }
            default -> { }
        }
    }

    private static final double[] SPARKLE_HAPTICS = {
            0, .095, .190, .285, .380, .475, .570, 1, 1.110, 1.220, 1.330, 1.440, 1.550
    };
    private static final double[] JUICE_HAPTICS = {
            .2, .27, .34, .52, .78, 1.04, 1.325, 1.425, 1.525, 1.625, 2.225, 2.405, 2.585, 2.725
    };
    private static final double[] ROBO_HAPTICS = {.08, .175, .27, 1.78, 1.86, 1.94};
    // NativeMushroomFinalePresentation anchors the burst after the twenty
    // growth delays, quantized to milliseconds before adding the 200ms lead.
    private static final double MUSHROOM_BURST = .2 + (int)(20 * 25 * (1.86 / 2.86) * .75) / 1000.0;
    private static final double[] MUSHROOM_HAPTICS = {
            .2, .27, .34, MUSHROOM_BURST, MUSHROOM_BURST + .1, MUSHROOM_BURST + .2,
            MUSHROOM_BURST + .3, MUSHROOM_BURST + .9, MUSHROOM_BURST + 1.08,
            MUSHROOM_BURST + 1.26, MUSHROOM_BURST + 1.40
    };
    private static final double[] KANTA_COMPOSITE_HAPTICS = {
            BoardKantaFinale.EXIT_START + .62 * BoardKantaFinale.EXIT_DURATION,
            BoardKantaFinale.EXIT_START + .8 * BoardKantaFinale.EXIT_DURATION,
            BoardKantaFinale.EXIT_START + .98 * BoardKantaFinale.EXIT_DURATION
    };

    void sampleHaptics(android.view.View board, double previous, double time) {
        boolean due = switch (lane) {
            case STAR, WEEBEE, KITE, CUBERO -> crossedAny(previous, time, SPARKLE_HAPTICS);
            case JUICE -> crossedAny(previous, time, JUICE_HAPTICS);
            case ROBO -> crossedAny(previous, time, ROBO_HAPTICS);
            case MUSHROOM -> crossedAny(previous, time, MUSHROOM_HAPTICS);
            case KANTA -> crossedAny(previous, time, SPARKLE_HAPTICS)
                    || crossedAny(previous, time, kanta.pickupStarts)
                    || crossedAny(previous, time, KANTA_COMPOSITE_HAPTICS);
            default -> false;
        };
        if (due) AndroidHaptics.impact(board, AndroidHaptics.Style.LIGHT, false);
    }

    private static boolean crossedAny(double previous, double time, double[] schedule) {
        for (double beat : schedule) {
            if (crossed(previous, time, beat)) return true;
        }
        return false;
    }

    private static boolean crossed(double previous, double time, double moment) {
        return previous < moment && time >= moment;
    }

    private static void playKantaExit(android.view.View board, AndroidGameAudio audio) {
        var choices = java.util.concurrent.ThreadLocalRandom.current();
        audio.play(board, "kantaExit-" + choices.nextInt(3) + "-" + choices.nextInt(2));
    }

    private static void cue(android.view.View board, double previous, double time, double at, String name) {
        if (crossed(previous, time, at)) AndroidGameAudio.cue(board, name);
    }

    void draw(Canvas canvas, double time) {
        if (time < 0 || time * 1000 >= duration || visualComplete) return;
        int saved = canvas.save();
        canvas.scale((float) density, (float) density);
        if (lane == Lane.BARREL && !tabletBarrel) canvas.translate(0, (float) (.05 * height));
        if (tabletRobo) canvas.scale(.9f, .9f, (float) width / 2, (float) height);
        switch (lane) {
            case WEEBEE -> drawBee(canvas, time);
            case STAR -> drawStar(canvas, time);
            case JUICE -> {
                drawJuice(canvas, time);
                visualComplete = juice.finished(time, juicePropsEnd);
            }
            case MAGNET -> drawMagnet(canvas, time);
            case TNT, BARREL, GAS -> drawTnt(canvas, time);
            case COCONUT -> coconut.draw(canvas, brush, images, time);
            case BEACH_BALL -> {
                beachBall.draw(canvas, brush, images, time);
                visualComplete = beachBall.finished();
            }
            case BALOON -> balloon.draw(canvas, brush, images, time);
            case SPACESHIP -> spaceship.draw(canvas, brush, images, wood, time);
            case ROBO -> {
                robo.draw(canvas, brush, images, time);
                visualComplete = robo.finished(time);
            }
            case KANTA -> kanta.draw(canvas, brush, images, time);
            case KITE -> kite.draw(canvas, brush, images, time);
            case BLOOB -> bloob.draw(canvas, brush, images.get(BoardBloobFinale.SHEET),
                    images.get(BoardBloobFinale.ASSETS.get(1)), wood, time);
            case FLOWER -> drawFlower(canvas, time);
            case HONEY -> drawHoney(canvas, time);
            case MUSHROOM -> {
                drawMushroom(canvas, time);
                visualComplete = mushroom.finished(time);
            }
            case CUBERO -> drawCubero(canvas, time);
            case FISH -> {
                if (fishBubbles != null) fishBubbles.draw(canvas, brush, width, height, time);
                fish.draw(canvas, brush, images.get(BoardFishFinale.SHEET), images.get(BoardFishFinale.FACE), time);
            }
            case BOTTLE -> bottle.draw(canvas, brush, images, time);
        }
        if (lane == Lane.LASER_ZERO) drawLaserFakeout(canvas, time);
        if (!visualComplete) drawCaption(canvas, time);
        canvas.restoreToCount(saved);
    }

    private void drawFlower(Canvas canvas, double time) {
        flower.sample(time);
        double cx = width / 2, cy = height / 2;
        for (int i = 0; i < flower.canopy.length; i++) {
            var bush = flower.canopy[i].sample(time);
            Bitmap layer = images.get(BUSH + "bush" + (i + 1) + "@2x.png");
            if (bush != null && layer != null) {
                int saved = canvas.save();
                canvas.translate((float) cx, (float) (cy + bush.y()));
                canvas.rotate((float) bush.rotation());
                canvas.scale(.84f, 1);
                drawImage(canvas, layer, 0, 0, layer.getWidth() * .5 * bush.scale(), 0, bush.alpha(), false);
                canvas.restoreToCount(saved);
            }
            for (int j = 0; j < flower.poses.length; j++) {
                var petal = flower.poses[j];
                if (petal == null || petal.depth() != i + .5) continue;
                Bitmap image = images.get(BUSH + "flowr" + flower.petals[j].asset() + "@2x.png");
                if (image == null) continue;
                double fit = (double) image.getWidth() / Math.max(image.getWidth(), image.getHeight());
                drawImage(canvas, image, cx + petal.x(), cy + petal.y(),
                        flower.petals[j].size() * petal.scale() * fit, petal.rotation(), petal.alpha(), false);
            }
        }
    }

    private void drawHoney(Canvas canvas, double time) {
        honey.sample(time);
        for (int i = 0; i < honey.plans.length; i++) {
            var pose = honey.poses[i];
            if (pose.alpha() <= 0) continue;
            var plan = honey.plans[i];
            Bitmap image = images.get("assets/shop/honey/bee" + plan.asset() + "@2x.png");
            if (image == null) continue;
            double fit = (double) image.getWidth() / Math.max(image.getWidth(), image.getHeight());
            drawImage(canvas, image, pose.x() + Math.round(honey.offsetX[i] * 100) / 100.0,
                    pose.y() + Math.round(honey.offsetY[i] * 100) / 100.0, Math.round(plan.size()) * fit * pose.scale(),
                    pose.rotation(), pose.alpha(), false);
        }
    }

    private void drawMushroom(Canvas canvas, double time) {
        double sporeTime = mushroom.sporeTime(time);
        for (var layer : mushroom.layers) {
            if (layer.growth() != null) {
                var growth = layer.growth();
                Bitmap image = images.get(mushroomAsset(growth.index() % 6));
                if (image == null) continue;
                double aspect = (double) image.getHeight() / image.getWidth();
                var pose = mushroom.growth(growth, time, height, aspect);
                if (pose == null) continue;
                int saved = canvas.save();
                canvas.translate((float) pose.x(), (float) pose.y());
                canvas.rotate((float) pose.rotation());
                canvas.scale((float) pose.scaleX(), (float) pose.scaleY());
                drawImage(canvas, image, 0, -growth.width() * aspect / 2, growth.width(), 0, pose.alpha(), false);
                canvas.restoreToCount(saved);
            } else if (sporeTime >= 0) {
                var spore = layer.spore();
                var pose = spore.sample(sporeTime, width, height);
                if (pose == null || pose.alpha() <= 0) continue;
                float x = (float) pose.x(), y = (float) pose.y(), radius = (float) (spore.radius * pose.scale());
                brush.setColor(spore.color);
                brush.setAlpha((int) Math.round(pose.alpha() * 255 * .24));
                canvas.drawCircle(x, y, radius * 1.65f, brush);
                brush.setAlpha((int) Math.round(pose.alpha() * 255));
                canvas.drawCircle(x, y, radius, brush);
                brush.setColor(0xfffff7e7);
                brush.setAlpha((int) Math.round(pose.alpha() * 255 * .92));
                canvas.drawCircle(x - radius * .3f, y - radius * .3f, radius * .32f, brush);
            }
        }
        brush.setColor(Color.WHITE);
    }

    private void drawCubero(Canvas canvas, double time) {
        for (int i = 0; i < cubero.cloths.length; i++) {
            var cloth = cubero.cloths[i];
            var burst = cloth.burst();
            var pose = burst.sample(time);
            if (pose == null || pose.alpha() <= 0) continue;
            Bitmap image = images.get("assets/shop/cubero/krpa" + (i % 7 + 1) + ".png");
            if (image == null) continue;
            var wave = cloth.sample(time);
            double fit = (double) image.getWidth() / Math.max(image.getWidth(), image.getHeight());
            float pivot = (float) (burst.size() * .28);
            int saved = canvas.save();
            canvas.translate((float) (burst.x() + pose.x()), (float) (burst.y() + pose.y()));
            canvas.rotate((float) pose.rotation());
            canvas.scale((float) pose.scale(), (float) pose.scale());
            canvas.translate((float) wave.x() - pivot, 0);
            canvas.rotate((float) wave.rotation());
            canvas.skew((float) Math.tan(Math.toRadians(wave.skew())), 0);
            canvas.scale((float) wave.xScale(), (float) wave.yScale());
            drawImage(canvas, image, pivot, 0, burst.size() * fit, 0, pose.alpha(), false);
            canvas.restoreToCount(saved);
        }
    }

    private void drawStar(Canvas canvas, double time) {
        Bitmap image = images.get("assets/small-star.png");
        // Blend the particles together before compositing onto the light board paper.
        int field = canvas.saveLayer(0, 0, (float) width, (float) height, null);
        for (var star : stars) {
            var pose = star.sample(time);
            if (pose == null) continue;
            drawImage(canvas, image, star.x() + pose.x(), star.y() + pose.y(), star.size() * pose.scale(),
                    pose.rotation(), pose.alpha(), true);
        }
        canvas.restoreToCount(field);
    }

    private void drawMagnet(Canvas canvas, double time) {
        // Screen the original bolts together on a transparent field so the
        // board paper cannot wash out their artwork.
        int field = canvas.saveLayer(0, 0, (float) width, (float) height, null);
        for (var bolt : bolts) {
            var pose = bolt.sample(time);
            if (pose == null || pose.alpha() <= 0) continue;
            Bitmap image = images.get("assets/animations/bolt" + (bolt.index() + 1) + ".png");
            if (image == null) continue;
            double fittedWidth = bolt.size() * image.getWidth() / Math.max(image.getWidth(), image.getHeight());
            drawImage(canvas, image, bolt.x() + pose.x(), bolt.y() + pose.y(), fittedWidth * pose.scale(),
                    pose.rotation(), pose.alpha(), true);
        }
        canvas.restoreToCount(field);
    }

    private void drawJuice(Canvas canvas, double time) {
        juice.advance(time);
        // The cup sits below the rising field while the lid and straw travel above it.
        drawJuiceProp(canvas, time, 0);
        for (var bubble : juice.bubbles()) {
            var pose = bubble.sample(time, juice.scaleLimit(bubble));
            Bitmap image = images.get(juiceBubble(bubble.index()));
            if (pose == null || image == null) continue;
            drawImage(canvas, image, pose.x(), pose.y(), image.getWidth() * pose.scale(), 0, pose.alpha(), false);
        }
        drawJuiceProp(canvas, time, 1);
        drawJuiceProp(canvas, time, 2);
        for (BoardJuiceTextBubble bubble : textBubbles) {
            bubble.sample(time);
            Bitmap image = images.get(BoardJuiceTextBubble.asset(bubble.asset));
            if (image == null || bubble.alpha() <= 0) continue;
            double width = bubble.size * image.getWidth() / Math.max(image.getWidth(), image.getHeight());
            drawImage(canvas, image, bubble.x(), bubble.y(), width * bubble.scale(), 0, bubble.alpha(), true);
        }
    }

    private void drawJuiceProp(Canvas canvas, double time, int index) {
        var prop = props[index];
        var pose = prop.sample(time);
        if (pose == null) return;
        drawImage(canvas, images.get(JUICE_PROPS[index]), pose.x(), pose.y(), prop.size(), pose.rotation(), 1, false);
    }

    private void drawBee(Canvas canvas, double time) {
        drawLeaves(canvas, time, false);
        var pose = bee.sample(time);
        int facing = pose.left() ? -1 : 1;
        if (facing != lastBeeDirection) {
            if (proposedBeeDirection != facing) {
                proposedBeeDirection = facing;
                proposedBeeAt = time;
            } else if (time - proposedBeeAt >= .05) {
                lastBeeDirection = facing;
            }
        } else {
            proposedBeeDirection = facing;
            proposedBeeAt = time;
        }
        if (time < 3) {
            double width = Math.min(this.width * .322, 141.4);
            double frame = time * 960, part = frame - Math.floor(frame);
            double blend = part <= .62 ? 0 : BoardCoreFinaleMotion.sine((part - .62) / .38);
            int i = (int) Math.floor(frame) % 4;
            drawHero(canvas, pose, width, i, 1 - blend);
            if (blend > 0) drawHero(canvas, pose, width, (i + 1) % 4, blend);
        }
        drawLeaves(canvas, time, true);
        for (int i = 0; i < 6; i++) {
            var fly = bee.ambient(i, time);
            if (fly.left() == ambientLeft[i]) {
                ambientCandidate[i] = fly.left();
                candidateAmbientAt[i] = time;
            } else if (ambientCandidate[i] != fly.left()) {
                ambientCandidate[i] = fly.left();
                candidateAmbientAt[i] = time;
            } else if (time - candidateAmbientAt[i] >= .05) {
                priorAmbientLeft[i] = ambientLeft[i];
                ambientLeft[i] = fly.left();
                ambientChangedAt[i] = time;
            }
            double mix = BoardCoreFinaleMotion.clamp((time - ambientChangedAt[i]) / .08);
            drawCompanion(canvas, fly, ambientLeft[i], mix);
            if (mix < 1) drawCompanion(canvas, fly, priorAmbientLeft[i], 1 - mix);
        }
    }

    private void drawHero(Canvas canvas, BoardBeeFinale.Pose pose, double width, int index, double alpha) {
        double x = pose.point().x() + width * .1, y = pose.point().y() + width * .02;
        int saved = canvas.save();
        canvas.translate((float) x, (float) y);
        canvas.rotate((float) pose.rotation());
        canvas.scale((float) pose.scaleX() * lastBeeDirection, (float) pose.scaleY());
        Bitmap bitmap = images.get(BEE + "bee" + (index + 1) + "@2x.png");
        if (bitmap != null) {
            double aspectWidth = width * Math.min(1, (double) bitmap.getWidth() / bitmap.getHeight());
            drawImage(canvas, bitmap, -width * .1, -width * .02, aspectWidth, 0, alpha, false);
        }
        canvas.restoreToCount(saved);
    }

    private void drawCompanion(Canvas canvas, BoardBeeFinale.Pose pose, boolean left, double alpha) {
        Bitmap art = images.get("assets/shop/honey/bee" + (left ? 3 : 1) + ".png");
        int saved = canvas.save();
        canvas.translate((float) pose.point().x(), (float) pose.point().y());
        canvas.rotate((float) pose.rotation());
        canvas.scale((float) pose.scaleX(), (float) pose.scaleY());
        drawImage(canvas, art, 0, 0, 1, 0, alpha, false);
        canvas.restoreToCount(saved);
    }

    private void drawLeaves(Canvas canvas, double time, boolean front) {
        for (var leaf : bee.leaves) {
            if (leaf.front() != front) continue;
            var pose = leaf.sample(time);
            Bitmap bitmap = images.get(BEE + "leaf" + (leaf.index() + 1) + ".png");
            if (pose == null || bitmap == null) continue;
            int saved = canvas.save();
            canvas.translate((float) pose.x(), (float) pose.y());
            canvas.rotate((float) pose.rotation());
            canvas.scale((float) (pose.scale() * pose.imageScaleX()), (float) (pose.scale() * pose.imageScaleY()));
            canvas.skew((float) Math.tan(Math.toRadians(pose.skew())), 0);
            double ratio = Math.min(leaf.width() / bitmap.getWidth(), leaf.height() / bitmap.getHeight());
            drawImage(canvas, bitmap, 0, 0, bitmap.getWidth() * ratio, 0, pose.opacity(), false);
            canvas.restoreToCount(saved);
        }
    }

    private void prepareTnt() {
        smoke = new Smoke[12];
        boolean gas = lane == Lane.GAS;
        Die[] barrelWoodDice = lane == Lane.TNT ? null : tntDiePlans();
        Die[] dice = barrelWoodDice == null ? null : barrelDice(barrelWoodDice, tntDiePlans());
        int[] woodSourceOrder = barrelWoodDice == null ? null : tntWoodOrder();
        double[] opacityFloors = {.3, .4, .5, .8};
        for (int i = 0; i < smoke.length; i++) {
            double rotation = centered() * 20;
            double size = 1 + random.nextDouble() * .52;
            double bounce = size * (1.02 + random.nextDouble() * .06);
            double drop = centered() * 4;
            double travel = gas ? (10 + random.nextDouble() * 10) * BoardCoreFinaleMotion.sign(random) : 0;
            double phase = gas ? random.nextDouble() * Math.PI * 2 : 0;
            double floor = gas ? opacityFloors[(i + (int) (random.nextDouble() * 4)) % 4] : 1;
            double period = gas ? .75 + random.nextDouble() * .4 : .8;
            smoke[i] = new Smoke(size, rotation, bounce, drop, travel, phase, floor, period);
        }
        if (dice == null) dice = tntDiePlans();
        double[] depth = {11.5, 10.5, 9.5, 8.5, 7.5, 6.5, 5.5, 4.5, 3.5, 2.5, 1.5, .5, 11.25, 6.25, 11.4, 11.3};
        var layers = new ArrayList<TntLayer>(smoke.length + dice.length * 2);
        for (int i = 0; i < smoke.length; i++) layers.add(new TntLayer(i, i, null, 0, 0));
        for (int i = 0; i < dice.length; i++) {
            if (barrelWoodDice != null) layers.add(new TntLayer(depth[i], -1, barrelWoodDice[i], i, woodSourceOrder[i]));
            layers.add(new TntLayer(depth[i], -1, dice[i], i + (barrelWoodDice == null ? 0 : dice.length), 0));
        }
        layers.sort(java.util.Comparator.comparingDouble(TntLayer::depth));
        tntLayers = layers;
    }

    private Die[] tntDiePlans() {
        double[][] slots = {{-120,-90},{-35,-135},{55,-130},{130,-75},{-155,5},{155,10},{-120,95},{120,100},
                {-35,145},{55,150},{-175,145},{175,155},{-185,-150},{185,-145},{-222,126},{-148,84}};
        double[] delays = {.14,.18,.22,.26,.36,.42,.48,.54,.60,.66,.72,.78,.84,.90,.34,.42};
        Die[] dice = new Die[slots.length];
        double[] x = new double[dice.length], y = new double[dice.length], jitter = new double[dice.length];
        for (int i = 0; i < dice.length; i++) {
            x[i] = slots[i][0] * .5 + centered() * 6;
            y[i] = slots[i][1] * .5 + centered() * 6;
            jitter[i] = centered() * .2;
            dice[i] = new Die(1 + (int) (random.nextDouble() * 6), 36 + random.nextDouble() * 22, x[i], y[i], 0,
                    95 + random.nextDouble() * 70, (i % 2 == 0 ? -1 : 1) * (10 + random.nextDouble() * 16),
                    centered() * .78, (random.nextDouble() < .5 ? -1 : 1) * (1.25 + random.nextDouble() * 2.15),
                    .44 + random.nextDouble() * .28, .88 + random.nextDouble() * .42, .38 + random.nextDouble() * .38,
                    delays[i] + random.nextDouble() * .018, (.82 + random.nextDouble() * .22) * .88);
        }
        pinTntDie(dice, 0, -38, 4, .32, .88, 72, -12);
        pinTntDie(dice, 12, 38, -4, .40, .96 * .88, 72, 12);
        pinTntDie(dice, 1, 0, 48, .36, .98 * .88, 78, 10);
        pinTntDie(dice, 14, -111, 63, .34, .94 * .88 / 1.35, 76, -10);
        pinTntDie(dice, 15, -74, 42, .42, .94 * .88 / 1.35, 76, -10);
        jitter[14] = jitter[15] = 0;
        for (int i = 0; i < dice.length; i++) {
            x[i] = dice[i].x();
            y[i] = dice[i].y();
        }
        // NativeTntFinale.makeDiePlans separates initial silhouettes before flight.
        for (int pass = 0; pass < 24; pass++) {
            for (int first = 0; first < 14; first++) {
                for (int second = first + 1; second < 14; second++) {
                    boolean firstPinned = pinnedTntDie(first), secondPinned = pinnedTntDie(second);
                    double dx = x[second] - x[first], dy = y[second] - y[first];
                    double distance = Math.max(.001, Math.hypot(dx, dy));
                    double minimum = (dice[first].size() + dice[second].size()) * .5 + 3;
                    if (distance >= minimum || (firstPinned && secondPinned)) continue;
                    double separation = minimum - distance;
                    if (!firstPinned) {
                        double move = separation * (secondPinned ? 1 : .5) / distance;
                        x[first] -= dx * move;
                        y[first] -= dy * move;
                    }
                    if (!secondPinned) {
                        double move = separation * (firstPinned ? 1 : .5) / distance;
                        x[second] += dx * move;
                        y[second] += dy * move;
                    }
                }
            }
        }
        for (int i = 0; i < dice.length; i++) {
            Die die = dice[i];
            dice[i] = new Die(die.value(), die.size(), x[i], y[i], Math.atan2(y[i], x[i]) + jitter[i],
                    die.distance(), die.curve(), die.rotation(), die.turn(), die.startScale(), die.peak(),
                    die.endScale(), die.delay(), die.duration());
        }
        return dice;
    }

    private static boolean pinnedTntDie(int index) {
        return index == 0 || index == 1 || index == 12;
    }

    private static void pinTntDie(Die[] dice, int index, double x, double y, double delay, double duration,
                           double distance, double curve) {
        Die die = dice[index];
        dice[index] = new Die(die.value(), index >= 14 ? 36 : die.size(), x, y, 0,
                distance, curve, die.rotation(), die.turn(), die.startScale(), die.peak(),
                die.endScale(), delay, duration);
    }

    private static TntPose tntDiePose(Die die, double p) {
        double impulse = 1 - Math.pow(1 - p, 2.35);
        double envelope = Math.sin(Math.PI * p) * die.curve();
        double x = die.x() + Math.cos(die.angle()) * die.distance() * impulse - Math.sin(die.angle()) * envelope;
        double y = die.y() + Math.sin(die.angle()) * die.distance() * impulse + Math.cos(die.angle()) * envelope + 28 * p * p;
        double pop = Math.min(1, p / .12), fade = Math.max(0, (p - .78) / .22);
        double size = die.size() * BoardCoreFinaleMotion.mix(
                BoardCoreFinaleMotion.mix(die.startScale(), die.peak(), pop), die.endScale(), fade);
        return new TntPose(x, y, size, Math.toDegrees(die.rotation() + die.turn() * impulse), pop * (1 - fade));
    }

    private static Die positionTntDie(Die base, double x, double y, double angle, double delay) {
        return new Die(base.value(), base.size(), x, y, angle, base.distance(), base.curve(),
                base.rotation(), base.turn(), base.startScale(), base.peak(), base.endScale(), delay, base.duration());
    }

    private Die[] barrelDice(Die[] wood, Die[] bases) {
        var samples = new ArrayList<List<TntPose>>(59);
        double lastWood = 0;
        for (Die plan : wood) lastWood = Math.max(lastWood, plan.delay() + plan.duration());
        for (int frame = 0; frame < 59; frame++) {
            double time = .16 + frame * .035;
            var frameSamples = new ArrayList<TntPose>();
            for (Die plan : wood) {
                double progress = (time - plan.delay()) / plan.duration();
                if (progress > 0 && progress < 1) frameSamples.add(tntDiePose(plan, progress));
            }
            samples.add(frameSamples);
        }
        Die[] accepted = new Die[bases.length];
        for (int index = 0; index < bases.length; index++) {
            Die base = bases[index], best = null, selected = null;
            double bestClearance = Double.NEGATIVE_INFINITY;
            for (int attempt = 0; attempt < 256; attempt++) {
                double bearing = random.nextDouble() * Math.PI * 2, radius = 55 + random.nextDouble() * 135;
                Die candidate = positionTntDie(base, Math.cos(bearing) * radius, Math.sin(bearing) * radius * .8,
                        bearing + centered() * .24, Math.max(.12, base.delay() + centered() * (attempt < 128 ? .18 : .9)));
                double spacing = Double.POSITIVE_INFINITY;
                for (int prior = 0; prior < index; prior++) {
                    Die die = accepted[prior];
                    spacing = Math.min(spacing, Math.hypot(candidate.x() - die.x(), candidate.y() - die.y())
                            - (candidate.size() + die.size()) * .5 - 3);
                }
                if (spacing < 0) continue;
                for (int frame = 0; frame < samples.size() && spacing >= 0; frame++) {
                    double p = (.16 + frame * .035 - candidate.delay()) / candidate.duration();
                    if (p <= 0 || p >= 1) continue;
                    TntPose pose = tntDiePose(candidate, p);
                    for (TntPose piece : samples.get(frame)) {
                        spacing = Math.min(spacing, Math.hypot(pose.x() - piece.x(), pose.y() - piece.y())
                                - pose.size() * .5 - piece.size() * .35 - 5);
                        if (spacing < 0) break;
                    }
                }
                if (spacing > bestClearance) {
                    best = candidate;
                    bestClearance = spacing;
                }
                if (spacing >= 0) {
                    selected = candidate;
                    break;
                }
            }
            if (selected == null) {
                double bearing = random.nextDouble() * Math.PI * 2, radius = 55 + random.nextDouble() * 135;
                Die late = best != null ? best : positionTntDie(base, Math.cos(bearing) * radius,
                        Math.sin(bearing) * radius * .8, bearing, base.delay());
                selected = positionTntDie(late, late.x(), late.y(), late.angle(), Math.max(late.delay(), lastWood + .07));
            }
            accepted[index] = selected;
        }
        return accepted;
    }

    private int[] tntWoodOrder() {
        int[] order = new int[16];
        for (int start = 0; start < order.length; start += 6) {
            int[] batch = {1, 2, 3, 4, 5, 6};
            for (int index = 5; index > 0; index--) {
                int picked = (int) (random.nextDouble() * (index + 1));
                int value = batch[index];
                batch[index] = batch[picked];
                batch[picked] = value;
            }
            System.arraycopy(batch, 0, order, start, Math.min(6, order.length - start));
        }
        return order;
    }

    private static String smokeAsset(Lane lane, int i) {
        return lane == Lane.GAS ? GAS + "gas" + i + "@2x.png" : TNT + "tnt" + i + "@2x.png";
    }

    private static String barrelWood(int i) {
        return "assets/shop/barell/wood" + i + ".png";
    }

    private static double tntSmooth(double fraction) {
        double p = BoardCoreFinaleMotion.clamp(fraction);
        return p * p * (3 - 2 * p);
    }

    private void drawTnt(Canvas canvas, double time) {
        double cx = width / 2, cy = height / 2;
        for (TntLayer layer : tntLayers) {
            int i = layer.cloud();
            if (i < 0) {
                drawTntDie(canvas, layer, cx, cy, time);
                continue;
            }
            double enter = .07 + i * .04, settle = enter + .24, exit = 1.01 + i * .04;
            if (time < enter || time >= exit + .30) continue;
            Bitmap bitmap = images.get(smokeAsset(lane, i + 1));
            if (bitmap == null) continue;
            Smoke motion = smoke[i];
            double scale, alpha = 1, y = cy + (lane == Lane.BARREL || lane == Lane.TNT ? 24 : 0);
            if (time < settle) {
                alpha = backOut((time - enter) / .24, 2);
                scale = motion.scale() * 1.2 * alpha;
            } else if (time < settle + .1) {
                scale = motion.scale() * (1.2 - .2 * BoardCoreFinaleMotion.cubicOut((time - settle) / .1));
            } else {
                double phase = ((Math.min(time, exit) - settle - .1) % .8) / .4;
                double held = elasticInOut(phase <= 1 ? phase : 2 - phase, .25);
                scale = BoardCoreFinaleMotion.mix(motion.scale(), motion.bounce(), held);
                y += motion.drop() * held;
                if (time >= exit + .13) {
                    double p = BoardCoreFinaleMotion.clamp((time - exit - .13) / .17);
                    double fade = 1 - p * p * (3 * p - 2);
                    alpha = fade;
                    scale *= fade;
                }
            }
            double progress = BoardCoreFinaleMotion.clamp((time - enter) / (exit + .30 - enter));
            double rotation = motion.rotation() + motion.travel() * tntSmooth(progress);
            double squeeze = 0;
            if (lane == Lane.GAS) {
                double wave = .5 + .5 * Math.cos((time - enter) * Math.PI * 2 / motion.opacityPeriod()
                        + i * .63 + motion.phase());
                double floor = motion.opacityFloor();
                double opacity = BoardCoreFinaleMotion.mix(1, floor + Math.min(.2, 1 - floor) * wave,
                        tntSmooth((time - enter) / .2));
                if (i == 5) opacity = BoardCoreFinaleMotion.mix(opacity, Math.min(opacity, .4),
                        tntSmooth((time - exit + .12) / .12));
                alpha = BoardCoreFinaleMotion.clamp(alpha) * opacity;
                double hold = tntSmooth((time - settle - .1) / .18) * (1 - tntSmooth((time - exit) / .13));
                scale *= .7 * (1 + .4 * hold);
                squeeze = .20 * Math.sin((time - enter) * Math.PI * 2 / .9 + motion.phase())
                        * Math.sin(Math.PI * progress);
            } else if (lane == Lane.BARREL) {
                scale *= BARREL_SMOKE_BASELINE * (tabletBarrel ? 1.20 : .70) * .80 * 1.20 * .70;
                y = cy + (y - cy + (tabletBarrel ? .10 * height : 0)) * .70;
            } else if (lane == Lane.TNT) {
                scale *= BARREL_SMOKE_BASELINE * (tabletTnt ? 1.20 : .70) * .80 * .70 * 1.20;
                y += tabletTnt ? 24 * width / 390 - 20 : .03 * height;
            }
            int saved = canvas.save();
            canvas.translate((float) cx, (float) y);
            canvas.rotate((float) rotation);
            canvas.scale((float) (1 + squeeze), (float) ((lane == Lane.GAS ? 1 : 1.4) * (1 - squeeze)));
            drawImage(canvas, bitmap, 0, 0, bitmap.getWidth() / 2.0 * scale, 0, alpha, false);
            canvas.restoreToCount(saved);
        }
    }

    private void drawTntDie(Canvas canvas, TntLayer layer, double cx, double cy, double time) {
        Die die = layer.die();
        double progress = (time - die.delay()) / die.duration();
        if (progress < 0 || progress >= 1) return;
        TntPose pose = tntDiePose(die, progress);
        double artScale = lane == Lane.BARREL ? .7 : 1;
        double x = cx + pose.x() * artScale, y = cy + pose.y() * artScale, size = pose.size() * artScale;
        if (layer.woodSource() > 0) {
            Bitmap bitmap = images.get(barrelWood(layer.woodSource()));
            if (bitmap == null) return;
            double width = size * .7 * bitmap.getWidth() / Math.max(bitmap.getWidth(), bitmap.getHeight());
            drawImage(canvas, bitmap, x, y, width, pose.angle(), pose.alpha(), false);
            return;
        }
        if (wood == null) return;
        int col = layer.atlasIndex() % 6 * 152, row = (die.value() - 1) * 152;
        source.set(col, row, col + 152, row + 152);
        bounds.set((float) (x - size / 2), (float) (y - size / 2),
                (float) (x + size / 2), (float) (y + size / 2));
        int saved = canvas.save();
        canvas.rotate((float) pose.angle(), (float) x, (float) y);
        brush.setAlpha(Math.round((float) (255 * pose.alpha())));
        canvas.drawBitmap(wood, source, bounds, brush);
        canvas.restoreToCount(saved);
    }

    private static String laserGunFrame(int frame) {
        return "assets/shop/gun/lasergun" + frame + "@2x.png";
    }

    private void drawLaserFakeout(Canvas canvas, double time) {
        if (time < LASER_FAKEOUT_START) return;
        double t = time - LASER_FAKEOUT_START;
        boolean left = laserOriginX > Math.max(320, width) / 2;
        double w = Math.max(320, width), h = Math.max(320, height);
        double span = Math.min(w * .7, 273), inset = Math.min(84, Math.max(72, w * .21));
        double x = (left ? inset : w - inset) - span * laserScale * (left ? .30 : -.28);
        double margin = Math.min(h * .24, 132), y = Math.max(margin, Math.min(h - margin, laserOriginY));
        double offscreen = left ? -(x + span * laserScale / 2 + 6) : w - x + span * laserScale / 2 + 6;
        double entry = backOut(t / .30, 2.35);
        double exit = Math.pow(BoardCoreFinaleMotion.clamp((t - .395) / .325), 3);
        double scale = BoardCoreFinaleMotion.mix(.65, laserScale, entry);
        double alpha = t < .395 ? BoardCoreFinaleMotion.clamp(entry) : 1 - exit;
        int frame = t < .19 ? 1 : t < .245 ? 2 : t < .34 ? 3 : t < .395 ? 2 : 1;
        double p = BoardCoreFinaleMotion.clamp((t - .06) / .24), amplitude = 1.05, period = .30;
        double shift = period / (2 * Math.PI) * Math.asin(1 / amplitude);
        double elastic = p == 0 || p == 1 ? p : amplitude * Math.pow(2, -10 * p)
                * Math.sin((p - shift) * 2 * Math.PI / period) + 1;
        double bodyScale = .88 + .12 * elastic, imageHeight = span * 183 / 200;
        int saved = canvas.save();
        canvas.translate((float) (x + offscreen * (t < .395 ? 1 - entry : exit)), (float) y);
        canvas.rotate(left ? 45 : -8);
        canvas.scale((float) (left ? -scale : scale), (float) scale);
        drawImage(canvas, images.get(laserGunFrame(frame)), .26 * span * (bodyScale - 1),
                .18 * imageHeight * (bodyScale - 1), span * bodyScale, 0, alpha, false);
        canvas.restoreToCount(saved);
    }

    private void drawCaption(Canvas canvas, double time) {
        if (time >= captionDuration()) return;
        boolean compact = lane == Lane.LASER_ZERO;
        double firstDuration = compact ? .16 : .30;
        double settleDuration = compact ? .06 : .12;
        double settleEnd = firstDuration + settleDuration;
        double finalEnd = settleEnd + settleDuration;
        double exitStart = compact ? Double.POSITIVE_INFINITY : .3 + (letters.length - 1) * .05 + finalEnd;
        double captionWidth = lane == Lane.BARREL ? 390 : width;
        double fitted = Math.max(0, captionWidth - (tabletBlossom ? 32 : 40)) / (1.12 * totalTextWidth);
        float fit = (float) (lane == Lane.FLOWER || lane == Lane.KITE ? fitted : Math.min(1, fitted));
        int title = canvas.save();
        canvas.translate((float) (width / 2), (float) (height / 2));
        canvas.rotate((float) titleTilt);
        canvas.scale(fit, fit);
        for (int i = 0; i < letters.length; i++) {
            double start = compact ? .04 + i * .025 : .3 + i * .05;
            double end = exitStart + i * .06, local = time - start;
            if (local < 0 || time >= end + .60) continue;
            Letter letter = letters[i];
            double scale, alpha = 1, angle = 0;
            if (local < firstDuration) {
                alpha = backOut(local / firstDuration, 2);
                scale = 1.2 * alpha;
            } else if (local < settleEnd) {
                scale = 1.2 - .25 * BoardCoreFinaleMotion.cubicOut((local - firstDuration) / settleDuration);
            } else if (local < finalEnd) {
                scale = .95 + .05 * backOut((local - settleEnd) / settleDuration, 1.5);
            } else if (time < end) {
                double cycle = ((local - finalEnd) % .7) / .35;
                scale = 1 + (letter.bounce() - 1) * elasticInOut(cycle <= 1 ? cycle : 2 - cycle, .2);
            } else if (time < end + .19) {
                scale = 1 + .1 * BoardCoreFinaleMotion.cubicOut((time - end) / .19);
            } else {
                double p = (time - end - .19) / .41, curve = p * p * p;
                alpha = 1 - curve;
                scale = 1.1 * alpha;
                angle = letter.exitAngle() * curve;
            }
            int saved = canvas.save();
            canvas.translate(letter.x() - (float) totalTextWidth / 2, 0);
            canvas.rotate((float) angle);
            canvas.scale((float) scale, (float) scale);
            text.setColor(Color.WHITE);
            text.setTextSize(letter.size());
            text.setAlpha((int) Math.round(BoardCoreFinaleMotion.clamp(alpha) * 255));
            Halo halo = captionHalos[i];
            if (halo != null) {
                double haloAlpha = BoardCoreFinaleMotion.clamp(alpha);
                if (lane == Lane.FLOWER || lane == Lane.COCONUT) {
                    double progress = BoardCoreFinaleMotion.clamp((time - 1.4) / .57);
                    haloAlpha *= 1 - progress * progress * (3 - 2 * progress);
                }
                brush.setAlpha((int) Math.round(255 * haloAlpha));
                canvas.drawBitmap(halo.bitmap(), halo.left(), halo.top(), brush);
            }
            canvas.drawText(letter.text(), 0, captionBaseline(text), text);
            canvas.restoreToCount(saved);
        }
        canvas.restoreToCount(title);
    }

    private void drawImage(Canvas canvas, Bitmap bitmap, double x, double y, double width, double angle,
                           double opacity, boolean screen) {
        if (bitmap == null || opacity <= 0 || width <= 0) return;
        float halfW = (float) width / 2, halfH = halfW * bitmap.getHeight() / bitmap.getWidth();
        bounds.set((float) x - halfW, (float) y - halfH, (float) x + halfW, (float) y + halfH);
        brush.setAlpha((int) Math.round(BoardCoreFinaleMotion.clamp(opacity) * 255));
        brush.setXfermode(screen ? SCREEN : null);
        int saved = canvas.save();
        canvas.rotate((float) angle, (float) x, (float) y);
        canvas.drawBitmap(bitmap, null, bounds, brush);
        canvas.restoreToCount(saved);
        brush.setXfermode(null);
    }

    private double centered() { return BoardCoreFinaleMotion.centered(random); }
    private static double backOut(double time, double overshoot) {
        double p = BoardCoreFinaleMotion.clamp(time) - 1;
        return 1 + p * p * ((overshoot + 1) * p + overshoot);
    }
    private static double elasticOut(double p, double period) {
        return p == 0 || p == 1 ? p : Math.pow(2, -10 * p) * Math.sin((p - period / 4) * Math.PI * 2 / period) + 1;
    }
    private static double elasticInOut(double p, double period) {
        return p < .5 ? (1 - elasticOut(1 - p * 2, period)) / 2
                : .5 + elasticOut((p - .5) * 2, period) / 2;
    }
}
