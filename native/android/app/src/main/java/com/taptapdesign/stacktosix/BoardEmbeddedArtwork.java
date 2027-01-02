package com.taptapdesign.stacktosix;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.Base64;
import android.util.Xml;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Composes the unchanged embedded image data used by the iOS atlas loaders. */
final class BoardEmbeddedArtwork {
    private static final String XLINK = "http://www.w3.org/1999/xlink";
    private static final String DATA = "data:image/webp;base64,";
    static final String[] CUBERO_IDS = {"p9", "p1", "p6", "p5", "p4", "p7", "p0"};

    private record Image(String id, Bitmap bitmap, float x, float y, float width, float height) {}

    private BoardEmbeddedArtwork() {}

    static Bitmap load(AssetManager assets, String path) {
        try {
            List<Image> images = readImages(assets, path);
            if (Thread.currentThread().isInterrupted()) return null;
            if ((path.equals(BoardKiteFinale.HERO) || path.equals(BoardKiteFinale.BACKGROUND)
                    || path.equals(BoardBalloonFinale.HERO)) && images.size() == 1) return images.get(0).bitmap();
            if (path.endsWith("coconut.svg")) return coconut(assets, images);
            if (path.endsWith("cubero-animation.svg")) return cubero(images, true);
            if (path.endsWith("cubero.svg")) return cubero(images, false);
            if (path.endsWith("fish.svg")) return fish(images);
            return bloob(images, path.endsWith("bloob ball.svg"));
        } catch (IOException | XmlPullParserException | JSONException | IllegalArgumentException ignored) {
            return null;
        }
    }

    private static List<Image> readImages(AssetManager assets, String path) throws IOException, XmlPullParserException {
        List<Image> result = new ArrayList<>();
        XmlPullParser parser = Xml.newPullParser();
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
        boolean kite = path.equals(BoardKiteFinale.HERO) || path.equals(BoardKiteFinale.BACKGROUND);
        try (InputStream input = assets.open(path)) {
            parser.setInput(input, null);
            int event;
            while (!Thread.currentThread().isInterrupted() && (event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event != XmlPullParser.START_TAG || !parser.getName().equals("image")) continue;
                String href = parser.getAttributeValue(null, "href");
                if (href == null) href = parser.getAttributeValue(XLINK, "href");
                if (href == null || !href.startsWith(DATA)) continue;
                byte[] raw = Base64.decode(href.substring(DATA.length()), Base64.DEFAULT);
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = kite ? 2 : 1;
                Bitmap image = BitmapFactory.decodeByteArray(raw, 0, raw.length, options);
                if (image == null) continue;
                result.add(new Image(parser.getAttributeValue(null, "id"), image,
                        attribute(parser, "x", 0), attribute(parser, "y", 0),
                        attribute(parser, "width", image.getWidth()), attribute(parser, "height", image.getHeight())));
            }
        }
        return result;
    }

    private static float attribute(XmlPullParser parser, String name, float fallback) {
        String value = parser.getAttributeValue(null, name);
        return value == null ? fallback : Float.parseFloat(value);
    }

    private static Map<String, Image> byID(List<Image> images) {
        Map<String, Image> result = new HashMap<>();
        for (Image image : images) result.put(image.id(), image);
        return result;
    }

    private static Bitmap cubero(List<Image> images, boolean collection) {
        if (images.size() != CUBERO_IDS.length) return null;
        Map<String, Image> ids = byID(images);
        Bitmap atlas = Bitmap.createBitmap(3360, 540, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(atlas);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        if (collection) {
            // Color calibration authored in the selected original Cubero SVG.
            paint.setColorFilter(new ColorMatrixColorFilter(new float[] {
                    1.04f, 0, 0, 0, .008f * 255,
                    0, 1.008f, 0, 0, .002f * 255,
                    0, 0, .94f, 0, 0,
                    0, 0, 0, 1, 0
            }));
        }
        RectF bounds = new RectF();
        for (int i = 0; i < CUBERO_IDS.length; i++) {
            Image item = ids.get(CUBERO_IDS[i]);
            if (item == null) return null;
            float left = i * 480 + item.x(), top = item.y() + 50;
            bounds.set(left, top, left + item.width(), top + item.height());
            canvas.drawBitmap(item.bitmap(), null, bounds, paint);
        }
        return atlas;
    }

    private static Bitmap bloob(List<Image> images, boolean orb) {
        int count = orb ? 32 : 40;
        if (images.size() != (orb ? 33 : 40)) return null;
        Map<String, Image> ids = byID(images);
        Image base = ids.get(null);
        if (orb && base == null) return null;
        Bitmap atlas = Bitmap.createBitmap(2048, count / 8 * 256, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(atlas);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        RectF bounds = new RectF();
        for (int i = 0; i < count; i++) {
            if (Thread.currentThread().isInterrupted()) return null;
            Image item = ids.get("f" + i);
            if (item == null) return null;
            int left = i % 8 * 256, top = i / 8 * 256;
            if (orb) {
                int saved = canvas.save();
                canvas.clipRect(left, top, left + 256, top + 256);
                bounds.set(left - 32, top - 32, left + 288, top + 288);
                canvas.drawBitmap(base.bitmap(), null, bounds, paint);
                bounds.set(left + 43, top + 65, left + 162.5f, top + 196);
                canvas.drawBitmap(item.bitmap(), null, bounds, paint);
                canvas.restoreToCount(saved);
            } else {
                bounds.set(left, top, left + 256, top + 256);
                canvas.drawBitmap(item.bitmap(), null, bounds, paint);
            }
        }
        return atlas;
    }

    private static Bitmap fish(List<Image> images) {
        if (images.size() != 1) return null;
        Bitmap strip = images.get(0).bitmap();
        if (strip.getWidth() != 16128 || strip.getHeight() != 224) return null;
        Bitmap atlas = Bitmap.createBitmap(224 * 9, 224 * 8, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(atlas);
        Rect source = new Rect();
        Rect destination = new Rect();
        for (int i = 0; i < 72; i++) {
            if (Thread.currentThread().isInterrupted()) return null;
            int x = i % 9 * 224, y = i / 9 * 224;
            source.set(i * 224, 0, (i + 1) * 224, 224);
            destination.set(x, y, x + 224, y + 224);
            canvas.drawBitmap(strip, source, destination, null);
        }
        return atlas;
    }

    private static Bitmap coconut(AssetManager assets, List<Image> images) throws IOException, JSONException {
        if (images.size() != 26) return null;
        StringBuilder json = new StringBuilder();
        try (InputStreamReader input = new InputStreamReader(assets.open("coconut-poses.json"), StandardCharsets.UTF_8)) {
            char[] chars = new char[4096];
            int count;
            while ((count = input.read(chars)) != -1) json.append(chars, 0, count);
        }
        JSONArray frames = new JSONArray(json.toString());
        if (frames.length() != 128) return null;
        Bitmap atlas = Bitmap.createBitmap(1536, 3072, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(atlas);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        RectF bounds = new RectF();
        Matrix matrix = new Matrix();
        float[] values = {1, 0, 0, 0, 1, 0, 0, 0, 1};
        for (int i = 0; i < frames.length(); i++) {
            if (Thread.currentThread().isInterrupted()) return null;
            int cell = canvas.save();
            canvas.translate(i % 8 * 192, i / 8 * 192);
            canvas.clipRect(0, 0, 192, 192);
            canvas.scale(.3f, .3f);
            JSONArray layers = frames.getJSONArray(i);
            for (int j = 0; j < layers.length(); j++) {
                JSONArray layer = layers.getJSONArray(j);
                int image = canvas.save();
                float x = (float) layer.getDouble(1), y = (float) layer.getDouble(2);
                bounds.set(x, y, x + (float) layer.getDouble(3), y + (float) layer.getDouble(4));
                values[0] = (float) layer.getDouble(5);
                values[3] = (float) layer.getDouble(6);
                values[1] = (float) layer.getDouble(7);
                values[4] = (float) layer.getDouble(8);
                values[2] = (float) layer.getDouble(9);
                values[5] = (float) layer.getDouble(10);
                matrix.setValues(values);
                canvas.concat(matrix);
                paint.setAlpha(Math.round((float) layer.getDouble(11) * 255));
                canvas.drawBitmap(images.get(layer.getInt(0)).bitmap(), null, bounds, paint);
                canvas.restoreToCount(image);
            }
            canvas.restoreToCount(cell);
        }
        return atlas;
    }
}
