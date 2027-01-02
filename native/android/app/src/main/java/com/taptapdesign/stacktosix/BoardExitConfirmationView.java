package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.concurrent.ThreadLocalRandom;

import static com.taptapdesign.stacktosix.JourneyStageCardMotion.clamp;

/** Suspended Journey board confirmation. The board remains underneath the paper. */
final class BoardExitConfirmationView extends FrameLayout {
    private static final int PAPER_TITLE = 0xffcf9373;
    private static final int ACCENT = 0xffec7045;
    private static final int FLIGHT = JourneyPaperMotion.DURATION_MS;
    private final View backdrop;
    private final PaperPlane card;
    private final BackpackModalPaper paper;
    private final JourneyCloseControl close;
    private final JourneyPaperMotion.Idle idle = new JourneyPaperMotion.Idle();
    private final TextView title;
    private final TextView message;
    private final Button restart, exit;
    private final Runnable dismissed;
    private final float density;
    private final float tilt;
    private final int touchSlop;
    private ValueAnimator animation;
    private boolean ready;
    private boolean closing;
    private boolean closeQueued;
    private boolean pointerOnPaper;
    private boolean dragging;
    private float downX;
    private float downY;
    private float unit;

    BoardExitConfirmationView(Context context, int stage, boolean arcade, Bitmap texture, Runnable dismissed, Runnable confirmed,
                              Runnable restartStage) {
        super(context);
        this.dismissed = dismissed;
        density = getResources().getDisplayMetrics().density;
        unit = density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        float angle = 1.75f + ThreadLocalRandom.current().nextFloat();
        tilt = ThreadLocalRandom.current().nextBoolean() ? angle : -angle;
        setClipChildren(false);
        setClipToPadding(false);
        setClickable(true);
        setAccessibilityPaneTitle(getResources().getText(R.string.board_exit_title));

        backdrop = new View(context);
        backdrop.setBackgroundColor(0x80dcb7a3);
        backdrop.setAlpha(0);
        backdrop.setSoundEffectsEnabled(false);
        backdrop.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        backdrop.setOnClickListener(v -> requestClose());
        addView(backdrop, new LayoutParams(-1, -1));

        card = new PaperPlane(context);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setClickable(true);
        card.setSoundEffectsEnabled(false);
        card.setAlpha(0);
        addView(card, new LayoutParams(1, 1));

        close = new JourneyCloseControl(context, R.string.board_exit_close, this::requestClose);
        close.setRotation(tilt < 0 ? 8.585f : -8.585f);
        ImageView mark = new ImageView(context);
        mark.setImageResource(R.drawable.settings_dismiss);
        mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mark.setImageAlpha(204);
        ReleaseMotion.filter(mark.getDrawable());
        close.artwork.addView(mark, new LayoutParams(1, 1, Gravity.CENTER));
        paper = new BackpackModalPaper(context, texture, close.artwork, true);
        close.onPoseChanged(paper::invalidate);
        card.addView(paper, new LayoutParams(-1, -1));

        title = label(R.font.baloo_extra_bold);
        title.setText(R.string.board_exit_title);
        title.setAccessibilityHeading(true);
        card.addView(title, new LayoutParams(1, 1));
        message = label(R.font.baloo_medium);
        String stageName = getResources().getString(arcade ? R.string.arcade_round_number : R.string.board_exit_stage, stage);
        String body = getResources().getString(R.string.board_exit_message, stageName);
        SpannableString styled = new SpannableString(body);
        int progress = body.indexOf(stageName);
        if (progress >= 0) {
            styled.setSpan(new ForegroundColorSpan(ACCENT), progress, progress + stageName.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            styled.setSpan(new StyleSpan(Typeface.BOLD), progress, progress + stageName.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        message.setText(styled);
        card.addView(message, new LayoutParams(1, 1));

        restart = action(R.string.board_exit_restart, 0xfffff3d9,
                ReleaseCtaFace.bundled(context, R.drawable.end_run_restart), restartStage);
        exit = action(R.string.board_exit_title, 0xb3cf9373,
                ReleaseCtaFace.bundled(context, R.drawable.end_run_exit), confirmed);
        card.addView(restart, new LayoutParams(1, 1));
        card.addView(exit, new LayoutParams(1, 1));
        card.addView(close, new LayoutParams(1, 1));
        setControlsEnabled(false);
    }

    private Button action(int title, int ink, android.graphics.drawable.Drawable background, Runnable selected) {
        ModalCtaButton button = new ModalCtaButton(getContext());
        button.setText(title);
        button.setTextColor(ink);
        button.setAllCaps(false);
        button.setIncludeFontPadding(false);
        button.setGravity(Gravity.CENTER);
        button.setPadding(0, 0, 0, 0);
        button.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        button.setBackground(background);
        button.setStateListAnimator(null);
        button.setSoundEffectsEnabled(false);
        button.setOnClickListener(v -> {
            if (!ready || closing) return;
            button.accepted();
            boolean restarting = title == R.string.board_exit_restart;
            AndroidHaptics.emit(this, restarting ? AndroidHaptics.Style.SELECTION : AndroidHaptics.Style.LIGHT);
            AndroidGameAudio.cue(this, restarting ? "cta" : "back");
            AndroidGameAudio.modalExit(this);
            finish(selected);
        });
        return button;
    }

    private TextView label(int font) {
        TextView view = new TextView(getContext());
        view.setTextColor(PAPER_TITLE);
        view.setTypeface(getResources().getFont(font));
        view.setGravity(Gravity.CENTER);
        view.setIncludeFontPadding(false);
        return view;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        boolean tablet = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        unit = Math.min(density * (tablet ? 1.4f : 1f), height / 400f);
        if (unit <= 0) unit = density;
        float paperWidth = Math.max(1, Math.min(390, (width - 80 * density) / unit));
        float paperHeight = 352;
        place(card, (width / unit - paperWidth) / 2, (height / unit - paperHeight) / 2, paperWidth, paperHeight);
        card.setPivotX(paperWidth * unit / 2);
        card.setPivotY(paperHeight * unit * .55f);
        place(title, 24, 52, paperWidth - 48, 32);
        place(message, 20, 96, paperWidth - 40, 52);
        android.graphics.Paint measure = new android.graphics.Paint();
        measure.setTypeface(restart.getTypeface());
        measure.setTextSize(28 * unit);
        float reference = (float) Math.ceil(measure.measureText("New Game") / unit);
        float actionWidth = Math.min(paperWidth - 16, Math.min(paperWidth - 32, Math.max(72, reference + 48) * 1.05f) * 1.05f);
        place(restart, (paperWidth - actionWidth) / 2, 170.25f, actionWidth, 73.5f);
        place(exit, (paperWidth - actionWidth) / 2, 248, actionWidth, 73.5f);
        place(close, paperWidth - 42, -10, 52, 52);
        LayoutParams mark = (LayoutParams) close.artwork.getChildAt(0).getLayoutParams();
        mark.width = mark.height = Math.round(24 * unit);
        size(title, 32);
        size(message, 18);
        size(exit, 28);
        size(restart, 28);
        // The sculpted underside occupies 9.6pt. The iOS label also has
        // a 2pt optical drop within the face, giving a net lift of 2.8pt.
        int textLift = Math.round(5.6f * unit);
        restart.setPadding(0, 0, 0, textLift);
        exit.setPadding(0, 0, 0, textLift);
        super.onMeasure(widthSpec, heightSpec);
    }

    private void size(TextView view, float size) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * unit);
    }

    private void place(View child, float x, float y, float width, float height) {
        LayoutParams frame = (LayoutParams) child.getLayoutParams();
        frame.gravity = Gravity.TOP | Gravity.LEFT;
        frame.leftMargin = Math.round(x * unit);
        frame.topMargin = Math.round(y * unit);
        frame.width = Math.max(1, Math.round(width * unit));
        frame.height = Math.max(1, Math.round(height * unit));
    }

    void enter() {
        if (ValueAnimator.areAnimatorsEnabled()) {
            AndroidGameAudio.cue(this, "cleanCTA0");
            play(JourneyPaperMotion.COMPLETE_MS, this::paintEntrance, this::settle);
        } else {
            settle();
        }
    }

    private void settle() {
        paintEntrance(JourneyPaperMotion.COMPLETE_MS);
        ready = true;
        setControlsEnabled(true);
        if (closeQueued) requestClose();
        else startIdle();
    }

    private void startIdle() {
        idle.start(card, JourneyPaperMotion.IDLE_MS, unit, true, true);
    }

    void requestClose() {
        if (closing) return;
        if (!ready) {
            closeQueued = true;
            return;
        }
        close.accepted();
        AndroidHaptics.contact(this);
        AndroidGameAudio.modalClose(this);
        finish(dismissed);
    }

    private void finish(Runnable result) {
        if (!ready || closing) return;
        closing = true;
        idle.stop();
        setControlsEnabled(false);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            result.run();
            return;
        }
        float dragOffset = card.getTranslationY();
        play(FLIGHT, elapsed -> {
            float t = clamp(elapsed / FLIGHT);
            paintPaper(JourneyPaperMotion.exit(t), dragOffset * (1 - t));
            card.setAlpha(1 - clamp((t - .18f) / .82f));
            backdrop.setAlpha(GameplayModalMotion.backdropExit(elapsed));
        }, result);
    }

    private void setControlsEnabled(boolean enabled) {
        close.setEnabled(enabled);
        restart.setEnabled(enabled);
        exit.setEnabled(enabled);
    }

    private boolean secondaryEntrySoundPlayed;

    private void paintEntrance(float elapsed) {
        if (!secondaryEntrySoundPlayed && elapsed >= 180) {
            secondaryEntrySoundPlayed = true;
            if (ValueAnimator.areAnimatorsEnabled()) AndroidGameAudio.cue(this, "cleanCTA1");
        }
        float t = clamp(elapsed / FLIGHT);
        paintPaper(JourneyPaperMotion.enter(t), 0);
        backdrop.setAlpha(GameplayModalMotion.backdropEnter(elapsed));
        card.setAlpha(1);
        JourneyPaperMotion.paintClose(close, elapsed - JourneyPaperMotion.CLOSE_DELAY_MS, unit);
        paper.invalidate();
        paintCTA(restart, elapsed);
        paintCTA(exit, elapsed - 180);
    }

    private void paintCTA(Button button, float elapsed) {
        float buttonTime = clamp(elapsed / 340);
        float pop = CTA_ENTRY.getInterpolation(buttonTime);
        button.setScaleX(pop);
        button.setScaleY(pop);
        button.setTranslationY((1 - pop) * 18 * unit);
        // iOS uses the same back-out sample for paint opacity and scale.
        button.setAlpha(clamp(pop));
    }

    private void paintPaper(JourneyPaperMotion.Pose pose, float dragOffset) {
        card.setScaleX(pose.scale());
        card.setScaleY(pose.scale());
        card.setTranslationY(pose.y() * unit + dragOffset);
        card.setRotation(tilt + pose.tilt());
        card.projection.pose(pose, card.getWidth(), card.getHeight(), unit, 920 * density, 1);
        card.invalidate();
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (!ready || closing) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                downX = event.getX();
                downY = event.getY();
                pointerOnPaper = downX >= card.getLeft() && downX <= card.getRight()
                        && downY >= card.getTop() && downY <= card.getBottom()
                        && !ModalVerticalDrag.hits(close, event)
                        && !ModalVerticalDrag.hits(restart, event) && !ModalVerticalDrag.hits(exit, event);
                dragging = false;
            }
            case MotionEvent.ACTION_MOVE -> {
                float vertical = Math.abs(event.getY() - downY);
                if (pointerOnPaper && vertical > touchSlop && ModalVerticalDrag.isVertical(event.getX() - downX, event.getY() - downY)) {
                    if (animation != null) {
                        ValueAnimator previous = animation;
                        animation = null;
                        previous.cancel();
                    }
                    dragging = true;
                    idle.stop();
                    card.setScaleX(1);
                    card.setScaleY(1);
                    return true;
                }
            }
            default -> { }
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!dragging) return super.onTouchEvent(event);
        float delta = event.getY() - downY;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE -> {
                if (ValueAnimator.areAnimatorsEnabled()) {
                    float available = delta < 0 ? card.getTop() : getHeight() - card.getBottom();
                    float limit = Math.max(0, available) * .7f;
                    float force = Math.abs(delta) * .72f;
                    float offset = limit > 0 ? Math.copySign(limit * force / (limit + force), delta) : 0;
                    card.setTranslationY(offset);
                    card.setRotation(tilt + Math.max(-1.15f, Math.min(1.15f, offset / unit / 54)));
                }
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false;
                if (event.getActionMasked() == MotionEvent.ACTION_UP && ModalVerticalDrag.shouldDismiss(event.getX() - downX, delta, density)) {
                    requestClose();
                } else if (ValueAnimator.areAnimatorsEnabled()) {
                    float offset = card.getTranslationY(), rotation = card.getRotation();
                    play(280, elapsed -> {
                        float weight = ModalVerticalDrag.returnWeight(elapsed / 280);
                        card.setTranslationY(offset * weight);
                        card.setRotation(tilt + (rotation - tilt) * weight);
                    }, this::startIdle);
                }
            }
            default -> { }
        }
        return true;
    }

    void setActive(boolean active) {
        idle.setForeground(active);
        if (active) {
            if (animation != null && animation.isPaused()) animation.resume();
            close.resumeFeedback();
        } else {
            if (animation != null && animation.isStarted()) animation.pause();
            close.suspendFeedback();
        }
    }

    private void play(long duration, java.util.function.Consumer<Float> sample, Runnable end) {
        ValueAnimator previous = animation;
        ValueAnimator next = ValueAnimator.ofFloat(0, duration);
        animation = next;
        if (previous != null) previous.cancel();
        next.setDuration(duration);
        next.setInterpolator(new LinearInterpolator());
        next.addUpdateListener(value -> sample.accept((float) value.getAnimatedValue()));
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animator) {
                if (animation != animator) return;
                animation = null;
                end.run();
            }
        });
        next.start();
    }

    @Override protected void onDetachedFromWindow() {
        idle.stop();
        ValueAnimator abandoned = animation;
        animation = null;
        if (abandoned != null) abandoned.cancel();
        exit.animate().cancel();
        super.onDetachedFromWindow();
    }

    private static final OvershootInterpolator CTA_ENTRY = new OvershootInterpolator(1.8f);

    private static final class PaperPlane extends FrameLayout {
        final JourneyPaperMotion.Plane projection = new JourneyPaperMotion.Plane();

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
