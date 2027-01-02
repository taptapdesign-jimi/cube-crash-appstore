package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.LinearInterpolator;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Cold-launch only. One prepared selected character and one finite visible timeline. */
@SuppressLint("ViewConstructor")
final class StudioIntroView extends View {
    private static final String ART = "assets/logo addons/";
    private static final String PRESENTS = "PRESENTS";
    private static final int PAPER = 0xfff3eee8;
    private static final int PAPER_BOTTOM = 0xfffcecdf;
    private static final int MAX_WEBP_BYTES = 8 * 1024 * 1024;
    private static final int DURATION_MS = (int) Math.round(1000 * StudioIntroMotion.DURATION);
    private static final int[] PAPER_COLORS = {PAPER, PAPER_BOTTOM, PAPER_BOTTOM};
    private static final float[] PAPER_STOPS = {0, .6f, 1};

    private record Prepared(Bitmap stillLogo, Bitmap stillCharacter, StudioIntroPlaque plaque,
                            Bitmap[] frames, int[] ends, double aspect) {
        Bitmap frame(double time) {
            if (frames.length == 0) return stillCharacter;
            int local = (int) (time * 1000) % ends[ends.length - 1];
            int i = java.util.Arrays.binarySearch(ends, local + 1);
            return frames[i < 0 ? -i - 1 : i];
        }
    }

    private record Puff(float x, float y, float dx, float dy, float radius, float aspect, float angle,
                        double delay, double rise, double travel, double hold, double fade, double alpha) {}

    private final AssetManager assets;
    private final Bitmap paper;
    private final float density;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint letter = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF target = new RectF();
    private final Camera camera = new Camera();
    private final StudioIntroMotion.Character character;
    private final float[] advances = new float[PRESENTS.length()];
    private final float captionWidth;
    private final Random visualRandom = new Random();
    private Runnable completion;
    private ValueAnimator clock;
    private Prepared prepared;
    private StudioIntroMotion.Layout layout;
    private LinearGradient background;
    private List<Puff> landing = List.of(), exiting = List.of();
    private double elapsed, exitPuffX;
    private boolean started, active;
    private volatile int audioGeneration;
    private int pendingAudioPreparations;
    private volatile boolean retired;

    StudioIntroView(Context context, Runnable completion) {
        super(context);
        this.completion = completion;
        assets = context.getAssets();
        paper = context.getDrawable(R.drawable.paper) instanceof BitmapDrawable drawable ? drawable.getBitmap() : null;
        density = getResources().getDisplayMetrics().density;
        character = StudioIntroMotion.CHARACTERS[visualRandom.nextInt(StudioIntroMotion.CHARACTERS.length)];
        setId(R.id.release_studio_intro);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setContentDescription(getResources().getString(R.string.studio_intro_accessibility));
        setClickable(true);
        letter.setTextAlign(Paint.Align.CENTER);
        letter.setTypeface(getResources().getFont(R.font.baloo_bold));
        letter.setTextSize(18);
        letter.setColor(0xffcf9373);
        float extent = 0;
        for (int i = 0; i < advances.length; i++) {
            advances[i] = letter.measureText(PRESENTS, i, i + 1);
            extent += advances[i];
        }
        captionWidth = extent + 1.08f * (advances.length - 1);
    }

    void start() {
        if (started || retired) return;
        started = true;
        worker.execute(() -> {
            Prepared media = prepare();
            if (!current()) return;
            main.post(() -> {
                if (retired || !isAttachedToWindow()) return;
                prepared = media;
                updateLayout();
                beginWhenReady();
            });
        });
    }

    int audioGeneration() {
        return audioGeneration;
    }

    boolean admitsAudio(int generation) {
        return !retired && active && audioGeneration == generation;
    }

    void prepareAudio(int generation, Runnable task) {
        if (retired) return;
        pendingAudioPreparations++;
        worker.execute(() -> {
            try {
                if (current() && audioGeneration == generation) task.run();
            } finally {
                getContext().getMainExecutor().execute(() -> {
                    pendingAudioPreparations--;
                    shutdownWorkerIfDrained();
                });
            }
        });
    }

    void releaseAudio(android.media.MediaPlayer player) {
        worker.execute(player::release);
    }

    private void shutdownWorkerIfDrained() {
        if (retired && pendingAudioPreparations == 0) worker.shutdown();
    }

    private boolean current() {
        return !retired && !Thread.currentThread().isInterrupted();
    }

    private Prepared prepare() {
        Bitmap logo = readBitmap(ART + "taplogo.png");
        StudioIntroPlaque plaque = StudioIntroPlaque.load(assets, this::current);
        Bitmap still = null;
        Bitmap[] frames = new Bitmap[0];
        int[] ends = new int[0];
        double aspect = 1;
        byte[] source = readBytes(ART + "optimized/" + character.key() + "-mobile.webp");
        StudioIntroWebp.Loop loop = source == null ? null : StudioIntroWebp.read(source, this::current);
        if (loop != null && current()) {
            aspect = (double) loop.height() / loop.width();
            List<Bitmap> decoded = new ArrayList<>(loop.frames().size());
            int[] timings = new int[loop.frames().size()];
            long allocation = 0;
            int end = 0;
            for (StudioIntroWebp.Frame frame : loop.frames()) {
                if (!current()) break;
                byte[] raw = loop.still(frame);
                Bitmap image = BitmapFactory.decodeByteArray(raw, 0, raw.length);
                if (image == null) break;
                if (image.getWidth() != loop.scaledWidth() || image.getHeight() != loop.scaledHeight()) {
                    Bitmap resized = Bitmap.createScaledBitmap(image, loop.scaledWidth(), loop.scaledHeight(), true);
                    if (resized != image) image.recycle();
                    image = resized;
                }
                allocation += image.getAllocationByteCount();
                if (allocation > StudioIntroWebp.MEMORY_BUDGET) {
                    image.recycle();
                    break;
                }
                end += frame.durationMs();
                timings[decoded.size()] = end;
                decoded.add(image);
            }
            if (decoded.size() == loop.frames().size() && current()) {
                frames = decoded.toArray(new Bitmap[0]);
                ends = timings;
            } else {
                if (current() && !decoded.isEmpty()) still = decoded.remove(0);
                for (Bitmap frame : decoded) frame.recycle();
            }
        }
        if (current() && frames.length == 0 && still == null) {
            still = readBitmap(ART + character.still() + ".png");
            if (still != null) aspect = (double) still.getHeight() / still.getWidth();
        }
        Prepared media = new Prepared(logo, still, plaque, frames, ends, aspect);
        if (current()) {
            if (paper != null) paper.prepareToDraw();
            if (plaque != null) plaque.prepareToDraw();
            else if (logo != null) logo.prepareToDraw();
            Bitmap previous = null;
            // Prepare the first visible part of the selected loop. Later frames
            // keep their original cache and duration behavior.
            for (int i = 0; i < 5; i++) {
                Bitmap initial = media.frame(StudioIntroMotion.CHARACTER_ENTRY + i * .04);
                if (initial != null && initial != previous) initial.prepareToDraw();
                previous = initial;
            }
        }
        return media;
    }

    private Bitmap readBitmap(String path) {
        if (!current()) return null;
        try (InputStream input = assets.open(path)) {
            return BitmapFactory.decodeStream(input);
        } catch (IOException ignored) {
            return null;
        }
    }

    private byte[] readBytes(String path) {
        if (!current()) return null;
        try (InputStream input = assets.open(path); ByteArrayOutputStream result = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16384];
            int count;
            while (current() && (count = input.read(buffer)) != -1) {
                if (result.size() + count > MAX_WEBP_BYTES) return null;
                result.write(buffer, 0, count);
            }
            return current() ? result.toByteArray() : null;
        } catch (IOException ignored) {
            return null;
        }
    }

    void setActive(boolean value) {
        if (retired || active == value) return;
        active = value;
        if (!active) audioGeneration++;
        if (clock == null) {
            if (active) beginWhenReady();
        } else if (active) {
            if (prepared != null && prepared.plaque() != null) StudioLogoSound.schedule(this, elapsed);
            clock.resume();
        } else {
            clock.pause();
            AndroidGameAudio audio = AndroidGameAudio.from(this);
            if (audio != null) audio.stopOwner(this);
        }
    }

    private void beginWhenReady() {
        if (retired || !active || prepared == null || layout == null || clock != null || !isAttachedToWindow()) return;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            finish();
            return;
        }
        ValueAnimator owner = ValueAnimator.ofFloat(0, (float) StudioIntroMotion.DURATION);
        clock = owner;
        owner.setDuration(DURATION_MS);
        owner.setInterpolator(new LinearInterpolator());
        owner.addUpdateListener(value -> {
            elapsed = (float) value.getAnimatedValue();
            invalidate();
        });
        owner.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (clock == animation) finish();
            }
        });
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.studioIntro(this, character.key());
        if (prepared.plaque() != null) StudioLogoSound.schedule(this, 0);
        owner.start();
    }

    void finish() {
        if (retired) return;
        Runnable done = completion;
        close();
        if (done != null) done.run();
    }

    void close() {
        if (retired) return;
        retired = true;
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.stopOwner(this);
        shutdownWorkerIfDrained();
        main.removeCallbacksAndMessages(null);
        ValueAnimator owner = clock;
        clock = null;
        if (owner != null) {
            owner.removeAllUpdateListeners();
            owner.removeAllListeners();
            owner.cancel();
        }
        prepared = null;
        completion = null;
        landing = exiting = List.of();
    }

    @Override protected void onDetachedFromWindow() {
        close();
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (height > 0) background = new LinearGradient(0, 0, 0, height, PAPER_COLORS, PAPER_STOPS, Shader.TileMode.CLAMP);
        updateLayout();
        beginWhenReady();
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        WindowInsets result = super.onApplyWindowInsets(insets);
        updateLayout();
        return result;
    }

    @SuppressWarnings("deprecation") private void updateLayout() {
        if (getWidth() <= 0 || getHeight() <= 0 || prepared == null) return;
        float left = 0, top = 0, right = 0, bottom = 0;
        WindowInsets insets = getRootWindowInsets();
        if (insets != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            var bars = insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars());
            left = bars.left / density;
            top = bars.top / density;
            right = bars.right / density;
            bottom = bars.bottom / density;
        } else if (insets != null) {
            left = insets.getStableInsetLeft() / density;
            top = insets.getStableInsetTop() / density;
            right = insets.getStableInsetRight() / density;
            bottom = insets.getStableInsetBottom() / density;
        }
        double logoAspect = prepared.stillLogo() == null ? .5 : (double) prepared.stillLogo().getHeight() / prepared.stillLogo().getWidth();
        var next = StudioIntroMotion.Layout.make(getWidth() / density, getHeight() / density,
                left, top, right, bottom, logoAspect, prepared.aspect(), character);
        if (next.equals(layout)) return;
        layout = next;
        if (prepared.plaque() != null) {
            float width = (float) (layout.width() * .52 * 1.4);
            landing = smoke(width);
            exiting = smoke(width);
            exitPuffX = (visualRandom.nextDouble() - .5) * .2 * layout.width();
        }
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        brush.setShader(background);
        brush.setColor(PAPER);
        canvas.drawRect(0, 0, getWidth(), getHeight(), brush);
        brush.setShader(null);
        if (paper != null) {
            AppPaperSurface.fitTexture(target, paper, getWidth(), getHeight(), density);
            canvas.drawBitmap(paper, null, target, brush);
            brush.setColor(0x66f3eee8);
            canvas.drawRect(0, 0, getWidth(), getHeight(), brush);
        }
        if (clock == null || prepared == null || layout == null) return;
        int saved = canvas.save();
        canvas.scale(density, density);
        canvas.translate((float) layout.offsetX(), (float) layout.offsetY());
        canvas.scale((float) layout.projection(), (float) layout.projection());
        if (prepared.plaque() == null) drawFallbackLogo(canvas);
        else drawPlaque(canvas);
        drawCharacter(canvas);
        canvas.restoreToCount(saved);
    }

    private void drawFallbackLogo(Canvas canvas) {
        Bitmap logo = prepared.stillLogo();
        if (logo == null) return;
        double x = layout.width() / 2, y = layout.logoTop() + (layout.logoHeight() + 29) / 2;
        float alpha = (float) StudioIntroMotion.unit(elapsed / .45);
        float scale = (float) StudioIntroMotion.fallbackLogoScale(elapsed);
        int saved = canvas.save();
        canvas.scale(scale, scale, (float) x, (float) y);
        image(canvas, logo, x, layout.logoTop() + layout.logoHeight() / 2, layout.logoWidth(), layout.logoHeight(), alpha);
        drawCaption(canvas, layout.logoTop() + layout.logoHeight() + 21.5, 0, alpha);
        canvas.restoreToCount(saved);
    }

    private void drawPlaque(Canvas canvas) {
        double canvasWidth = layout.width();
        double scale = canvasWidth / 800.0;
        double smokeY = -44 + canvasWidth * 619 / 800 - 20 / Math.max(.01, layout.projection());
        drawSmoke(canvas, landing, elapsed - StudioIntroMotion.logoTime(.84), canvasWidth / 2, smokeY);
        drawSmoke(canvas, exiting, elapsed - (StudioIntroMotion.logoTime(3.56) - .30), canvasWidth / 2 + exitPuffX, smokeY);
        int saved = canvas.save();
        canvas.translate(0, -44);
        canvas.scale((float) scale, (float) scale);
        prepared.plaque().ropes(canvas, elapsed, false, 255);
        prepared.plaque().movePlaque(canvas, elapsed, false);
        prepared.plaque().draw(canvas, elapsed, false, 255);
        canvas.scale((float) (1 / scale), (float) (1 / scale));
        drawCaption(canvas, canvasWidth * 619 / 800 + 21.5, scale, 1);
        canvas.restoreToCount(saved);
    }

    private void drawCaption(Canvas canvas, double y, double plaqueScale, float alpha) {
        float x = ((float) layout.width() - captionWidth) / 2;
        for (int i = 0; i < advances.length; i++) {
            float center = x + advances[i] / 2;
            var glyph = StudioIntroMotion.glyph(elapsed, i);
            if (glyph.alpha() > 0) {
                double curve = plaqueScale == 0 ? 0 : (center - layout.width() / 2) / Math.max(.001, 100 * plaqueScale);
                double rise = (8.091211 * curve + .524981 * curve * curve) * plaqueScale;
                double angle = plaqueScale == 0 ? 0 : Math.toDegrees(Math.atan((8.091211 + 1.049962 * curve) / 100));
                int saved = canvas.save();
                canvas.translate(center, (float) (y + rise));
                canvas.rotate((float) angle);
                camera.save();
                camera.setLocation(0, 0, (float) (-1000.0 / 72));
                camera.translate(0, 0, (float) -glyph.depth());
                camera.rotateY((float) glyph.tiltY());
                camera.rotateX((float) glyph.tiltX());
                camera.applyToCanvas(canvas);
                camera.restore();
                canvas.scale((float) glyph.scale(), (float) glyph.scale());
                letter.setAlpha((int) Math.round(204 * alpha * StudioIntroMotion.unit(glyph.alpha())));
                canvas.drawText(PRESENTS, i, i + 1, 0, -(letter.ascent() + letter.descent()) / 2, letter);
                canvas.restoreToCount(saved);
            }
            x += advances[i] + 1.08f;
        }
    }

    private void drawCharacter(Canvas canvas) {
        if (elapsed < StudioIntroMotion.CHARACTER_ENTRY || elapsed >= StudioIntroMotion.CHARACTER_END) return;
        Bitmap artwork = prepared.frame(elapsed);
        if (artwork == null) return;
        double scale = StudioIntroMotion.characterScale(elapsed, character.restScale());
        double width = layout.characterWidth() * scale, height = layout.characterHeight() * scale;
        double aspect = (double) artwork.getHeight() / artwork.getWidth();
        if (height < width * aspect) width = height / aspect;
        else height = width * aspect;
        float alpha = (float) StudioIntroMotion.unit((elapsed - StudioIntroMotion.CHARACTER_ENTRY) / .55);
        image(canvas, artwork, layout.characterX(), layout.characterY(), width, height, alpha);
    }

    private void image(Canvas canvas, Bitmap bitmap, double x, double y, double width, double height, float alpha) {
        if (alpha <= 0 || width <= 0 || height <= 0) return;
        target.set((float) (x - width / 2), (float) (y - height / 2), (float) (x + width / 2), (float) (y + height / 2));
        brush.setColor(Color.WHITE);
        brush.setAlpha(Math.round(alpha * 255));
        canvas.drawBitmap(bitmap, null, target, brush);
    }

    private List<Puff> smoke(float size) {
        int initial = Math.max(4, (int) Math.round((24 + visualRandom.nextDouble() * 8) * (1.55 + visualRandom.nextDouble() * .2) * .28));
        int count = (int) Math.round(Math.round(initial * .8) * 1.5);
        float height = 16 * 1.4f, inset = size * .02f;
        double baseAlpha = Math.min(1, (.68 + visualRandom.nextDouble() * .14) * 1.4) * .6;
        List<Puff> puffs = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int edge = i % 4;
            float min = Math.max(6, Math.round(size * .051f * .54f)), max = Math.max(18, Math.round(size * .24f * .54f));
            float radius = (min + visualRandom.nextFloat() * (max - min)) * .49f;
            boolean oval = visualRandom.nextFloat() < .62f;
            float aspect = oval ? .58f + visualRandom.nextFloat() * .84f : 1;
            float rotation = oval ? visualRandom.nextFloat() * 360 : 0;
            float alongX = inset + visualRandom.nextFloat() * Math.max(0, size - inset * 2);
            float alongY = inset + visualRandom.nextFloat() * Math.max(0, height - inset * 2);
            float x = edge == 1 ? size * .8f - inset : edge == 3 ? inset : alongX;
            float y = edge == 0 ? inset : edge == 2 ? height * .8f - inset : alongY;
            double direction = (edge - 1) * Math.PI / 2 + (visualRandom.nextDouble() - .5) * .9;
            double distance = size * (.15 + visualRandom.nextDouble() * .19) * .58;
            double rise = .018 + visualRandom.nextDouble() * .022, travel = .16 + visualRandom.nextDouble() * .12;
            double hold = .02 + visualRandom.nextDouble() * .03, fade = .08 + visualRandom.nextDouble() * .06;
            double delay = (i / Math.max(1, (int) Math.ceil(count / 4.0))) * .04 + visualRandom.nextDouble() * .018;
            double radial = Math.hypot((x - size / 2) / Math.max(1, size / 2), (y - height / 2) / Math.max(1, height / 2));
            double center = 1 - Math.min(1, radial / 1.25);
            double alpha = Math.max(.3, Math.min(1, .34 + center * .64 + (visualRandom.nextDouble() - .5) * .16)) * baseAlpha;
            puffs.add(new Puff(x - size / 2, y - height / 2, (float) (Math.cos(direction) * distance),
                    (float) (Math.sin(direction) * distance), radius, aspect, rotation, delay, rise, travel, hold, fade, alpha));
        }
        return puffs;
    }

    private void drawSmoke(Canvas canvas, List<Puff> puffs, double age, double cx, double cy) {
        if (age <= 0 || age > .65) return;
        for (Puff puff : puffs) {
            double t = age - puff.delay();
            if (t <= 0 || t >= puff.rise() + puff.travel() + puff.hold() + puff.fade()) continue;
            double travel = StudioIntroMotion.unit((t - puff.rise()) / puff.travel());
            double alpha = puff.alpha() * StudioIntroMotion.unit(t / puff.rise())
                    * (1 - StudioIntroMotion.unit((t - puff.rise() - puff.travel() - puff.hold()) / puff.fade()));
            float x = (float) (cx + puff.x() + puff.dx() * travel);
            float y = (float) (cy + puff.y() + puff.dy() * travel);
            target.set(x - puff.radius(), y - puff.radius() * puff.aspect(), x + puff.radius(), y + puff.radius() * puff.aspect());
            brush.setColor(Color.WHITE);
            brush.setAlpha((int) Math.round(alpha * 255));
            int saved = canvas.save();
            canvas.rotate(puff.angle(), x, y);
            canvas.drawOval(target, brush);
            canvas.restoreToCount(saved);
        }
    }
}
