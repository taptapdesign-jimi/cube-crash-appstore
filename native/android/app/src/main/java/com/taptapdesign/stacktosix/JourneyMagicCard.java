package com.taptapdesign.stacktosix;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.Base64;
import android.util.Log;
import android.util.Xml;
import android.view.View;
import android.view.animation.PathInterpolator;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Native Canvas playback for the bounded vocabulary of the authored reward SVG. */
final class JourneyMagicCard extends View {
    private static final String ASSET = "assets/animations/sand/magic-card-reveal.svg";
    private static final float DURATION_MS = 1866.66667f;
    static final int LEAD_MS = 160;
    static final int OPEN_MS = 580;
    static final int HOLD_MS = 1353;
    private static final float BRIGHTNESS = .145f;
    static final ColorMatrixColorFilter LIFT = new ColorMatrixColorFilter(new float[]{
            1 - BRIGHTNESS, 0, 0, 0, 255 * BRIGHTNESS,
            0, 1 - BRIGHTNESS, 0, 0, 255 * BRIGHTNESS,
            0, 0, 1 - BRIGHTNESS, 0, 255 * BRIGHTNESS,
            0, 0, 0, 1, 0
    });

    static final class Source {
        private final Node root;
        private Source(Node root) { this.root = root; }
    }

    private record Track(float[] times, float[][] values, boolean discrete, PathInterpolator[] curves) {
        float value(float time, int component) {
            int index = 0;
            while (index < times.length - 1 && time >= times[index + 1]) index++;
            float[] from = values[index];
            float first = from[Math.min(component, from.length - 1)];
            if (discrete || index == times.length - 1) return first;
            float fraction = (time - times[index]) / (times[index + 1] - times[index]);
            if (curves != null) fraction = curves[index].getInterpolation(fraction);
            float[] to = values[index + 1];
            return first + (to[Math.min(component, to.length - 1)] - first) * fraction;
        }
    }

    private static final class Node {
        final List<Node> children = new ArrayList<>();
        Track opacity, translate, scale, rotate, centerX, centerY, radius;
        float alpha = 1, x, y, r, strokeWidth;
        int fill, stroke;
        boolean smoke;
        RectF rectangle;
        Bitmap image;
        Path path;
    }

    static Source prepare(Context context) {
        AssetManager assets = context.getAssets();
        try (InputStream stream = assets.open(ASSET)) {
            XmlPullParser parser = Xml.newPullParser();
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
            parser.setInput(stream, "UTF-8");
            parser.nextTag();
            if (!"svg".equals(parser.getName()) || !"0 0 600 820".equals(attr(parser, "viewBox")))
                throw new IllegalArgumentException("Unexpected reward SVG canvas");
            int[] counts = new int[2];
            Node root = readNode(parser, context, counts);
            if (counts[1] != 9) throw new IllegalArgumentException("Expected nine reward poses");
            return new Source(root);
        } catch (Exception failure) {
            if (!Thread.currentThread().isInterrupted()) Log.e("JourneyMagicCard", "Could not prepare authored reward card", failure);
            return null;
        }
    }

    private static Node readNode(XmlPullParser p, Context context, int[] counts) throws Exception {
        if (Thread.currentThread().isInterrupted() || ++counts[0] > 600)
            throw new IllegalStateException("Reward SVG preparation retired or exceeds its node budget");
        Node node = new Node();
        String tag = p.getName();
        node.alpha = number(p, "opacity", 1);
        switch (tag) {
            case "g", "svg" -> {
                String transform = attr(p, "transform");
                if (transform != null) {
                    float[] position = numbers(transform.substring(10, transform.length() - 1));
                    node.x = position[0];
                    node.y = position[1];
                }
            }
            case "image" -> {
                String href = attr(p, "href");
                String prefix = "data:image/webp;base64,";
                if (++counts[1] > 9 || href == null || !href.startsWith(prefix))
                    throw new IllegalArgumentException("Unexpected reward image");
                byte[] bytes = Base64.decode(href.substring(prefix.length()), Base64.DEFAULT);
                if (counts[1] == 9) {
                    var options = new BitmapFactory.Options();
                    options.inScaled = false;
                    node.image = BitmapFactory.decodeResource(context.getResources(), R.drawable.result_reward_cover, options);
                } else {
                    node.image = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                }
                if (node.image == null) throw new IllegalArgumentException("Unreadable reward image");
                node.image.prepareToDraw();
                float x = number(p, "x", 0), y = number(p, "y", 0);
                node.rectangle = new RectF(x, y, x + number(p, "width", 0), y + number(p, "height", 0));
            }
            case "circle" -> {
                node.x = number(p, "cx", 0);
                node.y = number(p, "cy", 0);
                node.r = number(p, "r", 0);
                String fill = attr(p, "fill");
                node.smoke = "url(#smoke)".equals(fill);
                if (!node.smoke) node.fill = color(fill);
            }
            case "path" -> {
                node.path = polygon(attr(p, "d"));
                node.fill = color(attr(p, "fill"));
                node.stroke = color(attr(p, "stroke"));
                node.strokeWidth = number(p, "stroke-width", 0);
            }
            default -> throw new IllegalArgumentException("Unexpected reward node: " + tag);
        }
        while (p.next() != XmlPullParser.END_TAG) {
            if (p.getEventType() != XmlPullParser.START_TAG) continue;
            switch (p.getName()) {
                case "title", "desc", "defs" -> skip(p);
                case "animate", "animateTransform" -> {
                    String property = attr(p, "attributeName");
                    if ("transform".equals(property)) property = attr(p, "type");
                    Track track = readTrack(p);
                    switch (property) {
                        case "opacity" -> node.opacity = track;
                        case "translate" -> node.translate = track;
                        // The scale group inside the centered card rotor is replaced by the parent rebound.
                        case "scale" -> { if (p.getDepth() != 5) node.scale = track; }
                        case "rotate" -> node.rotate = track;
                        case "cx" -> node.centerX = track;
                        case "cy" -> node.centerY = track;
                        case "r" -> node.radius = track;
                        default -> throw new IllegalArgumentException("Unexpected reward animation: " + property);
                    }
                    skip(p);
                }
                default -> node.children.add(readNode(p, context, counts));
            }
        }
        return node;
    }

    private static void skip(XmlPullParser p) throws Exception {
        int depth = p.getDepth();
        do { p.next(); } while (p.getEventType() != XmlPullParser.END_TAG || p.getDepth() != depth);
    }

    private static Track readTrack(XmlPullParser p) {
        float[] times = numbers(attr(p, "keyTimes"));
        String[] parts = attr(p, "values").split(";");
        if (parts.length != times.length) throw new IllegalArgumentException("Mismatched reward keyframes");
        float[][] values = new float[parts.length][];
        for (int i = 0; i < parts.length; i++) values[i] = numbers(parts[i]);
        PathInterpolator[] curves = null;
        String splines = attr(p, "keySplines");
        if (splines != null) {
            String[] segments = splines.split(";");
            curves = new PathInterpolator[segments.length];
            for (int i = 0; i < segments.length; i++) {
                float[] c = numbers(segments[i]);
                curves[i] = new PathInterpolator(c[0], c[1], c[2], c[3]);
            }
        }
        return new Track(times, values, "discrete".equals(attr(p, "calcMode")), curves);
    }

    private static String attr(XmlPullParser p, String name) {
        for (int i = 0; i < p.getAttributeCount(); i++)
            if (name.equals(p.getAttributeName(i))) return p.getAttributeValue(i);
        return null;
    }

    private static float number(XmlPullParser p, String name, float fallback) {
        String value = attr(p, name);
        return value == null ? fallback : Float.parseFloat(value);
    }

    private static float[] numbers(String text) {
        String[] parts = text.trim().split("[ ,;]+");
        float[] values = new float[parts.length];
        for (int i = 0; i < parts.length; i++) values[i] = Float.parseFloat(parts[i]);
        return values;
    }

    private static Path polygon(String data) {
        String[] tokens = data.split(" ");
        Path path = new Path();
        for (int i = 0; i < tokens.length; ) {
            String command = tokens[i++];
            if ("Z".equals(command)) path.close();
            else {
                float x = Float.parseFloat(tokens[i++]), y = Float.parseFloat(tokens[i++]);
                if ("M".equals(command)) path.moveTo(x, y);
                else if ("L".equals(command)) path.lineTo(x, y);
                else throw new IllegalArgumentException("Unexpected reward path command");
            }
        }
        return path;
    }

    private static int color(String hex) {
        if (hex == null) return Color.TRANSPARENT;
        int color = Color.parseColor(hex);
        return Color.rgb(lift(Color.red(color)), lift(Color.green(color)), lift(Color.blue(color)));
    }

    private static int lift(int channel) { return Math.round(channel + (255 - channel) * BRIGHTNESS); }

    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix smokePose = new Matrix();
    private final RadialGradient smoke = new RadialGradient(0, 0, 1,
            new int[]{0xa6ecdcc4, 0x66d3c7b2, 0x00d3c7b2}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
    private Source source;
    private float cardCenterX, cardCenterY, cardScale, progress, rebound;

    JourneyMagicCard(Context context) {
        super(context);
        setVisibility(INVISIBLE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setSource(Source source) { this.source = source; }
    boolean isPrepared() { return source != null; }

    void setCardGeometry(float x, float y, float height) {
        cardCenterX = x;
        cardCenterY = y;
        cardScale = height / 650;
    }

    void paint(float milliseconds, float rebound) {
        progress = Math.min(HOLD_MS, Math.max(0, milliseconds)) / DURATION_MS;
        this.rebound = rebound;
        invalidate();
    }

    void retire() {
        setVisibility(INVISIBLE);
        source = null;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (source == null || cardScale <= 0) return;
        int saved = canvas.save();
        canvas.translate(cardCenterX, cardCenterY);
        canvas.scale(cardScale * rebound, cardScale * rebound);
        canvas.translate(-300, -410);
        draw(canvas, source.root, 1);
        canvas.restoreToCount(saved);
    }

    private void draw(Canvas canvas, Node node, float parentAlpha) {
        float alpha = parentAlpha * value(node.opacity, node.alpha);
        if (alpha <= 0) return;
        int saved = canvas.save();
        canvas.translate(value(node.centerX, node.x), value(node.centerY, node.y));
        if (node.translate != null)
            canvas.translate(node.translate.value(progress, 0), node.translate.value(progress, 1));
        if (node.rotate != null) canvas.rotate(value(node.rotate, 0));
        if (node.scale != null)
            canvas.scale(node.scale.value(progress, 0), node.scale.value(progress, 1));
        if (node.image != null) {
            ink.setColor(Color.WHITE);
            ink.setAlpha(Math.round(alpha * 255));
            ink.setColorFilter(LIFT);
            canvas.drawBitmap(node.image, null, node.rectangle, ink);
            ink.setColorFilter(null);
        } else if (node.path != null) {
            drawPath(canvas, node, alpha);
        } else if (node.smoke || node.fill != 0) {
            float radius = value(node.radius, node.r);
            if (radius > 0) {
                ink.setColor(node.smoke ? Color.WHITE : node.fill);
                ink.setAlpha(Math.round(alpha * 255));
                if (node.smoke) {
                    smokePose.setScale(radius, radius);
                    smoke.setLocalMatrix(smokePose);
                    ink.setShader(smoke);
                }
                canvas.drawCircle(0, 0, radius, ink);
                ink.setShader(null);
            }
        }
        for (Node child : node.children) draw(canvas, child, alpha);
        canvas.restoreToCount(saved);
    }

    private void drawPath(Canvas canvas, Node node, float alpha) {
        ink.setColor(node.fill);
        ink.setAlpha(Math.round(alpha * 255));
        canvas.drawPath(node.path, ink);
        if (node.strokeWidth > 0) {
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(node.strokeWidth);
            ink.setColor(node.stroke);
            ink.setAlpha(Math.round(alpha * 255));
            canvas.drawPath(node.path, ink);
            ink.setStyle(Paint.Style.FILL);
        }
    }

    private float value(Track track, float fallback) { return track == null ? fallback : track.value(progress, 0); }
}
