package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Log;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/** Paints the finite iOS World plans on the existing Android map idle frame. */
final class WorldAmbient implements AutoCloseable {
    interface ArtworkReader {
        Bitmap read(String asset, int width) throws IOException;
    }

    private record Frame(float time, float x, float y, float width, float height, float rotation,
                         float sx, float sy, float opacity, boolean behind, Bitmap image, Bitmap previous) {}

    private record Plan(int id, float duration, List<Frame> frames, float top, float bottom) {}

    private static final class Track {
        Plan plan;
        float age;
        int sample;
        boolean visible;

        Track(Plan plan) { this.plan = plan; }

        void replace(Plan next) {
            plan = next;
            age = 0;
            sample = 0;
            visible = false;
        }
    }

    private final int world;
    private final float scale;
    private final Map<String, Bitmap> artwork;
    private final NativeWorldLayout.AmbientSession session;
    private final Track[] tracks = new Track[10];
    private Layer rear, front;
    private long lastTime = -1;
    private long retryAt;
    private float lastShipTop = Float.NaN, lastShipBottom = Float.NaN;
    private boolean requesting, closed, shipVisible;

    WorldAmbient(int world, float scale, JSONArray initial, NativeWorldLayout.AmbientSession session,
                 ArtworkReader reader) throws IOException, JSONException {
        this.world = world;
        this.scale = scale;
        this.session = session;
        Map<String, Bitmap> images = new HashMap<>();
        String[] assets = switch (world) {
            case 1 -> numberedAssets("assets/shop/honey/bee", 7);
            case 2 -> numberedAssets("assets/shop/bottle/bottle animation pack/bubble", 6);
            default -> new String[]{"assets/journey assets/robo/ship1@2x.png"};
        };
        // Size against the maximum painted width of the corresponding plan.
        int wanted = Math.round((world == 1 ? 46 : world == 2 ? 128 : 75) * scale);
        for (String asset : assets) {
            Bitmap bitmap = reader.read(asset, wanted);
            if (bitmap == null) throw new IOException("Missing World ambient artwork: " + asset);
            images.put("./" + asset, bitmap);
        }
        artwork = Map.copyOf(images);
        for (Plan plan : parse(initial)) tracks[plan.id()] = new Track(plan);
    }

    private static String[] numberedAssets(String prefix, int count) {
        String[] paths = new String[count];
        for (int i = 0; i < count; i++) paths[i] = prefix + (i + 1) + ".png";
        return paths;
    }

    private List<Plan> parse(JSONArray plans) throws JSONException {
        List<Plan> parsed = new ArrayList<>(plans.length());
        for (int i = 0; i < plans.length(); i++) {
            JSONObject record = plans.getJSONObject(i);
            int id = record.getInt("id");
            float duration = (float) record.getDouble("duration");
            JSONArray rows = record.getJSONArray("frames");
            if (id < 0 || id >= tracks.length || duration <= 0 || rows.length() < 2) {
                throw new JSONException("Invalid World ambient plan");
            }
            List<Frame> frames = new ArrayList<>(rows.length());
            float top = Float.POSITIVE_INFINITY, bottom = Float.NEGATIVE_INFINITY;
            for (int j = 0; j < rows.length(); j++) {
                JSONObject row = rows.getJSONObject(j);
                float y = (float) row.getDouble("y"), width = (float) row.getDouble("width");
                float height = (float) row.optDouble("height", width);
                Bitmap image = artwork.get(row.getString("asset"));
                Bitmap previous = artwork.get(row.optString("previousAsset"));
                if (image == null) throw new JSONException("Unknown World ambient artwork");
                frames.add(new Frame((float) row.getDouble("time"), (float) row.getDouble("x"), y, width, height,
                        (float) row.getDouble("rotation"), (float) row.optDouble("scaleX", 1),
                        (float) row.optDouble("scaleY", 1), (float) row.getDouble(world == 1 ? "blend" : "opacity"),
                        row.getString("depth").equals("behind"), image, previous));
                top = Math.min(top, y - height);
                bottom = Math.max(bottom, y + 2 * height);
            }
            parsed.add(new Plan(id, duration, frames, top, bottom));
        }
        return parsed;
    }

    View rear(Context context) { rear = new Layer(context, true); return rear; }
    View front(Context context) { front = new Layer(context, false); return front; }

    void advance(long time, int scrollTop, int scrollBottom, ExecutorService preparation) {
        if (closed) return;
        float delta = lastTime < 0 ? 0 : Math.max(0, time - lastTime) / 1000f;
        lastTime = time;
        float top = scrollTop / scale, bottom = scrollBottom / scale;
        if (bottom <= top) return;
        float slack = world == 1 ? 180 : 80;
        boolean shipViewportMoved = world == 3 && (Float.isNaN(lastShipTop)
                || Math.abs(top - lastShipTop) > 24 || Math.abs(bottom - lastShipBottom) > 24);
        int renew = 0;
        boolean draw = false, shipsInView = false;
        for (Track track : tracks) {
            if (track == null) continue;
            Plan plan = track.plan;
            boolean inRange = plan.bottom() > top - slack && plan.top() < bottom + slack;
            boolean wasVisible = track.visible;
            track.visible = inRange && track.age < plan.duration();
            if (track.visible) {
                if (wasVisible) track.age = Math.min(plan.duration(), track.age + delta);
                List<Frame> frames = plan.frames();
                while (track.sample + 1 < frames.size() - 1
                        && frames.get(track.sample + 1).time() <= track.age) track.sample++;
            }
            if ((track.age >= plan.duration() && (inRange || world == 3)) || (!inRange && shipViewportMoved)) {
                renew |= 1 << plan.id();
            }
            draw |= track.visible;
            if (world == 3 && track.visible) {
                Frame a = plan.frames().get(track.sample);
                Frame b = plan.frames().get(track.sample + 1);
                float t = Math.max(0, Math.min(1, (track.age - a.time()) / (b.time() - a.time())));
                float x = mix(a.x(), b.x(), t), y = mix(a.y(), b.y(), t);
                float width = mix(a.width(), b.width(), t), height = mix(a.height(), b.height(), t);
                shipsInView |= mix(a.opacity(), b.opacity(), t) > .01f
                        && x < front.getWidth() / scale && x + width > 0 && y < bottom && y + height > top;
            }
        }
        setShipVisible(shipsInView);
        setLayersVisible(draw);
        if (draw) {
            if (rear.getAlpha() != 1) rear.setAlpha(1);
            if (front.getAlpha() != 1) front.setAlpha(1);
            rear.invalidate();
            front.invalidate();
        }
        if (renew != 0 && !requesting && time >= retryAt) {
            lastShipTop = top;
            lastShipBottom = bottom;
            renew(renew, top, bottom, preparation);
        }
    }

    private void renew(int mask, float top, float bottom, ExecutorService preparation) {
        requesting = true;
        preparation.execute(() -> {
            List<Plan> next = List.of();
            try {
                JSONArray rows = session.next(top, bottom, mask);
                if (rows != null) next = parse(rows);
            } catch (JSONException invalid) {
                Log.w("StackToSixWorld", "Invalid World ambient renewal", invalid);
            }
            List<Plan> result = next;
            front.getContext().getMainExecutor().execute(() -> {
                if (closed) return;
                requesting = false;
                retryAt = result.isEmpty() ? Math.max(0, lastTime) + 1000 : 0;
                for (Plan plan : result) {
                    if (tracks[plan.id()] != null) tracks[plan.id()].replace(plan);
                }
            });
        });
    }

    private void setLayersVisible(boolean visible) {
        int visibility = visible ? View.VISIBLE : View.INVISIBLE;
        if (front.getVisibility() != visibility) front.setVisibility(visibility);
        if (rear.getVisibility() != visibility) rear.setVisibility(visibility);
    }

    void fadeOut(List<Animator> transition) {
        lastTime = -1;
        if (front == null || front.getVisibility() != View.VISIBLE) return;
        transition.add(ReleaseMotion.fade(rear, false, 220, 0));
        transition.add(ReleaseMotion.fade(front, false, 220, 0));
    }

    private void setShipVisible(boolean visible) {
        if (shipVisible == visible || front == null) return;
        shipVisible = visible;
        AndroidGameAudio audio = AndroidGameAudio.from(front);
        if (audio != null) audio.worldShipVisible(visible);
    }

    void park() {
        setShipVisible(false);
        lastTime = -1;
        retryAt = 0;
        if (front != null && rear != null) setLayersVisible(false);
        for (Track track : tracks) if (track != null) track.visible = false;
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        park();
        session.close();
    }

    private final class Layer extends View {
        private final boolean behind;
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF rect = new RectF();

        Layer(Context context, boolean behind) {
            super(context);
            this.behind = behind;
            setVisibility(INVISIBLE);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            int layer = canvas.save();
            canvas.scale(scale, scale);
            for (Track track : tracks) {
                if (track == null || !track.visible) continue;
                List<Frame> frames = track.plan.frames();
                Frame a = frames.get(track.sample), b = frames.get(track.sample + 1);
                float progress = Math.max(0, Math.min(1, (track.age - a.time()) / (b.time() - a.time())));
                float width = mix(a.width(), b.width(), progress), height = mix(a.height(), b.height(), progress);
                float x = mix(a.x(), b.x(), progress), y = mix(a.y(), b.y(), progress);
                int sprite = canvas.save();
                canvas.translate(x + width / 2, y + height / 2);
                canvas.rotate(mix(a.rotation(), b.rotation(), progress));
                canvas.scale(mix(a.sx(), b.sx(), progress), mix(a.sy(), b.sy(), progress));
                rect.set(-width / 2, -height / 2, width / 2, height / 2);
                draw(canvas, a.image(), mix(alpha(a, false), alpha(b, false), progress));
                if (a.previous() != null) {
                    draw(canvas, a.previous(), mix(alpha(a, true), alpha(b, true), progress));
                }
                canvas.restoreToCount(sprite);
            }
            canvas.restoreToCount(layer);
        }

        private float alpha(Frame frame, boolean previous) {
            if (frame.behind() != behind) return 0;
            return previous ? (frame.previous() == null ? 0 : 1 - frame.opacity()) : frame.opacity();
        }

        private void draw(Canvas canvas, Bitmap bitmap, float opacity) {
            int alpha = Math.round(255 * opacity);
            if (alpha <= 0) return;
            brush.setAlpha(alpha);
            canvas.drawBitmap(bitmap, null, rect, brush);
        }
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
}
