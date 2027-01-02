package com.taptapdesign.stacktosix;

import static com.taptapdesign.stacktosix.AndroidHaptics.Style.ERROR;
import static com.taptapdesign.stacktosix.AndroidHaptics.Style.HEAVY;
import static com.taptapdesign.stacktosix.AndroidHaptics.Style.LIGHT;
import static com.taptapdesign.stacktosix.AndroidHaptics.Style.MEDIUM;
import static com.taptapdesign.stacktosix.AndroidHaptics.Style.SELECTION;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowInsets;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

import static com.taptapdesign.stacktosix.JourneyRewardCardView.COVER_SCALE;

/** Finite presentation of the already-resolved Journey attempt. */
final class JourneyResultView extends FrameLayout {
    private static final int ORANGE = 0xffe77449;
    private static final int BROWN = 0xffcf9373;
    private static final int EXIT_STAGGER = 60;
    private static final float COMBO_START = 1.814f;
    private static final float EFFICIENCY_START = 3.774f;
    private static final float REWARD_REVEALED_SCALE = 1.10f;
    private static final int REWARD_ART_ENTRY = 371;
    private static final int REWARD_ART_SETTLED = REWARD_ART_ENTRY + 600;
    private static final float REWARD_CAPTION_DURATION = .56f / 1.56f;
    private static final float REWARD_GLYPH_STAGGER = .048f;
    private static final int COLLECT_CONTACT = 400;
    private static final int COLLECT_TURN = 155;
    private static final int COLLECT_COLLAPSE = 464;
    private static final float[] CLEAN_EXIT_SCALE = {0, .08f, -.04f, .05f, -.02f};
    private static final PathInterpolator CLEAN_ENTER = new PathInterpolator(.68f, -.8f, .265f, 1.8f);
    private static final PathInterpolator FAIL_ENTER = new PathInterpolator(.68f, -.6f, .32f, 1.4f);
    private static final PathInterpolator PAPER_EASE = new PathInterpolator(.25f, .1f, .25f, 1);
    private static final PathInterpolator BONUS_PULSE = new PathInterpolator(.34f, 1.56f, .64f, 1);
    private static final PathInterpolator STAR_PULSE = new PathInterpolator(.42f, 0, .58f, 1);
    private static final int[][] CUE_SIZES = {
            {92, 98, 104}, {66, 72, 80}, {30, 36, 44, 50}, {66, 72, 80}, {92, 98, 104},
            {30, 36, 44, 50}, {66, 72, 80}, {30, 36, 44, 50}, {92, 98, 104}
    };
    private static final float[] CARD_ENTER_TIMES = {0, .42f, .65f, .81f, .93f, 1};
    private static final float[] CARD_ENTER_SCALE = {0, 1.125f, .90f, 1.08f, .975f, 1};
    private static final float[] SHAKE_TIMES = {0, .12f, .24f, .38f, .54f, 1};
    private static final float[] SHAKE_X = {0, 22, -18.7f, 12.1f, -5.5f, 0};
    private static final float[] SHAKE_Y = {0, -9.9f, 7.7f, -5.5f, 2.64f, 0};
    private final boolean clean;
    private final boolean arcadeRoundReached;
    private final boolean arcade;
    private final boolean cleanSummary, scoreOnlyArcadeSummary;
    private final BooleanSupplier arcadeNewRecord;
    private final JourneyResultCelebration celebration;
    private boolean legendaryReward;
    private boolean rewardArtPainted;
    private boolean collectPending;
    private Runnable prepareWorldReturn = () -> {};
    private final int base, total, combo, efficiency, earned;
    private final float density;
    private final Runnable exitAction;
    private final BooleanSupplier commit;
    private final boolean advanceArcade;
    private final Runnable advanceArcadeAction;
    private final ArcadeRoundCue roundCue;
    private static final int ANNOUNCEMENT_ENTRY_START_MS = 200;
    private final boolean showClearAnnouncement;
    private final IntConsumer boardDeparture;
    private final double boardDiceDepartureDuration;
    private final FrameLayout paper, resultContent, bonusGroup;
    private final FrameLayout announcement;
    private final FrameLayout reward;
    private final JourneyRewardCardView rewardCard;
    private final RewardHeading introRewardTitle, rewardTitle;
    private final JourneyMagicCard magicCard;
    private final TextView introRewardCopy, rewardCopy, rewardCoach;
    private final Runnable showRewardCoach = this::showCollectCoach;
    private float dragX, dragY, dragStartAngle;
    private enum RewardDrag { UNDECIDED, HORIZONTAL, VERTICAL, CANCELLED }
    private RewardDrag dragAxis;
    private boolean trackingReward;
    private boolean rewardPinchStream, rewardPinchReturning;
    private int rewardFirstPointer, rewardSecondPointer = -1;
    private float rewardPinchStart, rewardZoom = 1;
    private static final PathInterpolator PINCH_RETURN_EASE = new PathInterpolator(.22f, 1, .36f, 1);
    private final android.graphics.Bitmap rewardArt;
    private final String rewardName;
    private boolean revealed, rewardAnimating;
    private final int cueExit, boardExitStart, boardExitEnd;
    private final TextView[] letters;
    private final float[] cueSizes, cueBounces, cueTurns;
    private final float cueTilt, thumbTilt;
    private final TextView title, label, score, status, bonus, bonusLabel;
    private final ImageView[] stars = new ImageView[3], filled = new ImageView[3];
    private final ImageView thumb;
    private final boolean puppyThumb;
    private boolean announcementAudioPlayed;
    private final View thumbShadow;
    private final ModalCtaButton primary, secondary;
    private final NumberFormat number = NumberFormat.getIntegerInstance(Locale.GERMANY);
    private ValueAnimator clock;
    private boolean leaving;
    private Runnable developerRewardFinish;
    private int lastScore = -1;
    private int layoutWidth = -1, layoutHeight = -1;

    JourneyResultView(Context context, boolean clean, boolean arcade, boolean arcadeReached, boolean tutorial, int board, int base, int total,
                      int combo, int efficiency, int earned, boolean highScore,
                      android.graphics.Bitmap rewardArt, String rewardName, String primaryTitle, String secondaryTitle,
                      Runnable primaryAction, Runnable secondaryAction, Runnable exitAction, BooleanSupplier commit,
                      IntConsumer boardDeparture, double boardDiceDepartureDuration, int failedDepartureMs,
                      BoardHudCoinFlight coinArtwork, BooleanSupplier arcadeNewRecord) {
        super(context);
        this.clean = clean || arcadeReached;
        this.arcade = arcade;
        arcadeRoundReached = arcade && board >= 2;
        this.arcadeNewRecord = arcadeNewRecord;
        showClearAnnouncement = clean;
        cleanSummary = this.clean && (!arcade || arcadeReached || tutorial);
        scoreOnlyArcadeSummary = arcadeReached && combo == 0 && efficiency == 0;
        legendaryReward = earned == 3;
        advanceArcade = arcade && clean && !tutorial;
        advanceArcadeAction = primaryAction;
        this.base = base;
        this.total = total;
        this.combo = combo;
        this.efficiency = efficiency;
        this.earned = earned;
        this.rewardArt = rewardArt;
        this.rewardName = rewardName;
        this.exitAction = exitAction;
        this.commit = commit;
        this.boardDeparture = boardDeparture;
        this.boardDiceDepartureDuration = boardDiceDepartureDuration;
        density = getResources().getDisplayMetrics().density;
        setClickable(true);
        announcement = new FrameLayout(context);
        addView(announcement, new LayoutParams(-1, -1));
        String cue = showClearAnnouncement ? "CLEARED" : "NO Moves";
        cueExit = clean ? 200 + (cue.length() - 1) * 50 + 540 + 680 : 1530;
        int cueEnd = cueExit + (cue.length() - 1) * EXIT_STAGGER + 600;
        boardExitStart = clean ? 0 : cueEnd + (arcade ? 40 : 60);
        boardExitEnd = clean ? cueEnd + 300 : boardExitStart + failedDepartureMs;
        announcement.setContentDescription(cue);
        letters = new TextView[cue.length()];
        cueSizes = new float[letters.length];
        cueBounces = new float[letters.length];
        cueTurns = new float[letters.length];
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int bucketStart = random.nextInt(CUE_SIZES.length);
        cueTilt = (float) random.nextDouble(-15, 15);
        thumbTilt = showClearAnnouncement ? (float) random.nextDouble(-20, 20) : 0;
        for (int i = 0; i < cue.length(); i++) {
            letters[i] = text(announcement, String.valueOf(cue.charAt(i)), ORANGE, true);
            letters[i].setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            int[] bucket = CUE_SIZES[(bucketStart + i) % CUE_SIZES.length];
            int minSize = i == 0 || !showClearAnnouncement && (i == 1 || i == 3) ? 75 : 28;
            cueSizes[i] = cue.charAt(i) == ' ' ? 64 : Math.max(minSize, bucket[random.nextInt(bucket.length)]
                    + (float) random.nextDouble(-5, 5));
            cueBounces[i] = (float) random.nextDouble(1.02, 1.08);
            cueTurns[i] = (float) random.nextDouble(12, 20);
            int ink = Math.round((float) random.nextDouble(.8, 1) * 255);
            letters[i].setTextColor(ORANGE & 0x00ffffff | ink << 24);
        }
        thumbShadow = new View(context) {
            private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
                if (width > 0) shadowPaint.setShader(new android.graphics.RadialGradient(width / 2f, width / 2f,
                        width / 2f, new int[] {0x4aa46b48, 0x20a46b48, 0x00a46b48},
                        new float[] {0, .54f, 1}, Shader.TileMode.CLAMP));
            }
            @Override protected void onDraw(Canvas canvas) {
                if (getWidth() == 0) return;
                int saved = canvas.save();
                canvas.scale(1, getHeight() / (float) getWidth());
                canvas.drawCircle(getWidth() / 2f, getWidth() / 2f, getWidth() / 2f, shadowPaint);
                canvas.restoreToCount(saved);
            }
        };
        thumbShadow.setAlpha(0);
        thumbShadow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (showClearAnnouncement) announcement.addView(thumbShadow);
        puppyThumb = showClearAnnouncement && random.nextBoolean();
        thumb = image(announcement, puppyThumb ? R.drawable.result_paw : R.drawable.result_thumb);
        thumb.setVisibility(showClearAnnouncement ? VISIBLE : GONE);
        roundCue = advanceArcade && ValueAnimator.areAnimatorsEnabled()
                ? new ArcadeRoundCue(context, getResources().getString(R.string.arcade_round_number, board + 1)) : null;
        if (roundCue != null) addView(roundCue, 0, new LayoutParams(-1, -1));
        paper = new FrameLayout(context);
        paper.setClipChildren(false);
        addPaperSurface(paper);
        celebration = cleanSummary ? new JourneyResultCelebration(context, board, arcade ? coinArtwork : null) : null;
        if (celebration != null && !arcade) paper.addView(celebration, new LayoutParams(-1, -1));
        addView(paper, new LayoutParams(-1, -1));
        paper.setAccessibilityPaneTitle(arcade ? "Arcade result" : clean ? "Clean Board" : "Stage result");
        if (this.clean) {
            resultContent = new FrameLayout(context);
            resultContent.setClipChildren(false);
            resultContent.setClipToPadding(false);
            paper.addView(resultContent, new LayoutParams(-1, -1));
        } else {
            resultContent = paper;
        }
        for (int i = 0; i < stars.length; i++) {
            stars[i] = image(resultContent, R.drawable.result_star_empty);
            filled[i] = image(resultContent, R.drawable.result_star);
            filled[i].setVisibility(i < earned ? VISIBLE : INVISIBLE);
            stars[i].setRotation(i == 0 ? -8 : i == 2 ? 8 : 0);
            filled[i].setRotation(stars[i].getRotation());
        }
        title = text(resultContent, cleanSummary ? JourneyResultHeadline.clean()
                : this.clean ? "Clean board!" : "Oops!", ORANGE, true);
        label = text(resultContent, highScore ? "NEW High score" : "Your score", BROWN, false);
        if (cleanSummary && highScore) setAccent(label, "NEW High score", 0, 3);
        score = text(resultContent, "0", ORANGE, true);
        String world = board > 20 ? "Area 55" : board > 10 ? "Beach" : "Forest";
        String location = arcade ? (tutorial ? getResources().getString(R.string.arcade_tutorial)
                : getResources().getString(R.string.arcade_round_number, board))
                : String.format(Locale.ROOT, "%s %02d", world, (board - 1) % 10 + 1);
        status = text(resultContent, location + (arcadeReached ? " reached" : clean ? " cleared" : " not cleared"), BROWN, false);
        if (!this.clean) status.setTypeface(getResources().getFont(R.font.baloo_semi_bold));
        bonusGroup = new FrameLayout(context);
        bonusGroup.setClipChildren(false);
        bonusGroup.setClipToPadding(false);
        if (cleanSummary) resultContent.addView(bonusGroup, new LayoutParams(1, 1));
        FrameLayout bonusParent = cleanSummary ? bonusGroup : resultContent;
        bonus = text(bonusParent, "", ORANGE, true);
        bonusLabel = text(bonusParent, "", BROWN, false);
        if (cleanSummary) {
            var semibold = getResources().getFont(R.font.baloo_semi_bold);
            label.setTypeface(semibold);
            status.setTypeface(semibold);
            bonusLabel.setTypeface(semibold);
            score.setSingleLine(true);
            bonus.setSingleLine(true);
            bonusLabel.setSingleLine(true);
        }
        if (!this.clean) for (View view : new View[]{label, score, bonus, bonusLabel}) view.setVisibility(GONE);
        primary = button(primaryTitle, true, primaryAction);
        secondary = button(secondaryTitle, false, secondaryAction);
        if (celebration != null) {
            if (arcade) paper.addView(celebration, new LayoutParams(-1, -1));
            else if (celebration.foreground() != null) paper.addView(celebration.foreground(), new LayoutParams(-1, -1));
        }
        paper.setVisibility(INVISIBLE);
        reward = new FrameLayout(context);
        reward.setClipChildren(false);
        addPaperSurface(reward);
        reward.setVisibility(INVISIBLE);
        addView(reward, new LayoutParams(-1, -1));
        introRewardTitle = configureText(reward, new RewardHeading(context), "New Reward", ORANGE, true);
        introRewardCopy = text(reward, "Tap the card to reveal", BROWN, false);
        rewardTitle = configureText(reward, new RewardHeading(context),
                legendaryReward ? "Legendary!" : "Common", ORANGE, true);
        rewardCopy = text(reward, "", BROWN, false);
        rewardTitle.setVisibility(INVISIBLE);
        rewardCopy.setVisibility(INVISIBLE);
        magicCard = new JourneyMagicCard(context);
        reward.addView(magicCard, new LayoutParams(-1, -1));
        rewardCard = new JourneyRewardCardView(context);
        rewardCard.setCoverArtwork();
        rewardCard.setScaleType(ImageView.ScaleType.FIT_CENTER);
        rewardCard.setFaceMode(true, false);
        reward.addView(rewardCard);
        rewardCard.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        rewardCard.setContentDescription("Reveal reward");
        rewardCard.setOnClickListener(v -> advanceReward());
        rewardCard.setOnTouchListener((view, event) -> handleRewardDrag(event));

        rewardCoach = text(reward, "", BROWN, true);
        setAccent(rewardCoach, "Tap to collect", 0, 3);
        GradientDrawable coachPaper = new GradientDrawable();
        coachPaper.setColor(0xeafff4e3);
        coachPaper.setCornerRadius(12 * density);
        rewardCoach.setBackground(coachPaper);
        rewardCoach.setElevation(4 * density);
        rewardCoach.setAlpha(0);
        rewardCoach.setVisibility(INVISIBLE);
        setControls(false);
    }

    void setInterimArtwork(JourneyMagicCard.Source source) {
        magicCard.setSource(source);
    }

    void setRewardRarity(boolean legendary) {
        legendaryReward = legendary;
        rewardTitle.setText(legendary ? "Legendary!" : "Common");
    }

    void setPrepareWorldReturn(Runnable action) {
        prepareWorldReturn = action;
    }

    private void addPaperSurface(FrameLayout parent) {
        parent.addView(new AppPaperSurface(getContext()), new LayoutParams(-1, -1));
    }

    private static void setAccent(TextView label, String copy, int first, int end) {
        SpannableString styled = new SpannableString(copy);
        if (end > first) {
            styled.setSpan(new ForegroundColorSpan(ORANGE), first, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        label.setText(styled);
    }

    private TextView text(FrameLayout parent, String copy, int color, boolean heavy) {
        return configureText(parent, new TextView(getContext()), copy, color, heavy);
    }

    private <T extends TextView> T configureText(FrameLayout parent, T view, String copy, int color, boolean heavy) {
        view.setText(copy);
        view.setGravity(Gravity.CENTER);
        view.setIncludeFontPadding(false);
        view.getPaint().setSubpixelText(true);
        view.getPaint().setLinearText(true);
        view.setTextColor(color);
        view.setTypeface(getResources().getFont(heavy ? R.font.baloo_extra_bold : R.font.baloo_bold));
        parent.addView(view);
        return view;
    }

    private ImageView image(FrameLayout parent, int art) {
        ImageView image = new ImageView(getContext());
        image.setImageResource(art);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        parent.addView(image);
        return image;
    }

    private ModalCtaButton button(String copy, boolean warm, Runnable action) {
        ModalCtaButton button = new ModalCtaButton(getContext());
        button.setText(copy);
        button.setAllCaps(false);
        button.setTextColor(warm ? 0xfffff4d9 : BROWN);
        button.setIncludeFontPadding(false);
        button.setGravity(Gravity.CENTER);
        button.setPadding(0, 0, 0, 0);
        button.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        if (warm) button.setBackground(new ReleaseCtaFace(density));
        else button.setBackground(ReleaseCtaFace.bundled(getContext(), R.drawable.end_run_exit));
        button.setStateListAnimator(null);
        button.setSoundEffectsEnabled(false);
        button.setOnClickListener(v -> leave(action, warm, true));
        paper.addView(button);
        return button;
    }

    void placeArcadeRoundClouds(float top, float bottom) {
        if (roundCue != null) roundCue.placeBoardClouds(top, bottom);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        if (width != layoutWidth || height != layoutHeight) {
            layoutWidth = width;
            layoutHeight = height;
            configureGeometry(width, height);
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    private void configureGeometry(int width, int height) {
        float center = width * .5f;
        if (!clean) {
            configureFailurePaper(width, height);
        } else if (cleanSummary) {
            configureJourneyPaper(width, height);
        } else {
            float u = Math.min(density * 1.12f, Math.min(width / 370f, height / 610f));
            float groupTop = (height - 596 * u) / 2;
            resultContent.setPivotX(center);
            resultContent.setPivotY(groupTop + 211 * u);
            layoutResultStars(center, groupTop + 56 * u, 78 * u, u);
            line(title, center, groupTop + 172 * u, 340 * u, 64 * u, 40 * u);
            line(label, center, groupTop + 238 * u, 300 * u, 28 * u, 18 * u);
            line(score, center, groupTop + 268 * u, 345 * u, 94 * u, 80 * u);
            line(status, center, groupTop + 376 * u, 320 * u, 36 * u, 18 * u);
            line(bonus, center, groupTop + 353 * u, 300 * u, 42 * u, 36 * u);
            line(bonusLabel, center, groupTop + 394 * u, 300 * u, 25 * u, 18 * u);
            layoutActions(width, center, groupTop + 440 * u, u);
        }

        float w = width / density, h = height / density;
        boolean tablet = w >= 600 && h >= 850 && h > w;
        float unit = density * (tablet ? Math.min(w / 390, h / 844) : 1);
        float referenceWidth = tablet ? 390 : w;
        float referenceHeight = tablet ? 844 : h;
        float[] advances = new float[letters.length];
        float rowWidth = 0, rowHeight = 0;
        for (int i = 0; i < letters.length; i++) {
            letters[i].setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, cueSizes[i] * unit);
            advances[i] = letters[i].getPaint().measureText(letters[i].getText().toString());
            rowWidth += advances[i];
            rowHeight = Math.max(rowHeight, cueSizes[i] * unit);
        }
        float overlap = 4.2f * unit;
        rowWidth -= overlap * (letters.length - 1);
        float fit = Math.min(1, (Math.min(referenceWidth * .84f, 440) - 36) * unit / Math.max(1, rowWidth));
        float thumbSize = Math.min(referenceWidth * (referenceHeight <= 720 ? .46f : .58f),
                referenceHeight <= 720 ? 230 : 300) * unit;
        float groupY = center - rowWidth * fit / 2;
        float cueTop = showClearAnnouncement ? (height - rowHeight * fit - 18 * unit - thumbSize) / 2
                : (height - rowHeight * fit) / 2;
        for (int i = 0; i < letters.length; i++) {
            float x = groupY + advances[i] * fit / 2;
            line(letters[i], x, cueTop - rowHeight * fit * .16f,
                    Math.max(1, (advances[i] + 14 * unit) * fit), rowHeight * fit * 1.32f, cueSizes[i] * unit * fit);
            letters[i].setCameraDistance(1000 * density);
            float horizontal = x - center;
            letters[i].setTranslationY(horizontal * (float) Math.tan(Math.toRadians(cueTilt)));
            letters[i].setRotation(cueTilt);
            groupY += (advances[i] - overlap) * fit;
        }
        place(thumb, center, cueTop + rowHeight * fit + 18 * unit, thumbSize, thumbSize);
        thumb.setPivotY(.74f * thumbSize);
        if (showClearAnnouncement) place(thumbShadow, center, cueTop + rowHeight * fit + 30 * unit + thumbSize,
                thumbSize * .74f, thumbSize * .10f);
        float margin = Math.min(132 * density, Math.max(84 * density, height * .135f));
        float rewardTitleSize = Math.min(64 * density, Math.max(44 * density, width * .094f));
        float rewardCopySize = Math.min(32 * density, Math.max(23 * density, width * .051f));
        float rewardTitleHeight = .95f * rewardTitleSize;
        float rewardCopyHeight = 1.2f * rewardCopySize;
        float rewardSubtitleTop = margin + rewardTitleHeight + 10 * density;
        float captionBottom = rewardSubtitleTop + rewardCopyHeight;
        WindowInsets insets = getRootWindowInsets();
        float bottomSafe = insets == null ? 0 : insets.getStableInsetBottom();
        float cardFloor = height - Math.max(40 * density, bottomSafe);
        float laneTop = captionBottom + 18 * density;
        float centerY = (laneTop + cardFloor) / 2 - 12 * density;
        float tabletScale = width >= 600 * density && height >= 850 * density && height > width
                ? Math.max(1, width / (820 * density)) : 1;
        float aspect = 458f / 310;
        float revealClearance = 52 * density;
        float fittedHeight = Math.max(1, (cardFloor - centerY - revealClearance) * 2 / REWARD_REVEALED_SCALE);
        float cardWidth = Math.min(Math.min(width * .68f, 380 * density) * tabletScale,
                fittedHeight / aspect);
        float cardHeight = cardWidth * aspect;
        place(rewardCard, center, centerY - cardHeight / 2, cardWidth, cardHeight);
        magicCard.setCardGeometry(center, centerY, cardHeight * COVER_SCALE);
        line(rewardCoach, center, cardFloor - 48 * density, Math.min(184 * density, width - 32 * density),
                48 * density, 17 * density);
        rewardTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, rewardTitleSize);
        android.graphics.Paint.FontMetrics titleMetrics = rewardTitle.getPaint().getFontMetrics();
        float unclippedTitleHeight = Math.max(rewardTitleHeight,
                (float) Math.ceil(titleMetrics.descent - titleMetrics.ascent) + 2f);
        float titleTop = margin - 16 * density - (unclippedTitleHeight - rewardTitleHeight) / 2f;
        introRewardTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, rewardTitleSize);
        place(introRewardTitle, center, titleTop, width, unclippedTitleHeight);
        place(rewardTitle, center, titleTop, width, unclippedTitleHeight);
        line(introRewardCopy, center, rewardSubtitleTop, width, rewardCopyHeight, rewardCopySize);
        line(rewardCopy, center, rewardSubtitleTop, width, rewardCopyHeight, rewardCopySize);
    }

    private void configureFailurePaper(int width, int height) {
        float viewportWidth = width / density, viewportHeight = height / density;
        boolean tablet = viewportWidth >= 600 && viewportHeight >= 850 && viewportHeight > viewportWidth;
        float referenceWidth = tablet ? 390 : viewportWidth;
        float starSize = Math.min(90, Math.max(60, referenceWidth * .2f));
        float contentWidth = Math.min(340, referenceWidth * .88f) - 64;
        float cardHeight = starSize + 180 + 56;
        float outerHeight = cardHeight + 18 + 2 * 80.64f + 12;
        float unit = Math.min(density, Math.min(width / 320f, height / outerHeight));
        float center = width / 2f, centerY = height / 2f;
        if (tablet) {
            WindowInsets insets = getRootWindowInsets();
            int safeTop = insets == null ? 0 : insets.getStableInsetTop();
            int safeBottom = insets == null ? 0 : insets.getStableInsetBottom();
            // iOS projects the complete phone result, centered on its visible envelope.
            float envelopeHeight = outerHeight - 24 - 4.8f;
            float availableHeight = viewportHeight - (safeTop + safeBottom) / density - 64;
            unit = .77f * density * Math.max(0, Math.min((viewportWidth - 48) / 390,
                    availableHeight / (envelopeHeight + 24)));
            centerY += (safeTop - safeBottom) / 2f - (24 - 4.8f) * unit / 2f;
        }
        float top = centerY - outerHeight * unit / 2;
        float starTop = top + 40 * unit;
        layoutResultStars(center, starTop, starSize * unit, unit);
        float titleTop = starTop + (starSize + 64) * unit;
        inkLine(title, center, titleTop, contentWidth * unit, 56 * unit, 56 * unit);
        inkLine(status, center, titleTop + 68 * unit, contentWidth * unit, 24 * unit, 18 * unit);
        layoutActions(tablet ? referenceWidth * unit : width, center, top + (cardHeight + 18) * unit, unit);
    }

    private void layoutResultStars(float center, float top, float size, float unit) {
        for (int i = 0; i < stars.length; i++) {
            float x = center + (i - 1) * (size + 16 * unit);
            float y = top - (i == 1 ? 16 * unit : 0);
            place(stars[i], x, y, size, size);
            place(filled[i], x, y, size, size);
        }
    }

    private void configureJourneyPaper(int width, int height) {
        float viewportWidth = width / density, viewportHeight = height / density;
        boolean tablet = viewportWidth >= 600 && viewportHeight >= 850 && viewportHeight > viewportWidth;
        float u = tablet ? density : Math.min(density, Math.min(width / 320f, height / 560f));
        float referenceWidth = tablet ? 390 * u : width;
        float contentWidth = Math.min(340 * u, referenceWidth * .88f) - 64 * u;
        measureJourneyTitle(u, contentWidth);
        float titleLines = Math.max(1, title.getLineCount());
        if (tablet) {
            // iOS fits the full phone composition inside safe insets, then applies its 77% scale.
            WindowInsets insets = getRootWindowInsets();
            int safeTop = insets == null ? 0 : insets.getStableInsetTop();
            int safeBottom = insets == null ? 0 : insets.getStableInsetBottom();
            float envelopeHeight = 78 + 324 + titleLines * 40 + 18 + 2 * 80.64f + 12 - 40;
            u *= .77f * Math.max(0, Math.min((viewportWidth - 48) / 390,
                    (viewportHeight - (safeTop + safeBottom) / density - 64) / (envelopeHeight + 24)));
            contentWidth = 276 * u;
            referenceWidth = 390 * u;
            measureJourneyTitle(u, contentWidth);
        }
        float center = width * .5f;
        float starSize = Math.min(90 * u, Math.max(60 * u, referenceWidth * .2f));
        float titleHeight = titleLines * 40 * u;
        float titleInkHeight = Math.max(titleHeight, title.getMeasuredHeight() + 2f);
        float cardHeight = starSize + 324 * u + titleHeight;
        float buttonHeight = 80.64f * u;
        float top = (height - cardHeight - 30 * u - 2 * buttonHeight) / 2;
        resultContent.setPivotX(center);
        resultContent.setPivotY(top + cardHeight / 2);
        float starTop = top + 56 * u;
        layoutResultStars(center, starTop, starSize, u);
        float titleTop = starTop + starSize + 48 * u;
        float labelTop = titleTop + titleHeight + 16 * u;
        float scoreTop = labelTop + 40 * u;
        float statusTop = scoreTop + 88 * u;
        float primaryTop = top + cardHeight + 18 * u;
        // Keep the iOS line-box center and give the first and last glyphs room to overhang.
        place(title, center, titleTop - (titleInkHeight - titleHeight) / 2, contentWidth, titleInkHeight);
        inkLine(label, center, labelTop, contentWidth, 24 * u, 18 * u);
        score.getPaint().setTextSize(80 * u);
        float finalScoreWidth = score.getPaint().measureText(number.format(total));
        float scoreFont = 80 * u * Math.min(1, (contentWidth - density) / Math.max(1, finalScoreWidth));
        inkLine(score, center, scoreTop, contentWidth, 80 * u, scoreFont);
        inkLine(status, center, statusTop, contentWidth, 52 * u, 18 * u);
        place(bonusGroup, center, statusTop + 26 * u - 30 * density, contentWidth, 60 * u);
        inkLine(bonus, contentWidth / 2, 0, contentWidth, 36 * u, 36 * u);
        inkLine(bonusLabel, contentWidth / 2, 42 * u, contentWidth, 18 * u, 18 * u);
        layoutActions(width, center, primaryTop, u);
    }

    private void measureJourneyTitle(float unit, float width) {
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 40 * unit);
        title.setLineHeight(Math.round(40 * unit));
        title.measure(MeasureSpec.makeMeasureSpec(Math.round(width), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
    }

    private void layoutActions(float viewportWidth, float center, float top, float unit) {
        float textSize = 28 * unit;
        primary.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSize);
        secondary.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSize);
        float longest = Math.max(primary.getPaint().measureText(primary.getText().toString()),
                secondary.getPaint().measureText(secondary.getText().toString()));
        float maximum = viewportWidth - 48 * unit;
        // Match the native result pair's measured title, shared inset, and result width multiplier.
        float width = Math.min(maximum, Math.max(72 * unit, (float) Math.ceil(longest / unit) * unit
                + 48 * unit) * 1.05f * 1.20f);
        float height = 80.64f * unit;
        if (!clean) {
            centerFailureButtonLabel(primary, 8.64f * density);
            centerFailureButtonLabel(secondary, height * .13f);
        }
        place(primary, center, top, width, height);
        place(secondary, center, top + height + 7.2f * unit, width, height);
    }

    private static void centerFailureButtonLabel(Button button, float faceDepth) {
        Paint paint = button.getPaint();
        Rect ink = new Rect();
        String label = button.getText().toString();
        paint.getTextBounds(label, 0, label.length(), ink);
        Paint.FontMetricsInt metrics = paint.getFontMetricsInt();
        // Center the visible glyphs on the raised face above the button wall.
        int padding = Math.round(metrics.ascent + metrics.descent - ink.top - ink.bottom - faceDepth);
        button.setPadding(0, Math.max(0, padding), 0, Math.max(0, -padding));
    }

    private void line(TextView child, float x, float y, float w, float h, float size) {
        child.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
        place(child, x, y, w, h);
    }

    private void inkLine(TextView text, float x, float y, float width, float lineHeight, float size) {
        text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
        Paint.FontMetricsInt metrics = text.getPaint().getFontMetricsInt();
        // Keep the iOS line-box center as the pivot while giving Baloo's glyphs
        // full font bounds on Android, including the count-up's last digits.
        float height = Math.max(lineHeight, metrics.bottom - metrics.top + 2f);
        place(text, x, y - (height - lineHeight) / 2, width, height);
    }

    private void place(View child, float center, float top, float width, float height) {
        LayoutParams p = new LayoutParams(Math.round(width), Math.round(height));
        p.leftMargin = Math.round(center - width * .5f);
        p.topMargin = Math.round(top);
        child.setLayoutParams(p);
    }

    private float lastPaperAudio = -1;
    private boolean boardDepartureAudioStarted;
    private boolean clearedThumbContact;
    private float lastCounterHaptic = Float.NEGATIVE_INFINITY;

    void start() {
        if (showClearAnnouncement) AndroidHaptics.impact(this, HEAVY, false);
        else AndroidHaptics.impact(this, arcadeRoundReached ? MEDIUM : ERROR, false);
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        boolean animated = ValueAnimator.areAnimatorsEnabled();
        if (audio != null) {
            audio.result(true, arcade);
            audio.prepareResultContacts(this, clean, advanceArcade, animated);
        }
        if (celebration != null && animated) celebration.prepare();
        if (!animated) {
            if (!showClearAnnouncement || advanceArcade) playAnnouncementAudio();
            finishAnnouncement();
            return;
        }
        paintAnnouncement(0);
        animateFinite(boardExitEnd, this::paintAnnouncement, this::finishAnnouncement);
    }

    private void playAnnouncementAudio() {
        if (announcementAudioPlayed) return;
        announcementAudioPlayed = true;
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio == null) return;
        if (!showClearAnnouncement) {
            audio.play(this, "noMoves");
            return;
        }
        audio.play(this, "roundWon" + audio.choose("round-won", 10));
        audio.play(this, "modalWhoosh");
        if (puppyThumb) audio.play(this, "arcadeThumbDog" + audio.choose("cleared-dog", 11));
        if (advanceArcade) audio.play(this, "arcadeVictory");
    }

    private void paintAnnouncement(int ms) {
        if (ms >= ANNOUNCEMENT_ENTRY_START_MS) playAnnouncementAudio();
        if (ms >= boardExitStart) {
            if (!boardDepartureAudioStarted) {
                boardDepartureAudioStarted = true;
                AndroidGameAudio audio = AndroidGameAudio.from(this);
                if (audio != null && boardDiceDepartureDuration > 0) audio.playBoardExit(this, boardDiceDepartureDuration);
            }
            boardDeparture.accept(ms - boardExitStart);
        }
        for (int i = 0; i < letters.length; i++) {
            float age = (ms - 200 - i * 50) / 1000f;
            float exitAge = (ms - cueExit - i * EXIT_STAGGER) / 1000f;
            float entryAge = Math.min(age, (cueExit - 200 - i * 50) / 1000f);
            float entry = cueEntry(entryAge, cueBounces[i]);
            float out = clamp((exitAge - .19f) / .41f);
            float fade = 1 - out * out * out;
            float scale = exitAge < 0 ? entry
                    : exitAge < .19f ? entry + (1.1f - entry) * power(exitAge / .19f) : 1.1f * fade;
            TextView letter = letters[i];
            letter.setAlpha(clamp(age < .30f ? entry / 1.2f : 1) * fade);
            letter.setScaleX(scale);
            letter.setScaleY(scale);
            float lift = age < .30f ? -5 * back(age / .30f, 2)
                    : age < .42f ? -5 * (1 - power((age - .30f) / .12f)) : 0;
            letter.setRotationX(lift * fade + 45 * (1 - fade));
            letter.setRotationY(30 * (1 - fade));
            letter.setRotation(cueTilt + cueTurns[i] * (1 - fade));
        }
        if (!showClearAnnouncement) return;
        float entryAge = (ms - ANNOUNCEMENT_ENTRY_START_MS) / 1000f;
        if (!clearedThumbContact && entryAge >= .42f) {
            clearedThumbContact = true;
            AndroidHaptics.impact(this, HEAVY, false);
        }
        float entry = back(entryAge / .42f, 2.05f);
        float scale = entry;
        if (entryAge >= .42f && entryAge < .68f) {
            float t = entryAge - .42f;
            float p = 1 - clamp(t / .08f);
            scale = t < .08f ? 1 + .14f * (1 - p * p)
                    : 1.14f - .14f * back((t - .08f) / .18f, 2.2f);
        }
        float exitAge = (ms - (boardExitEnd - 300)) / 1000f;
        float floatAge = (Math.min(ms, boardExitEnd - 300) - 880) / 1000f;
        float drift = floatAge <= 0 ? 0 : (float) ((1 - Math.cos(floatAge * 2 * Math.PI / 1.64)) / 2);
        float offset = entryAge < .42f ? -24 * (1 - entry) : -16 * drift;
        float angle = entryAge < .42f ? -8 * (1 - entry) : 4 * drift;
        float shadow = ArcadeRoundCue.powerOut(clamp((entryAge - .02f) / .24f));
        float shadowX = .68f + .32f * shadow, shadowY = .72f + .28f * shadow;
        if (exitAge >= 0) {
            float exit = backIn((exitAge - .02f) / .28f, 1.8f);
            scale = 1 - exit;
            offset += (28 - offset) * exit;
            angle += (9 - angle) * exit;
            float fade = clamp((exitAge - .04f) / .18f);
            shadow = 1 - fade * fade;
            shadowX = shadowY = 1 - .38f * fade * fade;
        }
        thumbShadow.setAlpha(shadow);
        thumbShadow.setScaleX(shadowX);
        thumbShadow.setScaleY(shadowY);
        ArcadeRoundCue.shake(announcement, density, entryAge - .42f, true);
        pose(thumb, clamp(scale), scale, offset);
        thumb.setRotation(thumbTilt + angle);
    }

    private static float cueEntry(float t, float bounce) {
        if (t < .30f) return 1.2f * back(t / .30f, 2);
        if (t < .42f) return 1.2f - .25f * power((t - .30f) / .12f);
        if (t < .54f) return .95f + .05f * back((t - .42f) / .12f, 1.5f);
        float phase = ((t - .54f) % .70f) / .35f;
        float p = phase <= 1 ? phase : 2 - phase;
        float elastic = p < .5f ? (1 - elasticOut(1 - p * 2)) / 2 : .5f + elasticOut((p - .5f) * 2) / 2;
        return 1 + (bounce - 1) * elastic;
    }

    private static float elasticOut(float p) {
        if (p <= 0 || p >= 1) return clamp(p);
        return (float) (Math.pow(2, -10 * p) * Math.sin((p - .05) * 2 * Math.PI / .2) + 1);
    }

    private void finishBoardDeparture() {
        boardDeparture.accept(boardExitEnd - boardExitStart);
    }

    private void finishAnnouncement() {
        finishBoardDeparture();
        announcement.setVisibility(GONE);
        if (advanceArcade && commit.getAsBoolean()) {
            if (roundCue == null || !ValueAnimator.areAnimatorsEnabled()) {
                advanceArcadeAction.run();
            } else {
                roundCue.beginRound();
                animateFinite(roundCue.durationMs(), roundCue::paint, () -> {
                    roundCue.setVisibility(INVISIBLE);
                    advanceArcadeAction.run();
                });
            }
            return;
        }
        if (roundCue != null) roundCue.setVisibility(INVISIBLE);
        if (rewardArt == null) startPaper();
        else showReward();
    }

    void startDeveloperReward(Runnable close) {
        developerRewardFinish = close;
        announcement.setVisibility(GONE);
        showReward();
    }

    private void showReward() {
        AndroidGameAudio.voice(this, "reward-interim");
        reward.setVisibility(VISIBLE);
        AndroidHaptics.impact(this, MEDIUM, false);
        if (ValueAnimator.areAnimatorsEnabled()) {
            rewardAnimating = true;
            float subtitleStart = headingDuration(introRewardTitle) * .9f;
            boolean authored = magicCard.isPrepared();
            if (authored) {
                magicCard.setVisibility(VISIBLE);
                rewardCard.setColorFilter(JourneyMagicCard.LIFT);
            }
            int openingDuration = Math.max(JourneyMagicCard.LEAD_MS + JourneyMagicCard.HOLD_MS,
                    Math.round((subtitleStart + REWARD_CAPTION_DURATION) * 1000));
            animateFinite(openingDuration, ms -> {
                playRewardOpeningHaptics(ms);
                playRewardOpeningAudio(ms);
                float age = ms / 1000f;
                introRewardTitle.paint(age, REWARD_GLYPH_STAGGER, true);
                paintCaption(introRewardCopy, (age - subtitleStart) / REWARD_CAPTION_DURATION);
                float svgTime = ms - JourneyMagicCard.LEAD_MS;
                float rebound = (svgTime - JourneyMagicCard.OPEN_MS) / 600f;
                float scale = rebound < .42f ? 1 + .125f * smooth(rebound / .42f)
                        : sampleTrack(rebound, CARD_ENTER_TIMES, CARD_ENTER_SCALE, true);
                if (authored) {
                    float settled = smooth((svgTime - (JourneyMagicCard.HOLD_MS - 100)) / 100);
                    magicCard.paint(svgTime, scale);
                    magicCard.setAlpha(1 - settled);
                    pose(rewardCard, settled, COVER_SCALE * scale, 0);
                    paintRewardShake((int) svgTime - JourneyMagicCard.OPEN_MS);
                } else {
                    float progress = smooth(svgTime / JourneyMagicCard.OPEN_MS);
                    pose(rewardCard, progress, COVER_SCALE * progress * scale, 0);
                }
            }, () -> {
                magicCard.retire();
                rewardAnimating = false;
                AndroidHaptics.impact(this, MEDIUM, false);
                rewardCard.setEffectActive(hasWindowFocus());
            });
        } else {
            magicCard.retire();
            pose(rewardCard, 1, COVER_SCALE, 0);
            playRewardOpeningAudio(850);
        }
    }

    private boolean rewardCrumbsPlayed, rewardPuffPlayed;
    private int lastRewardHapticMs = -1;

    private void playRewardOpeningHaptics(int elapsed) {
        if (lastRewardHapticMs < 240 && elapsed >= 240) AndroidHaptics.impact(this, MEDIUM, false);
        else if (lastRewardHapticMs < 120 && elapsed >= 120) AndroidHaptics.impact(this, LIGHT, false);
        lastRewardHapticMs = elapsed;
    }

    private void playRewardOpeningAudio(float elapsed) {
        if (elapsed >= 170 && !rewardCrumbsPlayed) {
            rewardCrumbsPlayed = true;
            AndroidGameAudio.cue(this, "newCardIntro");
            AndroidGameAudio.cue(this, "newCardCrumble");
        }
        if (elapsed >= 425 && !rewardPuffPlayed) {
            rewardPuffPlayed = true;
            AndroidGameAudio.cue(this, "newCardOpeningPuff");
        }
    }

    private boolean handleRewardDrag(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            rewardPinchStream = false;
            if (rewardPinchReturning) {
                rewardPinchStream = true;
                return true;
            }
        }
        if (rewardPinchStream) {
            paintRewardPinch(event, action);
            return true;
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                if (!revealed || rewardAnimating || !hasWindowFocus()) return false;
                trackingReward = true;
                rewardFirstPointer = event.getPointerId(0);
                dragX = event.getRawX();
                dragY = event.getRawY();
                dragAxis = RewardDrag.UNDECIDED;
                dragStartAngle = rewardCard.reflectionAngle();
                rewardCard.stopEffect();
                hideCollectCoach();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!trackingReward) return false;
                updateRewardDrag(event);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!trackingReward) return false;
                dragAxis = RewardDrag.CANCELLED;
                int first = event.findPointerIndex(rewardFirstPointer);
                int second = event.getActionIndex();
                if (first < 0 || !insideRewardCard(event.getX(second), event.getY(second))) return true;
                float span = rewardPinchSpan(event, first, second);
                if (span <= 0) return true;
                rewardPinchStart = span;
                rewardSecondPointer = event.getPointerId(second);
                rewardPinchStream = true;
                return true;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                if (!trackingReward) return false;
                boolean released = event.getActionMasked() == MotionEvent.ACTION_UP;
                if (released) updateRewardDrag(event);
                trackingReward = false;
                float dx = Math.abs(event.getRawX() - dragX);
                float dy = Math.abs(event.getRawY() - dragY);
                float collectDistance = Math.min(96 * density, Math.max(48 * density, rewardCard.getHeight() * .12f));
                if (released && dragAxis == RewardDrag.UNDECIDED) rewardCard.performClick();
                else if (released && dragAxis == RewardDrag.VERTICAL && dy >= collectDistance && dy > dx * 1.15f) advanceReward();
                else {
                    rewardCard.settleDrag();
                    scheduleCollectCoach(2000);
                }
                return true;
            default:
                return trackingReward;
        }
    }

    private boolean insideRewardCard(float x, float y) {
        return x >= 0 && y >= 0 && x < rewardCard.getWidth() && y < rewardCard.getHeight();
    }

    private float rewardPinchSpan(MotionEvent event, int first, int second) {
        // MotionEvent coordinates are inverse-transformed by the view's current zoom.
        return rewardZoom * (float) Math.hypot(event.getX(first) - event.getX(second),
                event.getY(first) - event.getY(second));
    }

    private void paintRewardPinch(MotionEvent event, int action) {
        if (rewardSecondPointer >= 0) {
            int first = event.findPointerIndex(rewardFirstPointer);
            int second = event.findPointerIndex(rewardSecondPointer);
            boolean lift = action == MotionEvent.ACTION_POINTER_UP
                    && (event.getActionIndex() == first || event.getActionIndex() == second);
            if (lift || first < 0 || second < 0 || action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL) finishRewardPinch();
            else if (action == MotionEvent.ACTION_MOVE) {
                setRewardZoom(JourneyStageCardMotion.pinchScale(rewardPinchSpan(event, first, second) / rewardPinchStart));
            }
        }
        // Keep ownership until the last finger lifts so it cannot collect or drag.
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) rewardPinchStream = false;
    }

    private void finishRewardPinch() {
        trackingReward = false;
        rewardSecondPointer = -1;
        float start = rewardZoom;
        if (!ValueAnimator.areAnimatorsEnabled() || start == 1) {
            settleRewardPinch();
            return;
        }
        rewardPinchReturning = true;
        animateFinite(JourneyStageCardMotion.PINCH_RETURN_MS, ms -> {
            float progress = PINCH_RETURN_EASE.getInterpolation(ms / (float) JourneyStageCardMotion.PINCH_RETURN_MS);
            setRewardZoom(1 + (start - 1) * (1 - progress));
        }, this::settleRewardPinch);
    }

    private void settleRewardPinch() {
        rewardPinchReturning = false;
        setRewardZoom(1);
        rewardCard.settleDrag();
        scheduleCollectCoach(2000);
    }

    private void setRewardZoom(float zoom) {
        rewardZoom = zoom;
        rewardCard.setScaleX(REWARD_REVEALED_SCALE * zoom);
        rewardCard.setScaleY(REWARD_REVEALED_SCALE * zoom);
    }

    private void updateRewardDrag(MotionEvent event) {
        float dx = event.getRawX() - dragX, dy = event.getRawY() - dragY;
        if (dragAxis == RewardDrag.UNDECIDED && Math.max(Math.abs(dx), Math.abs(dy)) > 7 * density) {
            dragAxis = Math.abs(dy) > Math.abs(dx) * 1.15f ? RewardDrag.VERTICAL : RewardDrag.HORIZONTAL;
        }
        if (dragAxis == RewardDrag.HORIZONTAL) rewardCard.dragYaw(dragStartAngle, dx, getWidth());
    }

    private void scheduleCollectCoach(long delay) {
        hideCollectCoach();
        if (ValueAnimator.areAnimatorsEnabled() && hasWindowFocus()) {
            rewardCoach.postDelayed(showRewardCoach, delay);
        }
    }

    private void showCollectCoach() {
        if (!hasWindowFocus() || !isAttachedToWindow() || trackingReward || rewardAnimating
                || reward.getVisibility() != VISIBLE) return;
        rewardCoach.setVisibility(VISIBLE);
        rewardCoach.setScaleX(.7f);
        rewardCoach.setScaleY(.7f);
        rewardCoach.setTranslationY(18 * density);
        rewardCoach.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setDuration(650)
                .setStartDelay(0).setInterpolator(PAPER_EASE).withEndAction(() ->
                        rewardCoach.animate().alpha(0).translationY(8 * density).setStartDelay(2300)
                                .setDuration(250).withEndAction(() -> rewardCoach.setVisibility(INVISIBLE)).start()
                ).start();
    }

    private void hideCollectCoach() {
        rewardCoach.removeCallbacks(showRewardCoach);
        rewardCoach.animate().cancel();
        rewardCoach.setVisibility(INVISIBLE);
        rewardCoach.setAlpha(0);
    }

    private void finishReward() {
        if (developerRewardFinish != null) developerRewardFinish.run();
        else startPaper();
    }

    private void advanceReward() {
        if (!hasWindowFocus() || trackingReward || rewardPinchStream || rewardPinchReturning
                || reward.getVisibility() != VISIBLE) return;
        if (rewardAnimating) {
            if (revealed && rewardArtPainted && !collectPending) collectPending = true;
            return;
        }
        if (!revealed) {
            revealed = true;
            rewardCard.setEffectActive(false);
            rewardCard.stopEffect();
            float coverScale = rewardCard.getScaleX();
            float coverY = rewardCard.getTranslationY() / density;
            float coverRoll = rewardCard.getRotation(), coverPitch = rewardCard.getRotationX();
            float coverYaw = rewardCard.yaw();
            AndroidHaptics.impact(this, MEDIUM, false);
            AndroidGameAudio.cue(this, "newCardReveal");
            if (!ValueAnimator.areAnimatorsEnabled()) {
                paintRevealedReward();
                pose(rewardCard, 1, REWARD_REVEALED_SCALE, 0);
            } else {
                rewardAnimating = true;
                float titleStart = (REWARD_ART_ENTRY + 300) / 1000f;
                float copyStart = titleStart + headingDuration(rewardTitle) * .9f;
                float introStagger = Math.min(REWARD_GLYPH_STAGGER,
                        (titleStart - REWARD_CAPTION_DURATION) / (introRewardTitle.length() - 1));
                int revealDuration = Math.round((Math.max(copyStart + REWARD_CAPTION_DURATION,
                        titleStart + headingDuration(rewardTitle)) + .08f) * 1000);
                lastRewardHapticMs = -1;
                animateFinite(revealDuration, ms -> {
                    if (lastRewardHapticMs < REWARD_ART_SETTLED && ms >= REWARD_ART_SETTLED) {
                        AndroidHaptics.impact(this, MEDIUM, false);
                    } else if (lastRewardHapticMs < 176 && ms >= 176) {
                        AndroidHaptics.impact(this, LIGHT, false);
                    }
                    lastRewardHapticMs = ms;
                    float age = ms / 1000f;
                    introRewardTitle.paint(age, introStagger, false);
                    paintCaption(introRewardCopy, 1 - age / REWARD_CAPTION_DURATION);
                    if (ms < REWARD_ART_ENTRY) {
                        float anticipation = clamp(ms / 180f);
                        float collapse = power((ms - 180) / 191f);
                        float idleTail = 1 - smooth(ms / 160f);
                        pose(rewardCard, 1 - collapse, (COVER_SCALE * (1 + .144f * anticipation * anticipation)
                                + (coverScale - COVER_SCALE) * idleTail) * (1 - collapse), coverY * idleTail);
                        rewardCard.setRotation(coverRoll * idleTail);
                        rewardCard.setRotationX(coverPitch * idleTail);
                        rewardCard.paintYaw(coverYaw * idleTail);
                        return;
                    }
                    if (!rewardArtPainted) paintRevealedReward();
                    float entry = sampleTrack((ms - REWARD_ART_ENTRY) / 600f, CARD_ENTER_TIMES, CARD_ENTER_SCALE, true);
                    pose(rewardCard, 1, REWARD_REVEALED_SCALE * entry, -18 * (1 - entry));
                    rewardCard.setRotation(4 - 1.3f * entry);
                    rewardCard.setRotationX(6 - 4.5f * entry);
                    rewardCard.paintYaw(6 - 3.2f * entry);
                    rewardTitle.paint(age - titleStart, REWARD_GLYPH_STAGGER, true);
                    paintCaption(rewardCopy, (age - copyStart) / REWARD_CAPTION_DURATION);
                    paintRewardShake(ms - REWARD_ART_SETTLED);
                }, () -> {
                    introRewardTitle.setVisibility(INVISIBLE);
                    introRewardCopy.setVisibility(INVISIBLE);
                    rewardAnimating = false;
                    if (collectPending) advanceReward();
                    else {
                        AndroidHaptics.impact(this, LIGHT, false);
                        rewardCard.setEffectActive(hasWindowFocus());
                        scheduleCollectCoach(1000);
                    }
                });
            }
            return;
        }
        AndroidHaptics.emit(this, SELECTION);
        AndroidGameAudio.cue(this, "cardTap");
        AndroidGameAudio.cue(this, "returnFlip");
        if (!ValueAnimator.areAnimatorsEnabled()) finishReward();
        else {
            hideCollectCoach();
            rewardAnimating = true;
            rewardCard.stopEffect();
            float startTilt = rewardCard.yaw();
            float direction = Math.random() < .5 ? -1 : 1;
            int collapseAt = COLLECT_CONTACT + COLLECT_TURN;
            int shakeAt = collapseAt + COLLECT_TURN;
            int fadeAt = Math.max(collapseAt + COLLECT_COLLAPSE, shakeAt + 420);
            animateFinite(fadeAt + 80, ms -> {
                exitRewardCaption(rewardTitle, ms / 774f);
                exitRewardCaption(rewardCopy, (ms - 80) / 774f);
                float contact = clamp(ms / (float) COLLECT_CONTACT);
                float remaining = 1 - clamp((ms - collapseAt) / (float) COLLECT_COLLAPSE);
                rewardCard.setScaleX(REWARD_REVEALED_SCALE * ReleaseMotion.contactScaleX(contact, 1) * remaining * remaining);
                rewardCard.setScaleY(REWARD_REVEALED_SCALE * ReleaseMotion.contactScaleY(contact, 1) * remaining * remaining);
                rewardCard.setTranslationY(ReleaseMotion.contactOffset(contact) * density);
                float turn = smooth((ms - COLLECT_CONTACT) / (float) COLLECT_TURN)
                        + smooth((ms - collapseAt) / (float) COLLECT_TURN);
                float angle = startTilt + direction * turn * 180;
                boolean back = Math.cos(Math.toRadians(angle)) < 0;
                rewardCard.setBackFace(back, rewardArt);
                rewardCard.paintYaw(back ? angle - direction * 180 : angle);
                paintRewardShake(ms - shakeAt);
                reward.setAlpha(1 - clamp((ms - fadeAt) / 80f));
            }, this::finishReward);
        }
    }

    private void exitRewardCaption(TextView caption, float progress) {
        float rise = clamp(progress / (.18f / .516f));
        float drop = backIn((progress - .18f / .516f) / (.336f / .516f), 1.7f);
        caption.setPivotY(caption.getHeight() * .54f);
        caption.setScaleX((1 + .18f * rise * rise) * (1 - drop));
        caption.setScaleY((1 + .15f * rise * rise) * (1 - drop));
    }

    private void paintRewardShake(int age) {
        float progress = age / 420f;
        reward.setTranslationX(density * sampleTrack(progress, SHAKE_TIMES, SHAKE_X, false));
        reward.setTranslationY(density * sampleTrack(progress, SHAKE_TIMES, SHAKE_Y, false));
    }

    private static float smooth(float input) {
        float p = clamp(input);
        return p * p * (3 - 2 * p);
    }

    private static float sampleTrack(float progress, float[] times, float[] values, boolean eased) {
        float t = clamp(progress);
        int i = 1;
        while (i < times.length - 1 && t > times[i]) i++;
        float p = (t - times[i - 1]) / (times[i] - times[i - 1]);
        if (eased) p = smooth(p);
        return values[i - 1] + p * (values[i] - values[i - 1]);
    }

    private void paintRevealedReward() {
        rewardArtPainted = true;
        AndroidGameAudio.cue(this, "newCardUnlockedEnter");
        AndroidGameAudio.voice(this, legendaryReward ? "reward-legendary" : "reward-common");
        rewardCard.setEffectActive(false);
        rewardCard.clearColorFilter();
        rewardCard.setFrontArtwork(rewardArt);
        rewardCard.setRestTilt(2.8f);
        rewardCard.setFaceMode(false, legendaryReward);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            rewardCard.setRotation(2.7f);
            rewardCard.setRotationX(1.5f);
            rewardCard.paintYaw(2.8f);
        }
        rewardCard.setContentDescription("Collect reward");
        if (!ValueAnimator.areAnimatorsEnabled()) {
            introRewardTitle.setVisibility(INVISIBLE);
            introRewardCopy.setVisibility(INVISIBLE);
        }
        rewardTitle.setVisibility(VISIBLE);
        rewardCopy.setVisibility(VISIBLE);
        if (ValueAnimator.areAnimatorsEnabled()) {
            rewardTitle.paint(-1, REWARD_GLYPH_STAGGER, true);
            paintCaption(rewardCopy, 0);
        }
        String prefix = "Unlocked ";
        String name = rewardName == null ? "" : rewardName;
        setAccent(rewardCopy, prefix + name, prefix.length(), prefix.length() + name.length());
    }

    private void startPaper() {
        hideCollectCoach();
        rewardCard.setEffectActive(false);
        rewardCard.stopEffect();
        reward.setVisibility(GONE);
        if (arcade && !advanceArcade && commit.getAsBoolean() && cleanSummary && arcadeNewRecord.getAsBoolean())
            setAccent(label, "NEW High score", 0, 3);
        showPaper();
        if (!ValueAnimator.areAnimatorsEnabled()) paintPaper(7);
        else {
            float offset = (showClearAnnouncement && cleanSummary) || !clean ? .47f : 0;
            paintPaper(offset);
            animateFinite(cleanSummary ? 9800 - Math.round(offset * 1000) : clean ? 6450 : 1550,
                    ms -> paintPaper(offset + ms / 1000f), () -> {});
        }
    }

    private void showPaper() {
        if (paper.getVisibility() == VISIBLE) return;
        finishBoardDeparture();
        announcement.setVisibility(GONE);
        paper.setVisibility(VISIBLE);
    }

    private void paintPaper(float time) {
        boolean animated = ValueAnimator.areAnimatorsEnabled();
        boolean cleanImpact = clean && animated && lastPaperAudio < .1f && time >= .1f;
        boolean counterChanged = false;
        if (lastPaperAudio < 0) {
            AndroidGameAudio audio = AndroidGameAudio.from(this);
            if (audio != null) {
                if (!clean) audio.play(this, "failNala" + audio.choose("fail-nala", 5));
                audio.resultTitle(this, clean, title.getText());
            }
            AndroidGameAudio.cue(this, clean ? "cleanSax" : "failSax");
            if (clean && ValueAnimator.areAnimatorsEnabled()) AndroidGameAudio.cue(this, "cleanApplause");
        }
        if (clean && ValueAnimator.areAnimatorsEnabled()) {
            AndroidGameAudio audio = AndroidGameAudio.from(this);
            if (audio != null) {
                if (lastPaperAudio < .47f && time >= .47f)
                    audio.playResultCounter(this, "cleanCount", counterDuration(base));
                if (!scoreOnlyArcadeSummary && combo > 0 && lastPaperAudio < COMBO_START && time >= COMBO_START)
                    audio.playResultCounter(this, "cleanBonus", counterDuration(combo));
                if (!scoreOnlyArcadeSummary && efficiency > 0 && lastPaperAudio < EFFICIENCY_START && time >= EFFICIENCY_START)
                    audio.playResultCounter(this, "cleanBonus", counterDuration(efficiency));
            }
            for (int i = 0; i < earned; i++) {
                float contact = 1.31f + i * .30f;
                if (lastPaperAudio < contact && time >= contact) {
                    AndroidGameAudio.cue(this, "cleanStar" + i);
                    cleanImpact = true;
                }
            }
        }
        if (clean && total > 0 && lastPaperAudio < finalScoreTime() && time >= finalScoreTime()) {
            AndroidGameAudio audio = AndroidGameAudio.from(this);
            if (audio != null) audio.clip(this, "assets/sound/coins/final score.wav", .84f, 0);
        }
        float previousPaperAudio = lastPaperAudio;
        lastPaperAudio = time;
        if (celebration != null && ValueAnimator.areAnimatorsEnabled()) celebration.paint(time);
        enterResult(title, time, clean ? .22f : .24f, clean ? .65f : .55f, -20, clean ? 0 : .75f);
        for (int i = 0; i < stars.length; i++) {
            float age = time - (.52f + i * .22f);
            float gold = i < earned ? PAPER_EASE.getInterpolation(clamp((time - 1.31f - i * .30f) / .2f)) : 0;
            float grayScale = back(age / .5f, 1.8f);
            pose(stars[i], clamp(age / .12f) * (1 - gold), grayScale,
                    cleanSummary ? 10 * (1 - grayScale) : 0);
            float filledAge = time - 1.31f - i * .30f;
            float filledScale = back(filledAge / .7f, 2);
            if (cleanSummary && filledAge >= 0 && ValueAnimator.areAnimatorsEnabled()) {
                if (filledAge < 1.2f) {
                    float progress = filledAge / 1.2f;
                    double phase = .4 / (2 * Math.PI) * Math.asin(1 / 1.5);
                    filledScale = (float) (.88 * (1 + 1.5 * Math.pow(2, -10 * progress)
                            * Math.sin((progress - phase) * 2 * Math.PI / .4)));
                } else {
                    float progress = ((filledAge - 1.2f) % 2.5f) / 2.5f;
                    filledScale = progress < .5f ? .88f + .37f * STAR_PULSE.getInterpolation(progress * 2)
                            : 1.25f - .37f * STAR_PULSE.getInterpolation((progress - .5f) * 2);
                }
            }
            pose(filled[i], gold, filledScale, 0);
        }
        if (clean) {
            enterResult(label, time, .32f, .65f, -15, 0);
            enterResult(score, time, .42f, .65f, -10, 0);
            if (cleanSummary) applyScoreMotion(time);
            int shown = time >= EFFICIENCY_START ? count(base + combo, total, time - EFFICIENCY_START)
                    : time >= COMBO_START ? count(base, base + combo, time - COMBO_START)
                    : count(0, base, time - .47f);
            shown = Math.min(total, shown);
            if (shown != lastScore) {
                counterChanged = lastScore >= 0;
                lastScore = shown;
                score.setText(number.format(shown));
            }
            boolean second = time >= 3.27f;
            int value = second ? efficiency : combo;
            float on = second ? 3.27f : 1.174f;
            float off = second ? 4.974f : 3.014f;
            float show = CLEAN_ENTER.getInterpolation(clamp((time - on) / .44f));
            float hide = PAPER_EASE.getInterpolation(clamp((time - off) / .24f));
            float alpha = (!scoreOnlyArcadeSummary && (cleanSummary || value != 0)) ? clamp(show) * (1 - hide) : 0;
            float scale = time < off ? .65f + .35f * show : 1 - .2f * hide;
            float offset = (time < off ? -6 * (1 - show) : -8 * hide) * scale;
            if (alpha > 0) {
                int remaining = second ? total - shown : base + combo - Math.max(base, shown);
                bonus.setText("+" + number.format(time < (second ? EFFICIENCY_START : COMBO_START)
                        ? value : Math.max(0, remaining)));
                bonusLabel.setText(second ? "Efficiency" : "Combo bonus");
            }
            if (cleanSummary) pose(bonusGroup, alpha, scale, offset);
            else {
                pose(bonus, alpha, scale, offset);
                pose(bonusLabel, alpha, scale, offset);
            }
        }
        if (clean) pose(status, PAPER_EASE.getInterpolation(clamp((time - (scoreOnlyArcadeSummary ? 1.45f : 5.23f)) / .40f)), 1, 0);
        else enterResult(status, time, .42f, .55f, -10, .82f);
        float first = scoreOnlyArcadeSummary ? 2.05f : clean ? 5.39f : .64f;
        float second = first + (clean ? .35f : .18f);
        if (animated) {
            String cue = clean ? "cleanCTA" : "failCTA";
            if (previousPaperAudio < first && time >= first) {
                AndroidGameAudio.cue(this, cue + "0");
                cleanImpact |= clean;
            }
            if (previousPaperAudio < second && time >= second) {
                AndroidGameAudio.cue(this, cue + "1");
                cleanImpact |= clean;
            }
            // A medium contact owns the frame if it coincides with a score tick.
            if (cleanImpact) {
                lastCounterHaptic = time;
                AndroidHaptics.impact(this, MEDIUM, false);
            } else if (counterChanged && time - lastCounterHaptic >= .05f) {
                lastCounterHaptic = time;
                AndroidHaptics.impact(this, LIGHT, true);
            }
        }
        enterAction(primary, time - first);
        enterAction(secondary, time - second);
    }

    private void enterResult(View view, float time, float start, float length, float shift, float initialScale) {
        float p = (clean ? CLEAN_ENTER : FAIL_ENTER).getInterpolation(clamp((time - start) / length));
        float scale = initialScale + (1 - initialScale) * p;
        pose(view, clamp(p), scale, shift * (1 - p) * (clean ? scale : 1));
    }

    private void enterAction(Button button, float age) {
        float scale = back(age / .34f, 1.8f);
        pose(button, clamp(scale), scale, 18 * (1 - scale));
        button.setEnabled(age >= .34f);
    }

    private static float headingDuration(RewardHeading heading) {
        return REWARD_CAPTION_DURATION + (heading.length() - 1) * REWARD_GLYPH_STAGGER;
    }

    private static float captionScale(float progress) {
        float scale = .65f + .35f * back(progress, 1.8f);
        return scale > 1 ? 1 + (scale - 1) * 1.2f : scale;
    }

    private void paintCaption(TextView label, float progress) {
        float rise = back(progress, 1.8f);
        pose(label, clamp(rise), captionScale(progress), 30 * (1 - rise));
    }

    /** Draws the flat reward title on its normal baseline, with an independent pose per letter. */
    private static final class RewardHeading extends TextView {
        private float age, stagger;
        private boolean entering = true, animated;

        RewardHeading(Context context) {
            super(context);
        }

        void paint(float age, float stagger, boolean entering) {
            this.age = age;
            this.stagger = stagger;
            this.entering = entering;
            animated = true;
            invalidate();
        }

        @Override protected void onDraw(android.graphics.Canvas canvas) {
            if (!animated || entering && age >= headingDuration(this)) {
                super.onDraw(canvas);
                return;
            }
            String text = getText().toString();
            android.text.TextPaint ink = getPaint();
            int originalColor = ink.getColor();
            float left = (getWidth() - ink.measureText(text)) / 2;
            float baseline = getBaseline();
            float middle = getHeight() / 2f;
            for (int i = 0; i < text.length(); i++) {
                int order = entering ? i : text.length() - 1 - i;
                float progress = (age - stagger * order) / REWARD_CAPTION_DURATION;
                float pose = entering ? progress : 1 - progress;
                if (pose <= 0 || text.charAt(i) == ' ') continue;
                float start = left + ink.measureText(text, 0, i);
                float center = (start + left + ink.measureText(text, 0, i + 1)) / 2;
                float rise = back(pose, 1.8f);
                float scale = captionScale(pose);
                ink.setColor(getCurrentTextColor());
                ink.setAlpha(Math.round(clamp(rise) * 255));
                int saved = canvas.save();
                canvas.translate(0, 30 * getResources().getDisplayMetrics().density * (1 - rise));
                canvas.scale(scale, scale, center, middle);
                canvas.drawText(text, i, i + 1, start, baseline, ink);
                canvas.restoreToCount(saved);
            }
            ink.setColor(originalColor);
        }
    }

    private void pose(View view, float alpha, float scale, float offset) {
        view.setAlpha(alpha);
        view.setScaleX(scale);
        view.setScaleY(scale);
        view.setTranslationY(offset * density);
    }

    private void applyScoreMotion(float time) {
        float start = time >= EFFICIENCY_START && efficiency > 0 ? EFFICIENCY_START
                : time >= COMBO_START && combo > 0 ? COMBO_START : .47f;
        int amount = start == EFFICIENCY_START ? efficiency : start == COMBO_START ? combo : base;
        float age = time - start;
        float shake = amount > 0 ? clamp(age / .06f) * clamp((counterDuration(amount) - age) / .10f) : 0;
        float shakeX = shake * (float) (.65 * Math.sin(time * 119) + .25 * Math.sin(time * 181));
        float shakeY = shake * (float) (.85 * Math.sin(time * 137) + .25 * Math.cos(time * 89));
        score.setTranslationX(shakeX * density);
        score.setTranslationY(score.getTranslationY() + shakeY * density);
        float bounceAge = time - finalScoreTime();
        if (bounceAge >= 0 && bounceAge < .6f && total > 0) {
            float phase = bounceAge / .6f;
            score.setScaleX(score.getScaleX() * ReleaseMotion.contactScaleX(phase, 1));
            score.setScaleY(score.getScaleY() * ReleaseMotion.contactScaleY(phase, 1));
            score.setTranslationY(score.getTranslationY() + ReleaseMotion.contactOffset(phase) * density);
        }
        float pulse = scorePulse(time - COMBO_START, combo) * scorePulse(time - EFFICIENCY_START, efficiency);
        score.setScaleX(score.getScaleX() * pulse);
        score.setScaleY(score.getScaleY() * pulse);
    }

    private float finalScoreTime() {
        if (!scoreOnlyArcadeSummary && efficiency > 0) return EFFICIENCY_START + counterDuration(efficiency);
        if (!scoreOnlyArcadeSummary && combo > 0) return COMBO_START + counterDuration(combo);
        return .47f + counterDuration(base);
    }

    private static float scorePulse(float elapsed, int points) {
        if (elapsed < 0 || points <= 0) return 1;
        float age = elapsed / .8f;
        if (age < .42f) return 1 + .08f * BONUS_PULSE.getInterpolation(age / .6f);
        float peak = .08f * BONUS_PULSE.getInterpolation(.42f / .6f);
        return 1 + peak * (1 - BONUS_PULSE.getInterpolation(clamp((age - .42f) / .55f)));
    }

    private static float counterDuration(int amount) {
        return .8f * Math.min(1.5f, Math.max(.8f, Math.abs(amount) / 500f));
    }

    private static int count(int from, int to, float age) {
        return from + Math.round((to - from) * power(age / counterDuration(to - from)));
    }

    private static float clamp(float p) { return Math.min(1, Math.max(0, p)); }

    private static float power(float p) {
        float rest = 1 - clamp(p);
        return 1 - rest * rest * rest;
    }

    private static float back(float p, float amount) {
        float t = clamp(p) - 1;
        return 1 + t * t * ((amount + 1) * t + amount);
    }

    private void setControls(boolean enabled) {
        primary.setEnabled(enabled);
        secondary.setEnabled(enabled);
    }

    void requestExit() {
        if (reward.getVisibility() != VISIBLE) leave(exitAction, false, false);
    }

    private void leave(Runnable action, boolean clickedPrimary, boolean tapped) {
        ModalCtaButton selected = clickedPrimary ? primary : secondary;
        if (leaving || !selected.isEnabled() || !commit.getAsBoolean()) return;
        if (tapped) {
            selected.accepted();
            AndroidHaptics.emit(this, SELECTION);
        }
        boolean returning = action == exitAction;
        if (returning) prepareWorldReturn.run();
        dispose();
        AndroidGameAudio.cue(this, clickedPrimary ? "cta" : "back");
        AndroidGameAudio.modalExit(this);
        leaving = true;
        setControls(false);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            action.run();
            return;
        }
        boolean journeyReturn = !arcade && !clickedPrimary;
        float starEnd = earned == 0 ? 0 : .5f + (earned - 1) * .07f;
        float start = journeyReturn ? 0 : Math.max(.38f, starEnd);
        float collapse = journeyReturn ? Math.max(.645f, starEnd + .22f) : start + .88f;
        float fade = journeyReturn ? .14f : .30f;
        int duration = clean ? Math.round((collapse + fade) * 1000) : 1000;
        CleanExitField[] fields = clean ? new CleanExitField[]{
                new CleanExitField(title), new CleanExitField(label), new CleanExitField(score),
                new CleanExitField(cleanSummary ? bonusGroup : bonus), new CleanExitField(status)
        } : null;
        CleanExitField looseBonusLabel = clean && !cleanSummary ? new CleanExitField(bonusLabel) : null;
        float[] greyStartScale = new float[stars.length];
        float[] greyStartY = new float[stars.length];
        float[] goldStartScale = new float[stars.length];
        for (int i = 0; i < stars.length; i++) {
            greyStartScale[i] = stars[i].getScaleX();
            greyStartY[i] = stars[i].getTranslationY() / density;
            goldStartScale[i] = filled[i].getScaleX();
        }
        float entrySeconds = lastPaperAudio;
        animateFinite(duration, ms -> {
            float t = ms / 1000f;
            exitPose(primary, t - (clickedPrimary ? 0 : .07f), .31f, 18, 1.75f);
            exitPose(secondary, t - (clickedPrimary ? .07f : 0), .31f, 18, 1.75f);
            if (clean) {
                float fieldDuration = journeyReturn ? .42f : .58f;
                float stagger = journeyReturn ? .045f : .06f;
                float[] targetScales = CLEAN_EXIT_SCALE;
                for (int i = 0; i < fields.length; i++) {
                    float progress = CLEAN_ENTER.getInterpolation(clamp((t - start - (i + 1) * stagger) / fieldDuration));
                    float fieldScale = 1 + targetScales[i] * progress;
                    float fieldY = (-22 + i * 4) * density * progress * fieldScale;
                    float fieldAlpha = clamp(1 - progress);
                    if (i == 4) {
                        // The iOS status caption also inherits the preceding bonus/status carrier.
                        float parent = CLEAN_ENTER.getInterpolation(clamp((t - start - 4 * stagger) / fieldDuration));
                        float parentScale = 1 + targetScales[3] * parent;
                        fieldY = parentScale * (fieldY - 10 * density * parent);
                        fieldScale *= parentScale;
                        fieldAlpha *= clamp(1 - parent);
                    }
                    fields[i].paint(fieldAlpha, fieldScale, fieldY);
                    if (i == 3 && looseBonusLabel != null) looseBonusLabel.paint(fieldAlpha, fieldScale, fieldY);
                }
                float cardStart = journeyReturn ? starEnd : start + .4f;
                float cardProgress = CLEAN_ENTER.getInterpolation(clamp((t - cardStart) / (journeyReturn ? .22f : .65f)));
                pose(resultContent, 1 - PAPER_EASE.getInterpolation(clamp((t - collapse) / fade)),
                        1 - .14f * cardProgress, 0);
            } else {
                exitPose(title, t - .44f, .28f, -18, 1.7f);
                exitPose(status, t - .50f, .28f, -10, 1.7f);
            }
            // Reverse the grey entrance right to left, then retire earned stars in that order.
            for (int i = stars.length - 1; i >= 0; i--) {
                if (i >= earned) {
                    float capturedAge = Math.min(.5f, Math.max(0, entrySeconds - (.52f + i * .22f)));
                    float age = capturedAge - Math.max(0, t - (stars.length - 1 - i) * .11f) * 2;
                    float scale = back(age / .5f, 1.8f);
                    pose(stars[i], clamp(age / .12f), scale, greyStartY[i] + 10 * (greyStartScale[i] - scale));
                } else {
                    float age = t - (stars.length - earned) * .11f - (earned - 1 - i) * .07f;
                    float scale = age < .1f
                            ? goldStartScale[i] + (1.22f - goldStartScale[i]) * back(age / .1f, 2.7f)
                            : 1.22f * (1 - backIn((age - .1f) / .4f, 1.7f));
                    pose(filled[i], age < .5f ? 1 : 0, scale, 0);
                }
            }
        }, action);
    }

    private record CleanExitField(View view, float alpha, float scaleX, float scaleY, float y) {
        CleanExitField(View view) {
            this(view, view.getAlpha(), view.getScaleX(), view.getScaleY(), view.getTranslationY());
        }

        void paint(float opacity, float scale, float offset) {
            view.setAlpha(alpha * opacity);
            view.setScaleX(scaleX * scale);
            view.setScaleY(scaleY * scale);
            view.setTranslationY(y + offset);
        }
    }

    private void exitPose(View view, float age, float duration, float shift, float strength) {
        float p = backIn(age / duration, strength);
        pose(view, clamp(1 - p), 1 - p, shift * p);
    }

    private static float backIn(float p, float strength) {
        float t = clamp(p);
        return t * t * ((strength + 1) * t - strength);
    }

    private void animateFinite(int duration, java.util.function.IntConsumer paint, Runnable completion) {
        ValueAnimator motion = ValueAnimator.ofInt(0, duration);
        clock = motion;
        motion.setDuration(duration);
        motion.setInterpolator(new LinearInterpolator());
        motion.addUpdateListener(value -> paint.accept((int) value.getAnimatedValue()));
        motion.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animator) {
                if (clock != motion) return;
                clock = null;
                completion.run();
            }
        });
        motion.start();
        if (!hasWindowFocus()) motion.pause();
    }

    void setActive(boolean active) {
        rewardCard.setEffectActive(active && reward.getVisibility() == VISIBLE && !rewardAnimating);
        if (!active) {
            rewardPinchStream = false;
            if (rewardSecondPointer >= 0) {
                rewardSecondPointer = -1;
                setRewardZoom(1);
            }
            if (trackingReward) {
                trackingReward = false;
                rewardCard.settleDrag();
            }
            hideCollectCoach();
        } else if (revealed && !rewardAnimating && !rewardPinchReturning && reward.getVisibility() == VISIBLE) {
            scheduleCollectCoach(1000);
        }
        if (clock == null) return;
        if (active) clock.resume();
        else clock.pause();
    }

    void dispose() {
        magicCard.retire();
        trackingReward = false;
        rewardPinchStream = false;
        rewardPinchReturning = false;
        rewardSecondPointer = -1;
        hideCollectCoach();
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.stopOwner(this);
        rewardCard.setEffectActive(false);
        rewardCard.stopEffect();
        ValueAnimator retired = clock;
        clock = null;
        if (retired != null) retired.cancel();
        if (celebration != null) celebration.retire();
    }
}
