package com.taptapdesign.stacktosix;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Base64;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Paints the original Fish bubble source behind the swimmer on the existing finale clock. */
final class BoardFishBubbles {
    static final String ASSET = "assets/shop/fish/bubbly-fast.svg";
    private static final String ENCODED_WEBP = "data:image/webp;base64,";
    private static final String XLINK = "http://www.w3.org/1999/xlink";
    private static final int COUNT = 24;
    private static final double DURATION = 2.4;

    private static final class Bubble {
        int image = -1;
        BoardSvgTrack position, bodyAlpha, bodyScale, popAlpha, popScale;
        int color;
        float radius, ringStroke, ringOpacity, rayStroke;
        final List<float[]> rays = new ArrayList<>(5);

        boolean ready() {
            return image >= 0 && image < 8 && position != null && bodyAlpha != null && bodyScale != null
                    && popAlpha != null && popScale != null && radius > 0 && rays.size() == 5;
        }
    }

    private final Bitmap[] bitmaps;
    private final List<Bubble> bubbles;
    private final RectF bodyBounds = new RectF(-50, -50, 50, 50);

    private BoardFishBubbles(Bitmap[] bitmaps, List<Bubble> bubbles) {
        this.bitmaps = bitmaps;
        this.bubbles = bubbles;
    }

    static BoardFishBubbles load(AssetManager assets) {
        Bitmap[] images = new Bitmap[8];
        List<Bubble> bubbles = new ArrayList<>(COUNT);
        XmlPullParser xml = Xml.newPullParser();
        try (InputStream source = assets.open(ASSET)) {
            xml.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
            xml.setInput(source, null);
            Bubble bubble = null;
            boolean pop = false;
            for (int event = xml.next(); event != XmlPullParser.END_DOCUMENT; event = xml.next()) {
                if (Thread.currentThread().isInterrupted()) return null;
                if (event != XmlPullParser.START_TAG) continue;
                String name = xml.getName();
                int depth = xml.getDepth();
                if (depth == 3 && "image".equals(name)) {
                    String href = reference(xml);
                    int index = textureIndex(required(xml, "id"));
                    if (!href.startsWith(ENCODED_WEBP)) return null;
                    byte[] bytes = Base64.decode(href.substring(ENCODED_WEBP.length()), Base64.DEFAULT);
                    Bitmap image = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (image == null) return null;
                    image.prepareToDraw();
                    images[index] = image;
                } else if (depth == 2 && "g".equals(name)) {
                    if (bubbles.size() >= COUNT) return null;
                    bubble = new Bubble();
                    bubbles.add(bubble);
                } else if (bubble != null) {
                    if (depth == 3 && "g".equals(name)) {
                        String stroke = xml.getAttributeValue(null, "stroke");
                        pop = stroke != null;
                        if (pop) {
                            bubble.color = Color.parseColor(stroke);
                            bubble.rayStroke = Float.parseFloat(required(xml, "stroke-width"));
                        }
                    } else if ("animateTransform".equals(name)) {
                        BoardSvgTrack track = BoardSvgTrack.read(xml, DURATION);
                        if (depth == 3) bubble.position = track;
                        else if (pop) bubble.popScale = track;
                        else bubble.bodyScale = track;
                    } else if ("animate".equals(name)) {
                        if (pop) bubble.popAlpha = BoardSvgTrack.read(xml, DURATION);
                        else bubble.bodyAlpha = BoardSvgTrack.read(xml, DURATION);
                    } else if ("use".equals(name)) {
                        bubble.image = textureIndex(reference(xml));
                    } else if ("circle".equals(name)) {
                        bubble.radius = Float.parseFloat(required(xml, "r"));
                        bubble.ringStroke = Float.parseFloat(required(xml, "stroke-width"));
                        bubble.ringOpacity = Float.parseFloat(required(xml, "opacity"));
                    } else if ("path".equals(name)) {
                        float[] ray = numbers(required(xml, "d").replace('M', ' ').replace('l', ' '));
                        if (ray.length != 4 || bubble.rays.size() >= 5) return null;
                        bubble.rays.add(ray);
                    }
                }
            }
        } catch (IOException | XmlPullParserException | IllegalArgumentException invalid) {
            return null;
        }
        if (bubbles.size() != COUNT || bubbles.stream().anyMatch(bubble -> !bubble.ready())) return null;
        for (Bitmap image : images) if (image == null) return null;
        return new BoardFishBubbles(images, bubbles);
    }

    void draw(Canvas canvas, Paint paint, double width, double height, double time) {
        double progress = time / DURATION;
        if (progress < 0 || progress >= .98) return;
        int saved = canvas.save();
        // The SVG already births the bubbles near its vertical midpoint.
        // Anchor that point to the viewport center and retain the upward drift.
        double drift = Math.max(520, height) * (.25 - .37875) * progress;
        double fit = Math.max(width / 450, height / 800);
        double sourceOriginInset = (410 - 400) * fit * 1.7;
        canvas.translate((float) (width / 2), (float) (height / 2 + drift - sourceOriginInset));
        canvas.scale(1.7f, 1.7f);
        canvas.clipRect((float) -width / 2, (float) -height / 2, (float) width / 2, (float) height / 2);
        canvas.scale((float) fit, (float) fit);
        canvas.translate(-225, -400);
        for (Bubble bubble : bubbles) {
            float alpha = bubble.bodyAlpha.sample(time, 0), flash = bubble.popAlpha.sample(time, 0);
            if (alpha <= 0 && flash <= 0) continue;
            int position = canvas.save();
            canvas.translate(bubble.position.sample(time, 0), bubble.position.sample(time, 1));
            if (alpha > 0) {
                int scaled = canvas.save();
                canvas.scale(bubble.bodyScale.sample(time, 0), bubble.bodyScale.sample(time, 1));
                paint.setAlpha(Math.round(alpha * 255));
                canvas.drawBitmap(bitmaps[bubble.image], null, bodyBounds, paint);
                canvas.restoreToCount(scaled);
            }
            if (flash > 0) {
                float scale = bubble.popScale.sample(time, 0);
                canvas.scale(scale, scale);
                paint.setColor(bubble.color);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(bubble.ringStroke);
                paint.setAlpha(Math.round(bubble.ringOpacity * flash * 255));
                canvas.drawCircle(0, 0, bubble.radius, paint);
                paint.setStrokeWidth(bubble.rayStroke);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setAlpha(Math.round(flash * 255));
                for (float[] ray : bubble.rays) {
                    canvas.drawLine(ray[0], ray[1], ray[0] + ray[2], ray[1] + ray[3], paint);
                }
                paint.setStrokeCap(Paint.Cap.BUTT);
                paint.setStyle(Paint.Style.FILL);
            }
            canvas.restoreToCount(position);
        }
        paint.setColor(Color.WHITE);
        paint.setAlpha(255);
        canvas.restoreToCount(saved);
    }

    private static int textureIndex(String id) {
        int offset = id.startsWith("#b") ? 2 : 1;
        int value = Integer.parseInt(id.substring(offset));
        if (value < 0 || value >= 8) throw new IllegalArgumentException("Unknown bubble texture");
        return value;
    }

    private static String reference(XmlPullParser xml) {
        String href = xml.getAttributeValue(null, "href");
        return href == null ? required(xml, XLINK, "href") : href;
    }

    private static String required(XmlPullParser xml, String name) { return required(xml, null, name); }

    private static String required(XmlPullParser xml, String namespace, String name) {
        String value = xml.getAttributeValue(namespace, name);
        if (value == null || value.isEmpty()) throw new IllegalArgumentException("Missing Fish artwork " + name);
        return value;
    }

    private static float[] numbers(String raw) {
        String[] parts = raw.trim().split("[; ,]+");
        float[] result = new float[parts.length];
        for (int i = 0; i < parts.length; i++) result[i] = Float.parseFloat(parts[i]);
        return result;
    }
}
