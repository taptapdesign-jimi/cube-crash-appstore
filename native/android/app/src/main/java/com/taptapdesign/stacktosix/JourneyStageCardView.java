package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;

import static com.taptapdesign.stacktosix.JourneyStageCardMotion.*;

/** One finite rotor owns the selected earned Unit from its map pose through return. */
@SuppressLint("ViewConstructor")
final class JourneyStageCardView extends FrameLayout {
    record HistoryPoint(String value, Long timestampMillis, Integer roundsWon) {
        HistoryPoint(String value, Long timestampMillis) { this(value, timestampMillis, null); }
    }
    record Stage(String number, int stars, String highScore, String bestCombo, boolean resume, boolean legendary,
                 List<HistoryPoint> scores, List<HistoryPoint> combos) {}
    record Materials(Bitmap panel, Bitmap highScoreTile, Bitmap comboTile, Bitmap highScoreIcon,
                     Bitmap comboIcon, Bitmap earnedStar, Bitmap emptyStar, Bitmap paper) {}

    private static final ThreadPoolExecutor CTA_PREPARATION = new ThreadPoolExecutor(0, 1, 1, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(), task -> new Thread(task, "journey-card-cta"));
    private static final PathInterpolator SHADE_EASE = new PathInterpolator(.4f, 0, .2f, 1);
    private static final PathInterpolator FACE_TILT_EASE = new PathInterpolator(.22f, 1, .36f, 1);

    private final CardPlane carrier;
    private final Matrix inverseTouch = new Matrix();
    private final float[] cardTouch = new float[2];
    private final float[] controlTouch = new float[2];
    private final ImageView front;
    private final JourneyLegendaryCardFace legendaryFace;
    private final FrameLayout info;
    private final View backdrop;
    private final ImageView panel;
    private final ImageView[] stars = new ImageView[3];
    private final boolean[] paintedEarned = new boolean[3];
    private final ImageView coachHand;
    private final TextView coachCopy;
    private final TextView title;
    private final View leftDivider;
    private final View rightDivider;
    private final StatTile scoreTile;
    private final StatTile comboTile;
    private final StageButton primary;
    private final JourneyCloseControl close;
    private final JourneyCloseSound closeSound;
    private final Stage stage;
    private final Materials materials;
    private final RectF resident;
    private final RectF movingResident = new RectF();
    private final float residentTilt;
    private final float infoTilt;
    private final float frontTilt;
    private final DoubleSupplier residentWaveY;
    private final float initialWaveY;
    private final float density;
    private final Runnable openingImpact;
    private final Consumer<Boolean> beginReturn;
    private final Runnable stopMapImpact;
    private final Runnable returnToMap;
    private final Runnable playStage;
    private final RectF destination = new RectF();
    private ValueAnimator clock;
    private ValueAnimator faceBounce;
    private boolean didBounceInfo;
    private ValueAnimator coachMotion;
    private boolean coachScheduled;
    private boolean coachPainting;
    private boolean entryLanded;
    private boolean entryFlipPlayed;
    private boolean entryDecorating;
    private FutureTask<Void> ctaWork;
    private int ctaGeneration;
    private int ctaWidth, ctaHeight;
    private ReleaseCtaFace ctaFace;
    private ValueAnimator ctaMotion;
    private boolean ctaRevealDue;
    private boolean ctaRevealStarted;
    private static final float CTA_REVEAL_MS = .98f * FLIGHT_MS - 100;
    private static final int CTA_POP_MS = 340;
    private boolean ctaSuspended;
    private boolean controlsAdmitted;
    private JourneyHistoryView history;
    private boolean began;
    private boolean retired;
    private boolean closing;
    private boolean manuallyFlipping;
    private float rotor;
    private float stableRotor;
    private final JourneyPaperMotion.Idle paperIdle = new JourneyPaperMotion.Idle();
    private float currentTilt;
    private int pointer = -1;
    private int pinchPointer = -1;
    private boolean pinchOwnsStream;
    private float pinchStartSpan, pinchScale = 1;
    private int axis;
    private float downX, downY, dragStartRotor;
    private boolean dragStartedOnArtwork, statTapPending;
    private long gestureDownTime;

    JourneyStageCardView(Context context, Stage stage, Materials materials, Bitmap artwork, RectF resident,
                         float residentTilt, DoubleSupplier residentWaveY, Runnable openingImpact,
                         Consumer<Boolean> beginReturn, Runnable stopMapImpact, Runnable returnToMap, Runnable playStage) {
        super(context);
        this.stage = stage;
        closeSound = new JourneyCloseSound(context);
        this.materials = materials;
        this.resident = new RectF(resident);
        this.residentTilt = residentTilt;
        this.residentWaveY = residentWaveY;
        initialWaveY = (float) residentWaveY.getAsDouble();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int direction = random.nextBoolean() ? 1 : -1;
        frontTilt = (float) random.nextDouble(4.75, 6.25) * direction;
        infoTilt = (float) random.nextDouble(2, 3.25) * -direction;
        this.openingImpact = openingImpact;
        this.beginReturn = beginReturn;
        this.stopMapImpact = stopMapImpact;
        this.returnToMap = returnToMap;
        this.playStage = playStage;
        density = getResources().getDisplayMetrics().density;
        setClipChildren(false);
        setMotionEventSplittingEnabled(false);
        setAccessibilityPaneTitle(getResources().getString(R.string.stage_available, stage.number()));

        backdrop = new View(context);
        backdrop.setBackgroundColor(0x80dcb7a3);
        backdrop.setAlpha(0);
        backdrop.setSoundEffectsEnabled(false);
        backdrop.setOnClickListener(v -> requestBack());
        backdrop.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(backdrop, new LayoutParams(-1, -1));

        carrier = new CardPlane(context);
        carrier.setClipChildren(false);
        carrier.setClipToPadding(false);
        carrier.setClickable(true);
        carrier.setVisibility(INVISIBLE);
        addView(carrier, new LayoutParams(1, 1, Gravity.CENTER));
        legendaryFace = stage.legendary() ? new JourneyLegendaryCardFace(context) : null;
        front = legendaryFace == null ? image(artwork) : configureImage(legendaryFace, artwork);
        front.setContentDescription(getResources().getString(R.string.journey_card_artwork, stage.number()));
        front.setFocusable(true);
        carrier.addView(front, new LayoutParams(-1, -1));
        info = new FrameLayout(context);
        info.setClipChildren(false);
        info.setClipToPadding(false);
        carrier.addView(info, new LayoutParams(-1, -1));
        panel = image(materials.panel());
        panel.setScaleType(ImageView.ScaleType.FIT_XY);
        info.addView(panel, new LayoutParams(1, 1));

        for (int index = 0; index < stars.length; index++) {
            ImageView star = image(materials.emptyStar());
            stars[index] = star;
            star.setRotation(index == 0 ? -8 : index == 2 ? 8 : 0);
            info.addView(star, new LayoutParams(1, 1));
        }
        title = label(getResources().getString(R.string.stage_available, stage.number()), 28, true, 0xffcf9373);
        title.setAccessibilityHeading(true);
        title.setContentDescription(getResources().getQuantityString(R.plurals.journey_card_stars,
                stage.stars(), title.getText(), stage.stars()));
        info.addView(title, new LayoutParams(1, 1));
        leftDivider = divider();
        rightDivider = divider();
        info.addView(leftDivider, new LayoutParams(1, 1));
        info.addView(rightDivider, new LayoutParams(1, 1));

        scoreTile = new StatTile(context, materials.highScoreTile(), materials.highScoreIcon(),
                stage.highScore(), R.string.journey_card_high_score, () -> openHistory(false));
        comboTile = new StatTile(context, materials.comboTile(), materials.comboIcon(),
                stage.bestCombo(), R.string.journey_card_best_combo, () -> openHistory(true));
        info.addView(scoreTile, new LayoutParams(1, 1));
        info.addView(comboTile, new LayoutParams(1, 1));

        primary = new StageButton(context);
        primary.setAllCaps(false);
        primary.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        primary.setTextSize(28);
        primary.setTextColor(0xfffff4de);
        primary.setText(stage.resume() ? R.string.journey_card_continue : R.string.journey_card_play);
        primary.setBackground(null);
        primary.setVisibility(INVISIBLE);
        primary.setPadding(0, 0, 0, dp(7));
        primary.setStateListAnimator(null);
        primary.setSoundEffectsEnabled(false);
        primary.setOnClickListener(v -> {
            if (!isSettledInfo()) return;
            primary.accepted();
            AndroidHaptics.emit(this, AndroidHaptics.Style.MEDIUM);
            AndroidGameAudio.cue(this, "cta");
            finish(true, false);
        });
        info.addView(primary, new LayoutParams(1, 1));

        close = closeButton(R.string.journey_card_close, () -> finish(false, false));
        close.setRotation(-infoTilt * 3.03f);
        close.setRotation(-8.1f);
        info.addView(close, new LayoutParams(1, 1));
        coachHand = new ImageView(context);
        coachHand.setImageResource(R.drawable.tutorial_drag_hand);
        coachHand.setScaleType(ImageView.ScaleType.FIT_CENTER);
        coachHand.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        coachHand.setVisibility(INVISIBLE);
        addView(coachHand, new LayoutParams(1, 1));
        coachCopy = label(getResources().getString(R.string.journey_card_drag_coach), 17, true, 0xffcf9373);
        GradientDrawable coachPaper = new GradientDrawable();
        coachPaper.setColor(0xeafff4e3);
        coachPaper.setCornerRadius(dp(12));
        coachCopy.setBackground(coachPaper);
        coachCopy.setElevation(dp(4));
        coachCopy.setVisibility(INVISIBLE);
        addView(coachCopy, new LayoutParams(1, 1));

        View.AccessibilityDelegate flipAction = new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo node) {
                super.onInitializeAccessibilityNodeInfo(host, node);
                node.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.journey_card_flip,
                        getResources().getString(R.string.journey_card_flip)));
            }

            @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == R.id.journey_card_flip && canStartDrag()) {
                    animateFlip(isInfo(stableRotor) ? 1 : -1);
                    return true;
                }
                return super.performAccessibilityAction(host, action, args);
            }
        };
        front.setAccessibilityDelegate(flipAction);
        title.setAccessibilityDelegate(flipAction);
        paintRotor(0);
        setControls(false);
    }

    private View divider() {
        View line = new View(getContext());
        GradientDrawable shade = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] {0x00cf9373, 0x99cfaa85, 0x00cf9373});
        line.setBackground(shade);
        line.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return line;
    }

    private JourneyCloseControl closeButton(int description, Runnable accepted) {
        JourneyCloseControl control = new JourneyCloseControl(getContext(), description, accepted);
        FrameLayout surface = control.artwork;
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(0xfffbefd9);
        outline.setCornerRadius(dp(16));
        surface.setBackground(outline);
        surface.setClipToOutline(true);
        ImageView texture = image(materials.panel());
        texture.setScaleType(ImageView.ScaleType.MATRIX);
        texture.setAlpha(.87f);
        texture.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            float side = r - l;
            if (side <= 0) return;
            Bitmap source = materials.panel();
            Matrix matrix = new Matrix();
            matrix.setScale(side * 326 / 56 / source.getWidth(), side * 506 / 56 / source.getHeight());
            matrix.postTranslate(-side * 244 / 56, -side * 35 / 56);
            texture.setImageMatrix(matrix);
        });
        surface.addView(texture, new LayoutParams(-1, -1));
        ImageView mark = new ImageView(getContext());
        mark.setImageResource(R.drawable.settings_dismiss);
        mark.setImageAlpha(204);
        mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        surface.addView(mark, new LayoutParams(dp(24), dp(24), Gravity.CENTER));
        return control;
    }

    private TextView label(CharSequence text, float size, boolean bold, int color) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(size);
        view.setTypeface(getResources().getFont(bold ? R.font.baloo_extra_bold : R.font.baloo_medium));
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        view.setIncludeFontPadding(false);
        return view;
    }

    private ImageView image(Bitmap bitmap) {
        return configureImage(new ImageView(getContext()), bitmap);
    }

    private ImageView configureImage(ImageView view, Bitmap bitmap) {
        view.setImageBitmap(bitmap);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ReleaseMotion.filter(view.getDrawable());
        return view;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        boolean tablet = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        float scale = Math.max(.01f, Math.min(density * (tablet ? 1.35f : 1),
                Math.min((width - dp(40)) / WIDTH, (height - dp(96)) / HEIGHT)));
        int cardWidth = Math.round(WIDTH * scale), cardHeight = Math.round(HEIGHT * scale);
        destination.set((width - cardWidth) / 2f, (height - cardHeight) / 2f,
                (width + cardWidth) / 2f, (height + cardHeight) / 2f);
        LayoutParams card = (LayoutParams) carrier.getLayoutParams();
        card.width = cardWidth;
        card.height = cardHeight;
        place(panel, 0, 0, WIDTH, HEIGHT + 24, scale);
        float starSpan = 44 * 3 + 8.16f * 2;
        for (int i = 0; i < stars.length; i++) {
            place(stars[i], (WIDTH - starSpan) / 2 + i * 52.16f, i == 1 ? 48 : 56, 44, 44, scale);
        }
        place(title, 0, 118, WIDTH, 36, scale);
        place(leftDivider, 30, 136, 60, 2, scale);
        place(rightDivider, WIDTH - 90, 136, 60, 2, scale);
        place(scoreTile, 24, 166, 138, 176, scale);
        place(comboTile, 164, 166, 138, 176, scale);
        place(primary, (WIDTH - 214.2f) / 2, HEIGHT - 38 - 80.64f, 214.2f, 80.64f, scale);
        LayoutParams primaryFrame = (LayoutParams) primary.getLayoutParams();
        if (ctaWidth != primaryFrame.width || ctaHeight != primaryFrame.height) {
            cancelCtaPreparation();
            ctaWidth = primaryFrame.width;
            ctaHeight = primaryFrame.height;
            stopCtaMotion();
            ctaFace = null;
            primary.setBackground(null);
            refreshPrimary();
        }
        place(close, WIDTH - 54, 14, 56, 56, scale);
        int coachWidth = Math.min(dp(168), Math.round(width * .36f));
        int copyWidth = Math.min(dp(184), width - dp(32));
        place(coachHand, (width - coachWidth) / 2f, height * .56f - coachWidth / 2f,
                coachWidth, coachWidth, 1);
        place(coachCopy, (width - copyWidth) / 2f, height - dp(106), copyWidth, dp(48), 1);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, 28 * scale);
        primary.setTextSize(TypedValue.COMPLEX_UNIT_PX, 28 * scale);
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (!began && !destination.isEmpty()) {
            began = true;
            carrier.setVisibility(VISIBLE);
            closeSound.prepare();
            enter();
        }
        prepareCtaIfNeeded();
    }

    private void prepareCtaIfNeeded() {
        if (!began || retired || closing || ctaSuspended || history != null || ctaFace != null || ctaWork != null
                || ctaWidth <= 0 || ctaHeight <= 0 || !isAttachedToWindow()) return;
        int ticket = ++ctaGeneration;
        int width = ctaWidth, height = ctaHeight;
        FutureTask<Void> request = new FutureTask<>(() -> {
            Bitmap face = ReleaseCtaFace.rasterize(width, height, density);
            if (face == null || Thread.currentThread().isInterrupted()) return null;
            post(() -> {
                if (ticket != ctaGeneration || retired || closing || ctaSuspended || history != null
                        || width != ctaWidth || height != ctaHeight || !isAttachedToWindow()) return;
                ctaWork = null;
                ctaFace = new ReleaseCtaFace(density, true, face);
                primary.setBackground(ctaFace);
                refreshPrimary();
            });
            return null;
        });
        ctaWork = request;
        CTA_PREPARATION.execute(request);
    }

    private void cancelCtaPreparation() {
        ctaGeneration++;
        FutureTask<Void> request = ctaWork;
        ctaWork = null;
        if (request != null) {
            request.cancel(true);
            CTA_PREPARATION.remove(request);
        }
    }

    private void refreshPrimary() {
        boolean visible = ctaFace != null && ctaRevealDue;
        boolean animate = visible && !retired && !closing && !ctaSuspended && history == null
                && !manuallyFlipping && axis == 0 && (!entryLanded || controlsAdmitted)
                && isInfo(rotor) && ValueAnimator.areAnimatorsEnabled();
        if (animate && ctaMotion == null) {
            int entrance = ctaRevealStarted ? 0 : CTA_POP_MS;
            ctaRevealStarted = true;
            ctaMotion = ReleaseMotion.idleClock(10_000, animator -> {
                long time = animator.getCurrentPlayTime();
                float requested = clamp(time / (float) CTA_POP_MS);
                float pose = entrance == 0 ? 1 : backOut(requested, 1.8f);
                primary.setAlpha(clamp(pose));
                primary.setScaleX(pose);
                primary.setScaleY(pose);
                primary.setTranslationY(dp(18) * (1 - pose));
                primary.sampleIdle(time);
                ctaFace.sampleShimmer(time);
            });
            if (entrance != 0) {
                AndroidGameAudio.cue(this, "cleanCTA0");
                primary.setAlpha(0);
                primary.setScaleX(0);
                primary.setScaleY(0);
                primary.setTranslationY(dp(18));
            }
            ctaMotion.start();
        } else if (!animate && (ctaMotion != null || !ValueAnimator.areAnimatorsEnabled())) {
            stopCtaMotion();
            if (visible && !ValueAnimator.areAnimatorsEnabled()) ctaRevealStarted = true;
        }
        primary.setVisibility(visible ? VISIBLE : INVISIBLE);
        primary.setEnabled(visible && controlsAdmitted);
    }

    private void stopCtaMotion() {
        if (ctaMotion != null) ctaMotion.cancel();
        ctaMotion = null;
        primary.setAlpha(1);
        primary.setScaleX(1);
        primary.setScaleY(1);
        primary.setTranslationY(0);
        primary.sampleIdle(0);
        if (ctaFace != null) ctaFace.sampleShimmer(0);
    }

    private final class StageButton extends ModalCtaButton {
        private final float swayX = (float) ThreadLocalRandom.current().nextDouble(-6, 6) * .30f;
        private final float swayY = (float) ThreadLocalRandom.current().nextDouble(4, 8) * .15f;
        private final float swayTilt = (float) ThreadLocalRandom.current().nextDouble(-1.4, 1.4) * .30f;
        private final float restTilt = (float) ThreadLocalRandom.current().nextDouble(-1.6, 1.6);
        private final float idlePeak = (float) ThreadLocalRandom.current().nextDouble(.35, .65);
        private final int idlePeriod = ThreadLocalRandom.current().nextInt(3400, 4601);
        private float idle;
        StageButton(Context context) { super(context); }

        void sampleIdle(long elapsed) {
            idle = ReleaseMotion.idlePeak((elapsed % idlePeriod) / (float) idlePeriod, idlePeak);
            invalidate();
        }

        @Override public void draw(Canvas canvas) {
            int checkpoint = canvas.save();
            canvas.translate(swayX * density * idle, swayY * density * idle);
            canvas.rotate(restTilt + swayTilt * idle, getWidth() / 2f, getHeight() / 2f);
            float scale = 1 + .009f * idle;
            canvas.scale(scale, scale, getWidth() / 2f, getHeight() / 2f);
            super.draw(canvas);
            canvas.restoreToCount(checkpoint);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            float baseline = getBaseline();
            getPaint().setShader(new LinearGradient(0, baseline - getTextSize() * .75f, 0,
                    baseline + getTextSize() * .12f, new int[] {0xfffffced, 0xfffff6e1, 0xfff7e8ce},
                    null, Shader.TileMode.CLAMP));
        }
    }

    private void enter() {
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.stageSpeech(this, stage.stars());
        if (!ValueAnimator.areAnimatorsEnabled()) {
            paintRotor(-180);
            paintCarrier(destination, infoTilt);
            backdrop.setAlpha(1);
            entryLanded = true;
            ctaRevealDue = true;
            finishEntryOrnaments();
            settle(-180);
            return;
        }
        backdrop.setAlpha(0);
        close.setAlpha(0);
        paintCarrier(resident, residentTilt);
        openingImpact.run();
        int starDuration = stage.stars() == 0 ? 0 : FLIGHT_MS - 300 + 516 + 560 + (stage.stars() - 1) * 258;
        startClock(Math.max(FLIGHT_MS + CLOSE_POP_MS, starDuration), elapsed -> {
            float phase = clamp(elapsed / FLIGHT_MS);
            if (phase >= .32f && !entryFlipPlayed) {
                entryFlipPlayed = true;
                closeSound.flip(false);
            }
            float progress = spatial(phase, false);
            paintFlight(resident, destination, residentTilt, infoTilt, progress, 1);
            paintRotor(-180 * flightRotor(phase));
            backdrop.setAlpha(SHADE_EASE.getInterpolation(phase));
            JourneyPaperMotion.paintClose(close, elapsed - FLIGHT_MS, carrier.getWidth() / WIDTH);
            paintEarnedStars(elapsed);
            if (!ctaRevealDue && elapsed >= CTA_REVEAL_MS) {
                ctaRevealDue = true;
                refreshPrimary();
            }
            if (elapsed >= FLIGHT_MS && !entryLanded) {
                entryLanded = true;
                entryDecorating = true;
                stableRotor = -180;
                setControls(true);
                bounceInitialInfo();
            }
        }, () -> {
            entryDecorating = false;
            settle(-180);
            scheduleCoach();
        });
    }

    private void paintEarnedStars(float elapsed) {
        for (int i = 0; i < stage.stars(); i++) {
            float local = elapsed - (FLIGHT_MS - 300) - i * 258;
            float sx, sy;
            if (local < 180) {
                float t = clamp(local / 180);
                sx = mix(1, 1.18f, t * t);
                sy = mix(1, 1.15f, t * t);
            } else if (local < 516) {
                float t = clamp((local - 180) / 336);
                float p = 2.7f * t * t * t - 1.7f * t * t;
                sx = mix(1.18f, 0, p);
                sy = mix(1.15f, 0, p);
            } else {
                if (!paintedEarned[i]) stars[i].setImageBitmap(materials.earnedStar());
                paintedEarned[i] = true;
                float t = clamp((local - 516) / 560) - 1;
                sx = sy = Math.max(0, 1 + 2.8f * t * t * t + 1.8f * t * t);
            }
            stars[i].setScaleX(sx);
            stars[i].setScaleY(sy);
        }
    }

    private void finishEntryOrnaments() {
        paintEarnedStars(2000);
        close.setAlpha(1);
        close.setScaleX(1);
        close.setScaleY(1);
        close.setTranslationY(0);
    }

    private void scheduleCoach() {
        if (coachScheduled || closing || !ValueAnimator.areAnimatorsEnabled()) return;
        coachScheduled = true;
        ValueAnimator cue = ValueAnimator.ofFloat(0, 1);
        cue.setStartDelay(10_000);
        cue.setDuration(2_100);
        cue.setInterpolator(new LinearInterpolator());
        coachMotion = cue;
        cue.addUpdateListener(frame -> {
            coachPainting = true;
            coachHand.setVisibility(VISIBLE);
            coachCopy.setVisibility(VISIBLE);
            float progress = (float) frame.getAnimatedValue();
            float left = ReleaseMotion.idleSample(progress, COACH_TIMES, COACH_SLIDE);
            float angle = ReleaseMotion.idleSample(progress, COACH_TIMES, COACH_ROTATION);
            carrier.setTranslationX(dp(1) * left);
            paintRotor(stableRotor + angle);
            coachHand.setTranslationX(dp(2) * left);
            coachHand.setRotation(-10);
            float opacity = Math.min(clamp(progress / .16f), clamp((1 - progress) / .32f));
            coachHand.setAlpha(opacity);
            coachCopy.setAlpha(opacity);
        });
        cue.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (coachMotion == animation) stopCoach();
            }
        });
        cue.start();
    }

    private static final float[] COACH_TIMES = {0, .28f, .68f, 1};
    private static final float[] COACH_SLIDE = {0, -34, 38, 0};
    private static final float[] COACH_ROTATION = {0, -54, 54, 0};

    private void stopCoach() {
        ValueAnimator previous = coachMotion;
        coachMotion = null;
        if (previous != null) previous.cancel();
        if (!coachPainting) return;
        coachPainting = false;
        carrier.setTranslationX(0);
        paintRotor(stableRotor);
        coachHand.setVisibility(INVISIBLE);
        coachCopy.setVisibility(INVISIBLE);
    }

    void updateArtwork(Bitmap highDensity) { if (!retired && !closing) front.setImageBitmap(highDensity); }

    private void paintCarrier(RectF frame, float tilt) {
        float visibleWidth = Math.max(1, carrier.getWidth());
        float visibleHeight = Math.max(1, carrier.getHeight());
        carrier.setScaleX(frame.width() / visibleWidth);
        carrier.setScaleY(frame.height() / visibleHeight);
        carrier.setTranslationX(frame.centerX() - destination.centerX());
        carrier.setTranslationY(frame.centerY() - destination.centerY());
        carrier.setRotation(tilt);
        currentTilt = tilt;
    }

    private final RectF flightFrame = new RectF();

    private void paintFlight(RectF from, RectF to, float fromTilt, float toTilt, float p, float punch) {
        float dx = to.centerX() - from.centerX(), dy = to.centerY() - from.centerY();
        float distance = (float) Math.hypot(dx, dy);
        float arc = distance < 1 ? 0 : Math.min(dp(34), Math.max(dp(14), distance * .075f))
                * (float) Math.sin(Math.PI * clamp(p));
        float direction = dx >= 0 ? 1 : -1;
        float x = from.centerX() + dx * p + (distance < 1 ? 0 : -dy / distance * arc * direction);
        float y = from.centerY() + dy * p + (distance < 1 ? 0 : dx / distance * arc * direction);
        float width = mix(from.width(), to.width(), p) * punch;
        float height = mix(from.height(), to.height(), p) * punch;
        flightFrame.set(x - width / 2, y - height / 2, x + width / 2, y + height / 2);
        paintCarrier(flightFrame, mix(fromTilt, toTilt, p));
    }

    private void paintRotor(float degrees) {
        rotor = degrees;
        boolean infoFacing = isInfo(degrees);
        front.setVisibility(infoFacing ? INVISIBLE : VISIBLE);
        int faceVisibility = infoFacing ? VISIBLE : INVISIBLE;
        if (info.getVisibility() != faceVisibility) {
            info.setVisibility(faceVisibility);
            if (ctaRevealDue) refreshPrimary();
        }
        carrier.invalidate();
    }

    private void settle(float angle) {
        paintPinchScale(1);
        if (legendaryFace != null) legendaryFace.clearFoil();
        stableRotor = isInfo(angle) ? -180 : 0;
        paintRotor(stableRotor);
        carrier.setTranslationY(0);
        carrier.setRotation(isInfo(stableRotor) ? infoTilt : frontTilt);
        currentTilt = carrier.getRotation();
        manuallyFlipping = false;
        setControls(isInfo(stableRotor));
        startPaperIdle();
    }

    private void startPaperIdle() {
        paperIdle.start(carrier, 7600, 3 * density, true, false,
                legendaryFace != null && !isInfo(stableRotor) ? legendaryFace::sampleIdle : null);
        paperIdle.setForeground(!ctaSuspended && hasWindowFocus());
    }

    private void stopPaperIdle() {
        paperIdle.stop();
        if (legendaryFace != null) legendaryFace.clearFoil();
    }

    private void paintDraggedRotor(float angle) {
        paintRotor(angle);
        if (legendaryFace != null && ValueAnimator.areAnimatorsEnabled() && !ctaSuspended) {
            legendaryFace.sampleDrag(angle);
        }
    }

    private void bounceInitialInfo() {
        if (!ValueAnimator.areAnimatorsEnabled() || didBounceInfo) return;
        stopFaceBounce();
        didBounceInfo = true;
        ValueAnimator next = ValueAnimator.ofFloat(0, FACE_SETTLE_MS);
        faceBounce = next;
        next.setInterpolator(new LinearInterpolator());
        next.setDuration(FACE_SETTLE_MS);
        next.addUpdateListener(value -> {
            float scale = settledFaceScale((float) value.getAnimatedValue());
            info.setScaleX(scale);
            info.setScaleY(scale);
        });
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (faceBounce == animation) stopFaceBounce();
            }
        });
        next.start();
    }

    private void stopFaceBounce() {
        ValueAnimator old = faceBounce;
        faceBounce = null;
        if (old == null) return;
        old.cancel();
        info.setScaleX(1);
        info.setScaleY(1);
    }

    private void setControls(boolean enabled) {
        controlsAdmitted = enabled;
        refreshPrimary();
        close.setEnabled(enabled);
        scoreTile.setEnabled(enabled);
        comboTile.setEnabled(enabled);
        front.setImportantForAccessibility(enabled ? IMPORTANT_FOR_ACCESSIBILITY_NO : IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    private boolean isSettledInfo() {
        return began && !retired && !closing && !manuallyFlipping && controlsAdmitted && isInfo(rotor);
    }

    private boolean canStartDrag() {
        return entryLanded && !retired && !closing && history == null
                && (clock == null || entryDecorating || manuallyFlipping);
    }

    private void animateFlip(float direction) {
        AndroidHaptics.contact(this);
        stopPaperIdle();
        stopCoach();
        entryDecorating = false;
        finishEntryOrnaments();
        float from = rotor;
        float to = flipDestination(stableRotor, from, direction);
        float tilt = currentTilt;
        float y = carrier.getTranslationY();
        float nextTilt = isInfo(to) ? infoTilt : frontTilt;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            settle(to);
            return;
        }
        manuallyFlipping = true;
        closeSound.flip(true);
        setControls(false);
        startClock(MANUAL_FLIP_MS, elapsed -> {
            paintRotor(manualRotor(from, to, elapsed));
            float pose = FACE_TILT_EASE.getInterpolation(clamp(elapsed / MANUAL_FLIP_MS));
            currentTilt = mix(tilt, nextTilt, pose);
            carrier.setRotation(currentTilt);
            carrier.setTranslationY(mix(y, 0, pose));
        }, () -> settle(to));
    }

    private void settleDrag() {
        float from = rotor, y = carrier.getTranslationY();
        float tilt = currentTilt, nextTilt = isInfo(stableRotor) ? infoTilt : frontTilt;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            settle(stableRotor);
            return;
        }
        setControls(false);
        startClock(RETURN_SETTLE_MS, elapsed -> {
            float p = smooth(elapsed / RETURN_SETTLE_MS);
            paintDraggedRotor(mix(from, stableRotor, p));
            currentTilt = mix(tilt, nextTilt, p);
            carrier.setRotation(currentTilt);
            carrier.setTranslationY(mix(y, 0, p));
        }, () -> settle(stableRotor));
    }

    boolean requestBack() {
        if (history != null) {
            history.requestClose();
            return true;
        }
        if (!retired && !closing) finish(false, false);
        return true;
    }

    private void finish(boolean play, boolean frontDrag) {
        if (closing || retired) return;
        closing = true;
        resetPinch();
        stopPaperIdle();
        if (!play) {
            primary.resetContact();
            if (!frontDrag) close.accepted();
            AndroidGameAudio.cue(this, "back");
            AndroidHaptics.contact(this);
        }
        cancelCtaPreparation();
        stopCoach();
        stopFaceBounce();
        setControls(false);
        pointer = -1;
        Runnable completion = play ? playStage : returnToMap;
        if (!ValueAnimator.areAnimatorsEnabled() || !began) {
            stopClock();
            completion.run();
            return;
        }
        float fromAngle = rotor, fromTilt = currentTilt, shade = backdrop.getAlpha();
        float targetAngle = returnDestination(fromAngle, frontDrag);
        float x = destination.centerX() + carrier.getTranslationX();
        float y = destination.centerY() + carrier.getTranslationY();
        float width = destination.width() * carrier.getScaleX();
        float height = destination.height() * carrier.getScaleY();
        RectF current = new RectF(x - width / 2, y - height / 2, x + width / 2, y + height / 2);
        beginReturn.accept(play);
        if (frontDrag) AndroidGameAudio.modalExit(this);
        closeSound.flip(frontDrag);
        int duration = play ? GAMEPLAY_LAUNCH_MS + GAMEPLAY_TRAVEL_MS : FLIGHT_MS;
        startClock(duration, elapsed -> {
            float t = clamp(elapsed / duration);
            float p = play ? smooth((elapsed - GAMEPLAY_LAUNCH_MS) / GAMEPLAY_TRAVEL_MS) : spatial(t, true);
            float launch = play ? clamp(elapsed / GAMEPLAY_LAUNCH_MS) : 1;
            float punch = 1 + .024f * (1 - Math.abs(2 * launch - 1));
            movingResident.set(resident);
            movingResident.offset(0, (float) residentWaveY.getAsDouble() - initialWaveY);
            paintFlight(current, movingResident, fromTilt, residentTilt, p, punch);
            paintRotor(mix(fromAngle, targetAngle, flightRotor(clamp(elapsed / FLIGHT_MS))));
            backdrop.setAlpha(mix(shade, 0, SHADE_EASE.getInterpolation(t)));
        }, completion);
    }

    private boolean hitsCard(float x, float y) {
        cardTouch[0] = x - carrier.getLeft();
        cardTouch[1] = y - carrier.getTop();
        if (!carrier.getMatrix().invert(inverseTouch)) return false;
        inverseTouch.mapPoints(cardTouch);
        return inPlane(cardTouch, carrier);
    }

    private static boolean inPlane(float[] point, View view) {
        return point[0] >= 0 && point[0] <= view.getWidth()
                && point[1] >= 0 && point[1] <= view.getHeight();
    }

    private View infoControlAtTouch() {
        if (!isSettledInfo()) return null;
        if (!info.getMatrix().invert(inverseTouch)) return null;
        controlTouch[0] = cardTouch[0] - info.getLeft();
        controlTouch[1] = cardTouch[1] - info.getTop();
        inverseTouch.mapPoints(controlTouch);
        float x = controlTouch[0], y = controlTouch[1];
        for (View target : new View[] {primary, close, scoreTile, comboTile}) {
            if (!target.isEnabled() || target.getVisibility() != VISIBLE) continue;
            controlTouch[0] = x - target.getLeft();
            controlTouch[1] = y - target.getTop();
            if (!target.getMatrix().invert(inverseTouch)) continue;
            inverseTouch.mapPoints(controlTouch);
            if (inPlane(controlTouch, target)) return target;
        }
        return null;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (history != null) return super.dispatchTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            pinchOwnsStream = false;
            stopCoach();
            pointer = -1;
            axis = 0;
            statTapPending = false;
            if (!canStartDrag() || !hitsCard(event.getX(), event.getY())) {
                return super.dispatchTouchEvent(event);
            }
            View control = infoControlAtTouch();
            if (control == primary || control == close) return super.dispatchTouchEvent(event);
            // Keep the stat tile's normal click until this pointer becomes a drag.
            pointer = event.getPointerId(0);
            gestureDownTime = event.getDownTime();
            if (control != null) statTapPending = super.dispatchTouchEvent(event);
            downX = event.getX();
            downY = event.getY();
            getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        }
        if (pinchOwnsStream) {
            handlePinch(event);
            return true;
        }
        if (pointer < 0) return super.dispatchTouchEvent(event);
        int index = event.findPointerIndex(pointer);
        if (index >= 0 && action == MotionEvent.ACTION_POINTER_DOWN && beginPinch(event, index)) return true;
        if (index < 0 || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
            clearDrag();
            return true;
        }
        float dx = event.getX(index) - downX;
        float dy = event.getY(index) - downY;
        if (axis == 0 && Math.max(Math.abs(dx), Math.abs(dy)) > dp(7) && canStartDrag()) {
            cancelStatTap(event.getEventTime());
            captureDrag(dx, dy);
        }
        if (statTapPending) {
            if (action == MotionEvent.ACTION_UP) {
                statTapPending = false;
                pointer = -1;
            }
            super.dispatchTouchEvent(event);
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (axis == 1) paintDraggedRotor(dragStartRotor + scrubHorizontal(dx, getWidth()));
            if (axis == 2) carrier.setTranslationY(resistedVertical(dy,
                    dy < 0 ? destination.top : getHeight() - destination.bottom));
        } else if (action == MotionEvent.ACTION_UP) {
            int capturedAxis = axis;
            axis = 0;
            pointer = -1;
            if (capturedAxis == 2 && dismissesVertical(dy, destination.height(), density)) {
                finish(false, dragStartedOnArtwork);
            } else if (capturedAxis == 1 && commitsHorizontal(dx, dy, getWidth())) {
                paintDraggedRotor(dragStartRotor + scrubHorizontal(dx, getWidth()));
                animateFlip(Math.copySign(1, dx));
            } else if (capturedAxis != 0) settleDrag();
        }
        return true;
    }

    private boolean beginPinch(MotionEvent event, int first) {
        int second = event.getActionIndex();
        if (axis != 0 || manuallyFlipping || ctaSuspended || !canStartDrag()
                || !hitsCard(event.getX(second), event.getY(second))) return false;
        float span = pinchSpan(event, first, second);
        if (span <= 0) return false;

        cancelStatTap(event.getEventTime());
        stopPaperIdle();
        stopFaceBounce();
        stopCoach();
        if (entryDecorating) {
            stopClock();
            entryDecorating = false;
            finishEntryOrnaments();
        }
        pinchStartSpan = span;
        pinchPointer = event.getPointerId(second);
        pinchOwnsStream = true;
        setControls(false);
        return true;
    }

    private static float pinchSpan(MotionEvent event, int first, int second) {
        return (float) Math.hypot(event.getX(first) - event.getX(second),
                event.getY(first) - event.getY(second));
    }

    private void handlePinch(MotionEvent event) {
        int action = event.getActionMasked();
        if (pinchPointer >= 0) {
            int first = event.findPointerIndex(pointer);
            int second = event.findPointerIndex(pinchPointer);
            int lifted = action == MotionEvent.ACTION_POINTER_UP
                    ? event.getPointerId(event.getActionIndex()) : -1;
            if (first < 0 || second < 0 || action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL || lifted == pointer || lifted == pinchPointer) {
                finishPinch();
            } else if (action == MotionEvent.ACTION_MOVE) {
                paintPinchScale(pinchScale(pinchSpan(event, first, second) / pinchStartSpan));
            }
        }
        // The finger left on the glass never becomes a new flip, CTA or Back gesture.
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) pinchOwnsStream = false;
    }

    private void finishPinch() {
        pinchPointer = -1;
        pointer = -1;
        float from = pinchScale;
        float y = carrier.getTranslationY();
        if (!ValueAnimator.areAnimatorsEnabled() || from == 1) {
            settle(stableRotor);
            return;
        }
        startClock(PINCH_RETURN_MS, elapsed -> {
            float pose = FACE_TILT_EASE.getInterpolation(clamp(elapsed / PINCH_RETURN_MS));
            paintPinchScale(mix(from, 1, pose));
            carrier.setTranslationY(mix(y, 0, pose));
        }, () -> settle(stableRotor));
    }

    private void paintPinchScale(float scale) {
        pinchScale = scale;
        carrier.invalidate();
    }

    private void resetPinch() {
        pinchPointer = -1;
        pinchOwnsStream = false;
        paintPinchScale(1);
    }

    private void captureDrag(float dx, float dy) {
        stopPaperIdle();
        stopFaceBounce();
        if (manuallyFlipping) {
            stopClock();
            manuallyFlipping = false;
            stableRotor = isInfo(rotor) ? -180 : 0;
            stableRotor += 360 * Math.round((rotor - stableRotor) / 360);
        } else if (clock != null) {
            stopClock();
            entryDecorating = false;
            finishEntryOrnaments();
        }
        axis = Math.abs(dx) > Math.abs(dy) * 1.15f ? 1 : 2;
        dragStartedOnArtwork = !isInfo(stableRotor);
        dragStartRotor = rotor;
        setControls(false);
    }

    private void cancelStatTap(long time) {
        if (!statTapPending) return;
        statTapPending = false;
        MotionEvent cancel = MotionEvent.obtain(gestureDownTime, time, MotionEvent.ACTION_CANCEL, downX, downY, 0);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
    }

    private void clearDrag() {
        cancelStatTap(android.os.SystemClock.uptimeMillis());
        boolean dragged = axis != 0;
        axis = 0;
        pointer = -1;
        if (dragged) settleDrag();
    }

    private final class CardPlane extends FrameLayout {
        private final Matrix perspective = new Matrix();
        private final JourneyPaperMotion.Plane historyProjection = new JourneyPaperMotion.Plane();
        private final float[] sourceCorners = new float[8];
        private final float[] projectedCorners = new float[8];

        private final Paint castShadow = new Paint(Paint.ANTI_ALIAS_FLAG);

        CardPlane(Context context) {
            super(context);
            castShadow.setShader(new RadialGradient(0, 0, 1,
                    new int[]{0xffa57c62, 0xa1a57c62, 0x00a57c62},
                    new float[]{0, .42f, 1}, Shader.TileMode.CLAMP));
        }

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            sourceCorners[2] = sourceCorners[4] = width;
            sourceCorners[5] = sourceCorners[7] = height;
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (history != null && !historyProjection.visible()) return;
            int saved = canvas.save();
            if (history != null) canvas.concat(historyProjection.transform());
            canvas.scale(pinchScale, pinchScale, getWidth() / 2f, getHeight() / 2f);
            drawCastShadow(canvas);
            if (projectCorners(rotor, getWidth(), getHeight(), density, getScaleX(), projectedCorners)
                    && perspective.setPolyToPoly(sourceCorners, 0, projectedCorners, 0, 4)) {
                canvas.concat(perspective);
                super.dispatchDraw(canvas);
            }
            canvas.restoreToCount(saved);
        }

        private void drawCastShadow(Canvas canvas) {
            // Paint below the card before projecting its faces. The rotor
            // changes the shadow's width and strength, never its plane.
            float facing = (float) Math.abs(Math.cos(Math.toRadians(rotor)));
            float layoutScale = Math.min(getWidth() / 326f, getHeight() / 481.76f);
            castShadow.setAlpha(Math.round(255 * (.23f + .47f * facing)));
            int saved = canvas.save();
            canvas.translate(getWidth() / 2f, getHeight() + 19 * layoutScale);
            canvas.scale(getWidth() * .595f * (.30f + .70f * facing), getHeight() * .13f);
            canvas.drawCircle(0, 0, 1, castShadow);
            canvas.restoreToCount(saved);
        }
    }

    private void openHistory(boolean combo) {
        if (!isSettledInfo() || history != null) return;
        AndroidGameAudio.cue(this, "cta");
        AndroidHaptics.contact(this);
        stopPaperIdle();
        stopMapImpact.run();
        stopFaceBounce();
        stopClock();
        stopCoach();
        entryDecorating = false;
        finishEntryOrnaments();
        cancelCtaPreparation();
        setControls(false);
        carrier.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        List<HistoryPoint> rows = combo ? stage.combos() : stage.scores();
        JourneyHistoryView detail = new JourneyHistoryView(getContext(), combo, rows, materials,
                this::paintHistoryHandoff, this::finishHistory);
        history = detail;
        refreshPrimary();
        addView(detail, new LayoutParams(-1, -1));
        detail.post(() -> {
            if (history == detail && !retired) detail.enter();
        });
    }

    private void paintHistoryHandoff(boolean returning, float elapsed) {
        float progress = clamp(elapsed / JourneyPaperMotion.DURATION_MS);
        JourneyPaperMotion.Pose pose = returning ? JourneyPaperMotion.enter(progress) : JourneyPaperMotion.exit(progress);
        carrier.setVisibility(returning || progress < 1 ? VISIBLE : INVISIBLE);
        float unit = carrier.getWidth() / WIDTH;
        carrier.setScaleX(pose.scale());
        carrier.setScaleY(pose.scale());
        carrier.setRotation(infoTilt + pose.tilt());
        carrier.setTranslationX(-(float) Math.sin(Math.toRadians(infoTilt)) * pose.y() * density);
        carrier.setTranslationY((float) Math.cos(Math.toRadians(infoTilt)) * pose.y() * density);
        carrier.historyProjection.pose(pose, carrier.getWidth(), carrier.getHeight(), density, 1050 * density, .5f);
        carrier.invalidate();
        if (returning) JourneyPaperMotion.paintClose(close, elapsed - JourneyPaperMotion.CLOSE_DELAY_MS, unit);
    }

    private void finishHistory() {
        JourneyHistoryView detail = history;
        if (detail == null || retired) return;
        history = null;
        removeView(detail);
        carrier.setAlpha(1);
        carrier.setVisibility(VISIBLE);
        carrier.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        paintCarrier(destination, infoTilt);
        setControls(true);
        startPaperIdle();
        prepareCtaIfNeeded();
        closeSound.prepare();
    }

    void pauseMotion() {
        paperIdle.setForeground(false);
        if (legendaryFace != null) legendaryFace.clearFoil();
        ctaSuspended = true;
        primary.resetContact();
        stopCtaMotion();
        cancelCtaPreparation();
        closeSound.stop();
        close.suspendFeedback();
        if (history != null) history.pauseMotion();
        if (pinchPointer >= 0) {
            pointer = -1;
            resetPinch();
            settle(stableRotor);
        } else if (pointer >= 0) clearDrag();
        if (clock != null) clock.pause();
        if (faceBounce != null) faceBounce.pause();
        if (coachMotion != null) coachMotion.pause();
    }

    void resumeMotion() {
        paperIdle.setForeground(true);
        ctaSuspended = false;
        refreshPrimary();
        prepareCtaIfNeeded();
        closeSound.prepare();
        close.resumeFeedback();
        if (history != null) history.resumeMotion();
        if (clock != null && clock.isPaused()) clock.resume();
        if (faceBounce != null && faceBounce.isPaused()) faceBounce.resume();
        if (coachMotion != null && coachMotion.isPaused()) coachMotion.resume();
    }

    void retire() {
        retired = true;
        resetPinch();
        primary.resetContact();
        stopCtaMotion();
        stopPaperIdle();
        closeSound.stop();
        cancelCtaPreparation();
        stopClock();
        stopFaceBounce();
        stopCoach();
    }

    @Override protected void onDetachedFromWindow() {
        retire();
        super.onDetachedFromWindow();
    }

    private void startClock(long duration, java.util.function.Consumer<Float> sample, Runnable completed) {
        stopClock();
        ValueAnimator next = ValueAnimator.ofFloat(0, duration);
        clock = next;
        next.setDuration(duration);
        next.setInterpolator(new LinearInterpolator());
        next.addUpdateListener(value -> sample.accept((float) value.getAnimatedValue()));
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (clock != animation || retired) return;
                clock = null;
                completed.run();
            }
        });
        next.start();
    }

    private void stopClock() {
        ValueAnimator old = clock;
        clock = null;
        if (old != null) old.cancel();
    }

    private static void place(View child, float x, float y, float width, float height, float scale) {
        LayoutParams frame = (LayoutParams) child.getLayoutParams();
        frame.width = Math.max(1, Math.round(width * scale));
        frame.height = Math.max(1, Math.round(height * scale));
        frame.leftMargin = Math.round(x * scale);
        frame.topMargin = Math.round(y * scale);
    }

    private int dp(float value) { return Math.round(value * density); }

    private final class StatTile extends FrameLayout {
        private static final float VALUE_SIZE = 26;
        private final ImageView icon;
        private final TextView value;
        private final TextView caption;

        StatTile(Context context, Bitmap texture, Bitmap iconArt, String amount, int copy, Runnable action) {
            super(context);
            setClipChildren(false);
            ImageView surface = image(texture);
            surface.setScaleType(ImageView.ScaleType.FIT_XY);
            addView(surface, new LayoutParams(-1, -1));
            IconTapFeedback.Image animatedIcon = new IconTapFeedback.Image(context);
            animatedIcon.setImageBitmap(iconArt);
            animatedIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            animatedIcon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            ReleaseMotion.filter(animatedIcon.getDrawable());
            icon = animatedIcon;
            addView(icon, new LayoutParams(1, 1));
            value = label(amount, VALUE_SIZE, true, 0xffec7045);
            value.setTypeface(getResources().getFont(R.font.baloo_bold));
            caption = label(getResources().getString(copy), 18, false, 0xffcf9373);
            value.setSingleLine(true);
            caption.setSingleLine(true);
            addView(value, new LayoutParams(1, 1));
            addView(caption, new LayoutParams(1, 1));
            setFocusable(true);
            setContentDescription(caption.getText() + ", " + amount);
            value.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            animatedIcon.contact.bind(this, true, action);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            float scale = Math.min(MeasureSpec.getSize(widthSpec) / 138f, MeasureSpec.getSize(heightSpec) / 176f);
            place(icon, 31, 16, 76, 76, scale);
            place(value, 6, 89, 126, 40, scale);
            place(caption, 6, 126, 126, 25, scale);
            float valueSize = VALUE_SIZE * scale;
            value.setTextSize(TypedValue.COMPLEX_UNIT_PX, valueSize);
            float valueWidth = value.getPaint().measureText(value.getText().toString());
            if (valueWidth > 126 * scale) {
                value.setTextSize(TypedValue.COMPLEX_UNIT_PX, valueSize * (126 * scale / valueWidth));
            }
            caption.setTextSize(TypedValue.COMPLEX_UNIT_PX, 18 * scale);
            super.onMeasure(widthSpec, heightSpec);
        }
    }
}
