package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.animation.LinearInterpolator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowInsets;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Mounted first-play board. The release Swift recipe owns all cells and tutorial state. */
@SuppressLint("ViewConstructor")
final class ForestStageView extends FrameLayout {
    static { System.loadLibrary("StackToSixAndroidRuntime"); }
    private static native long open(int columns, long seed, int fixture, int board, String saveDirectory, boolean restarting, boolean tablet);
    private static native String project(long session, int action);
    private static native boolean expireCombo(long session, double now);
    private static native boolean readBackpackDie(long session, String id);
    private static native boolean sampleEntry(long session, double seconds, float[] poses);
    private static native boolean gesture(long stage, int action, int column, int row, int pointer, double now);
    private static native int coinArrived(long session, String receiptID);
    private static native String laserLayout(long session, double width, double height, double left,
                                             double top, double pitch);
    private static native void release(long session);

    private final DiceGrid grid;
    private final BoardHudCoinFlight coinFlights;
    private boolean resultPresentationReady = true;
    private boolean resultNewRecord;
    private final FrameLayout lesson;
    private final ForestTutorialHeader header;
    private final ImageView illustration;
    private final TextView heading;
    private final TextView body;
    private final Button next;
    private final View veil;
    private final TutorialHudPointer hudPointer;
    private boolean collectionPointerEntering;
    private String tutorialCollectionDieID = "";
    private final boolean restoreObjective;
    private final boolean restoreDismissal;
    private final boolean haptics;
    private final int fixture;
    private final boolean classicDice;
    private final TextView previewCaption;
    private final int sheetHeight;
    private long session;
    private int topInset;
    private int bottomInset;
    private boolean ready;
    private boolean confirmedBoardExit;
    private boolean boardDepartureSoundStarted;
    private double comboExpirationDeadline = Double.NaN;
    private long scheduledComboExpiry = -1;
    private final Runnable comboExpiryWake = this::refreshExpiredCombo;
    private double entrySeconds;
    private double[] entryHapticBeats = new double[0];
    private boolean boardEntrySoundStarted;
    private boolean awaitingPaint;
    private boolean painted;
    private ValueAnimator focusMotion;
    private Animator sheetMotion;
    private Animator headerMotion;
    private int tutorialStep = 1;
    private boolean specialBarLesson;
    private boolean deliveryPrompt;
    private boolean meterOpenPending;
    private boolean tutorialActive = true;
    private boolean tutorialRun = true;
    private boolean restoredRun;
    private boolean savedObjective;
    private int resultScore;
    private int boardScore, boardBest, resultCombo, resultEfficiency, resultStars;
    private boolean resultContinue;
    private boolean resultArcadeReached;
    private String resultReward, resultRewardName;
    private int resultRewardStars;
    private Bitmap preparedResultReward;
    private JourneyMagicCard.Source preparedInterimReward;
    private FutureTask<Void> resultRewardLoad;
    private boolean resultRewardPrepared, awaitingResultReward;
    private Runnable prepareResultWorld = () -> {};
    private JourneyResultView resultView;
    private final int boardNumber;
    private int nextBoard;
    private boolean collectionLesson;
    private boolean comboLesson;
    private boolean completionLesson;
    private boolean needsEncouragement;
    private String terminalKind;
    private final ForestBoardHud hud;
    private final ArcadeRoundFooter arcadeRound;
    private final BoardIdleHintView idlePrompt;
    private boolean idlePromptEligible;
    private final JourneyBoardDecor scenery;
    private final Handler artworkDelivery = new Handler(Looper.getMainLooper());
    private FutureTask<Void> artworkLoad;
    private Runnable onSceneReady;
    private Runnable onCoveredBoardPaint;
    private boolean artworkPrepared;
    private boolean sceneryPrepared;
    private boolean tutorialHudEntered;
    private boolean tutorialHudEntrancePending;
    private View backpackSheet;
    private View backpackCollection;
    private Animator backpackMotion;
    private final java.util.Map<View, Integer> obscuredAccessibility = new java.util.IdentityHashMap<>();
    private boolean closingBackpack;
    private final OrdinaryBoardSound ordinarySound;
    private int stageNumber;
    private final boolean arcade;
    private Bitmap exitPaper;
    private BoardExitConfirmationView exitConfirmation;
    private JourneyHistoryView historySheet;
    private Runnable pendingHudAction;
    private boolean historyReturnHudTouch;
    private final Runnable onClose;
    private final Runnable onRestart;
    private final java.util.function.IntConsumer onContinue;
    private int deliveryColumn, deliveryRow;
    private String deliveryArchetype = "", deliveryArtwork = "";
    private ValueAnimator deliveryMotion;
    private final ImageView deliveryBag;
    private final android.graphics.drawable.Drawable deliveryBee;
    private float deliveryTime;
    private boolean guidedDelivery;
    private float deliveryCarrierRotation;
    private static final int[] ARCADE_CARRIER_FRAMES = {
            R.drawable.arcade_box_frame_1, R.drawable.arcade_box_frame_2, R.drawable.arcade_box_frame_3,
            R.drawable.arcade_box_frame_4, R.drawable.arcade_box_frame_5, R.drawable.arcade_box_frame_6,
            R.drawable.arcade_box_frame_7, R.drawable.arcade_box_frame_8, R.drawable.arcade_box_frame_9,
            R.drawable.arcade_box_frame_10
    };
    private static final int[] CARRIER_FRAME_RESOURCES = {
            R.drawable.tutorial_bag_frame_1, R.drawable.tutorial_bag_frame_2,
            R.drawable.tutorial_bag_frame_3, R.drawable.tutorial_bag_frame_4,
            R.drawable.tutorial_bag_frame_5, R.drawable.tutorial_bag_frame_6,
            R.drawable.tutorial_bag_frame_7, R.drawable.tutorial_bag_frame_8,
            R.drawable.tutorial_bag_frame_9, R.drawable.tutorial_bag_frame_10,
            R.drawable.tutorial_bag_frame_11, R.drawable.tutorial_bag_frame_12,
            R.drawable.tutorial_bag_frame_13, R.drawable.tutorial_bag_frame_14,
            R.drawable.tutorial_bag_frame_15, R.drawable.tutorial_bag_frame_16,
            R.drawable.tutorial_bag_frame_17, R.drawable.tutorial_bag_frame_18,
            R.drawable.tutorial_bag_frame_19, R.drawable.tutorial_bag_frame_20
    };
    private android.graphics.drawable.Drawable[] carrierFrames;
    private int carrierFrame;
    private float pendingMeter;
    private boolean carriesArcadeMeter, preservingArcadeMeter;
    private final Runnable admitObjective = this::admitAfterPaint;
    private boolean acknowledged;
    private boolean objectiveReceipt;
    private boolean dismissed;

    ForestStageView(Context context, int board, String journeySaveDirectory, int arcadeVariant, long seed,
                    boolean restoreObjective, boolean restoreDismissal, boolean haptics,
                    int fixture, boolean classicDice, boolean restarting, Runnable onClose, Runnable onRestart,
                    java.util.function.IntConsumer onContinue) {
        super(context);
        this.restoreObjective = restoreObjective;
        this.restoreDismissal = restoreDismissal;
        this.haptics = haptics;
        boardNumber = board;
        arcade = arcadeVariant >= 0;
        stageNumber = (board - 1) % 10 + 1;
        this.onClose = onClose;
        this.onRestart = onRestart;
        this.onContinue = onContinue;
        ordinarySound = new OrdinaryBoardSound(context);
        this.fixture = BuildConfig.DEBUG ? fixture : 0;
        this.classicDice = this.fixture != 0 && classicDice;
        setClipChildren(false);
        setBackgroundColor(0xfff4eee8);
        addView(AppPaperSurface.textureOnly(context, .68f), new LayoutParams(-1, -1));
        boolean tablet = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        int columns = tablet ? 7 : 5;
        int rows = 9;
        session = arcade
                ? NativeWorldLayout.arcadeStage(columns, seed, arcadeVariant, journeySaveDirectory, restarting, tablet)
                : open(columns, seed, this.fixture, board, journeySaveDirectory, restarting, tablet);
        if (session != 0) {
            try {
                JSONObject state = new JSONObject(project(session, 0)).getJSONObject("state");
                columns = state.getInt("columns");
                rows = state.getInt("rows");
            } catch (JSONException invalid) {
                release(session);
                session = 0;
            }
        }
        grid = new DiceGrid(context, columns, rows);
        grid.setVisibility(INVISIBLE);
        int boardLabel = switch (this.fixture) {
            case 1 -> R.string.dev_wood;
            case 2 -> R.string.dev_end_game;
            case 3 -> R.string.dev_wild_drag;
            default -> R.string.forest_stage_one;
        };
        grid.setContentDescription(board == 1 || this.fixture != 0 ? getResources().getString(boardLabel)
                : getResources().getString(R.string.journey_board_number, (board - 1) % 10 + 1));
        addView(grid, new LayoutParams(-1,-1));
        previewCaption = this.fixture == 0 ? null : label(20, true);
        if (previewCaption != null) {
            previewCaption.setText(boardLabel);
            addView(previewCaption, below(dp(26), dp(44)));
        }

        deliveryBag = picture(arcade ? R.drawable.arcade_box : R.drawable.tutorial_bag_closed, ImageView.ScaleType.FIT_CENTER);
        deliveryBag.setVisibility(INVISIBLE);
        deliveryBag.setContentDescription(getResources().getString(openCollectionLabel()));
        deliveryBag.setOnClickListener(v -> advance());
        LayoutParams bagLayout = new LayoutParams(dp(185), dp(194), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bagLayout.bottomMargin = sheetHeightForCarrier();
        addView(deliveryBag, bagLayout);
        deliveryBee = getResources().getDrawable(R.drawable.tutorial_bee, context.getTheme());

        header = new ForestTutorialHeader(context);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, 0, Gravity.TOP));
        hud = new ForestBoardHud(context, arcade, () -> openExitConfirmation(true), () -> openCollection(true),
                () -> openHistory(false), () -> openHistory(true));
        addView(hud, new LayoutParams(LayoutParams.MATCH_PARENT, 0, Gravity.TOP));
        coinFlights = new BoardHudCoinFlight(context, this::onCoinArrivals, ordinarySound::tntCoinLaunch);
        addView(coinFlights, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        updateHud();
        arcadeRound = arcade ? new ArcadeRoundFooter(context, arcadeVariant) : null;
        if (arcadeRound != null) {
            addView(arcadeRound, new LayoutParams(LayoutParams.MATCH_PARENT, dp(32), Gravity.BOTTOM));
        }
        veil = new View(context);
        veil.setBackgroundColor(0x14fff7ef);
        veil.setVisibility(INVISIBLE);
        addView(veil, new LayoutParams(-1,-1));

        sheetHeight = dp(245);
        lesson = new FrameLayout(context);
        lesson.setClipChildren(false);
        lesson.setVisibility(INVISIBLE);
        addView(lesson, new LayoutParams(-1, sheetHeight, Gravity.BOTTOM));

        ImageView page = picture(R.drawable.tutorial_paper, ImageView.ScaleType.CENTER_CROP);
        GradientDrawable rounded = new GradientDrawable();
        rounded.setColor(Color.WHITE);
        rounded.setCornerRadius(dp(36));
        page.setBackground(rounded);
        page.setClipToOutline(true);
        lesson.addView(page,new LayoutParams(-1, sheetHeight + dp(40)));

        illustration = picture(R.drawable.tutorial_objective, ImageView.ScaleType.FIT_CENTER);
        illustration.setVisibility(INVISIBLE);
        // The illustration follows the sheet. Only the paper raster is clipped to its rounded outline.
        lesson.addView(illustration, new LayoutParams(-1, dp(200), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        heading = label(26, true);
        lesson.addView(heading, below(dp(28),dp(40)));
        body = label(18,false);
        body.setIncludeFontPadding(false);
        lesson.addView(body, below(dp(74),dp(56)));
        next = new ModalCtaButton(context);
        next.setAllCaps(false);
        next.setGravity(Gravity.CENTER);
        next.setPadding(0,0,0,dp(5));
        next.setBackground(new ReleaseCtaFace(getResources().getDisplayMetrics().density));
        next.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        next.setTextColor(0xfffff4de);
        next.setTextSize(23);
        next.setText(R.string.got_it);
        next.setStateListAnimator(null);
        next.setSoundEffectsEnabled(false);
        next.setOnClickListener(v -> {
            ((ModalCtaButton) v).accepted();
            advance();
        });
        LayoutParams buttonLayout = new LayoutParams(dp(136),dp(72),Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        buttonLayout.topMargin = dp(153);
        lesson.addView(next,buttonLayout);
        idlePrompt = new BoardIdleHintView(context, () -> this.fixture == 0 && idlePromptEligible
                && hasWindowFocus() && isAttachedToWindow() && isShown() && grid.idleAdmitted()
                && historySheet == null && !meterOpenPending && !grid.feedbackOwnsMove
                && grid.postcheckDeadlines.isEmpty());
        addView(idlePrompt, new LayoutParams(-1, -1));
        hudPointer = new TutorialHudPointer(context, hud);
        addView(hudPointer, new LayoutParams(-1, -1));
        setOnApplyWindowInsetsListener((view, insets) -> {
            topInset = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top
                    : Math.max(insets.getStableInsetTop(),
                            insets.getDisplayCutout() == null ? 0 : insets.getDisplayCutout().getSafeInsetTop());
            bottomInset = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom : insets.getStableInsetBottom();
            requestLayout();
            return insets;
        });
        boolean projected = read(0);
        if (projected && this.fixture == 0 && !tutorialRun && !arcade) {
            scenery = new JourneyBoardDecor(context, board);
            addView(scenery, indexOfChild(grid) + 1, new LayoutParams(-1, -1));
        } else scenery = null;
        if (scenery == null) sceneryPrepared = true;
        else scenery.whenPrepared(() -> {
            sceneryPrepared = true;
            deliverSceneReady();
        });
        if (projected) grid.sample(0);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (session == 0) {
            artworkPrepared = true;
            deliverSceneReady();
            return;
        }
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null && ValueAnimator.areAnimatorsEnabled()) audio.prepareBoardEntry(this);
        android.content.res.Resources resources = getResources();
        artworkLoad = new FutureTask<>(() -> {
            Bitmap holder = entryBitmap(resources, R.drawable.ordinary_tile);
            Bitmap wood = entryBitmap(resources, R.drawable.release_wood_faces);
            Bitmap ghost = entryBitmap(resources, R.drawable.board_ghost);
            Bitmap coin = entryBitmap(resources, R.drawable.board_hud_coin);
            Bitmap[] coinSheets = BoardHudCoinFlight.prepareSheets(getContext().getAssets());
            Bitmap hand = entryBitmap(resources, R.drawable.tutorial_drag_hand);
            Bitmap paper = entryBitmap(resources, R.drawable.settings_story_paper);
            Bitmap[] idleClouds = this.fixture == 0 ? BoardIdleHintView.loadClouds(resources) : null;
            java.util.Map<String, Bitmap> collectionMaterial = new java.util.HashMap<>();
            for (String file : new String[]{"dice holder", "dice holder desno", "dice holder locked", "lokot"}) {
                String path = "assets/backpack/" + file + "@2x.png";
                collectionMaterial.put(path, decodeBackpackBitmap(path));
            }
            if (Thread.currentThread().isInterrupted()) return null;
            artworkDelivery.post(() -> {
                if (artworkLoad == null || !isAttachedToWindow()) return;
                artworkLoad = null;
                exitPaper = paper;
                if (arcadeRound != null) arcadeRound.setPaper(paper);
                backpackArt.putAll(collectionMaterial);
                grid.setEntryArtwork(holder, wood, ghost, hand);
                coinFlights.setArtwork(coin, coinSheets);
                idlePrompt.setClouds(idleClouds);
                artworkPrepared = true;
                deliverSceneReady();
            });
            return null;
        });
        new Thread(artworkLoad, "journey-board-entry-artwork").start();
    }

    private static Bitmap entryBitmap(android.content.res.Resources resources, int id) {
        if (Thread.currentThread().isInterrupted()) return null;
        try {
            Bitmap bitmap = BitmapFactory.decodeResource(resources, id);
            if (bitmap != null) bitmap.prepareToDraw();
            return bitmap;
        } catch (android.content.res.Resources.NotFoundException unavailable) {
            android.util.Log.w("ForestStageView", "Board entry artwork is unavailable", unavailable);
            return null;
        }
    }

    void whenSceneReady(Runnable callback) {
        onSceneReady = callback;
        deliverSceneReady();
    }

    private void deliverSceneReady() {
        if (onSceneReady == null || !artworkPrepared || !sceneryPrepared) return;
        if (grid.hasEntryArtwork() && !grid.initialWildFacesPrepared()) return;
        Runnable callback = onSceneReady;
        onSceneReady = null;
        callback.run();
    }

    void whenCoveredBoardPainted(Runnable callback) {
        if (session == 0 || !grid.hasEntryArtwork()) {
            callback.run();
            return;
        }
        onCoveredBoardPaint = callback;
        grid.setVisibility(VISIBLE);
        grid.sample(0);
    }

    private int sheetHeightForCarrier() { return dp(220); }

    private void updateHud() {
        boolean visible = fixture == 0 && !tutorialActive;
        if (visible && tutorialRun && !tutorialHudEntered) {
            tutorialHudEntered = true;
            tutorialHudEntrancePending = collectionLesson && ValueAnimator.areAnimatorsEnabled();
            if (tutorialHudEntrancePending) hud.paintTutorialEntry(0);
        }
        hud.showGroups(visible, !collectionLesson, !collectionLesson && !comboLesson && !completionLesson,
                ready && terminalKind == null, !comboLesson && !completionLesson);
        hud.setBackpackAlertActive(visible && ready && terminalKind == null && obscuredAccessibility.isEmpty());
        reconcileComboExpiry();
    }

    private boolean canRefreshCombo() {
        return ready && session != 0 && terminalKind == null && obscuredAccessibility.isEmpty()
                && isAttachedToWindow() && isShown() && hasWindowFocus();
    }

    private void reconcileComboExpiry() {
        // Use the same monotonic clock that timestamps accepted drops. Queue
        // just the deadline so a settled board need not render to expire.
        long due = canRefreshCombo() && Double.isFinite(comboExpirationDeadline)
                ? (long) Math.floor(comboExpirationDeadline * 1000) + 1 : -1;
        if (scheduledComboExpiry == due) return;
        removeCallbacks(comboExpiryWake);
        scheduledComboExpiry = due;
        if (due >= 0) postDelayed(comboExpiryWake, Math.max(0, due - SystemClock.uptimeMillis()));
    }

    private void refreshExpiredCombo() {
        scheduledComboExpiry = -1;
        if (canRefreshCombo() && expireCombo(session, SystemClock.uptimeMillis() / 1000.0)) {
            comboExpirationDeadline = Double.NaN;
            hud.setCombo(0);
        }
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        reconcileComboExpiry();
    }

    private LayoutParams below(int margin, int height) {
        LayoutParams params = new LayoutParams(-1,height,Gravity.TOP);
        params.topMargin = margin;
        return params;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int viewport = MeasureSpec.getSize(widthSpec);
        float density = getResources().getDisplayMetrics().density;
        float widthDp = viewport / density;
        int height = MeasureSpec.getSize(heightSpec);
        ForestBoardGeometry geometry = ForestBoardGeometry.make(widthDp, height / density,
                topInset / density, bottomInset / density, grid.columns, grid.rows,
                scenery != null && boardNumber <= 10);
        if (arcadeRound != null) {
            LayoutParams roundLayout = (LayoutParams) arcadeRound.getLayoutParams();
            roundLayout.height = arcadeRound.useTabletScale(geometry.tablet());
            roundLayout.bottomMargin = Math.max(dp(27), bottomInset + dp(8));
            if (!geometry.tablet() && height >= viewport && arcadeRound.getVisibility() == VISIBLE) {
                float footerTop = (height - roundLayout.bottomMargin - roundLayout.height) / density;
                geometry = geometry.fittingArcadePhoneLane(ForestTutorialHeader.phoneDividerBottom(widthDp),
                        footerTop, grid.columns, grid.rows);
            }
        }
        grid.place(geometry, density);
        if (resultView != null) {
            resultView.placeArcadeRoundClouds(grid.boardY, grid.boardY + (grid.rows - 1) * grid.stride + grid.side);
        }
        header.getLayoutParams().height = header.place(viewport, geometry);
        hud.getLayoutParams().height = hud.place(widthDp, geometry);
        float artScale = geometry.tablet() ? 1.4f : 1;
        int width = Math.min(viewport - dp(28), dp(360 * artScale));
        LayoutParams art = (LayoutParams) illustration.getLayoutParams();
        art.width = Math.max(1,width);
        art.height = Math.round(art.width * (float)illustration.getDrawable().getIntrinsicHeight()
                / illustration.getDrawable().getIntrinsicWidth());
        int systemClearance = Math.max(0,bottomInset - dp(12));
        int copyInset = deliveryPrompt ? dp(16) : 0;
        ((LayoutParams) heading.getLayoutParams()).topMargin = dp(28) + copyInset;
        ((LayoutParams) body.getLayoutParams()).topMargin = dp(74) + copyInset;
        ((LayoutParams) next.getLayoutParams()).topMargin = dp(153) + copyInset;
        LayoutParams bag = (LayoutParams) deliveryBag.getLayoutParams();
        bag.width = Math.min(dp(216), viewport / 2);
        bag.height = Math.round(bag.width * 438f / 379);
        bag.bottomMargin = sheetHeight + systemClearance + copyInset - dp(64)
                + Math.round(bag.width * 106f / 379) - bag.height;
        LayoutParams sheet = (LayoutParams) lesson.getLayoutParams();
        sheet.height = sheetHeight + systemClearance + copyInset;
        lesson.getChildAt(0).getLayoutParams().height = sheet.height + dp(40);
        art.topMargin = tutorialArtOverlap(art.height, artScale, geometry.tablet()) - art.height;
        super.onMeasure(widthSpec,heightSpec);
    }

    List<Animator> motion(boolean entering) {
        if (entering) return stageEntryMotion(false);
        if (confirmedBoardExit) return List.of(confirmedBoardExitMotion());
        return List.of(ReleaseMotion.fade(this, false, 220, 0));
    }

    boolean hasConfirmedBoardExit() { return confirmedBoardExit; }

    private ValueAnimator confirmedBoardExitMotion() {
        var cells = ClearedBoardDeparture.cells(grid.columns * grid.rows);
        double audioDuration = ClearedBoardDeparture.audioDuration(cells);
        double duration = ClearedBoardDeparture.duration(audioDuration);
        ValueAnimator departure = ValueAnimator.ofFloat(0, (float) duration);
        departure.setInterpolator(new LinearInterpolator());
        departure.setDuration((long) Math.ceil(duration * 1000));
        departure.addUpdateListener(clock -> {
            float seconds = (float) clock.getAnimatedValue();
            paintBoardDeparture(cells, seconds, seconds, false);
            if (!boardDepartureSoundStarted) {
                boardDepartureSoundStarted = true;
                AndroidGameAudio audio = AndroidGameAudio.from(this);
                if (audio != null && audioDuration > 0) audio.playBoardExit(this, audioDuration);
            }
        });
        return departure;
    }

    private void paintBoardDeparture(ClearedBoardDeparture.Cell[] cells, float seconds,
                                     float chromeAge, boolean keepUpperChrome) {
        grid.paintClearedExit(cells, seconds);
        if (!keepUpperChrome) {
            header.paintClearedExit(chromeAge);
            hud.paintClearedExit(chromeAge);
        }
        if (scenery != null) scenery.paintClearedExit(chromeAge);
        if (arcadeRound != null) {
            float progress = ClearedBoardDeparture.roundProgress(chromeAge);
            arcadeRound.setTranslationY(dp(72) * progress);
            arcadeRound.setAlpha(1 - progress);
        }
    }

    void prepareArcadeAnnouncement() {
        if (arcadeRound != null) arcadeRound.paintEntry(0);
    }

    ArcadeRoundCue arcadeEntryCue() {
        if (!arcade || tutorialRun || session == 0) return null;
        return new ArcadeRoundCue(getContext(),
                getResources().getString(R.string.arcade_round_number, stageNumber),
                getResources().getString(arcadeRound.modeName));
    }

    void primeArcadeContinuationMeter(ForestStageView departed) {
        if (!carriesArcadeMeter) return;
        preservingArcadeMeter = true;
        header.primeCarriedMeter(departed.header.paintedMeter());
    }

    List<Animator> arcadeContinuationMotion() {
        return stageEntryMotion(true);
    }

    private List<Animator> stageEntryMotion(boolean keepUpperChrome) {
        if (session == 0 || !grid.hasEntryArtwork()) return List.of();
        grid.setVisibility(VISIBLE);
        ValueAnimator wave = ValueAnimator.ofFloat(0f, (float) entrySeconds);
        wave.setInterpolator(new LinearInterpolator());
        wave.setDuration((long)Math.ceil(entrySeconds * 1000));
        boolean ordinary = fixture == 0 && !tutorialRun;
        if (ordinary) {
            hud.paintEntry(keepUpperChrome ? 1f : 0);
            header.paintBoardEntry(keepUpperChrome ? 1f : 0);
            if (arcadeRound != null) arcadeRound.paintEntry(0);
            header.setVisibility(VISIBLE);
            updateHud();
        }
        double[] hapticBeats = entryHapticBeats;
        wave.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            private int nextHaptic;

            @Override public void onAnimationUpdate(ValueAnimator clock) {
                float seconds = (float) clock.getAnimatedValue();
                boolean hapticDue = false;
                while (nextHaptic < hapticBeats.length && seconds >= hapticBeats[nextHaptic]) {
                    nextHaptic++;
                    hapticDue = true;
                }
                if (hapticDue && haptics) {
                    AndroidHaptics.impact(ForestStageView.this, AndroidHaptics.Style.LIGHT, true);
                }
                paintBoardEntry(seconds, ordinary, keepUpperChrome);
            }
        });
        return List.of(wave);
    }

    private void paintBoardEntry(float seconds, boolean ordinary, boolean keepUpperChrome) {
        if (!boardEntrySoundStarted) {
            boardEntrySoundStarted = true;
            AndroidGameAudio audio = AndroidGameAudio.from(this);
            if (audio != null) audio.playBoardEntry(this, entrySeconds);
        }
        grid.sample(seconds);
        if (scenery != null) scenery.paintEntry(seconds - ForestBoardHud.ENTRY_WAIT);
        if (ordinary) {
            if (!keepUpperChrome) {
                hud.paintEntry(seconds);
                header.paintBoardEntry(seconds);
            }
            if (arcadeRound != null) arcadeRound.paintEntry(seconds);
        }
    }

    void afterEntry() {
        if (ready || awaitingPaint) return;
        if (session == 0 || !grid.hasEntryArtwork()) {
            android.widget.Toast.makeText(getContext(), R.string.journey_open_failed, android.widget.Toast.LENGTH_SHORT).show();
            post(onClose);
            return;
        }
        awaitingPaint = true;
        grid.setVisibility(VISIBLE);
        // Includes disabled motion and Activity recreation. A rendered final frame is required.
        if (scenery != null) scenery.paintEntry(JourneyBoardDecorPlan.ENTRY_DURATION);
        grid.sample(entrySeconds);
    }

    private void admitAfterPaint() {
        if (!awaitingPaint || !painted || !isAttachedToWindow() || !hasWindowFocus() || !isShown()) return;
        awaitingPaint = false;
        if (!read(1)) {
            android.widget.Toast.makeText(getContext(), R.string.journey_open_failed,
                    android.widget.Toast.LENGTH_SHORT).show();
            post(onClose);
            return;
        }
        ready = true;
        // A board can mount underneath an already focused Activity without
        // receiving a new window-focus event.
        ordinarySound.prepare();
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.releaseBoardEntry(this);
        coinFlights.setActive(obscuredAccessibility.isEmpty());
        if (!preservingArcadeMeter) header.setMeter(pendingMeter);
        if (fixture != 0) {
            acknowledged = true;
            dismissed = true;
            updateFocus();
            paintLesson();
            return;
        }
        if (!tutorialRun) {
            acknowledged = true;
            dismissed = true;
            // The final admission frame keeps the chrome fully revealed when
            // the display has skipped the last frame of its independent mask.
            hud.paintEntry(1f);
            header.paintBoardEntry(1f);
            if (arcadeRound != null) arcadeRound.paintEntry(1f);
            updateFocus();
            if (terminalKind != null) {
                showJourneyResult();
                return;
            }
            paintLesson();
            showSpecialBar(false);
            if (preservingArcadeMeter) {
                header.fillCarriedMeter(pendingMeter, this::startPendingDelivery);
            }
            startPendingDelivery();
            return;
        }
        if (terminalKind != null && resultPresentationReady) {
            showJourneyResult();
            return;
        }
        if (restoredRun) {
            tutorialHudEntered = !tutorialActive;
            acknowledged = savedObjective;
            objectiveReceipt = savedObjective;
            deliveryPrompt = tutorialActive && tutorialStep == 3 && !specialBarLesson && pendingMeter >= .999999f;
            if (needsEncouragement) read(6);
            dismissed = acknowledged && (tutorialActive ? tutorialStep == 3 && !specialBarLesson && !deliveryPrompt
                    : !collectionLesson && !comboOrCompletionPending());
            if (deliveryPrompt) {
                prepareCarrierFrames();
                showDeliveryCarrier();
            }
        } else if (restoreObjective && read(2)) {
            objectiveReceipt = true;
            acknowledged = true;
        }
        if (!restoredRun) dismissed = acknowledged && restoreDismissal;
        updateFocus();
        paintLesson();
        speakLesson();
        if (acknowledged) showSpecialBar(false);
        grid.refreshHint();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        reconcileComboExpiry();
        if (focused && ready) ordinarySound.prepare();
        else ordinarySound.stop();
        if (!focused) {
            pendingHudAction = null;
            stopBackpackLanding();
        }
        grid.onInteractionFocus(focused && exitConfirmation == null && historySheet == null && backpackSheet == null);
        if (focused && awaitingPaint) grid.invalidate();
        if (resultView != null) resultView.setActive(focused);
        else if (focused && awaitingResultReward && resultRewardPrepared) showJourneyResult();
        coinFlights.setActive(focused && ready && obscuredAccessibility.isEmpty());
        lifecycle(focusMotion, focused);
        lifecycle(sheetMotion, focused);
        lifecycle(headerMotion, focused);
        lifecycle(deliveryMotion, focused);
        lifecycle(backpackMotion, focused);
        if (backpackSheet instanceof FrameLayout overlay && overlay.getChildAt(0) instanceof BackpackPlane card
                && card.close != null) {
            if (!focused && !closingBackpack) card.cancelDrag();
            card.idle.setForeground(focused && !card.dragHoldsIdle());
            lifecycle(card.guideMotion, focused);
            card.invalidate();
            if (focused) card.close.resumeFeedback();
            else {
                card.pendingSelection = null;
                card.close.suspendFeedback();
            }
        }
        if (exitConfirmation != null) exitConfirmation.setActive(focused);
        if (historySheet != null) {
            if (focused) historySheet.resumeMotion();
            else historySheet.pauseMotion();
        }

    }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        int action = event.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            historyReturnHudTouch = historySheet != null && historySheet.acceptsReturningHudTouch()
                    && hasWindowFocus() && hud.hitsAction(event.getX() - hud.getX(), event.getY() - hud.getY());
        }
        if (!historyReturnHudTouch) return super.dispatchTouchEvent(event);
        android.view.MotionEvent forwarded = android.view.MotionEvent.obtain(event);
        forwarded.offsetLocation(-hud.getX(), -hud.getY());
        try {
            hud.dispatchTouchEvent(forwarded);
        } finally {
            forwarded.recycle();
        }
        if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
            historyReturnHudTouch = false;
        }
        return true;
    }

    private boolean finishHistoryForHudAction(Runnable action) {
        if (historySheet == null || !historySheet.acceptsReturningHudTouch() || !hasWindowFocus()) return false;
        pendingHudAction = action;
        clearHistory(true);
        return true;
    }

    void openExitConfirmation() {
        openExitConfirmation(false);
    }

    private void openExitConfirmation(boolean hudContact) {
        if (hudContact && finishHistoryForHudAction(() -> openExitConfirmation(true))) return;
        pendingHudAction = null;
        if (exitConfirmation != null || historySheet != null) return;
        if (fixture != 0) {
            if (hudContact) AndroidGameAudio.cue(this, "back");
            onClose.run();
            return;
        }
        if (!ready || !hasWindowFocus() || terminalKind != null || backpackSheet != null
                || sheetMotion != null || deliveryMotion != null || deliveryPrompt || meterOpenPending
                || grid.dragging != null) return;
        if (hudWaitsForBoard()) {
            pendingHudAction = () -> openExitConfirmation(hudContact);
            return;
        }
        if (tutorialRun) {
            if (hudContact) {
                AndroidGameAudio.cue(this, "back");
                AndroidHaptics.contact(this);
            }
            if (!arcade && dismissed && lesson.getVisibility() != VISIBLE && grid.isShown()) {
                confirmedBoardExit = true;
            }
            onClose.run();
            return;
        }
        if (exitPaper == null) return;
        if (hudContact) AndroidGameAudio.cue(this, "back");
        AndroidHaptics.contact(this);
        AndroidGameAudio.modalEnter(this);
        obscureBoardForSheet();
        exitConfirmation = new BoardExitConfirmationView(getContext(), stageNumber, arcade, exitPaper,
                () -> clearExitConfirmation(true), () -> {
                    clearExitConfirmation(false);
                    confirmedBoardExit = true;
                    onClose.run();
                }, () -> {
                    clearExitConfirmation(false);
                    onRestart.run();
                });
        grid.onInteractionFocus(false);
        grid.invalidate();
        addView(exitConfirmation, new LayoutParams(-1, -1));
        exitConfirmation.enter();
    }

    boolean dismissExitConfirmation() {
        if (exitConfirmation == null) return false;
        exitConfirmation.requestClose();
        return true;
    }

    private void clearExitConfirmation(boolean resumeBoard) {
        if (exitConfirmation == null) return;
        removeView(exitConfirmation);
        exitConfirmation = null;
        obscuredAccessibility.forEach(View::setImportantForAccessibility);
        obscuredAccessibility.clear();
        updateHud();
        coinFlights.setActive(ready && hasWindowFocus());
        if (resumeBoard) grid.onInteractionFocus(hasWindowFocus());
    }

    private void obscureBoardForSheet() {
        hud.setBackpackAlertActive(false);
        coinFlights.setActive(false);
        for (int index = 0; index < getChildCount(); index++) {
            View child = getChildAt(index);
            obscuredAccessibility.put(child, child.getImportantForAccessibility());
            child.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        reconcileComboExpiry();
    }

    private void openHistory(boolean combo) {
        if (finishHistoryForHudAction(() -> openHistory(combo))) return;
        pendingHudAction = null;
        if (historySheet != null || exitConfirmation != null || backpackSheet != null || !ready
                || !acknowledged || !hasWindowFocus() || exitPaper == null || terminalKind != null
                || tutorialActive || sheetMotion != null || deliveryMotion != null || deliveryPrompt
                || meterOpenPending || grid.dragging != null) return;
        // A visible counter can be tapped while the previous move still owns the board.
        // Consume one selection when that move and its endgame check release ownership.
        if (hudWaitsForBoard()) {
            pendingHudAction = () -> openHistory(combo);
            return;
        }
        String projection = project(session, combo ? 13 : 12);
        if (projection == null) return;
        try {
            JSONObject model = new JSONObject(projection);
            JSONArray points = model.getJSONArray("points");
            List<JourneyStageCardView.HistoryPoint> rows = new ArrayList<>();
            for (int index = 0; index < points.length(); index++) {
                JSONObject point = points.getJSONObject(index);
                Long date = point.isNull("date") ? null : Math.round(point.getDouble("date") * 1000);
                rows.add(new JourneyStageCardView.HistoryPoint(
                        ForestBoardHud.displayNumber(point.getInt("value")), date,
                        point.isNull("roundsWon") ? null : point.getInt("roundsWon")));
            }
            String current = ForestBoardHud.displayNumber(model.getInt("current"));
            AndroidGameAudio.cue(this, "tab");
            obscureBoardForSheet();
            grid.onInteractionFocus(false);
            grid.invalidate();
            historySheet = new JourneyHistoryView(getContext(), combo, rows, exitPaper, hud.historyIcon(combo),
                    current, model.isNull("subtitle") ? null : model.getString("subtitle"),
                    model.isNull("currentRounds") ? null : model.getInt("currentRounds"),
                    (returning, elapsed) -> {}, () -> clearHistory(true));
            addView(historySheet, new LayoutParams(-1, -1));
            historySheet.enter();
            AndroidHaptics.contact(historySheet);
        } catch (JSONException invalid) {
            android.util.Log.w("StackToSixStage", "Invalid board history", invalid);
        }
    }

    private boolean hudWaitsForBoard() {
        return grid.returning != null || grid.feedbackOwnsMove || !grid.postcheckDeadlines.isEmpty();
    }

    private void runPendingHudActionIfReady() {
        if (pendingHudAction == null || historySheet != null || hudWaitsForBoard()) return;
        Runnable action = pendingHudAction;
        pendingHudAction = null;
        action.run();
    }

    boolean dismissHistory() {
        if (historySheet == null) return false;
        historySheet.requestClose();
        return true;
    }

    private void clearHistory(boolean resumeBoard) {
        if (historySheet == null) return;
        removeView(historySheet);
        historySheet = null;
        obscuredAccessibility.forEach(View::setImportantForAccessibility);
        obscuredAccessibility.clear();
        updateHud();
        coinFlights.setActive(ready && hasWindowFocus());
        if (resumeBoard) {
            grid.onInteractionFocus(hasWindowFocus());
            runPendingHudActionIfReady();
        }
    }

    private static void lifecycle(Animator motion, boolean focused) {
        if (motion == null || !motion.isStarted()) return;
        if (focused) motion.resume();
        else motion.pause();
    }

    private void advance() {
        if (!ready || dismissed || sheetMotion != null || deliveryMotion != null) return;
        if (deliveryPrompt) {
            openTutorialBackpack();
            return;
        }
        if (terminalKind != null) {
            if (fixture == 0 && !read(11)) {
                android.widget.Toast.makeText(getContext(), R.string.journey_save_failed, android.widget.Toast.LENGTH_SHORT).show();
                return;
            }

            if (nextBoard != 0) onContinue.accept(nextBoard);
            else onClose.run();
            return;
        }
        if (collectionLesson) {
            openCollection(false);
            return;
        }
        if (comboLesson || completionLesson) {
            AndroidGameAudio.cue(this, "cta");
            dismissLaterLesson(comboLesson ? 8 : 9);
            return;
        }
        if (!acknowledged) {
            if (!read(2)) return;
            objectiveReceipt = true;
        }
        if (specialBarLesson && !read(3)) return;
        AndroidGameAudio.cue(this, "cta");
        next.setEnabled(false);
        moveLesson(false, () -> {
            if (acknowledged) {
                dismissed = true;
                paintLesson();
                grid.refreshHint();
                if (tutorialStep > 2) updateFocus();
            } else {
                acknowledged = true;
                paintLesson();
                updateFocus();
                moveLesson(true, () -> {
                    next.setEnabled(true);
                    showSpecialBar(true);
                    grid.refreshHint();
                    speakLesson();
                });
            }
        });
    }

    private void openTutorialBackpack() {
        if (!read(4)) return;
        AndroidGameAudio.cue(this, "cta");
        next.setEnabled(false);
        deliveryBag.setClickable(false);
        moveLesson(false, () -> {
            deliveryPrompt = false;
            dismissed = true;
            paintLesson();
            if (!ValueAnimator.areAnimatorsEnabled()) finishTutorialDelivery(true);
        }, () -> playDelivery(true));
    }

    private void startPendingDelivery() {
        if (!header.fillingCarriedMeter() && deliveryMotion == null && meterOpenPending && read(10)) playDelivery(false);
    }

    private void playDelivery(boolean guided) {
        header.setMeter(pendingMeter);
        deliveryBag.setVisibility(INVISIBLE);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            ordinarySound.wildLanding();
            if (haptics) AndroidHaptics.impact(this, AndroidHaptics.Style.MEDIUM, false);
            finishTutorialDelivery(guided);
            return;
        }
        prepareCarrierFrames();
        guidedDelivery = guided;
        // The tutorial takes over the carrier already held above its lesson.
        // Regular meter drops start with the authored bottom-edge arrival.
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        deliveryCarrierRotation = guided ? 0 : (random.nextBoolean() ? 1 : -1) * (4 + random.nextFloat());
        int jump = guided ? ForestDeliveryMotion.CARRIER_JUMP_MS : 0;
        int playFrom = guided ? ForestDeliveryMotion.CARRIER_ENTER_MS : 0;
        ValueAnimator clock = ValueAnimator.ofFloat(playFrom - jump, ForestDeliveryMotion.OPEN_TO_HANDOFF_MS);
        deliveryMotion = clock;
        deliveryTime = playFrom - jump;
        clock.setDuration(jump + ForestDeliveryMotion.OPEN_TO_HANDOFF_MS - playFrom);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(frame -> {
            float previous = deliveryTime;
            deliveryTime = (float) frame.getAnimatedValue();
            int landing = ForestDeliveryMotion.TRAVEL_START_MS + ForestDeliveryMotion.TRAVEL_MS;
            if (previous < landing && deliveryTime >= landing) {
                ordinarySound.wildLanding();
                if (haptics) AndroidHaptics.impact(this, AndroidHaptics.Style.MEDIUM, false);
                grid.startBoardRecoil(MergeSixShake.meterLanding(SystemClock.uptimeMillis()), false);
            }
            invalidate();
        });
        clock.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (deliveryMotion != animation) return;
                deliveryMotion = null;
                finishTutorialDelivery(guided);
            }
        });
        clock.start();
    }

    private void finishTutorialDelivery(boolean guided) {
        deliveryBag.setVisibility(INVISIBLE);
        carrierFrames = null;
        invalidate();
        if (!isAttachedToWindow() || !read(5)) return;
        updateFocus();
        if (guided || terminalKind != null) showCurrentLesson();
        else if (grid.dragging == null && !grid.feedbackOwnsMove) startPendingDelivery();
    }

    private void drawDelivery(Canvas canvas) {
        if (deliveryMotion == null || carrierFrames == null) return;
        float side = grid.side;
        if (side <= 0) return;
        float standardWidth = side * 2.15f * 1.15f;
        float width = guidedDelivery ? Math.min(dp(216), getWidth() / 2f) : standardWidth;
        float height = width * 438 / 379;
        float x = guidedDelivery ? getWidth() * .5f : getWidth() - side * 1.15f;
        float openingY = guidedDelivery ? getHeight() * .7f + height * (.72f - 232.5f / 438)
                : getHeight() - side * 1.35f + dp(32);
        float age = deliveryTime;
        if (guidedDelivery && age < ForestDeliveryMotion.CARRIER_ENTER_MS) {
            float heldY = getHeight() - lesson.getHeight() + dp(64) + height * .72f - width * 106 / 379;
            float time = ForestDeliveryMotion.CARRIER_JUMP_MS + age - ForestDeliveryMotion.CARRIER_ENTER_MS;
            var pose = ForestDeliveryMotion.sampleJump(time);
            float settle = ForestDragMotion.cubicOut((time - 70) / 200);
            float y = ForestDragMotion.mix(heldY, openingY, settle) + height * pose.y();
            drawDeliverySprite(canvas, carrierFrames[0], x, y, width, height, .72f,
                    pose.scaleX(), pose.scaleY(), 0, 1);
            return;
        }
        if (age < 1400) {
            var pose = ForestDeliveryMotion.sampleOpening(age, guidedDelivery, openingY, getHeight(), side);
            drawDeliverySprite(canvas, carrierFrames[ForestDeliveryMotion.backpackFrame(age)],
                    x, pose.y(), width, height, .72f, pose.scaleX(), pose.scaleY(), deliveryCarrierRotation, pose.alpha());
        }

        int revealStart = ForestDeliveryMotion.REVEAL_MS;
        int travelStart = ForestDeliveryMotion.TRAVEL_START_MS;
        if (age < revealStart) return;
        float boardScale = side / ForestBoardGeometry.DIE;
        float widthFactor = width / standardWidth;
        float originX = x - 34 * boardScale * widthFactor;
        float originY = openingY - 96 * boardScale * widthFactor;
        float launchY = originY - 14 * boardScale;
        float targetX = grid.centerX(deliveryColumn);
        float targetY = grid.centerY(deliveryRow);
        float controlX = originX + (targetX - originX) * .48f + Math.copySign(dp(16), targetX - originX);
        float controlY = launchY + (targetY - launchY) * .22f
                - Math.max(dp(54), Math.min(dp(112), Math.abs(targetY - launchY) * .16f + dp(38)));
        float rewardX, rewardY, sx, sy, angle, alpha;
        if (age < travelStart) {
            var pose = ForestDeliveryMotion.sampleReveal(age);
            rewardX = originX;
            rewardY = originY + pose.offsetY() * boardScale;
            sx = pose.scaleX();
            sy = pose.scaleY();
            angle = 0;
            alpha = pose.alpha();
        } else {
            float flight = ForestDeliveryMotion.travelProgress(age);
            float inv = 1 - flight;
            rewardX = inv * inv * originX + 2 * inv * flight * controlX + flight * flight * targetX;
            rewardY = inv * inv * launchY + 2 * inv * flight * controlY + flight * flight * targetY;
            float impact = age - travelStart - ForestDeliveryMotion.TRAVEL_MS;
            if (impact >= 0) {
                sx = sy = ForestDeliveryMotion.impactScale(impact);
            } else {
                float pulse = (float) Math.sin(flight * Math.PI) * .04f;
                float phase = flight * (float) Math.PI * 7.5f;
                float bounce = (float) Math.sin(phase) * (1 - flight * .25f) * .075f;
                float squash = (float) Math.cos(phase) * (1 - flight * .35f) * .03f;
                float pop = 1 - ForestDragMotion.unit(flight / .34f);
                float rebound = (float) Math.sin((1 - pop) * Math.PI * 2.25) * pop * .05f;
                sx = 1 + .10f * pop + rebound + pulse + bounce + squash;
                sy = 1 + .068f * pop - .50f * rebound + pulse - .45f * bounce - .55f * squash;
            }
            angle = Math.copySign(10.31324f, targetX - originX) * (float) Math.sin(Math.PI * flight);
            alpha = 1;
        }
        if (alpha <= 0) return;
        switch (deliveryArtwork) {
            case "fish", "kanta", "laser-gun", "spaceship", "barell", "cubero" -> sx = sy = (sx + sy) / 2;
        }
        int saved = canvas.save();
        canvas.translate(rewardX, rewardY);
        canvas.rotate(angle);
        canvas.scale(sx, sy);
        grid.drawDeliveryReward(canvas, (age - revealStart) / 1000.0, alpha, targetX < originX);
        canvas.restoreToCount(saved);
    }

    private static void drawDeliverySprite(Canvas canvas, android.graphics.drawable.Drawable sprite,
                                           float x, float y, float width, float height, float anchor,
                                           float scaleX, float scaleY, float angle, float alpha) {
        if (alpha <= 0) return;
        int saved = canvas.save();
        canvas.translate(x, y);
        canvas.rotate(angle);
        canvas.scale(scaleX, scaleY);
        sprite.setBounds(Math.round(-width / 2), Math.round(-height * anchor),
                Math.round(width / 2), Math.round(height * (1 - anchor)));
        sprite.setAlpha(Math.round(alpha * 255));
        sprite.draw(canvas);
        canvas.restoreToCount(saved);
    }

    private void applyCarrierFrame(int frame) {
        if (carrierFrames == null || carrierFrame == frame) return;
        carrierFrame = frame;
        deliveryBag.setImageDrawable(carrierFrames[frame]);
    }

    private void prepareCarrierFrames() {
        if (carrierFrames != null || !ValueAnimator.areAnimatorsEnabled()) return;
        carrierFrames = new android.graphics.drawable.Drawable[CARRIER_FRAME_RESOURCES.length];
        for (int index = 0; index < carrierFrames.length; index++) {
            int frame = arcade ? ARCADE_CARRIER_FRAMES[Math.min(index, carrierFrames.length - 1 - index)]
                    : CARRIER_FRAME_RESOURCES[index];
            carrierFrames[index] = getResources().getDrawable(frame, getContext().getTheme());
        }
    }

    private void showDeliveryCarrier() {
        applyCarrierFrame(0);
        deliveryBag.setVisibility(VISIBLE);
        deliveryBag.setClickable(true);
        deliveryBag.setAlpha(1);
        deliveryBag.setTranslationY(0);
        deliveryBag.bringToFront();
        lesson.bringToFront();
    }

    private void showCurrentLesson() {
        if (terminalKind != null && (!resultPresentationReady || grid.directFinalePending())) return;
        if (terminalKind != null && fixture == 0) {
            showJourneyResult();
            return;
        }
        dismissed = false;
        next.setEnabled(false);
        collectionPointerEntering = collectionLesson;
        paintLesson();
        moveLesson(true, () -> {
            collectionPointerEntering = false;
            updateHudPointer();
            next.setEnabled(true);
            grid.refreshHint();
            speakLesson();
        });
    }

    private void dismissLaterLesson(int action) {
        next.setEnabled(false);
        moveLesson(false, () -> {
            if (read(action) && comboOrCompletionPending()) showCurrentLesson();
            else {
                dismissed = true;
                paintLesson();
                startPendingDelivery();
            }
            updateHud();
        });
    }

    private boolean comboOrCompletionPending() { return comboLesson || completionLesson; }

    private void moveLesson(boolean entering, Runnable completed) {
        moveLesson(entering, completed, null);
    }

    private void moveLesson(boolean entering, Runnable completed, Runnable halfway) {
        if (!entering) hudPointer.show(false, false);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            lesson.setTranslationY(0);
            if (entering && tutorialHudEntrancePending) {
                tutorialHudEntrancePending = false;
                hud.paintTutorialEntry(1);
            }
            completed.run();
            return;
        }
        float travel = lesson.getHeight();
        boolean revealsHud = entering && tutorialHudEntrancePending;
        if (revealsHud) tutorialHudEntrancePending = false;
        ValueAnimator track = ValueAnimator.ofFloat(0, 1);
        track.setInterpolator(new LinearInterpolator());
        track.setDuration(entering ? 780 : 280);
        track.addUpdateListener(clock -> {
            float t = (float) clock.getAnimatedValue();
            float offset = travel * (entering ? sheetEntrance(t) : t * t * t);
            lesson.setTranslationY(offset);
            if (revealsHud) hud.paintTutorialEntry(t * .780f);
            if (deliveryPrompt && deliveryMotion == null) {
                if (entering && t >= .8f && deliveryBag.getVisibility() != VISIBLE) showDeliveryCarrier();
                if (entering) {
                    float entry = ForestDragMotion.unit((t - .8f) / .2f);
                    deliveryBag.setTranslationY(offset - dp(22) * (float) Math.sin(Math.PI * entry));
                    deliveryBag.setAlpha(entry);
                }
                if (!entering && halfway != null && offset >= travel / 2) halfway.run();
            }
        });
        sheetMotion = track;
        track.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (sheetMotion != animation) return;
                sheetMotion = null;
                if (!isAttachedToWindow()) return;
                completed.run();
            }
        });
        track.start();
    }

    private static float sheetEntrance(float t) {
        if (t < .66f) return 1 - 1.045f * smooth(t / .66f);
        if (t < .86f) return -.045f + .053f * smooth((t - .66f) / .20f);
        return .008f * (1 - smooth((t - .86f) / .14f));
    }

    private static float smooth(float t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private void showSpecialBar(boolean animated) {
        header.setVisibility(VISIBLE);
        if (!animated || !ValueAnimator.areAnimatorsEnabled()) {
            header.reveal(1);
            return;
        }
        header.reveal(0);
        ValueAnimator track = ValueAnimator.ofFloat(0, 1);
        track.setDuration(380);
        track.setInterpolator(new android.view.animation.OvershootInterpolator(1.7f));
        track.addUpdateListener(clock -> header.reveal((float) clock.getAnimatedValue()));
        headerMotion = track;
        track.start();
    }

    private void updateFocus() {
        if (focusMotion != null) {
            focusMotion.cancel();
            focusMotion = null;
        }
        if (!grid.captureFocus(acknowledged)) return;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            grid.blendFocus(1);
            return;
        }
        focusMotion = ValueAnimator.ofFloat(0, 1);
        focusMotion.setDuration(420);
        focusMotion.setInterpolator(t -> t*t*(3-2*t));
        focusMotion.addUpdateListener(clock -> grid.blendFocus((float)clock.getAnimatedValue()));
        focusMotion.start();
    }

    boolean objectiveAcknowledged() { return ready ? objectiveReceipt : restoreObjective; }
    boolean guideDismissed() { return ready ? dismissed : restoreDismissal; }

    private void onMergeContact() {
        header.setMeter(pendingMeter);
    }

    private void onAcceptedMove() {
        if (fixture != 0) {
            updateFocus();
            startPendingDelivery();
            return;
        }
        Runnable advanceLesson = () -> {
            deliveryPrompt = tutorialActive && tutorialStep == 3 && !specialBarLesson && pendingMeter >= .999999f;
            if (needsEncouragement) read(6);
            updateFocus();
            if (terminalKind != null || collectionLesson || comboOrCompletionPending()
                    || tutorialActive && (tutorialStep == 2 || specialBarLesson || deliveryPrompt)) {
                if (deliveryPrompt) prepareCarrierFrames();
                if (deliveryPrompt && !ValueAnimator.areAnimatorsEnabled()) showDeliveryCarrier();
                showCurrentLesson();
            } else {
                dismissed = true;
                paintLesson();
                startPendingDelivery();
            }
        };
        if (dismissed) advanceLesson.run();
        else {
            next.setEnabled(false);
            moveLesson(false, advanceLesson);
        }
    }

    private void speakLesson() {
        if (!isAttachedToWindow() || dismissed) return;
        if (!tutorialRun) return;
        if (terminalKind != null) return;
        playTutorialVoice(!acknowledged ? "objective" : deliveryPrompt ? "delivery"
                : specialBarLesson ? "special-bar" : collectionLesson ? "collection"
                : comboLesson ? "combo" : completionLesson ? "completion"
                : tutorialStep == 4 ? "special" : tutorialStep == 2 ? "merge" : "stack");
    }

    private void playTutorialVoice(String scene) {
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.tutorialVoice(this, scene);
    }

    void setPrepareResultWorld(Runnable prepare) {
        prepareResultWorld = prepare;
    }

    private void prepareSelectedResultReward() {
        if (resultReward == null || resultRewardPrepared || resultRewardLoad != null) return;
        String path = resultReward.startsWith("./") ? resultReward.substring(2) : resultReward;
        resultRewardLoad = new FutureTask<>(() -> {
            Bitmap selected = decodeBackpackBitmap(path);
            if (selected == null && path.endsWith("@2x.png")) {
                selected = decodeBackpackBitmap(path.replace("@2x.png", ".png"));
            }
            if (Thread.currentThread().isInterrupted()) return null;
            if (selected != null) selected.prepareToDraw();
            Bitmap prepared = selected;
            JourneyMagicCard.Source interim = selected == null ? null : JourneyMagicCard.prepare(getContext());
            if (Thread.currentThread().isInterrupted()) return null;
            artworkDelivery.post(() -> {
                if (resultRewardLoad == null || !isAttachedToWindow()) return;
                resultRewardLoad = null;
                preparedResultReward = prepared;
                preparedInterimReward = interim;
                resultRewardPrepared = true;
                if (awaitingResultReward && hasWindowFocus()) showJourneyResult();
            });
            return null;
        });
        new Thread(resultRewardLoad, "journey-selected-reward-artwork").start();
    }

    private void showJourneyResult() {
        if (resultView != null || !resultPresentationReady || grid.directFinalePending()) return;
        if (resultReward != null && !resultRewardPrepared) {
            awaitingResultReward = true;
            prepareSelectedResultReward();
            return;
        }
        awaitingResultReward = false;
        // The engine has already accepted every final coin arrival. Clear the
        // old board overlay before the full-screen result becomes visible.
        coinFlights.retire();
        dismissed = true;
        paintLesson();

        idlePrompt.clear();
        obscureBoardForSheet();
        boolean clean = "complete".equals(terminalKind);
        boolean worldComplete = !arcade && clean && stageNumber == 10;
        boolean nextArcadeRound = arcade && clean && !tutorialRun;
        String primary = worldComplete ? "Back to World"
                : nextArcadeRound || resultContinue || tutorialRun && clean ? "Continue" : "Play again";
        Runnable primaryAction = worldComplete || tutorialRun && clean ? onClose : nextArcadeRound
                ? () -> onContinue.accept(nextBoard) : resultContinue
                ? () -> onContinue.accept(boardNumber + 1) : onRestart;
        ClearedBoardDeparture.Cell[] departureCells = ClearedBoardDeparture.cells(grid.columns * grid.rows);
        double diceExitDuration = ClearedBoardDeparture.audioDuration(departureCells);
        int failedDepartureMs = (int) Math.ceil(1000 * ClearedBoardDeparture.duration(diceExitDuration));
        resultView = new JourneyResultView(getContext(), clean, arcade, resultArcadeReached, tutorialRun,
                arcade ? stageNumber : boardNumber, boardScore,
                resultScore, resultCombo, resultEfficiency, resultStars, arcade ? resultNewRecord : resultScore > boardBest,
                preparedResultReward, resultRewardName, primary,
                worldComplete ? "Play again" : "Exit", primaryAction,
                worldComplete ? onRestart : onClose, onClose,
                () -> {
                    if (read(11)) return true;
                    android.widget.Toast.makeText(getContext(), R.string.journey_save_failed,
                            android.widget.Toast.LENGTH_SHORT).show();
                    return false;
                }, elapsed -> {
                    float chromeAge = clean ? ClearedBoardDeparture.chromeAge(elapsed, departureCells)
                            : elapsed / 1000f;
                    paintBoardDeparture(departureCells, elapsed / 1000f, chromeAge, nextArcadeRound);
                }, diceExitDuration, failedDepartureMs, coinFlights, () -> resultNewRecord);
        resultView.setInterimArtwork(preparedInterimReward);
        preparedInterimReward = null;
        resultView.setRewardRarity(resultRewardStars == 3);
        resultView.setPrepareWorldReturn(prepareResultWorld);
        addView(resultView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        resultView.start();
    }

    boolean dismissJourneyResult() {
        if (resultView == null) return false;
        resultView.requestExit();
        return true;
    }

    private int tutorialArt() {
        if (terminalKind != null) return 0;
        if (completionLesson) return R.drawable.tutorial_completion_art;
        if (!acknowledged) return R.drawable.tutorial_objective;
        if (specialBarLesson) return R.drawable.tutorial_special_art;
        if (deliveryPrompt) return arcade ? R.drawable.tutorial_box_delivery_art : R.drawable.tutorial_delivery_art;
        return 0;
    }

    private int tutorialArtOverlap(int artworkHeight, float scale, boolean tablet) {
        int artwork = tutorialArt();
        if (artwork == R.drawable.tutorial_box_delivery_art) {
            // The original 741-px image's torso ends at row 625. Its hands rest across the paper.
            return Math.round(artworkHeight * (116f / 741));
        }
        if (artwork == R.drawable.tutorial_completion_art) return dp(21 * scale - (tablet ? 16 : 0));
        if (artwork == R.drawable.tutorial_objective) return dp(37 * scale);
        if (artwork == R.drawable.tutorial_special_art) return dp(29 * scale);
        return dp(21 * scale);
    }

    private void updateHudPointer() {
        hudPointer.show(!dismissed && terminalKind == null
                && (comboLesson || collectionLesson && !collectionPointerEntering), collectionLesson);
    }

    private void paintLesson() {
        grid.updateIdleAdmission();
        updateHudPointer();
        veil.setVisibility(dismissed ? INVISIBLE : VISIBLE);
        lesson.setVisibility(dismissed ? INVISIBLE : VISIBLE);
        int art = tutorialArt();
        if (!dismissed && art != 0) {
            illustration.setImageResource(art);
            illustration.setVisibility(VISIBLE);
            requestLayout();
        } else {
            illustration.setVisibility(INVISIBLE);
        }
        grid.invalidate();
        int titleRes = terminalKind != null ? R.string.tutorial_end_title
                : deliveryPrompt ? R.string.tutorial_delivery_title
                : collectionLesson ? R.string.tutorial_collection_title
                : comboLesson ? R.string.tutorial_combo_title
                : completionLesson ? R.string.tutorial_completion_title
                : tutorialStep == 4 ? R.string.tutorial_try_special_title
                : specialBarLesson ? R.string.special_bar_title
                : tutorialStep == 2 ? R.string.merge_tutorial_title
                : acknowledged ? R.string.stack_tutorial_title : R.string.objective_title;
        if (!tutorialRun && "complete".equals(terminalKind)) titleRes = R.string.journey_clean_board;
        String title = getResources().getString(titleRes);
        SpannableString styled = new SpannableString(title);
        int separator = title.indexOf(' ');
        styled.setSpan(new ForegroundColorSpan(0xffe77449), 0,
                separator < 0 ? title.length() : separator, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        heading.setText(styled);
        next.setText(deliveryPrompt || collectionLesson ? openCollectionLabel()
                : completionLesson ? R.string.tutorial_keep_going
                : terminalKind != null ? R.string.settings_close_sheet
                : R.string.got_it);
        if (terminalKind != null && !tutorialRun) {
            next.setText(nextBoard != 0 ? R.string.journey_next_stage : R.string.journey_back_to_world);
        }
        LayoutParams cta = (LayoutParams) next.getLayoutParams();
        int buttonWidth = dp(deliveryPrompt || collectionLesson ? 244
                : completionLesson || terminalKind != null && !tutorialRun ? 186 : 136);
        if (cta.width != buttonWidth) {
            cta.width = buttonWidth;
            next.setLayoutParams(cta);
        }
        body.setText(terminalKind != null ? R.string.tutorial_end_body
                : deliveryPrompt ? (arcade ? R.string.arcade_delivery_body : R.string.tutorial_delivery_body)
                : collectionLesson ? (arcade ? R.string.arcade_collection_body : R.string.tutorial_collection_body)
                : comboLesson ? R.string.tutorial_combo_body
                : completionLesson ? R.string.tutorial_completion_body
                : tutorialStep == 4 ? R.string.tutorial_try_special_body
                : specialBarLesson ? R.string.special_bar_body
                : tutorialStep == 2 ? R.string.merge_tutorial_body
                : acknowledged ? R.string.stack_tutorial_body : R.string.objective_body);
        if (!tutorialRun && "complete".equals(terminalKind)) {
            body.setText(getResources().getString(R.string.journey_result_score, resultScore));
        }
        updateHud();
    }

    private void openCollection(boolean hudContact) {
        if (hudContact && finishHistoryForHudAction(() -> openCollection(true))) return;
        pendingHudAction = null;
        if (backpackSheet != null || sheetMotion != null || deliveryMotion != null
                || historySheet != null || exitConfirmation != null
                || tutorialActive || terminalKind != null || !ready
                || grid.dragging != null) return;
        if (hudContact && hudWaitsForBoard()) {
            pendingHudAction = () -> openCollection(true);
            return;
        }
        if (grid.feedbackOwnsMove || !readBackpack()) return;
        if (collectionLesson) AndroidGameAudio.cue(this, "cta");
        else if (hudContact) AndroidGameAudio.cue(this, "tab");
        if (hudContact) AndroidHaptics.contact(this);
        AndroidGameAudio.modalEnter(this);
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null && !collectionLesson) audio.collectionVoice(this);
        if (collectionLesson && !dismissed) {
            next.setEnabled(false);
            backpackTutorialDetailVisited = false;
            moveLesson(false, () -> {
                dismissed = true;
                paintLesson();
                mountBackpack(false);
            });
        } else mountBackpack(false);
    }

    /** NativeRoundIndicator's bottom paper, colored ordinal, and side dividers. */
    private static final class ArcadeRoundFooter extends FrameLayout {
        private final TextView label;
        private final Paint divider = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int modeName;
        private final float density;
        private int round = -1;
        private float scale = 1;
        private Bitmap material;

        ArcadeRoundFooter(Context context, int variant) {
            super(context);
            modeName = switch (variant) {
                case 1 -> R.string.arcade_slow;
                case 2 -> R.string.arcade_lucky;
                default -> R.string.arcade_endurance;
            };
            density = getResources().getDisplayMetrics().density;
            setWillNotDraw(false);
            setVisibility(INVISIBLE);
            divider.setColor(0xffede0d5);
            divider.setStrokeWidth(2 * density);
            label = new TextView(context);
            label.setIncludeFontPadding(false);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
            label.setTextColor(0xffcf9373);
            label.setTextSize(17);
            label.setPadding(px(61), 0, px(61), 0);
            addView(label, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, Gravity.CENTER));
        }

        void setPaper(Bitmap paper) {
            material = paper;
            if (material != null) label.setBackground(ReleaseSettingsView.WrinkledPaper.arcadeFooter(material, px(12 * scale)));
        }

        int useTabletScale(boolean tablet) {
            float next = tablet ? 1.4f : 1;
            if (next != scale) {
                scale = next;
                label.setTextSize(17 * scale);
                label.setPadding(px(61 * scale), 0, px(61 * scale), 0);
                if (material != null) setPaper(material);
            }
            return px(32 * scale);
        }

        void synchronize(int value, boolean visible) {
            setVisibility(visible ? VISIBLE : INVISIBLE);
            if (round == value) return;
            round = value;
            String mode = getResources().getString(modeName);
            String ordinal = String.format(java.util.Locale.getDefault(), "%02d", Math.max(1, value));
            SpannableString caption = new SpannableString(mode + " - " + ordinal);
            caption.setSpan(new ForegroundColorSpan(0xffe77449), caption.length() - ordinal.length(),
                    caption.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            label.setText(caption);
        }

        void paintEntry(float seconds) {
            float time = ForestDragMotion.unit((seconds - ForestBoardHud.ENTRY_WAIT) / .8f);
            float progress = time == 0 || time == 1 ? time : 1 + (float)(Math.pow(2, -10 * time)
                    * Math.sin((time - .15f) * Math.PI * 2 / .6f));
            setAlpha(ForestDragMotion.unit(progress));
            setTranslationY(px(72) * (1 - progress));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float inset = px(23), gap = px(24 * scale);
            float left = label.getLeft() - gap, right = label.getRight() + gap;
            if (left <= inset) return;
            float y = getHeight() / 2f - px(2);
            canvas.drawLine(inset, y, left, y, divider);
            canvas.drawLine(right, y, getWidth() - inset, y, divider);
        }

        private int px(float value) { return Math.round(density * value); }
    }

    private int openCollectionLabel() { return arcade ? R.string.arcade_open_box : R.string.tutorial_open_backpack; }

    private boolean backpackDetail;
    private boolean backpackTutorialDetailVisited;
    private ValueAnimator backpackLanding;
    private float backpackShakeX, backpackShakeY;
    private Bitmap backpackPaperTexture;
    private record BackpackItem(String id, String title, String copy, String artwork, boolean unlocked, boolean unread) {}
    private List<BackpackItem> backpackItems = List.of();
    private BackpackItem selectedBackpackItem;
    private final java.util.Map<String, Bitmap> backpackArt = new java.util.HashMap<>();

    private boolean readBackpack() {
        String encoded = project(session, 14);
        if (encoded == null) return false;
        try {
            JSONArray entries = new JSONArray(encoded);
            List<BackpackItem> items = new ArrayList<>();
            for (int i = 0; i < entries.length(); i++) {
                JSONObject entry = entries.getJSONObject(i);
                items.add(new BackpackItem(entry.getString("id"), entry.getString("title"),
                        entry.getString("copy"), entry.getString("artwork"), entry.getBoolean("unlocked"), entry.optBoolean("unread")));
            }
            backpackItems = items;
            return !items.isEmpty();
        } catch (JSONException invalid) {
            return false;
        }
    }

    private Bitmap backpackBitmap(String path) {
        return backpackArt.computeIfAbsent(path, this::decodeBackpackBitmap);
    }

    private Bitmap decodeBackpackBitmap(String path) {
        try (java.io.InputStream input = getResources().getAssets().open(path)) {
            return BitmapFactory.decodeStream(input);
        } catch (java.io.IOException missing) {
            return null;
        }
    }
    private static final int BACKPACK_TINT = 0xffdcb7a3;

    private void mountBackpack(boolean detail) {
        BackpackItem selected = selectedBackpackItem;
        if (detail && selected == null) return;

        cancelBackpackMotion();
        if (detail && backpackSheet != null) {
            backpackCollection = backpackSheet;
            backpackCollection.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            BackpackPlane collectionCard = (BackpackPlane) ((FrameLayout) backpackCollection).getChildAt(0);
            collectionCard.setVisibility(INVISIBLE);
            BackpackAlertView alert = collectionCard.alerts.get(selected.id());
            if (alert != null && alert.isUnread() && readBackpackDie(session, selected.id())) {
                alert.setUnread(false);
                read(0);
            }
        } else {
            hud.setBackpackPresented(true);
            obscureBoardForSheet();
            grid.onInteractionFocus(false);
        }
        backpackDetail = detail;
        FrameLayout overlay = new FrameLayout(getContext());
        overlay.setAccessibilityPaneTitle(detail ? selected.title() : getResources().getString(arcade ? R.string.arcade_box : R.string.backpack));
        if (!detail) {
            overlay.setBackgroundColor(BACKPACK_TINT);
            overlay.getBackground().setAlpha(ValueAnimator.areAnimatorsEnabled() ? 0 : 128);
        }
        overlay.setClipChildren(false);
        overlay.setClipToPadding(false);
        overlay.setSoundEffectsEnabled(false);
        overlay.setOnClickListener(v -> dismissBackpack());
        backpackSheet = overlay;
        addView(overlay, new LayoutParams(-1, -1));
        BackpackPlane card = new BackpackPlane(getContext());
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setClickable(true);
        card.setRotation(-2.2f);
        boolean tablet = grid.columns == 7;
        var detailPaper = CollectionDetailArtwork.Paper.fit(getWidth(), getHeight(),
                getResources().getDisplayMetrics().density);
        int width = detail ? detailPaper.width() : Math.min(getWidth() - dp(tablet ? 80 : 48), dp(tablet ? 480 : 390));
        int columns = tablet ? 3 : 2;
        int rows = (backpackItems.size() + columns - 1) / columns;
        int top = dp(150), gap = dp(16), padding = dp(24), tail = dp(44);
        int widthSide = (width - padding * 2 - gap * (columns - 1)) / columns;
        int availableGridHeight = getHeight() - dp(80) - top - tail;
        int firstRows = Math.min(rows, 3);
        boolean compactGrid = firstRows * widthSide + Math.max(0, firstRows - 1) * gap > availableGridHeight;
        boolean scrollBox = arcade && (rows > 3 || (compactGrid && rows > 2));
        int completeRows = scrollBox ? (compactGrid ? 2 : 3) : rows;
        float visibleRows = completeRows + (scrollBox ? .35f : 0f);
        int visibleGaps = scrollBox ? completeRows : Math.max(0, rows - 1);
        int side = Math.max(1, Math.min(widthSide,
                (int) Math.floor((availableGridHeight - gap * visibleGaps) / Math.max(1, visibleRows))));
        int gridHeight = Math.round(visibleRows * side) + visibleGaps * gap;
        overlay.addView(card, new LayoutParams(width, top + gridHeight + tail, Gravity.CENTER));

        int closeLabel = detail ? R.string.tutorial_close_die_details
                : arcade ? R.string.arcade_close_box : R.string.tutorial_close_backpack;
        JourneyCloseControl close = new JourneyCloseControl(getContext(), closeLabel, this::dismissBackpack);
        card.close = close;
        card.guideClose = detail;
        ImageView closeMark = picture(R.drawable.settings_dismiss, ImageView.ScaleType.FIT_CENTER);
        closeMark.setImageAlpha(204);
        close.artwork.addView(closeMark, new LayoutParams(dp(21), dp(21), Gravity.CENTER));
        close.setRotation(8.585f);
        LayoutParams closePosition = new LayoutParams(dp(52), dp(52), Gravity.TOP | Gravity.RIGHT);
        closePosition.topMargin = -dp(10);
        closePosition.rightMargin = -dp(10);
        if (backpackPaperTexture == null) {
            backpackPaperTexture = BitmapFactory.decodeResource(getResources(), R.drawable.tutorial_paper);
        }
        BackpackModalPaper paper = new BackpackModalPaper(getContext(), backpackPaperTexture, close.artwork, true);
        card.paper = paper;
        close.onPoseChanged(paper::invalidate);
        card.addView(paper, new LayoutParams(-1, -1));

        TextView title = label(detail ? 32 : 28, true);
        title.setTextColor(0xffcf9373);
        TextView copy = label(18, false);
        copy.setTextColor(0xffcf9373);
        if (detail) {
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 32 * detailPaper.density());
            copy.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 18 * detailPaper.unit());
            CollectionModalTypography.setTitle(title, selected.title());
            copy.setText(selected.copy());
            CollectionModalTypography.setSubtitleRhythm(copy);
            int textWidth = Math.round(detailPaper.contentWidth() * .8f);
            int headingHeight = Math.round(38.4f * detailPaper.unit());
            int copyTop = Math.round(40 * detailPaper.unit()) + headingHeight;
            copy.measure(MeasureSpec.makeMeasureSpec(textWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int copyHeight = copy.getMeasuredHeight();
            card.addView(title, detailPosition(textWidth, headingHeight, Math.round(28 * detailPaper.unit())));
            card.addView(copy, detailPosition(textWidth, copyHeight, copyTop));
            Bitmap bitmap = backpackBitmap(selected.artwork());
            var die = new GameplayDetailArtwork(getContext(), selected.id(), bitmap == null ? null
                    : new android.graphics.drawable.BitmapDrawable(getResources(), bitmap));
            var insets = getRootWindowInsets();
            int safeHeight = insets == null ? 0 : insets.getStableInsetTop() + insets.getStableInsetBottom();
            var hero = die.layout(detailPaper, copyTop + copyHeight, getHeight(), safeHeight);
            card.getLayoutParams().height = hero.cardHeight();
            LayoutParams position = detailPosition(detailPaper.contentWidth(), hero.height(), hero.top());
            card.setClipChildren(false);
            die.setSoundEffectsEnabled(false);
            die.setContentDescription(selected.title());
            die.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            die.setOnClickListener(v -> {
                if (backpackSheet == overlay && backpackMotion == null && !closingBackpack)
                    speakBackpackDetail(overlay, selected.id());
            });
            card.addView(die, position);
        } else {
            title.setText(getResources().getString(arcade ? R.string.arcade_box : R.string.backpack));
            copy.setText(getResources().getString(R.string.tutorial_backpack_subtitle));
            card.addView(title, below(dp(25), dp(44)));
            card.addView(copy, below(dp(68), dp(56)));
            int gridWidth = columns * side + (columns - 1) * gap;
            FrameLayout cells = card;
            if (scrollBox) {
                BoxScrollViewport boxViewport = new BoxScrollViewport(getContext());
                android.widget.ScrollView scroll = boxViewport.scroll();
                cells = new FrameLayout(getContext());
                scroll.setOnScrollChangeListener((view, x, y, oldX, oldY) -> card.invalidate());
                scroll.addView(cells, new android.widget.ScrollView.LayoutParams(
                        LayoutParams.MATCH_PARENT, rows * side + (rows - 1) * gap));
                LayoutParams viewport = new LayoutParams(LayoutParams.MATCH_PARENT, gridHeight);
                viewport.topMargin = top;
                card.addView(boxViewport, viewport);
            }
            for (int index = 0; index < backpackItems.size(); index++) {
                BackpackItem item = backpackItems.get(index);
                FrameLayout slot = new FrameLayout(getContext());
                slot.setClipChildren(false);
                String holder = !item.unlocked() ? "dice holder locked" : index % 2 == 0 ? "dice holder" : "dice holder desno";
                slot.addView(backpackImage("assets/backpack/" + holder + "@2x.png"), new LayoutParams(-1, -1));
                IconTapFeedback.Image art = new IconTapFeedback.Image(getContext());
                configureBackpackImage(art, item.unlocked() ? item.artwork() : "assets/backpack/lokot@2x.png");
                int imageSide = Math.round(side * (item.unlocked() ? .74f : .56f));
                LayoutParams artworkPosition = new LayoutParams(imageSide, imageSide, Gravity.CENTER);
                if (arcade && item.unlocked()) BoxPreviewLayout.apply(art, item.id(), side, artworkPosition);
                slot.addView(art, artworkPosition);
                if (!arcade && item.unlocked() && item.unread()) {
                    int column = index % columns;
                    BackpackAlertView alert = new BackpackAlertView(getContext(), R.drawable.backpack_new_die,
                            column != 0, 0, 1);
                    alert.setUnread(true);
                    card.alerts.put(item.id(), alert);
                    slot.addView(alert, alert.cellPosition(side));
                }
                slot.setContentDescription(item.unlocked() ? item.title()
                        : getResources().getString(R.string.gameplay_backpack_locked, item.title()));
                slot.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
                if (item.unlocked()) {
                    slot.setFocusable(true);
                    if (arcade ? item.id().equals(tutorialCollectionDieID) : card.guideDie == null) {
                        card.guideDie = art;
                    }
                    slot.setSoundEffectsEnabled(false);
                    art.contact.bind(slot, true, () -> selectBackpackDie(overlay, card, item));
                }
                LayoutParams cell = new LayoutParams(side, side, Gravity.TOP | Gravity.LEFT);
                cell.leftMargin = (width - gridWidth) / 2 + index % columns * (side + gap);
                cell.topMargin = (scrollBox ? 0 : top) + index / columns * (side + gap);
                cells.addView(slot, cell);
            }
        }
        card.addView(close, closePosition);
        card.guideCloseMark = closeMark;
        card.configureDrag(() -> hasWindowFocus() && backpackSheet == overlay && !card.entering
                        && !closingBackpack && backpackMotion == null,
                this::dismissBackpack, held -> card.idle.setForeground(!held && hasWindowFocus()),
                close);
        if (!detail) card.protectGrid(top, gridHeight);

        if (detail) {
            AndroidGameAudio.modalEnter(overlay);
            speakBackpackDetail(overlay, selected.id());
        }
        playBackpackEntrance(overlay, card, !detail);
    }

    private void selectBackpackDie(FrameLayout overlay, BackpackPlane card, BackpackItem item) {
        if (!hasWindowFocus() || closingBackpack || backpackSheet != overlay || backpackDetail
                || !card.plane.visible() || card.getAlpha() <= .1f || card.getScaleX() <= .1f
                || card.pendingSelection != null) return;
        if (card.entering) {
            card.pendingSelection = item;
            return;
        }
        if (backpackMotion != null) return;
        AndroidGameAudio.cue(this, "tab");
        AndroidHaptics.contact(this);
        selectedBackpackItem = item;
        exchangeBackpackPaper(card, .30f, () -> mountBackpack(true));
    }

    private void speakBackpackDetail(View overlay, String id) {
        AndroidGameAudio.voice(overlay, id.equals("bee") ? "dice-detail" : "dice-detail-" + id);
    }

    private void playBackpackEntrance(FrameLayout overlay, BackpackPlane card, boolean settlesBackdrop) {
        card.setVisibility(VISIBLE);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            card.paint(JourneyPaperMotion.enter(1));
            card.setAlpha(1);
            card.close.setEnabled(true);
            card.setAlertsActive(true);
            card.admitGuide();
            return;
        }

        card.close.setEnabled(false);
        card.entering = true;
        card.setAlpha(0);
        ValueAnimator enter = ValueAnimator.ofFloat(0, JourneyPaperMotion.COMPLETE_MS);
        enter.setDuration(JourneyPaperMotion.COMPLETE_MS);
        enter.setInterpolator(new LinearInterpolator());
        enter.addUpdateListener(frame -> {
            float millis = (float) frame.getAnimatedValue();
            card.paint(JourneyPaperMotion.enter(ForestDragMotion.unit(millis / JourneyPaperMotion.DURATION_MS)));
            card.setAlpha(1);
            if (settlesBackdrop) overlay.getBackground().setAlpha(Math.round(128 * GameplayModalMotion.backdropEnter(millis)));
            JourneyPaperMotion.paintClose(card.close, millis - JourneyPaperMotion.CLOSE_DELAY_MS,
                    getResources().getDisplayMetrics().density);
            card.paper.invalidate();
        });
        backpackMotion = enter;
        enter.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (backpackMotion != animation) return;
                backpackMotion = null;
                card.entering = false;
                BackpackItem pending = card.pendingSelection;
                card.pendingSelection = null;
                card.close.setEnabled(true);
                if (pending != null) {
                    selectBackpackDie(overlay, card, pending);
                    if (backpackMotion != null || backpackSheet != overlay) return;
                }
                card.setAlertsActive(true);
                card.admitGuide();
                card.idle.start(card, JourneyPaperMotion.IDLE_MS, getResources().getDisplayMetrics().density, false, true);
            }
        });
        enter.start();
        if (settlesBackdrop) playBackpackLanding();
    }

    private void exchangeBackpackPaper(BackpackPlane outgoing, float handoff, Runnable incoming) {
        outgoing.idle.stop();
        CollectionPaperDrag.Release drag = outgoing.releaseForClose();
        outgoing.setAlertsActive(false);
        outgoing.retireGuide();
        Runnable exchange = () -> {
            outgoing.setVisibility(INVISIBLE);
            incoming.run();
        };
        if (!ValueAnimator.areAnimatorsEnabled()) {
            exchange.run();
            return;
        }
        outgoing.close.setEnabled(false);
        int duration = Math.round(JourneyPaperMotion.DURATION_MS * handoff);
        ValueAnimator exit = ValueAnimator.ofFloat(0, handoff);
        exit.setDuration(duration);
        exit.setInterpolator(new LinearInterpolator());
        exit.addUpdateListener(frame -> {
            float progress = (float) frame.getAnimatedValue();
            outgoing.paint(JourneyPaperMotion.exit(progress));
            drag.paint(outgoing, progress);
            outgoing.setAlpha(1 - ForestDragMotion.unit((progress - .18f) / (handoff - .18f)));
        });
        backpackMotion = exit;
        exit.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (backpackMotion != animation) return;
                backpackMotion = null;
                exchange.run();
            }
        });
        exit.start();
    }

    private final class BackpackPlane extends CollectionPaperDrag {
        private final JourneyPaperMotion.Idle idle = new JourneyPaperMotion.Idle();
        private final JourneyPaperMotion.Plane plane = new JourneyPaperMotion.Plane();
        private JourneyPaperMotion.Pose paintedPose;
        private boolean entering;
        private BackpackItem pendingSelection;
        private JourneyCloseControl close;
        private BackpackModalPaper paper;
        private final java.util.Map<String, BackpackAlertView> alerts = new java.util.HashMap<>();
        private View guideDie;
        private ImageView guideCloseMark;
        private boolean guideClose;
        private Bitmap guideHand;
        private ValueAnimator guideMotion;
        private float guideMillis = 2800;
        private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF guideBounds = new RectF();
        private final Rect guideTarget = new Rect();

        void setAlertsActive(boolean active) {
            for (BackpackAlertView alert : alerts.values()) alert.setMotionActive(active);
        }

        void admitGuide() {
            if (!collectionLesson) return;
            if (guideClose) backpackTutorialDetailVisited = true;
            if (!backpackTutorialDetailVisited && guideDie == null) return;
            if (guideHand == null) {
                guideHand = BitmapFactory.decodeResource(getResources(), R.drawable.tutorial_drag_hand);
            }
            if (ValueAnimator.areAnimatorsEnabled()) {
                guideMotion = ValueAnimator.ofFloat(0, 2800);
                guideMotion.setDuration(2800);
                guideMotion.setInterpolator(new LinearInterpolator());
                guideMotion.addUpdateListener(frame -> {
                    guideMillis = (float) frame.getAnimatedValue();
                    invalidate();
                });
                guideMotion.start();
                lifecycle(guideMotion, hasWindowFocus());
            }
            invalidate();
        }

        void retireGuide() {
            if (guideMotion != null) {
                guideMotion.cancel();
                guideMotion = null;
            }
            guideHand = null;
            guideMillis = 2800;
            invalidate();
        }

        private void drawGuide(Canvas canvas) {
            if (guideHand == null || !hasWindowFocus()) return;
            boolean closes = backpackTutorialDetailVisited;
            boolean tablet = grid.columns == 7;
            boolean mirror = tablet;
            float x, y;
            if (closes) {
                View artwork = close.artwork;
                x = close.getLeft() + artwork.getLeft() + guideCloseMark.getLeft() + guideCloseMark.getWidth() / 2f;
                y = close.getTop() + artwork.getTop() + guideCloseMark.getTop() + guideCloseMark.getHeight() / 2f;
                x += dp(tablet ? -12 : 4);
                y += dp(tablet ? 20 : 8);
            } else {
                if (!guideDie.getLocalVisibleRect(guideTarget)) return;
                guideTarget.set(0, 0, guideDie.getWidth(), guideDie.getHeight());
                offsetDescendantRectToMyCoords(guideDie, guideTarget);
                mirror = guideTarget.centerX() > getWidth() / 2f;
                x = guideTarget.left + guideTarget.width() * (mirror ? .1f : .9f);
                y = guideTarget.top + guideTarget.height() * .9f;
            }
            float width = Math.min(ForestStageView.this.getWidth() * .34f, dp(190)) * .7f;
            if (closes && !tablet) width *= .7f;
            float height = width * guideHand.getHeight() / guideHand.getWidth();
            float cycle = guideMillis >= 2800 ? 0 : guideMillis % 1400 / 1400;
            float press = Math.min(1, Math.min(cycle / .32f, Math.max(0, (.65f - cycle) / .19f)));
            float squash = Math.max(0, Math.min((cycle - .32f) / .14f, (.65f - cycle) / .19f));
            float scale = 1 - .1f * squash;
            float entry = ForestDragMotion.unit(guideMillis / 490) - 1;
            scale *= 1 + 2.8f * entry * entry * entry + 1.8f * entry * entry;
            guidePaint.setAlpha(Math.round(255 * ForestDragMotion.unit(guideMillis / 80)));
            int saved = canvas.save();
            canvas.translate(x + dp(5) * press * (!closes && mirror ? 1 : -1), y - dp(5) * press);
            if (closes) canvas.rotate(tablet ? -10 : 22.5f);
            canvas.scale(mirror ? -scale : scale, scale);
            float left = -width * 20 / 176;
            float top = -height * 35 / 176;
            guideBounds.set(left, top, left + width, top + height);
            canvas.drawBitmap(guideHand, null, guideBounds, guidePaint);
            canvas.restoreToCount(saved);
        }

        BackpackPlane(Context context) { super(context); }

        void paint(JourneyPaperMotion.Pose pose) {
            paintedPose = pose;
            float density = getResources().getDisplayMetrics().density;
            setScaleX(pose.scale());
            setScaleY(pose.scale());
            setTranslationY(pose.y() * density);
            setRotation(-2.2f + pose.tilt());
            project();
            invalidate();
        }

        private void project() {
            if (paintedPose == null) return;
            float density = getResources().getDisplayMetrics().density;
            plane.pose(paintedPose, getWidth(), getHeight(), density, 920 * density, 1);
        }

        @Override protected void onDetachedFromWindow() {
            pendingSelection = null;
            entering = false;
            idle.stop();
            retireGuide();
            super.onDetachedFromWindow();
        }

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            project();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (!plane.visible()) return;
            int saved = canvas.save();
            canvas.concat(plane.transform());
            super.dispatchDraw(canvas);
            drawGuide(canvas);
            canvas.restoreToCount(saved);
        }
    }

    private static LayoutParams detailPosition(int width, int height, int top) {
        LayoutParams position = new LayoutParams(width, height, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        position.topMargin = top;
        return position;
    }

    private static final class GameplayDetailArtwork extends CollectionDetailArtwork {
        private ValueAnimator clock;
        private BoardWildArtwork artwork;
        private float seconds;

        GameplayDetailArtwork(Context context, String identity, android.graphics.drawable.Drawable fallback) {
            super(context, identity, fallback);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            boolean animated = ValueAnimator.areAnimatorsEnabled();
            if (!animated && !"honey".equals(artworkId())) return;
            artwork = new BoardWildArtwork(getContext().getAssets(), this::invalidate, true);
            artwork.retain(java.util.Set.of(artworkId()));
            if (!animated) {
                seconds = .55f;
                return;
            }
            clock = ValueAnimator.ofFloat(0, 3600);
            clock.setDuration(3_600_000);
            clock.setInterpolator(new LinearInterpolator());
            clock.addUpdateListener(frame -> {
                seconds = (float) frame.getAnimatedValue();
                invalidate();
            });
            clock.start();
            lifecycle(clock, hasWindowFocus());
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            lifecycle(clock, focused);
        }

        @Override protected void onDetachedFromWindow() {
            if (clock != null) clock.cancel();
            clock = null;
            if (artwork != null) artwork.close();
            artwork = null;
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            paintArtwork(canvas, artwork, "bee".equals(artworkId()) ? seconds * .4356 : seconds, artwork != null);
        }
    }

    private void playBackpackLanding() {
        stopBackpackLanding();
        float density = getResources().getDisplayMetrics().density;
        ValueAnimator shake = ValueAnimator.ofFloat(0, 1);
        shake.setInterpolator(new LinearInterpolator());
        shake.setStartDelay(Math.round(GameplayModalMotion.BACKPACK_LANDING_MS));
        shake.setDuration(GameplayModalMotion.SHAKE_MS);
        shake.addUpdateListener(frame -> {
            float phase = (float) frame.getAnimatedValue();
            backpackShakeX = density * GameplayModalMotion.shakeX(phase);
            backpackShakeY = density * GameplayModalMotion.shakeY(phase);
            invalidate();
        });
        shake.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (backpackLanding == animation) backpackLanding = null;
            }
        });
        backpackLanding = shake;
        shake.start();
    }

    private void stopBackpackLanding() {
        ValueAnimator retired = backpackLanding;
        backpackLanding = null;
        if (retired != null) retired.cancel();
        backpackShakeX = backpackShakeY = 0;
        invalidate();
    }

    private ImageView backpackImage(String path) {
        ImageView image = new ImageView(getContext());
        configureBackpackImage(image, path);
        return image;
    }

    private void configureBackpackImage(ImageView image, String path) {
        image.setImageBitmap(backpackBitmap(path));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    boolean dismissBackpack() {
        if (backpackSheet == null) return false;
        FrameLayout overlay = (FrameLayout) backpackSheet;
        BackpackPlane card = (BackpackPlane) overlay.getChildAt(0);
        card.pendingSelection = null;
        if (closingBackpack || backpackMotion != null) return true;
        card.close.accepted();
        AndroidHaptics.contact(this);
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.stopOwner(overlay);
        AndroidGameAudio.modalClose(this);
        card.setAlertsActive(false);
        card.retireGuide();
        cancelBackpackMotion();

        Runnable clear = () -> {
            removeView(backpackSheet);
            closingBackpack = false;
            if (backpackDetail && backpackCollection != null) {
                backpackSheet = backpackCollection;
                backpackCollection = null;
                backpackDetail = false;
                backpackSheet.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                FrameLayout collection = (FrameLayout) backpackSheet;
                playBackpackEntrance(collection, (BackpackPlane) collection.getChildAt(0), false);
                return;
            }
            backpackSheet = null;
            hud.setBackpackPresented(false);
            selectedBackpackItem = null;
            obscuredAccessibility.forEach(View::setImportantForAccessibility);
            obscuredAccessibility.clear();
            updateHud();
            coinFlights.setActive(ready && hasWindowFocus());
            grid.onInteractionFocus(hasWindowFocus());
            if (isAttachedToWindow() && collectionLesson) {
                if (read(7)) showCurrentLesson();
            }
        };
        if (backpackDetail && backpackCollection != null) {
            closingBackpack = true;
            exchangeBackpackPaper(card, .40f, clear);
            return true;
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            clear.run();
            return true;
        }
        closingBackpack = true;
        card.idle.stop();
        CollectionPaperDrag.Release drag = card.releaseForClose();
        boolean detail = backpackDetail;
        ValueAnimator exit = ValueAnimator.ofFloat(0, JourneyPaperMotion.DURATION_MS);
        exit.setDuration(JourneyPaperMotion.DURATION_MS);
        exit.setInterpolator(new LinearInterpolator());
        exit.addUpdateListener(frame -> {
            float elapsed = (float) frame.getAnimatedValue();
            float progress = elapsed / JourneyPaperMotion.DURATION_MS;
            card.paint(JourneyPaperMotion.exit(progress));
            drag.paint(card, progress);
            card.setAlpha(1 - ForestDragMotion.unit((progress - .18f) / .82f));
            if (!detail) {
                overlay.getBackground().setAlpha(Math.round(128 * GameplayModalMotion.backdropExit(elapsed)));
                if (elapsed >= GameplayModalMotion.BACKPACK_HUD_CLOSE_MS) hud.setBackpackPresented(false);
            }
        });
        backpackMotion = exit;
        exit.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (backpackMotion != animation) return;
                backpackMotion = null;
                clear.run();
            }
        });
        exit.start();
        return true;
    }

    private void cancelBackpackMotion() {
        Animator old = backpackMotion;
        backpackMotion = null;
        if (old != null) old.cancel();
        closingBackpack = false;
    }

    private boolean read(int action) {
        String json = session == 0 ? null : project(session,action);
        if (json == null) return false;
        try {
            JSONObject snapshot = new JSONObject(json);
            entrySeconds = snapshot.getDouble("entrySeconds");
            if (action == 0 && !ready && !boardEntrySoundStarted) {
                JSONArray beats = snapshot.optJSONArray("entryHapticBeats");
                if (beats != null) {
                    entryHapticBeats = new double[beats.length()];
                    for (int i = 0; i < beats.length(); i++) entryHapticBeats[i] = beats.getDouble(i);
                }
            }
            grid.bind(snapshot);
            JSONObject cell = snapshot.optJSONObject("deliveryCell");
            if (cell != null) {
                deliveryColumn = cell.getInt("column");
                deliveryRow = cell.getInt("row");
                deliveryArchetype = snapshot.getString("deliveryArchetype");
                deliveryArtwork = snapshot.optString("deliveryVariant", deliveryArchetype);
            }
            JSONObject state = snapshot.getJSONObject("state");
            pendingMeter = (float) state.optDouble("wildMeter");
            carriesArcadeMeter = snapshot.optBoolean("carriesArcadeMeter");
            meterOpenPending = snapshot.optBoolean("meterOpenPending");
            idlePromptEligible = snapshot.getBoolean("idleHintEligible");
            tutorialRun = snapshot.optBoolean("tutorialRun");
            if (arcade) {
                stageNumber = state.optInt("board", 1);
                int previousVisibility = arcadeRound.getVisibility();
                arcadeRound.synchronize(stageNumber, !tutorialRun);
                if (arcadeRound.getVisibility() != previousVisibility) requestLayout();
                grid.setContentDescription(getResources().getString(tutorialRun ? R.string.arcade_tutorial : R.string.arcade_round_number,
                        stageNumber));
            }
            restoredRun = snapshot.optBoolean("restored");
            resultScore = snapshot.optInt("resultScore");
            boardScore = state.optInt("score");
            boardBest = state.optInt("bestScore");
            resultReward = snapshot.optString("resultReward", null);
            resultRewardName = snapshot.optString("resultRewardName", null);
            resultRewardStars = snapshot.optInt("resultRewardStars", resultStars);
            prepareSelectedResultReward();
            resultCombo = snapshot.optInt("resultCombo");
            resultEfficiency = snapshot.optInt("resultEfficiency");
            resultStars = snapshot.optInt("resultStars");
            resultContinue = snapshot.optBoolean("resultContinue");
            resultArcadeReached = snapshot.optBoolean("resultArcadeReached");
            nextBoard = snapshot.optInt("nextBoard");
            JSONObject tutorial = state.optJSONObject("tutorial");
            if (arcade && tutorial != null) {
                String archetype = tutorial.optString("rewardArchetype", "wild");
                tutorialCollectionDieID = tutorial.optString("rewardVariant",
                        "wild-tnt".equals(archetype) ? "tnt" : archetype);
            }
            savedObjective = tutorial != null && tutorial.optBoolean("objectiveAcknowledged");
            tutorialActive = tutorial != null && tutorial.optBoolean("active");
            needsEncouragement = !tutorialActive && tutorial != null && tutorial.optBoolean("guideCompleted")
                    && !tutorial.optBoolean("encouragementAcknowledged");
            collectionLesson = !tutorialActive && tutorial != null && !tutorial.optBoolean("collectionLessonAcknowledged", true);
            comboLesson = !tutorialActive && !collectionLesson && tutorial != null
                    && tutorial.optBoolean("comboHUDRevealed") && !tutorial.optBoolean("comboLessonAcknowledged");
            completionLesson = !tutorialActive && !collectionLesson && !comboLesson && tutorial != null
                    && tutorial.optBoolean("comboLessonAcknowledged") && !tutorial.optBoolean("completionLessonAcknowledged", true);
            JSONObject terminal = state.optJSONObject("terminal");
            terminalKind = terminal == null ? null : terminal.optString("kind");
            resultNewRecord = snapshot.optBoolean("resultNewRecord");
            resultPresentationReady = snapshot.optBoolean("resultPresentationReady", true);
            bindCoins(snapshot.optJSONArray("coins"));
            hud.setValues(state.optInt("score"), state.optInt("combo"));
            comboExpirationDeadline = snapshot.optDouble("comboExpirationDeadline");
            reconcileComboExpiry();
            hud.setBackpackUnread(snapshot.optBoolean("backpackUnread"));
            idlePrompt.reconcile();
            if (previewCaption != null) {
                if ("complete".equals(terminalKind)) {
                    previewCaption.setText(R.string.dev_board_cleared);
                }
            }
            return true;
        } catch (JSONException invalid) {
            throw new IllegalStateException("Invalid first-play board projection", invalid);
        }
    }

    private void bindCoins(JSONArray coins) throws JSONException {
        List<BoardHudCoinFlight.Receipt> receipts = new ArrayList<>();
        if (coins != null) {
            for (int index = 0; index < coins.length(); index++) {
                JSONObject coin = coins.getJSONObject(index);
                JSONObject origin = coin.getJSONObject("origin");
                PointF center = new PointF(
                        grid.getX() + grid.centerX(origin.getInt("column")) + grid.shakeX,
                        grid.getY() + grid.centerY(origin.getInt("row")) + grid.shakeY);
                receipts.add(new BoardHudCoinFlight.Receipt(coin.getString("id"), coin.getInt("ordinal"), center,
                        coin.optBoolean("gentleLaunch")));
            }
        }
        coinFlights.synchronize(receipts, hud.trophyCenter());
    }

    private void onCoinArrivals(List<BoardHudCoinFlight.Arrival> receipts) {
        if (session == 0 || !ready || !hasWindowFocus()) return;
        boolean credited = false;
        for (var arrival : receipts) {
            int score = coinArrived(session, arrival.id());
            if (score < 0) continue;
            hud.creditCoin(score);
            ordinarySound.hudCoinArrival(arrival.sizeFraction());
            credited = true;
        }
        if (!credited) return;
        if (terminalKind != null && !grid.feedbackOwnsMove && read(0) && resultPresentationReady
                && resultView == null && sheetMotion == null && deliveryMotion == null) {
            showCurrentLesson();
        }
    }

    void prepareForRemoval() {
        pendingHudAction = null;
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.stopOwner(this);
        coinFlights.retire();
        awaitingResultReward = false;
        FutureTask<Void> abandonedReward = resultRewardLoad;
        resultRewardLoad = null;
        if (abandonedReward != null) abandonedReward.cancel(true);
        preparedResultReward = null;
        preparedInterimReward = null;
        ordinarySound.stop();
        ready = false;
        hud.setBackpackAlertActive(false);
        reconcileComboExpiry();
        if (resultView != null) resultView.dispose();
        idlePrompt.clear();
        stopBackpackLanding();
        clearHistory(false);
        clearExitConfirmation(false);
        awaitingPaint = false;
        if (session != 0) gesture(session, 7, 0, 0, 0, 0);
        grid.cancelGesture();
        grid.stopBoardRecoil();
        grid.removeCallbacks(grid.postcheckWake);
        grid.removeCallbacks(admitObjective);
    }

    void saveSuspendedBoard() {
        if (session != 0) gesture(session, 8, 0, 0, 0, 0);
    }

    @Override protected void onDetachedFromWindow() {
        AndroidGameAudio stageAudio = AndroidGameAudio.from(this);
        if (stageAudio != null) stageAudio.releaseBeeAudio(this);
        onSceneReady = null;
        onCoveredBoardPaint = null;
        FutureTask<Void> abandoned = artworkLoad;
        artworkLoad = null;
        if (abandoned != null) abandoned.cancel(true);
        artworkDelivery.removeCallbacksAndMessages(null);
        prepareForRemoval();

        cancelBackpackMotion();
        ValueAnimator retiredDelivery = deliveryMotion;
        deliveryMotion = null;
        if (retiredDelivery != null) retiredDelivery.cancel();
        carrierFrames = null;
        grid.disposeVisuals();
        Animator cancelledSheet = sheetMotion;
        sheetMotion = null;
        if (cancelledSheet != null) cancelledSheet.cancel();
        if (headerMotion != null) {
            headerMotion.cancel();
            headerMotion = null;
        }
        if (focusMotion != null) {
            focusMotion.cancel();
            focusMotion.removeAllUpdateListeners();
            focusMotion = null;
        }
        if (session != 0) { release(session); session = 0; }
        super.onDetachedFromWindow();
    }

    private ImageView picture(int resource, ImageView.ScaleType scale) {
        ImageView image = new ImageView(getContext());
        image.setImageResource(resource);
        image.setScaleType(scale);
        return image;
    }

    private TextView label(int size, boolean bold) {
        TextView view = new TextView(getContext());
        view.setTextColor(0xffcf9373);
        view.setGravity(Gravity.CENTER);
        view.setIncludeFontPadding(false);
        view.setTypeface(getResources().getFont(bold ? R.font.baloo_extra_bold : R.font.baloo_medium));
        view.setTextSize(size);
        return view;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        int intake = canvas.save();
        grid.translateFinaleImpact(canvas);
        super.dispatchDraw(canvas);
        grid.drawStarHalos(canvas);
        drawDelivery(canvas);
        int saved = canvas.save();
        if (grid.shakeOverlay) canvas.translate(grid.shakeX, grid.shakeY);
        if (!grid.tntBonusFinaleLayer()) grid.drawFinale(canvas);
        canvas.restoreToCount(saved);
        canvas.restoreToCount(intake);
    }

    @Override protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        if (child == coinFlights && grid.tntBonusFinaleLayer()) {
            int saved = canvas.save();
            if (grid.shakeOverlay) canvas.translate(grid.shakeX, grid.shakeY);
            grid.drawFinale(canvas);
            canvas.restoreToCount(saved);
            grid.drawTntBonusImpacts(canvas);
        }
        boolean boardSurface = child == grid || (scenery != null && child == scenery);
        float x = backpackShakeX + (boardSurface ? grid.shakeX * (child == grid ? 1 : .8f) : 0);
        float y = backpackShakeY + (child == grid ? grid.shakeY : boardSurface ? grid.shakeDecorY : 0);
        if ((x == 0 && y == 0) || child == backpackSheet || child == backpackCollection) {
            return super.drawChild(canvas, child, drawingTime);
        }
        int saved = canvas.save();
        canvas.translate(x, y);
        boolean pending = super.drawChild(canvas, child, drawingTime);
        canvas.restoreToCount(saved);
        return pending;
    }

    private record Face(String id, int col, int row, int value, boolean locked, boolean focused,
                        String archetype, String variant, int stackDepth, int grain, float stackAngle, float opacity) {
        boolean special() { return !archetype.isEmpty(); }
        boolean plainStar() { return archetype.equals("wild") && variant.isEmpty(); }
        boolean bee() { return variant.equals("bee"); }
        String artwork() { return variant.isEmpty() ? archetype : variant; }
    }

    private final class DiceGrid extends View {
        private Bitmap holder, wood, ghost;
        private final BoardWildArtwork wildArtwork;
        private final BoardDragTrail trail = new BoardDragTrail();
        private final java.util.Set<String> liveArtwork = new java.util.HashSet<>();
        private final java.util.Random idleRandom = new java.util.Random();
        private final Runnable idleWake = this::startOrdinaryIdle;
        private boolean wildContact, wildFrameActive;
        private BoardWildFinale stagedDirectFinale, activeDirectFinale;
        private int lastRoboExitFrame;
        private ValueAnimator directFinaleClock;
        private boolean directFinaleReady, directFinaleContact, directFinaleFocused = true;
        private float directFinaleSeconds;
        private final java.util.Map<String, ForestDragMotion.MagnetPull> magnetPulls = new java.util.HashMap<>();
        private final List<Face> blastTargets = new ArrayList<>();
        private final List<Float> tntImpactTimes = new ArrayList<>();
        private BoardLaserRelay.Art capturedLaserArt;
        private BoardLaserRelay laserRelay;
        private boolean tntReservationPending;
        private int nextTntMeter;
        private long tntTailFrame;
        private final Runnable finishTntFrames = this::finishTntFrames;
        private float paintedContactTime = ForestDragMotion.CONTACT;
        private ForestDragMotion.StackImpact stackImpact;
        private final java.util.Map<String, ForestDragMotion.StackNeighbor> stackNeighbors = new java.util.HashMap<>();
        private float stackAngle, stackAngleDuration;
        private final java.util.Map<String, ForestDragMotion.Blast> blast = new java.util.HashMap<>();
        private String idleTile;
        private ForestDragMotion.IdleBounce idleBounce;
        private long idleStarted, lastWildFrame;
        private double wildSeconds, movingWildSeconds;
        private final Map<String, Double> coconutIdleStarts = new java.util.HashMap<>();
        private final Map<String, BoardHoneyIdleMotion> honeyIdles = new java.util.HashMap<>();
        private final Map<String, BoardMagnetShimmerMotion> magnetShimmers = new java.util.HashMap<>();
        private final Map<String, BoardStarHalo> starHalos = new java.util.LinkedHashMap<>();
        private final java.util.Random starHaloRandom = new java.util.Random();
        private final Paint starHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private long starHaloSerial;
        private final float[] bloobReactionOffset = new float[2];
        private float honeyVelocityX, honeyVelocityY;
        private final android.graphics.Rect woodSource = new android.graphics.Rect();
        private final RectF woodTarget = new RectF();
        private final float[] poses;
        private final float[] focusedAlpha;
        private final float[] startAlpha;
        private final float[] targetAlpha;
        private boolean focusCaptured;
        private Face dragging, returning, contactReceiver;
        private final List<Face> legalTargets = new ArrayList<>();
        private final Paint targetOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF targetBounds = new RectF();
        private Face hoverTarget;
        private Face paintedTarget;
        private ValueAnimator hoverMotion;
        private long hoverSample = -1;
        private long hoverChangedAt;
        private float hoverStartAlpha;
        private float hoverAlpha, pullX, pullY, pullScale = 1;
        private float pullDestinationX, pullDestinationY;
        private boolean dragMoved;
        private float donorScaleX = 1, donorScaleY = 1, donorRotation;
        private long sampleTime;
        private float filteredVelocityX;
        private float effectTime;
        private ForestDragMotion.SixMultiplier sixMultiplier;
        private String sixCaption;
        private final Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean mergeSix, contactPainted, contactProjected, feedbackOwnsMove;
        private Face consumedPullDonor;
        private final List<BoardTntBonusImpact> tntBonusImpacts = new ArrayList<>(4);
        private final List<WildBurst> wildBursts = new ArrayList<>(2);
        private int wildShardPattern;
        private long wildSmokeAt;
        private double lastTntBonusSmoke = Double.NEGATIVE_INFINITY;
        private int tntBonusShardPattern;
        private float tntFinaleStart;
        private final ArrayDeque<Long> postcheckDeadlines = new ArrayDeque<>();
        private final Runnable postcheckWake = this::runPostchecks;
        private final java.util.Set<String> arrivals = new java.util.LinkedHashSet<>();
        private final java.util.Map<String, Refill> ordinaryRefills = new java.util.LinkedHashMap<>();
        private final java.util.Map<String, WildArrival> wildRefills = new java.util.LinkedHashMap<>();
        private final boolean[] lockedBeforeRefill;
        private String contactWildVariant, contactWildArchetype;
        private String magnetDonorId;
        private boolean contactWildFinal, shakeOverlay, magnetContactShaken;
        private int contactDepth;
        private Face ordinarySixTarget;
        private boolean ordinarySixFinal, retainOrdinarySixAtContact;
        private ValueAnimator boardRecoil;
        private float shakeX, shakeY, shakeDecorY;
        private long refillPausedAt;
        private final Runnable settlePaintedRefills = () -> {
            if (ready && isAttachedToWindow() && hasWindowFocus() && ordinaryRefillsPainted()) settleContact(true);
        };
        private record WildArrival(ForestWildRefill motion, Face previous) {}
        private record Refill(ForestWildRefill motion, boolean wasLocked, int direction) {}
        private record WildBurst(BoardTntBonusImpact particles, int shardColor,
                                   ForestDragMotion.SixMultiplier multiplier, long startedAt) {}
        private Bitmap coachHand;
        private final boolean[] occupied;
        private ValueAnimator hint;
        private float hintProgress;
        private boolean hintVisible;
        private List<ForestDragMotion.Puff> smoke = List.of();
        private List<ForestDragMotion.Shard> shards = List.of();
        private final android.graphics.Path shardPath = new android.graphics.Path();
        private ValueAnimator pickup;
        private final Paint effects = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF effectBounds = new RectF();
        private int pointer = -1;
        private float boardX, boardY, stride, side, dragX, dragY, offsetX, offsetY;
        private float dragStartX, dragStartY;
        private int impactColumn = -1, impactRow = -1;
        private ValueAnimator feedback;
        private final List<Face> cells = new ArrayList<>();
        private final List<Integer> facePaintOrder = new ArrayList<>();
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF rect = new RectF();
        private final int columns;
        private final int rows;
        private boolean bound;

        DiceGrid(Context context, int columns, int rows) {
            super(context);
            this.columns = columns;
            this.rows = rows;
            int count = columns * rows;
            occupied = new boolean[count];
            lockedBeforeRefill = new boolean[count];
            targetOutline.setStyle(Paint.Style.STROKE);
            targetOutline.setColor(0x2b8a6e57);
            badge.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
            badge.setTextAlign(Paint.Align.CENTER);
            poses = new float[count * 5];
            focusedAlpha = new float[count];
            startAlpha = new float[count];
            targetAlpha = new float[count];
            wildArtwork = new BoardWildArtwork(getResources().getAssets(), () -> {
                deliverSceneReady();
                invalidate();
            });
        }

        void setEntryArtwork(Bitmap holder, Bitmap wood, Bitmap ghost, Bitmap coachHand) {
            this.holder = holder;
            this.wood = wood;
            this.ghost = ghost;
            this.coachHand = coachHand;
        }

        boolean hasEntryArtwork() {
            return holder != null && wood != null && ghost != null && coachHand != null;
        }

        boolean initialWildFacesPrepared() {
            return wildArtwork.initialFacesPrepared(liveArtwork);
        }

        void bind(JSONObject snapshot) throws JSONException {
            JSONArray tiles = snapshot.getJSONObject("state").getJSONArray("tiles");
            JSONObject tutorial = snapshot.getJSONObject("state").optJSONObject("tutorial");
            boolean suppressStarHalos = arcade || tutorial != null && (tutorial.optBoolean("active")
                    || tutorial.optBoolean("guideCompleted") && !tutorial.optBoolean("done"));
            JSONArray pair = tutorial == null ? null : tutorial.optJSONArray("guidedPair");
            tutorialStep = tutorial == null ? 3 : tutorial.optInt("step", 1);
            specialBarLesson = tutorial != null && tutorial.optInt("specialBarSuccessfulActions") >= 2
                    && !tutorial.optBoolean("specialBarAcknowledged");
            // Swift can reorder slots when it retires the donor and appends
            // the new stack or refill. Carry each active focus pose by tile ID.
            java.util.Map<String, FocusPose> focusByTile = new java.util.HashMap<>();
            if (focusCaptured) {
                for (int index = 0; index < cells.size(); index++) {
                    focusByTile.put(cells.get(index).id(), new FocusPose(
                            focusedAlpha[index], startAlpha[index], targetAlpha[index]));
                }
            }
            arrivals.clear();
            JSONArray pendingArrivals = snapshot.getJSONArray("ordinaryArrivals");
            for (int index = 0; index < pendingArrivals.length(); index++) {
                arrivals.add(pendingArrivals.getString(index));
            }
            cells.clear();
            liveArtwork.clear();
            for (int i=0;i<tiles.length();i++) {
                JSONObject tile = tiles.getJSONObject(i);
                JSONObject cell = tile.getJSONObject("cell");
                String id = tile.getString("id");
                String archetype = tile.optBoolean("sourceWildStateCleared") || tile.isNull("archetype")
                        ? "" : tile.optString("archetype");
                String variant = archetype.isEmpty() ? "" : tile.optString("variant");
                if (!archetype.isEmpty()) liveArtwork.add(variant.isEmpty() ? archetype : variant);
                if (!tile.optBoolean("visible", true)) continue;
                long hash = 0xcbf29ce484222325L;
                long stackHash = 5381;
                for (byte character : id.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
                    hash = (hash ^ Byte.toUnsignedInt(character)) * 1099511628211L;
                    stackHash = stackHash * 33 + Byte.toUnsignedInt(character);
                }
                int grain = (int) Long.remainderUnsigned(hash ^ (hash >>> 32), 6);
                float stackAngle = ((stackHash & 1) == 0 ? 1.2f : 1.5f)
                        * ((stackHash & 2) == 0 ? 1 : -1);
                cells.add(new Face(id, cell.getInt("column"), cell.getInt("row"), tile.getInt("value"),
                        tile.getBoolean("locked"), pair != null
                                && (id.equals(pair.optString(0)) || id.equals(pair.optString(1))
                                        || id.equals(snapshot.optString("specialGuideTarget"))),
                        archetype, variant, tile.optInt("stackDepth", 1), grain, stackAngle,
                        (float) tile.optDouble("alpha", 1)));
            }
            // The bouncing Ball crosses cell boundaries. Paint it after
            // settled neighbors, while held dice and contact retain their layers.
            facePaintOrder.clear();
            for (int i = 0; i < cells.size(); i++) {
                if (!"beach-ball".equals(cells.get(i).variant())) facePaintOrder.add(i);
            }
            for (int i = 0; i < cells.size(); i++) {
                if ("beach-ball".equals(cells.get(i).variant())) facePaintOrder.add(i);
            }
            coconutIdleStarts.keySet().removeIf(id -> cells.stream().noneMatch(face -> id.equals(face.id())
                    && "coconut".equals(face.variant())));
            honeyIdles.keySet().removeIf(id -> cells.stream().noneMatch(face -> id.equals(face.id())
                    && "honey".equals(face.variant())));
            magnetShimmers.keySet().removeIf(id -> cells.stream().noneMatch(face -> id.equals(face.id())
                    && "wild-magnet".equals(face.artwork())));
            starHalos.keySet().removeIf(id -> suppressStarHalos
                    || cells.stream().noneMatch(face -> id.equals(face.id()) && face.plainStar()));
            for (Face face : cells) {
                if ("honey".equals(face.variant())) honeyIdles.computeIfAbsent(face.id(),
                        id -> new BoardHoneyIdleMotion(id.hashCode()));
                if ("wild-magnet".equals(face.artwork())) magnetShimmers.computeIfAbsent(face.id(),
                        id -> new BoardMagnetShimmerMotion(id.hashCode()));
                if (!suppressStarHalos && face.plainStar()) {
                    starHalos.computeIfAbsent(face.id(), id -> new BoardStarHalo(starHaloRandom, ready));
                }
            }
            ordinaryRefills.entrySet().removeIf(entry -> {
                if (cells.stream().anyMatch(face -> face.id().equals(entry.getKey()))) return false;
                entry.getValue().motion().finishEarly();
                return true;
            });
            wildRefills.entrySet().removeIf(entry -> {
                if (cells.stream().anyMatch(face -> face.id().equals(entry.getKey()))) return false;
                entry.getValue().motion().finishEarly();
                return true;
            });
            if (snapshot.optJSONObject("deliveryCell") != null) {
                liveArtwork.add(snapshot.optString("deliveryVariant", snapshot.optString("deliveryArchetype")));
            }
            wildArtwork.retain(liveArtwork);
            java.util.Set<String> fizzTiles = new java.util.HashSet<>();
            for (Face tile : cells) {
                if (BoardJuiceIdleFizz.supports(tile.artwork())) fizzTiles.add(tile.id());
            }
            wildArtwork.retainBoardFizz(fizzTiles);
            if (liveArtwork.contains("bee")) {
                AndroidGameAudio audio = AndroidGameAudio.from(ForestStageView.this);
                if (audio != null) audio.selectBeeAudio(ForestStageView.this);
            }
            if (focusCaptured) {
                for (int index = 0; index < cells.size(); index++) {
                    Face face = cells.get(index);
                    float opacity = focusOpacity(face, acknowledged);
                    FocusPose pose = focusByTile.getOrDefault(face.id(), new FocusPose(opacity, opacity, opacity));
                    focusedAlpha[index] = pose.current();
                    startAlpha[index] = pose.start();
                    targetAlpha[index] = pose.target();
                }
            }
            bound = true;
            invalidate();
        }

        private record FocusPose(float current, float start, float target) {}

        private float focusOpacity(Face face, boolean guided) {
            if (specialBarLesson) return .2f;
            if (tutorialStep > 2) return face.locked() ? .25f : 1f;
            return guided && !face.locked() && face.focused() ? 1f : .2f;
        }

        boolean captureFocus(boolean guided) {
            if (!tutorialRun) return false;
            boolean changed = false;
            for (int i = 0; i < cells.size(); i++) {
                Face cell = cells.get(i);
                startAlpha[i] = focusCaptured ? focusedAlpha[i] : poses[(cell.row() * columns + cell.col()) * 5 + 4];
                focusedAlpha[i] = startAlpha[i];
                targetAlpha[i] = focusOpacity(cell, guided);
                changed |= startAlpha[i] != targetAlpha[i];
            }
            focusCaptured = true;
            return changed;
        }

        void blendFocus(float fraction) {
            for (int i = 0; i < cells.size(); i++) {
                focusedAlpha[i] = startAlpha[i] + (targetAlpha[i] - startAlpha[i]) * fraction;
            }
            invalidate();
        }

        void sample(double seconds) {
            if (session != 0 && sampleEntry(session,seconds,poses)) invalidate();
        }

        void place(ForestBoardGeometry geometry, float density) {
            boardX = geometry.left() * density;
            boardY = geometry.top() * density;
            stride = geometry.scale() * ForestBoardGeometry.STRIDE * density;
            side = geometry.scale() * ForestBoardGeometry.DIE * density;
            rect.set(-side / 2, -side / 2, side / 2, side / 2);
        }

        private float centerX(int column) { return boardX + column * stride + side / 2; }
        private float centerY(int row) { return boardY + row * stride + side / 2; }

        private int hit(float position, float origin, int limit) {
            if (stride <= 0) return -1;
            int index = Math.round((position - origin - side / 2) / stride);
            return index >= 0 && index < limit
                    && Math.abs(position - origin - side / 2 - index * stride) <= stride / 2 ? index : -1;
        }

        private Face pickDropTarget(boolean release, float fingerX, float fingerY) {
            Face overlap = null;
            Face near = null;
            float bestArea = 0;
            float bestDistance = Float.POSITIVE_INFINITY;
            // Keep collision bounds at the original position while the artwork
            // leans toward the held die.
            float rotation = (float) Math.toRadians(donorRotation);
            float cos = Math.abs((float) Math.cos(rotation));
            float sin = Math.abs((float) Math.sin(rotation));
            float halfWidth = side / 2 * donorScaleX * (cos + sin);
            float halfHeight = side / 2 * donorScaleY * (cos + sin);
            for (Face target : legalTargets) {
                float x = centerX(target.col());
                float y = centerY(target.row());
                float half = side / 2;
                float width = Math.min(dragX + halfWidth, x + half) - Math.max(dragX - halfWidth, x - half);
                float height = Math.min(dragY + halfHeight, y + half) - Math.max(dragY - halfHeight, y - half);
                float area = Math.max(0, width) * Math.max(0, height);
                if (area > bestArea) {
                    overlap = target;
                    bestArea = area;
                }
                if (!release) continue;
                float dx = fingerX - x;
                float dy = fingerY - y;
                float distance = (float) Math.hypot(dx, dy);
                if (Math.abs(dx) <= side * .76f && Math.abs(dy) <= side * .76f
                        && distance <= side * .68f && distance < bestDistance) {
                    near = target;
                    bestDistance = distance;
                }
            }
            return bestArea >= side * side * .05f ? overlap : near;
        }

        private void updateHover(long sample) {
            if (hoverSample < 0 || sample - hoverSample >= 24) {
                hoverSample = sample;
                Face next = pickDropTarget(false, 0, 0);
                if (next != hoverTarget) {
                    hoverTarget = next;
                    if (next != null && paintedTarget != next) {
                        resetHoverPresentation();
                        paintedTarget = next;
                    }
                    hoverStartAlpha = hoverAlpha;
                    hoverChangedAt = android.os.SystemClock.uptimeMillis();
                    animateHover(next != null);
                }
            }
            if (hoverTarget == null || !dragMoved || hoverTarget.special()
                    || !ValueAnimator.areAnimatorsEnabled()) return;
            float dx = dragX - centerX(hoverTarget.col());
            float dy = dragY - centerY(hoverTarget.row());
            float distance = (float) Math.hypot(dx, dy);
            float fraction = distance == 0 ? 0 : Math.min(1, side * (14f / 128) / distance);
            float nextX = dx * fraction, nextY = dy * fraction;
            if (Math.hypot(nextX - pullDestinationX, nextY - pullDestinationY) > side * (.4f / 128)) {
                pullDestinationX = nextX;
                pullDestinationY = nextY;
                animateHover(true);
            }
        }

        private void animateHover(boolean visible) {
            ValueAnimator previous = hoverMotion;
            hoverMotion = null;
            if (previous != null) previous.cancel();
            if (!ValueAnimator.areAnimatorsEnabled()) {
                hoverAlpha = visible ? 1 : 0;
                if (!visible) resetHoverPresentation();
                return;
            }
            float fromX = pullX, fromY = pullY, fromScale = pullScale;
            float toX = visible ? pullDestinationX : 0;
            float toY = visible ? pullDestinationY : 0;
            float toScale = visible && dragMoved && hoverTarget != null && !hoverTarget.special() ? 1.04f : 1;
            ValueAnimator clock = ValueAnimator.ofFloat(0, visible ? 120 : 180);
            clock.setDuration(visible ? 120 : 180);
            clock.setInterpolator(new LinearInterpolator());
            clock.addUpdateListener(animation -> {
                float ms = (float) animation.getAnimatedValue();
                float alphaTime = Math.min(1, (android.os.SystemClock.uptimeMillis() - hoverChangedAt)
                        / (visible ? 100f : 180f));
                float motionTime = Math.min(1, ms / (visible ? 85 : 140));
                float ease = visible ? 1 - (1 - motionTime) * (1 - motionTime)
                        : (1 - (float) Math.cos(Math.PI * motionTime)) / 2;
                hoverAlpha = ForestDragMotion.mix(hoverStartAlpha, visible ? 1 : 0,
                        visible ? alphaTime * alphaTime : (1 - (float) Math.cos(Math.PI * alphaTime)) / 2);
                pullX = ForestDragMotion.mix(fromX, toX, ease);
                pullY = ForestDragMotion.mix(fromY, toY, ease);
                pullScale = ForestDragMotion.mix(fromScale, toScale, visible
                        ? ForestDragMotion.backOut(ms / 120, 2) : ease);
                invalidate();
            });
            clock.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (hoverMotion != animation) return;
                    hoverMotion = null;
                    if (!visible) resetHoverPresentation();
                }
            });
            hoverMotion = clock;
            clock.start();
        }

        private void resetHoverPresentation() {
            ValueAnimator retired = hoverMotion;
            hoverMotion = null;
            if (retired != null) retired.cancel();
            paintedTarget = null;
            hoverAlpha = pullX = pullY = pullDestinationX = pullDestinationY = 0;
            pullScale = 1;
        }

        private void clearDropTargets(boolean animate) {
            legalTargets.clear();
            hoverTarget = null;
            hoverSample = -1;
            dragMoved = false;
            if (animate && paintedTarget != null) {
                hoverStartAlpha = hoverAlpha;
                hoverChangedAt = SystemClock.uptimeMillis();
                animateHover(false);
            } else {
                resetHoverPresentation();
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(android.view.MotionEvent event) {
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                if (!ready || !acknowledged || sheetMotion != null || feedbackOwnsMove || specialBarLesson
                        || deliveryPrompt || deliveryMotion != null && guidedDelivery || backpackSheet != null
                        || collectionLesson || comboLesson || completionLesson || terminalKind != null) return false;
                // The Swift reservation owns the incoming die. Other cells
                // remain playable through ordinary Backpack and Box delivery.
                float fingerX = event.getX() - shakeX;
                float fingerY = event.getY() - shakeY;
                int column = hit(fingerX, boardX, columns);
                int row = hit(fingerY, boardY, rows);
                for (Face tile : cells) {
                    if (tile.col() != column || tile.row() != row || tile.locked()) continue;
                    if (!arrivalUsable(tile)) return false;
                    int finger = event.getPointerId(0);
                    if (!gesture(session, 0, column, row, finger, 0)) return false;
                    pendingHudAction = null;
                    // The last stack can be picked up while its contact animation is still running.
                    // Retire that stack's smoke before the receiver leaves its painted cell.
                    if (contactProjected && !mergeSix && !wildContact
                            && column == impactColumn && row == impactRow) {
                        smoke = List.of();
                    }
                    ordinarySound.pickup();
                    idlePrompt.interact();
                    boolean regrabbing = returning != null && returning.id().equals(tile.id());
                    float pickupX = regrabbing ? dragX : centerX(column);
                    float pickupY = regrabbing ? dragY : centerY(row);
                    float pickupScaleX = regrabbing ? donorScaleX : 1;
                    float pickupScaleY = regrabbing ? donorScaleY : 1;
                    float pickupAngle = regrabbing ? donorRotation : 0;
                    if (returning != null) retireFeedback();
                    Refill interruptedRefill = ordinaryRefills.remove(tile.id());
                    WildArrival interruptedWild = wildRefills.remove(tile.id());
                    ForestWildRefill arrival = interruptedRefill != null ? interruptedRefill.motion()
                            : interruptedWild != null ? interruptedWild.motion() : null;
                    if (arrival != null) {
                        pickupScaleX *= arrival.scale();
                        pickupScaleY *= arrival.scale();
                        pickupAngle += arrival.rotation(tile.stackAngle() < 0 ? -1 : 1);
                        arrival.finishEarly();
                    }
                    dragging = tile;
                    AndroidGameAudio activityAudio = AndroidGameAudio.from(ForestStageView.this);
                    if (activityAudio != null) activityAudio.resetWildContact(ForestStageView.this);
                    if (tile.special()) {
                        movingWildSeconds = wildSeconds;
                        AndroidWildAudio.prepareMerge(ForestStageView.this, tile.archetype(), tile.variant());
                    }
                    BoardHoneyIdleMotion honey = honeyIdles.get(tile.id());
                    if (honey != null) {
                        honey.setDragging(true);
                        honeyVelocityX = honeyVelocityY = 0;
                    }
                    stopOrdinaryIdle();
                    pointer = finger;
                    for (Face candidate : cells) {
                        if ((candidate.value() > 0 || candidate.special()) && !candidate.locked() && candidate != tile
                                && arrivalUsable(candidate)
                                && gesture(session, 6, candidate.col(), candidate.row(), finger, 0)) {
                            legalTargets.add(candidate);
                        }
                    }
                    dragStartX = dragX = pickupX;
                    dragStartY = dragY = pickupY;
                    offsetX = dragX - fingerX;
                    offsetY = dragY - fingerY;
                    sampleTime = event.getEventTime();
                    trail.begin(dragX, dragY, sampleTime, tile.archetype(), tile.variant());
                    filteredVelocityX = 0;
                    donorRotation = pickupAngle;
                    refreshHint();
                    beginPickup(pickupScaleX, pickupScaleY);
                    invalidate();
                    return true;
                }
                return false;
            }
            if (dragging == null) return false;
            int index = event.findPointerIndex(pointer);
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_CANCEL || index < 0) {
                cancelGesture();
                showResolvedBoundary();
                return true;
            }
            float fingerX = event.getX(index) - shakeX;
            float fingerY = event.getY(index) - shakeY;
            float nextX = fingerX + offsetX, nextY = fingerY + offsetY;
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_MOVE
                    && ValueAnimator.areAnimatorsEnabled()) {
                long elapsed = Math.max(1, event.getEventTime() - sampleTime);
                float velocity = (nextX - dragX) / getResources().getDisplayMetrics().density / elapsed;
                BoardHoneyIdleMotion honey = honeyIdles.get(dragging.id());
                if (honey != null) {
                    float velocityY = (nextY - dragY) / getResources().getDisplayMetrics().density / elapsed;
                    honeyVelocityX += (velocity - honeyVelocityX) * .10f;
                    honeyVelocityY += (velocityY - honeyVelocityY) * .10f;
                    float units = 128 / side;
                    honey.drag((nextX - dragStartX) * units, (nextY - dragStartY) * units, honeyVelocityX, honeyVelocityY);
                }
                filteredVelocityX += (velocity - filteredVelocityX) * .25f;
                float angle = Math.max(-.16f, Math.min(.16f, -filteredVelocityX * 18));
                donorRotation += ((float) Math.toDegrees(angle) - donorRotation) * .18f;
                sampleTime = event.getEventTime();
            }
            dragX = nextX;
            dragY = nextY;
            dragMoved |= Math.hypot(dragX - dragStartX, dragY - dragStartY) > side * (4f / 128);
            if ((event.getActionMasked() == android.view.MotionEvent.ACTION_UP
                    || event.getActionMasked() == android.view.MotionEvent.ACTION_POINTER_UP)
                    && event.getPointerId(event.getActionIndex()) == pointer) {
                finishGesture(fingerX, fingerY);
            } else if (event.getActionMasked() == android.view.MotionEvent.ACTION_MOVE) {
                if (ValueAnimator.areAnimatorsEnabled()) {
                    trail.move(dragX, dragY, event.getEventTime(), side / 128);
                }
                updateHover(event.getEventTime());
            }
            invalidate();
            return true;
        }

        void updateIdleAdmission() {
            idlePrompt.reconcile();
            if (idleAdmitted()) {
                scheduleOrdinaryIdle(4000);
            } else {
                stopOrdinaryIdle();
            }
        }

        private boolean idleAdmitted() {
            return ready && acknowledged && dismissed && sheetMotion == null && deliveryMotion == null
                    && !deliveryPrompt && !specialBarLesson && backpackSheet == null && exitConfirmation == null && terminalKind == null
                    && dragging == null && feedback == null;
        }

        private void scheduleOrdinaryIdle(long delay) {
            removeCallbacks(idleWake);
            if (hasWindowFocus() && isAttachedToWindow() && ValueAnimator.areAnimatorsEnabled()) {
                postDelayed(idleWake, delay);
            }
        }

        private void stopOrdinaryIdle() {
            removeCallbacks(idleWake);
            idleTile = null;
            idleBounce = null;
        }

        private void startOrdinaryIdle() {
            if (!isAttachedToWindow() || !hasWindowFocus() || !ValueAnimator.areAnimatorsEnabled()) return;
            if (!idleAdmitted()) return;
            Face candidate = null;
            int eligible = 0;
            for (Face tile : cells) {
                if (!tile.locked() && !tile.special() && tile.value() > 0 && idleRandom.nextInt(++eligible) == 0) {
                    candidate = tile;
                }
            }
            if (candidate != null) {
                idleStarted = android.os.SystemClock.uptimeMillis();
                idleTile = candidate.id();
                idleBounce = new ForestDragMotion.IdleBounce(idleRandom.nextBoolean(),
                        (idleRandom.nextBoolean() ? 1 : -1) * 1.35f * (.82f + idleRandom.nextFloat() * .36f));
                invalidate();
            }
            scheduleOrdinaryIdle(eligible == 0 ? 800 : 2000 + idleRandom.nextInt(2001));
        }

        void disposeVisuals() {
            stopOrdinaryIdle();
            coconutIdleStarts.clear();
            honeyIdles.clear();
            magnetShimmers.clear();
            starHalos.clear();
            removeCallbacks(postcheckWake);
            removeCallbacks(settlePaintedRefills);
            stopBoardRecoil();
            postcheckDeadlines.clear();
            ordinaryRefills.clear();
            wildRefills.clear();
            wildBursts.clear();
            discardStagedDirectFinale();
            retireDirectFinaleClock();
            wildArtwork.close();
        }

        private void beginPickup(float paintedScaleX, float paintedScaleY) {
            boolean animated = ValueAnimator.areAnimatorsEnabled();
            donorScaleX = animated ? paintedScaleX : 1;
            donorScaleY = animated ? paintedScaleY : 1;
            if (!animated) return;
            ValueAnimator clock = ValueAnimator.ofFloat(0, ForestDragMotion.PICKUP);
            pickup = clock;
            clock.setDuration(ForestDragMotion.PICKUP);
            clock.setInterpolator(new LinearInterpolator());
            clock.addUpdateListener(frame -> {
                float ms = (float) frame.getAnimatedValue();
                float carry = ForestDragMotion.cubicOut(ms / ForestDragMotion.PICKUP);
                donorScaleX = ForestDragMotion.pickupScale(ms, true) * ForestDragMotion.mix(paintedScaleX, 1, carry);
                donorScaleY = ForestDragMotion.pickupScale(ms, false) * ForestDragMotion.mix(paintedScaleY, 1, carry);
                invalidate();
            });
            clock.start();
        }

        void onInteractionFocus(boolean focused) {
            directFinaleFocused = focused;
            if (!focused) for (BoardStarHalo halo : starHalos.values()) halo.suspend();
            lifecycle(directFinaleClock, focused);
            if (focused) beginDirectFinaleIfReady();
            if (!focused && dragging != null) cancelGesture();
            lifecycle(feedback, focused);
            lifecycle(boardRecoil, focused);
            lifecycle(hoverMotion, focused);
            if (focused) {
                if (refillPausedAt != 0) {
                    long delay = SystemClock.uptimeMillis() - refillPausedAt;
                    for (Refill refill : ordinaryRefills.values()) refill.motion.shift(delay);
                    for (WildArrival entry : wildRefills.values()) entry.motion().shift(delay);
                    wildBursts.replaceAll(burst -> new WildBurst(burst.particles(), burst.shardColor(),
                            burst.multiplier(), burst.startedAt() + delay));
                    if (wildSmokeAt != 0) wildSmokeAt += delay;
                    refillPausedAt = 0;
                }
                schedulePostcheck();
                if (feedback == null && feedbackOwnsMove && tntPresentationPending()) postOnAnimation(finishTntFrames);
                if (ready && !feedbackOwnsMove) showResolvedBoundary();
                scheduleOrdinaryIdle(4000);
                idlePrompt.reconcile();
                invalidate();
            } else {
                idlePrompt.clear();
                removeCallbacks(postcheckWake);
                removeCallbacks(finishTntFrames);
                tntTailFrame = 0;
                if ((!ordinaryRefills.isEmpty() || !wildRefills.isEmpty() || !wildBursts.isEmpty())
                        && refillPausedAt == 0) {
                    refillPausedAt = SystemClock.uptimeMillis();
                }
                lastWildFrame = 0;
                trail.clear();
                stopOrdinaryIdle();
            }
            refreshHint();
        }

        void cancelGesture() {
            if (dragging != null && session != 0) gesture(session, 2, -1, -1, pointer, 0);
            dragging = returning = contactReceiver = null;
            trail.clear();
            stopOrdinaryIdle();
            clearDropTargets(false);
            pointer = -1;
            if (pickup != null) {
                pickup.cancel();
                pickup = null;
            }
            retireFeedback();
            stopHint();
        }

        private void stopHint() {
            if (hint != null) {
                hint.cancel();
                hint = null;
            }
            hintVisible = false;
            hintProgress = 0;
            invalidate();
        }

        void refreshHint() {
            boolean visible = ready && acknowledged && !dismissed && tutorialActive
                    && (tutorialStep <= 2 || tutorialStep == 4)
                    && dragging == null && feedback == null && sheetMotion == null && hasWindowFocus();
            if (!visible) {
                stopHint();
                return;
            }
            if (hintVisible) return;
            hintVisible = true;
            invalidate();
            if (!ValueAnimator.areAnimatorsEnabled()) return;
            hint = ValueAnimator.ofFloat(0, 2600);
            hint.setDuration(2600);
            hint.setRepeatCount(ValueAnimator.INFINITE);
            hint.setInterpolator(new LinearInterpolator());
            hint.addUpdateListener(clock -> {
                float ms = (float) clock.getAnimatedValue();
                float phase = ForestDragMotion.unit((ms % 1300) / 1180);
                float easing = phase < .5f ? 2 * phase * phase : 1 - 2 * (1 - phase) * (1 - phase);
                hintProgress = ms < 1300 ? easing : 1 - easing;
                invalidate();
            });
            hint.start();
        }

        private void drawHint(Canvas canvas) {
            if (!hintVisible || coachHand == null) return;
            Face start = null, end = null;
            int value = tutorialStep == 1 ? 3 : 5;
            for (Face tile : cells) {
                if (!tile.focused()) continue;
                if (tutorialStep == 4 ? tile.bee() : tile.value() == value) start = tile; else end = tile;
            }
            if (start == null || end == null) return;
            float density = getResources().getDisplayMetrics().density;
            float w = Math.min(getWidth() * .34f, 190 * density) * .7f;
            float h = w * coachHand.getHeight() / coachHand.getWidth();
            float x = ForestDragMotion.mix(centerX(start.col()), centerX(end.col()), hintProgress) + 16 * density;
            float y = ForestDragMotion.mix(centerY(start.row()), centerY(end.row()), hintProgress);
            int saved = canvas.save();
            canvas.translate(x, y);
            canvas.rotate(-8 + 7 * hintProgress);
            float scale = 1 - .06f * hintProgress;
            canvas.scale(scale, scale);
            effectBounds.set(-w * .16f, -h * .12f, w * .84f, h * .88f);
            brush.setAlpha(255);
            canvas.drawBitmap(coachHand, null, effectBounds, brush);
            canvas.restoreToCount(saved);
        }

        private void stopBoardRecoil() {
            ValueAnimator previous = boardRecoil;
            boardRecoil = null;
            if (previous != null) previous.cancel();
            clearBoardRecoilPose();
        }

        private void clearBoardRecoilPose() {
            shakeX = shakeY = shakeDecorY = 0;
            shakeOverlay = false;
            ForestStageView.this.invalidate();
        }

        private void startBoardRecoil(MergeSixShake shake, boolean movesFinale) {
            stopBoardRecoil();
            shakeOverlay = movesFinale;
            float density = getResources().getDisplayMetrics().density;
            ValueAnimator clock = ValueAnimator.ofFloat(0, shake.duration());
            boardRecoil = clock;
            clock.setDuration((long) Math.ceil(shake.duration()));
            clock.setInterpolator(new LinearInterpolator());
            clock.addUpdateListener(frame -> {
                float age = (float) frame.getAnimatedValue();
                shakeX = density * shake.x(age);
                shakeY = density * shake.y(age);
                shakeDecorY = density * shake.decorY(age);
                ForestStageView.this.invalidate();
            });
            clock.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (boardRecoil != animation) return;
                    boardRecoil = null;
                    clearBoardRecoilPose();
                }
            });
            clock.start();
        }

        private void retireImpact() {
            consumedPullDonor = null;
            magnetDonorId = null;
            tntBonusImpacts.clear();
            tntFinaleStart = 0;
            ordinarySixTarget = null;
            smoke = List.of();
            shards = List.of();
            blast.clear();
            coreTntBlast.clear();
            coreTntReturnEnd = 0;
            magnetPulls.clear();
            blastTargets.clear();
            tntReservationPending = false;
            tntImpactTimes.clear();
            laserPrepared = laserFired = 0;
            nextWildMergeHaptic = nextMagnetHaptic = 0;
            tntAudioOrder = null;
            capturedLaserArt = null;
            laserRelay = null;
            ForestStageView.this.invalidate();
            nextTntMeter = 2;
            tntTailFrame = 0;
            removeCallbacks(finishTntFrames);
            stackImpact = null;
            stackNeighbors.clear();
            if (!directFinaleContact) discardStagedDirectFinale();
            sixMultiplier = null;
            sixCaption = null;
            impactColumn = impactRow = -1;
            effectTime = 0;
            invalidate();
        }

        private void retireFeedback() {
            ValueAnimator retired = feedback;
            feedback = null;
            returning = contactReceiver = null;
            if (retired != null) retired.cancel();
            retireImpact();
        }

        private void finishGesture(float fingerX, float fingerY) {
            Face source = dragging;
            Face receiver = dragMoved ? pickDropTarget(true, fingerX, fingerY) : null;
            int column = receiver == null ? -1 : receiver.col();
            int row = receiver == null ? -1 : receiver.row();
            clearDropTargets(true);
            retireFeedback();
            float density = getResources().getDisplayMetrics().density;
            gesture(session, 12, Math.round(centerX(0) * 100 / density),
                    Math.round(stride * 100 / density), 0, getWidth() / density);
            boolean accepted = gesture(session, 1, column, row, pointer,
                    SystemClock.uptimeMillis() / 1000.0);
            if (!accepted) ordinarySound.rejected();
            dragging = null;
            pointer = -1;
            if (pickup != null) {
                pickup.cancel();
                pickup = null;
            }
            feedbackOwnsMove = accepted;
            magnetContactShaken = false;
            contactPainted = contactProjected = false;
            paintedContactTime = ForestDragMotion.CONTACT;
            wildContact = accepted && receiver != null && (source.special() || receiver.special());
            mergeSix = accepted && !wildContact && receiver != null && source.value() + receiver.value() == 6;
            JSONObject reservation = wildContact || mergeSix ? captureMoveReservation() : null;
            boolean directWild = reservation != null && !reservation.isNull("directWildArchetype");
            if (wildContact) {
                Face wild = source.special() ? source : receiver;
                contactWildArchetype = reservation == null ? wild.archetype() : reservation.optString(
                        directWild ? "directWildArchetype" : "specialArchetype", wild.archetype());
                contactWildVariant = reservation == null ? wild.variant() : reservation.optString(
                        directWild ? "directWildVariant" : "specialVariant", "");
                AndroidWildAudio.prepareMerge(ForestStageView.this, contactWildArchetype, contactWildVariant);
            }
            boolean explosive = wildContact && "wild-tnt".equals(contactWildArchetype);
            boolean magnetic = wildContact && "wild-magnet".equals(contactWildArchetype);
            if (magnetic) {
                magnetDonorId = source.id();
                AndroidWildAudio.merge(ForestStageView.this, contactWildArchetype, contactWildVariant, ordinarySound);
            }
            tntReservationPending = explosive && reservation != null && !directWild;
            if (tntReservationPending && "laser-gun".equals(contactWildVariant) && ValueAnimator.areAnimatorsEnabled()) {
                capturedLaserArt = wildArtwork.laserArt();
            }
            if (!ValueAnimator.areAnimatorsEnabled()) {
                if (accepted) {
                    projectContact();
                    if (contactProjected && tntPending()) advanceTnt(Float.POSITIVE_INFINITY, false);
                    if (!mergeSix && !wildContact) gesture(session, 5, 0, 0, 0, 0);
                    settleContact(true);
                } else {
                    refreshHint();
                    showResolvedBoundary();
                }
                invalidate();
                return;
            }

            returning = source;
            impactColumn = accepted ? column : -1;
            impactRow = accepted ? row : -1;
            contactReceiver = accepted ? receiver : null;
            int wildTail = 0;
            if (accepted) {
                long seed = android.os.SystemClock.uptimeMillis();
                contactDepth = source.stackDepth() + receiver.stackDepth();
                boolean directBlast = wildContact && !explosive && !magnetic;
                contactWildFinal = reservation != null && !reservation.isNull("finalWildArchetype");
                if (wildContact && reservation != null && !contactWildArchetype.isEmpty()) {
                    float x = getX() + centerX(receiver.col());
                    float y = getY() + centerY(receiver.row());
                    String finaleVariant = contactWildFinal && "laser-gun".equals(contactWildVariant)
                            ? "laser-gun-zero" : contactWildVariant;
                    BoardWildFinale presentation = BoardWildFinale.make(contactWildArchetype, finaleVariant,
                            ForestStageView.this.getWidth(), ForestStageView.this.getHeight(), density,
                            x, y, side, seed, getResources().getFont(R.font.baloo_extra_bold), wood);
                    if (contactWildFinal && presentation != null && !presentation.finishesFromPaint()) {
                        wildTail = presentation.duration() + 40;
                    }
                    stageDirectFinale(presentation);
                }
                if (magnetic && reservation != null) {
                    wildTail = Math.max(wildTail, prepareMagnetTargets(reservation.optJSONArray("specialTargets"), receiver, seed));
                }
                if (tntReservationPending && usesSharedTntBonus()) {
                    prepareTntBlast(source, receiver, seed);
                }
                if (!wildContact) smoke = ForestDragMotion.smoke(mergeSix, seed);
                if (directBlast) {
                    wildTail = Math.max(wildTail, prepareWildBlast(source, receiver, seed));
                    if ("wild-juice".equals(contactWildArchetype)) wildTail = Math.max(wildTail, 1860);
                }
                if (!wildContact && !mergeSix) prepareStackFeedback(source, receiver, seed);
                if (mergeSix) {
                    ordinarySixFinal = reservation != null && reservation.optBoolean("ordinarySixFinal");
                    retainOrdinarySixAtContact = !tutorialActive && cells.stream().noneMatch(Face::locked);
                    ordinarySixTarget = new Face(receiver.id(), receiver.col(), receiver.row(), 6, false,
                            receiver.focused(), "", "", Math.min(4, contactDepth), receiver.grain(),
                            receiver.stackAngle(), 1);
                    shards = ForestDragMotion.shards(seed);
                    sixMultiplier = new ForestDragMotion.SixMultiplier();
                    sixCaption = "×" + (source.stackDepth() + receiver.stackDepth());
                }
            }
            float fromX = dragX, fromY = dragY, fromRotation = donorRotation;
            float fromScaleX = donorScaleX, fromScaleY = donorScaleY;
            float toX = centerX(accepted ? column : source.col());
            float toY = centerY(accepted ? row : source.row());
            int ordinaryTail = !mergeSix ? ForestDragMotion.STACK_TAIL
                    : ordinarySixFinal ? ForestDragMotion.SIX_FINAL_TAIL : ForestDragMotion.SIX_TAIL;
            int duration = accepted ? ForestDragMotion.CONTACT + Math.max(wildTail, ordinaryTail)
                    : ForestDragMotion.RETURN;

            ValueAnimator clock = ValueAnimator.ofFloat(0, duration);
            feedback = clock;
            clock.setDuration(duration);
            clock.setInterpolator(new LinearInterpolator());
            clock.addUpdateListener(frame -> {
                effectTime = (float) frame.getAnimatedValue();
                // The old effect tail may still be playing when the next die is picked up.
                // Only the captured overlay can write the outgoing donor's pose.
                if (returning == source) {
                    float travel = accepted ? ForestDragMotion.cubicOut(effectTime / ForestDragMotion.CONTACT)
                            : ForestDragMotion.backOut(effectTime / 180, 1.65f);
                    dragX = ForestDragMotion.mix(fromX, toX, travel);
                    dragY = ForestDragMotion.mix(fromY, toY, travel);
                    donorRotation = ForestDragMotion.mix(fromRotation, 0, travel);
                    if (accepted) {
                        float scale = (float) Math.sin(ForestDragMotion.unit(effectTime / ForestDragMotion.CONTACT)
                                * Math.PI / 2);
                        donorScaleX = ForestDragMotion.mix(fromScaleX, 1, scale);
                        donorScaleY = ForestDragMotion.mix(fromScaleY, 1, scale);
                    } else {
                        donorScaleX = ForestDragMotion.returnScale(effectTime, fromScaleX, true);
                        donorScaleY = ForestDragMotion.returnScale(effectTime, fromScaleY, false);
                    }
                }
                if (accepted) {
                    if (effectTime >= ForestDragMotion.CONTACT) {
                        if (returning == source && !magnetPulls.isEmpty()) {
                            // Contact consumes the donor visually. The engine board still
                            // contains it until the pull targets converge.
                            consumedPullDonor = source;
                            if (!receiver.special()) {
                                contactReceiver = new Face(receiver.id(), receiver.col(), receiver.row(), 6,
                                        false, receiver.focused(), "", "", Math.min(4, contactDepth),
                                        receiver.grain(), receiver.stackAngle(), 1);
                            }
                        }
                        returning = null;
                        if (!contactPainted && magnetic && !magnetPulls.isEmpty()) beginMagnetMain(cells);
                        if (!contactPainted && specialTargetsConverged(effectTime - ForestDragMotion.CONTACT)) {
                            paintedContactTime = effectTime;
                            contactReceiver = null;
                            projectContact();
                            if (contactProjected && !mergeSix && !wildContact) {
                                postcheckDeadlines.addLast(SystemClock.uptimeMillis() + ForestDragMotion.STACK_POSTCHECK);
                                settleContact(false);
                                schedulePostcheck();
                            }
                        }
                        if (contactPainted) {
                            if (contactProjected) {
                                float elapsed = effectTime - paintedContactTime;
                                if (tntPending()) advanceTnt(elapsed, true);
                                sampleWildMergeHaptics(elapsed);
                            }
                            if (laserRelay != null) ForestStageView.this.invalidate();
                            if (sixMultiplier != null) sixMultiplier.advance(effectTime - paintedContactTime);
                        }
                    }
                }
                invalidate();
            });
            clock.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (feedback != animation) return;
                    feedback = null;
                    returning = contactReceiver = null;
                    if (feedbackOwnsMove && isAttachedToWindow()) {
                        projectContact();
                        if (contactProjected && tntPresentationPending()) {
                            if (usesSharedTntBonus()) tntTailFrame = SystemClock.uptimeMillis();
                            postOnAnimation(finishTntFrames);
                            return;
                        }
                        if (!mergeSix || ordinaryRefillsPainted()) settleContact(true);
                    } else if (!accepted) {
                        refreshHint();
                        showResolvedBoundary();
                    }
                    retireImpact();
                    schedulePostcheck();
                    runPendingHudActionIfReady();
                    scheduleOrdinaryIdle(4000);
                    idlePrompt.reconcile();
                }
            });
            clock.start();
        }

        private void prepareStackFeedback(Face source, Face destination, long seed) {
            java.util.Random random = new java.util.Random(seed);
            stackImpact = new ForestDragMotion.StackImpact(random.nextBoolean(), .97f + random.nextFloat() * .06f);
            stackAngle = (float) Math.toDegrees((random.nextBoolean() ? 1 : -1)
                    * (.035f + random.nextFloat() * .017f));
            stackAngleDuration = 130 + random.nextFloat() * 25;
            float x = centerX(destination.col()), y = centerY(destination.row());
            List<Face> neighbors = new ArrayList<>();
            for (Face tile : cells) {
                if (tile == source || tile == destination || tile.locked() || tile.special()) continue;
                float distance = (float) Math.hypot(centerX(tile.col()) - x, centerY(tile.row()) - y);
                if (distance > 0 && distance <= side * 1.55f) neighbors.add(tile);
            }
            neighbors.sort(java.util.Comparator.comparingDouble(tile ->
                    Math.hypot(centerX(tile.col()) - x, centerY(tile.row()) - y)));
            for (int i = 0; i < Math.min(4, neighbors.size()); i++) {
                Face tile = neighbors.get(i);
                float dx = centerX(tile.col()) - x, dy = centerY(tile.row()) - y;
                float distance = (float) Math.hypot(dx, dy);
                float impulse = (1.25f + random.nextFloat() * .65f) * side / 128 / distance;
                stackNeighbors.put(tile.id(), new ForestDragMotion.StackNeighbor(dx * impulse, dy * impulse));
            }
        }

        private final Map<String, ForestDragMotion.TntBlast> coreTntBlast = new java.util.HashMap<>();
        private float coreTntReturnEnd;

        private void prepareTntBlast(Face source, Face destination, long seed) {
            var random = new java.util.Random(seed);
            float x = centerX(destination.col()), y = centerY(destination.row());
            for (Face tile : cells) {
                if (tile == source || tile == destination || tile.locked() || (tile.value() <= 0 && !tile.special())
                        || usesBarrelBonusPrelude() && !tile.special()) continue;
                var motion = ForestDragMotion.tntBlast(centerX(tile.col()) - x, centerY(tile.row()) - y, side, random);
                coreTntBlast.put(tile.id(), motion);
                coreTntReturnEnd = Math.max(coreTntReturnEnd, motion.end());
            }
        }

        private int prepareWildBlast(Face source, Face destination, long seed) {
            java.util.Random random = new java.util.Random(seed);
            List<ForestDragMotion.BlastTarget> targets = new ArrayList<>();
            float maximum = 1;
            float centerX = centerX(destination.col()), centerY = centerY(destination.row());
            for (Face tile : cells) {
                if (tile == source || tile == destination || tile.locked() || (tile.value() <= 0 && !tile.special())) continue;
                var target = ForestDragMotion.blastTarget(tile.id(), centerX(tile.col()), centerY(tile.row()), centerX, centerY, random);
                targets.add(target);
                maximum = Math.max(maximum, target.distance());
            }
            float tail = 900;
            for (var target : targets) {
                var track = ForestDragMotion.blast(target, maximum, side, random);
                blast.put(target.id(), track);
                tail = Math.max(tail, track.end());
            }
            return (int) Math.ceil(tail);
        }

        private JSONObject captureMoveReservation() {
            try {
                String projected = project(session, 0);
                return projected == null ? null : new JSONObject(projected);
            } catch (JSONException ignored) {
                return null;
            }
        }

        private int prepareMagnetTargets(JSONArray targets, Face destination, long seed) {
            if (targets == null) return 0;
            java.util.Random random = new java.util.Random(seed);
            float tail = 0;
            for (int i = 0; i < targets.length(); i++) {
                String id = targets.optString(i);
                for (Face tile : cells) {
                    if (!tile.id().equals(id)) continue;
                    var pull = ForestDragMotion.MagnetPull.make(centerX(tile.col()), centerY(tile.row()),
                            centerX(destination.col()), centerY(destination.row()), side, i, targets.length(), random);
                    magnetPulls.put(id, pull);
                    tail = Math.max(tail, pull.end() + 500);
                    break;
                }
            }
            return (int) Math.ceil(tail);
        }

        private boolean specialTargetsConverged(float elapsed) {
            for (var pull : magnetPulls.values()) {
                if (!pull.sample(elapsed).converged()) return false;
            }
            return true;
        }

        private boolean tntPending() {
            return tntReservationPending || tntImpactTimes.size() < blastTargets.size() || nextTntMeter < blastTargets.size();
        }

        private boolean tntPresentationPending() {
            return tntPending() || !tntImpactTimes.isEmpty() && effectTime - paintedContactTime
                    < tntImpactTimes.get(tntImpactTimes.size() - 1) + 640;
        }

        private void advanceTnt(float elapsed, boolean animated) {
            float prelude = tntPrelude();
            if (tntReservationPending) {
                if (elapsed < prelude || !gesture(session, 11, 0, 0, 0, 0)) return;
                tntReservationPending = false;
                JSONObject reservation = captureMoveReservation();
                JSONArray targets = reservation == null ? null : reservation.optJSONArray("specialTargets");
                if (targets != null) {
                    for (int i = 0; i < targets.length(); i++) {
                        String id = targets.optString(i);
                        for (Face tile : cells) {
                            if (tile.id().equals(id)) {
                                blastTargets.add(tile);
                                break;
                            }
                        }
                    }
                }
                if (animated && capturedLaserArt != null && !blastTargets.isEmpty()) {
                    float density = getResources().getDisplayMetrics().density;
                    String layout = laserLayout(session, getWidth() / density, getHeight() / density,
                            centerX(0) / density, centerY(0) / density, stride / density);
                    if (layout != null) {
                        try {
                            laserRelay = new BoardLaserRelay(capturedLaserArt, new JSONArray(layout), density);
                        } catch (JSONException failure) {
                            android.util.Log.w("StackToSixLaser", "Could not read the reserved Laser pose", failure);
                        }
                    }
                    capturedLaserArt = null;
                }
                if (read(0)) onMergeContact();
            }
            int index = tntImpactTimes.size();
            while (index < blastTargets.size()) {
                float delay = tntImpactDue(index);
                if (animated && "laser-gun".equals(contactWildVariant)) {
                    float entry = index == 0 ? 20 : tntImpactTimes.get(index - 1) + 146;
                    if (index == laserPrepared && elapsed >= entry) {
                        AndroidGameAudio.cue(ForestStageView.this, "laserPreparation");
                        laserPrepared++;
                    }
                    if (index == laserFired && elapsed >= delay - 95) {
                        AndroidGameAudio.cue(ForestStageView.this, "laserBeam");
                        laserFired++;
                    }
                }
                if (elapsed < delay) break;
                Face target = blastTargets.get(index);
                if (!gesture(session, 9, target.col(), target.row(), index, 0)) return;
                tntImpactTimes.add(elapsed);
                if (!read(0)) return;
                if (animated || index == 0) {
                    if (tntAudioOrder == null) tntAudioOrder = AndroidWildAudio.impactOrder();
                    if (index < 3 || !"barell".equals(contactWildVariant) || !ordinarySound.barrelRepeat()) {
                        AndroidWildAudio.impact(ForestStageView.this, contactWildVariant, index, tntAudioOrder);
                    }
                }
                if (animated) {
                    if (paintsSharedTntBonusParticles()) {
                        tntBonusImpacts.removeIf(impact -> elapsed - impact.birth() >= 620);
                        double now = SystemClock.uptimeMillis();
                        float hot = .55f + .45f * ForestDragMotion.unit((float) ((now - lastTntBonusSmoke) / 320));
                        lastTntBonusSmoke = now;
                        tntBonusImpacts.add(BoardTntBonusImpact.make(target.col(), target.row(), elapsed,
                                tntBonusShardPattern, hot, (long) now));
                        tntBonusShardPattern = (tntBonusShardPattern + 1) % 3;
                    }
                    boolean laser = "laser-gun".equals(contactWildVariant);
                    if (laser) startBoardRecoil(MergeSixShake.laserImpact(index, SystemClock.uptimeMillis()), true);
                    for (Face replacement : cells) {
                        if (replacement.col() == target.col() && replacement.row() == target.row()) {
                            ForestWildRefill.Kind kind = replacement.id().equals(target.id())
                                    ? ForestWildRefill.Kind.IN_PLACE_IMPACT : ForestWildRefill.Kind.IMPACT;
                            addWildRefill(replacement, kind, null, SystemClock.uptimeMillis(), 0, target);
                            break;
                        }
                    }
                }
                boolean laser = "laser-gun".equals(contactWildVariant);
                if (haptics && (animated ? laser || index == 0 || index == blastTargets.size() - 1
                        : laser && index == 0)) {
                    AndroidHaptics.impact(this, AndroidHaptics.Style.HEAVY, laser);
                }
                onMergeContact();
                index++;
                if (animated) break; // A late frame cannot batch several painted hits.
            }
            while (nextTntMeter < tntImpactTimes.size()
                    && (!animated || elapsed >= tntImpactTimes.get(nextTntMeter)
                    + ForestWildRefill.impactMeterDelay(nextTntMeter))) {
                if (!gesture(session, 10, 0, 0, nextTntMeter, 0)) return;
                nextTntMeter++;
                if (read(0)) onMergeContact();
            }
        }

        private int laserPrepared, laserFired;
        private int nextWildMergeHaptic, nextMagnetHaptic;
        private int[] tntAudioOrder;

        private boolean usesTntMergeHaptics() {
            return "wild-tnt".equals(contactWildArchetype) || "flower".equals(contactWildVariant)
                    || "beach-ball".equals(contactWildVariant) || "barell".equals(contactWildVariant);
        }

        private void sampleWildMergeHaptics(float elapsed) {
            if (!haptics || !wildContact || "laser-gun".equals(contactWildVariant)) return;
            AndroidHaptics.Style due = null;
            boolean tnt = usesTntMergeHaptics();
            if (tnt) {
                while (nextWildMergeHaptic < 2 && elapsed >= (nextWildMergeHaptic == 0 ? 450 : 850)) {
                    nextWildMergeHaptic++;
                    due = AndroidHaptics.Style.LIGHT;
                }
            } else if (nextWildMergeHaptic == 0 && elapsed >= 150) {
                nextWildMergeHaptic++;
                due = AndroidHaptics.Style.HEAVY;
            }
            // The visual pull has committed when this clock starts. Match the
            // source's captured-target schedule without adding a separate timer.
            int count = Math.min(4, magnetPulls.size());
            int lastTwo = Math.max(0, count - 2);
            while (nextMagnetHaptic < count) {
                boolean medium = nextMagnetHaptic >= lastTwo;
                int at = nextMagnetHaptic * 50 + (medium ? 50 : 0);
                if (elapsed < at) break;
                nextMagnetHaptic++;
                if (due != AndroidHaptics.Style.HEAVY) {
                    due = medium ? AndroidHaptics.Style.MEDIUM : AndroidHaptics.Style.LIGHT;
                }
            }
            // On a delayed frame emit only one contact. Back-to-back requests on
            // Samsung otherwise cancel one another before the motor can respond.
            if (due != null) AndroidHaptics.impact(this, due, false);
        }

        private boolean usesSharedTntBonus() {
            return "wild-tnt".equals(contactWildArchetype)
                    && (contactWildVariant.isEmpty() || "flower".equals(contactWildVariant)
                    || usesBarrelBonusPrelude());
        }

        private boolean usesBarrelBonusPrelude() {
            return "barell".equals(contactWildVariant) || "coconut".equals(contactWildVariant)
                    || "bloob-ball".equals(contactWildVariant);
        }

        private boolean paintsSharedTntBonusParticles() {
            return "wild-tnt".equals(contactWildArchetype) || "beach-ball".equals(contactWildVariant);
        }

        private float tntPrelude() {
            if (usesSharedTntBonus()) {
                if (stagedDirectFinale != null && stagedDirectFinale.usesSharedTntBonus()) {
                    return Float.POSITIVE_INFINITY;
                }
                // Barrel-family variants reserve on their finale onset. Core TNT and Flower wait for the frame-six return.
                return usesBarrelBonusPrelude() ? tntFinaleStart
                        : tntFinaleStart + Math.max(510, coreTntReturnEnd);
            }
            return Math.max(coreTntReturnEnd, ForestWildRefill.impactPrelude(contactWildVariant));
        }

        private float tntImpactDue(int index) {
            int delay = ForestWildRefill.impactDelay(contactWildVariant, index);
            if (index == 0 || usesSharedTntBonus()) return tntPrelude() + delay;
            return tntImpactTimes.get(index - 1) + delay - ForestWildRefill.impactDelay(contactWildVariant, index - 1);
        }

        private void finishTntFrames() {
            if (!ready || !hasWindowFocus() || !isAttachedToWindow() || !feedbackOwnsMove) return;
            long now = SystemClock.uptimeMillis();
            boolean sharedBonus = usesSharedTntBonus();
            if (tntTailFrame != 0) effectTime += sharedBonus ? now - tntTailFrame : Math.min(33, now - tntTailFrame);
            tntTailFrame = now;
            float elapsed = effectTime - paintedContactTime;
            advanceTnt(elapsed, true);
            sampleWildMergeHaptics(elapsed);
            invalidate();
            if (paintsSharedTntBonusParticles() || laserRelay != null) ForestStageView.this.invalidate();
            if (tntPresentationPending()) {
                postOnAnimation(finishTntFrames);
            } else {
                settleContact(true);
                retireImpact();
                schedulePostcheck();
                idlePrompt.reconcile();
            }
        }

        private void projectContact() {
            if (contactPainted) return;
            contactPainted = true;
            boolean refillAnimated = mergeSix && ValueAnimator.areAnimatorsEnabled();
            List<Face> beforeWild = wildContact && ValueAnimator.areAnimatorsEnabled()
                    ? new ArrayList<>(cells) : null;
            if (refillAnimated) {
                java.util.Arrays.fill(lockedBeforeRefill, false);
                for (Face tile : cells) {
                    if (tile.locked()) lockedBeforeRefill[tile.row() * columns + tile.col()] = true;
                }
            }
            contactProjected = gesture(session, 3, 0, 0, 0, 0) && read(0);
            consumedPullDonor = null;
            if (contactProjected && refillAnimated) {
                startBoardRecoil(MergeSixShake.ordinary(contactDepth, SystemClock.uptimeMillis()), false);
                if (!arrivals.isEmpty()) beginOrdinaryRefills();
            }
            if (contactProjected && beforeWild != null) {
                long visualSeed = SystemClock.uptimeMillis();
                if ("wild-magnet".equals(contactWildArchetype)) {
                    if (magnetPulls.isEmpty()) beginMagnetMain(beforeWild);
                    else {
                        addWildBurst(false, visualSeed);
                        startBoardRecoil(MergeSixShake.magnetPull(visualSeed), false);
                        BoardWildFinale finale = stagedDirectFinale != null ? stagedDirectFinale : activeDirectFinale;
                        if (finale != null) finale.bottlePullConverged(directFinaleSeconds);
                    }
                } else {
                    addWildBurst(false, visualSeed);
                    MergeSixShake shake = MergeSixShake.wild(contactWildArchetype, contactWildFinal,
                            blastTargets.size(), visualSeed);
                    startBoardRecoil(shake, "wild-tnt".equals(contactWildArchetype));
                }
            }
            if (contactProjected && beforeWild != null && !arrivals.isEmpty()) beginWildRefills(beforeWild);
            if (contactProjected && haptics) {
                if (!wildContact) AndroidHaptics.merge(this, mergeSix);
                else if (!"laser-gun".equals(contactWildVariant)) {
                    AndroidHaptics.impact(this, AndroidHaptics.Style.HEAVY, true);
                }
            }
            if (contactProjected) {
                if (beforeWild != null && tntReservationPending
                        && !"bloob-ball".equals(contactWildVariant)
                        && (usesSharedTntBonus() || "beach-ball".equals(contactWildVariant))) {
                    tntAudioOrder = AndroidWildAudio.impactOrder();
                    AndroidWildAudio.prepareTntBonusImpacts(ForestStageView.this, tntAudioOrder,
                            "barell".equals(contactWildVariant) ? ordinarySound : null);
                }
                BoardWildFinale pendingFinale = stagedDirectFinale;
                boolean kantaContact = "kanta".equals(contactWildVariant) && pendingFinale != null;
                if (kantaContact) {
                    AndroidWildAudio.merge(ForestStageView.this, contactWildArchetype, contactWildVariant,
                            ordinarySound, pendingFinale);
                }
                if (pendingFinale != null && !directFinaleContact) {
                    directFinaleContact = true;
                    beginDirectFinaleIfReady();
                }
                if (!wildContact) ordinarySound.contact(mergeSix);
                else {
                    if (!kantaContact && !"wild-magnet".equals(contactWildArchetype)) {
                        AndroidWildAudio.merge(ForestStageView.this, contactWildArchetype, contactWildVariant, ordinarySound);
                    }
                    if ("bee".equals(contactWildVariant) && pendingFinale == null) {
                        AndroidWildAudio.beeWithoutPresentation(ForestStageView.this);
                    }
                    if (!magnetPulls.isEmpty()) AndroidWildAudio.pull(ForestStageView.this, contactWildVariant);
                }
                onMergeContact();
            }
        }

        private void beginMagnetMain(List<Face> previous) {
            if (magnetContactShaken) return;
            magnetContactShaken = true;
            long now = SystemClock.uptimeMillis();
            addWildBurst(true, now);
            startBoardRecoil(MergeSixShake.wild(contactWildArchetype,
                    magnetPulls.isEmpty() && contactWildFinal, 0, now), false);
            if (stagedDirectFinale != null && !directFinaleContact) {
                if (stagedDirectFinale.isBottle()) bindBottleBoardReaction(stagedDirectFinale, previous, now);
                directFinaleContact = true;
                beginDirectFinaleIfReady();
            }
        }

        private void bindBottleBoardReaction(BoardWildFinale finale, List<Face> previous, long now) {
            var random = new java.util.Random(now);
            List<ForestDragMotion.BlastTarget> targets = new ArrayList<>();
            float centerX = (centerX(0) + centerX(columns - 1)) / 2;
            float centerY = (centerY(0) + centerY(rows - 1)) / 2;
            float maximum = 1;
            for (Face tile : previous) {
                if (tile.locked() || (tile.value() <= 0 && !tile.special())
                        || tile.col() == impactColumn && tile.row() == impactRow
                        || tile.id().equals(magnetDonorId) || magnetPulls.containsKey(tile.id())) continue;
                var target = ForestDragMotion.blastTarget(tile.id(), centerX(tile.col()), centerY(tile.row()),
                        centerX, centerY, random);
                targets.add(target);
                maximum = Math.max(maximum, target.distance());
            }
            Map<String, ForestDragMotion.Blast> reaction = new java.util.HashMap<>();
            for (var target : targets) reaction.put(target.id(), ForestDragMotion.blast(target, maximum, side, random));
            finale.bindBottleReaction(reaction, magnetPulls.isEmpty());
        }

        private void bindBloobBoardReaction(BoardWildFinale finale) {
            var random = new java.util.Random(SystemClock.uptimeMillis());
            List<ForestDragMotion.BlastTarget> targets = new ArrayList<>();
            float middleX = (centerX(0) + centerX(columns - 1)) / 2;
            float middleY = (centerY(0) + centerY(rows - 1)) / 2;
            float maximum = 1;
            for (Face tile : cells) {
                if (tile.locked() || tile.value() <= 0 && !tile.special() || tile == dragging
                        || deliveryMotion != null && tile.col() == deliveryColumn && tile.row() == deliveryRow) continue;
                var target = ForestDragMotion.blastTarget(tile.id(), centerX(tile.col()), centerY(tile.row()),
                        middleX, middleY, random);
                maximum = Math.max(maximum, target.distance());
                targets.add(target);
            }
            Map<String, BoardWildFinale.BloobReaction> reactions = new java.util.LinkedHashMap<>();
            for (var target : targets) {
                var wave = ForestDragMotion.blast(target, maximum, side, random);
                reactions.put(target.id(), new BoardWildFinale.BloobReaction(wave, random.nextDouble() * 2 * Math.PI));
            }
            finale.bindBloobBoardReaction(reactions);
        }

        private void addWildBurst(boolean main, long now) {
            float hot = wildSmokeAt == 0 ? 1
                    : .55f + .45f * ForestDragMotion.unit((now - wildSmokeAt) / 320f);
            wildSmokeAt = now;
            // Main Wild contacts borrow the regular Merge 6 smoke and shard recipe.
            BoardTntBonusImpact particles = BoardTntBonusImpact.make(impactColumn, impactRow, 0,
                    wildShardPattern, hot, now);
            wildShardPattern = (wildShardPattern + 1) % 3;
            int shardColor = 0xffd4a584;
            if (contactWildVariant.isEmpty()) {
                if ("wild-magnet".equals(contactWildArchetype)) shardColor = 0xfff26034;
                if ("wild".equals(contactWildArchetype)) shardColor = 0xffffcb47;
            }
            wildBursts.add(new WildBurst(particles, shardColor,
                    main && !contactWildFinal ? new ForestDragMotion.SixMultiplier() : null, now));
        }

        private boolean arrivalUsable(Face tile) {
            if (!ValueAnimator.areAnimatorsEnabled()) return true;
            Refill ordinary = ordinaryRefills.get(tile.id());
            WildArrival wild = wildRefills.get(tile.id());
            return (ordinary == null || ordinary.motion().usable()) && (wild == null || wild.motion().usable());
        }

        private boolean ordinaryRefillsPainted() {
            for (Refill entry : ordinaryRefills.values()) {
                if (!entry.motion().usable()) return false;
            }
            return true;
        }

        private void beginWildRefills(List<Face> before) {
            long now = SystemClock.uptimeMillis();
            Face[] previous = new Face[columns * rows];
            boolean hasLocked = false;
            for (Face face : before) {
                previous[face.row() * columns + face.col()] = face;
                hasLocked |= face.locked();
            }
            java.util.Map<String, Face> byID = new java.util.HashMap<>();
            for (Face face : cells) byID.put(face.id(), face);
            List<Face> replacements = new ArrayList<>();
            Face primary = null;
            int holders = 0;
            for (String id : arrivals) {
                Face face = byID.get(id);
                if (face == null) continue;
                if (face.locked() && face.value() == 0) {
                    addWildRefill(face, ForestWildRefill.Kind.HOLDER, null, now, holders++ * 150, null);
                } else if (face.col() == impactColumn && face.row() == impactRow) {
                    primary = face;
                } else {
                    replacements.add(face);
                }
            }
            boolean pulled = !magnetPulls.isEmpty();
            ForestWildRefill primaryMotion = null;
            if (primary != null && !pulled) {
                primaryMotion = addWildRefill(primary, ForestWildRefill.Kind.NUMBER, null, now,
                        hasLocked ? 0 : 50, null);
            }
            ForestWildRefill lastPull = null;
            ForestWildRefill previousNumber = primaryMotion;
            int numbered = 0;
            for (Face face : replacements) {
                Face old = previous[face.row() * columns + face.col()];
                int blastIndex = blastTargets.indexOf(old);
                if (blastIndex >= 0) {
                    boolean inPlace = face.id().equals(old.id());
                    addWildRefill(face, inPlace ? ForestWildRefill.Kind.IN_PLACE_IMPACT : ForestWildRefill.Kind.IMPACT,
                            primaryMotion, now, ForestWildRefill.impactDelay(contactWildVariant, blastIndex), old);
                } else if (pulled) {
                    lastPull = addWildRefill(face, ForestWildRefill.Kind.NUMBER, null, now, 50 + numbered++ * 150,
                            old != null && old.locked() ? old : null);
                } else {
                    // Locked batches overlap. Open-cell extras wait for the preceding painted arrival.
                    boolean locked = old != null && old.locked();
                    previousNumber = addWildRefill(face, ForestWildRefill.Kind.NUMBER,
                            locked ? primaryMotion : previousNumber, now, locked ? 50 + numbered++ * 100 : 0,
                            locked ? old : null);
                }
            }
            if (primary != null && pulled) {
                addWildRefill(primary, ForestWildRefill.Kind.NUMBER, lastPull, now, 50, null);
            }
        }

        private ForestWildRefill addWildRefill(Face face, ForestWildRefill.Kind kind,
                ForestWildRefill predecessor, long start, int delay, Face previous) {
            ForestWildRefill motion = new ForestWildRefill(kind, predecessor, start, delay);
            wildRefills.put(face.id(), new WildArrival(motion, previous));
            return motion;
        }

        private void beginOrdinaryRefills() {
            long start = SystemClock.uptimeMillis();
            ForestWildRefill previous = null;
            for (String id : arrivals) {
                for (Face face : cells) {
                    if (!face.id().equals(id)) continue;
                    boolean wasLocked = lockedBeforeRefill[face.row() * columns + face.col()];
                    ForestWildRefill.Kind kind = face.locked() && face.value() == 0
                            ? ForestWildRefill.Kind.HOLDER : ForestWildRefill.Kind.NUMBER;
                    var motion = ForestWildRefill.ordinary(kind, previous, start);
                    ordinaryRefills.put(id, new Refill(motion, wasLocked, face.stackAngle() < 0 ? -1 : 1));
                    previous = motion;
                    break;
                }
            }
        }

        private void schedulePostcheck() {
            removeCallbacks(postcheckWake);
            Long deadline = postcheckDeadlines.peekFirst();
            if (deadline != null && isAttachedToWindow() && hasWindowFocus()) {
                postDelayed(postcheckWake, Math.max(0, deadline - SystemClock.uptimeMillis()));
            }
        }

        private void runPostchecks() {
            while (!postcheckDeadlines.isEmpty() && postcheckDeadlines.getFirst() <= SystemClock.uptimeMillis()) {
                if (!gesture(session, 5, 0, 0, 0, 0)) return; // A newer stack face is still binding.
                postcheckDeadlines.removeFirst();
            }
            if (!feedbackOwnsMove) showResolvedBoundary();
            schedulePostcheck();
            runPendingHudActionIfReady();
        }

        private void showResolvedBoundary() {
            if (hasWindowFocus() && isAttachedToWindow() && read(0) && (terminalKind != null || meterOpenPending)
                    && dismissed && sheetMotion == null && deliveryMotion == null) onAcceptedMove();
        }

        private void settleContact(boolean refresh) {
            if (!feedbackOwnsMove || !contactProjected || !gesture(session, 4, 0, 0, 0, 0)) return;
            feedbackOwnsMove = false;
            if (!refresh || read(0)) onAcceptedMove();
            runPendingHudActionIfReady();
        }

        private void stageDirectFinale(BoardWildFinale selected) {
            if (selected == null) return;
            discardStagedDirectFinale();
            stagedDirectFinale = selected;
            wildArtwork.prepareDirectFinale(selected, () -> {
                if (stagedDirectFinale != selected) return;
                directFinaleReady = true;
                beginDirectFinaleIfReady();
            });
        }

        private boolean directFinalePending() {
            return activeDirectFinale != null || stagedDirectFinale != null && directFinaleContact;
        }

        private void discardStagedDirectFinale() {
            if (stagedDirectFinale != null) stagedDirectFinale.retireAudio();
            stagedDirectFinale = null;
            directFinaleReady = directFinaleContact = false;
            wildArtwork.cancelDirectFinale();
        }

        private void retireDirectFinaleClock() {
            ValueAnimator old = directFinaleClock;
            directFinaleClock = null;
            if (activeDirectFinale != null) activeDirectFinale.retireAudio();
            activeDirectFinale = null;
            if (old != null) old.cancel();
        }

        private void beginDirectFinaleIfReady() {
            if (!directFinaleReady || !directFinaleContact || !directFinaleFocused || !isAttachedToWindow()) return;
            BoardWildFinale selected = stagedDirectFinale;
            stagedDirectFinale = null;
            discardStagedDirectFinale();
            retireDirectFinaleClock();
            activeDirectFinale = selected;
            if (selected.usesBloobBoardReaction()) bindBloobBoardReaction(selected);
            selected.setPreviousRoboExitFrame(lastRoboExitFrame);
            if (selected.usesSharedTntBonus()) tntFinaleStart = Math.max(0, effectTime - paintedContactTime);
            directFinaleSeconds = -1;
            ValueAnimator clock = ValueAnimator.ofFloat(0, selected.duration() / 1000f);
            directFinaleClock = clock;
            clock.setDuration(selected.duration());
            clock.setInterpolator(new LinearInterpolator());
            clock.addUpdateListener(frame -> {
                if (selected.visualComplete()) {
                    // Finish on the existing clock's next update, outside Canvas drawing.
                    // Cancel avoids playing any audio from a synthetic jump to the safety limit.
                    frame.cancel();
                    return;
                }
                float previous = directFinaleSeconds;
                directFinaleSeconds = (float) frame.getAnimatedValue();
                selected.sampleAudio(ForestStageView.this, previous, directFinaleSeconds);
                if (haptics) selected.sampleHaptics(ForestStageView.this, previous, directFinaleSeconds);
                if (selected.isBottle() || selected.usesBloobBoardReaction()) invalidate();
                ForestStageView.this.invalidate();
            });
            clock.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (directFinaleClock != animation) return;
                    directFinaleClock = null;
                    selected.retireAudio();
                    activeDirectFinale = null;
                    if (selected.isBottle() || selected.usesBloobBoardReaction()) invalidate();
                    ForestStageView.this.invalidate();
                    if (fixture == 0 && !feedbackOwnsMove && terminalKind != null
                            && resultPresentationReady && resultView == null) showCurrentLesson();
                }
            });
            clock.start();
        }

        private void drawStarHalos(Canvas canvas) {
            if (!wildFrameActive || !directFinaleFocused || !obscuredAccessibility.isEmpty() || starHalos.isEmpty()) return;
            Bitmap star = wildArtwork.plainStarHaloTexture();
            if (star == null) return;
            int saved = canvas.save();
            canvas.translate(getX() + backpackShakeX + shakeX, getY() + backpackShakeY + shakeY);
            long now = SystemClock.uptimeMillis();
            for (BoardStarHalo halo : starHalos.values()) halo.draw(canvas, starHaloPaint, star, side, starHaloSerial, now);
            canvas.restoreToCount(saved);
        }

        private void drawFinale(Canvas canvas) {
            if (activeDirectFinale != null && directFinaleFocused && obscuredAccessibility.isEmpty()) {
                activeDirectFinale.draw(canvas, directFinaleSeconds);
                int frame = activeDirectFinale.currentRoboExitFrame();
                if (frame != 0) lastRoboExitFrame = frame;
            }
            if (laserRelay != null && contactProjected) {
                int next = tntImpactTimes.size();
                laserRelay.paint(canvas, effectTime - paintedContactTime, tntImpactTimes,
                        next < blastTargets.size() ? Math.round(tntImpactDue(next)) : 0);
            }
        }

        private void translateFinaleImpact(Canvas canvas) {
            if (activeDirectFinale != null && directFinaleFocused && obscuredAccessibility.isEmpty()
                    && ValueAnimator.areAnimatorsEnabled()) {
                activeDirectFinale.translateFinaleImpact(canvas, directFinaleSeconds);
            }
        }

        private boolean tntBonusFinaleLayer() {
            return !tntBonusImpacts.isEmpty() || activeDirectFinale != null && activeDirectFinale.usesSharedTntBonus();
        }

        private void drawTntBonusImpacts(Canvas canvas) {
            if (tntBonusImpacts.isEmpty()) return;
            int saved = canvas.save();
            canvas.translate(getX() + shakeX + backpackShakeX, getY() + shakeY + backpackShakeY);
            for (BoardTntBonusImpact impact : tntBonusImpacts) {
                float age = effectTime - paintedContactTime - impact.birth();
                if (age < 0 || age >= 620) continue;
                float x = centerX(impact.column()), y = centerY(impact.row());
                if (age < 460) {
                    float fade = ForestDragMotion.unit((age - 180) / 280);
                    float opacity = age < 180 ? ForestDragMotion.cubicOut(age / 80) : 1 - fade * fade * fade;
                    effects.setColor(Color.WHITE);
                    effects.setAlpha(Math.round(255 * .022f * opacity));
                    canvas.drawCircle(x, y, side * .285f, effects);
                }
                drawSmoke(canvas, impact.smoke(), x, y, age, true);
                drawShards(canvas, impact.shards(), x, y, age, true);
            }
            canvas.restoreToCount(saved);
        }

        private void drawWildBursts(Canvas canvas, long time) {
            wildBursts.removeIf(burst -> time - burst.startedAt() >= 640);
            for (WildBurst burst : wildBursts) {
                BoardTntBonusImpact particles = burst.particles();
                float x = centerX(particles.column()), y = centerY(particles.row());
                float elapsed = time - burst.startedAt();
                if (elapsed < 0) continue;
                drawShards(canvas, particles.shards(), x, y, elapsed, true, burst.shardColor());
                drawSmoke(canvas, particles.smoke(), x, y, elapsed, true);
                if (burst.multiplier() != null) {
                    burst.multiplier().advance(elapsed);
                    drawSixMultiplier(canvas, burst.multiplier(), "×2", x, y, 1.3f);
                }
            }
        }

        private void drawSmoke(Canvas canvas) {
            float elapsed = effectTime - paintedContactTime;
            if (!contactProjected || smoke.isEmpty() || elapsed < 0) return;
            drawSmoke(canvas, smoke, centerX(impactColumn), centerY(impactRow), elapsed, false);
        }

        private void drawSmoke(Canvas canvas, List<ForestDragMotion.Puff> particles, float x, float y,
                               float elapsed, boolean sharedRecipe) {
            effects.setColor(Color.WHITE);
            for (ForestDragMotion.Puff puff : particles) {
                float alpha = puff.alpha(elapsed);
                if (alpha <= 0) continue;
                float progress = puff.progress(elapsed);
                float cx = x + side * ForestDragMotion.mix(puff.startX(), puff.endX(), progress);
                float cy = y + side * ForestDragMotion.mix(puff.startY(), puff.endY(), progress);
                float radius = puff.radius() * side * (sharedRecipe ? 1 : ForestDragMotion.mix(.75f, 1.18f, progress));
                effectBounds.set(cx - radius, cy - radius * puff.aspect(),
                        cx + radius, cy + radius * puff.aspect());
                effects.setAlpha(Math.round((sharedRecipe ? 255 : 230) * alpha));
                int saved = canvas.save();
                canvas.rotate(puff.angle(), cx, cy);
                canvas.drawOval(effectBounds, effects);
                canvas.restoreToCount(saved);
            }
        }

        private void drawRefillImpact(Canvas canvas, float x, float y, float progress) {
            if (progress < 0 || progress >= 1) return;
            float radius = side * (.18f + ForestDragMotion.cubicOut(progress) * .72f);
            float alpha = (1 - progress) * (1 - progress);
            effects.setColor(0xfff8d4a0);
            effects.setAlpha(Math.round(180 * alpha));
            canvas.drawCircle(x, y, radius, effects);
            effects.setColor(Color.WHITE);
            effects.setAlpha(Math.round(215 * alpha));
            canvas.drawCircle(x, y, radius * .62f, effects);
        }

        private void drawShards(Canvas canvas) {
            float elapsed = effectTime - ForestDragMotion.CONTACT;
            if (elapsed < 0 || shards.isEmpty()) return;
            drawShards(canvas, shards, centerX(impactColumn), centerY(impactRow), elapsed, false);
        }

        private void drawShards(Canvas canvas, List<ForestDragMotion.Shard> particles, float x, float y,
                                float elapsed, boolean sharedRecipe) {
            drawShards(canvas, particles, x, y, elapsed, sharedRecipe, 0xffd4a584);
        }

        private void drawShards(Canvas canvas, List<ForestDragMotion.Shard> particles, float x, float y,
                                float elapsed, boolean sharedRecipe, int color) {
            float unit = side / 128;
            effects.setColor(color);
            for (ForestDragMotion.Shard shard : particles) {
                float fade = ForestDragMotion.unit((elapsed - shard.fadeStart()) / 250);
                float alpha = 1 - fade * fade * fade;
                if (alpha <= 0) continue;
                float travel = ForestDragMotion.cubicOut(elapsed / shard.travel());
                effects.setAlpha(Math.round(217 * alpha));
                int saved = canvas.save();
                canvas.translate(x + shard.dx() * unit * travel, y + shard.dy() * unit * travel);
                canvas.rotate(shard.rotation() * (sharedRecipe ? 1 : 1 + travel));
                canvas.scale(unit, unit);
                float[] vertices = shard.vertices();
                shardPath.rewind();
                shardPath.moveTo(vertices[0], vertices[1]);
                for (int i = 2; i < vertices.length; i += 2) shardPath.lineTo(vertices[i], vertices[i + 1]);
                shardPath.close();
                canvas.drawPath(shardPath, effects);
                canvas.restoreToCount(saved);
            }
        }

        private void drawSixMultiplier(Canvas canvas) {
            drawSixMultiplier(canvas, sixMultiplier, sixCaption, centerX(impactColumn), centerY(impactRow), 1);
        }

        private void drawSixMultiplier(Canvas canvas, ForestDragMotion.SixMultiplier motion, String caption,
                                       float x, float y, float artScale) {
            if (motion == null || motion.alpha <= 0 || motion.scale <= 0) return;
            int saved = canvas.save();
            canvas.translate(x, y);
            canvas.rotate((float) Math.toDegrees(motion.rotation));
            float scale = motion.scale * side / 128 * artScale;
            canvas.scale(scale, scale);
            float alpha = motion.alpha;
            badge.setStyle(Paint.Style.FILL);
            badge.setColor(0xffab806e);
            badge.setAlpha(Math.round(255 * alpha));
            canvas.drawCircle(0, 0, 35.84f, badge);
            badge.setStyle(Paint.Style.STROKE);
            badge.setColor(0xfffaede0);
            badge.setStrokeWidth(3);
            badge.setAlpha(Math.round(51 * alpha));
            canvas.drawCircle(0, 0, 38.71f, badge);
            badge.setStrokeWidth(1.4f);
            badge.setAlpha(Math.round(230 * alpha));
            canvas.drawCircle(0, 0, 35.84f, badge);
            badge.setTextSize(33);
            float baseline = -(badge.ascent() + badge.descent()) / 2;
            badge.setStrokeWidth(2);
            badge.setColor(0xff8f6959);
            badge.setAlpha(Math.round(255 * alpha));
            canvas.drawText(caption, 0, baseline, badge);
            badge.setStyle(Paint.Style.FILL);
            badge.setColor(Color.WHITE);
            badge.setAlpha(Math.round(255 * alpha));
            canvas.drawText(caption, 0, baseline, badge);
            canvas.restoreToCount(saved);
        }

        private void drawDeliveryReward(Canvas canvas, double time, float alpha, boolean faceLeft) {
            brush.setColor(Color.WHITE);
            brush.setAlpha(Math.round(alpha * 255));
            if (wildArtwork.drawDelivery(canvas, brush, deliveryArtwork, deliveryArchetype, side, time,
                    faceLeft && deliveryArtwork.equals("bee"))) return;
            if (deliveryArtwork.equals("bee")) {
                drawDeliverySprite(canvas, deliveryBee, 0, 0, side, side, .5f, 1, 1, 0, alpha);
            } else {
                canvas.drawBitmap(holder, null, rect, brush);
            }
        }

        private void drawFace(Canvas canvas, Face tile, float x, float y, float rotation, float zoom, float alpha) {
            drawFace(canvas, tile, x, y, rotation, zoom, zoom, alpha);
        }

        private void drawFace(Canvas canvas, Face tile, float x, float y, float rotation,
                              float zoomX, float zoomY, float alpha) {
            float tileOpacity = tile.locked() && tile.value() == 0 && !tile.special()
                    ? Math.min(.25f, tile.opacity()) : tile.opacity();
            alpha = Math.min(alpha, tileOpacity);
            if (zoomX <= 0 || zoomY <= 0 || alpha <= 0) return;
            BoardStarHalo halo = starHalos.get(tile.id());
            if (halo != null && ready && tile.plainStar()) {
                boolean donor = tile == dragging || tile == returning;
                halo.capture(starHaloSerial, donor ? dragX : x, donor ? dragY : y, rotation,
                        donor ? donorScaleX * zoomX : zoomX, donor ? donorScaleY * zoomY : zoomY, alpha);
            }
            int saved = canvas.save();
            canvas.translate(x, y);
            canvas.rotate(rotation);
            canvas.scale(zoomX, zoomY);
            brush.setColor(Color.WHITE);
            brush.setAlpha(Math.round(alpha * 255));
            int face = tile.locked() ? 0 : tile.value();
            if (tile.special()) {
                boolean moving = tile == dragging || tile == returning;
                boolean left = tile.variant().equals("bee")
                        && (moving ? dragX > getWidth() * .5f : (tile.grain() & 1) == 1);
                if (tile.variant().equals("kanta")) left = centerX(tile.col()) <= getWidth() * .5f;
                boolean animate = ready && ValueAnimator.areAnimatorsEnabled();
                double time = moving ? movingWildSeconds : wildSeconds;
                if (animate && !moving && "coconut".equals(tile.variant()) && wildArtwork.needsFrame(tile.artwork())) {
                    time = wildSeconds - coconutIdleStarts.computeIfAbsent(tile.id(), unused -> wildSeconds);
                }
                BoardMagnetShimmerMotion shimmer = magnetShimmers.get(tile.id());
                boolean painted = "honey".equals(tile.variant())
                        ? wildArtwork.drawBoardHoney(canvas, brush, side, animate, honeyIdles.get(tile.id()))
                        : wildArtwork.drawBoard(canvas, brush, tile.id(), tile.artwork(), tile.archetype(), side, time,
                                animate, moving, left, tile.grain(), shimmer != null ? shimmer.local() : -1);
                if (!painted) {
                    canvas.drawBitmap(holder, null, rect, brush);
                }
            } else if (face == 0) {
                canvas.drawBitmap(holder, null, rect, brush);
            } else if (face <= 6 && classicDice) {
                canvas.drawBitmap(holder, null, rect, brush);
                drawClassicPips(canvas, face, alpha);
            } else if (face <= 6) {
                for (int layer = Math.min(3, tile.stackDepth() - 1); layer > 0; layer--) {
                    int slab = canvas.save();
                    float dx = layer == 1 ? -9 : layer == 2 ? 7 : -5;
                    canvas.translate(dx * side / 128, layer * 13 * side / 128);
                    float angle = (layer == 1 ? .22f : layer == 2 ? -.245f : .19f) * tile.stackAngle();
                    canvas.rotate((float) Math.toDegrees(angle));
                    float tuck = 1 / (1 + .75f * ((float) (Math.abs(Math.cos(angle)) + Math.abs(Math.sin(angle))) - 1));
                    drawWood(canvas, face, tile.grain(), (136 - layer * 3) * tuck, true);
                    canvas.restoreToCount(slab);
                }
                if (tile.stackDepth() > 1) {
                    canvas.translate(Math.copySign(3, tile.stackAngle()) * side / 128, -2 * side / 128);
                    canvas.rotate(-4 * tile.stackAngle());
                    canvas.scale(1, .97f);
                }
                drawWood(canvas, face, tile.grain(), 136, false);
            }
            if (isPaintedTarget(tile) && hoverAlpha > 0) drawTargetOutline(canvas, alpha);
            canvas.restoreToCount(saved);
        }

        private boolean isPaintedTarget(Face tile) {
            return paintedTarget != null && paintedTarget.id().equals(tile.id());
        }

        private void drawTargetOutline(Canvas canvas, float alpha) {
            float scale = side / 128;
            float edge = side / 2 - 3 * scale;
            targetBounds.set(-edge, -edge, edge, edge);
            targetOutline.setStrokeWidth(10 * scale);
            targetOutline.setAlpha(Math.round(43 * hoverAlpha * alpha));
            canvas.drawRoundRect(targetBounds, 33 * scale, 33 * scale, targetOutline);
        }

        private void drawClassicPips(Canvas canvas, int face, float alpha) {
            effects.setColor(0xff90644b);
            effects.setAlpha(Math.round(alpha * 255));
            float offset = .205f * side;
            float radius = .058f * side;
            if ((face & 1) != 0) canvas.drawCircle(0, 0, radius, effects);
            if (face >= 2) {
                canvas.drawCircle(-offset, -offset, radius, effects);
                canvas.drawCircle(offset, offset, radius, effects);
            }
            if (face >= 4) {
                canvas.drawCircle(offset, -offset, radius, effects);
                canvas.drawCircle(-offset, offset, radius, effects);
            }
            if (face == 6) {
                canvas.drawCircle(-offset, 0, radius, effects);
                canvas.drawCircle(offset, 0, radius, effects);
            }
        }

        private void drawWood(Canvas canvas, int value, int grain, float extent, boolean lower) {
            int x = grain * 152, y = (value - 1 + (lower ? 6 : 0)) * 152;
            woodSource.set(x, y, x + 152, y + 152);
            float visibleWidth = value == 3 ? 127 : value == 5 ? 126 : 128;
            float visibleHeight = switch (value) {
                case 2, 3 -> 125.75f;
                case 4, 6 -> 126.25f;
                case 5 -> 125.5f;
                default -> 128;
            };
            float halfWidth = extent * side * 64 / (123 * visibleWidth);
            float halfHeight = extent * side * 64 / (129 * visibleHeight);
            woodTarget.set(-halfWidth, -halfHeight, halfWidth, halfHeight);
            canvas.drawBitmap(wood, woodSource, woodTarget, brush);
        }

        private ClearedBoardDeparture.Cell[] clearedCells;
        private float clearedAge;

        void paintClearedExit(ClearedBoardDeparture.Cell[] plan, float seconds) {
            clearedCells = plan;
            clearedAge = seconds;
            invalidate();
        }

        private void drawClearedCells(Canvas canvas) {
            java.util.Arrays.fill(occupied, false);
            for (Face tile : cells) {
                int index = tile.row() * columns + tile.col();
                occupied[index] = true;
                var cell = clearedCells[index];
                drawFace(canvas, tile, centerX(tile.col()), centerY(tile.row()), 0,
                        cell.scale(clearedAge), cell.alpha(clearedAge));
            }
            for (int index = 0; index < occupied.length; index++) {
                if (occupied[index]) continue;
                var cell = clearedCells[index];
                float alpha = cell.alpha(clearedAge);
                if (alpha <= 0) continue;
                float half = side / 2 * cell.scale(clearedAge);
                float x = centerX(index % columns), y = centerY(index / columns);
                effectBounds.set(x - half, y - half, x + half, y + half);
                brush.setAlpha(Math.round(255 * alpha));
                canvas.drawBitmap(ghost, null, effectBounds, brush);
            }
            brush.setAlpha(255);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            starHaloSerial++;
            if (clearedCells != null) {
                drawClearedCells(canvas);
                return;
            }
            long now = SystemClock.uptimeMillis();
            long refillTime = refillPausedAt == 0 ? now : refillPausedAt;
            boolean foreground = exitConfirmation == null && historySheet == null && backpackSheet == null
                    && hasWindowFocus() && isShown()
                    && ValueAnimator.areAnimatorsEnabled();
            if (!ValueAnimator.areAnimatorsEnabled()) {
                ordinaryRefills.clear();
                wildRefills.clear();
                wildBursts.clear();
            }
            if (foreground) {
                for (WildArrival entry : wildRefills.values()) entry.motion().paint(refillTime);
                for (Refill entry : ordinaryRefills.values()) entry.motion().paint(refillTime);
            }
            wildFrameActive = foreground && ready && acknowledged && backpackSheet == null && terminalKind == null;
            // Board feedback owns contact geometry. Visible Special artwork
            // keeps its idle phase while a stack or Merge 6 is resolving.
            if (wildFrameActive) {
                double step = lastWildFrame > 0 ? Math.min(100, now - lastWildFrame) / 1000.0 : 0;
                if (dragging != null || returning != null) movingWildSeconds += step;
                wildSeconds += step;
                String heldId = dragging == null ? null : dragging.id();
                for (var entry : honeyIdles.entrySet()) {
                    BoardHoneyIdleMotion honey = entry.getValue();
                    honey.setDragging(entry.getKey().equals(heldId));
                    honey.advance(step);
                }
                for (BoardMagnetShimmerMotion shimmer : magnetShimmers.values()) shimmer.advance(step);
                lastWildFrame = now;
            } else {
                lastWildFrame = 0;
            }
            java.util.Arrays.fill(occupied, false);
            for (Face tile : cells) occupied[tile.row() * columns + tile.col()] = true;
            if (consumedPullDonor != null) {
                occupied[consumedPullDonor.row() * columns + consumedPullDonor.col()] = false;
            }
            brush.setAlpha(255);
            float halfTile = side / 2;
            for (int index = 0; index < occupied.length; index++) {
                if (occupied[index]) continue;
                float cx = centerX(index % columns), cy = centerY(index / columns);
                effectBounds.set(cx - halfTile, cy - halfTile, cx + halfTile, cy + halfTile);
                canvas.drawBitmap(ghost, null, effectBounds, brush);
            }
            boolean trailActive = foreground && trail.draw(canvas, now);
            if (!mergeSix) drawSmoke(canvas);
            boolean liveWild = false;
            boolean bouncing = idleBounce != null && now - idleStarted <= 520;
            for (int paintIndex = 0; paintIndex < facePaintOrder.size(); paintIndex++) {
                int i = facePaintOrder.get(paintIndex);
                Face tile = cells.get(i);
                if (consumedPullDonor != null && tile.id().equals(consumedPullDonor.id())) continue;
                if (contactReceiver != null && tile.col() == impactColumn && tile.row() == impactRow) continue;
                if ((dragging != null && tile.id().equals(dragging.id()))
                        || (returning != null && tile.id().equals(returning.id()))) continue;
                int offset = (tile.row() * columns + tile.col()) * 5;
                float zoom = poses[offset + 3];
                // Entry poses describe the original cell occupant. After admission,
                // the live face owns opacity, including a full-opacity numbered refill.
                float alpha = focusCaptured ? focusedAlpha[i] : ready ? 1f : poses[offset + 4];
                boolean impacted = tile.col() == impactColumn && tile.row() == impactRow && contactProjected;
                boolean highlighted = isPaintedTarget(tile);
                float x = centerX(tile.col()) + poses[offset] * side / 128 + (highlighted ? pullX : 0);
                float y = centerY(tile.row()) + poses[offset + 1] * side / 128 + (highlighted ? pullY : 0);
                var reaction = blast.get(tile.id());
                if (reaction != null) {
                    float wave = reaction.amount(effectTime - ForestDragMotion.CONTACT);
                    x += wave * reaction.dx();
                    y += wave * reaction.dy();
                }
                if (foreground && activeDirectFinale != null && activeDirectFinale.isBottle()) {
                    var bottleReaction = activeDirectFinale.bottleReaction(tile.id());
                    if (bottleReaction != null) {
                        float wave = bottleReaction.heldAmount((float) directFinaleSeconds * 1000,
                                activeDirectFinale.bottleReturnAt());
                        x += wave * bottleReaction.dx();
                        y += wave * bottleReaction.dy();
                    }
                }
                if (foreground && activeDirectFinale != null && activeDirectFinale.usesBloobBoardReaction()) {
                    activeDirectFinale.sampleBloobBoardReaction(tile.id(), directFinaleSeconds, bloobReactionOffset);
                    x += bloobReactionOffset[0];
                    y += bloobReactionOffset[1];
                }
                float impactAge = effectTime - paintedContactTime;
                var tntReaction = coreTntBlast.get(tile.id());
                if (tntReaction != null && contactProjected) {
                    float wave = "flower".equals(contactWildVariant)
                            ? tntReaction.amount(impactAge - tntFinaleStart, 1)
                            : tntReaction.amount(impactAge - tntFinaleStart);
                    x += wave * tntReaction.dx();
                    y += wave * tntReaction.dy();
                }
                var neighbor = stackNeighbors.get(tile.id());
                if (neighbor != null && contactProjected) {
                    float bump = neighbor.amount(impactAge);
                    x += neighbor.x() * bump;
                    y += neighbor.y() * bump;
                }
                var pull = contactPainted ? null : magnetPulls.get(tile.id());
                float innerRotation = poses[offset + 2];
                WildArrival wild = wildRefills.get(tile.id());
                if (wild != null) {
                    ForestWildRefill motion = wild.motion();
                    float scale = motion.scale();
                    if (!paintsSharedTntBonusParticles()) drawRefillImpact(canvas, x, y, motion.impact());
                    Face previous = wild.previous();
                    if (scale <= 0) {
                        boolean keepPrevious = previous != null && (!motion.started() || previous.locked());
                        if (keepPrevious) {
                            drawFace(canvas, previous, x, y, innerRotation, zoom, previous.locked() ? .25f : alpha);
                        } else {
                            brush.setColor(Color.WHITE);
                            brush.setAlpha(255);
                            effectBounds.set(x - halfTile, y - halfTile, x + halfTile, y + halfTile);
                            canvas.drawBitmap(ghost, null, effectBounds, brush);
                        }
                        continue;
                    }
                    zoom *= scale;
                    innerRotation += motion.rotation(tile.stackAngle() < 0 ? -1 : 1);
                }
                Refill refill = ordinaryRefills.get(tile.id());
                if (refill != null) {
                    if (refill.motion.scale() <= 0) {
                        brush.setColor(Color.WHITE);
                        brush.setAlpha(refill.wasLocked ? 64 : 255);
                        int saved = canvas.save();
                        canvas.translate(x, y);
                        canvas.rotate(refill.wasLocked ? innerRotation : 0);
                        canvas.drawBitmap(refill.wasLocked ? holder : ghost, null, rect, brush);
                        canvas.restoreToCount(saved);
                        continue;
                    }
                    zoom *= refill.motion.scale();
                    innerRotation += refill.motion.rotation(refill.direction);
                }
                if (pull != null) {
                    var pose = pull.sample(effectTime - ForestDragMotion.CONTACT);
                    if (fixture != 1 || tile.special()) zoom *= pose.scale();
                    float radius = side * zoom / 2;
                    x = pose.x() + ForestDragMotion.MagnetImpact.pivotX(pose.angle(), radius);
                    y = pose.y() + ForestDragMotion.MagnetImpact.pivotY(pose.angle(), radius);
                    innerRotation += pose.angle();
                    if (pose.converged()) continue;
                }
                liveWild |= tile.special() && wildArtwork.needsFrame(tile.artwork()) && zoom > 0 && alpha > 0;
                if (impacted && stackImpact != null) {
                    int saved = canvas.save();
                    canvas.scale(stackImpact.scale(impactAge, true), stackImpact.scale(impactAge, false), x, y);
                    float click = stackAngle * (1 - ForestDragMotion.backOut(impactAge / stackAngleDuration, 2.3f));
                    drawFace(canvas, tile, x, y, innerRotation + click, zoom, alpha);
                    canvas.restoreToCount(saved);
                } else if (bouncing && tile.id().equals(idleTile)) {
                    var bounce = idleBounce.sample(now - idleStarted);
                    int saved = canvas.save();
                    canvas.scale(bounce.x(), bounce.y(), x, y);
                    drawFace(canvas, tile, x, y, innerRotation + bounce.rotation(), zoom, alpha);
                    canvas.restoreToCount(saved);
                } else {
                    drawFace(canvas, tile, x, y, innerRotation, zoom * (highlighted ? pullScale : 1), alpha);
                }
            }
            if (ordinarySixTarget != null) {
                boolean showHero = !ordinarySixFinal && (contactReceiver != null
                        || retainOrdinarySixAtContact
                                && effectTime - paintedContactTime < ForestDragMotion.SIX_DESTINATION_CLEANUP);
                if (showHero) {
                    Face face = effectTime == 0 && contactReceiver != null ? contactReceiver : ordinarySixTarget;
                    boolean highlighted = isPaintedTarget(face);
                    float scale = ForestDragMotion.sixHeroScale(effectTime);
                    drawFace(canvas, face, centerX(impactColumn) + (highlighted ? pullX : 0),
                            centerY(impactRow) + (highlighted ? pullY : 0), 0,
                            scale * (highlighted ? pullScale : 1), 1);
                }
            } else if (contactReceiver != null
                    && !(magnetContactShaken && !contactPainted && "bottle".equals(contactReceiver.variant()))) {
                WildArrival wild = wildRefills.get(contactReceiver.id());
                float scale = wild == null ? 1 : wild.motion().scale();
                float tilt = wild == null ? 0 : wild.motion().rotation(contactReceiver.stackAngle() < 0 ? -1 : 1);
                boolean highlighted = isPaintedTarget(contactReceiver);
                float x = centerX(impactColumn) + (highlighted ? pullX : 0);
                float y = centerY(impactRow) + (highlighted ? pullY : 0);
                float zoom = scale * (highlighted ? pullScale : 1);
                if (magnetContactShaken && !contactPainted && !magnetPulls.isEmpty()) {
                    var impact = ForestDragMotion.MagnetImpact.sample(effectTime - ForestDragMotion.CONTACT);
                    float radius = side * zoom / 2;
                    drawFace(canvas, contactReceiver, x + ForestDragMotion.MagnetImpact.pivotX(impact.degrees(), radius),
                            y + ForestDragMotion.MagnetImpact.pivotY(impact.degrees(), radius), tilt + impact.degrees(),
                            zoom * impact.x(), zoom * impact.y(), 1);
                } else {
                    drawFace(canvas, contactReceiver, x, y, tilt, zoom, 1);
                }
            }
            Face overlay = dragging != null ? dragging : returning;
            if (overlay != null) {
                int saved = canvas.save();
                canvas.translate(dragX, dragY);
                canvas.scale(donorScaleX, donorScaleY);
                drawFace(canvas, overlay, 0, 0, donorRotation, 1, 1);
                canvas.restoreToCount(saved);
            }
            if (mergeSix) {
                drawShards(canvas);
                drawSmoke(canvas);
                drawSixMultiplier(canvas);
            }
            drawWildBursts(canvas, refillTime);
            drawHint(canvas);
            boolean carriedWildMoving = overlay != null && overlay.special() && wildArtwork.needsFrame(overlay.artwork());
            if (!ordinaryRefills.isEmpty()) {
                ordinaryRefills.values().removeIf(refill -> refill.motion.done());
            }
            wildRefills.values().removeIf(entry -> entry.motion().done());
            if (foreground && mergeSix && contactProjected && feedbackOwnsMove
                    && !ordinaryRefills.isEmpty() && ordinaryRefillsPainted()) {
                removeCallbacks(settlePaintedRefills);
                post(settlePaintedRefills);
            }
            if (foreground && (trailActive || bouncing || !ordinaryRefills.isEmpty() || !wildRefills.isEmpty()
                    || !wildBursts.isEmpty()
                    || wildFrameActive && (liveWild || carriedWildMoving))) {
                postInvalidateOnAnimation();
                if (wildFrameActive && !starHalos.isEmpty()) ForestStageView.this.postInvalidateOnAnimation();
            }
            if (onCoveredBoardPaint != null && bound) {
                Runnable receipt = onCoveredBoardPaint;
                onCoveredBoardPaint = null;
                post(() -> {
                    if (isAttachedToWindow()) receipt.run();
                });
            }
            if (awaitingPaint && bound && hasWindowFocus()) {
                painted = true;
                removeCallbacks(admitObjective);
                post(admitObjective);
            }
        }
    }
}
