package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.concurrent.ThreadLocalRandom;

import static com.taptapdesign.stacktosix.JourneyStageCardMotion.backOut;
import static com.taptapdesign.stacktosix.JourneyStageCardMotion.clamp;
import static com.taptapdesign.stacktosix.JourneyStageCardMotion.mix;

/** Arcade round glyphs and the cloud backdrop, sampled from the round entry. */
final class ArcadeRoundCue extends FrameLayout {
    private static final float DIGIT_STAGGER = .30f;
    private static final float DIGIT_EXIT_STAGGER = .40f;
    private static final float HOLD = .30f;
    private static final PathInterpolator CLOUD_ENTER = new PathInterpolator(.175f, .885f, .32f, 1.275f);
    private static final PathInterpolator CLOUD_EXIT = new PathInterpolator(.60f, -.28f, .735f, .045f);
    private static final float[][] THUMB_SHAKE = {
            {-14, 5, -2.8f, .055f}, {13, -4, 2.6f, .055f}, {-10, 3, -2, .05f},
            {8, -2, 1.6f, .05f}, {-5, 1.5f, -1, .045f}, {3, -1, .6f, .045f}, {0, 0, 0, .12f}};
    private static final float[][] DIGIT_SHAKE = {
            {-18, 7, -.60f, .05f}, {16, -6, .60f, .055f}, {-13, 5, -.45f, .05f},
            {10, -4, .35f, .05f}, {-7, 3, -.25f, .045f}, {5, -2, .18f, .045f},
            {-3, 1, -.10f, .04f}, {0, 0, 0, .14f}};
    private record Cloud(Drawable artwork, float x, float y, float width,
                         float direction, float phase, float duration) {}
    private final FrameLayout glyphStage;
    private final TextView[] caption;
    private final TextView[] digits;
    private final float[] digitTilt;
    private final float[] captionExitTilt;
    private final TextView[] mode;
    private final Cloud[] clouds;
    private final int rearCloudCount;
    private static final float MODE_STAGGER = .12f;
    private static final float MODE_LETTER_DURATION = .74f;
    private final float density;
    private final float exitStart;
    private final float duration;
    private float cloudAge;
    private float cloudTop, cloudBottom;

    ArcadeRoundCue(Context context, String roundText) {
        this(context, roundText, "");
    }

    ArcadeRoundCue(Context context, String roundText, String modeTitle) {
        super(context);
        rearCloudCount = modeTitle.isEmpty() ? 5 : 13;
        clouds = new Cloud[modeTitle.isEmpty() ? 5 : 16];
        density = getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setContentDescription(modeTitle.isEmpty() ? roundText : modeTitle + ", " + roundText);
        String[] parts = roundText.split(" (?=[^ ]+$)", 2);
        String prefix = parts.length == 2 ? parts[0] : "";
        String number = parts[parts.length - 1];
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int[] art = {R.drawable.hub_cloud_forest_one, R.drawable.hub_cloud_forest_two,
                R.drawable.cloud_middle, R.drawable.hub_cloud_small_left,
                R.drawable.cloud_small, R.drawable.cloud_left};
        for (int i = 0; i < clouds.length; i++) {
            Drawable image = context.getDrawable(art[random.nextInt(art.length)]).mutate();
            ReleaseMotion.filter(image);
            boolean foreground = i >= rearCloudCount;
            image.setAlpha(Math.round(255 * (foreground ? .18f : .64f + random.nextFloat() * .18f)));
            float y = foreground ? .39f + random.nextFloat() * .23f : (i + random.nextFloat()) / rearCloudCount;
            clouds[i] = new Cloud(image, .06f + random.nextFloat() * .88f, y,
                    (i % 3 == 0 ? .66f : .30f) + random.nextFloat() * .22f,
                    i % 2 == 0 ? 1 : -1,
                    random.nextFloat() * 6.283185f, 9 * (.82f + random.nextFloat() * .36f));
        }

        glyphStage = new FrameLayout(context);
        glyphStage.setClipChildren(false);
        glyphStage.setVisibility(INVISIBLE);
        glyphStage.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(glyphStage, new LayoutParams(-1, -1));
        caption = glyphs(prefix, 0xffcf9373, R.font.baloo_medium);
        digits = glyphs(number, 0xffe77449, R.font.baloo_extra_bold);
        mode = glyphs(modeTitle, 0xffe77449, R.font.baloo_extra_bold);
        digitTilt = new float[digits.length];
        captionExitTilt = new float[caption.length];
        for (int i = 0; i < digitTilt.length; i++) digitTilt[i] = -8 + random.nextFloat() * 16;
        for (int i = 0; i < captionExitTilt.length; i++)
            captionExitTilt[i] = (12 + random.nextFloat() * 8) * (i % 2 == 0 ? 1 : -1);
        float roundEnterEnd = Math.max(.44f + Math.max(0, caption.length - 1) * .02f,
                .75f + Math.max(0, digits.length - 1) * DIGIT_STAGGER);
        float modeEnterEnd = mode.length == 0 ? 0 : (mode.length - 1) * MODE_STAGGER + MODE_LETTER_DURATION;
        exitStart = Math.max(roundEnterEnd, modeEnterEnd) + HOLD;
        duration = exitStart + Math.max(.30f + Math.max(0, caption.length - 1) * .012f,
                Math.max(.45f + Math.max(0, digits.length - 1) * DIGIT_EXIT_STAGGER,
                        .30f + Math.max(0, mode.length - 1) * .05f));
    }

    int durationMs() { return (int) Math.ceil(duration * 1000); }

    ValueAnimator entryMotion() {
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        glyphStage.setVisibility(VISIBLE);
        ValueAnimator clock = ValueAnimator.ofInt(0, durationMs());
        clock.setDuration(durationMs());
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(frame -> paint((int) frame.getAnimatedValue()));
        return clock;
    }

    private TextView[] glyphs(String text, int color, int font) {
        TextView[] views = new TextView[text.length()];
        for (int i = 0; i < views.length; i++) {
            TextView glyph = new TextView(getContext());
            glyph.setText(text.substring(i, i + 1));
            glyph.setTextColor(color);
            glyph.setTypeface(getResources().getFont(font));
            glyph.setGravity(Gravity.CENTER);
            glyph.setIncludeFontPadding(false);
            glyph.setSingleLine();
            glyph.getPaint().setSubpixelText(true);
            glyph.setAlpha(0);
            glyph.setCameraDistance(920 * density);
            glyphStage.addView(glyph, new LayoutParams(1, 1));
            views[i] = glyph;
        }
        return views;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        float w = width / density;
        boolean compact = height / density <= 720;
        float captionSize = Math.min(34, Math.max(24, w * .054f)) * density;
        float digitSize = (compact ? Math.min(276, Math.max(168, w * .49f))
                : Math.min(332, Math.max(190, w * .56f))) * density;
        float fitWidth = Math.min(width * .86f, 440 * density);
        float captionHeight = captionSize * 1.05f;
        float digitWidth = rowWidth(digits, digitSize, -4 * density);
        digitSize *= Math.min(1, fitWidth / Math.max(1, digitWidth));
        float groupTop = (height - captionHeight - 8 * density - digitSize) / 2f;
        layoutRow(caption, captionSize, width / 2f, groupTop + captionHeight / 2f, density);
        layoutRow(digits, digitSize, width / 2f, groupTop + captionHeight - 12 * density + digitSize / 2, -4 * density);
        if (mode.length > 0) {
            float modeSize = Math.min(38, Math.max(26, w * .075f)) * density;
            modeSize *= Math.min(1, fitWidth / Math.max(1, rowWidth(mode, modeSize, 0)));
            layoutRow(mode, modeSize, width / 2f, groupTop - 56 * density, 0);
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    private float rowWidth(TextView[] views, float size, float spacing) {
        float width = Math.max(0, views.length - 1) * spacing;
        for (TextView view : views) {
            view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
            width += view.getPaint().measureText(view.getText().toString());
        }
        return width;
    }

    private void layoutRow(TextView[] views, float size, float centerX, float centerY, float spacing) {
        float x = centerX - rowWidth(views, size, spacing) / 2;
        for (TextView view : views) {
            float ink = view.getPaint().measureText(view.getText().toString());
            var metrics = view.getPaint().getFontMetricsInt();
            place(view, x + ink / 2, centerY, ink + 8 * density, metrics.bottom - metrics.top + 2);
            x += ink + spacing;
        }
    }

    private void place(View view, float x, float y, float width, float height) {
        LayoutParams frame = (LayoutParams) view.getLayoutParams();
        frame.width = Math.max(1, (int) Math.ceil(width));
        frame.height = Math.max(1, (int) Math.ceil(height));
        frame.leftMargin = Math.round(x - frame.width / 2f);
        frame.topMargin = Math.round(y - frame.height / 2f);
    }

    void beginRound() {
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        glyphStage.setVisibility(VISIBLE);
        paint(0);
    }

    private int soundedDigits;

    void paint(int millis) {
        float age = millis / 1000f;
        cloudAge = age;
        invalidate();
        for (int i = 0; i < caption.length; i++)
            paintGlyph(caption[i], i, age, false, 0, captionExitTilt[i]);
        for (int i = 0; i < digits.length; i++)
            paintGlyph(digits[i], i, age, true, digitTilt[i], i % 2 == 0 ? 15 : -15);
        for (int i = 0; i < mode.length; i++) paintModeGlyph(i, age);
        int latestDigit = Math.min(digits.length - 1, (int) (age / DIGIT_STAGGER));
        shake(glyphStage, density, age - latestDigit * DIGIT_STAGGER, false);
        while (soundedDigits <= latestDigit) {
            if (age - soundedDigits * DIGIT_STAGGER < .18f)
                AndroidGameAudio.cue(this, "digit" + Math.min(1, soundedDigits));
            soundedDigits++;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth(), height = getHeight();
        paintClouds(canvas, 0, rearCloudCount, width, height);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (mode.length > 0) paintClouds(canvas, rearCloudCount, clouds.length, getWidth(), getHeight());
    }

    void placeBoardClouds(float top, float bottom) {
        cloudTop = top;
        cloudBottom = bottom;
    }

    private void paintClouds(Canvas canvas, int first, int end, float width, float height) {
        boolean boardClouds = mode.length == 0;
        if (boardClouds && cloudBottom <= cloudTop) return;
        for (int i = first; i < end; i++) {
            Cloud cloud = clouds[i];
            float offset = .014f * i;
            float age = cloudAge - offset;
            if (age <= .045f) continue;
            float out = clamp((age - exitStart) / .48f);
            float scale = out > 0 ? 1 - CLOUD_EXIT.getInterpolation(out)
                    : CLOUD_ENTER.getInterpolation(clamp((age - .045f) / .65f));
            if (scale <= 0) continue;
            float cloudWidth = Math.min(640 * density, width * cloud.width());
            Drawable art = cloud.artwork();
            float cloudHeight = cloudWidth * art.getIntrinsicHeight() / Math.max(1, art.getIntrinsicWidth());
            float toSide = width * (cloud.direction() < 0 ? cloud.x() : 1 - cloud.x());
            float x = width * cloud.x() + age / cloud.duration()
                    * (toSide + width + cloudWidth) * cloud.direction();
            float drift = (float) Math.sin(cloudAge * .38f + cloud.phase()) * 6 * density;
            float y = height * cloud.y() + drift;
            if (boardClouds) {
                float boardHeight = cloudBottom - cloudTop;
                scale = Math.min(scale, boardHeight / Math.max(1, 2 * (float) Math.ceil(cloudHeight / 2)));
                float halfHeight = (float) Math.ceil(cloudHeight / 2) * scale;
                float minY = cloudTop + halfHeight;
                float maxY = Math.max(minY, cloudBottom - halfHeight);
                y = Math.max(minY, Math.min(maxY, mix(minY, maxY, cloud.y()) + drift));
            }
            int saved = canvas.save();
            canvas.translate(x, y);
            canvas.scale(scale, scale);
            art.setBounds(Math.round(-cloudWidth / 2), Math.round(-cloudHeight / 2),
                    Math.round(cloudWidth / 2), Math.round(cloudHeight / 2));
            art.draw(canvas);
            canvas.restoreToCount(saved);
        }
    }

    private void paintModeGlyph(int index, float age) {
        float local = age - index * MODE_STAGGER;
        float exit = clamp((age - exitStart - index * .05f) / .30f);
        float scaledTime = local * .44f / MODE_LETTER_DURATION;
        float scale;
        if (scaledTime < .24f) scale = 1.32f * backOut(clamp(scaledTime / .24f), 2);
        else if (scaledTime < .34f) scale = mix(1.32f, .90f, powerOut((scaledTime - .24f) / .10f));
        else scale = mix(.90f, 1, backOut(clamp((scaledTime - .34f) / .10f), 1.5f));
        TextView glyph = mode[index];
        glyph.setScaleX(scale * (1 - exit));
        glyph.setScaleY(scale * (1 - exit));
        glyph.setAlpha(clamp(scaledTime / .24f) * (1 - exit));
        glyph.setRotationY((index % 2 == 0 ? 1 : -1) * 80 * exit);
    }

    private void paintGlyph(TextView glyph, int index, float age, boolean digit, float tilt, float exitTilt) {
        float scale = 1, alpha = 1, rx = 0, ry = 0, z = 0;
        if (age < exitStart) {
            float local = age - index * (digit ? DIGIT_STAGGER : .02f);
            float grow = digit ? .4f : .24f, settle = digit ? .15f : .1f;
            if (local < grow) {
                float p = backOut(clamp(local / grow), 2);
                scale = 1.2f * p;
                alpha = p;
                rx = -5 * p;
                z = 20 * p;
            } else if (local < grow + settle) {
                float p = powerOut((local - grow) / settle);
                scale = mix(1.2f, .95f, p);
                rx = -5 * (1 - p);
                z = 20 * (1 - p);
            } else {
                scale = mix(.95f, 1, backOut(clamp((local - grow - settle) / (digit ? .2f : .1f)), 1.5f));
            }
        } else {
            float local = age - exitStart - index * (digit ? DIGIT_EXIT_STAGGER : .012f);
            float grow = digit ? .15f : .13f;
            if (local < grow) {
                float p = powerOut(clamp(local / grow));
                scale = 1 + .10f * p;
                z = 30 * p;
            } else {
                float p = clamp((local - grow) / (digit ? .3f : .17f));
                p *= p;
                float sign = index % 2 == 0 ? 1 : -1;
                scale = 1.1f * (1 - p);
                alpha = 1 - p;
                tilt = mix(tilt, exitTilt, p);
                rx = sign * 45 * p;
                ry = sign * 30 * p;
                z = 30 - 130 * p;
            }
        }
        glyph.setAlpha(clamp(alpha));
        glyph.setScaleX(scale / (1 - z / 920));
        glyph.setScaleY(glyph.getScaleX());
        glyph.setRotation(tilt);
        glyph.setRotationX(rx);
        glyph.setRotationY(ry);
    }

    static void shake(View stage, float density, float age, boolean thumb) {
        float[][] poses = thumb ? THUMB_SHAKE : DIGIT_SHAKE;
        float x = 0, y = 0, tilt = 0;
        for (int i = 0; i < poses.length; i++) {
            float[] pose = poses[i];
            if (age <= pose[3]) {
                float t = clamp(age / pose[3]);
                float p = i == 0 ? powerOut(t) : i == poses.length - 1 ? backOut(t, thumb ? 2.4f : 2.2f)
                        : t < .5f ? 2 * t * t : 1 - 2 * (1 - t) * (1 - t);
                x = mix(x, pose[0], p);
                y = mix(y, pose[1], p);
                tilt = mix(tilt, pose[2], p);
                break;
            }
            age -= pose[3];
            x = pose[0];
            y = pose[1];
            tilt = pose[2];
        }
        stage.setTranslationX(x * density);
        stage.setTranslationY(y * density);
        stage.setRotation(tilt);
    }

    static float powerOut(float t) { return 1 - (1 - t) * (1 - t); }
}
