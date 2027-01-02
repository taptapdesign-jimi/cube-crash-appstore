package com.taptapdesign.stacktosix;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Original reverse collapse and droplets; pixels always come from the already loaded Bloob sheet. */
final class BoardBloobReverse {
    static final String ASSET = "assets/shop/bloob/bloob reverse.svg";
    static final double DURATION = 1.333333333;
    static final double BURST_OFFSET = DURATION * .55;
    static final double BODY_CYCLE = 1.090577307;
    private static final int DROP_COUNT = 20;
    private static final float[] GLOW_RADII = {48, 30, 14, 6};
    private static final int[] GLOW_COLORS = {0x9e06f4ff, 0xd158eefa, 0xf299fcff, 0xfaf0ffff};

    private static final class Drop {
        BoardSvgTrack position, rotation, scale, alpha;
        int frame = -1;

        boolean ready() { return position != null && rotation != null && scale != null && alpha != null
                && frame >= 0 && frame < 40; }
    }

    private final BoardSvgTrack collapse, opacity;
    private final List<Drop> drops;
    private final Rect source = new Rect();
    private final RectF target = new RectF(-320, -320, 320, 320);

    private BoardBloobReverse(BoardSvgTrack collapse, BoardSvgTrack opacity, List<Drop> drops) {
        this.collapse = collapse;
        this.opacity = opacity;
        this.drops = drops;
    }

    static BoardBloobReverse load(AssetManager assets) {
        BoardSvgTrack collapse = null, opacity = null;
        List<Drop> drops = new ArrayList<>(DROP_COUNT);
        XmlPullParser xml = Xml.newPullParser();
        try (InputStream input = assets.open(ASSET)) {
            xml.setInput(input, null);
            boolean group = false;
            Drop drop = null;
            for (int event = xml.next(); event != XmlPullParser.END_DOCUMENT; event = xml.next()) {
                if (Thread.currentThread().isInterrupted()) return null;
                if (event != XmlPullParser.START_TAG) continue;
                String name = xml.getName();
                int depth = xml.getDepth();
                if (depth == 2 && "g".equals(name)) {
                    group = "translate(320 320)".equals(xml.getAttributeValue(null, "transform"));
                } else if (group && depth == 3 && "g".equals(name)) {
                    drop = null;
                    if ("0".equals(xml.getAttributeValue(null, "opacity"))) {
                        if (drops.size() >= DROP_COUNT) return null;
                        drop = new Drop();
                        drops.add(drop);
                    }
                } else if (group && (drop == null ? depth == 4 : depth >= 4 && depth <= 6)
                        && "1.333333333s".equals(xml.getAttributeValue(null, "dur"))) {
                    if ("animateTransform".equals(name)) {
                        BoardSvgTrack track = BoardSvgTrack.read(xml, DURATION);
                        String type = xml.getAttributeValue(null, "type");
                        if (drop == null && "scale".equals(type)) collapse = track;
                        else if (drop != null) {
                            switch (type) {
                                case "translate" -> drop.position = track;
                                case "rotate" -> drop.rotation = track;
                                case "scale" -> drop.scale = track;
                                default -> { return null; }
                            }
                        }
                    } else if ("animate".equals(name) && "opacity".equals(xml.getAttributeValue(null, "attributeName"))) {
                        if (drop == null) opacity = BoardSvgTrack.read(xml, DURATION);
                        else drop.alpha = BoardSvgTrack.read(xml, DURATION);
                    }
                } else if (group && drop != null && depth == 7 && "use".equals(name)) {
                    String href = xml.getAttributeValue(null, "href");
                    if (href == null || !href.startsWith("#f")) return null;
                    drop.frame = Integer.parseInt(href.substring(2));
                }
            }
        } catch (IOException | XmlPullParserException | IllegalArgumentException invalid) {
            return null;
        }
        if (collapse == null || opacity == null || drops.size() != DROP_COUNT
                || drops.stream().anyMatch(drop -> !drop.ready())) return null;
        return new BoardBloobReverse(collapse, opacity, drops);
    }

    void draw(Canvas canvas, Paint paint, Bitmap atlas, int bodyFrame, double time, boolean glowing) {
        int body = canvas.save();
        canvas.scale(collapse.sample(time, 0), collapse.sample(time, 1));
        showFrame(canvas, paint, atlas, bodyFrame, opacity.sample(time, 0), glowing);
        canvas.restoreToCount(body);
        for (Drop drop : drops) {
            float alpha = drop.alpha.sample(time, 0);
            if (alpha <= 0) continue;
            int saved = canvas.save();
            canvas.translate(drop.position.sample(time, 0), drop.position.sample(time, 1));
            canvas.rotate(drop.rotation.sample(time, 0));
            canvas.scale(drop.scale.sample(time, 0), drop.scale.sample(time, 1));
            showFrame(canvas, paint, atlas, drop.frame, alpha, false);
            canvas.restoreToCount(saved);
        }
    }

    private void showFrame(Canvas canvas, Paint paint, Bitmap atlas, int frame, float alpha, boolean glowing) {
        if (alpha <= 0) return;
        int x = frame % 8 * 256, y = frame / 8 * 256;
        source.set(x, y, x + 256, y + 256);
        paint.setAlpha(Math.round(alpha * 255));
        if (glowing) {
            for (int i = 0; i < GLOW_RADII.length; i++) {
                paint.setShadowLayer(GLOW_RADII[i], 0, 0, GLOW_COLORS[i]);
                canvas.drawBitmap(atlas, source, target, paint);
            }
            paint.clearShadowLayer();
        }
        canvas.drawBitmap(atlas, source, target, paint);
        paint.setAlpha(255);
    }
}
