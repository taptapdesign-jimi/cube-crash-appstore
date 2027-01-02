package com.taptapdesign.stacktosix;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.SparseIntArray;
import android.view.View;

import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** One noninteractive foreground image over a mounted Journey board. */
final class JourneyBoardDecor extends View {
    private static final SparseIntArray FOREST_CHOICES = new SparseIntArray(10);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ThreadPoolExecutor DECODER = new ThreadPoolExecutor(0, 1, 1, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(), job -> new Thread(job, "journey-board-scenery"));

    private final String path;
    private final float density;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF target = new RectF();
    private JourneyBoardDecorPlan.Pose pose = JourneyBoardDecorPlan.entry(0);
    private Bitmap image;
    private Future<?> decode;
    private int epoch;
    private boolean decodeFailed;
    private Runnable onPrepared;

    JourneyBoardDecor(Context context, int board) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        int forest = 0;
        if (board <= 10) {
            forest = FOREST_CHOICES.get(board);
            if (forest == 0) {
                forest = ThreadLocalRandom.current().nextInt(1, 13);
                FOREST_CHOICES.put(board, forest);
            }
        }
        path = JourneyBoardDecorPlan.asset(board, forest, density > 1);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getWindowVisibility() == VISIBLE) prepare();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (!isAttachedToWindow()) return;
        if (visibility == VISIBLE) prepare();
        else cancelPreparation();
    }

    @Override protected void onDetachedFromWindow() {
        cancelPreparation();
        onPrepared = null;
        image = null;
        super.onDetachedFromWindow();
    }

    private void prepare() {
        if (image != null || decode != null || decodeFailed) return;
        int ticket = ++epoch;
        AssetManager assets = getContext().getAssets();
        String selected = path;
        WeakReference<JourneyBoardDecor> target = new WeakReference<>(this);
        decode = DECODER.submit(() -> {
            Bitmap bitmap = load(assets, selected);
            MAIN.post(() -> {
                JourneyBoardDecor owner = target.get();
                if (owner == null || owner.epoch != ticket || !owner.isAttachedToWindow()) return;
                owner.decode = null;
                owner.decodeFailed = bitmap == null;
                owner.image = bitmap;
                owner.invalidate();
                Runnable prepared = owner.onPrepared;
                owner.onPrepared = null;
                if (prepared != null) prepared.run();
            });
        });
    }

    private static Bitmap load(AssetManager assets, String path) {
        try (InputStream input = assets.open(path)) {
            Bitmap bitmap = BitmapFactory.decodeStream(input);
            if (bitmap != null) bitmap.prepareToDraw();
            return bitmap;
        } catch (IOException error) {
            Log.w("JourneyBoardDecor", "Could not read " + path, error);
            return null;
        }
    }

    private void cancelPreparation() {
        ++epoch;
        if (decode == null) return;
        decode.cancel(true);
        if (decode instanceof Runnable awaitingDecode) DECODER.remove(awaitingDecode);
        decode = null;
    }

    void whenPrepared(Runnable callback) {
        if (image != null || decodeFailed) callback.run();
        else onPrepared = callback;
    }

    void paintEntry(double seconds) {
        JourneyBoardDecorPlan.Pose next = JourneyBoardDecorPlan.entry(seconds);
        if (next.equals(pose)) return;
        pose = next;
        if (image != null) invalidate();
    }

    void paintClearedExit(float seconds) {
        float p = ClearedBoardDeparture.footerProgress(seconds);
        pose = new JourneyBoardDecorPlan.Pose(70 * p, 1 - .04f * p, 1 - .12f * p, 1 - p);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (image == null || pose.opacity() <= 0 || getWidth() <= 0) return;
        float width = getWidth();
        float height = width * image.getHeight() / image.getWidth();
        float viewportWidth = width / density;
        float viewportHeight = getHeight() / density;
        boolean tablet = viewportWidth >= 600 && viewportHeight >= 850 && viewportHeight > viewportWidth;
        float halfWidth = width * (float) pose.scaleX() / 2;
        float bottom = getHeight() + density + (tablet ? height * .10f : 0) + (float) pose.offsetY() * density;
        target.set(width / 2 - halfWidth, bottom - height * (float) pose.scaleY(),
                width / 2 + halfWidth, bottom);
        brush.setAlpha((int) Math.round(255 * pose.opacity()));
        canvas.drawBitmap(image, null, target, brush);
    }
}
