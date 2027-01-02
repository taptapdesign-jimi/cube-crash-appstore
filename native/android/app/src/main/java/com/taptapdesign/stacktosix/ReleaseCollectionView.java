package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Visible collection and Story owners for a retained Journey, World or Arcade Hub. */
@SuppressLint("ViewConstructor")
final class ReleaseCollectionView extends FrameLayout {
    private static final String HOLDER = "assets/backpack/dice holder";
    private static final String LOCK = "assets/backpack/lokot@2x.png";
    private static final int BACKPACK_REFERENCE_BOTTOM_INSET_DP = 34;
    private static final int COLLECTION_BOTTOM_PADDING_DP = 16;
    private static final int PAPER_TITLE = 0xffcf9373;
    private record Die(String id, String title, String story, String artwork, int world,
                       boolean unlocked, boolean unread) {}
    private record Cell(Die die, FrameLayout slot, ImageView artwork, BackpackAlertView alert) {}

    private final boolean arcade;
    private final int originWorld;
    private final String saveDirectory;
    private final Runnable finished;
    private final long entryHandoff;
    private final ExecutorService preparation = Executors.newSingleThreadExecutor();
    private final List<Cell> cells = new ArrayList<>();
    private final List<FrameLayout> headings = new ArrayList<>();
    private final ReleaseNavigationHeader header;
    private final ScrollView scroll;
    private final LinearLayout contents;
    private final Rect visibleCard = new Rect();
    private FrameLayout story;
    private StoryPaper storyPaper;
    private StoryArtwork storyArtwork;
    private BoardWildArtwork storyPreview;
    private Runnable pendingStoryEntrance;
    private boolean storyPrimed, storyEntered, storyExiting;
    private double storyPaperIdleStart;
    private ValueAnimator artworkClock;
    private double gridArtworkSeconds;
    private final Rect artworkViewport = new Rect();
    private JourneyCloseControl storyClose;
    private Animator motion;
    private long returnHandoff;
    private boolean closing, foreground;
    private Bitmap leftHolder, rightHolder, lockedHolder, lock;
    private boolean ready, entryPending, entryStarted;
    private Cell pendingSelection;

    ReleaseCollectionView(Context context, boolean arcade, int originWorld, String saveDirectory, long entryHandoff, Runnable finished) {
        super(context);
        this.arcade = arcade;
        this.originWorld = originWorld;
        this.saveDirectory = saveDirectory;
        this.finished = finished;
        this.entryHandoff = entryHandoff;
        setBackgroundColor(0xfff3eee8);
        setClickable(true);
        int name = arcade ? R.string.arcade_box : R.string.backpack;
        int closeLabel = arcade ? R.string.arcade_close_box : R.string.tutorial_close_backpack;
        setAccessibilityPaneTitle(getResources().getText(name));
        addView(AppPaperSurface.textureOnly(context, .60f), new LayoutParams(-1, -1));
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(-1, -1));
        contents = new LinearLayout(context);
        contents.setOrientation(LinearLayout.VERTICAL);
        contents.setClipChildren(false);
        contents.setClipToPadding(false);
        contents.setPadding(dp(32), 0, dp(32), dp(COLLECTION_BOTTOM_PADDING_DP
                + (arcade ? 0 : BACKPACK_REFERENCE_BOTTOM_INSET_DP)));
        if (!arcade) {
            setOnApplyWindowInsetsListener((view, insets) -> {
                int bottomInset = android.os.Build.VERSION.SDK_INT >= 30
                        ? insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars() | WindowInsets.Type.displayCutout()).bottom
                        : insets.getStableInsetBottom();
                int bottomPadding = dp(COLLECTION_BOTTOM_PADDING_DP)
                        + Math.max(dp(BACKPACK_REFERENCE_BOTTOM_INSET_DP), bottomInset);
                if (contents.getPaddingBottom() != bottomPadding) {
                    contents.setPadding(contents.getPaddingLeft(), 0, contents.getPaddingRight(), bottomPadding);
                }
                return insets;
            });
        }
        scroll.addView(contents, new ScrollView.LayoutParams(-1, -2));
        scroll.setVisibility(INVISIBLE);
        scroll.setOnTouchListener((view, event) -> !ready);
        scroll.setOnScrollChangeListener((view, x, y, oldX, oldY) -> {
            admitVisible();
            updateArtworkClock();
        });
        header = new ReleaseNavigationHeader(context, name, closeLabel, this::requestClose,
                0, 0, null, R.drawable.settings_dismiss);
        header.setCloseArtworkSize(24);
        header.setVisibility(INVISIBLE);
        addView(header, new LayoutParams(-1, header.paintedHeight()));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        foreground = hasWindowFocus();
        preparation.execute(() -> {
            String encoded = arcade ? NativeWorldLayout.arcadeBox(saveDirectory)
                    : NativeWorldLayout.journeyBackpack(saveDirectory, originWorld);
            if (encoded == null) {
                post(this::reportLoadFailure);
                return;
            }
            try {
                JSONObject box = arcade ? new JSONObject(encoded) : null;
                JSONArray entries = box == null ? new JSONArray(encoded) : box.getJSONArray("items");
                int catalogTotal = box == null ? 0 : box.getInt("total");
                List<Die> items = new ArrayList<>();
                for (int index = 0; index < entries.length(); index++) {
                    JSONObject die = entries.getJSONObject(index);
                    items.add(new Die(die.getString("id"), die.getString("title"), die.getString("copy"),
                            die.getString("artwork"), die.optInt("world"), die.getBoolean("unlocked"),
                            die.optBoolean("unread")));
                }
                Bitmap left = bitmap(HOLDER + "@2x.png");
                Bitmap right = bitmap(HOLDER + " desno@2x.png"), locked = bitmap(HOLDER + " locked@2x.png");
                Bitmap padlock = bitmap(LOCK);
                post(() -> {
                    if (!isAttachedToWindow() || closing) return;
                    leftHolder = left;
                    rightHolder = right;
                    lockedHolder = locked;
                    lock = padlock;
                    bind(items, catalogTotal);
                });
            } catch (JSONException invalid) {
                android.util.Log.w("StackToSixCollection", "Invalid collection projection", invalid);
                post(this::reportLoadFailure);
            }
        });
    }

    private void reportLoadFailure() {
        if (!isAttachedToWindow() || closing) return;
        android.widget.Toast.makeText(getContext(), R.string.journey_open_failed,
                android.widget.Toast.LENGTH_SHORT).show();
        requestClose();
    }

    private void bind(List<Die> items, int catalogTotal) {
        Map<Integer, List<Die>> sections = new LinkedHashMap<>();
        for (Die die : items) sections.computeIfAbsent(arcade ? 0 : die.world(), id -> new ArrayList<>()).add(die);
        for (Map.Entry<Integer, List<Die>> section : sections.entrySet()) {
            List<Die> dice = section.getValue();
            int name = arcade ? R.string.arcade : switch (section.getKey()) {
                case 1 -> R.string.forest_title;
                case 2 -> R.string.beach_title;
                default -> R.string.area55_title;
            };
            int discovered = 0;
            for (Die die : dice) if (die.unlocked()) discovered++;
            FrameLayout sectionHeader = new FrameLayout(getContext());
            TextView heading = label(28, PAPER_TITLE, true);
            heading.setText(name);
            heading.setAccessibilityHeading(true);
            sectionHeader.addView(heading, captionPosition(Gravity.LEFT));
            TextView count = label(24, 0xffec7045, true);
            count.setText(getResources().getString(R.string.collection_section_count, discovered,
                    arcade ? catalogTotal : dice.size()));
            sectionHeader.addView(count, captionPosition(Gravity.RIGHT));
            headings.add(sectionHeader);
            contents.addView(sectionHeader, new LinearLayout.LayoutParams(-1, dp(100)));
            for (int offset = 0; offset < dice.size(); offset += 3) {
                DiceRow row = new DiceRow(offset + 3 < dice.size());
                contents.addView(row, new LinearLayout.LayoutParams(-1, -2));
                for (int column = 0; column < 3 && offset + column < dice.size(); column++) {
                    row.addView(cell(dice.get(offset + column), (offset + column) % 2 == 1, column != 0), new LayoutParams(1, 1));
                }
            }
        }
        entryPending = true;
        requestLayout();
    }

    private LayoutParams captionPosition(int gravity) {
        LayoutParams params = new LayoutParams(-2, dp(40), Gravity.TOP | gravity);
        params.topMargin = dp(40);
        return params;
    }

    private View cell(Die die, boolean right, boolean alertRight) {
        FrameLayout slot = new FrameLayout(getContext());
        slot.setClipChildren(false);
        slot.setClipToPadding(false);
        Bitmap holder = !die.unlocked() ? lockedHolder : right ? rightHolder : leftHolder;
        ImageView frame = image(0);
        frame.setImageBitmap(holder);
        slot.addView(frame, new LayoutParams(-1, -1));
        IconTapFeedback.Image artwork = new IconTapFeedback.Image(getContext());
        artwork.setScaleType(ImageView.ScaleType.FIT_CENTER);
        artwork.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (!die.unlocked()) artwork.setImageBitmap(lock);
        slot.addView(artwork, new LayoutParams(1, 1, Gravity.CENTER));
        BackpackAlertView alert = new BackpackAlertView(getContext(), R.drawable.backpack_new_die, alertRight, 0, 1);
        alert.setUnread(die.unlocked() && die.unread());
        slot.addView(alert, alert.cellPosition(1));
        slot.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        slot.setContentDescription(die.unlocked() ? die.title()
                : getResources().getString(R.string.gameplay_backpack_locked, die.title()));
        Cell cell = new Cell(die, slot, artwork, alert);
        slot.setTag(cell);
        if (die.unlocked()) {
            slot.setSoundEffectsEnabled(false);
            artwork.contact.bind(slot, true, () -> selectDie(cell));
            slot.setFocusable(true);
        }
        cells.add(cell);
        return slot;
    }

    private void admitVisible() {
        if (!isAttachedToWindow() || !foreground || closing) return;
        for (Cell cell : cells) {
            if (!cell.die().unlocked() || !cell.slot().getGlobalVisibleRect(visibleCard)) continue;
            if (cell.artwork().getDrawable() == null && cell.artwork().getTag() == null) {
                cell.artwork().setTag(Boolean.TRUE);
                preparation.execute(() -> {
                    Bitmap art = bitmap(cell.die().artwork());
                    post(() -> {
                        if (isAttachedToWindow() && !closing) {
                            cell.artwork().setImageBitmap(art);
                            if (arcade) cell.slot().requestLayout();
                            updateArtworkClock();
                        }
                    });
                });
            }
        }
    }

    private void selectDie(Cell cell) {
        if (!entryStarted || !foreground || closing || story != null || pendingSelection != null
                || cell.slot().getAlpha() <= .1f || cell.slot().getScaleX() <= .1f
                || !cell.slot().getGlobalVisibleRect(visibleCard)
                || visibleCard.bottom <= header.rowHeight()) return;
        if (!ready) {
            pendingSelection = cell;
            return;
        }
        openStory(cell.die(), cell.artwork());
    }

    private void openStory(Die die, ImageView source) {
        if (!ready || motion != null || story != null || !foreground || closing || !die.unlocked()) return;
        AndroidHaptics.contact(this);
        AndroidGameAudio.cue(this, "tab");
        updateArtworkClock(false);
        story = new FrameLayout(getContext());
        story.setAccessibilityPaneTitle(die.title());
        story.setClipChildren(false);
        story.setClipToPadding(false);
        story.setBackgroundColor(0x80dcb7a3);
        story.setSoundEffectsEnabled(false);
        story.setOnClickListener(v -> requestClose());
        scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        header.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(story, new LayoutParams(-1, -1));
        storyPaper = new StoryPaper();
        float density = getResources().getDisplayMetrics().density;
        var detailPaper = CollectionDetailArtwork.Paper.fit(getWidth(), getHeight(), density);
        int width = detailPaper.width();
        int textWidth = Math.round(detailPaper.contentWidth() * .8f);
        TextView title = label(32, PAPER_TITLE, true);
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 32 * detailPaper.density());
        CollectionModalTypography.setTitle(title, die.title());
        title.setAccessibilityHeading(true);
        TextView copy = label(18, PAPER_TITLE, false);
        copy.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 18 * detailPaper.unit());
        CollectionModalTypography.setSubtitleRhythm(copy);
        copy.setText(die.story());
        copy.measure(MeasureSpec.makeMeasureSpec(textWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int headingHeight = Math.round(38.4f * detailPaper.unit());
        int copyTop = Math.round(40 * detailPaper.unit()) + headingHeight, copyHeight = copy.getMeasuredHeight();
        storyArtwork = new StoryArtwork(source.getDrawable(), die.id(), displayArtworkLabel(title));
        var insets = getRootWindowInsets();
        int safeHeight = insets == null ? 0 : insets.getStableInsetTop() + insets.getStableInsetBottom();
        var hero = storyArtwork.layout(detailPaper, copyTop + copyHeight, getHeight(), safeHeight);
        story.addView(storyPaper, new LayoutParams(width, hero.cardHeight(), Gravity.CENTER));

        storyClose = new JourneyCloseControl(getContext(), R.string.tutorial_close_die_details, this::requestClose);
        ImageView mark = image(R.drawable.settings_dismiss);
        mark.setImageAlpha(204);
        storyClose.artwork.addView(mark, new LayoutParams(dp(21), dp(21), Gravity.CENTER));
        storyClose.setRotation(8.585f);
        LayoutParams closeParams = new LayoutParams(dp(52), dp(52), Gravity.TOP | Gravity.RIGHT);
        closeParams.topMargin = -dp(4);
        closeParams.rightMargin = -dp(4);
        BackpackModalPaper paper = new BackpackModalPaper(getContext(),
                BitmapFactory.decodeResource(getResources(), R.drawable.tutorial_paper), storyClose.artwork, true);
        storyClose.onPoseChanged(paper::invalidate);
        storyPaper.addView(paper, new LayoutParams(-1, -1));
        storyPaper.addView(title, centerTop(textWidth, headingHeight, Math.round(28 * detailPaper.unit())));
        storyPaper.addView(copy, centerTop(textWidth, copyHeight, copyTop));

        storyPaper.addView(storyArtwork, centerTop(detailPaper.contentWidth(), hero.height(), hero.top()));
        storyPaper.addView(storyClose, closeParams);
        storyPaper.configureDrag(() -> foreground && storyEntered && !storyExiting && motion == null,
                this::requestClose, held -> {
                    if (storyArtwork == null) return;
                    if (held) storyPaper.dragStartedAt = storyArtwork.seconds;
                    else storyPaperIdleStart += storyArtwork.seconds - storyPaper.dragStartedAt;
                }, storyClose);

        if (!ValueAnimator.areAnimatorsEnabled()) {
            readStoryBadge(die.id());
            playStoryAudio(die.id());
            storyEntered = true;
            if ("honey".equals(die.id())) {
                storyArtwork.seconds = .55;
                storyPreview = new BoardWildArtwork(getContext().getAssets(), storyArtwork::invalidate);
                storyPreview.retain(Set.of("honey"));
            }
            return;
        }

        storyClose.setEnabled(false);
        storyArtwork.setEnabled(false);
        storyPaper.setAlpha(0);
        setStoryBackdrop(0);
        JourneyPaperMotion.paintClose(storyClose, 0, getResources().getDisplayMetrics().density);
        pendingStoryEntrance = () -> animate(JourneyPaperMotion.COMPLETE_MS, phase -> {
            float elapsed = phase * JourneyPaperMotion.COMPLETE_MS;
            storyPaper.paint(JourneyPaperMotion.enter(Math.min(1, elapsed / JourneyPaperMotion.DURATION_MS)), 1);
            setStoryBackdrop(GameplayModalMotion.backdropEnter(elapsed));
            JourneyPaperMotion.paintClose(storyClose, elapsed - JourneyPaperMotion.CLOSE_DELAY_MS, getResources().getDisplayMetrics().density);
            paper.invalidate();
        }, () -> {
            storyPaperIdleStart = storyArtwork.seconds;
            storyEntered = true;
            storyClose.setEnabled(true);
            storyArtwork.setEnabled(true);
            updateArtworkClock();
        });
        storyPreview = new BoardWildArtwork(getContext().getAssets(), this::primeStoryIfReady);
        storyPreview.retain(Set.of(storyArtwork.id));
        primeStoryIfReady();
    }

    private void primeStoryIfReady() {
        if (pendingStoryEntrance == null || storyPrimed || !foreground || !isAttachedToWindow()
                || !storyPreview.motionPreparationComplete(storyArtwork.id)) return;
        storyPrimed = true;
        storyPaper.setAlpha(.01f);
        updateArtworkClock();
        storyArtwork.invalidate();
    }

    private void startPrimedStory(StoryArtwork painted) {
        if (storyArtwork != painted || pendingStoryEntrance == null || !foreground || !isAttachedToWindow()) return;
        Runnable enter = pendingStoryEntrance;
        pendingStoryEntrance = null;
        readStoryBadge(painted.id);
        playStoryAudio(painted.id);
        enter.run();
    }

    private void readStoryBadge(String die) {
        for (Cell cell : cells) {
            if (!cell.die().id().equals(die) || !cell.alert().isUnread()) continue;
            if (NativeWorldLayout.markJourneyBackpackRead(saveDirectory, new JSONArray().put(die).toString())) {
                cell.alert().setUnread(false);
            } else {
                android.util.Log.w("StackToSixCollection", "Unable to persist the opened die");
            }
            return;
        }
    }

    private void playStoryAudio(String die) {
        AndroidGameAudio.modalEnter(story);
        speakStory(die);
    }

    private void speakStory(String die) {
        AndroidGameAudio.voice(story, die.equals("bee") ? "dice-detail" : "dice-detail-" + die);
    }

    private String displayArtworkLabel(TextView title) {
        return getResources().getString(R.string.collection_die_artwork, title.getText());
    }

    private void setStoryBackdrop(float opacity) {
        ((ColorDrawable) story.getBackground()).setAlpha(Math.round(128 * opacity));
    }

    private void updateArtworkClock() {
        boolean admitted = storyArtwork == null ? motion == null : storyPrimed && !storyExiting;
        updateArtworkClock(foreground && ready && !closing && admitted && ValueAnimator.areAnimatorsEnabled());
    }

    private void updateArtworkClock(boolean requested) {
        for (Cell cell : cells) {
            if (cell.alert().isUnread()) {
                cell.alert().setMotionActive(requested && story == null
                        && cell.slot().getGlobalVisibleRect(visibleCard)
                        && visibleCard.bottom > header.rowHeight());
            }
        }
        boolean visible = requested && (storyArtwork != null || cells.stream().anyMatch(this::visibleArtwork));
        if (!visible) {
            if (artworkClock != null) artworkClock.cancel();
            artworkClock = null;
            return;
        }
        if (artworkClock != null) return;
        double offset = storyArtwork == null ? gridArtworkSeconds : storyArtwork.seconds;
        artworkClock = ReleaseMotion.idleClock(6800, clock -> {
            double elapsed = offset + clock.getCurrentPlayTime() / 1000.0;
            if (storyArtwork != null) {
                storyArtwork.seconds = elapsed;
                storyArtwork.invalidate();
                if (storyEntered && !storyPaper.dragHoldsIdle()) {
                    long age = Math.max(0, Math.round((elapsed - storyPaperIdleStart) * 1000));
                    float phase = (age % JourneyPaperMotion.IDLE_MS) / (float) JourneyPaperMotion.IDLE_MS;
                    storyPaper.setTranslationY(getResources().getDisplayMetrics().density * JourneyPaperMotion.idleY(phase));
                    float scale = JourneyPaperMotion.idleScale(phase) + JourneyPaperMotion.settledBounce(age, 970) - 1;
                    storyPaper.setScaleX(scale);
                    storyPaper.setScaleY(scale);
                }
            } else {
                gridArtworkSeconds = elapsed;
                for (Cell cell : cells) {
                    if (!visibleArtwork(cell)) continue;
                    float phase = (float) (elapsed * .31 + (cell.die().id().hashCode() & 7) * .075);
                    float wave = (float) Math.sin(phase * 2 * Math.PI);
                    cell.artwork().setTranslationY(dp(3) * wave);
                    cell.artwork().setRotation(2.2f * wave);
                }
            }
        });
        artworkClock.start();
    }

    private boolean visibleArtwork(Cell cell) {
        return cell.die().unlocked() && cell.artwork().getDrawable() != null
                && cell.slot().getGlobalVisibleRect(artworkViewport)
                && artworkViewport.bottom > header.rowHeight();
    }

    private void retireStoryArtwork() {
        updateArtworkClock(false);
        if (storyPreview != null) storyPreview.close();
        storyPreview = null;
        storyArtwork = null;
        pendingStoryEntrance = null;
        storyPrimed = storyEntered = storyExiting = false;
    }


    private final class StoryPaper extends CollectionPaperDrag {
        private double dragStartedAt;
        private final JourneyPaperMotion.Plane plane = new JourneyPaperMotion.Plane();
        private JourneyPaperMotion.Pose pose;
        StoryPaper() {
            super(ReleaseCollectionView.this.getContext());
            setClipChildren(false);
            setClipToPadding(false);
            setClickable(true);
            setRotation(-2.2f);
        }

        void paint(JourneyPaperMotion.Pose pose, float opacity) {
            this.pose = pose;
            setPivotY(getHeight() * .55f);
            setPivotX(getWidth() * .5f);
            setRotation(-2.2f + pose.tilt());
            setTranslationY(getResources().getDisplayMetrics().density * pose.y());
            setScaleX(pose.scale());
            setScaleY(pose.scale());
            setAlpha(opacity);
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (pose == null) {
                super.dispatchDraw(canvas);
                return;
            }
            plane.pose(pose, getWidth(), getHeight(), getResources().getDisplayMetrics().density, dp(920), 1);
            if (!plane.visible()) return;
            int saved = canvas.save();
            canvas.concat(plane.transform());
            super.dispatchDraw(canvas);
            canvas.restoreToCount(saved);
        }
    }

    private final class StoryArtwork extends CollectionDetailArtwork {
        final String id;
        private final IconTapFeedback contact = new IconTapFeedback(this);
        double seconds;
        private boolean frameReceiptPending;

        StoryArtwork(android.graphics.drawable.Drawable fallback, String identity, String description) {
            super(ReleaseCollectionView.this.getContext(), identity, fallback);
            id = artworkId();
            setContentDescription(description);
            setFocusable(true);
            setSoundEffectsEnabled(false);
            setOnClickListener(view -> {
                if (!storyEntered || storyExiting || !foreground) return;
                contact.play();
                speakStory(identity);
            });
        }

        @Override protected void transformArtwork(Canvas canvas, float x, float y) {
            contact.paint(canvas, x, y);
        }

        @Override protected void onDraw(Canvas canvas) {
            paintArtwork(canvas, storyPreview, seconds * (id.equals("bee") ? .4356 : 1),
                    storyPrimed || id.equals("honey"));
            if (storyPrimed && pendingStoryEntrance != null && !frameReceiptPending) {
                frameReceiptPending = true;
                postOnAnimation(() -> {
                    frameReceiptPending = false;
                    startPrimedStory(this);
                });
            }
        }
    }

    private LayoutParams centerTop(int width, int height, int margin) {
        LayoutParams params = new LayoutParams(width, height, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        params.topMargin = margin;
        return params;
    }

    private void enter() {
        entryPending = false;
        entryStarted = true;
        boolean reduced = !ValueAnimator.areAnimatorsEnabled();
        List<Animator> tracks = collectionTracks(true, reduced, entryHandoff);
        header.setVisibility(VISIBLE);
        scroll.setVisibility(VISIBLE);
        playTracks(tracks, this::finishEntry);
    }

    private List<Animator> collectionTracks(boolean entering, boolean reduced, long handoff) {
        List<Animator> tracks = header.motion(entering, reduced, handoff);
        if (reduced) {
            tracks.add(ReleaseMotion.fade(scroll, entering, entering ? 160 : 133, 0));
            return tracks;
        }
        // Capture visible geometry before priming any child transforms.
        int top = scroll.getScrollY(), bottom = top + scroll.getHeight();
        List<View> ordered = new ArrayList<>();
        ordered.addAll(headings);
        for (Cell cell : cells) ordered.add(cell.slot());
        ordered.removeIf(view -> {
            int y = collectionTop(view);
            return y + view.getHeight() <= top || y >= bottom;
        });
        ordered.sort(java.util.Comparator.comparingInt(this::collectionTop));
        int section = 0;
        for (int i = 0; i < ordered.size(); i++) {
            View view = ordered.get(i);
            if (headings.contains(view)) {
                FrameLayout captions = (FrameLayout) view;
                long delay = entering ? 100 + 35L * ++section : 100;
                for (int label = 0; label < captions.getChildCount(); label++) {
                    tracks.add(ReleaseMotion.headerCaption(captions.getChildAt(label), entering,
                            delay + (entering ? label * 83L : 0)));
                }
            } else {
                tracks.add(ReleaseMotion.spring(view, entering, 0, 0, entering ? 560 : 400,
                        entering ? (i + 1) * 35L : 0, entering ? 1.8f : 1.7f));
            }
        }
        return tracks;
    }

    private int collectionTop(View view) {
        return view.getParent() == contents ? view.getTop()
                : ((View) view.getParent()).getTop() + view.getTop();
    }

    long returnHandoff() { return returnHandoff; }

    private void finishEntry() {
        setAlpha(1);
        ready = true;
        admitVisible();
        Cell selected = pendingSelection;
        pendingSelection = null;
        if (selected == null) updateArtworkClock();
        else selectDie(selected);
    }

    void requestClose() {
        if (closing) return;
        if (story != null) {
            if (motion != null) return;
            AndroidGameAudio audio = AndroidGameAudio.from(this);
            if (audio != null) audio.stopOwner(story);
            AndroidHaptics.contact(this);
            AndroidGameAudio.modalClose(this);
            CollectionPaperDrag.Release drag = storyPaper.releaseForClose();
            float idleY = storyPaper.getTranslationY() - drag.y();
            storyExiting = true;
            updateArtworkClock(false);
            storyClose.setEnabled(false);
            storyArtwork.setEnabled(false);
            Runnable remove = () -> {
                retireStoryArtwork();
                removeView(story);
                story = storyPaper = null;
                storyClose = null;
                scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                header.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                admitVisible();
                updateArtworkClock();
            };
            if (pendingStoryEntrance != null) {
                remove.run();
            } else if (ValueAnimator.areAnimatorsEnabled()) {
                animate(JourneyPaperMotion.DURATION_MS, phase -> {
                    setStoryBackdrop(GameplayModalMotion.backdropExit(phase * JourneyPaperMotion.DURATION_MS));
                    storyPaper.paint(JourneyPaperMotion.exit(phase), 1 - Math.max(0, (phase - .18f) / .82f));
                    storyPaper.setTranslationY(storyPaper.getTranslationY() + idleY * (1 - phase));
                    drag.paint(storyPaper, phase);
                }, remove);
            } else remove.run();
            return;
        }
        closing = true;
        header.playBackContact();
        pendingSelection = null;
        AndroidHaptics.contact(this);
        AndroidGameAudio.modalClose(this);
        updateArtworkClock(false);
        cancelMotion();
        finishClose();
    }

    private void finishClose() {
        if (entryStarted) {
            List<Animator> exit = collectionTracks(false, !ValueAnimator.areAnimatorsEnabled(), 0);
            returnHandoff = ReleaseMotion.remainingHeaderHandoff(exit);
            playTracks(exit, finished);
        } else finished.run();
    }

    void setForeground(boolean focused) {
        foreground = focused;
        if (!focused) {
            pendingSelection = null;
            if (storyPaper != null && !storyExiting) storyPaper.cancelDrag();
        }
        if (motion != null) {
            if (focused && motion.isPaused()) motion.resume();
            else if (!focused) motion.pause();
        }
        if (storyClose != null) {
            if (focused) storyClose.resumeFeedback();
            else storyClose.suspendFeedback();
        }
        if (focused) {
            admitVisible();
            primeStoryIfReady();
        }
        updateArtworkClock();
    }

    private void animate(long duration, java.util.function.Consumer<Float> sample, Runnable complete) {
        ValueAnimator next = ValueAnimator.ofFloat(0, 1);
        next.setDuration(duration);
        next.setInterpolator(new LinearInterpolator());
        next.addUpdateListener(animation -> sample.accept((float) animation.getAnimatedValue()));
        runAnimator(next, complete);
    }

    private void playTracks(List<Animator> tracks, Runnable complete) {
        AnimatorSet group = new AnimatorSet();
        group.playTogether(tracks);
        runAnimator(group, complete);
    }

    private void runAnimator(Animator next, Runnable complete) {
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

    private void cancelMotion() {
        Animator old = motion;
        motion = null;
        if (old != null) old.cancel();
    }

    @Override protected void onDetachedFromWindow() {
        pendingSelection = null;
        cancelMotion();
        retireStoryArtwork();
        preparation.shutdownNow();
        super.onDetachedFromWindow();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        LayoutParams scrollBounds = (LayoutParams) scroll.getLayoutParams();
        scrollBounds.topMargin = header.rowHeight();
        float density = getResources().getDisplayMetrics().density;
        int height = MeasureSpec.getSize(heightSpec);
        boolean tablet = width >= dp(600) && height >= dp(850) && height > width;
        float widthScale = tablet ? Math.max(1, width / (820 * density)) : 1;
        scrollBounds.width = tablet ? Math.min(width, Math.round(Math.min(dp(744), width - dp(48)) * widthScale)) : width;
        int horizontalInset = dp(32 * widthScale);
        if (contents.getPaddingLeft() != horizontalInset) {
            contents.setPadding(horizontalInset, 0, horizontalInset, contents.getPaddingBottom());
        }
        scrollBounds.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        header.getLayoutParams().height = header.paintedHeight();
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (entryPending && !closing) enter();
        admitVisible();
    }

    private Bitmap bitmap(String asset) {
        String path = asset.startsWith("./") ? asset.substring(2) : asset;
        try (var source = getContext().getAssets().open(path)) {
            return BitmapFactory.decodeStream(source);
        } catch (IOException unavailable) {
            android.util.Log.w("StackToSixCollection", "Artwork unavailable " + path, unavailable);
            return null;
        }
    }

    private ImageView image(int id) {
        ImageView view = new ImageView(getContext());
        if (id != 0) view.setImageResource(id);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    private TextView label(int size, int color, boolean heavy) {
        TextView view = new TextView(getContext());
        view.setGravity(Gravity.CENTER);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(getResources().getFont(heavy ? R.font.baloo_extra_bold : R.font.baloo_medium));
        return view;
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private final class DiceRow extends FrameLayout {
        private final boolean hasNextRow;

        DiceRow(boolean hasNextRow) {
            super(ReleaseCollectionView.this.getContext());
            this.hasNextRow = hasNextRow;
            setClipChildren(false);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int gap = dp(16);
            int side = Math.max(1, (width - 2 * gap) / 3);
            for (int index = 0; index < getChildCount(); index++) {
                FrameLayout slot = (FrameLayout) getChildAt(index);
                LayoutParams cell = (LayoutParams) slot.getLayoutParams();
                cell.width = cell.height = side;
                cell.leftMargin = index * (side + gap);
                Cell entry = (Cell) slot.getTag();
                if (arcade && entry.die().unlocked()) {
                    BoxPreviewLayout.apply(entry.artwork(), entry.die().id(), side,
                            (LayoutParams) entry.artwork().getLayoutParams());
                } else {
                    int inner = Math.round(side * (slot.isClickable() ? .74f : .56f));
                    entry.artwork().getLayoutParams().width = entry.artwork().getLayoutParams().height = inner;
                }
                BackpackAlertView alert = (BackpackAlertView) slot.getChildAt(2);
                LayoutParams badge = (LayoutParams) alert.getLayoutParams();
                LayoutParams position = alert.cellPosition(side);
                badge.width = position.width;
                badge.height = position.height;
                badge.topMargin = position.topMargin;
                badge.leftMargin = position.leftMargin;
                badge.rightMargin = position.rightMargin;
            }
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(side + (hasNextRow ? dp(20) : 0), MeasureSpec.EXACTLY));
        }
    }
}
