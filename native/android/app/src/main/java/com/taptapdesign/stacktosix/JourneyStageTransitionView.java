package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ThreadLocalRandom;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** One finite rendering of the release Journey Stage number and scene. */
final class JourneyStageTransitionView extends View {
    private static final int RECORD = 10;
    static { System.loadLibrary("StackToSixAndroidRuntime"); }
    private static native String buildFrames(double width, double height, double glyphWidth, long seed,
                                             int board, int variation);

    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint paper = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint digits = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF target = new RectF();
    private final RectF paperTarget = new RectF();
    private final Matrix perspective = new Matrix();
    private final Camera camera = new Camera();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final float density;
    private final float glyphWidth;
    private final long seed = ThreadLocalRandom.current().nextLong();
    private final String number;
    private final int board, variation;
    private FutureTask<Void> preparation;
    private Runnable onPrepared;
    private Scene scene;
    private boolean failed, retired, sceneEnded, suspended;
    private int hapticIndex, audioIndex;
    private float elapsed;
    private record Moment(float seconds, String group) {}
    private record Scene(Bitmap paper, Bitmap[] assets, float[][] frames, float[] haptics, Moment[] audio,
                         double fps, double duration) {}

    JourneyStageTransitionView(Context context, int board, boolean variation) {
        super(context);
        this.board = board;
        this.variation = variation ? 1 : 0;
        density = getResources().getDisplayMetrics().density;
        number = String.format(Locale.ROOT, "%02d", (board - 1) % 10 + 1);
        setContentDescription(getResources().getString(R.string.journey_board_number, (board - 1) % 10 + 1));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        digits.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        digits.setFontFeatureSettings("tnum");
        digits.setTextAlign(Paint.Align.CENTER);
        digits.setTextSize(166);
        glyphWidth = digits.measureText("0");
        camera.setLocation(0, 0, -1000f / 72);
    }

    void whenPrepared(Runnable callback) {
        onPrepared = callback;
        deliverPrepared();
    }

    private void deliverPrepared() {
        if (retired || scene == null && !failed || onPrepared == null) return;
        Runnable callback = onPrepared;
        onPrepared = null;
        callback.run();
    }

    boolean hasScene() { return scene != null; }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (width <= 0 || height <= 0 || retired) return;
        paper.setShader(new LinearGradient(0, 0, 0, height, new int[]{0xfff3eee8, 0xfffcecdf, 0xfffcecdf},
                new float[]{0, .60f, 1}, Shader.TileMode.CLAMP));
        if (scene != null) {
            fitPaper();
            return;
        }
        if (preparation != null || failed) return;
        AssetManager assets = getContext().getAssets();
        preparation = new FutureTask<>(() -> {
            Scene prepared = load(assets, width / density, height / density);
            if (!Thread.currentThread().isInterrupted()) main.post(() -> {
                if (retired || !isAttachedToWindow()) return;
                preparation = null;
                scene = prepared;
                failed = scene == null;
                if (!failed) fitPaper();
                deliverPrepared();
            });
            return null;
        });
        new Thread(preparation, "journey-stage-transition").start();
    }

    private Scene load(AssetManager assets, double width, double height) {
        try {
            String manifest = buildFrames(width, height, glyphWidth, seed, board, variation);
            if (manifest == null) return null;
            JSONObject plan = new JSONObject(manifest);
            JSONArray paths = plan.getJSONArray("assets"), rows = plan.getJSONArray("frames");
            Bitmap[] images = new Bitmap[paths.length()];
            for (int i = 0; i < images.length; i++) {
                if (Thread.currentThread().isInterrupted()) return null;
                images[i] = decode(assets, paths.getString(i).substring(2));
            }
            float[][] frames = new float[rows.length()][];
            for (int row = 0; row < frames.length; row++) {
                if (Thread.currentThread().isInterrupted()) return null;
                JSONArray values = rows.getJSONArray(row);
                float[] frame = new float[values.length()];
                for (int column = 0; column < frame.length; column++) frame[column] = (float) values.getDouble(column);
                frames[row] = frame;
            }
            JSONArray contacts = plan.getJSONArray("haptics");
            float[] haptics = new float[contacts.length()];
            for (int i = 0; i < haptics.length; i++) haptics[i] = (float) contacts.getDouble(i);
            JSONArray cues = plan.getJSONArray("audio");
            Moment[] audio = new Moment[cues.length()];
            for (int i = 0; i < audio.length; i++) {
                JSONObject cue = cues.getJSONObject(i);
                audio[i] = new Moment((float) cue.getDouble("seconds"), cue.getString("group"));
            }
            return new Scene(decode(assets, "assets/paper-bg.png"), images, frames, haptics, audio,
                    plan.getDouble("fps"), plan.getDouble("duration"));
        } catch (IOException | JSONException failure) {
            Log.w("JourneyStageTransition", "Journey transition artwork could not be prepared", failure);
            return null;
        }
    }

    private static Bitmap decode(AssetManager assets, String path) throws IOException {
        try (InputStream input = assets.open(path)) {
            Bitmap image = BitmapFactory.decodeStream(input);
            if (image == null) throw new IOException("Unable to decode " + path);
            image.prepareToDraw();
            return image;
        }
    }

    private void fitPaper() {
        AppPaperSurface.fitTexture(paperTarget, scene.paper(), getWidth(), getHeight(), density);
    }

    ValueAnimator sceneMotion() {
        float[] contacts = scene.haptics();
        Moment[] audio = scene.audio();
        ValueAnimator track = ValueAnimator.ofFloat(0, (float) scene.duration());
        track.setInterpolator(new LinearInterpolator());
        track.setDuration((long)Math.ceil(scene.duration() * 1000));
        boolean haptics = getContext().getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getBoolean(ReleaseSettingsView.HAPTICS, true);
        track.addUpdateListener(value -> {
            elapsed = (float) value.getAnimatedValue();
            while (audioIndex < audio.length && elapsed >= audio[audioIndex].seconds()) {
                Moment cue = audio[audioIndex++];
                if (!suspended && elapsed - cue.seconds() < .18f) AndroidGameAudio.cue(this, cue.group());
            }
            while (hapticIndex < contacts.length && elapsed >= contacts[hapticIndex]) {
                if (haptics && !suspended && elapsed - contacts[hapticIndex] < .1f) {
                    performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                }
                hapticIndex++;
            }
            invalidate();
        });
        return track;
    }

    void holdPaper() {
        sceneEnded = true;
        if (scene != null) scene = new Scene(scene.paper(), null, null, null, null, 0, 0);
        invalidate();
    }

    void setForeground(boolean active) {
        suspended = !active;
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (!active && audio != null) audio.stopOwner(this);
    }

    @Override protected void onDraw(Canvas canvas) {
        Scene prepared = scene;
        if (prepared == null) return;
        float[] frame = sceneEnded ? null :
                prepared.frames()[Math.min(prepared.frames().length - 1, (int) (elapsed * prepared.fps()))];
        float remaining = 1 - Math.min(1, elapsed / .2f);
        int alpha = Math.round(255 * (1 - remaining * remaining * remaining));
        int save = alpha == 255 ? canvas.save() : canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), alpha);
        if (frame != null) canvas.translate(frame[0] * density, frame[1] * density);
        // Keep the paper opaque during the initial shake and the final board handoff.
        canvas.drawRect(-20 * density, -20 * density, getWidth() + 20 * density, getHeight() + 20 * density, paper);
        ink.setAlpha(255);
        canvas.drawBitmap(prepared.paper(), null, paperTarget, ink);
        canvas.drawColor(0x66f3eee8);
        if (frame != null) for (int i = 2; i + RECORD <= frame.length; i += RECORD) {
            drawSprite(canvas, prepared.assets(), frame, i);
        }
        canvas.restoreToCount(save);
    }

    private void drawSprite(Canvas canvas, Bitmap[] assets, float[] frame, int i) {
        float width = frame[i + 3], height = frame[i + 4];
        int alpha = Math.round(255 * Math.max(0, Math.min(1, frame[i + 6])));
        if (alpha == 0 || width == 0 || height == 0) return;
        int asset = (int) frame[i];
        int save = canvas.save();
        canvas.translate(frame[i + 1] * density, frame[i + 2] * density);
        canvas.rotate(frame[i + 5]);
        if (asset < 0) {
            float size = height * density;
            camera.save();
            camera.translate(0, 0, frame[i + 9] * density / 72);
            camera.rotateX(frame[i + 7]);
            camera.rotateY(frame[i + 8]);
            camera.getMatrix(perspective);
            camera.restore();
            canvas.concat(perspective);
            digits.setTextSize(size);
            digits.setColor(Color.rgb(231, 116, 73));
            digits.setAlpha(alpha);
            canvas.drawText(number, -asset - 1, -asset, 0, -(digits.ascent() + digits.descent()) / 2, digits);
        } else {
            canvas.scale(Math.signum(width), Math.signum(height));
            canvas.skew((float) Math.tan(Math.toRadians(frame[i + 7])), 0);
            Bitmap bitmap = assets[asset];
            float fit = Math.min(Math.abs(width) * density / bitmap.getWidth(),
                    Math.abs(height) * density / bitmap.getHeight());
            float x = bitmap.getWidth() * fit / 2, y = bitmap.getHeight() * fit / 2;
            target.set(-x, -y, x, y);
            ink.setAlpha(alpha);
            canvas.drawBitmap(bitmap, null, target, ink);
        }
        canvas.restoreToCount(save);
    }

    @Override protected void onDetachedFromWindow() {
        retired = true;
        if (preparation != null) preparation.cancel(true);
        preparation = null;
        main.removeCallbacksAndMessages(null);
        onPrepared = null;
        scene = null;
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.stopOwner(this);
        super.onDetachedFromWindow();
    }
}
