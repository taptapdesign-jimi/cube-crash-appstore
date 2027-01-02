package com.taptapdesign.stacktosix;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.Base64;
import android.util.Xml;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Bounded native Canvas reader for the release's one studio plaque SVG. */
final class StudioIntroPlaque {
    private static final String SVG = "assets/logo addons/logo drop.svg";
    private static final String EMBEDDED = "data:image/webp;base64,";
    private static final Pattern NUMBER = Pattern.compile("-?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?");
    private static final int[] ROPE_MAIN = {0xffc1916b, 0xfff7dfc9, 0xfffffdf9, 0xffefd0b3, 0xffd0a27c};
    private static final float[] ROPE_MAIN_STOPS = {0, .22f, .46f, .70f, 1};
    private static final int[] ROPE_SOFT = {0xfff6efe6, 0xffffffff, 0xfff4e1cf};
    private static final int[] SHINE_COLORS = {0x00ffffff, 0x04ffffff, 0x1affffff, 0x49ffffff,
            0x1affffff, 0x04ffffff, 0x00ffffff};
    private static final float[] SHINE_STOPS = {0, .18f, .38f, .50f, .62f, .82f, 1};
    private static final DashPathEffect DASH = new DashPathEffect(new float[]{6, 9}, 0);
    private static final DashPathEffect OFFSET_DASH = new DashPathEffect(new float[]{6, 9}, 7);

    private record Artwork(Bitmap image, RectF bounds) {}
    record Track(double[][] values, double[] times, double[][] splines) {
        void sample(double time, double[] output) {
            int index = 0;
            while (index < times.length - 2 && time >= times[index + 1]) index++;
            double p = StudioIntroMotion.bezier((time - times[index]) / (times[index + 1] - times[index]), splines[index]);
            for (int i = 0; i < output.length; i++) output[i] = StudioIntroMotion.mix(values[index][i], values[index + 1][i], p);
        }
    }

    private final Track[] motion, ropes;
    private final Artwork[] images;
    private final Paint ropePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path rope = new Path();
    private final double[] ropePose = new double[8], drop = new double[2], jitter = new double[2], swing = new double[3];
    private final LinearGradient main = new LinearGradient(0, 0, 1, 0, ROPE_MAIN, ROPE_MAIN_STOPS, Shader.TileMode.CLAMP);
    private final LinearGradient soft = new LinearGradient(0, 0, 1, 0, ROPE_SOFT, null, Shader.TileMode.CLAMP);
    private final Matrix ropeShaderMatrix = new Matrix(), sheenMatrix = new Matrix();
    private final LinearGradient sheenBand = new LinearGradient(0, 0, 1, .2f, SHINE_COLORS, SHINE_STOPS, Shader.TileMode.CLAMP);
    private final Shader sheen;

    private StudioIntroPlaque(Track[] motion, Track[] ropes, Artwork[] images) {
        this.motion = motion;
        this.ropes = ropes;
        this.images = images;
        Artwork plaque = images[0];
        Matrix bitmapMatrix = new Matrix();
        bitmapMatrix.setScale(plaque.bounds().width() / plaque.image().getWidth(),
                plaque.bounds().height() / plaque.image().getHeight());
        bitmapMatrix.postTranslate(plaque.bounds().left, plaque.bounds().top);
        BitmapShader mask = new BitmapShader(plaque.image(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        mask.setLocalMatrix(bitmapMatrix);
        sheen = new ComposeShader(sheenBand, mask, PorterDuff.Mode.DST_IN);
        ropePaint.setStyle(Paint.Style.STROKE);
        ropePaint.setStrokeCap(Paint.Cap.ROUND);
    }

    static StudioIntroPlaque load(AssetManager assets, BooleanSupplier current) {
        Track[] motion = new Track[3], ropes = new Track[2];
        List<Artwork> images = new ArrayList<>(3);
        int group = -1, activeRope = -1, enters = 0;
        try (InputStream input = assets.open(SVG)) {
            XmlPullParser parser = Xml.newPullParser();
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
            parser.setInput(input, null);
            int event;
            while (current.getAsBoolean() && (event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event != XmlPullParser.START_TAG) continue;
                switch (parser.getName()) {
                    case "svg" -> {
                        if (!"0 0 800 760".equals(attribute(parser, "viewBox"))) return null;
                    }
                    case "g" -> {
                        group = switch (attribute(parser, "id")) {
                            case "dropTranslate" -> 0;
                            case "microJitter" -> 1;
                            case "swingRotate" -> 2;
                            default -> -1;
                        };
                        activeRope = switch (attribute(parser, "id")) {
                            case "left-rope" -> 0;
                            case "right-rope" -> 1;
                            default -> -1;
                        };
                    }
                    case "animateTransform" -> {
                        if (group >= 0) motion[group] = track(parser, group == 2 ? 3 : 2);
                    }
                    case "animate" -> {
                        if (activeRope >= 0 && ropes[activeRope] == null && "d".equals(attribute(parser, "attributeName"))) {
                            ropes[activeRope] = track(parser, 8);
                        }
                    }
                    case "image" -> {
                        if (++enters > 3) return null;
                        String href = attribute(parser, "href");
                        if (!href.startsWith(EMBEDDED)) return null;
                        byte[] bytes = Base64.decode(href.substring(EMBEDDED.length()), Base64.DEFAULT);
                        Bitmap image = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                        if (image == null || image.getAllocationByteCount() > 2_000_000) return null;
                        float x = Float.parseFloat(attribute(parser, "x")), y = Float.parseFloat(attribute(parser, "y"));
                        float w = Float.parseFloat(attribute(parser, "width")), h = Float.parseFloat(attribute(parser, "height"));
                        images.add(new Artwork(image, new RectF(x, y, x + w, y + h)));
                    }
                    default -> { }
                }
            }
        } catch (IOException | XmlPullParserException | IllegalArgumentException ignored) {
            return null;
        }
        if (!current.getAsBoolean() || images.size() != 3 || Arrays.asList(ropes).contains(null)
                || Arrays.asList(motion).contains(null)) return null;
        return new StudioIntroPlaque(motion, ropes, images.toArray(new Artwork[0]));
    }

    private static Track track(XmlPullParser parser, int lanes) {
        double[][] values = rows(attribute(parser, "values"));
        double[] times = numbers(attribute(parser, "keyTimes"));
        double[][] splines = rows(attribute(parser, "keySplines"));
        if (values.length < 2 || values.length != times.length || splines.length != times.length - 1
                || times[0] != 0 || times[times.length - 1] != 1) return null;
        for (int i = 0; i < values.length; i++) {
            if (values[i].length != lanes || i > 0 && times[i] <= times[i - 1]) return null;
        }
        for (double[] spline : splines) if (spline.length != 4) return null;
        return new Track(values, times, splines);
    }

    private static String attribute(XmlPullParser parser, String key) {
        String value = parser.getAttributeValue(null, key);
        return value == null ? "" : value;
    }

    private static double[][] rows(String raw) {
        String[] parts = raw.split(";");
        double[][] rows = new double[parts.length][];
        for (int i = 0; i < parts.length; i++) rows[i] = numbers(parts[i]);
        return rows;
    }

    private static double[] numbers(String raw) {
        Matcher matches = NUMBER.matcher(raw);
        double[] values = new double[8];
        int count = 0;
        while (matches.find()) {
            if (count == values.length) values = Arrays.copyOf(values, values.length * 2);
            values[count++] = Double.parseDouble(matches.group());
        }
        return Arrays.copyOf(values, count);
    }

    void ropes(Canvas canvas, double time, boolean reduced, int alpha) {
        double source = reduced ? .54 : StudioIntroMotion.logoSource(time) / 4;
        for (Track track : ropes) {
            track.sample(source, ropePose);
            rope.rewind();
            rope.moveTo((float) ropePose[0], (float) ropePose[1]);
            rope.cubicTo((float) ropePose[2], (float) ropePose[3], (float) ropePose[4], (float) ropePose[5],
                    (float) ropePose[6], (float) ropePose[7]);
            float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
            for (int i = 0; i < ropePose.length; i += 2) {
                min = Math.min(min, (float) ropePose[i]);
                max = Math.max(max, (float) ropePose[i]);
            }
            ropeShaderMatrix.setScale(Math.max(1, max - min), 1);
            ropeShaderMatrix.postTranslate(min, 0);
            main.setLocalMatrix(ropeShaderMatrix);
            soft.setLocalMatrix(ropeShaderMatrix);
            stroke(canvas, 0xff926247, 15.5f, .16f, alpha, null, null);
            stroke(canvas, Color.WHITE, 13.2f, 1, alpha, main, null);
            stroke(canvas, Color.WHITE, 7.8f, .98f, alpha, soft, null);
            stroke(canvas, 0xfffffaf3, 3.4f, .95f, alpha, null, DASH);
            stroke(canvas, 0xffddb489, 1.9f, .42f, alpha, null, OFFSET_DASH);
        }
    }

    private void stroke(Canvas canvas, int color, float width, float opacity, int alpha, Shader shader, DashPathEffect dash) {
        ropePaint.setColor(color);
        ropePaint.setStrokeWidth(width);
        ropePaint.setAlpha(Math.round(alpha * opacity));
        ropePaint.setShader(shader);
        ropePaint.setPathEffect(dash);
        canvas.drawPath(rope, ropePaint);
    }

    void movePlaque(Canvas canvas, double time, boolean reduced) {
        double source = reduced ? .54 : StudioIntroMotion.logoSource(time) / 4;
        motion[0].sample(source, drop);
        motion[1].sample(source, jitter);
        motion[2].sample(source, swing);
        canvas.translate((float) (drop[0] + jitter[0]), (float) (drop[1] + jitter[1]));
        canvas.rotate((float) swing[0], (float) swing[1], (float) swing[2]);
    }

    void prepareToDraw() {
        for (Artwork art : images) art.image().prepareToDraw();
    }

    void draw(Canvas canvas, double time, boolean reduced, int alpha) {
        for (int i = 0; i < images.length; i++) {
            Artwork art = images[i];
            bitmapPaint.setColor(Color.WHITE);
            bitmapPaint.setAlpha(alpha);
            if (i == 0) bitmapPaint.setShadowLayer(5, 0, 6, 0x29804726);
            canvas.drawBitmap(art.image(), null, art.bounds(), bitmapPaint);
            bitmapPaint.clearShadowLayer();
            if (i == 0 && !reduced) {
                double local = time < 1.80 ? time - .65 : time - 1.80;
                if (local >= 0 && local < 1.05) {
                    double t = local / 1.05;
                    double fade = Math.min(1, Math.min(t / .12, (1 - t) / .14));
                    float left = art.bounds().left + (float) ((-.26 + 1.52 * (.5 - .5 * Math.cos(Math.PI * t))) * art.bounds().width());
                    sheenMatrix.setScale(art.bounds().width() * .48f, art.bounds().height());
                    sheenMatrix.postTranslate(left, art.bounds().top);
                    sheenBand.setLocalMatrix(sheenMatrix);
                    bitmapPaint.setAlpha((int) Math.round(alpha * fade));
                    bitmapPaint.setShader(sheen);
                    canvas.drawRect(art.bounds(), bitmapPaint);
                    bitmapPaint.setShader(null);
                }
            }
        }
    }
}
