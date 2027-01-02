package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;

@SuppressLint("ViewConstructor")
final class JourneyHubView extends FrameLayout {
    private static final int[] WORLDS = {R.drawable.forest_island, R.drawable.area55_island, R.drawable.beach_island};
    private static final int[] NAMES = {R.string.forest, R.string.area55, R.string.beach};
    private static final int[] ARCADE_ISLANDS = {
        R.drawable.arcade_endurance_island, R.drawable.arcade_lucky_island, R.drawable.arcade_slow_island
    };
    private static final ArcadeMode[] ARCADE_ORDER = {ArcadeMode.ENDURANCE, ArcadeMode.LUCKY, ArcadeMode.SLOW_BURN};
    private final boolean arcade;
    private final java.util.function.IntConsumer onArcadePlay;
    private ArcadeModeCard modeCard;
    private Animator islandContact;
    private final ReleaseNavigationHeader header;
    private final ScrollView scroll;
    private final FrameLayout islands;
    private final FrameLayout[] units = new FrameLayout[WORLDS.length];
    private final FrameLayout[] banners = new FrameLayout[WORLDS.length];
    private final float[] bannerOffset = new float[WORLDS.length];
    private final ImageView[] art = new ImageView[WORLDS.length];
    private final FrameLayout[] arcadeFloat = new FrameLayout[WORLDS.length];
    private final FrameLayout[] arcadeTilt = new FrameLayout[WORLDS.length];
    private final FrameLayout[] flags = new FrameLayout[WORLDS.length];
    private final TextView[] counters = new TextView[WORLDS.length];
    private record Cloud(int artwork, int x, int y, int width, float alpha,
                         int dx, int dy, long period, float grow) {}
    private static final Cloud[] CLOUD_PLAN = {
        new Cloud(R.drawable.cloud_left, -70, -6, 272, .78f, 8, -5, 7300, .03f),
        new Cloud(R.drawable.hub_cloud_forest_two, -92, 58, 188, .74f, 7, 4, 6800, .025f),
        new Cloud(R.drawable.cloud_left, 100, 6, 248, .76f, 7, -5, 7100, .03f),
        new Cloud(R.drawable.cloud_middle, 200, 138, 166, .72f, -7, 5, 6700, .02f),
        new Cloud(R.drawable.cloud_middle, -34, 76, 286, .8f, 8, -5, 6400, .02f),
        new Cloud(R.drawable.hub_cloud_forest_one, 214, 58, 184, .72f, -7, 6, 5800, .04f),
        new Cloud(R.drawable.cloud_left, 24, 222, 214, .78f, -9, 5, 7200, .02f),
        new Cloud(R.drawable.cloud_middle, 168, 240, 198, .76f, 7, -5, 6900, .03f),
        new Cloud(R.drawable.hub_cloud_small_left, -22, 400, 176, .68f, 8, 5, 6100, .05f),
        new Cloud(R.drawable.cloud_middle, 136, 418, 236, .78f, -8, 6, 6600, .03f),
        new Cloud(R.drawable.hub_cloud_forest_one, 32, 576, 214, .72f, 7, -5, 5900, .04f),
        new Cloud(R.drawable.cloud_left, 198, 598, 184, .68f, -7, 5, 7100, .03f),
        new Cloud(R.drawable.cloud_middle, -10, 632, 198, .62f, -6, 4, 7600, .04f)
    };
    private final ImageView[] clouds = new ImageView[CLOUD_PLAN.length];
    private static final int[] WORLD_IDS = {1, 3, 2};
    private static final long ARCADE_CONTACT_MS = 480;
    private static final float[] ARCADE_TILT_TIMES = {0, .28f, .58f, .78f, 1};
    private static final float[] ARCADE_TILT_X = {0, -2.1f, 1.55f, -.35f, 0};
    private static final float[] ARCADE_TILT_Y = {0, 7.2f, -6.4f, 2, 0};
    private static final float[] ARCADE_TILT_Z = {-.35f, .9f, -.8f, .2f, -.35f};
    private static final float[] ARCADE_TILT_DEPTH = {0, 10, 7, 3, 0};
    private static final float[] ARCADE_TILT_SCALE = {1, 1.012f, 1.008f, 1.004f, 1};
    private static final float ARCADE_CAMERA_DISTANCE = 720;

    private static final float[] FLAG_ANGLE = {-15, 2, 0};
    private static final float[] FLAG_TIMES = {0,.14f,.29f,.46f,.61f,.76f,.9f,1};
    private static final float[] FLAG_SWING = {0,1,-1.7f,2.5f,-.65f,-2.1f,1.25f,0};
    private int selectedIsland = -1;
    private final String saveDirectory;
    private Thread progressReader;

    JourneyHubView(Context context, Runnable back, java.util.function.IntConsumer openWorld,
                   String saveDirectory, Runnable openCollection) {
        this(context, back, openWorld, saveDirectory, false, null, openCollection);
    }

    JourneyHubView(Context context, Runnable back, java.util.function.IntConsumer openWorld,
                   String saveDirectory, boolean arcade, java.util.function.IntConsumer onArcadePlay,
                   Runnable openCollection) {
        super(context);
        this.arcade = arcade;
        this.onArcadePlay = onArcadePlay;
        this.saveDirectory = saveDirectory;
        setBackgroundColor(Color.rgb(243, 238, 232));
        addView(AppPaperSurface.textureOnly(context, .60f), new LayoutParams(-1, -1));

        scroll = new ScrollView(context) {
            @Override
            public boolean shouldDelayChildPressedState() {
                return false;
            }
        };
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        islands = new FrameLayout(context);
        islands.setClipChildren(false);
        scroll.addView(islands);
        for (int index = 0; index < clouds.length; index++) {
            clouds[index] = image(CLOUD_PLAN[index].artwork(), ImageView.ScaleType.FIT_CENTER);
            clouds[index].setAlpha(CLOUD_PLAN[index].alpha());
            islands.addView(clouds[index]);
        }

        for (int index = 0; index < WORLDS.length; index++) {
            FrameLayout unit = new FrameLayout(context);
            unit.setClipChildren(false);
            unit.setClipToPadding(false);
            units[index] = unit;
            islands.addView(unit);
            FrameLayout reveal = new FrameLayout(context);
            reveal.setClipChildren(false);
            banners[index] = reveal;
            unit.addView(reveal);
            if (arcade) reveal.setVisibility(GONE);
            FrameLayout flag = new FrameLayout(context);
            flags[index] = flag;
            ImageView banner = image(R.drawable.world_flag, ImageView.ScaleType.FIT_CENTER);
            banner.setScaleX(index == 1 ? -1 : 1);
            flag.addView(banner, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            TextView counter = text(R.string.fresh_world_progress, 19, Color.rgb(232, 115, 74));
            counters[index] = counter;
            counter.setIncludeFontPadding(false);
            counter.setSingleLine(true);
            flag.addView(counter, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            flag.setRotation(FLAG_ANGLE[index]);
            reveal.addView(flag, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            art[index] = image(arcade ? ARCADE_ISLANDS[index] : WORLDS[index], ImageView.ScaleType.FIT_CENTER);
            art[index].setContentDescription(getResources().getString(arcade ? ARCADE_ORDER[index].title : NAMES[index]));
            int world = WORLD_IDS[index];
            int choice = index;
            art[index].setSoundEffectsEnabled(false);
            art[index].setOnClickListener(view -> {
                if (unit.getAlpha() <= 0) return;
                if (arcade) {
                    openArcadeMode(choice);
                } else {
                    selectedIsland = choice;
                    AndroidHaptics.contact(this);
                    AndroidGameAudio.cue(this, "cta");
                    AndroidGameAudio.worldVoice(this, world);
                    openWorld.accept(world);
                }
            });
            if (arcade) {
                FrameLayout floating = new FrameLayout(context);
                FrameLayout tilt = new FrameLayout(context);
                floating.setClipChildren(false);
                tilt.setClipChildren(false);
                tilt.setCameraDistance(ARCADE_CAMERA_DISTANCE * getResources().getDisplayMetrics().density);
                arcadeFloat[index] = floating;
                arcadeTilt[index] = tilt;
                unit.addView(floating, new LayoutParams(-1, -1));
                floating.addView(tilt, new LayoutParams(-1, -1));
                tilt.addView(art[index]);
            } else {
                unit.addView(art[index]);
            }
        }

        header = new ReleaseNavigationHeader(context, arcade ? R.string.arcade : R.string.journey,
                R.string.back_to_home, back, arcade ? R.drawable.arcade_box : R.drawable.nav_journey,
                arcade ? R.string.arcade_box : R.string.backpack, openCollection);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, header.paintedHeight()));
    }

    private final java.util.List<Animator> idle = new java.util.ArrayList<>();

    void setIdle(boolean active) {
        if (active && modeCard != null) return;
        header.setBackpackAlertActive(active);
        if (!active && idle.isEmpty()) return;
        if (active && android.animation.ValueAnimator.areAnimatorsEnabled() && !idle.isEmpty()) {
            for (Animator animation : idle) if (animation.isPaused()) animation.resume();
            return;
        }
        for (Animator animation : idle) animation.cancel();
        idle.clear();
        header.resetBackpackIdle();
        if (arcade && !active) return;
        for (ImageView cloud : clouds) resetIdle(cloud, 0);
        for (int index = 0; index < art.length; index++) {
            resetIdle(art[index], 0);
            art[index].setScaleX(artDirection(index));
            resetIdle(flags[index], flagAngle(index));
            if (arcade) {
                resetIdle(arcadeFloat[index], 0);
                resetIdle(arcadeTilt[index], 0);
            }
        }
        if (!active || !android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        float density = getResources().getDisplayMetrics().density;
        for (int index = 0; index < clouds.length; index++) {
            Cloud cloud = CLOUD_PLAN[index];
            idle.add(ReleaseMotion.idlePose(clouds[index], cloud.period(), .5f,
                    2 * cloud.dx() * density, 2 * cloud.dy() * density, 0, cloud.grow(), 0, 0, 1));
        }
        for (int index = 0; index < art.length; index++) {
            int id = WORLD_IDS[index];
            if (arcade) {
                idle.add(arcadeIslandIdle(index, id, density));
                continue;
            }
            ImageView island = art[index];
            FrameLayout flag = flags[index];
            float rest = flagAngle(index);
            long floatTime = id == 1 ? 5200 : id == 2 ? 5700 : 6100;
            idle.add(ReleaseMotion.idleClock(floatTime, clock -> {
                float lift = -3 * density * ReleaseMotion.idlePeak((float) clock.getAnimatedValue(), .5f);
                island.setTranslationY(lift);
                flag.setTranslationY(lift);
            }));
            idle.add(ReleaseMotion.idleClock(id == 1 ? 7600 : id == 2 ? 8350 : 7900, clock -> {
                float phase = (float) clock.getAnimatedValue();
                flag.setRotation(rest + .30f * ReleaseMotion.idleSample(phase, FLAG_TIMES, FLAG_SWING));
            }));
        }
        idle.add(header.backpackIdle());
        for (Animator animation : idle) animation.start();
    }

    private Animator arcadeIslandIdle(int index, int id, float density) {
        FrameLayout floating = arcadeFloat[index];
        FrameLayout tilt = arcadeTilt[index];
        long floatPeriod = id == 1 ? 4400 : id == 2 ? 4850 : 5200;
        long tiltPeriod = 4550 + (id - 1) * 720;
        return ReleaseMotion.idleClock(floatPeriod, clock -> {
            float lift = ReleaseMotion.idlePeak((float) clock.getAnimatedValue(), .5f);
            floating.setTranslationY(-8 * density * lift);
            floating.setRotation(.7f * lift);
            floating.setScaleX(1 + .018f * lift);
            floating.setScaleY(1 + .018f * lift);

            float phase = (clock.getCurrentPlayTime() % tiltPeriod) / (float) tiltPeriod;
            tilt.setRotationX(ReleaseMotion.idleSample(phase, ARCADE_TILT_TIMES, ARCADE_TILT_X));
            tilt.setRotationY(ReleaseMotion.idleSample(phase, ARCADE_TILT_TIMES, ARCADE_TILT_Y));
            tilt.setRotation(ReleaseMotion.idleSample(phase, ARCADE_TILT_TIMES, ARCADE_TILT_Z));
            float depth = ReleaseMotion.idleSample(phase, ARCADE_TILT_TIMES, ARCADE_TILT_DEPTH);
            float scale = ReleaseMotion.idleSample(phase, ARCADE_TILT_TIMES, ARCADE_TILT_SCALE)
                    * ARCADE_CAMERA_DISTANCE / (ARCADE_CAMERA_DISTANCE - depth);
            tilt.setScaleX(scale);
            tilt.setScaleY(scale);
        });
    }

    void pauseIdle() {
        header.setBackpackAlertActive(false);
        for (Animator animation : idle) if (animation.isStarted()) animation.pause();
    }

    void primeEntrance() {
        for (View unit : units) prime(unit);
        for (View cloud : clouds) prime(cloud);
    }

    private void prime(View view) {
        view.setAlpha(0);
        view.setScaleX(.65f);
        view.setScaleY(.65f);
        view.setTranslationY(dp(30));
    }

    private static void resetIdle(View view, float rotation) {
        view.setTranslationX(0);
        view.setTranslationY(0);
        view.setRotation(rotation);
        view.setRotationX(0);
        view.setRotationY(0);
        view.setScaleX(1);
        view.setScaleY(1);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (arcade) return;
        Thread reader = new Thread(() -> {
            Thread owner = Thread.currentThread();
            String progress = NativeWorldLayout.completedCounts(saveDirectory);
            if (progress == null || owner.isInterrupted()) return;
            try {
                org.json.JSONArray counts = new org.json.JSONArray(progress);
                post(() -> {
                    if (progressReader != owner || !isAttachedToWindow()) return;
                    for (int index = 0; index < WORLD_IDS.length; index++) {
                        counters[index].setText(getResources().getString(R.string.world_progress,
                                counts.optInt(WORLD_IDS[index] - 1)));
                    }
                    progressReader = null;
                });
            } catch (org.json.JSONException invalid) {
                android.util.Log.w("StackToSixWorld", "Invalid Journey progress counters", invalid);
            }
        }, "journey-progress");
        progressReader = reader;
        reader.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (islandContact != null) islandContact.cancel();
        modeCard = null;
        Thread reader = progressReader;
        progressReader = null;
        if (reader != null) reader.interrupt();
        setIdle(false);
        super.onDetachedFromWindow();
    }

    java.util.List<Animator> motion(boolean entering, boolean reduced, long handoff) {
        java.util.List<Animator> motions = header.motion(entering, reduced, handoff);
        long[] delays = {80, 170, 260};
        if (!entering) {
            java.util.List<Integer> order = new java.util.ArrayList<>(java.util.List.of(2, 1, 0));
            if (selectedIsland < 0) java.util.Collections.shuffle(order);
            for (int rank = 0; rank < order.size(); rank++) {
                int index = order.get(rank);
                delays[index] = index == selectedIsland ? 0 : rank * (selectedIsland < 0 ? 45L : 65L);
            }
        }
        if (!reduced) {
            for (int index = 0; index < clouds.length; index++) {
                long delay = delays[cloudUnit(index)] + 100 + 14L * index;
                if (entering) {
                    motions.add(ReleaseMotion.spring(clouds[index], true, .65f, dp(30), 560, delay,
                            1.8f, CLOUD_PLAN[index].alpha()));
                } else {
                    motions.add(ReleaseMotion.islandExit(clouds[index], cloudUnit(index) == selectedIsland,
                            delay, true));
                }
            }
        }
        for (int index = 0; index < art.length; index++) {
            if (reduced) {
                motions.add(ReleaseMotion.fade(units[index], entering, entering ? 200 : 160, index * 20L));
                continue;
            }
            motions.add(entering ? ReleaseMotion.spring(units[index], true, .65f, dp(30), 560,
                    delays[index], 1.8f) : ReleaseMotion.islandExit(units[index], index == selectedIsland,
                    delays[index], true));
            if (!arcade) motions.add(bannerMotion(index, entering));
            if (!arcade && !entering && index == selectedIsland) {
                ImageView island = art[index];
                var contact = ReleaseMotion.contactClock(phase -> {
                    island.setTranslationY(dp(1) * ReleaseMotion.contactOffset(phase));
                    island.setScaleX(ReleaseMotion.contactScaleX(phase, 1));
                    island.setScaleY(ReleaseMotion.contactScaleY(phase, 1));
                });
                contact.setDuration(580);
                motions.add(contact);
            }
        }
        return motions;
    }

    private static int cloudUnit(int index) {
        int y = CLOUD_PLAN[index].y();
        return y < 150 ? 0 : y < 440 ? 1 : 2;
    }

    private Animator bannerMotion(int index, boolean entering) {
        FrameLayout banner = banners[index];
        float tuck = index == 1 ? .64f : -.64f;
        if (entering) bannerOffset[index] = tuck;
        banner.setTranslationX(bannerOffset[index] * banner.getWidth());
        var clock = android.animation.ValueAnimator.ofFloat(bannerOffset[index], entering ? 0 : tuck);
        clock.setDuration(entering ? 720 : 320);
        clock.setStartDelay(entering ? index == 0 ? 80 : index == 1 ? 300 : 190 : 0);
        clock.setInterpolator(entering ? new android.view.animation.PathInterpolator(.2f, .88f, .32f, 1.08f)
                : new android.view.animation.PathInterpolator(.56f, -.22f, .78f, .34f));
        clock.addUpdateListener(frame -> {
            bannerOffset[index] = (float) frame.getAnimatedValue();
            banner.setTranslationX(bannerOffset[index] * banner.getWidth());
        });
        return clock;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        int rowHeight = header.rowHeight();
        header.getLayoutParams().height = header.paintedHeight();
        ((LayoutParams) scroll.getLayoutParams()).topMargin = rowHeight;

        if (arcade) {
            layoutArcade(width, height, rowHeight);
            super.onMeasure(widthSpec, heightSpec);
            return;
        }

        int lane = Math.round(Math.min(width, height * 0.75f));
        int artSide = Math.round(lane * 0.65f);
        int fitStep = (height - rowHeight - artSide - dp(30)) / 2;
        int rowStep = Math.max(Math.round(artSide * 0.94f), Math.min(artSide, fitStep));
        // Alpha extents are in the original 390px envelopes, including
        // Forest's vertical centering. Reduce each previously painted gap by 30%.
        float forestExtent = artSide * 344 / 390f;
        float areaExtent = artSide * 358 / 390f;
        int previousForestStep = compactStep(rowStep, forestExtent);
        int previousAreaStep = compactStep(rowStep, areaExtent);
        int forestToArea = compactStep(previousForestStep, forestExtent);
        int areaToBeach = compactStep(previousAreaStep, areaExtent);
        int[] previousTop = {0, previousForestStep, previousForestStep + previousAreaStep};
        int[] topShift = {0, forestToArea - previousTop[1], forestToArea + areaToBeach - previousTop[2]};
        int[] rowTop = {dp(24), dp(24) + forestToArea, dp(24) + forestToArea + areaToBeach};
        int offset = (width - lane) / 2;
        int pad = Math.round(lane * 0.045f);
        islands.getLayoutParams().height = artSide + rowTop[2] + dp(22);
        float cloudScale = lane / 390f;
        for (int index = 0; index < clouds.length; index++) {
            Cloud cloud = CLOUD_PLAN[index];
            int x = offset + Math.round(cloud.x() * cloudScale);
            int y = rowTop[0] + Math.round(cloud.y() * (previousTop[2] / 560f)) + topShift[cloudUnit(index)];
            int cloudWidth = Math.round(cloud.width() * cloudScale);
            float ratio = (float) clouds[index].getDrawable().getIntrinsicHeight()
                    / clouds[index].getDrawable().getIntrinsicWidth();
            place(clouds[index], x, y, cloudWidth, Math.round(cloudWidth * ratio));
        }
        for (int index = 0; index < WORLDS.length; index++) {
            boolean right = index == 1;
            int x = offset + (right ? lane - artSide - pad : pad);
            float flagScale = lane / 390f;
            int flagWidth = Math.round(150 * flagScale);
            int flagHeight = Math.round(flagWidth * 49f / 105f);
            // The rope attaches under the island artwork. Rotate about that
            // end of the rope instead of swinging the entire attachment point.
            int flagX = right ? x - Math.round(88 * flagScale)
                    : x + artSide + Math.round(80 * flagScale) - flagWidth;
            int flagTop = Math.round(artSide / 2f - (index == 0 ? 14 : right ? 26 : 20) * flagScale);
            int unitX = Math.min(x, flagX);
            int unitWidth = Math.max(x + artSide, flagX + flagWidth) - unitX;
            place(units[index], unitX, rowTop[index], unitWidth, artSide);
            units[index].setPivotX(unitWidth * .5f);
            units[index].setPivotY(artSide * .54f);
            place(art[index], x - unitX, 0, artSide, artSide);
            place(banners[index], flagX - unitX, flagTop, flagWidth, flagHeight);
            banners[index].setTranslationX(bannerOffset[index] * flagWidth);
            flags[index].setPivotX(right ? flagWidth : 0);
            flags[index].setPivotY(flagHeight * .18f);
            flags[index].setRotation(flagAngle(index));
            // The cloth occupies the outside end. Only the artwork mirrors.
            boolean tablet = tabletLayout();
            int counterWidth = Math.round(flagWidth * 0.48f);
            int counterX = Math.round(right ? 3 * flagScale : flagWidth * 0.52f - 3 * flagScale);
            int centerY = Math.round(flagHeight * 0.57f + 5 * flagScale);
            int counterHeight = Math.round((tablet ? 28 : 19) * flagScale);
            counters[index].setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (tablet ? 24 : 18) * flagScale);
            place(counters[index], counterX, centerY - counterHeight / 2, counterWidth, counterHeight);
        }
        for (int index = 0; index < clouds.length; index++) {
            LayoutParams unit = (LayoutParams) units[cloudUnit(index)].getLayoutParams();
            LayoutParams cloud = (LayoutParams) clouds[index].getLayoutParams();
            clouds[index].setPivotX(unit.leftMargin + unit.width * .5f - cloud.leftMargin);
            clouds[index].setPivotY(unit.topMargin + unit.height * .54f - cloud.topMargin);
        }
        super.onMeasure(widthSpec, heightSpec);
    }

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
        return modeCard == null;
    }

    void playCollectionContact() {
        header.playTrailingContact();
    }

    void setCollectionIcon(boolean open) {
        header.setTrailingIcon(arcade ? (open ? R.drawable.arcade_box_open : R.drawable.arcade_box)
                : (open ? R.drawable.nav_backpack_open : R.drawable.nav_journey));
    }

    private void layoutArcade(int width, int height, int rowHeight) {
        boolean tablet = tabletLayout();
        float[] ratios = new float[art.length];
        float ratioTotal = 0;
        for (int index = 0; index < art.length; index++) {
            var drawing = art[index].getDrawable();
            ratios[index] = (float) drawing.getIntrinsicHeight() / drawing.getIntrinsicWidth();
            ratioTotal += ratios[index];
        }
        var insets = getRootWindowInsets();
        int bottomInset = insets == null ? 0 : android.os.Build.VERSION.SDK_INT >= 30
                ? insets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.navigationBars()).bottom
                : insets.getStableInsetBottom();
        int top = dp(20);
        int[] rowOffsets = {0, dp(15), dp(34)};
        int[] phoneIslandDrop = {0, dp(12), dp(24)};
        int available = Math.max(0, height - rowHeight - bottomInset - top - dp(20));
        int artWidth = Math.round(1.2f * Math.min(Math.min(width * .676f, dp(tablet ? 382 : 273)),
                Math.max(0, available - dp(40)) / ratioTotal));
        // Fit the staggered artwork inside the navigation-safe viewport.
        float stepGap = (available - rowOffsets[2] - artWidth * ratioTotal) / 2;
        float y = top;
        for (int index = 0; index < art.length; index++) {
            int artHeight = Math.round(artWidth * ratios[index]);
            int x = index == 1 ? width - dp(16) - artWidth : dp(16);
            // The iPhone reference leaves more space for the lower two islands.
            // Apply the phone offsets after fitting the rows so Endurance stays anchored.
            int rowTop = Math.round(y + rowOffsets[index] + (tablet ? 0 : phoneIslandDrop[index]));
            place(units[index], x, rowTop, artWidth, artHeight);
            units[index].setPivotX(artWidth / 2f);
            units[index].setPivotY(artHeight * .54f);
            place(art[index], 0, 0, artWidth, artHeight);
            art[index].setScaleX(artDirection(index));
            y += artHeight + stepGap;
        }
        islands.getLayoutParams().height = Math.max(height - rowHeight,
                Math.round(y - stepGap + rowOffsets[2] + (tablet ? 0 : phoneIslandDrop[2])
                        + bottomInset + dp(20)));
        float cloudScale = Math.min(width, dp(tablet ? 560 : 390)) / 390f;
        int offset = Math.round((width - 390 * cloudScale) / 2);
        for (int index = 0; index < clouds.length; index++) {
            Cloud cloud = CLOUD_PLAN[index];
            var artwork = clouds[index].getDrawable();
            float ratio = (float) artwork.getIntrinsicHeight() / artwork.getIntrinsicWidth();
            int cloudWidth = Math.round(cloud.width() * cloudScale);
            int cloudTop = dp(20) + Math.round((float) cloud.y() * available / 660);
            place(clouds[index], offset + Math.round(cloud.x() * cloudScale), cloudTop,
                    cloudWidth, Math.round(cloudWidth * ratio));
        }
    }

    private void openArcadeMode(int index) {
        if (modeCard != null || !hasWindowFocus()) return;
        pauseIdle();
        selectedIsland = index;
        View island = art[index];
        boolean animated = ValueAnimator.areAnimatorsEnabled();
        if (animated) {
            var contact = ReleaseMotion.contactClock(phase -> {
                island.setScaleX(artDirection(index) * ReleaseMotion.contactScaleX(phase, 1.45f));
                island.setScaleY(ReleaseMotion.contactScaleY(phase, 1.45f));
                island.setTranslationY(dp(1) * 1.6f * ReleaseMotion.contactOffset(phase));
                island.setRotation(ReleaseMotion.arcadeIslandLean(phase));
            });
            contact.setDuration(ARCADE_CONTACT_MS);
            islandContact = contact;
            contact.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (islandContact == animation) islandContact = null;
                }
            });
            contact.start();
        }
        ArcadeMode mode = ARCADE_ORDER[index];
        AndroidHaptics.contact(this);
        AndroidGameAudio.cue(this, "cta");
        String scene = switch (mode) {
            case ENDURANCE -> "arena-endurance";
            case LUCKY -> "arena-grill";
            case SLOW_BURN -> "arena-slow";
        };
        AndroidGameAudio.voice(this, scene);
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.play(this, "arcadeIslandDog" + audio.choose("arcade-island-dog", 11));
        modeCard = new ArcadeModeCard(getContext(), mode, saveDirectory, launch -> {
            ArcadeModeCard finished = modeCard;
            modeCard = null;
            removeView(finished);
            scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            header.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            if (launch) onArcadePlay.accept(mode.bridgeIndex);
            else {
                selectedIsland = -1;
                if (hasWindowFocus()) setIdle(true);
            }
        });
        scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        header.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(modeCard, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        modeCard.enter(animated ? ARCADE_CONTACT_MS / 2 : 0);
    }

    boolean dismissArcadeMode() {
        if (modeCard == null) return false;
        modeCard.requestClose();
        return true;
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (modeCard != null) modeCard.setForeground(focused);
        if (islandContact != null) {
            if (focused && islandContact.isPaused()) islandContact.resume();
            else if (!focused) islandContact.pause();
        }
    }

    private boolean tabletLayout() {
        return getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }

    private float flagAngle(int index) {
        return index == 1 && tabletLayout() ? 6 : FLAG_ANGLE[index];
    }

    private float artDirection(int index) {
        return arcade && index == 1 && tabletLayout() ? -1 : 1;
    }

    private static int compactStep(int step, float paintedExtent) {
        return step - Math.round(Math.max(0, step - paintedExtent) * .30f);
    }

    private void place(View view, int x, int y, int width, int height) {
        LayoutParams params = (LayoutParams) view.getLayoutParams();
        params.width = width;
        params.height = height;
        params.leftMargin = x;
        params.topMargin = y;
        params.gravity = Gravity.TOP;
    }

    private ImageView image(int resource, ImageView.ScaleType scale) {
        ImageView view = new ImageView(getContext());
        view.setImageResource(resource);
        ReleaseMotion.filter(view.getDrawable());
        view.setScaleType(scale);
        return view;
    }

    private TextView text(int resource, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(resource);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        view.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
