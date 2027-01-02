package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** The iPhone's score-history paper and the handoff back to its retained Unit. */
final class JourneyHistoryView extends FrameLayout {
    private static final long FLIGHT = JourneyPaperMotion.DURATION_MS;
    private static final long ENTRY_HANDOFF = 195;
    private static final long RETURN_HANDOFF = 260;
    private static final PathInterpolator STAT_EASE = new PathInterpolator(.55f, .06f, .68f, .19f);
    private static final int PAPER_TITLE = 0xffcf9373;
    private static final int SCORE = 0xffec7045;

    private final FrameLayout carrier;
    private final PaperPlane plane;
    private final BackpackModalPaper paper;
    private final JourneyCloseControl close;
    private final JourneyPaperMotion.Idle idle = new JourneyPaperMotion.Idle();
    private final ImageView icon;
    private final TextView title, subtitle;
    private final List<FrameLayout> rows = new ArrayList<>();
    private final TextView empty;
    private final float density;
    private final float tilt;
    private final boolean combo;
    private final boolean gameplay;
    private final boolean arcadeScore, arcade;
    private final View tint;
    private final java.util.function.BiConsumer<Boolean, Float> handoff;
    private final Runnable finished;
    private ValueAnimator clock;
    private boolean ready, closing, retired, closeQueued, draggingPaper;
    private boolean entryRequested, entryStarted, entrySoundPlayed;
    private JourneyPaperMotion.Pose paperPose;
    private float downX, downY;
    private float layoutScale = 1;

    JourneyHistoryView(Context context, boolean combo, List<JourneyStageCardView.HistoryPoint> points,
                       JourneyStageCardView.Materials materials,
                       java.util.function.BiConsumer<Boolean, Float> handoff, Runnable finished) {
        this(context, combo, points, materials.paper(),
                combo ? materials.comboIcon() : materials.highScoreIcon(), null, null, null, handoff, finished);
    }

    JourneyHistoryView(Context context, boolean combo, List<JourneyStageCardView.HistoryPoint> points,
                       Bitmap texture, Bitmap artwork, String current, String modeTitle, Integer currentRounds,
                       java.util.function.BiConsumer<Boolean, Float> handoff, Runnable finished) {
        super(context);
        this.combo = combo;
        gameplay = current != null;
        arcadeScore = currentRounds != null;
        arcade = modeTitle != null;
        this.handoff = handoff;
        this.finished = finished;
        density = getResources().getDisplayMetrics().density;
        float angle = 1.75f + ThreadLocalRandom.current().nextFloat();
        tilt = ThreadLocalRandom.current().nextBoolean() ? angle : -angle;
        setClipChildren(false);
        setClipToPadding(false);
        setSoundEffectsEnabled(false);
        setOnClickListener(v -> requestClose());
        int titleRes = gameplay ? (combo ? R.string.board_history_combo : R.string.board_history_score)
                : combo ? R.string.journey_card_combo_history : R.string.journey_card_score_history;
        setAccessibilityPaneTitle(getResources().getText(titleRes));
        tint = new View(context);
        tint.setBackgroundColor(0x80dcb7a3);
        tint.setAlpha(0);
        tint.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (gameplay) addView(tint, new LayoutParams(-1, -1));

        carrier = new FrameLayout(context);
        carrier.setClipChildren(false);
        carrier.setClipToPadding(false);
        carrier.setClickable(true);
        carrier.setAlpha(0);
        carrier.setSoundEffectsEnabled(false);
        addView(carrier, new LayoutParams(1, 1));
        plane = new PaperPlane(context);
        plane.setClipChildren(false);
        plane.setClipToPadding(false);
        carrier.addView(plane, new LayoutParams(-1, -1));

        close = new JourneyCloseControl(context, R.string.journey_card_close_history, this::requestClose);
        close.setRotation(tilt < 0 ? 8.585f : -8.585f);
        close.setEnabled(false);
        ImageView mark = image(null);
        mark.setImageResource(R.drawable.settings_dismiss);
        mark.setImageAlpha(204);
        close.artwork.addView(mark, new LayoutParams(dp(24), dp(24), Gravity.CENTER));
        paper = new BackpackModalPaper(context, texture, close.artwork, true);
        close.onPoseChanged(paper::invalidate);
        plane.addView(paper, new LayoutParams(-1, -1));

        icon = image(artwork);
        plane.addView(icon, new LayoutParams(1, 1));
        title = label(getResources().getText(titleRes), R.font.baloo_extra_bold, PAPER_TITLE);
        title.setAccessibilityHeading(true);
        plane.addView(title, new LayoutParams(1, 1));
        int subtitleRes = gameplay ? (combo ? R.string.board_history_combo_subtitle : R.string.board_history_score_subtitle)
                : combo ? R.string.journey_card_combo_subtitle : R.string.journey_card_score_subtitle;
        subtitle = label(modeTitle == null ? getResources().getText(subtitleRes) : modeTitle, R.font.baloo_medium, PAPER_TITLE);
        if (gameplay && combo) subtitle.setSingleLine(false);
        plane.addView(subtitle, new LayoutParams(1, 1));
        if (gameplay) {
            FrameLayout row = row(current, getResources().getString(R.string.board_history_current), texture, -1, currentRounds);
            rows.add(row);
            plane.addView(row, new LayoutParams(1, 1));
        }
        for (int i = 0; i < points.size(); i++) {
            JourneyStageCardView.HistoryPoint point = points.get(i);
            FrameLayout row = row(point.value(), dateText(point.timestampMillis()), texture, i, point.roundsWon());
            rows.add(row);
            plane.addView(row, new LayoutParams(1, 1));
        }
        empty = rows.isEmpty() ? label(getResources().getText(R.string.journey_card_no_history),
                R.font.baloo_medium, PAPER_TITLE) : null;
        if (empty != null) plane.addView(empty, new LayoutParams(1, 1));
        plane.addView(close, new LayoutParams(1, 1));
        carrier.setAlpha(0);
    }

    private FrameLayout row(String value, String date, Bitmap texture, int index, Integer roundsWon) {
        FrameLayout row = new FrameLayout(getContext());
        float[] tilts = {-.7f, .55f, -.18f};
        if (index >= 0 || arcadeScore) {
            if (index >= 0) row.setRotation(tilts[index % tilts.length]);
            row.setBackground(new ReleaseSettingsView.WrinkledPaper(texture, dp(22), 0, .5f, true));
            row.setElevation(dp(4));
            row.setOutlineAmbientShadowColor(0xffad6633);
            row.setOutlineSpotShadowColor(0xffad6633);
        }
        TextView amount = label(value, R.font.baloo_bold, SCORE);
        amount.setGravity(combo ? Gravity.CENTER : Gravity.CENTER_VERTICAL | Gravity.LEFT);
        amount.setAutoSizeTextTypeUniformWithConfiguration(17, 30, 1, TypedValue.COMPLEX_UNIT_DIP);
        TextView stamp = label(date, R.font.baloo_medium, PAPER_TITLE);
        stamp.setGravity(combo ? Gravity.CENTER : Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        View divider = new View(getContext());
        divider.setBackgroundColor(0x59cf9373);
        row.setContentDescription(value + ", " + date);
        row.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        for (View part : new View[]{amount, divider, stamp}) {
            part.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(part, new LayoutParams(1, 1));
        }
        if (arcadeScore) {
            String rounds = roundsWon == null ? "—" : roundsWon == 0 ? "0"
                    : String.format(java.util.Locale.getDefault(), "%02d", roundsWon);
            String caption = getResources().getString(R.string.arcade_score_rounds_won, rounds);
            TextView detail = label(caption, R.font.baloo_medium, PAPER_TITLE);
            detail.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            detail.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(detail, new LayoutParams(1, 1));
            row.setContentDescription(value + ", " + date + ", " + caption);
        }
        return row;
    }

    private ImageView image(Bitmap bitmap) {
        ImageView view = new ImageView(getContext());
        view.setImageBitmap(bitmap);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ReleaseMotion.filter(view.getDrawable());
        return view;
    }

    private TextView label(CharSequence text, int font, int color) {
        TextView label = new TextView(getContext());
        label.setText(text);
        label.setTypeface(getResources().getFont(font));
        label.setTextColor(color);
        label.setGravity(Gravity.CENTER);
        label.setIncludeFontPadding(false);
        label.setSingleLine(true);
        return label;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int vw = MeasureSpec.getSize(widthSpec), vh = MeasureSpec.getSize(heightSpec);
        boolean tablet = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        layoutScale = tablet ? 1.4f : 1;
        float width = tablet ? Math.min(dp(310), (vw - dp(80)) / layoutScale)
                : Math.min(dp(390), vw - dp(80));
        width = Math.max(1, width / density);
        float top = gameplay && combo && !arcade ? 230 : 202, bottom = 40, gap = arcadeScore ? 8 : 4;
        float constrained = (vh / (density * layoutScale) - 100 - top - bottom
                - Math.max(0, rows.size() - 1) * gap) / Math.max(1, rows.size());
        float rowHeight = Math.min(arcadeScore ? 76 : 62, Math.max(32, constrained));
        float height = rows.isEmpty() ? 254 : top + rows.size() * rowHeight
                + Math.max(0, rows.size() - 1) * gap + bottom;
        float unit = density * layoutScale;
        place(carrier, (vw / unit - width) / 2, vh / (2 * unit) - height * .45f, width, height);
        carrier.setPivotX(width * unit / 2);
        carrier.setPivotY(height * unit * .55f);
        ((LayoutParams) close.artwork.getChildAt(0).getLayoutParams()).width = Math.round(24 * unit);
        ((LayoutParams) close.artwork.getChildAt(0).getLayoutParams()).height = Math.round(24 * unit);
        place(close, width - 48, -4, 52, 52);
        place(icon, (width - 72) / 2, 40 - 72 * (combo ? 72 : 76) / 640f, 72, 72);
        place(title, 24, 117, width - 48, 40);
        place(subtitle, gameplay ? 12 : 24, 164, width - (gameplay ? 24 : 48), gameplay && combo && !arcade ? 58 : 24);
        size(title, 32 / layoutScale);
        size(subtitle, 18);
        if (empty != null) {
            place(empty, 32, top, width - 64, 32);
            size(empty, 16);
        }
        for (int i = 0; i < rows.size(); i++) {
            FrameLayout row = rows.get(i);
            float rowWidth = width - 64;
            place(row, 32, top + i * (rowHeight + gap), rowWidth, rowHeight);
            TextView amount = (TextView) row.getChildAt(0);
            TextView stamp = (TextView) row.getChildAt(2);
            size(stamp, 16);
            float stampWidth = Math.max(rowWidth * .30f, stamp.getPaint().measureText(stamp.getText().toString()) / unit);
            float inset = rowWidth < 220 ? 12 : 24;
            float split = combo ? rowWidth * .46f : rowWidth - inset - stampWidth - (rowWidth < 220 ? 12 : 16);
            float amountWidth = split - (combo ? 20 : inset + 8);
            float amountHeight = arcadeScore ? 34 : 40;
            float amountY = arcadeScore ? (rowHeight - 52) / 2 : (rowHeight - amountHeight) / 2;
            place(amount, combo ? 10 : inset, amountY, amountWidth, amountHeight);
            float dividerHeight = arcadeScore ? rowHeight - 28 : 22;
            place(row.getChildAt(1), split, (rowHeight - dividerHeight) / 2, 1, dividerHeight);
            if (arcadeScore) {
                TextView detail = (TextView) row.getChildAt(3);
                place(detail, inset, amountY + amountHeight, amountWidth, 20);
                size(detail, 14);
            }
            place(stamp, split + 9, (rowHeight - 30) / 2, rowWidth - split - 9 - (combo ? 10 : inset), 30);
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (paperPose != null) projectPaper();
        startEntryWhenLaidOut();
    }

    void enter() {
        entryRequested = true;
        startEntryWhenLaidOut();
    }

    private void startEntryWhenLaidOut() {
        if (!entryRequested || entryStarted || retired || plane.getWidth() <= 0
                || plane.getHeight() <= 0) return;
        entryStarted = true;
        if (gameplay) playEntryAudio();
        paintEntrance(0);
        if (ValueAnimator.areAnimatorsEnabled()) {
            long lead = gameplay ? 0 : ENTRY_HANDOFF;
            play(JourneyPaperMotion.COMPLETE_MS + lead, elapsed -> {
                handoff.accept(false, elapsed);
                float time = Math.max(0, elapsed - lead);
                if (!gameplay && elapsed >= lead && !entrySoundPlayed) {
                    entrySoundPlayed = true;
                    playEntryAudio();
                }
                paintEntrance(time);
                carrier.setAlpha(elapsed < lead ? 0 : 1);
                if (time >= FLIGHT && !ready) admitClose();
            }, this::finishEntering);
        } else {
            if (!gameplay) playEntryAudio();
            handoff.accept(false, (float) FLIGHT);
            finishEntering();
        }
    }

    private void playEntryAudio() {
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.historyEnter(this, combo, gameplay);
    }

    private void finishEntering() {
        paintEntrance(JourneyPaperMotion.COMPLETE_MS);
        carrier.setAlpha(1);
        admitClose();
        if (!closing) startIdle();
    }

    private void startIdle() {
        idle.start(carrier, JourneyPaperMotion.IDLE_MS, density * layoutScale, false, true);
    }

    private void admitClose() {
        ready = true;
        close.setEnabled(true);
        if (closeQueued) requestClose();
    }

    void requestClose() {
        if (closing || retired) return;
        if (!ready) {
            if (gameplay) closeQueued = true;
            return;
        }
        closing = true;
        idle.stop();
        close.accepted();
        close.setEnabled(false);
        AndroidGameAudio.modalClose(this);
        if (getContext().getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getBoolean(ReleaseSettingsView.HAPTICS, true)) {
            performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK);
        }
        if (ValueAnimator.areAnimatorsEnabled()) {
            long tail = gameplay ? 0 : RETURN_HANDOFF;
            play(JourneyPaperMotion.COMPLETE_MS + tail, elapsed -> {
                paintExit(elapsed);
                if (elapsed >= tail) handoff.accept(true, elapsed - tail);
            }, finished);
        } else {
            handoff.accept(true, (float) JourneyPaperMotion.COMPLETE_MS);
            finished.run();
        }
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (!gameplay || !ready || closing) return super.onInterceptTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            draggingPaper = false;
        } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE
                && downX >= carrier.getLeft() && downX <= carrier.getRight()
                && downY >= carrier.getTop() && downY <= carrier.getBottom()
                && Math.abs(event.getY() - downY) > ViewConfiguration.get(getContext()).getScaledTouchSlop()
                && Math.abs(event.getY() - downY) > Math.abs(event.getX() - downX)) {
            draggingPaper = true;
            idle.setForeground(false);
            return true;
        }
        return super.onInterceptTouchEvent(event);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!draggingPaper) return super.onTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            draggingPaper = false;
            if (Math.abs(event.getY() - downY) >= dp(56)) requestClose();
        } else if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            draggingPaper = false;
        }
        if (!draggingPaper && !closing) idle.setForeground(hasWindowFocus());
        return true;
    }

    private void paintEntrance(float ms) {
        if (gameplay) tint.setAlpha(GameplayModalMotion.backdropEnter(ms));
        paintPaper(JourneyPaperMotion.enter(clamp(ms / FLIGHT)));
        JourneyPaperMotion.paintClose(close, ms - JourneyPaperMotion.CLOSE_DELAY_MS, density * layoutScale);
        paper.invalidate();
        paintRows(ms, true);
    }

    private void paintExit(float ms) {
        float t = clamp(ms / FLIGHT);
        if (gameplay) tint.setAlpha(GameplayModalMotion.backdropExit(ms));
        paintPaper(JourneyPaperMotion.exit(t));
        carrier.setAlpha(1 - clamp((t - .18f) / .82f));
        paintRows(ms, false);
    }

    private void paintPaper(JourneyPaperMotion.Pose pose) {
        carrier.setScaleX(pose.scale());
        carrier.setScaleY(pose.scale());
        carrier.setTranslationY(pose.y() * density * layoutScale);
        carrier.setRotation(tilt + pose.tilt());
        paperPose = pose;
        projectPaper();
    }

    private void projectPaper() {
        plane.projection.pose(paperPose, plane.getWidth(), plane.getHeight(), density * layoutScale, 920 * density, 1);
        plane.invalidate();
    }

    private void paintRows(float ms, boolean enter) {
        for (int i = 0; i < rows.size(); i++) {
            float t = clamp((ms - 50 * i) / 400);
            float scale = 1 - STAT_EASE.getInterpolation(enter ? 1 - t : t);
            View row = rows.get(i);
            row.setScaleX(scale);
            row.setScaleY(scale);
            row.setAlpha(scale);
        }
    }

    private void play(long duration, java.util.function.Consumer<Float> sample, Runnable end) {
        ValueAnimator previous = clock;
        ValueAnimator next = ValueAnimator.ofFloat(0, duration);
        clock = next;
        if (previous != null) previous.cancel();
        next.setDuration(duration);
        next.setInterpolator(new LinearInterpolator());
        next.addUpdateListener(animation -> sample.accept((float) animation.getAnimatedValue()));
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (clock == animation && !retired) {
                    clock = null;
                    end.run();
                }
            }
        });
        next.start();
    }

    void pauseMotion() {
        idle.setForeground(false);
        if (clock != null) clock.pause();
        close.suspendFeedback();
    }

    void resumeMotion() {
        idle.setForeground(!draggingPaper);
        if (clock != null && clock.isPaused()) clock.resume();
        close.resumeFeedback();
    }

    @Override protected void onDetachedFromWindow() {
        retired = true;
        idle.stop();
        ValueAnimator previous = clock;
        clock = null;
        if (previous != null) previous.cancel();
        super.onDetachedFromWindow();
    }

    private void place(View child, float x, float y, float width, float height) {
        LayoutParams frame = (LayoutParams) child.getLayoutParams();
        frame.gravity = Gravity.TOP | Gravity.LEFT;
        frame.leftMargin = dp(x);
        frame.topMargin = dp(y);
        frame.width = Math.max(1, dp(width));
        frame.height = Math.max(1, dp(height));
    }

    private void size(TextView view, float value) { view.setTextSize(TypedValue.COMPLEX_UNIT_PX, value * density * layoutScale); }
    private int dp(float value) { return Math.round(value * density * layoutScale); }
    private static float clamp(float value) { return Math.min(1, Math.max(0, value)); }

    private String dateText(Long timestampMillis) {
        if (timestampMillis == null) return "--/--";
        Instant now = Instant.now(), date = Instant.ofEpochMilli(timestampMillis);
        ZoneId zone = ZoneId.systemDefault();
        long days = java.time.temporal.ChronoUnit.DAYS.between(date.atZone(zone).toLocalDate(), now.atZone(zone).toLocalDate());
        if (days == 1) return getResources().getString(R.string.journey_history_yesterday);
        if (days != 0) return DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.UK).withZone(zone).format(date);
        long seconds = Math.max(0, now.getEpochSecond() - date.getEpochSecond());
        if (seconds < 60) return getResources().getString(R.string.journey_history_just_now);
        if (seconds < 3600) return getResources().getString(R.string.journey_history_minutes_ago, seconds / 60);
        return getResources().getString(R.string.journey_history_today);
    }

    /** One bounded camera plane keeps the paper, its Close mask and rows together. */
    private final class PaperPlane extends FrameLayout {
        private final JourneyPaperMotion.Plane projection = new JourneyPaperMotion.Plane();

        PaperPlane(Context context) { super(context); }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (!projection.visible()) return;
            int save = canvas.save();
            canvas.concat(projection.transform());
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        }
    }
}
