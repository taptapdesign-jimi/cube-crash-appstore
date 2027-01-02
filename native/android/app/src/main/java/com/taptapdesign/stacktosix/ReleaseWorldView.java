package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import static com.taptapdesign.stacktosix.JourneyStageCardMotion.*;

@SuppressLint("ViewConstructor")
final class ReleaseWorldView extends FrameLayout {
    private final FrameLayout scene;
    private final ReleaseNavigationHeader header;
    private final ScrollView scroll;
    private final int world;
    private final ExecutorService preparation = Executors.newSingleThreadExecutor();
    private Future<?> pending;
    private int generation;
    private final java.util.function.IntConsumer openStage;
    private final String saveDirectory;
    private final int returnBoard;
    private int scrollRestore;
    private JourneyStageCardView cardOverlay;
    private View residentCard;
    private WorldUnitMotion landingUnit;
    private JourneyLandingSmoke landingSmoke;
    private ValueAnimator landingClock;
    private ValueAnimator impactClock;
    private boolean returningStageCard;
    private JourneyStageCardView.Materials cardMaterials;
    private Future<?> cardArtworkTask;
    private List<WorldUnitMotion> units = Collections.emptyList();
    private boolean sceneReady;
    private boolean presented;
    private boolean entryComplete;
    private int firstPlayBoard;
    private ImageView firstPlayCard;
    private final List<SpotlightPart> firstPlayParts = new ArrayList<>();
    private FrameLayout firstPlaySpotlight;
    private FirstPlayCardCue firstPlayCue;
    private record SpotlightPart(View view, int index) {}

    private boolean returnReminderPending;
    private ReturnArtwork returnArtwork;
    private ImageView returnReminderSource;
    private WorldCardReturnReminder returnReminder;
    private ValueAnimator returnReminderClock;

    private record ReturnArtwork(WorldUnitMotion unit, ImageView resident, Bitmap front, Bitmap back) {}
    private android.view.ViewTreeObserver.OnPreDrawListener layoutReceipt;
    private boolean exiting;
    private boolean interruptedEntry;
    private Runnable onReady;

    private boolean idleRequested;
    private boolean idlePaused;
    private ValueAnimator idleClock;
    private WorldAmbient ambient;
    private final java.util.BitSet idleVisible = new java.util.BitSet();

    void setIdle(boolean active) {
        header.setBackpackAlertActive(active);
        idlePaused = false;
        idleRequested = active && android.animation.ValueAnimator.areAnimatorsEnabled();
        if (!idleRequested) {
            if (ambient != null && (world != 1 || !ValueAnimator.areAnimatorsEnabled())) ambient.park();
            header.resetBackpackIdle();
            if (idleClock != null) {
                idleClock.cancel();
                idleClock = null;
                for (WorldUnitMotion unit : units) unit.resetIdle(exiting, ValueAnimator.areAnimatorsEnabled());
            }
            idleVisible.clear();
        } else {
            startIdleIfReady();
            if (impactClock != null && impactClock.isPaused()) impactClock.resume();
            if (landingClock != null && landingClock.isPaused()) landingClock.resume();
            if (cardOverlay != null) cardOverlay.resumeMotion();
            if (hasWindowFocus() && returnReminderClock != null && returnReminderClock.isPaused()) {
                returnReminderClock.resume();
            }
            startReturnReminderIfReady();
        }
    }

    void pauseIdle() {
        header.setBackpackAlertActive(false);
        idlePaused = true;
        if (ambient != null) ambient.park();
        header.resetBackpackIdle();
        if (idleClock != null) idleClock.pause();
        if (impactClock != null) impactClock.pause();
        if (landingClock != null) landingClock.pause();
        if (cardOverlay != null) cardOverlay.pauseMotion();
        if (returnReminderClock != null) returnReminderClock.pause();
    }

    private void startIdleIfReady() {
        if (!idleRequested || idlePaused || !sceneReady || !presented || exiting
                || cardOverlay != null && !returningStageCard
                || units.isEmpty()) return;
        if (idleClock != null) {
            if (idleClock.isPaused()) idleClock.resume();
            return;
        }
        idleClock = ReleaseMotion.idleClock(3150, clock -> {
            int top = scroll.getScrollY();
            int bottom = top + scroll.getHeight();
            long playTime = clock.getCurrentPlayTime();
            if (entryComplete && !exiting && cardOverlay == null && hasWindowFocus()) {
                header.paintBackpackIdle(playTime);
            }
            if (ambient != null && entryComplete && sceneReady && !exiting && isShown()
                    && (cardOverlay == null || returningStageCard) && hasWindowFocus()) {
                ambient.advance(playTime, top, bottom, preparation);
            }
            if (firstPlayCue != null) firstPlayCue.invalidate();
            double elapsed = playTime / 1000.0;
            float scale = getWidth() / 390f;
            for (int i = 0; i < units.size(); i++) {
                WorldUnitMotion unit = units.get(i);
                boolean visible = unit.visualBounds.bottom > top && unit.visualBounds.top < bottom;
                if (visible) unit.paintIdle(i, elapsed, scale,
                        entryComplete && !exiting && cardOverlay == null && hasWindowFocus());
                else if (idleVisible.get(i)) unit.resetIdle();
                idleVisible.set(i, visible);
            }
        });
        idleClock.start();
    }

    void whenSceneReady(Runnable callback) {
        if (sceneReady) {
            callback.run();
        } else {
            onReady = callback;
        }
    }

    void captureStageExitPose(boolean interruptEntry) {
        interruptedEntry = interruptEntry;
    }

    void beginExit(boolean interruptEntry) {
        exiting = true;
        retireFirstPlaySpotlight();
        header.resetBackpackIdle();
        retireReturnReminder();
        stopImpact();
        stopResidentLanding();
        interruptedEntry = interruptEntry;
        generation++;
        onReady = null;
        cancelLayoutReceipt();
        if (pending != null) {
            pending.cancel(true);
        }
    }

    void revealPreparedScene() {
        if (!sceneReady || presented || exiting) return;
        presented = true;
        scroll.setVisibility(VISIBLE);
        header.setVisibility(VISIBLE);
        startIdleIfReady();
    }

    void completeEntry() {
        entryComplete = true;
        showFirstPlaySpotlight();
        startReturnReminderIfReady();
    }

    boolean isEntryComplete() {
        return entryComplete && sceneReady && presented && !exiting;
    }

    boolean acceptFirstPlayCard(int board) {
        if (board != firstPlayBoard) return false;
        if (firstPlayCue != null) firstPlayCue.dismiss(this::retireFirstPlaySpotlight);
        return true;
    }

    private void showFirstPlaySpotlight() {
        if (!presented || exiting || firstPlayCard == null || firstPlaySpotlight != null) return;
        firstPlaySpotlight = new FrameLayout(getContext());
        firstPlaySpotlight.setClipChildren(false);
        firstPlaySpotlight.setClipToPadding(false);
        firstPlaySpotlight.setClickable(true);
        var shade = new View(getContext());
        shade.setBackgroundColor(0x80dcb7a3);
        firstPlaySpotlight.addView(shade, new LayoutParams(-1, -1));
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            scroll.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                    dp(4), dp(4), android.graphics.Shader.TileMode.CLAMP));
        }
        scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int scrollTop = scroll.getScrollY();
        for (SpotlightPart part : firstPlayParts) {
            View view = part.view();
            LayoutParams params = new LayoutParams((LayoutParams) view.getLayoutParams());
            params.topMargin -= scrollTop;
            scene.removeView(view);
            firstPlaySpotlight.addView(view, params);
        }
        firstPlayCue = new FirstPlayCardCue(getContext(), firstPlayCard);
        firstPlaySpotlight.addView(firstPlayCue, new LayoutParams(-1, -1));
        addView(firstPlaySpotlight, new LayoutParams(-1, -1));
        header.bringToFront();
        firstPlayCue.enter(shade);
    }

    private void retireFirstPlaySpotlight() {
        if (firstPlaySpotlight == null) return;
        firstPlayCue.retire();
        int scrollTop = scroll.getScrollY();
        for (SpotlightPart part : firstPlayParts) {
            View view = part.view();
            LayoutParams params = new LayoutParams((LayoutParams) view.getLayoutParams());
            params.topMargin += scrollTop;
            firstPlaySpotlight.removeView(view);
            scene.addView(view, part.index(), params);
        }
        removeView(firstPlaySpotlight);
        scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (android.os.Build.VERSION.SDK_INT >= 31) scroll.setRenderEffect(null);
        firstPlayCue = null;
        firstPlaySpotlight = null;
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (firstPlayCue != null) firstPlayCue.setForeground(focused);
        if (!focused) {
            if (ambient != null) ambient.park();
            header.resetBackpackIdle();
            for (WorldUnitMotion worldUnit : units) worldUnit.resetStars();
        }
        if (returnReminderClock != null) {
            if (!focused) returnReminderClock.pause();
            else if (!idlePaused && returnReminderClock.isPaused()) returnReminderClock.resume();
        }
        if (landingClock != null) {
            if (!focused) landingClock.pause();
            else if (!idlePaused && landingClock.isPaused()) landingClock.resume();
        }
        if (focused) startReturnReminderIfReady();
    }

    private void startReturnReminderIfReady() {
        if (!returnReminderPending || !entryComplete || !sceneReady || !presented || exiting
                || idlePaused || !hasWindowFocus() || !isAttachedToWindow()) return;
        returnReminderPending = false;
        ReturnArtwork artwork = returnArtwork;
        returnArtwork = null;
        if (artwork == null || !ValueAnimator.areAnimatorsEnabled()) return;
        Rect viewport = new Rect(0, scroll.getScrollY(), scroll.getWidth(),
                scroll.getScrollY() + scroll.getHeight());
        if (!Rect.intersects(viewport, artwork.unit().frame)) return;
        ImageView source = artwork.resident();
        RectF origin = new RectF(source.getLeft(), source.getTop(), source.getRight(), source.getBottom());
        if (origin.isEmpty()) return;
        boolean compact = getHeight() <= dp(700);
        float heroWidth = Math.min(getWidth() - dp(compact ? 82 : 64), dp(compact ? 330 : 390));
        float width = mix(origin.width(), heroWidth, .30f);
        float height = origin.height() * width / origin.width();
        float centerX = mix(origin.centerX(), getWidth() / 2f, .30f);
        float centerY = mix(origin.centerY(), viewport.exactCenterY(), .30f);
        RectF apex = new RectF(centerX - width / 2, centerY - height / 2,
                centerX + width / 2, centerY + height / 2);
        WorldCardReturnReminder reminder = new WorldCardReturnReminder(
                getContext(), source, artwork.front(), artwork.back(), origin, apex);
        RectF effectBounds = new RectF(origin);
        effectBounds.union(apex);
        float padding = Math.max(dp(50), height * .30f);
        effectBounds.inset(-padding, -padding);
        LayoutParams params = new LayoutParams((int) Math.ceil(effectBounds.width()),
                (int) Math.ceil(effectBounds.height()), Gravity.TOP | Gravity.LEFT);
        params.leftMargin = (int) Math.floor(effectBounds.left);
        params.topMargin = (int) Math.floor(effectBounds.top);
        scene.addView(reminder, params);
        source.setVisibility(INVISIBLE);
        returnReminder = reminder;
        returnReminderSource = source;
        ValueAnimator clock = ValueAnimator.ofFloat(0, WorldCardReturnReminder.DURATION_MS);
        clock.setDuration(WorldCardReturnReminder.DURATION_MS);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(animation -> reminder.paint((float) animation.getAnimatedValue()));
        clock.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (returnReminderClock != animation) return;
                retireReturnReminder();
                playReminderSmoke(source);
            }
        });
        returnReminderClock = clock;
        AndroidGameAudio.cue(reminder, "flip");
        clock.start();
    }

    private void playReminderSmoke(ImageView source) {
        float scale = getWidth() / 390f;
        JourneyLandingSmoke smoke = new JourneyLandingSmoke(getContext(),
                source.getWidth(), source.getHeight(), scale, false);
        landingSmoke = smoke;
        LayoutParams frame = new LayoutParams(source.getWidth() + 2 * smoke.bleed,
                source.getHeight() + 2 * smoke.bleed, Gravity.TOP | Gravity.LEFT);
        frame.leftMargin = source.getLeft() - smoke.bleed;
        frame.topMargin = source.getTop() - smoke.bleed;
        scene.addView(smoke, scene.indexOfChild(source), frame);
        ValueAnimator next = ValueAnimator.ofFloat(0, JourneyLandingSmoke.REMINDER_DURATION_MS);
        landingClock = next;
        next.setInterpolator(new LinearInterpolator());
        next.setDuration(JourneyLandingSmoke.REMINDER_DURATION_MS);
        next.addUpdateListener(value -> smoke.paint((float) value.getAnimatedValue(), source.getTranslationY()));
        next.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (landingClock == animation) stopResidentLanding();
            }
        });
        next.start();
    }

    private void retireReturnReminder() {
        returnReminderPending = false;
        returnArtwork = null;
        ValueAnimator clock = returnReminderClock;
        returnReminderClock = null;
        if (clock != null) clock.cancel();
        if (returnReminder != null) {
            AndroidGameAudio audio = AndroidGameAudio.from(returnReminder);
            if (audio != null) audio.stopOwner(returnReminder);
            scene.removeView(returnReminder);
        }
        if (returnReminderSource != null) returnReminderSource.setVisibility(VISIBLE);
        returnReminder = null;
        returnReminderSource = null;
    }

    private void cancelLayoutReceipt() {
        if (layoutReceipt == null) return;
        getViewTreeObserver().removeOnPreDrawListener(layoutReceipt);
        layoutReceipt = null;
    }

    private void awaitSceneLayout(int request) {
        cancelLayoutReceipt();
        layoutReceipt = () -> {
            cancelLayoutReceipt();
            if (request == generation && !exiting && isAttachedToWindow()) {
                scroll.scrollTo(0, scrollRestore);
                finishPreparation();
            }
            return true;
        };
        getViewTreeObserver().addOnPreDrawListener(layoutReceipt);
    }

    private void finishPreparation() {
        sceneReady = true;
        Runnable callback = onReady;
        onReady = null;
        if (callback != null) {
            callback.run();
        }
        startIdleIfReady();
        if (entryComplete) showFirstPlaySpotlight();
        startReturnReminderIfReady();
    }

    ReleaseWorldView(Context context, int world, int backLabel, Runnable back,
                     java.util.function.IntConsumer openStage, String saveDirectory, int returnBoard,
                     int scrollRestore, Runnable openCollection) {
        super(context);
        this.world = world;
        this.openStage = openStage;
        this.saveDirectory = saveDirectory;
        this.returnBoard = returnBoard;
        returnReminderPending = returnBoard > 0;
        this.scrollRestore = scrollRestore;
        // A second pointer cannot start a map gesture during a header Back stream.
        setMotionEventSplittingEnabled(false);
        setBackgroundColor(Color.rgb(243, 238, 232));

        addView(AppPaperSurface.textureOnly(context, .60f), new LayoutParams(-1, -1));

        scroll = new ScrollView(context);
        scroll.setVisibility(INVISIBLE);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        scene = new FrameLayout(context);
        scroll.addView(scene);

        int title = world == 1 ? R.string.forest_title
                : world == 2 ? R.string.beach_title : R.string.area55_title;
        header = new ReleaseNavigationHeader(context, title, backLabel, back,
                openCollection == null ? 0 : R.drawable.nav_journey, R.string.backpack, openCollection);
        header.setVisibility(INVISIBLE);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, header.paintedHeight()));
    }

    List<Animator> motion(boolean entering, boolean reduced, long handoff) {
        // The title can yield to the shared top-to-top timing, but must
        // never lead the first map layer out of the readiness bridge.
        long[] entryDelays = WorldUnitMotion.enterDelays(units, reduced);
        long entryDelay = entering && entryDelays.length > 0 ? entryDelays[0] : 0;
        List<Animator> tracks = header.motion(entering, reduced, Math.max(handoff, entryDelay));
        if (!entering && !reduced && world == 1 && ambient != null) ambient.fadeOut(tracks);
        if (units.isEmpty()) {
            return tracks;
        }
        float density = getResources().getDisplayMetrics().density;
        int margin = Math.round(220 * density);
        int top = scroll.getScrollY();
        Rect visible = new Rect(0, top - margin, getWidth(), top + getHeight() + margin);
        List<Integer> targets = new ArrayList<>();
        targets.add(0);
        for (int i = 1; i < units.size(); i++) {
            if (Rect.intersects(visible, units.get(i).visualBounds)) {
                targets.add(i);
            }
        }
        double stagger = targets.size() == 1 ? 0
                : Math.min(30, (reduced ? 60.0 : 130.0) / (targets.size() - 1));
        long unitEnd = 0;
        for (int rank = 0; rank < targets.size(); rank++) {
            int index = targets.get(entering || rank == 0 ? rank : targets.size() - rank);
            long delay = entering ? entryDelays[index] : Math.round(rank * stagger);
            ValueAnimator unit = units.get(index).animate(entering, reduced, index == 0, delay, density,
                    interruptedEntry);
            unitEnd = Math.max(unitEnd, unit.getStartDelay() + unit.getDuration());
            tracks.add(unit);
        }
        if (entering && firstPlayCard != null) {
            ValueAnimator cue = ValueAnimator.ofFloat(0, 1);
            cue.setDuration(1);
            cue.setStartDelay(Math.max(0, unitEnd - 600));
            cue.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationStart(Animator animation) {
                    showFirstPlaySpotlight();
                }
            });
            tracks.add(cue);
        }
        return tracks;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (exiting || width <= 0 || height <= 0) {
            return;
        }
        retireFirstPlaySpotlight();
        if (pending != null) {
            pending.cancel(true);
        }
        cancelLayoutReceipt();
        retireAmbient();
        if (sceneReady) scrollRestore = scroll.getScrollY();
        if (returnReminder != null) retireReturnReminder();
        stopResidentLanding();
        sceneReady = false;
        int request = ++generation;
        pending = preparation.submit(() -> prepareScene(request, width, height));
    }

    @Override
    protected void onDetachedFromWindow() {
        generation++;
        onReady = null;
        cancelLayoutReceipt();
        retireFirstPlaySpotlight();
        setIdle(false);
        stopImpact();
        stopResidentLanding();
        retireCard(false);
        retireReturnReminder();
        retireAmbient();
        preparation.shutdownNow();
        super.onDetachedFromWindow();
    }

    private void retireAmbient() {
        if (ambient != null) ambient.close();
        ambient = null;
    }

    private void prepareScene(int request, int width, int height) {
        NativeWorldLayout.AmbientSession session = null;
        boolean transferred = false;
        try {
            double density = getResources().getDisplayMetrics().density;
            NativeWorldLayout.Prepared prepared = NativeWorldLayout.load(getContext(), world,
                    width / density, height / density, saveDirectory, returnBoard);
            session = prepared.ambient();
            JSONObject snapshot = prepared.snapshot();
            float scale = width / 390f;
            Map<String, Bitmap> images = new HashMap<>();
            List<Part> parts = new ArrayList<>();
            List<LockedStage> lockedStages = new ArrayList<>();
            Map<Integer, StageAction> actions = new HashMap<>();
            JSONObject histories = snapshot.getJSONObject("journeyCardHistory");
            JSONArray resumable = snapshot.getJSONArray("resumableBoardIDs");
            java.util.Set<Integer> resumeBoards = new java.util.HashSet<>();
            for (int i = 0; i < resumable.length(); i++) resumeBoards.add(resumable.getInt(i));
            List<WorldUnitMotion> groups = new ArrayList<>();
            groups.add(new WorldUnitMotion(frame(snapshot.getJSONObject("mainFrame"), scale),
                    "main", Double.NaN, false));
            collect(snapshot.getJSONArray("mainParts"), 0, 0, null, 0, 0, 0, scale, images, parts);

            int returnOwner = 0;
            JSONArray units = snapshot.getJSONArray("units");
            for (int index = 0; index < units.length(); index++) {
                JSONObject unit = units.getJSONObject(index);
                JSONObject frame = unit.getJSONObject("frame");
                String stage = unit.getString("number");
                int board = unit.getInt("boardID");
                if (board == returnBoard) returnOwner = index + 1;
                boolean stageOne = board == 1;
                JSONArray allowedActions = unit.getJSONArray("allowedActions");
                boolean hasAction = !unit.getBoolean("locked") && allowedActions.length() > 0;
                boolean interim = unit.getBoolean("interim");
                groups.add(new WorldUnitMotion(frame(frame, scale), unit.getString("id"),
                        unit.optDouble("enterDelayOffset", Double.NaN), hasAction && interim));
                if (hasAction) {
                    JSONArray stats = unit.getJSONArray("stats");
                    String highScore = stats.getJSONObject(0).getString("value");
                    String longestCombo = stats.getJSONObject(1).getString("value");
                    JSONObject history = histories.optJSONObject(Integer.toString(board));
                    List<JourneyStageCardView.HistoryPoint> scores = history == null ? List.of()
                            : historyRows(history.getJSONArray("scores"));
                    List<JourneyStageCardView.HistoryPoint> combos = history == null ? List.of()
                            : historyRows(history.getJSONArray("combos"));
                    JourneyStageCardView.Stage detail = new JourneyStageCardView.Stage(stage,
                            unit.getInt("stars"), highScore, longestCombo, resumeBoards.contains(board),
                            "legendary".equals(unit.optString("cardRarity")), scores, combos);
                    actions.put(index + 1, new StageAction(board, interim, detail, unit.optString("cardArt2x")));
                }
                boolean tablet = width / density >= 600 && height / density >= 850 && height > width;
                int cardOffset = !stageOne ? 0 : tablet
                        ? px(12 * snapshot.optDouble("unitVisualScale", 1), scale) : dp(12);
                int cardDrop = world == 1 ? (tablet ? 0 : px(8, scale)) : px(12, scale);
                collect(unit.getJSONArray("parts"), frame.getDouble("x"), frame.getDouble("y"),
                        stage, index + 1, cardOffset, cardDrop, scale, images, parts);
                if (unit.getBoolean("locked")) {
                    JSONObject offset = unit.optJSONObject("lockedNumberOffset");
                    if (offset == null) {
                        offset = new JSONObject();
                    }
                    lockedStages.add(new LockedStage(stage, index + 1,
                            px(frame.getDouble("x") + offset.optDouble("x", 0), scale),
                            px(frame.getDouble("y") + offset.optDouble("y", 32), scale)
                                    + (world == 1 ? cardDrop : 0),
                            px(frame.getDouble("width"), scale), px(frame.getDouble("height"), scale),
                            (float) offset.optDouble("rotation", 0)));
                }
            }
            JourneyStageCardView.Materials materials = actions.values().stream().anyMatch(action -> !action.interim())
                    ? prepareCardMaterials(width, images) : null;
            int playedOwner = returnOwner;
            Bitmap returnBack = playedOwner == 0 ? null
                    : imageFor("assets/colelctibles/cardflip.png", width / 2, images);
            int contentHeight = worldEnding(units, parts, images, scale,
                    width / density >= 600 && height / density >= 850 && height > width);
            parts.sort(Comparator.comparingInt(Part::depth));
            JSONArray flights = snapshot.getJSONArray(world == 1 ? "beePlans" : "ambientPlans");
            WorldAmbient preparedAmbient = new WorldAmbient(world, scale, flights, session,
                    (asset, target) -> imageFor(asset, target, images));
            getContext().getMainExecutor().execute(() -> {
                if (request == generation && isAttachedToWindow() && !exiting) {
                    cardMaterials = materials;
                    retireAmbient();
                    ambient = preparedAmbient;
                    mount(parts, lockedStages, groups, actions, contentHeight, playedOwner, returnBack,
                            saveDirectory != null && !snapshot.optBoolean("firstPlayTutorialComplete"));
                    awaitSceneLayout(request);
                } else {
                    preparedAmbient.close();
                }
            });
            transferred = true;
        } catch (IOException | JSONException | UnsatisfiedLinkError error) {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            Log.e("StackToSixWorld", "Failed to open release world", error);
            post(() -> {
                if (request == generation && isAttachedToWindow()) {
                    returnArtwork = null;
                    scene.removeAllViews();
                    units = Collections.emptyList();
                    scene.addView(label(R.string.world_load_error, 18));
                    awaitSceneLayout(request);
                }
            });
        } finally {
            if (!transferred && session != null) session.close();
        }
    }

    private void collect(JSONArray records, double originX, double originY, String stage,
                         int owner, int cardOffset, int cardDrop, float scale, Map<String, Bitmap> images, List<Part> parts)
            throws JSONException, IOException {
        for (int index = 0; index < records.length(); index++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new IOException("World load cancelled");
            }
            JSONObject record = records.getJSONObject(index);
            String path = record.getString("asset");
            if (!path.startsWith("./assets/") || path.contains("../")) {
                throw new IOException("Invalid release artwork path");
            }
            String role = record.getString("role");
            boolean isCard = role.equals("card");
            boolean isBeam = role.equals("beam");
            WorldUnitMotion.BeamIdle beam = isBeam ? WorldUnitMotion.BeamIdle.from(record.optJSONObject("beamIdle")) : null;
            float opacity = isBeam ? (beam == null ? .2f : beam.restOpacity()) : (float) record.getDouble("opacity");
            int width = Math.max(1, Math.round((float) record.getDouble("width") * scale));
            Bitmap image = imageFor(path.substring(2), width, images);
            if (image == null) {
                continue;
            }
            double declaredHeight = record.optDouble("height", 0);
            int height = declaredHeight > 0 ? Math.round((float) declaredHeight * scale)
                    : Math.round((float) width * image.getHeight() / image.getWidth());
            int x = Math.round((float) (originX + record.getDouble("x")) * scale);
            int y = Math.round((float) (originY + record.getDouble("y")) * scale);
            parts.add(new Part(image, x + (isCard ? cardOffset : 0), y + (isCard ? cardDrop : 0), width, Math.max(1, height), record.getInt("zIndex"),
                    (float) record.getDouble("rotation"), opacity,
                    owner, role.equals("star") && path.contains("star-filled-") ? "earned-star" : role,
                    isCard ? stage : null, role.equals("cloud")
                    && (path.endsWith("oblak+srednji.png") || path.endsWith("oblak veliki ljevo dole.png")), beam));
        }
    }

    /** Match the ending decoration owned by the final Unit in JimiNativeWorldView. */
    private int worldEnding(JSONArray units, List<Part> parts, Map<String, Bitmap> images,
                            float scale, boolean tablet) throws JSONException, IOException {
        RectF fifth = islandFrame(units.getJSONObject(4));
        RectF seventh = islandFrame(units.getJSONObject(6));
        RectF ninth = islandFrame(units.getJSONObject(8));
        JSONObject last = units.getJSONObject(9);
        RectF finalIsland = islandFrame(last);
        int owner = 10;
        String asset = switch (world) {
            case 1 -> "assets/journey assets/forest/forest world/end of road carved@2x.png";
            case 2 -> "assets/journey assets/beach/Beacj world/beach closed@2x.png";
            default -> "assets/journey assets/robo/robo world/no trespassing@2x.png";
        };
        float baseWidth = seventh.width();
        float baseHeight = baseWidth * (world == 1 ? 218f / 200 : 1);
        float sizeMultiplier = world == 3 ? 1.2f : 1;
        float width = baseWidth * sizeMultiplier;
        float height = baseHeight * sizeMultiplier;
        int offsetX = world == 3 ? dp(16) : tablet ? dp(world == 1 ? 60 : -40) : 0;
        int offsetY = world == 2 ? dp(40) : tablet && world == 1 ? -dp(40) : 0;
        int x = px(seventh.left + (baseWidth - width) / 2, scale) + offsetX;
        int y = px(ninth.top + seventh.top - fifth.top - baseHeight * .36f
                + (baseHeight - height) / 2, scale) + offsetY;
        int endingWidth = px(width, scale);
        Bitmap artwork = imageFor(asset, endingWidth, images);
        if (artwork == null) throw new IOException("Missing Journey World ending: " + asset);
        Part ending = new Part(artwork, x, y, endingWidth, px(height, scale), 2,
                0, 1, owner, "ending", null, false, null);
        int cloudShift = x + endingWidth / 2 - px(finalIsland.centerX(), scale);
        int cloudDrop = dp(world == 2 ? 120 : 80);
        float bottom = Math.max(ending.y() + ending.height(),
                frame(last.getJSONObject("frame"), scale).bottom);
        for (int index = 0; index < parts.size(); index++) {
            Part part = parts.get(index);
            if (part.owner() != owner) continue;
            double radians = Math.toRadians(part.rotation());
            double verticalRadius = (Math.abs(Math.sin(radians)) * part.width()
                    + Math.abs(Math.cos(radians)) * part.height()) / 2;
            bottom = Math.max(bottom, (float) (part.y() + part.height() / 2f + verticalRadius));
            if (part.endingCloud()) {
                parts.set(index, new Part(part.image(), part.x() + cloudShift, part.y() + cloudDrop,
                        part.width(), part.height(), part.depth(), part.rotation(), part.opacity(),
                        owner, part.role(), null, true, part.beam()));
            }
        }
        parts.add(ending);
        return Math.round(bottom + px(24, scale) - dp(40));
    }

    private static RectF islandFrame(JSONObject unit) throws JSONException {
        JSONObject frame = unit.getJSONObject("frame");
        JSONArray parts = unit.getJSONArray("parts");
        for (int index = 0; index < parts.length(); index++) {
            JSONObject part = parts.getJSONObject(index);
            if (!part.getString("role").equals("island")) continue;
            float x = (float) (frame.getDouble("x") + part.getDouble("x"));
            float y = (float) (frame.getDouble("y") + part.getDouble("y"));
            return new RectF(x, y, x + (float) part.getDouble("width"), y);
        }
        throw new JSONException("Journey stage is missing its island");
    }

    private Bitmap imageFor(String path, int width, Map<String, Bitmap> cache) throws IOException {
        Bitmap cached = cache.get(path);
        if (cached != null) {
            return cached;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream source = getContext().getAssets().open(path)) {
            BitmapFactory.decodeStream(source, null, options);
        } catch (java.io.FileNotFoundException missing) {
            Log.w("StackToSixWorld", "Release artwork unavailable: " + path);
            return null;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (options.outWidth / (options.inSampleSize * 2) >= width) {
            options.inSampleSize *= 2;
        }
        try (InputStream source = getContext().getAssets().open(path)) {
            Bitmap result = BitmapFactory.decodeStream(source, null, options);
            if (result != null) {
                cache.put(path, result);
            }
            return result;
        }
    }

    private static int px(double units, float scale) {
        return Math.round((float) units * scale);
    }

    private static Rect frame(JSONObject record, float scale) throws JSONException {
        int left = px(record.getDouble("x"), scale);
        int top = px(record.getDouble("y"), scale);
        return new Rect(left, top, left + px(record.getDouble("width"), scale),
                top + px(record.getDouble("height"), scale));
    }

    private void mount(List<Part> parts, List<LockedStage> lockedStages,
                       List<WorldUnitMotion> groups, Map<Integer, StageAction> actions, int contentHeight, int playedOwner,
                       Bitmap returnBack, boolean firstPlay) {
        firstPlayParts.clear();
        firstPlayCard = null;
        firstPlayBoard = 0;
        int spotlightOwner = firstPlay ? actions.entrySet().stream()
                .filter(entry -> entry.getValue().interim()).mapToInt(Map.Entry::getKey).min().orElse(0) : 0;
        returnArtwork = null;
        units = groups;
        scene.removeAllViews();
        // The shifted clouds can paint past the authored tail without
        // extending the scroll range. Reserve the navigation bar separately.
        var insets = getRootWindowInsets();
        int bottomInset = insets == null ? 0 : android.os.Build.VERSION.SDK_INT >= 30
                ? insets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.navigationBars()).bottom
                : insets.getStableInsetBottom();
        var sceneLayout = scene.getLayoutParams();
        sceneLayout.height = Math.max(getHeight(), contentHeight + bottomInset);
        scene.setLayoutParams(sceneLayout);
        Map<Integer, ImageView> cardImages = new HashMap<>();
        View rear = ambient.rear(getContext()), front = ambient.front(getContext());
        if (world != 1) addAmbientPlane(rear);
        for (Part part : parts) {
            if (world == 1 && rear.getParent() == null && part.owner() == 0 && part.role().equals("island")) {
                addAmbientPlane(rear);
            }
            if (world != 1 && front.getParent() == null && part.depth() >= 8) addAmbientPlane(front);
            ImageView image = new ImageView(getContext());
            image.setImageBitmap(part.image());
            ReleaseMotion.filter(image.getDrawable());
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setRotation(part.rotation());
            image.setAlpha(part.opacity());
            LayoutParams params = new LayoutParams(part.width(), part.height(), Gravity.TOP);
            params.leftMargin = part.x();
            params.topMargin = part.y();
            WorldUnitMotion group = groups.get(part.owner());
            image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            scene.addView(image, params);
            if (spotlightOwner != 0 && part.owner() == spotlightOwner && !part.role().equals("cloud")) {
                firstPlayParts.add(new SpotlightPart(image, scene.indexOfChild(image)));
                if (part.stage() != null) firstPlayCard = image;
            }
            if (part.stage() != null) {
                cardImages.put(part.owner(), image);
                if (returnReminderPending && part.owner() == playedOwner && returnBack != null) {
                    returnArtwork = new ReturnArtwork(group, image, part.image(), returnBack);
                }
            }
            group.add(image, part.x(), part.y(), part.width(), part.height(), part.role(), part.beam());
        }
        for (LockedStage stage : lockedStages) {
            TextView number = label(0, 32);
            number.setText(stage.number());
            number.setContentDescription(getResources().getString(R.string.stage_locked, stage.number()));
            number.setTextColor(Color.rgb(248, 151, 77));
            number.setAlpha(0.8f);
            number.setRotation(stage.rotation());
            LayoutParams params = new LayoutParams(stage.width(), stage.height(), Gravity.TOP);
            params.leftMargin = stage.x();
            params.topMargin = stage.y();
            scene.addView(number, params);
            groups.get(stage.owner()).add(number, stage.x(), stage.y(), stage.width(), stage.height(), "number");
        }
        if (rear.getParent() == null) addAmbientPlane(rear);
        if (front.getParent() == null) addAmbientPlane(front);
        for (Part part : parts) {
            WorldUnitMotion group = groups.get(part.owner());
            StageAction action = actions.get(part.owner());
            if (action == null || part.stage() == null) continue;
            View button = new View(getContext());
            button.setContentDescription(getResources().getString(
                    action.detail().resume() ? R.string.stage_resume_available : R.string.stage_available, action.detail().number()));
            button.setSoundEffectsEnabled(false);
            button.setOnClickListener(v -> {
                if (!presented || exiting || cardOverlay != null || !group.cardIsVisible()
                        || firstPlayBoard != 0 && !entryComplete) return;
                retireReturnReminder();
                if (action.interim()) {
                    AndroidHaptics.contact(this);
                    AndroidGameAudio.cue(this, "cardTap");
                    openStage.accept(action.board());
                } else presentCard(action, part.image(), cardImages.get(part.owner()), group);
            });
            button.setFocusable(true);
            Rect hit = group.frame;
            LayoutParams params = new LayoutParams(hit.width(), hit.height(), Gravity.TOP);
            params.leftMargin = hit.left;
            params.topMargin = hit.top;
            scene.addView(button, params);
            if (part.owner() == spotlightOwner && firstPlayCard != null) {
                firstPlayBoard = action.board();
                button.setContentDescription(getResources().getString(R.string.tutorial_tap_card)
                        + ". " + button.getContentDescription());
                firstPlayParts.add(new SpotlightPart(button, scene.indexOfChild(button)));
            }
            group.setIdleHit(button);
        }
    }

    private void addAmbientPlane(View plane) {
        scene.addView(plane, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    int scrollOffset() { return scroll.getScrollY(); }

    private static List<JourneyStageCardView.HistoryPoint> historyRows(JSONArray source) throws JSONException {
        List<JourneyStageCardView.HistoryPoint> result = new ArrayList<>();
        for (int i = 0; i < source.length(); i++) {
            JSONObject row = source.getJSONObject(i);
            Long timestamp = row.has("timestampMillis") ? row.getLong("timestampMillis") : null;
            result.add(new JourneyStageCardView.HistoryPoint(row.getString("value"), timestamp));
        }
        return List.copyOf(result);
    }

    private JourneyStageCardView.Materials prepareCardMaterials(int width, Map<String, Bitmap> images) throws IOException {
        int panel = java.util.concurrent.ThreadLocalRandom.current().nextInt(1, 4);
        return new JourneyStageCardView.Materials(
                imageFor("assets/ui/stage-info-card-0" + panel + ".png", width, images),
                imageFor("assets/ui/right score card@2x.png", width / 2, images),
                imageFor("assets/ui/left score card@2x.png", width / 2, images),
                imageFor("assets/highscore-icon@2x.png", width / 4, images),
                imageFor("assets/combo-icon@2x.png", width / 4, images),
                imageFor("assets/modals/star@2x.png", width / 7, images),
                imageFor("assets/modals/star-empty@2x.png", width / 7, images),
                BitmapFactory.decodeResource(getResources(), R.drawable.settings_story_paper));
    }

    private void presentCard(StageAction action, Bitmap artwork, ImageView source, WorldUnitMotion unit) {
        if (source == null || cardMaterials == null || cardMaterials.panel() == null || landingUnit == unit) return;
        AndroidHaptics.contact(this);
        AndroidGameAudio.cue(this, "cardTap");
        stopImpact();
        stopResidentLanding();
        Rect bounds = new Rect(0, 0, source.getWidth(), source.getHeight());
        offsetDescendantRectToMyCoords(source, bounds);
        android.graphics.RectF resident = new android.graphics.RectF(bounds);
        resident.inset((1 - source.getScaleX()) * bounds.width() / 2,
                (1 - source.getScaleY()) * bounds.height() / 2);
        resident.offset(source.getTranslationX(), source.getTranslationY());
        if (idleClock != null) idleClock.pause();
        residentCard = source;
        source.setVisibility(INVISIBLE);
        scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        header.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        JourneyStageCardView overlay = new JourneyStageCardView(getContext(), action.detail(), cardMaterials,
                artwork, resident, source.getRotation(), source::getTranslationY,
                () -> playImpact(false, OPEN_IMPACT_DELAY_MS), this::beginCardReturn, this::stopImpact,
                () -> {
                    retireCard(true);
                    playResidentLanding(unit, source);
                }, () -> {
                    retireCard(false);
                    playImpact(true, 0);
                    openStage.accept(action.board());
                });
        cardOverlay = overlay;
        if (ambient != null) ambient.park();
        header.resetBackpackIdle();
        for (WorldUnitMotion worldUnit : units) worldUnit.resetStars();
        addView(overlay, new LayoutParams(-1, -1));
        String highDensity = action.art2x();
        if (highDensity.startsWith("./assets/") && !highDensity.contains("../")) {
            int targetWidth = getWidth();
            cardArtworkTask = preparation.submit(() -> {
                try {
                    Bitmap art = imageFor(highDensity.substring(2), targetWidth, new HashMap<>());
                    if (art != null && !Thread.currentThread().isInterrupted()) {
                        post(() -> {
                            if (cardOverlay == overlay && isAttachedToWindow()) overlay.updateArtwork(art);
                        });
                    }
                } catch (IOException unavailable) {
                    Log.w("StackToSixWorld", "High-density Stage card unavailable", unavailable);
                }
            });
        }
    }

    boolean dismissCard() { return cardOverlay != null && cardOverlay.requestBack(); }

    void setCollectionUnread(boolean visible) {
        header.setTrailingUnread(visible);
    }

    boolean hitsVisibleBack(android.view.MotionEvent event) {
        return header.hitsVisibleBack(event);
    }

    void playBackContact() {
        header.playBackContact();
    }

    boolean canOpenCollection() {
        return presented && !exiting && cardOverlay == null && firstPlaySpotlight == null
                && (entryComplete || firstPlayCard == null);
    }

    void playCollectionContact() {
        retireReturnReminder();
        header.playTrailingContact();
    }

    void setCollectionIcon(boolean open) {
        header.setTrailingIcon(open ? R.drawable.nav_backpack_open : R.drawable.nav_journey);
    }

    private void beginCardReturn(boolean play) {
        stopImpact();
        returningStageCard = true;
        startIdleIfReady();
        if (!play) playImpact(true, CLOSE_IMPACT_DELAY_MS);
    }

    private void playImpact(boolean returning, int delay) {
        if (!ValueAnimator.areAnimatorsEnabled() || exiting || idlePaused) return;
        stopImpact();
        float density = getResources().getDisplayMetrics().density;
        ValueAnimator next = ValueAnimator.ofFloat(0, 1);
        impactClock = next;
        next.setInterpolator(new LinearInterpolator());
        next.setStartDelay(delay);
        next.setDuration(returning ? RETURN_IMPACT_MS : OPEN_IMPACT_MS);
        next.addUpdateListener(value -> {
            Impact impact = mapImpact((float) value.getAnimatedValue(), returning);
            paintImpact(impact.x() * density, impact.y() * density);
        });
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (impactClock != animation) return;
                impactClock = null;
                paintImpact(0, 0);
            }
        });
        next.start();
    }

    private void paintImpact(float x, float y) {
        scroll.setTranslationX(x);
        scroll.setTranslationY(y);
        header.setTranslationX(x);
        header.setTranslationY(y);
    }

    private void stopImpact() {
        ValueAnimator old = impactClock;
        impactClock = null;
        if (old != null) old.cancel();
        paintImpact(0, 0);
    }

    private void playResidentLanding(WorldUnitMotion unit, ImageView source) {
        if (!ValueAnimator.areAnimatorsEnabled() || source.getWidth() <= 0 || source.getHeight() <= 0) return;
        landingUnit = unit;
        // Let the resident map card paint at its handoff pose before the contact spring.
        postOnAnimation(() -> postOnAnimation(() -> {
            if (landingUnit != unit || exiting || !isAttachedToWindow() || source.getParent() != scene) return;
            boolean squash = ThreadLocalRandom.current().nextBoolean();
            float direction = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
            float scale = getWidth() / 390f;
            JourneyLandingSmoke smoke = new JourneyLandingSmoke(getContext(), source.getWidth(), source.getHeight(), scale);
            landingSmoke = smoke;
            LayoutParams smokeFrame = new LayoutParams(source.getWidth() + 2 * smoke.bleed,
                    source.getHeight() + 2 * smoke.bleed, Gravity.TOP | Gravity.LEFT);
            smokeFrame.leftMargin = source.getLeft() - smoke.bleed;
            smokeFrame.topMargin = source.getTop() - smoke.bleed;
            scene.addView(smoke, scene.indexOfChild(source), smokeFrame);
            ValueAnimator next = ValueAnimator.ofFloat(0, RESIDENT_LANDING_MS);
            landingClock = next;
            next.setInterpolator(new LinearInterpolator());
            next.setDuration(RESIDENT_LANDING_MS);
            next.addUpdateListener(value -> {
                float elapsed = (float) value.getAnimatedValue();
                Landing pose = residentLanding(elapsed, squash, direction);
                unit.paintCardLanding(pose, scale);
                smoke.paint(elapsed, source.getTranslationY() - pose.y() * scale);
            });
            next.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (landingClock == animation) stopResidentLanding();
                }
            });
            next.start();
            if (idlePaused) next.pause();
        }));
    }

    private void stopResidentLanding() {
        ValueAnimator old = landingClock;
        landingClock = null;
        if (old != null) old.cancel();
        if (landingSmoke != null) {
            scene.removeView(landingSmoke);
            landingSmoke = null;
        }
        if (landingUnit != null) landingUnit.resetCardLanding();
        landingUnit = null;
    }

    private void retireCard(boolean resumeIdle) {
        if (cardOverlay == null) return;
        JourneyStageCardView retired = cardOverlay;
        cardOverlay = null;
        returningStageCard = false;
        if (cardArtworkTask != null) {
            cardArtworkTask.cancel(true);
            cardArtworkTask = null;
        }
        retired.retire();
        removeView(retired);
        if (residentCard != null) residentCard.setVisibility(VISIBLE);
        residentCard = null;
        scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        header.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (resumeIdle) startIdleIfReady();
    }

    private TextView label(int text, int size) {
        TextView label = new TextView(getContext());
        if (text != 0) {
            label.setText(text);
        }
        label.setTextSize(size);
        label.setTextColor(Color.rgb(207, 147, 115));
        label.setGravity(Gravity.CENTER);
        label.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        return label;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private record Part(Bitmap image, int x, int y, int width, int height, int depth,
                        float rotation, float opacity, int owner, String role, String stage, boolean endingCloud,
                        WorldUnitMotion.BeamIdle beam) {}

    private record StageAction(int board, boolean interim, JourneyStageCardView.Stage detail, String art2x) {}

    private record LockedStage(String number, int owner, int x, int y, int width, int height, float rotation) {}
}
