package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.util.List;

public final class MainActivity extends Activity {
    private static final String HOME_PAGE = "homePage";
    private static final String ROUTE = "route";
    private static final int HOME = -1;
    private static final int JOURNEY = 0;
    private static final int FOREST = 1;
    private static final int STAGE = 4;
    private static final int SETTINGS = 5;
    private static final int DEVELOPER = 6;
    private static final int ARCADE = 7;
    private static boolean coldStartAdmitted;
    private android.content.SharedPreferences preferences;
    private int worldReturn = JOURNEY;
    private int stageReturn = FOREST;
    private int previewFixture;
    private boolean restartingStage;
    private int stageBoard = 1;
    private int arcadeVariant = -1;
    private int returnedBoard;
    private ReleaseWorldView preparedResultWorld;
    private ForestStageView preparingArcadeRound;
    private ArcadeRoundCue arcadeEntryCover;
    private int[] worldOffsets = new int[4];
    private String journeySaveDirectory;
    private AndroidDeveloperTools developerTools;
    private AndroidDeveloperTools.MergePreview developerMerge;
    private AndroidDeveloperTools.MergePreview retiringDeveloperMerge;
    private boolean resumed;
    private boolean waitingForScene;
    private View touchSurface;
    private Runnable readyEntry;
    private long stageSeed;
    private boolean restoreObjective;
    private boolean restoreGuideDismissal;
    private ReleaseHomeView home;
    private StudioIntroView studioIntro;
    private JourneyStageTransitionView journeyCover;
    private boolean nextBeachVariation = java.util.concurrent.ThreadLocalRandom.current().nextBoolean();
    private FrameLayout routeHost;
    private TutorialFarewellView tutorialFarewell;
    private View checkedFarewellSurface;
    private View surface;
    private ReleaseCollectionView collection;
    private record CollectionRequest(View origin, int world, boolean arcade) {}
    private CollectionRequest pendingCollection;
    private boolean collectionReturning;
    private Thread collectionBadgeReader;
    private AndroidGameAudio gameAudio;
    private final AndroidHaptics.Governor hapticGovernor = new AndroidHaptics.Governor();
    View navigationAudioSurface() { return routeHost; }

    AndroidGameAudio gameAudio() { return gameAudio; }
    AndroidHaptics.Governor hapticGovernor() { return hapticGovernor; }

    private int route = HOME;
    private int destination = HOME;
    private AnimatorSet motion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowManager.LayoutParams window = getWindow().getAttributes();
        window.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        getWindow().setAttributes(window);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) getWindow().setDecorFitsSystemWindows(false);
        routeHost = new FrameLayout(this);
        // Keep the same paper below both routes while the next transition prepares.
        routeHost.addView(new AppPaperSurface(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(routeHost);
        hideSystemBars();
        preferences = getSharedPreferences("settings", MODE_PRIVATE);
        gameAudio = new AndroidGameAudio(this, preferences);
        journeySaveDirectory = new java.io.File(getFilesDir(), "journey").getAbsolutePath();
        if (BuildConfig.DEBUG) {
            developerTools = new AndroidDeveloperTools(this, journeySaveDirectory, this::openDeveloperMerge);
        }
        home = new ReleaseHomeView(this, () -> navigate(JOURNEY), () -> navigate(ARCADE), () -> navigate(SETTINGS));
        if (savedInstanceState != null) {
            stageSeed = savedInstanceState.getLong("forestStageSeed");
            restoreObjective = savedInstanceState.getBoolean("forestObjectiveSeen");
            restoreGuideDismissal = savedInstanceState.getBoolean("forestGuideDismissed");
            home.selectPage(savedInstanceState.getInt(HOME_PAGE));
            stageBoard = savedInstanceState.getInt("stageBoard", 1);
            stageReturn = savedInstanceState.getInt("stageReturn", FOREST);
            arcadeVariant = savedInstanceState.getInt("arcadeVariant", -1);
            int[] retainedOffsets = savedInstanceState.getIntArray("worldOffsets");
            if (retainedOffsets != null && retainedOffsets.length == worldOffsets.length) worldOffsets = retainedOffsets;
            if (BuildConfig.DEBUG) {
                worldReturn = savedInstanceState.getInt("worldReturn", JOURNEY);
                previewFixture = savedInstanceState.getInt("previewFixture");
            }
        }
        int restored = savedInstanceState == null ? HOME : savedInstanceState.getInt(ROUTE, HOME);
        boolean showIntro = !coldStartAdmitted && savedInstanceState == null && ValueAnimator.areAnimatorsEnabled();
        coldStartAdmitted = true;
        if (showIntro && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSplashScreen().setOnExitAnimationListener(splash -> {
                int middle = getColor(R.color.launch_splash_orange);
                GradientDrawable gradient = new GradientDrawable();
                gradient.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
                gradient.setColors(new int[]{0xfffd8736, middle, middle, 0xffc13e14},
                        new float[]{0f, .32f, .68f, 1f});
                splash.setBackground(gradient);
                splash.animate().alpha(0f).setDuration(240).withEndAction(splash::remove).start();
            });
        }
        if (showIntro) {
            gameAudio.deferStartupContactPreparation();
            studioIntro = new StudioIntroView(this, this::finishStudioIntro);
        }
        mount(restored == DEVELOPER && !BuildConfig.DEBUG ? SETTINGS : restored);
        if (studioIntro != null) {
            surface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            routeHost.addView(studioIntro, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            studioIntro.start();
        }
    }

    private void finishStudioIntro() {
        StudioIntroView intro = studioIntro;
        if (intro == null) return;
        studioIntro = null;
        routeHost.removeView(intro);
        surface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (resumed && hasWindowFocus() && ValueAnimator.areAnimatorsEnabled()) {
            play(routeMotion(true, 0), () -> {});
        } else {
            setIdle(resumed);
        }
    }

    private void setIdle(boolean active) {
        if (active && (studioIntro != null || collection != null || tutorialFarewell != null
                || presentTutorialFarewellIfNeeded())) return;
        if (active) gameAudio.completeStartupContactPreparation();
        if (surface instanceof ReleaseHomeView view) view.setIdle(active);
        if (surface instanceof JourneyHubView view) view.setIdle(active);
        if (surface instanceof ReleaseWorldView view) view.setIdle(active);
        if (surface instanceof ReleaseSettingsView view) view.setIdle(active);
    }

    private boolean presentTutorialFarewellIfNeeded() {
        if (!resumed || !hasWindowFocus() || motion != null || waitingForScene || surface == null
                || checkedFarewellSurface == surface || tutorialFarewell != null) return false;
        if (route != HOME && route != JOURNEY && route != ARCADE
                && !(surface instanceof ReleaseWorldView world && world.isEntryComplete())) return false;
        checkedFarewellSurface = surface;
        if (!NativeWorldLayout.tutorialFarewell(journeySaveDirectory, false)) return false;
        if (surface instanceof ReleaseHomeView homeView) homeView.pauseIdle();
        if (surface instanceof JourneyHubView hub) hub.pauseIdle();
        if (surface instanceof ReleaseWorldView world) world.pauseIdle();
        surface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TutorialFarewellView overlay = new TutorialFarewellView(this, () -> {
            if (NativeWorldLayout.tutorialFarewell(journeySaveDirectory, true)) return true;
            android.widget.Toast.makeText(this, R.string.journey_save_failed,
                    android.widget.Toast.LENGTH_SHORT).show();
            return false;
        }, () -> {
            TutorialFarewellView retiring = tutorialFarewell;
            tutorialFarewell = null;
            routeHost.removeView(retiring);
            surface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            setIdle(resumed);
        });
        tutorialFarewell = overlay;
        routeHost.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        routeHost.requestApplyInsets();
        overlay.open();
        return true;
    }

    private void mount(int next) {
        mount(next, null);
    }

    private ReleaseWorldView createWorld(int world) {
        return createWorld(world, (returnedBoard + 9) / 10 == world ? returnedBoard : 0);
    }

    private ReleaseWorldView createWorld(int world, int returnBoard) {
        boolean developer = worldReturn == DEVELOPER;
        int backLabel = developer ? R.string.back_to_developer : R.string.back_to_journey;
        return new ReleaseWorldView(this, world, backLabel, this::leaveWorld,
                board -> openWorldStage(world, board), developer ? null : journeySaveDirectory,
                developer ? 0 : returnBoard, developer ? 0 : worldOffsets[world],
                developer ? null : () -> showCollection(world, false));
    }

    private void openWorldStage(int world, int board) {
        if (route != world || (board + 9) / 10 != world || !canStartNavigation()) return;
        boolean firstPlayCard = false;
        if (surface instanceof ReleaseWorldView view) {
            firstPlayCard = view.acceptFirstPlayCard(board);
            if (worldReturn != DEVELOPER) worldOffsets[world] = view.scrollOffset();
            view.captureStageExitPose(motion != null);
        }
        beginStage(board, world, true, 0, false, firstPlayCard);
    }

    private void openStage(int returnRoute) {
        openStage(returnRoute, true, 0);
    }

    private void openStage(int returnRoute, boolean firstTime, int fixture) {
        if (!BuildConfig.DEBUG || !canStartNavigation()) return;
        beginStage(1, returnRoute, firstTime, fixture, false);
    }

    private void openDeveloperMerge(AndroidDeveloperTools.MergePreview preview) {
        if (route != DEVELOPER || !canStartNavigation()) {
            preview.dispose();
            return;
        }
        developerMerge = preview;
        beginStage(preview.board(), DEVELOPER, true, 0, false);
    }

    private void beginStage(int board, int returnRoute, boolean firstTime, int fixture, boolean replace) {
        beginStage(board, returnRoute, firstTime, fixture, replace, false);
    }

    private void beginStage(int board, int returnRoute, boolean firstTime, int fixture, boolean replace,
                            boolean directFirstPlay) {
        stageBoard = board;
        stageReturn = returnRoute;
        arcadeVariant = -1;
        previewFixture = fixture;
        boolean isolated = returnRoute == DEVELOPER || worldReturn == DEVELOPER;
        boolean fixedSeed = fixture != 0 || (isolated && preferences.getBoolean(ReleaseSettingsView.FIXED_SEED, false));
        stageSeed = fixedSeed ? 1 : java.util.concurrent.ThreadLocalRandom.current().nextLong();
        restoreObjective = !firstTime && fixture == 0;
        restoreGuideDismissal = false;
        navigate(STAGE, replace, directFirstPlay);
    }

    private void openArcade(int variant) {
        if (route != ARCADE || !canStartNavigation()) return;
        arcadeVariant = variant;
        beginArcade(false, false);
    }

    private void beginArcade(boolean restart, boolean replace) {
        gameAudio.stopArcadeCelebration();
        stageBoard = 1;
        stageReturn = ARCADE;
        previewFixture = 0;
        stageSeed = java.util.concurrent.ThreadLocalRandom.current().nextLong();
        restoreObjective = false;
        restoreGuideDismissal = false;
        restartingStage = restart;
        navigate(STAGE, replace);
    }

    private void continueStage(int nextBoard) {
        if (route != STAGE || navigationBusy()) return;
        if (developerMerge != null) {
            leaveStage();
            return;
        }
        if (stageReturn == ARCADE) {
            if (nextBoard > 1 && surface instanceof ForestStageView departed) continueArcadeRound(departed);
            return;
        }
        if (nextBoard != stageBoard + 1 || (nextBoard + 9) / 10 != stageReturn) return;
        beginStage(nextBoard, stageReturn, true, 0, true);
    }

    private void continueArcadeRound(ForestStageView departed) {
        stageSeed = java.util.concurrent.ThreadLocalRandom.current().nextLong();
        restartingStage = false;
        waitingForScene = true;
        ForestStageView incoming = createStage();
        preparingArcadeRound = incoming;
        incoming.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        routeHost.addView(incoming, 1);
        routeHost.requestApplyInsets();
        incoming.whenSceneReady(() -> {
            if (preparingArcadeRound != incoming || surface != departed || isDestroyed()) return;
            readyEntry = () -> {
                preparingArcadeRound = null;
                surface = incoming;
                gameAudio.result(false, true);
                incoming.primeArcadeContinuationMeter(departed);
                departed.prepareForRemoval();
                routeHost.removeView(departed);
                incoming.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                waitingForScene = false;
                if (ValueAnimator.areAnimatorsEnabled()) {
                    play(incoming.arcadeContinuationMotion(), incoming::afterEntry);
                } else {
                    incoming.afterEntry();
                }
            };
            startReadyEntry();
        });
    }

    private void restartStage() {
        if (route != STAGE || navigationBusy()) return;
        if (developerMerge != null) {
            var next = developerTools.seedMerge(developerMerge.choice(), developerMerge.board());
            if (next != null) {
                retiringDeveloperMerge = developerMerge;
                developerMerge = next;
                beginStage(next.board(), DEVELOPER, true, 0, true);
            }
            return;
        }
        if (stageReturn == ARCADE) {
            beginArcade(true, true);
            return;
        }
        restartingStage = true;
        beginStage(stageBoard, stageReturn, true, 0, true);
    }

    private void prepareResultWorld() {
        if (route != STAGE || stageReturn < FOREST || stageReturn >= STAGE || preparedResultWorld != null) return;
        preparedResultWorld = createWorld(stageReturn, stageBoard);
        preparedResultWorld.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        routeHost.addView(preparedResultWorld, 1);
        routeHost.requestApplyInsets();
    }

    private void leaveStage() {
        if (navigationBusy()) return;
        if (!(surface instanceof ForestStageView stage)) return;
        if (stageReturn == ARCADE) gameAudio.stopArcadeCelebration();
        if (preparedResultWorld != null) {
            revealPreparedResultWorld(stage, preparedResultWorld, stageReturn);
            return;
        }
        stage.prepareForRemoval();
        if (stageReturn >= FOREST && stageReturn < STAGE) returnedBoard = stageBoard;
        navigate(stageReturn);
    }

    private void revealPreparedResultWorld(ForestStageView departed, ReleaseWorldView world, int worldRoute) {
        destination = worldRoute;
        waitingForScene = true;
        world.whenSceneReady(() -> {
            if (preparedResultWorld != world || surface != departed || isDestroyed()) return;
            readyEntry = () -> {
                preparedResultWorld = null;
                departed.prepareForRemoval();
                mount(worldRoute, world);
                waitingForScene = false;
                if (ValueAnimator.areAnimatorsEnabled()) {
                    // There is no second board/paper exit after the result.
                    List<Animator> entry = world.motion(true, false, 0);
                    world.revealPreparedScene();
                    play(entry, world::completeEntry);
                } else {
                    world.revealPreparedScene();
                    world.completeEntry();
                    setIdle(resumed);
                }
            };
            startReadyEntry();
        });
    }

    private boolean navigationBusy() {
        return studioIntro != null || motion != null || waitingForScene;
    }

    private boolean interactiveEntrance() {
        return studioIntro == null && !waitingForScene && destination == route && route != STAGE;
    }

    private boolean canStartNavigation() {
        return !collectionReturning && (collection == null || collection.isAttachedToWindow())
                && (!navigationBusy() || interactiveEntrance());
    }

    private void openDeveloperWorld(int world) {
        if (!canStartNavigation()) return;
        worldReturn = DEVELOPER;
        navigate(world);
    }

    private ForestStageView createStage() {
        boolean isolated = stageReturn == DEVELOPER || stageReturn != ARCADE && worldReturn == DEVELOPER;
        String directory = developerMerge != null ? developerMerge.directory().toString()
                : isolated ? null : journeySaveDirectory;
        return new ForestStageView(this, stageBoard, directory,
                    arcadeVariant, stageSeed, restoreObjective, restoreGuideDismissal,
                    preferences.getBoolean(ReleaseSettingsView.HAPTICS, true), previewFixture,
                    preferences.getBoolean(ReleaseSettingsView.CLASSIC_DICE, false), restartingStage,
                    this::leaveStage, this::restartStage, this::continueStage);
    }

    private void mount(int next, ReleaseWorldView preparedWorld) {
        mount(next, preparedWorld, null);
    }

    private void mount(int next, ReleaseWorldView preparedWorld, ForestStageView preparedStage) {
        View outgoing = surface;
        checkedFarewellSurface = null;
        route = next;
        destination = next;
        surface = switch (next) {
            case HOME -> {
                home.settlePresentation();
                yield home;
            }
            case JOURNEY -> {
                worldReturn = JOURNEY;
                var hub = new JourneyHubView(this, this::leaveHub, this::navigate, journeySaveDirectory,
                        () -> showCollection(0, false));
                if (waitingForScene && ValueAnimator.areAnimatorsEnabled()) hub.primeEntrance();
                yield hub;
            }
            case ARCADE -> {
                var hub = new JourneyHubView(this, this::leaveHub, null, journeySaveDirectory,
                        true, this::openArcade, () -> showCollection(0, true));
                if (waitingForScene && ValueAnimator.areAnimatorsEnabled()) hub.primeEntrance();
                yield hub;
            }
            case STAGE -> preparedStage == null ? createStage() : preparedStage;
            case SETTINGS, DEVELOPER -> new ReleaseSettingsView(this, preferences, next == DEVELOPER,
                    () -> navigate(next == DEVELOPER ? SETTINGS : HOME),
                    () -> navigate(DEVELOPER), () -> openStage(DEVELOPER),
                    () -> openStage(DEVELOPER, preferences.getBoolean(ReleaseSettingsView.FIRST_TIME, false), 0),
                    () -> openStage(DEVELOPER, false, 1), () -> openStage(DEVELOPER, false, 2),
                    () -> openStage(DEVELOPER, false, 3),
                    () -> openDeveloperWorld(FOREST), () -> openDeveloperWorld(2),
                    () -> openDeveloperWorld(3), developerTools);
            default -> preparedWorld == null ? createWorld(next) : preparedWorld;
        };
        if (next >= FOREST && next < STAGE) returnedBoard = 0;
        if (outgoing != null) {
            gameAudio.stopOwner(outgoing);
            routeHost.removeView(outgoing);
        }
        boolean gameplay = next == STAGE;
        boolean journeyBoard = gameplay && stageReturn >= FOREST && stageReturn < STAGE;
        int audioWorld = journeyBoard ? stageReturn : next >= FOREST && next < STAGE ? next : 0;
        gameAudio.route(gameplay, audioWorld, next == JOURNEY, journeyBoard);
        if (next == HOME && outgoing != null) gameAudio.play(surface, "homeEnter");
        if (retiringDeveloperMerge != null) {
            retiringDeveloperMerge.dispose();
            retiringDeveloperMerge = null;
        }
        if (next != STAGE && developerMerge != null) {
            developerMerge.dispose();
            developerMerge = null;
        }
        if (surface.getParent() == null) routeHost.addView(surface);
        if (surface instanceof ForestStageView stage) stage.setPrepareResultWorld(this::prepareResultWorld);
        surface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        refreshCollectionUnread();
        routeHost.requestApplyInsets();
        if (!waitingForScene && surface instanceof ReleaseWorldView world) {
            world.whenSceneReady(() -> {
                world.revealPreparedScene();
                world.completeEntry();
                if (resumed) setIdle(true);
            });
        }
        if (resumed && !waitingForScene) setIdle(true);
        if (surface instanceof ForestStageView stage && !waitingForScene) {
            waitingForScene = true;
            stage.whenSceneReady(() -> {
                if (surface != stage || isDestroyed()) return;
                readyEntry = () -> {
                    waitingForScene = false;
                    stage.afterEntry();
                };
                startReadyEntry();
            });
        }
    }

    // Only the mounted World can supersede its own entrance. Once a World has
    // dispatched Stage or Hub, duplicate Back cannot retarget that transaction.
    private void leaveWorld() {
        if (!(surface instanceof ReleaseWorldView world) || destination != route || collection != null) {
            return;
        }
        if (world.dismissCard()) return;
        finishCollectionReturn();
        world.playBackContact();
        if (worldReturn == JOURNEY) worldOffsets[route] = world.scrollOffset();
        returnedBoard = 0;
        world.beginExit(motion != null);
        readyEntry = null;
        waitingForScene = false;
        cancelMotion();
        navigate(worldReturn);
    }

    private void cancelMotion() {
        pendingCollection = null;
        if (motion != null) {
            Animator cancelled = motion;
            motion = null;
            cancelled.cancel();
        }
    }

    private void finishCollectionReturn() {
        if (!collectionReturning) return;
        collectionReturning = false;
        surface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    private void showCollection(int world, boolean arcade) {
        if (!canOpenCollection(surface)) return;
        CollectionRequest request = new CollectionRequest(surface, world, arcade);
        if (motion != null) {
            if (pendingCollection == null) pendingCollection = request;
            return;
        }
        openCollection(request);
    }

    private boolean canOpenCollection(View origin) {
        if (origin != surface || collection != null || collectionReturning || tutorialFarewell != null
                || !resumed || !hasWindowFocus() || !interactiveEntrance()) return false;
        if (origin instanceof JourneyHubView hub) return hub.canOpenCollection();
        return origin instanceof ReleaseWorldView world && world.canOpenCollection();
    }

    private void openCollection(CollectionRequest request) {
        View origin = request.origin();
        if (!canOpenCollection(origin)) return;
        if (origin instanceof JourneyHubView hub) hub.playCollectionContact();
        else ((ReleaseWorldView) origin).playCollectionContact();
        AndroidHaptics.contact(routeHost);
        gameAudio.collectionVoice(routeHost);
        gameAudio.play(routeHost, "cta");
        if (request.arcade() && origin instanceof JourneyHubView hub) hub.pauseIdle();
        else setIdle(false);
        origin.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setCollectionIcon(origin, true);
        boolean reduced = !ValueAnimator.areAnimatorsEnabled();
        List<Animator> exit = collectionOriginMotion(origin, false, reduced, 0);
        collection = new ReleaseCollectionView(this, request.arcade(), request.world(), journeySaveDirectory,
                ReleaseMotion.remainingHeaderHandoff(exit), () -> {
            ReleaseCollectionView closed = collection;
            if (closed == null || origin != surface) return;
            collectionReturning = true;
            collection = null;
            routeHost.removeView(closed);
            List<Animator> entry = collectionOriginMotion(origin, true, reduced, closed.returnHandoff());
            origin.setVisibility(View.VISIBLE);
            setCollectionIcon(origin, false);
            refreshCollectionUnread();
            play(entry, () -> {
                finishCollectionReturn();
            });
        });
        ReleaseCollectionView incoming = collection;
        play(exit, () -> {
            if (collection != incoming || origin != surface || isDestroyed()) return;
            origin.setVisibility(View.INVISIBLE);
            routeHost.addView(incoming, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            routeHost.requestApplyInsets();
        });
    }

    private List<Animator> collectionOriginMotion(View origin, boolean entering, boolean reduced, long handoff) {
        if (origin instanceof JourneyHubView hub) return hub.motion(entering, reduced, handoff);
        return ((ReleaseWorldView) origin).motion(entering, reduced, handoff);
    }

    private void refreshCollectionUnread() {
        cancelCollectionBadgeReader();
        if (route != JOURNEY && (route < FOREST || route >= STAGE || worldReturn == DEVELOPER)) return;
        View origin = surface;
        Thread reader = new Thread(() -> {
            String encoded = NativeWorldLayout.journeyBackpack(journeySaveDirectory, 0);
            if (encoded == null || Thread.currentThread().isInterrupted()) return;
            try {
                org.json.JSONArray items = new org.json.JSONArray(encoded);
                boolean unread = false;
                for (int index = 0; index < items.length(); index++) {
                    if (items.getJSONObject(index).optBoolean("unread")) {
                        unread = true;
                        break;
                    }
                }
                boolean show = unread;
                Thread owner = Thread.currentThread();
                runOnUiThread(() -> {
                    if (collectionBadgeReader != owner || surface != origin || isDestroyed()) return;
                    collectionBadgeReader = null;
                    if (origin instanceof JourneyHubView hub) hub.setCollectionUnread(show);
                    if (origin instanceof ReleaseWorldView world) world.setCollectionUnread(show);
                });
            } catch (org.json.JSONException invalid) {
                android.util.Log.w("StackToSixCollection", "Invalid Backpack alert projection", invalid);
            }
        }, "journey-backpack-alert");
        collectionBadgeReader = reader;
        reader.start();
    }

    private void cancelCollectionBadgeReader() {
        Thread retired = collectionBadgeReader;
        collectionBadgeReader = null;
        if (retired != null) retired.interrupt();
    }

    private void setCollectionIcon(View origin, boolean open) {
        if (origin instanceof JourneyHubView hub) hub.setCollectionIcon(open);
        if (origin instanceof ReleaseWorldView world) world.setCollectionIcon(open);
    }

    private void leaveHub() {
        if ((route != JOURNEY && route != ARCADE) || destination != route || collection != null
                || !(surface instanceof JourneyHubView hub) || hub.dismissArcadeMode()) return;
        finishCollectionReturn();
        hub.playBackContact();
        readyEntry = null;
        waitingForScene = false;
        cancelMotion();
        navigate(HOME);
    }

    private void navigate(int next) {
        navigate(next, false);
    }

    private void navigate(int next, boolean replaceCurrent) {
        navigate(next, replaceCurrent, false);
    }

    private void navigate(int next, boolean replaceCurrent, boolean directFirstPlay) {
        if (!canStartNavigation() || !replaceCurrent && next == route || (next == DEVELOPER && !BuildConfig.DEBUG)) {
            return;
        }
        if (next == HOME || (next == JOURNEY && route != HOME) || (next == SETTINGS && route == DEVELOPER)) {
            if (surface instanceof ReleaseSettingsView settings) settings.playBackContact();
            if (route != STAGE) AndroidHaptics.contact(routeHost);
            if (route == DEVELOPER) AndroidGameAudio.modalClose(routeHost);
            else gameAudio.play(routeHost, "back");
        } else if (next == DEVELOPER) {
            if (surface instanceof ReleaseSettingsView settings) settings.playDeveloperContact();
            AndroidHaptics.contact(routeHost);
            gameAudio.play(routeHost, "cta");
            gameAudio.play(routeHost, "modalWhoosh");
        }
        // Starting from a mounted entrance preserves its painted pose. The
        // cancelled animator can no longer run its completion or start idle.
        cancelMotion();
        setIdle(false);
        destination = next;
        if (directFirstPlay) {
            prepareFirstPlayBoard();
            return;
        }
        boolean reduced = !ValueAnimator.areAnimatorsEnabled();
        if (reduced) {
            mount(next);
            restartingStage = false;
            return;
        }

        ReleaseWorldView preparedWorld = null;
        if (next >= FOREST && next < STAGE) {
            preparedWorld = createWorld(next);
            preparedWorld.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            routeHost.addView(preparedWorld, 1);
            routeHost.requestApplyInsets();
        }
        ReleaseWorldView incomingWorld = preparedWorld;
        long outgoingEpoch = SystemClock.uptimeMillis();
        boolean restarting = restartingStage;
        boolean arcadeMenuEntry = route == ARCADE && next == STAGE;
        boolean topToTop = route != HOME && next != HOME;
        play(routeMotion(false, 0), () -> {
            waitingForScene = true;
            mount(next, incomingWorld);
            restartingStage = false;
            View incoming = surface;
            if (arcadeMenuEntry && incoming instanceof ForestStageView stage) stage.prepareArcadeAnnouncement();
            if (incoming instanceof ForestStageView stage && stageReturn >= FOREST && stageReturn < STAGE && !restarting) {
                playJourneyEntry(stage);
                return;
            }
            Runnable begin = () -> {
                if (surface != incoming || isDestroyed()) return;
                readyEntry = () -> {
                    waitingForScene = false;
                    long handoff = topToTop ? Math.max(0, 671 - (SystemClock.uptimeMillis() - outgoingEpoch)) : 0;
                    if (arcadeMenuEntry && incoming instanceof ForestStageView stage) {
                        ArcadeRoundCue cue = stage.arcadeEntryCue();
                        if (cue != null) {
                            playArcadeEntry(stage, cue);
                            return;
                        }
                    }
                    List<Animator> tracks = routeMotion(true, handoff);
                    if (incoming instanceof ReleaseWorldView world) world.revealPreparedScene();
                    play(tracks, () -> {
                        if (incoming instanceof ForestStageView stage) stage.afterEntry();
                        if (incoming instanceof ReleaseWorldView world) world.completeEntry();
                    });
                };
                startReadyEntry();
            };
            if (incoming instanceof ReleaseWorldView world) world.whenSceneReady(begin);
            else if (incoming instanceof ForestStageView stage) stage.whenSceneReady(begin);
            else begin.run();
        });
    }

    private void prepareFirstPlayBoard() {
        View outgoing = surface;
        ForestStageView stage = createStage();
        waitingForScene = true;
        stage.setVisibility(View.INVISIBLE);
        stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        routeHost.addView(stage, routeHost.indexOfChild(outgoing));
        routeHost.requestApplyInsets();
        stage.whenSceneReady(() -> {
            if (surface != outgoing || isDestroyed()) return;
            readyEntry = () -> {
                Runnable reveal = () -> {
                    mount(STAGE, null, stage);
                    waitingForScene = false;
                    stage.setVisibility(View.VISIBLE);
                    stage.afterEntry();
                };
                if (ValueAnimator.areAnimatorsEnabled()) play(routeMotion(false, 0), reveal);
                else reveal.run();
            };
            startReadyEntry();
        });
    }

    private void playArcadeEntry(ForestStageView stage, ArcadeRoundCue cue) {
        arcadeEntryCover = cue;
        stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        routeHost.addView(cue, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        play(List.of(cue.entryMotion()), () -> {
            arcadeEntryCover = null;
            gameAudio.stopOwner(cue);
            routeHost.removeView(cue);
            play(stage.motion(true), () -> {
                stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                stage.afterEntry();
            });
        });
    }

    private void playJourneyEntry(ForestStageView stage) {
        boolean beach = stageBoard > 10 && stageBoard <= 20;
        boolean variation = beach ? nextBeachVariation : stageBoard > 20
                && java.util.concurrent.ThreadLocalRandom.current().nextBoolean();
        if (beach) nextBeachVariation = !nextBeachVariation;
        JourneyStageTransitionView cover = new JourneyStageTransitionView(this, stageBoard, variation);
        journeyCover = cover;
        stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        routeHost.addView(cover, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        if (!resumed || !hasWindowFocus()) cover.setForeground(false);
        cover.whenPrepared(() -> {
            if (surface != stage || journeyCover != cover || isDestroyed()) return;
            readyEntry = () -> {
                if (cover.hasScene()) {
                    play(List.of(cover.sceneMotion()), () -> {
                        cover.holdPaper();
                        stage.whenSceneReady(() -> stage.whenCoveredBoardPainted(() -> finishJourneyEntry(stage, cover)));
                    });
                } else {
                    stage.whenSceneReady(() -> finishJourneyEntry(stage, cover));
                }
            };
            startReadyEntry();
        });
    }

    private void finishJourneyEntry(ForestStageView stage, JourneyStageTransitionView cover) {
        if (surface != stage || journeyCover != cover || isDestroyed()) return;
        readyEntry = () -> {
            waitingForScene = false;
            List<Animator> entry = new java.util.ArrayList<>(stage.motion(true));
            if (cover.hasScene()) entry.add(ReleaseMotion.fade(cover, false, 160, 0));
            play(entry, () -> {
                journeyCover = null;
                routeHost.removeView(cover);
                stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                stage.afterEntry();
            });
        };
        startReadyEntry();
    }

    private void startReadyEntry() {
        if (readyEntry == null || !resumed || (journeyCover != null || preparedResultWorld != null || preparingArcadeRound != null
                || surface instanceof ForestStageView && stageReturn == ARCADE) && !hasWindowFocus()) return;
        Runnable begin = readyEntry;
        readyEntry = null;
        begin.run();
    }

    private List<Animator> routeMotion(boolean entering, long handoff) {
        if (surface instanceof ReleaseHomeView view) {
            return view.motion(entering, false);
        }
        if (surface instanceof JourneyHubView view) {
            return view.motion(entering, false, handoff);
        }
        if (surface instanceof ForestStageView stage) {
            return stage.motion(entering);
        }
        if (surface instanceof ReleaseSettingsView view) return view.motion(entering, handoff);
        return ((ReleaseWorldView) surface).motion(entering, false, handoff);
    }

    private void play(List<Animator> tracks, Runnable complete) {
        AnimatorSet transaction = new AnimatorSet();
        transaction.playTogether(tracks);
        transaction.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (motion == transaction) {
                    motion = null;
                    complete.run();
                    if (resumed && motion == null && !waitingForScene) {
                        setIdle(true);
                        CollectionRequest requested = pendingCollection;
                        pendingCollection = null;
                        if (requested != null) openCollection(requested);
                    }
                }
            }
        });
        motion = transaction;
        transaction.start();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            boolean returningBack = collectionReturning && resumed && hasWindowFocus()
                    && (surface instanceof ReleaseWorldView world && world.hitsVisibleBack(event)
                    || surface instanceof JourneyHubView hub && hub.hitsVisibleBack(event));
            touchSurface = tutorialFarewell != null || canStartNavigation() || returningBack ? surface : null;
        }
        boolean delivered = touchSurface != null && touchSurface == surface;
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) touchSurface = null;
        return !delivered || super.dispatchTouchEvent(event);
    }

    @Override
    public void onBackPressed() {
        if (tutorialFarewell != null) return;
        if (studioIntro != null || arcadeEntryCover != null || route == STAGE && stageReturn == ARCADE && navigationBusy()) return;
        if (collectionReturning) {
            if (surface instanceof ReleaseWorldView) leaveWorld();
            else if (surface instanceof JourneyHubView) leaveHub();
            return;
        }
        if (collection != null) {
            if (collection.isAttachedToWindow()) collection.requestClose();
            return;
        }
        if (route == DEVELOPER) {
            navigate(SETTINGS);
        } else if (route == SETTINGS) {
            if (surface instanceof ReleaseSettingsView settings && settings.dismissStory()) return;
            navigate(HOME);
        } else if (route == STAGE) {
            if (surface instanceof ForestStageView stage && stage.dismissJourneyResult()) return;
            if (surface instanceof ForestStageView stage && stage.dismissHistory()) return;
            if (surface instanceof ForestStageView stage && stage.dismissExitConfirmation()) return;
            if (surface instanceof ForestStageView stage && stage.dismissBackpack()) return;
            if (surface instanceof ForestStageView stage) stage.openExitConfirmation();
        } else if (route == JOURNEY || route == ARCADE) {
            leaveHub();
        } else if (route > JOURNEY) {
            leaveWorld();
        } else if (motion == null) {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        resumed = false;
        pendingCollection = null;
        hapticGovernor.reset();
        if (tutorialFarewell != null) tutorialFarewell.setForeground(false);
        gameAudio.setForeground(false);
        if (studioIntro != null) studioIntro.setActive(false);
        if (journeyCover != null) journeyCover.setForeground(false);
        if (surface instanceof ReleaseHomeView view) view.pauseIdle();
        if (surface instanceof JourneyHubView view) view.pauseIdle();
        if (surface instanceof ReleaseWorldView view) view.pauseIdle();
        if (collection != null) collection.setForeground(false);
        if (motion != null) {
            motion.pause();
        }
        super.onPause();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
            }
        } else {
            View decor = getWindow().getDecorView();
            decor.setSystemUiVisibility(decor.getSystemUiVisibility()
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        refreshDialogAudioFocus();
        hideSystemBars();
        if (studioIntro != null) studioIntro.setActive(hasWindowFocus());
        if (journeyCover != null) journeyCover.setForeground(hasWindowFocus());
        if (collection != null) collection.setForeground(hasWindowFocus());
        if (tutorialFarewell != null) tutorialFarewell.setForeground(hasWindowFocus());
        startReadyEntry();
        if (motion == null && !waitingForScene) setIdle(true);
        if (motion != null && (hasWindowFocus() || journeyCover == null && arcadeEntryCover == null
                && collection == null && !collectionReturning && !hasConfirmedBoardExit())) {
            motion.resume();
        }
    }

    private boolean hasConfirmedBoardExit() {
        return surface instanceof ForestStageView stage && stage.hasConfirmedBoardExit();
    }

    void refreshDialogAudioFocus() {
        boolean privacyFocused = surface instanceof ReleaseSettingsView settings && settings.hasPrivacyDialog();
        boolean rewardFocused = developerTools != null && developerTools.hasFocusedReward();
        if (gameAudio != null)
            gameAudio.setForeground(resumed && (hasWindowFocus() || privacyFocused || rewardFocused));
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) pendingCollection = null;
        refreshDialogAudioFocus();
        if (hasFocus) hideSystemBars();
        if (tutorialFarewell != null) tutorialFarewell.setForeground(resumed && hasFocus);
        else if (resumed && hasFocus && studioIntro == null && collection == null) {
            presentTutorialFarewellIfNeeded();
        }
        if (studioIntro != null) studioIntro.setActive(resumed && hasFocus);
        if (collection != null) collection.setForeground(resumed && hasFocus);
        if (journeyCover != null) journeyCover.setForeground(resumed && hasFocus);
        if (journeyCover != null || arcadeEntryCover != null || collection != null || collectionReturning
                || preparedResultWorld != null || preparingArcadeRound != null || hasConfirmedBoardExit()
                || surface instanceof ForestStageView && stageReturn == ARCADE && waitingForScene) {
            if (resumed && hasFocus) {
                startReadyEntry();
                if (motion != null && motion.isPaused()) motion.resume();
            } else if (motion != null) {
                motion.pause();
            }
        }
    }

    @Override
    protected void onStop() {
        if (studioIntro != null) studioIntro.finish();
        if (surface instanceof ForestStageView stage) stage.saveSuspendedBoard();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (studioIntro != null) {
            studioIntro.close();
            studioIntro = null;
        }
        readyEntry = null;
        journeyCover = null;
        arcadeEntryCover = null;
        preparedResultWorld = null;
        preparingArcadeRound = null;
        cancelCollectionBadgeReader();
        setIdle(false);
        cancelMotion();
        routeHost.removeAllViews();
        if (developerTools != null) developerTools.dispose();
        if (developerMerge != null) developerMerge.dispose();
        if (retiringDeveloperMerge != null) retiringDeveloperMerge.dispose();
        gameAudio.close();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (destination == STAGE) {
            outState.putLong("forestStageSeed", stageSeed);
            outState.putInt("stageBoard", stageBoard);
            outState.putInt("arcadeVariant", arcadeVariant);
            outState.putBoolean("forestObjectiveSeen", surface instanceof ForestStageView stage && stage.objectiveAcknowledged());
            outState.putBoolean("forestGuideDismissed", surface instanceof ForestStageView stage && stage.guideDismissed());
        }
        if (surface instanceof ReleaseWorldView world && worldReturn == JOURNEY) worldOffsets[route] = world.scrollOffset();
        outState.putIntArray("worldOffsets", worldOffsets);
        outState.putInt("worldReturn", worldReturn);
        outState.putInt("stageReturn", stageReturn);
        outState.putInt("previewFixture", previewFixture);
        outState.putInt(HOME_PAGE, home.selectedPage());
        outState.putInt(ROUTE, developerMerge != null ? DEVELOPER : destination);
        super.onSaveInstanceState(outState);
    }
}
