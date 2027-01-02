package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.text.LineBreaker;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** Settings Story's full-viewport tint and fitted original paper composition. */
final class ReleaseStoryView extends FrameLayout {
    private static final int BROWN = 0xffcf9373;
    private static final int ORANGE = 0xffe8744a;
    private static final int WARM_TINT = 0xffdcb7a3;
    private static final float REST_TILT = 1.75f;

    private final StoryPaper card;
    private final JourneyPaperMotion.Idle idle = new JourneyPaperMotion.Idle();
    private final ColorDrawable tint = new ColorDrawable(WARM_TINT);
    private final BackpackModalPaper paper;
    private final ImageView artwork;
    private final IconTapFeedback.Image close;
    private final TextView heading;
    private final TextView first;
    private final TextView second;
    private final FrameLayout fact;
    private final ImageView star;
    private BoardWildArtwork starArtwork;
    private double starSeconds;
    private final View divider;
    private final TextView factCopy;
    private final Runnable dismissed;
    private final ModalVerticalDrag drag;
    private ValueAnimator clock;
    private boolean ready;
    private boolean closing;
    private float fit = 1;
    private float motionScale = 1;
    private float compositionScale = 1;
    private int verticalInset;

    ReleaseStoryView(Context context, Runnable dismissed) {
        super(context);
        this.dismissed = dismissed;
        setClipChildren(false);
        setClipToPadding(false);
        tint.setAlpha(128);
        setBackground(tint);
        setOnClickListener(v -> requestClose());
        setAccessibilityPaneTitle(getResources().getText(R.string.settings_story));

        card = new StoryPaper(context);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setClickable(true);
        card.setRotation(REST_TILT);
        addView(card, new LayoutParams(1, 1, Gravity.CENTER));

        Bitmap material = BitmapFactory.decodeResource(getResources(), R.drawable.settings_story_paper);
        close = new IconTapFeedback.Image(context);
        close.setImageResource(R.drawable.settings_dismiss);
        close.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ReleaseMotion.filter(close.getDrawable());
        close.setContentDescription(getResources().getText(R.string.settings_close_sheet));
        close.setPadding(dp(14), dp(14), dp(14), dp(14));
        close.setImageAlpha(204);
        close.setRotation(-8.585f);
        close.setFocusable(true);
        close.contact.bind(close, true, this::requestClose);
        drag = new ModalVerticalDrag(this, card,
                () -> ready && !closing && hasWindowFocus(),
                event -> ModalVerticalDrag.hits(close, event),
                active -> idle.setForeground(!active && hasWindowFocus()), this::requestClose);


        paper = new BackpackModalPaper(context, material, close, true);
        card.addView(paper, new LayoutParams(-1, -1));
        artwork = image(R.drawable.settings_story_art);
        card.addView(artwork, new LayoutParams(1, 1));
        heading = label(R.string.settings_story, 32, R.font.baloo_extra_bold, Gravity.CENTER);
        heading.setText(accent(heading.getText(), 3, 0));
        heading.setAccessibilityHeading(true);
        card.addView(heading, new LayoutParams(1, -2));
        first = label(R.string.settings_story_first, 18, R.font.baloo_medium, Gravity.CENTER);
        second = label(R.string.settings_story_second, 18, R.font.baloo_medium, Gravity.CENTER);
        card.addView(first, new LayoutParams(1, -2));
        card.addView(second, new LayoutParams(1, -2));

        fact = new FrameLayout(context);
        fact.setBackground(new ReleaseSettingsView.WrinkledPaper(material, dp(12), dp(.4f), .45f, true));
        fact.setElevation(dp(4));
        fact.setOutlineAmbientShadowColor(0xffad6633);
        fact.setOutlineSpotShadowColor(0xffad6633);
        card.addView(fact, new LayoutParams(1, 1));
        star = new ImageView(context) {
            private final android.graphics.Paint ink = new android.graphics.Paint(
                    android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);

            @Override protected void onDraw(Canvas canvas) {
                if (starArtwork == null
                        || !starArtwork.drawStoryStar(canvas, ink, getWidth(), starSeconds)) super.onDraw(canvas);
            }
        };
        star.setImageResource(R.drawable.settings_story_star);
        star.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ReleaseMotion.filter(star.getDrawable());
        fact.addView(star, new LayoutParams(1, 1));
        divider = new View(context);
        divider.setBackgroundColor(0x59cf9373);
        fact.addView(divider, new LayoutParams(1, 1));
        factCopy = label(R.string.settings_story_fact, 18, R.font.baloo_medium, Gravity.LEFT);
        factCopy.setText(accent(factCopy.getText(), "Fun fact:".length(), R.font.baloo_bold));
        fact.addView(factCopy, new LayoutParams(1, -2));
        card.addView(close, new LayoutParams(1, 1));

        setOnApplyWindowInsetsListener((view, insets) -> {
            int top;
            int bottom;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                var bars = insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getStableInsetTop();
                bottom = insets.getStableInsetBottom();
            }
            int next = Math.max(top, bottom);
            if (verticalInset != next) {
                verticalInset = next;
                requestLayout();
            }
            return insets;
        });
    }

    private ImageView image(int asset) {
        ImageView view = new ImageView(getContext());
        view.setImageResource(asset);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ReleaseMotion.filter(view.getDrawable());
        return view;
    }

    private TextView label(int text, int size, int font, int gravity) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setGravity(gravity);
        view.setIncludeFontPadding(false);
        view.setTextColor(BROWN);
        view.setTypeface(getResources().getFont(font));
        sizeText(view, size);
        view.setBreakStrategy(LineBreaker.BREAK_STRATEGY_SIMPLE);
        view.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        return view;
    }

    private SpannableString accent(CharSequence source, int length, int font) {
        SpannableString text = new SpannableString(source);
        text.setSpan(new ForegroundColorSpan(ORANGE), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (font != 0) text.setSpan(new TypefaceSpan(getResources().getFont(font)), 0, length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int viewportWidth = MeasureSpec.getSize(widthSpec);
        int viewportHeight = MeasureSpec.getSize(heightSpec);
        float density = getResources().getDisplayMetrics().density;
        // Scale the phone recipe as one composition. Keep an upper bound on tablets.
        float scale = Math.max(.86f, Math.min(1.13f, viewportWidth / (390 * density)));
        if (Math.abs(compositionScale - scale) > .001f) {
            compositionScale = scale;
            sizeText(heading, 32);
            sizeText(first, 18);
            sizeText(second, 18);
            sizeText(factCopy, 18);
            int padding = dp(14);
            close.setPadding(padding, padding, padding, padding);
        }
        int width = Math.max(1, Math.min(dp(390), viewportWidth - dp(48)));
        int available = Math.max(1, viewportHeight - 2 * verticalInset - dp(48));
        int copyInset = Math.min(dp(41.58f), width / 4);
        int textWidth = Math.max(1, width - 2 * copyInset);
        int headingHeight = measuredHeight(heading, textWidth);
        int firstHeight = measuredHeight(first, textWidth);
        int secondHeight = measuredHeight(second, textWidth);
        int factWidth = Math.max(1, width - dp(64));
        int factTextX = Math.min(dp(96), factWidth / 3);
        int factTextWidth = Math.max(1, factWidth - factTextX - dp(12));
        int factTextHeight = measuredHeight(factCopy, factTextWidth);
        int factHeight = Math.max(dp(64), factTextHeight) + dp(28);
        int textAndPaper = dp(32 + 4 + 18 + 24 + 40) + headingHeight + firstHeight + secondHeight
                + factHeight;
        int artworkHeight = Math.min(Math.round(width * .86f * 257 / 385),
                Math.max(dp(72), available - textAndPaper + dp(18)));
        int paperTop = Math.max(0, artworkHeight - dp(18));
        int titleTop = paperTop + dp(32);
        int firstTop = titleTop + headingHeight + dp(4);
        int secondTop = firstTop + firstHeight + dp(18);
        int factTop = secondTop + secondHeight + dp(24);
        int height = factTop + factHeight + dp(40);

        LayoutParams cardSize = (LayoutParams) card.getLayoutParams();
        cardSize.width = width;
        cardSize.height = height;
        fit = Math.min(1, available / (float) height);
        applyScale();
        paper.setPaperTop(paperTop);
        int artworkWidth = Math.round(artworkHeight * 385f / 257);
        position(artwork, (width - artworkWidth) / 2, dp(8), artworkWidth, artworkHeight);
        position(heading, copyInset, titleTop, textWidth, headingHeight);
        position(first, copyInset, firstTop, textWidth, firstHeight);
        position(second, copyInset, secondTop, textWidth, secondHeight);
        position(fact, (width - factWidth) / 2, factTop, factWidth, factHeight);
        position(star, dp(8), (factHeight - dp(64)) / 2 - dp(4), dp(64), dp(64));
        position(divider, factTextX - dp(13), dp(20), dp(1), factHeight - dp(40));
        position(factCopy, factTextX, (factHeight - factTextHeight) / 2 + dp(3.6f),
                factTextWidth, factTextHeight);
        position(close, width - dp(48), paperTop - dp(4), dp(52), dp(52));
        super.onMeasure(widthSpec, heightSpec);
    }

    private static int measuredHeight(TextView label, int width) {
        label.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return label.getMeasuredHeight();
    }

    private void sizeText(TextView view, int size) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                size * compositionScale * getResources().getDisplayMetrics().density);
        view.setLineHeight(dp(size * 1.3f));
    }

    private static void position(View view, int x, int y, int width, int height) {
        LayoutParams params = (LayoutParams) view.getLayoutParams();
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.leftMargin = x;
        params.topMargin = y;
        params.width = width;
        params.height = height;
    }

    void enter() {
        starArtwork = new BoardWildArtwork(getContext().getAssets(), star::invalidate);
        starArtwork.retain(java.util.Set.of("wild"));
        AndroidHaptics.contact(this);
        AndroidGameAudio.cue(this, "cta");
        AndroidGameAudio.cue(this, "modalWhoosh");
        if (!ValueAnimator.areAnimatorsEnabled()) {
            ready = true;
            return;
        }
        close.setEnabled(false);
        runMotion(JourneyPaperMotion.COMPLETE_MS, time -> {
            float phase = ForestDragMotion.unit(time / JourneyPaperMotion.DURATION_MS);
            card.paint(JourneyPaperMotion.enter(phase), 0, 1);
            tint.setAlpha(Math.round(128 * GameplayModalMotion.backdropEnter(time)));
            JourneyPaperMotion.paintClose(close, time - JourneyPaperMotion.CLOSE_DELAY_MS, dp(1));
            paper.invalidate();
        }, () -> {
            ready = true;
            close.setEnabled(true);
            idle.start(card, JourneyPaperMotion.IDLE_MS, dp(1), false, true, elapsed -> {
                starSeconds = elapsed / 1000.0;
                star.invalidate();
            });
        });
    }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        return drag.dispatch(event, super::dispatchTouchEvent);
    }

    void requestClose() {
        if (!ready || closing) return;
        closing = true;
        drag.cancel(true);
        AndroidHaptics.contact(this);
        AndroidGameAudio.modalClose(this);
        idle.stop();
        float startY = card.getTranslationY();
        float releaseLean = card.getRotation() - REST_TILT;
        float startScale = card.getScaleX() / fit;
        close.setEnabled(false);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            dismissed.run();
            return;
        }
        runMotion(JourneyPaperMotion.DURATION_MS, time -> {
            float phase = ForestDragMotion.unit(time / JourneyPaperMotion.DURATION_MS);
            card.paint(JourneyPaperMotion.exit(phase), startY, startScale);
            card.setRotation(card.getRotation() + releaseLean * (1 - phase));
            card.setAlpha(1 - ForestDragMotion.unit((phase - .18f) / .82f));
            tint.setAlpha(Math.round(128 * (1 - GameplayModalMotion.backdropEnter(time))));
            paper.invalidate();
        }, dismissed);
    }

    private final class StoryPaper extends FrameLayout {
        private final JourneyPaperMotion.Plane plane = new JourneyPaperMotion.Plane();
        private JourneyPaperMotion.Pose pose;

        StoryPaper(Context context) { super(context); }

        void paint(JourneyPaperMotion.Pose next, float releaseY, float releaseScale) {
            pose = next;
            motionScale = next.scale() * releaseScale;
            applyScale();
            setTranslationY(dp(1) * next.y() + releaseY * Math.min(1, next.scale()));
            setRotation(REST_TILT + next.tilt());
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (pose == null) {
                super.dispatchDraw(canvas);
                return;
            }
            float unit = getResources().getDisplayMetrics().density * compositionScale;
            plane.pose(pose, getWidth(), getHeight(), unit, 920 * unit / fit, .46f);
            if (!plane.visible()) return;
            int saved = canvas.save();
            canvas.concat(plane.transform());
            super.dispatchDraw(canvas);
            canvas.restoreToCount(saved);
        }
    }

    private void runMotion(int duration, java.util.function.Consumer<Float> sample, Runnable completed) {
        ValueAnimator next = ValueAnimator.ofFloat(0, duration);
        clock = next;
        next.setDuration(duration);
        next.setInterpolator(new LinearInterpolator());
        next.addUpdateListener(animation -> sample.accept((float) animation.getAnimatedValue()));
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

    private void applyScale() {
        card.setScaleX(fit * motionScale);
        card.setScaleY(fit * motionScale);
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
        if (starArtwork != null) starArtwork.close();
        starArtwork = null;
        starSeconds = 0;
        ValueAnimator retired = clock;
        clock = null;
        if (retired != null) retired.cancel();
        super.onDetachedFromWindow();
    }

    private int dp(float value) {
        return Math.round(value * compositionScale * getResources().getDisplayMetrics().density);
    }
}
