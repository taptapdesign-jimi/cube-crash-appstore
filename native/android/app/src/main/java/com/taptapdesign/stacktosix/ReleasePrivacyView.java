package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.text.LineBreaker;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Settings Privacy Policy on the shared V10 paper and gesture tracks. */
final class ReleasePrivacyView extends FrameLayout {
    private static final float REST_TILT = -2.2f;
    private static final int PAPER_INK = 0xffcf9373;
    private static final int SHADE_ALPHA = 128;

    private final ColorDrawable shade = new ColorDrawable(0xffdcb7a3);
    private final PaperCard card;
    private final BackpackModalPaper paper;
    private final ScrollView scroll;
    private final LinearLayout copy;
    private final IconTapFeedback.Image close;
    private final TextView link;
    private final ModalVerticalDrag drag;
    private final JourneyPaperMotion.Idle idle = new JourneyPaperMotion.Idle();
    private final Runnable dismissed;
    private ValueAnimator clock;
    private boolean ready, closing, closeRequested;
    private int safeTop, safeBottom;

    ReleasePrivacyView(Context context, Runnable openPolicy, Runnable dismissed) {
        super(context);
        this.dismissed = dismissed;
        setClipChildren(false);
        setClipToPadding(false);
        setBackground(shade);
        setAccessibilityPaneTitle(getResources().getText(R.string.settings_privacy));
        setOnClickListener(v -> requestClose());

        card = new PaperCard(context);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setClickable(true);
        card.setSoundEffectsEnabled(false);
        card.setRotation(REST_TILT);
        addView(card, new LayoutParams(1, 1, Gravity.CENTER));

        close = new IconTapFeedback.Image(context);
        close.setImageResource(R.drawable.settings_dismiss);
        close.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        ReleaseMotion.filter(close.getDrawable());
        close.setImageAlpha(204);
        close.setPadding(dp(14), dp(14), dp(14), dp(14));
        close.setRotation(-8.585f);
        close.setContentDescription(getResources().getText(R.string.settings_close_privacy));
        close.setSoundEffectsEnabled(false);
        close.setFocusable(true);
        close.setOnClickListener(v -> requestClose());

        paper = new BackpackModalPaper(context,
                BitmapFactory.decodeResource(getResources(), R.drawable.settings_story_paper),
                close, false, false);
        card.addView(paper, new LayoutParams(-1, -1));
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        copy = new LinearLayout(context);
        copy.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(copy, new ScrollView.LayoutParams(-1, -2));
        card.addView(scroll, new LayoutParams(1, 1));

        TextView heading = label(R.string.settings_privacy, 32, R.font.baloo_extra_bold, PAPER_INK);
        heading.setGravity(Gravity.CENTER);
        heading.setAccessibilityHeading(true);
        addLine(heading, 0);
        int[] paragraphs = {R.string.settings_privacy_data, R.string.settings_privacy_local,
                R.string.settings_privacy_services, R.string.settings_privacy_deleting,
                R.string.settings_privacy_contact};
        for (int i = 0; i < paragraphs.length; i++) {
            addLine(label(paragraphs[i], 18, R.font.baloo_medium, PAPER_INK), i == 0 ? 20 : 8);
        }
        link = label(R.string.settings_privacy_read, 18, R.font.baloo_medium, 0xffe8744a);
        link.setPaintFlags(link.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        link.setFocusable(true);
        link.setOnClickListener(v -> {
            if (ready && !closing) openPolicy.run();
        });
        addLine(link, 8);
        addLine(label(R.string.settings_privacy_effective, 16, R.font.baloo_medium, 0xb8cf9373), 8);
        card.addView(close, new LayoutParams(1, 1));

        drag = new ModalVerticalDrag(this, card, () -> ready && !closing && hasWindowFocus(),
                event -> ModalVerticalDrag.hits(close, event)
                        || ModalVerticalDrag.hits(scroll, event)
                        && (scroll.canScrollVertically(-1) || scroll.canScrollVertically(1)),
                active -> idle.setForeground(!active && hasWindowFocus()), this::requestClose);
        setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                var bars = insets.getInsetsIgnoringVisibility(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                safeTop = bars.top;
                safeBottom = bars.bottom;
            } else {
                safeTop = insets.getStableInsetTop();
                safeBottom = insets.getStableInsetBottom();
            }
            requestLayout();
            return insets;
        });
    }

    private TextView label(int text, int size, int font, int color) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setIncludeFontPadding(false);
        view.setTextColor(color);
        view.setTypeface(getResources().getFont(font));
        view.setLineHeight(dp(size * 1.3f));
        view.setBreakStrategy(LineBreaker.BREAK_STRATEGY_SIMPLE);
        return view;
    }

    private void addLine(TextView text, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(gap);
        copy.addView(text, params);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int viewportWidth = MeasureSpec.getSize(widthSpec), viewportHeight = MeasureSpec.getSize(heightSpec);
        int width = Math.max(1, Math.min(dp(390), viewportWidth - dp(48)));
        int inset = Math.min(dp(40), width / 4);
        int textWidth = Math.max(1, width - inset * 2);
        copy.measure(MeasureSpec.makeMeasureSpec(textWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int safeHeight = Math.max(1, viewportHeight - safeTop - safeBottom);
        int height = Math.min(copy.getMeasuredHeight() + inset * 2, Math.max(1, safeHeight - dp(48)));
        LayoutParams cardSize = (LayoutParams) card.getLayoutParams();
        cardSize.width = width;
        cardSize.height = height;
        cardSize.topMargin = Math.min(Math.round(height * .05f), (safeHeight - height) / 2)
                + (safeTop - safeBottom) / 2;
        place(scroll, inset, inset, textWidth, Math.max(1, height - inset * 2));
        place(close, width - dp(42), -dp(10), dp(52), dp(52));
        super.onMeasure(widthSpec, heightSpec);
    }

    private static void place(View child, int x, int y, int width, int height) {
        LayoutParams params = (LayoutParams) child.getLayoutParams();
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.leftMargin = x;
        params.topMargin = y;
        params.width = width;
        params.height = height;
    }

    void enter() {
        AndroidHaptics.contact(this);
        AndroidGameAudio.cue(this, "cta");
        AndroidGameAudio.cue(this, "modalWhoosh");
        if (!ValueAnimator.areAnimatorsEnabled()) {
            shade.setAlpha(SHADE_ALPHA);
            ready = true;
            return;
        }
        close.setEnabled(false);
        runMotion(JourneyPaperMotion.COMPLETE_MS, time -> {
            card.paint(JourneyPaperMotion.enter(Math.min(1, time / JourneyPaperMotion.DURATION_MS)), 0, 0);
            shade.setAlpha(Math.round(SHADE_ALPHA * GameplayModalMotion.backdropEnter(time)));
            JourneyPaperMotion.paintClose(close, time - JourneyPaperMotion.CLOSE_DELAY_MS, density());
            paper.invalidate();
        }, () -> {
            ready = true;
            close.setEnabled(true);
            if (closeRequested) requestClose();
            else idle.start(card, JourneyPaperMotion.IDLE_MS, density(), false, false);
        });
    }

    void requestClose() {
        if (closing) return;
        if (!ready) {
            closeRequested = true;
            return;
        }
        closing = true;
        close.contact.play();
        close.setEnabled(false);
        drag.cancel(true);
        idle.stop();
        AndroidHaptics.contact(this);
        AndroidGameAudio.modalClose(this);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            dismissed.run();
            return;
        }
        float releaseY = card.getTranslationY(), releaseTilt = card.getRotation() - REST_TILT;
        runMotion(JourneyPaperMotion.DURATION_MS, time -> {
            float phase = time / JourneyPaperMotion.DURATION_MS;
            card.paint(JourneyPaperMotion.exit(phase), releaseY * (1 - phase), releaseTilt * (1 - phase));
            card.setAlpha(1 - ForestDragMotion.unit((phase - .18f) / .82f));
            shade.setAlpha(Math.round(SHADE_ALPHA * (1 - GameplayModalMotion.backdropEnter(time))));
            paper.invalidate();
        }, dismissed);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        return closing || drag.dispatch(event, super::dispatchTouchEvent);
    }

    private void runMotion(int duration, java.util.function.Consumer<Float> sample, Runnable completed) {
        ValueAnimator next = ValueAnimator.ofFloat(0, duration);
        clock = next;
        next.setDuration(duration);
        next.setInterpolator(new LinearInterpolator());
        next.addUpdateListener(frame -> sample.accept((float) frame.getAnimatedValue()));
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (clock != animation) return;
                clock = null;
                completed.run();
            }
        });
        sample.accept(0f);
        next.start();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) drag.cancel(false);
        idle.setForeground(focused);
        if (clock == null) return;
        if (focused && clock.isPaused()) clock.resume();
        if (!focused && !clock.isPaused()) clock.pause();
    }

    @Override protected void onDetachedFromWindow() {
        drag.cancel(true);
        idle.stop();
        ValueAnimator retired = clock;
        clock = null;
        if (retired != null) retired.cancel();
        super.onDetachedFromWindow();
    }

    private float density() { return getResources().getDisplayMetrics().density; }
    private int dp(float value) { return Math.round(value * density()); }

    private final class PaperCard extends FrameLayout {
        private final JourneyPaperMotion.Plane plane = new JourneyPaperMotion.Plane();
        private JourneyPaperMotion.Pose pose;

        PaperCard(Context context) { super(context); }

        void paint(JourneyPaperMotion.Pose pose, float releaseY, float releaseTilt) {
            this.pose = pose;
            setPivotX(getWidth() * .5f);
            setPivotY(getHeight() * .55f);
            setScaleX(pose.scale());
            setScaleY(pose.scale());
            setTranslationY(density() * pose.y() + releaseY);
            setRotation(REST_TILT + pose.tilt() + releaseTilt);
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (pose == null) {
                super.dispatchDraw(canvas);
                return;
            }
            plane.pose(pose, getWidth(), getHeight(), density(), dp(920), .46f);
            if (!plane.visible()) return;
            int saved = canvas.save();
            canvas.concat(plane.transform());
            super.dispatchDraw(canvas);
            canvas.restoreToCount(saved);
        }
    }
}
