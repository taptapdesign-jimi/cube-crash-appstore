package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;

/** Non-interactive idle prompt from NativeEndgameHintCoordinator and its presentation graph. */
final class BoardIdleHintView extends View {
    private static final String[] MESSAGES = {
            "Stack it!", "Drag it!", "Move it!", "Knock knock", "Helloo?", "You home?",
            "Anybody?", "Wazzup?", "Tap tap", "Do it!", "Go go!", "Your move", "Come on",
            "Psst!", "Still there?", "Wake up!", "Nudge it", "Send it", "Boop!", "One more"
    };
    private static final int IDLE_MS = 10_000, VISIBLE_MS = 3_000, REPEAT_MS = 5_000;
    private static final LinearInterpolator LINEAR = new LinearInterpolator();

    private record Letter(String text, float size, float width, float baseline,
                          float bounce, float speed, float delay, float exitRotation) {}
    private record Cloud(int image, float width, float height, float x, float y, float rotation,
                         float scale, float delay, float wind, float drift, float windY) {}

    private final BooleanSupplier admitted;
    private final float density;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cloudInk = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF cloudBounds = new RectF();
    private final Runnable wake = this::showPrompt;
    private final Runnable hideStatic = () -> dismiss(true);
    private Bitmap[] images;
    private Letter[] letters;
    private Cloud[] clouds;
    private ValueAnimator animator;
    private boolean armed, exiting, staticPrompt;
    private int lastMessage = -1;
    private float textWidth, tilt, elapsed, exitElapsed;

    BoardIdleHintView(Context context, BooleanSupplier admitted) {
        super(context);
        this.admitted = admitted;
        density = getResources().getDisplayMetrics().density;
        ink.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        ink.setColor(0xffe77449);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(INVISIBLE);
    }

    static Bitmap[] loadClouds(Resources resources) {
        int[] assets = {R.drawable.cloud_middle, R.drawable.cloud_small,
                R.drawable.hub_cloud_small_left, R.drawable.cloud_left};
        Bitmap[] result = new Bitmap[assets.length];
        for (int i = 0; i < assets.length; i++) {
            if (Thread.currentThread().isInterrupted()) return null;
            result[i] = BitmapFactory.decodeResource(resources, assets[i]);
            if (result[i] == null) return null;
            result[i].prepareToDraw();
        }
        return result;
    }

    void setClouds(Bitmap[] bitmaps) {
        images = bitmaps;
    }

    void reconcile() {
        if (!admitted.getAsBoolean()) {
            clear();
        } else if (images != null && !armed && (letters == null || exiting)) {
            arm(IDLE_MS);
        }
    }

    void interact() {
        cancelWake();
        if (letters != null && !exiting) dismiss(false);
    }

    void clear() {
        cancelWake();
        removeCallbacks(hideStatic);
        cancelAnimation();
        finishPrompt();
    }

    private void arm(int delay) {
        armed = true;
        postDelayed(wake, delay);
    }

    private void cancelWake() {
        if (!armed) return;
        removeCallbacks(wake);
        armed = false;
    }

    private void showPrompt() {
        armed = false;
        if (!admitted.getAsBoolean() || images == null) return;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int choice = random.nextInt(MESSAGES.length);
        if (choice == lastMessage) choice = (choice + 1) % MESSAGES.length;
        lastMessage = choice;
        String message = MESSAGES[choice];
        prepareLetters(message, random);
        staticPrompt = !ValueAnimator.areAnimatorsEnabled();
        elapsed = exitElapsed = 0;
        exiting = false;
        setVisibility(VISIBLE);
        if (staticPrompt) {
            postDelayed(hideStatic, VISIBLE_MS);
        } else {
            prepareClouds(random);
            play(VISIBLE_MS, false, () -> dismiss(true));
        }
        invalidate();
    }

    private void prepareLetters(String message, ThreadLocalRandom random) {
        int count = message.length();
        float base = count >= 11 ? 58 : count >= 9 ? 64 : count >= 7 ? 72 : 80;
        letters = new Letter[count];
        textWidth = 0;
        tilt = (random.nextFloat() - .5f) * 30;
        for (int i=0; i<count; i++) {
            String text = message.substring(i, i + 1);
            float size = (text.equals(" ") ? 64
                    : base * (i % 2 == 0 ? 1.04f : .96f) * (.94f + random.nextFloat() * .12f)) * density;
            ink.setTextSize(size);
            float width = ink.measureText(text);
            letters[i] = new Letter(text, size, width, -(ink.ascent() + ink.descent()) / 2,
                    1.16f + random.nextFloat() * .06f, 540 + random.nextFloat() * 420,
                    random.nextFloat() * 250 + i * 30, 12 + random.nextFloat() * 8);
            textWidth += width - 4.2f * density;
        }
        textWidth += 4.2f * density;
    }

    private void prepareClouds(ThreadLocalRandom random) {
        float viewportWidth = Math.max(320, getWidth() / density);
        float viewportHeight = Math.max(520, getHeight() / density);
        float base = Math.min(240, Math.max(104, viewportWidth * .22f));
        float step = Math.max(18, base * .18f);
        clouds = new Cloud[5];
        for (int i=0; i<clouds.length; i++) {
            float boost = .95f + random.nextFloat() * .4f;
            float width = Math.round((base + i % 3 * step) * boost);
            float wind = 1032 * (.82f + random.nextFloat() * .36f);
            float windY = (random.nextFloat() * 2 - 1) * 10;
            float drift = viewportWidth * (.32f + random.nextFloat() * .3f);
            float x = Math.round((random.nextFloat() * 2 - 1) * Math.min(26, viewportWidth * .04f));
            float y = Math.round((random.nextFloat() * 2 - 1) * Math.min(90, viewportHeight * .15f));
            clouds[i] = new Cloud(i % 4, width * density, Math.round(width / 1.15f) * density,
                    x * density, y * density, (i % 5 - 2) * 5,
                    (.9f + i % 3 * .08f) * Math.min(1.1f, .98f + boost * .1f), i * 60, wind,
                    drift * density * (i % 2 == 0 ? -1 : 1), windY * density);
        }
    }

    private void dismiss(boolean repeat) {
        if (letters == null) return;
        if (repeat && admitted.getAsBoolean() && !armed) arm(REPEAT_MS);
        if (staticPrompt) {
            removeCallbacks(hideStatic);
            finishPrompt();
            return;
        }
        exiting = true;
        exitElapsed = 0;
        play(120 + (letters.length - 1) * 12, true, this::finishPrompt);
    }

    private void play(int duration, boolean exit, Runnable completed) {
        cancelAnimation();
        ValueAnimator next = ValueAnimator.ofFloat(0, duration);
        animator = next;
        next.setDuration(duration);
        next.setInterpolator(LINEAR);
        next.addUpdateListener(frame -> {
            if (exit) exitElapsed = (float) frame.getAnimatedValue();
            else elapsed = (float) frame.getAnimatedValue();
            invalidate();
        });
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (animator != animation) return;
                animator = null;
                completed.run();
            }
        });
        next.start();
    }

    private void cancelAnimation() {
        ValueAnimator previous = animator;
        animator = null;
        if (previous != null) previous.cancel();
    }

    private void finishPrompt() {
        letters = null;
        clouds = null;
        exiting = false;
        setVisibility(INVISIBLE);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (letters == null) return;
        float centerX = getWidth() / 2f, centerY = getHeight() / 2f;
        if (clouds != null) paintClouds(canvas, centerX, centerY);
        int group = canvas.save();
        canvas.rotate(tilt, centerX, centerY);
        float x = centerX - textWidth / 2f;
        for (int i=0; i<letters.length; i++) {
            Letter letter = letters[i];
            paintLetter(canvas, letter, i, x, centerY);
            x += letter.width() - 4.2f * density;
        }
        canvas.restoreToCount(group);
    }

    private void paintLetter(Canvas canvas, Letter letter, int index, float x, float y) {
        float local = elapsed - 300 - index * 50;
        if (!staticPrompt && local < 0) return;
        float scale = 1, opacity = 1, rx = 0, ry = 0, rotation = 0, depth = 0;
        if (!staticPrompt) {
            if (local < 300) {
                float p = ForestDragMotion.backOut(local / 300, 2);
                scale = 1.2f * p;
                opacity = ForestDragMotion.unit(p);
                rx = -5 * p;
                depth = 20 * p;
            } else if (local < 420) {
                float p = ForestDragMotion.cubicOut((local - 300) / 120);
                scale = 1.2f - .25f * p;
                rx = -5 * (1 - p);
                depth = 20 * (1 - p);
            } else if (local < 540) {
                scale = .95f + .05f * ForestDragMotion.backOut((local - 420) / 120, 1.5f);
            } else {
                float groupReady = 840 + (letters.length - 1) * 50 + letter.delay();
                float age = Math.max(0, elapsed - groupReady);
                float bounce = (age / letter.speed()) % 2;
                scale = 1 + (letter.bounce() - 1) * sine(bounce > 1 ? 2 - bounce : bounce);
            }
        }
        if (exiting) {
            float time = exitElapsed - index * 12;
            if (time >= 0 && time < 38) {
                float p = ForestDragMotion.cubicOut(time / 38);
                scale = ForestDragMotion.mix(scale, 1.1f, p);
                depth = ForestDragMotion.mix(depth, 30, p);
            } else if (time >= 38) {
                float t = ForestDragMotion.unit((time - 38) / 82);
                float p = t * t * t;
                scale = 1.1f * (1 - p);
                opacity *= 1 - p;
                rx = ForestDragMotion.mix(rx, 45, p);
                ry = 30 * p;
                rotation = letter.exitRotation() * p;
                depth = 30 - 130 * p;
            }
        }
        if (opacity <= 0 || scale <= 0) return;
        float center = x + letter.width() / 2;
        float projection = scale * 1000 / (1000 - depth);
        int glyph = canvas.save();
        canvas.rotate(rotation, center, y);
        canvas.scale(projection * (float) Math.cos(Math.toRadians(ry)),
                projection * (float) Math.cos(Math.toRadians(rx)), center, y);
        ink.setTextSize(letter.size());
        ink.setAlpha(Math.round(opacity * 255));
        canvas.drawText(letter.text(), x, y + letter.baseline(), ink);
        canvas.restoreToCount(glyph);
    }

    private void paintClouds(Canvas canvas, float centerX, float centerY) {
        for (int i=0; i<clouds.length; i++) {
            Cloud cloud = clouds[i];
            float age = elapsed + (exiting ? exitElapsed : 0) - cloud.delay();
            if (age <= 0 || age > 110 + cloud.wind() + 480) continue;
            float scale;
            float alpha;
            if (age < 340) {
                float p = ForestDragMotion.backOut(age / 340, 2.2f);
                scale = ForestDragMotion.mix(.12f, cloud.scale() * 1.22f, p);
                alpha = Math.min(1, .8f * p);
            } else {
                scale = ForestDragMotion.mix(cloud.scale() * 1.22f, cloud.scale(),
                        ForestDragMotion.cubicOut((age - 340) / 140));
                alpha = .8f;
            }
            float windAge = Math.min(age, 110 + cloud.wind());
            float x = centerX + cloud.x() + cloud.drift() * sine((windAge - 60) / cloud.wind());
            float y = centerY + cloud.y() + cloud.windY() * sine((windAge - 60) / (cloud.wind() * .55f));
            float bouncePeriod = 400 + i % 4 * 80;
            float bounceAge = Math.max(0, windAge - 500);
            if (bounceAge < bouncePeriod * 2) {
                y += (5 + i % 3 * 2) * density * (float) Math.sin(Math.PI * (bounceAge % bouncePeriod) / bouncePeriod);
            }
            float exit = age - 110 - cloud.wind();
            if (exit >= 0 && exit < 140) {
                scale = ForestDragMotion.mix(cloud.scale(), cloud.scale() * 1.14f,
                        ForestDragMotion.backOut(exit / 140, 2));
            } else if (exit >= 140) {
                float t = ForestDragMotion.unit((exit - 140) / 340);
                float p = t * t * (2.55f * t - 1.55f);
                scale = cloud.scale() * 1.14f * (1 - p);
                alpha = .8f * (1 - p);
            }
            Bitmap bitmap = images[cloud.image()];
            float fit = Math.min(cloud.width() / bitmap.getWidth(), cloud.height() / bitmap.getHeight()) * scale;
            float halfWidth = bitmap.getWidth() * fit / 2;
            float halfHeight = bitmap.getHeight() * fit / 2;
            cloudBounds.set(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight);
            cloudInk.setAlpha(Math.round(ForestDragMotion.unit(alpha) * 255));
            int saved = canvas.save();
            canvas.rotate(cloud.rotation(), x, y);
            canvas.drawBitmap(bitmap, null, cloudBounds, cloudInk);
            canvas.restoreToCount(saved);
        }
    }

    private static float sine(float phase) {
        return (float) ((1 - Math.cos(Math.PI * ForestDragMotion.unit(phase))) / 2);
    }

    @Override protected void onDetachedFromWindow() {
        clear();
        super.onDetachedFromWindow();
    }
}
