package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Keeps the selected mode and its records on one paper over the retained Hub. */
@SuppressLint("ViewConstructor")
final class ArcadeModeCard extends FrameLayout {
    private static final int PAPER_TITLE = 0xffcf9373;
    private static final int ACCENT = 0xffec7045;
    private static final int FLIP_ACTION = R.id.arcade_flip_card;
    private static final float REST_TILT = 2.2f;
    private static final int CTA_START_MS = 537;
    private static final int ENTRY_MS = 980;
    private static final int[] CLOUD_ART = {R.drawable.cloud_left, R.drawable.hub_cloud_forest_two,
            R.drawable.cloud_left, R.drawable.cloud_middle, R.drawable.hub_cloud_forest_one, R.drawable.hub_cloud_forest_two};
    private static final int[] CLOUD_LOWERED = {0, 2, 1};
    private static final int[] CLOUD_LEFTWARD = {3, 4, 2};
    private static final int[][] CLOUD_X_OFFSETS = {{0, 0, 40, 0, 0, -40}, {0, 0, 0, 0, -8, -24}, {32, 0, 0, 32, 0, -32}};
    private static final float[] PAINTED_TOP = {81 / 680f, 78 / 680f, 20 / 680f};
    private static final float[] PAINTED_BOTTOM = {665 / 680f, 642 / 680f, 672 / 680f};
    private static final float[] CLOUD_ALPHA = {.78f, .74f, .76f, .72f, .72f, .74f};
    private final PaperPlane paper;
    private final View tint;
    private final JourneyCloseControl close;
    private final TextView title, description;
    private final ModalCtaButton play;
    private final ImageView illustration;
    private final ImageView[] clouds = new ImageView[CLOUD_ART.length];
    private final LinearLayout records;
    private final Consumer<Boolean> onFinished;
    private final ArcadeMode mode;
    private final String saveDirectory;
    private final Bitmap texture;
    private final BackpackModalPaper material;
    private final float density;
    private ValueAnimator motion, idle;
    private long idleMillis;
    private long playBounceStart = -1;
    private static final float[] IDLE_TIMES = {0, .18f, .38f, .58f, .76f, .84f, .89f, .94f, 1};
    private static final float[] IDLE_Y = {0, -3, 0, -3.75f, 0, -4, 1, -1, 0};
    private static final float[] CLOUD_PERIODS = {7.3f, 6.8f, 7.1f, 6.7f, 6.4f, 7f};
    private static final float[] CLOUD_DRIFTS = {-8, -7, -7, 7, -8, 7};
    private static final float[] CLOUD_AMPLITUDES = {1.25f, -1, 1.25f, -1.25f, 1.25f, -1};
    private Thread reader;
    private boolean presented, dataReady, showingRecords, closing, foreground;
    private int pointer = -1, dragAxis;
    private float downX, downY, dragAngle, rotor;
    private boolean turning;
    private final Matrix inverseTouch = new Matrix();
    private final float[] touchPoint = new float[2];

    ArcadeModeCard(Context context, ArcadeMode mode, String saveDirectory, Consumer<Boolean> onFinished) {
        super(context);
        this.mode = mode;
        this.saveDirectory = saveDirectory;
        this.onFinished = onFinished;
        density = getResources().getDisplayMetrics().density;
        setAccessibilityPaneTitle(getResources().getString(mode.title));
        setClipChildren(false);
        setClickable(true);

        tint = new View(context);
        tint.setBackgroundColor(0x80dcb7a3);
        tint.setOnClickListener(v -> requestClose());
        tint.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(tint, new LayoutParams(-1, -1));

        paper = new PaperPlane(context);
        paper.setClickable(true);
        paper.setClipChildren(false);
        paper.setClipToPadding(false);
        paper.setElevation(dp(8));
        addView(paper, new LayoutParams(1, 1));
        close = new JourneyCloseControl(context, R.string.journey_card_close_history, this::requestClose);
        ImageView mark = image(R.drawable.settings_dismiss);
        mark.setImageAlpha(204);
        close.setRotation(-8.585f);
        close.artwork.addView(mark, new LayoutParams(dp(24), dp(24), Gravity.CENTER));
        texture = BitmapFactory.decodeResource(getResources(), R.drawable.tutorial_paper);
        material = new BackpackModalPaper(context, texture, close.artwork, true);
        material.setVisibility(INVISIBLE);
        close.onPoseChanged(paper::invalidate);
        paper.addView(material, new LayoutParams(-1, -1));

        title = label(28, PAPER_TITLE, true);
        String name = getResources().getString(mode.title);
        int prefix = switch (mode) {
            case ENDURANCE -> 0;
            case LUCKY -> "One Lucky".length();
            case SLOW_BURN -> "Slow".length();
        };
        SpannableString styledTitle = new SpannableString(name);
        if (prefix > 0) styledTitle.setSpan(new ForegroundColorSpan(0xffe8744a), 0,
                Math.min(prefix, name.length()), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(styledTitle);
        title.setAccessibilityHeading(true);
        paper.addView(title, new LayoutParams(1, 1));
        description = label(18, PAPER_TITLE, false);
        CollectionModalTypography.setSubtitleRhythm(description);
        description.setText(mode.description);
        description.setMaxLines(3);
        paper.addView(description, new LayoutParams(1, 1));
        for (int i = 0; i < clouds.length; i++) {
            clouds[i] = image(CLOUD_ART[i]);
            clouds[i].setAlpha(CLOUD_ALPHA[i]);
            clouds[i].setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            paper.addView(clouds[i], new LayoutParams(1, 1));
        }
        illustration = image(mode.artwork);
        illustration.setContentDescription(name);
        illustration.setOnClickListener(v -> {
            if (!presented || !foreground || closing || showingRecords || motion != null) return;
            AndroidGameAudio.voice(this, switch (mode) {
                case ENDURANCE -> "arena-modal-endurance";
                case SLOW_BURN -> "arena-modal-slow";
                case LUCKY -> "arena-modal-grill";
            });
        });
        paper.addView(illustration, new LayoutParams(1, 1));
        play = new ModalCtaButton(context);
        play.setAllCaps(false);
        play.setStateListAnimator(null);
        play.setGravity(Gravity.CENTER);
        play.setTextSize(28);
        play.setTextColor(0xfffff6e1);
        play.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        play.setIncludeFontPadding(false);
        play.setContentDescription(getResources().getString(R.string.journey_card_play));
        play.setBackground(new ReleaseCtaFace(density));
        play.setPadding(0, 0, 0, dp(5));
        play.setEnabled(false);
        play.setSoundEffectsEnabled(false);
        play.setOnClickListener(v -> {
            if (presented && dataReady && !showingRecords && motion == null && foreground) exit(true);
        });
        paper.addView(play, new LayoutParams(1, 1));

        records = new LinearLayout(context);
        records.setOrientation(LinearLayout.VERTICAL);
        records.setClipChildren(false);
        records.setClipToPadding(false);
        records.setGravity(Gravity.CENTER_HORIZONTAL);
        records.setVisibility(GONE);
        paper.addView(records, new LayoutParams(1, 1));
        paper.addView(close, new LayoutParams(1, 1));
        setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                if (presented && dataReady && !closing) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        FLIP_ACTION, getResources().getString(R.string.arcade_flip)));
            }

            @Override public boolean performAccessibilityAction(View host, int action, Bundle arguments) {
                return action == FLIP_ACTION ? flip(showingRecords ? -1 : 1, true) : super.performAccessibilityAction(host, action, arguments);
            }
        });
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        foreground = hasWindowFocus();
        Thread task = new Thread(() -> {
            JSONObject data = null;
            try {
                String json = NativeWorldLayout.arcadeCard(mode.bridgeIndex, saveDirectory);
                if (json != null) data = new JSONObject(json);
            } catch (JSONException invalid) {
                android.util.Log.w("StackToSixArcade", "Invalid mode records", invalid);
            }
            JSONObject result = data;
            Thread owner = Thread.currentThread();
            if (owner.isInterrupted()) return;
            post(() -> {
                if (reader != owner || !isAttachedToWindow() || closing) return;
                reader = null;
                if (result != null) displayRecords(result);
                else {
                    android.widget.Toast.makeText(getContext(), R.string.journey_open_failed,
                            android.widget.Toast.LENGTH_SHORT).show();
                    requestClose();
                }
            });
        }, "arcade-mode-records");
        reader = task;
        task.start();
    }

    private void displayRecords(JSONObject data) {
        play.setText(data.optBoolean("continueAvailable") ? R.string.journey_card_continue : R.string.journey_card_play);
        play.setContentDescription(play.getText());
        ImageView trophy = image(R.drawable.arcade_score);
        LinearLayout.LayoutParams trophySize = new LinearLayout.LayoutParams(dp(76), dp(76));
        trophySize.topMargin = dp(2);
        records.addView(trophy, trophySize);
        TextView heading = label(32, PAPER_TITLE, true);
        heading.setText(R.string.arcade_records);
        heading.setAccessibilityHeading(true);
        records.addView(heading, new LinearLayout.LayoutParams(-1, dp(42)));
        TextView variant = label(18, PAPER_TITLE, false);
        variant.setText(mode.title);
        records.addView(variant, new LinearLayout.LayoutParams(-1, dp(26)));

        JSONArray points = data.optJSONArray("points");
        if (points == null || points.length() == 0) {
            addScore("0", "0", "– –", 0);
            records.getChildAt(3).setContentDescription(getResources().getString(R.string.arcade_no_runs));
        } else {
            for (int index = 0; index < Math.min(2, points.length()); index++) {
                JSONObject point = points.optJSONObject(index);
                if (point == null) continue;
                String rounds = point.isNull("roundsWon") ? "—"
                        : String.format(java.util.Locale.getDefault(), "%02d", point.optInt("roundsWon"));
                double timestamp = point.optDouble("date");
                String date = Double.isFinite(timestamp) && timestamp > 0
                        ? DateTimeFormatter.ofPattern("dd.MM.yyyy", java.util.Locale.getDefault())
                            .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(Math.round(timestamp * 1000)))
                        : "—";
                addScore(formatScore(point.optInt("value")), rounds, date, index);
            }
        }
        addBestCombo(data.optInt("bestCombo"));
        dataReady = true;
        play.setEnabled(presented && !closing && !showingRecords);
    }

    private String formatScore(int score) {
        return String.format(java.util.Locale.GERMANY, "%,d", score);
    }

    private LinearLayout recordRow() {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(24), 0, dp(24), 0);
        row.setBackground(new RecordsPaper());
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, dp(76));
        size.topMargin = dp(8);
        records.addView(row, size);
        return row;
    }

    private void addScore(String score, String rounds, String date, int index) {
        LinearLayout row = recordRow();
        row.setRotation(index == 0 ? -.5f : .5f);
        LinearLayout values = new LinearLayout(getContext());
        values.setOrientation(LinearLayout.VERTICAL);
        row.addView(values, new LinearLayout.LayoutParams(0, -2, 1));
        TextView amount = label(30, ACCENT, true);
        amount.setTypeface(getResources().getFont(R.font.baloo_bold));
        amount.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        amount.setText(score);
        values.addView(amount, new LinearLayout.LayoutParams(-1, dp(33)));
        TextView caption = label(14, PAPER_TITLE, false);
        caption.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        SpannableString roundsCaption = new SpannableString(getResources().getString(R.string.arcade_score_rounds_won, rounds));
        roundsCaption.setSpan(new ForegroundColorSpan(ACCENT), 0, rounds.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        roundsCaption.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), 0, rounds.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        caption.setText(roundsCaption);
        values.addView(caption, new LinearLayout.LayoutParams(-1, dp(22)));
        View divider = new View(getContext());
        divider.setBackgroundColor(0x59cf9373);
        LinearLayout.LayoutParams dividerSize = new LinearLayout.LayoutParams(dp(1), dp(48));
        dividerSize.leftMargin = dp(8);
        dividerSize.rightMargin = dp(16);
        row.addView(divider, dividerSize);
        TextView dateLabel = label(16, PAPER_TITLE, false);
        dateLabel.setText(date);
        if (!date.equals("– –")) dateLabel.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        float dateWidth = Math.max(dp(72), dateLabel.getPaint().measureText(date));
        row.addView(dateLabel, new LinearLayout.LayoutParams((int) Math.ceil(dateWidth), -1));
    }

    private void addBestCombo(int combo) {
        LinearLayout row = recordRow();
        LinearLayout.LayoutParams icon = new LinearLayout.LayoutParams(dp(40), dp(40));
        icon.rightMargin = dp(10);
        row.addView(image(R.drawable.arcade_combo), icon);
        TextView name = label(20, PAPER_TITLE, true);
        name.setTypeface(getResources().getFont(R.font.baloo_bold));
        name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        name.setSingleLine(true);
        name.setAutoSizeTextTypeUniformWithConfiguration(14, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        name.setText(R.string.arcade_best_combo_label);
        row.addView(name, new LinearLayout.LayoutParams(0, -1, 1));
        TextView value = label(30, ACCENT, true);
        value.setText(formatScore(combo));
        value.setTypeface(getResources().getFont(R.font.baloo_bold));
        value.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        value.setMinWidth(dp(52));
        row.addView(value, new LinearLayout.LayoutParams(-2, -1));
    }

    /** The records strip samples the center of the original paper at its native aspect. */
    private final class RecordsPaper extends Drawable {
        private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paper = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final BitmapShader grain = new BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        private final Matrix projection = new Matrix();

        RecordsPaper() {
            shadow.setColor(0xfffaf5ed);
            shadow.setShadowLayer(dp(6), 0, dp(4), 0x2ead6633);
            paper.setShader(grain);
        }

        @Override protected void onBoundsChange(Rect bounds) {
            float scale = Math.max(bounds.width() / (float) texture.getWidth(),
                    bounds.height() / (float) texture.getHeight());
            projection.setScale(scale, scale);
            projection.postTranslate(bounds.exactCenterX() - texture.getWidth() * scale / 2,
                    bounds.exactCenterY() - texture.getHeight() * scale / 2);
            grain.setLocalMatrix(projection);
        }

        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            float radius = Math.min(dp(22), bounds.height() / 2f);
            canvas.drawRoundRect(bounds.left, bounds.top, bounds.right, bounds.bottom, radius, radius, shadow);
            canvas.drawRoundRect(bounds.left, bounds.top, bounds.right, bounds.bottom, radius, radius, paper);
        }

        @Override public void setAlpha(int alpha) { paper.setAlpha(alpha); shadow.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paper.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    void enter(long delay) {
        AndroidGameAudio.modalEnter(this);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            settleEntry();
            return;
        }
        tint.setAlpha(0);
        paper.setAlpha(0);
        paintEntry(0);
        run(ENTRY_MS, delay, phase -> {
            paper.setAlpha(1);
            paintEntry(phase * ENTRY_MS);
        }, this::settleEntry);
    }

    private boolean ctaEntrySoundPlayed;

    private void paintEntry(float elapsed) {
        if (!ctaEntrySoundPlayed && elapsed >= CTA_START_MS) {
            ctaEntrySoundPlayed = true;
            if (ValueAnimator.areAnimatorsEnabled()) AndroidGameAudio.cue(this, "cleanCTA0");
        }
        tint.setAlpha(JourneyStageCardMotion.clamp(elapsed / 500));
        paint(JourneyPaperMotion.enter(JourneyStageCardMotion.clamp(elapsed / JourneyPaperMotion.DURATION_MS)));
        JourneyPaperMotion.paintClose(close, elapsed - JourneyPaperMotion.CLOSE_DELAY_MS, density);
        sampleArt(illustration, elapsed - 200);
        for (int i = 0; i < clouds.length; i++) sampleArt(clouds[i], elapsed - 100 - i * 25);
        float scale = backOut(JourneyStageCardMotion.clamp((elapsed - CTA_START_MS) / 340), 1.8f);
        play.setScaleX(scale);
        play.setScaleY(scale);
        play.setTranslationY(dp(18) * (1 - scale));
        play.setAlpha(JourneyStageCardMotion.clamp(scale));
    }

    private static void sampleArt(View art, float age) {
        float p = age <= 360 ? 1.045f * backOut(JourneyStageCardMotion.clamp(age / 360), 1.25f)
                : age <= 580 ? JourneyStageCardMotion.mix(1.045f, .985f, JourneyStageCardMotion.smooth((age - 360) / 220))
                : JourneyStageCardMotion.mix(.985f, 1, JourneyStageCardMotion.smooth((age - 580) / 200));
        art.setScaleX(p);
        art.setScaleY(p);
    }

    private static float backOut(float t, float strength) {
        float u = t - 1;
        return 1 + u * u * ((strength + 1) * u + strength);
    }

    private void settleEntry() {
        paper.setAlpha(1);
        paintEntry(ENTRY_MS);
        presented = true;
        play.setEnabled(dataReady && !showingRecords);
        startIdle();
    }

    private void startIdle() {
        if (idle != null || !presented || !foreground || closing || motion != null || dragAxis != 0
                || !ValueAnimator.areAnimatorsEnabled()) return;
        long offset = idleMillis;
        idle = ReleaseMotion.idleClock(JourneyPaperMotion.IDLE_MS, clock -> {
            idleMillis = offset + clock.getCurrentPlayTime();
            float phase = (idleMillis % JourneyPaperMotion.IDLE_MS) / (float) JourneyPaperMotion.IDLE_MS;
            float y = JourneyPaperMotion.idleY(phase);
            float scale = JourneyPaperMotion.idleScale(phase) + JourneyPaperMotion.settledBounce(idleMillis, 970) - 1;
            paper.setTranslationY(y * density);
            paper.setScaleX(scale);
            paper.setScaleY(scale);
            if (!showingRecords) {
                illustration.setTranslationY(y * density);
                float artScale = JourneyPaperMotion.idleScale(phase);
                illustration.setScaleX(artScale);
                illustration.setScaleY(artScale);
                if (playBounceStart < 0 && dataReady) playBounceStart = idleMillis + 200;
                if (playBounceStart >= 0) {
                    float buttonScale = JourneyPaperMotion.settledBounce(idleMillis - playBounceStart, 570);
                    play.setScaleX(buttonScale);
                    play.setScaleY(buttonScale);
                }
                for (int i = 0; i < clouds.length; i++) {
                    float cloudPhase = (float) ((idleMillis / 1000.0) % CLOUD_PERIODS[i] / CLOUD_PERIODS[i]);
                    float cloudY = ReleaseMotion.idleSample(cloudPhase, IDLE_TIMES, IDLE_Y);
                    clouds[i].setTranslationX(cloudY * CLOUD_DRIFTS[i] * .375f * density);
                    clouds[i].setTranslationY(cloudY * CLOUD_AMPLITUDES[i] * density);
                }
            }
        });
        idle.start();
    }

    private void stopIdle() {
        if (idle == null) return;
        idle.cancel();
        idle = null;
    }

    void requestClose() {
        if (!closing) exit(false);
    }

    private void exit(boolean launch) {
        AndroidHaptics.contact(this);
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.stopOwner(this);
        if (launch) {
            play.acceptedIntoCollapse();
            AndroidGameAudio.cue(this, "cta");
            AndroidGameAudio.modalExit(this);
        } else {
            AndroidGameAudio.modalClose(this);
            play.resetContact();
        }
        cancelMotion();
        stopIdle();
        closing = true;
        play.setEnabled(false);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            onFinished.accept(launch);
            return;
        }
        float startAlpha = paper.getAlpha(), startTint = tint.getAlpha();
        float startScale = paper.getScaleX(), startY = paper.getTranslationY();
        float startTilt = paper.getRotation(), startRotor = rotor;
        float stable = showingRecords ? -180 : 0;
        stable += 360 * Math.round((startRotor - stable) / 360);
        float targetRotor = stable;
        if (!launch) close.accepted();
        run(JourneyPaperMotion.DURATION_MS, 0, phase -> {
            var pose = JourneyPaperMotion.exit(phase);
            tint.setAlpha(startTint * Math.max(0, 1 - phase * JourneyPaperMotion.DURATION_MS / 200));
            paper.setAlpha(startAlpha * (1 - JourneyStageCardMotion.smooth((phase - .18f) / .82f)));
            paper.setScaleX(startScale * pose.scale());
            paper.setScaleY(startScale * pose.scale());
            paper.setTranslationY(startY * (1 - phase) + pose.y() * density);
            paper.setRotation(startTilt + pose.tilt());
            paintRotor(JourneyStageCardMotion.mix(startRotor, targetRotor, JourneyStageCardMotion.smooth(phase * 3)));
            paper.setPaperPose(pose);
            if (launch) {
                float t = JourneyStageCardMotion.clamp(phase * JourneyPaperMotion.DURATION_MS / 310);
                float p = t * t * (2.75f * t - 1.75f);
                play.setScaleX(.84f * (1 - p));
                play.setScaleY(.84f * (1 - p));
                play.setTranslationY((4 + 14 * p) * density);
                play.setAlpha(JourneyStageCardMotion.clamp(1 - p));
            }
        }, () -> onFinished.accept(launch));
    }

    private boolean flip(float direction, boolean commit) {
        if (!presented || !dataReady || closing || !foreground || motion != null) return false;
        stopIdle();
        float from = rotor;
        float stable = showingRecords ? -180 : 0;
        float to = commit ? JourneyStageCardMotion.flipDestination(stable, from, direction)
                : stable + 360 * Math.round((from - stable) / 360);
        if (commit) {
            AndroidHaptics.contact(this);
            AndroidGameAudio.cue(this, "manualFlip");
            showingRecords = !showingRecords;
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            finishTurn();
            return true;
        }
        turning = true;
        play.setEnabled(false);
        int duration = commit ? JourneyStageCardMotion.MANUAL_FLIP_MS : JourneyStageCardMotion.RETURN_SETTLE_MS;
        run(duration, 0, phase -> paintRotor(commit
                ? JourneyStageCardMotion.manualRotor(from, to, phase * duration)
                : JourneyStageCardMotion.mix(from, to, JourneyStageCardMotion.smooth(phase))), this::finishTurn);
        return true;
    }

    private void finishTurn() {
        turning = false;
        paintRotor(showingRecords ? -180 : 0);
        play.setEnabled(presented && dataReady && !showingRecords);
        startIdle();
    }

    private void paintRotor(float angle) {
        rotor = angle;
        boolean recordsFacing = JourneyStageCardMotion.isInfo(angle);
        int visibility = recordsFacing ? INVISIBLE : VISIBLE;
        title.setVisibility(visibility);
        description.setVisibility(visibility);
        illustration.setVisibility(visibility);
        play.setVisibility(visibility);
        for (ImageView cloud : clouds) cloud.setVisibility(visibility);
        records.setVisibility(recordsFacing ? VISIBLE : INVISIBLE);
        paper.invalidate();
    }

    private void paint(JourneyPaperMotion.Pose pose) {
        paper.setScaleX(pose.scale());
        paper.setScaleY(pose.scale());
        paper.setTranslationY(pose.y() * density);
        paper.setRotation(REST_TILT + pose.tilt());
        paper.setPaperPose(pose);
    }

    private void run(long duration, long delay, Consumer<Float> sample, Runnable complete) {
        ValueAnimator next = ValueAnimator.ofFloat(0, 1);
        next.setInterpolator(new LinearInterpolator());
        next.setDuration(duration);
        next.setStartDelay(delay);
        next.addUpdateListener(clock -> sample.accept((float) clock.getAnimatedValue()));
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (motion != animation) return;
                motion = null;
                complete.run();
            }
        });
        motion = next;
        next.start();
        if (!foreground) next.pause();
    }

    void setForeground(boolean focused) {
        foreground = focused;
        if (!focused) {
            play.resetContact();
            stopIdle();
            close.suspendFeedback();
        } else {
            close.resumeFeedback();
            startIdle();
        }
        if (motion != null) {
            if (focused && motion.isPaused()) motion.resume();
            else if (!focused) motion.pause();
        }
    }

    private void cancelMotion() {
        ValueAnimator previous = motion;
        motion = null;
        if (previous != null) previous.cancel();
    }

    @Override protected void onDetachedFromWindow() {
        cancelMotion();
        stopIdle();
        Thread retired = reader;
        reader = null;
        if (retired != null) retired.interrupt();
        super.onDetachedFromWindow();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN && presented && dataReady && !closing && foreground
                && (motion == null || turning) && hitPaper(event.getX(), event.getY())) {
            pointer = event.getPointerId(0);
            downX = event.getX();
            downY = event.getY();
        }
        if (pointer < 0) return super.dispatchTouchEvent(event);
        int index = event.findPointerIndex(pointer);
        boolean cancelled = index < 0 || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN;
        float dx = cancelled ? 0 : event.getX(index) - downX;
        float dy = cancelled ? 0 : event.getY(index) - downY;
        if (dragAxis == 0 && action == MotionEvent.ACTION_MOVE && Math.max(Math.abs(dx), Math.abs(dy)) > dp(7)) {
            if (Math.abs(dx) > Math.abs(dy) * 1.15f) dragAxis = 1;
            else if (!turning && ModalVerticalDrag.isVertical(dx, dy)) dragAxis = 2;
            else return super.dispatchTouchEvent(event);
            stopIdle();
            if (turning) {
                cancelMotion();
                turning = false;
                showingRecords = JourneyStageCardMotion.isInfo(rotor);
            }
            dragAngle = rotor;
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            play.setEnabled(false);
        }
        if (dragAxis != 0 && (cancelled || action == MotionEvent.ACTION_UP)) {
            int completedAxis = dragAxis;
            dragAxis = 0;
            pointer = -1;
            if (completedAxis == 1) {
                flip(Math.copySign(1, dx), !cancelled && JourneyStageCardMotion.commitsHorizontal(dx, dy, getWidth()));
            } else if (!cancelled && ModalVerticalDrag.shouldDismiss(dx, dy, density)) {
                exit(false);
            } else {
                float y = paper.getTranslationY();
                if (ValueAnimator.areAnimatorsEnabled()) {
                    float lean = paper.getRotation();
                    run(280, 0, phase -> {
                        float remaining = ModalVerticalDrag.returnWeight(phase);
                        paper.setTranslationY(y * remaining);
                        paper.setRotation(REST_TILT + (lean - REST_TILT) * remaining);
                    }, this::finishTurn);
                } else {
                    paper.setTranslationY(0);
                    finishTurn();
                }
            }
            return true;
        }
        if (dragAxis != 0 && action == MotionEvent.ACTION_MOVE) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                if (dragAxis == 1) paintRotor(dragAngle + JourneyStageCardMotion.scrubHorizontal(dx, getWidth()));
                else {
                    float offset = ModalVerticalDrag.resisted(dy, paper.getTop(), paper.getBottom(), getHeight());
                    paper.setTranslationY(offset);
                    paper.setRotation(REST_TILT + ModalVerticalDrag.lean(offset, density));
                }
            }
            return true;
        }
        if (cancelled || action == MotionEvent.ACTION_UP) pointer = -1;
        return super.dispatchTouchEvent(event);
    }

    private boolean hitPaper(float x, float y) {
        if (!paper.getMatrix().invert(inverseTouch)) return false;
        touchPoint[0] = x - paper.getLeft();
        touchPoint[1] = y - paper.getTop();
        inverseTouch.mapPoints(touchPoint);
        return touchPoint[0] >= 0 && touchPoint[0] <= paper.getWidth()
                && touchPoint[1] >= 0 && touchPoint[1] <= paper.getHeight();
    }

    private final class PaperPlane extends FrameLayout {
        private final JourneyPaperMotion.Plane plane = new JourneyPaperMotion.Plane();
        private final Matrix turn = new Matrix();
        private final float[] flat = new float[8], projected = new float[8];
        private JourneyPaperMotion.Pose pose = JourneyPaperMotion.enter(1);

        PaperPlane(Context context) { super(context); }

        void setPaperPose(JourneyPaperMotion.Pose next) {
            pose = next;
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            float width = getWidth(), height = getHeight();
            plane.pose(pose, width, height, density, dp(920), 1);
            if (!plane.visible() || !JourneyStageCardMotion.projectCorners(rotor, width, height,
                    density, getScaleX(), projected)) return;
            flat[2] = flat[4] = width;
            flat[5] = flat[7] = height;
            if (!turn.setPolyToPoly(flat, 0, projected, 0, 4)) return;
            int saved = canvas.save();
            canvas.concat(plane.transform());
            canvas.concat(turn);
            material.drawPaper(canvas);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(saved);
        }
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        boolean tablet = width >= dp(600) && height >= dp(850) && height > width;
        float textScale = tablet ? 1.15f : 1;
        int contentWidth = Math.max(1, Math.min(width - dp(80), dp(tablet ? 500 : 390)));
        int cardWidth = Math.max(1, Math.min(width - dp(32), Math.round(contentWidth * (tablet ? 1.2f : 1))));
        int textWidth = Math.max(1, contentWidth < dp(300) && mode != ArcadeMode.LUCKY
                ? contentWidth - dp(16) : Math.round(contentWidth * .8f));
        title.setTextSize(28 * textScale);
        description.setTextSize(18 * textScale);
        CollectionModalTypography.setSubtitleRhythm(description);
        play.setTextSize(28 * textScale);
        description.measure(MeasureSpec.makeMeasureSpec(textWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int copyHeight = description.getMeasuredHeight();
        int copyTop = dp(40 + 38.4f * textScale);
        int artTop = copyTop + copyHeight + dp(24);
        var insets = getRootWindowInsets();
        int safeTop = (insets == null ? 0 : insets.getStableInsetTop()) + dp(30);
        int safeBottom = height - (insets == null ? 0 : insets.getStableInsetBottom()) - dp(40);
        int available = Math.max(1, safeBottom - safeTop);
        int ctaHeight = dp(80.64f * textScale);
        float aspect = imageAspect(illustration);
        int i = visualMode();
        float paintedTopFraction = PAINTED_TOP[i];
        float paintedBottomFraction = PAINTED_BOTTOM[i];
        float priorWidth = Math.min(width - dp(40), dp(tablet ? 500 : 390));
        float oldHeight = Math.min(dp(650 * textScale), available + dp(30));
        float artworkHeight = Math.max(1, Math.min((priorWidth - dp(30)) / aspect,
                oldHeight - dp(210) - copyHeight) * .8f);
        float paintedHeight = (paintedBottomFraction - paintedTopFraction) * artworkHeight;
        float fit = Math.min(1, Math.max(1, available - artTop - ctaHeight - dp(56)) / paintedHeight);
        artworkHeight *= fit;
        paintedHeight *= fit;
        int artWidth = Math.round(artworkHeight * aspect);
        int playY = Math.round(artTop + paintedHeight + dp(16));
        int cardHeight = playY + ctaHeight + dp(40);
        int cardTop = safeTop + (available - cardHeight) / 2 - dp(8);
        place(paper, (width - cardWidth) / 2, cardTop, cardWidth, cardHeight);
        place(title, (cardWidth - textWidth) / 2, dp(28), textWidth, dp(38.4f * textScale));
        place(description, (cardWidth - textWidth) / 2, copyTop, textWidth, copyHeight);
        place(illustration, (cardWidth - artWidth) / 2, Math.round(artTop - artworkHeight * paintedTopFraction),
                artWidth, Math.round(artworkHeight));
        layoutClouds(i, cardWidth, contentWidth, artWidth, artTop, artworkHeight, paintedTopFraction, paintedBottomFraction);
        float journeyScale = Math.min(tablet ? 1.35f : 1,
                Math.min((width - dp(40)) / (326f * density), (height - dp(96)) / (481.76f * density)));
        int playWidth = Math.round(Math.min(contentWidth - dp(32),
                Math.min(dp(238) * journeyScale, dp(326) * journeyScale - dp(32)) * .9f));
        place(play, (cardWidth - playWidth) / 2, playY, playWidth, ctaHeight);
        int rowHeight = Math.max(dp(44), Math.min(dp(76), (cardHeight - dp(200)) / 3));
        for (int row = 3; row < records.getChildCount(); row++) {
            records.getChildAt(row).getLayoutParams().height = rowHeight;
        }
        int recordY = Math.max(0, (cardHeight - dp(156 + 16) - rowHeight * 3) / 2);
        place(records, dp(20), recordY, cardWidth - dp(40), cardHeight - recordY);
        place(close, cardWidth - dp(48), -dp(4), dp(52), dp(52));
        super.onMeasure(widthSpec, heightSpec);
    }

    private int visualMode() {
        return switch (mode) {
            case ENDURANCE -> 0;
            case LUCKY -> 1;
            case SLOW_BURN -> 2;
        };
    }

    private static float imageAspect(ImageView image) {
        var art = image.getDrawable();
        return art == null ? 1 : Math.max(1, art.getIntrinsicWidth()) / (float) Math.max(1, art.getIntrinsicHeight());
    }

    private void layoutClouds(int mode, int cardWidth, int contentWidth, int artWidth, int artTop,
                              float artHeight, float paintedTop, float paintedBottom) {
        float[] x = {.33f, .18f, .67f, .82f, .50f, .24f};
        float[] y = {.30f, .56f, .34f, .60f, .72f, .24f};
        int[] preferred = {272, 188, 248, 166, 184, 180};
        float bankWidth = contentWidth - dp(24);
        float bankHeight = artHeight + dp(16);
        float clearance = artHeight * paintedTop - dp(16);
        float bottom = artHeight * paintedBottom;
        float limit = Math.min(bankHeight + dp(12), bottom - clearance);
        for (int i = 0; i < clouds.length; i++) {
            float aspect = imageAspect(clouds[i]);
            float w = Math.min((artWidth + dp(20)) * preferred[i] / 390 * 1.48f,
                    Math.min(bankWidth + dp(24), limit * aspect));
            float h = w / aspect;
            float minX = w / 2 + dp(10), maxX = bankWidth - minX;
            float minY = h / 2 + dp(10), maxY = bankHeight - minY;
            float cx = Math.min(maxX, Math.max(minX, bankWidth * x[i]));
            float cy = Math.min(maxY, Math.max(minY, bankHeight * y[i]));
            if (mode == 0) cy += (maxY - cy) * .30f;
            else cx += ((mode == 1 ? minX : maxX) - cx) * .30f;
            if (i == CLOUD_LOWERED[mode]) cy += dp(40);
            if (i == CLOUD_LEFTWARD[mode]) cx -= dp(50);
            if (mode == 0 && i == 5) {
                cx = Math.max(minX, bankWidth * .24f);
                cy = Math.max(minY, bankHeight * .20f);
            } else if (mode == 1 && i == 5) {
                cx = bankWidth * .82f;
                cy = bankHeight * .70f;
            } else if (mode == 2 && i == 0) {
                cx -= bankWidth * .16f;
                cy += bankHeight * .20f;
            } else if (mode == 2 && i == 5) {
                cx = Math.min(maxX, bankWidth * .82f);
                cy = Math.min(maxY + dp(24), bankHeight * .80f);
            }
            cx = cardWidth / 2f + (cx - bankWidth / 2) * 1.20f;
            cx += dp(CLOUD_X_OFFSETS[mode][i]);
            cy = Math.min(Math.max(cy - dp(8), clearance + h / 2), bottom - h / 2);
            place(clouds[i], Math.round(cx - w / 2), Math.round(artTop + cy - artHeight * paintedTop - h / 2),
                    Math.round(w), Math.round(h));
        }
    }

    private static void place(View view, int x, int y, int width, int height) {
        LayoutParams params = (LayoutParams) view.getLayoutParams();
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.leftMargin = x;
        params.topMargin = y;
        params.width = Math.max(1, width);
        params.height = Math.max(1, height);
    }

    private TextView label(int size, int color, boolean bold) {
        TextView view = new TextView(getContext());
        view.setGravity(Gravity.CENTER);
        view.setTextSize(size);
        view.setTypeface(getResources().getFont(bold ? R.font.baloo_extra_bold : R.font.baloo_medium));
        view.setIncludeFontPadding(false);
        view.setTextColor(color);
        return view;
    }

    private ImageView image(int source) {
        ImageView view = new ImageView(getContext());
        view.setImageResource(source);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ReleaseMotion.filter(view.getDrawable());
        return view;
    }

    private int dp(float value) { return Math.round(density * value); }
}
