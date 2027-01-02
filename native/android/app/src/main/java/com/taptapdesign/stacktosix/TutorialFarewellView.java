package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.function.BooleanSupplier;

/** The final tutorial sheet belongs to the settled selection route. */
final class TutorialFarewellView extends FrameLayout {
    private final FrameLayout sheet;
    private final View veil;
    private final ImageView illustration;
    private final ModalCtaButton button;
    private final BooleanSupplier acknowledge;
    private final Runnable closed;
    private ValueAnimator motion;
    private boolean awaitingLayout, closing;
    private int bottomInset;

    TutorialFarewellView(Context context, BooleanSupplier acknowledge, Runnable closed) {
        super(context);
        this.acknowledge = acknowledge;
        this.closed = closed;
        setClickable(true);
        setClipChildren(false);

        veil = new View(context);
        veil.setBackgroundColor(0x80dcb7a3);
        addView(veil, new LayoutParams(-1, -1));
        sheet = new FrameLayout(context);
        sheet.setClipChildren(false);
        sheet.setClipToPadding(false);
        addView(sheet, new LayoutParams(-1, dp(241), Gravity.BOTTOM));

        ImageView face = new ImageView(context);
        face.setImageResource(R.drawable.tutorial_paper);
        face.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable round = new GradientDrawable();
        round.setColor(Color.WHITE);
        round.setCornerRadius(dp(36));
        face.setBackground(round);
        face.setClipToOutline(true);
        sheet.addView(face, new LayoutParams(-1, dp(305)));

        illustration = new ImageView(context);
        illustration.setImageResource(R.drawable.tutorial_farewell_art);
        illustration.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sheet.addView(illustration, new LayoutParams(0, 0, Gravity.TOP | Gravity.CENTER_HORIZONTAL));

        TextView title = label(26, true);
        String headline = context.getString(R.string.tutorial_farewell_title);
        SpannableString styled = new SpannableString(headline);
        int accent = headline.indexOf(' ');
        styled.setSpan(new ForegroundColorSpan(0xffe77449), 0,
                accent < 0 ? headline.length() : accent, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(styled);
        sheet.addView(title, row(-1, 38, 28));

        TextView body = label(18, false);
        body.setText(R.string.tutorial_farewell_body);
        sheet.addView(body, row(280, 56, 76));

        button = new ModalCtaButton(context);
        button.setText(R.string.tutorial_high_five);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        button.setTextColor(0xfffff4de);
        button.setTextSize(23);
        button.setPadding(0, 0, 0, dp(5));
        button.setSoundEffectsEnabled(false);
        button.setStateListAnimator(null);
        button.setBackground(new ReleaseCtaFace(getResources().getDisplayMetrics().density));
        button.setEnabled(false);
        button.setOnClickListener(v -> close());
        sheet.addView(button, row(156, 81, 148));
        setOnApplyWindowInsetsListener((view, insets) -> {
            int bottom = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                    : insets.getSystemWindowInsetBottom();
            if (bottom != bottomInset) {
                bottomInset = bottom;
                sheet.getLayoutParams().height = dp(229) + Math.max(dp(12), bottom);
                face.getLayoutParams().height = sheet.getLayoutParams().height + dp(64);
                sheet.requestLayout();
            }
            return insets;
        });
    }

    private TextView label(int size, boolean title) {
        TextView label = new TextView(getContext());
        label.setGravity(Gravity.CENTER);
        label.setTextSize(size);
        label.setTextColor(0xffcf9373);
        label.setIncludeFontPadding(false);
        label.setTypeface(getResources().getFont(title ? R.font.baloo_extra_bold : R.font.baloo_medium));
        return label;
    }

    private LayoutParams row(int width, int height, int top) {
        LayoutParams params = new LayoutParams(width < 0 ? width : dp(width), dp(height),
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        params.topMargin = dp(top);
        return params;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        boolean tablet = width >= dp(600) && height >= dp(850) && width < height;
        float scale = tablet ? 1.4f : 1f;
        LayoutParams art = (LayoutParams) illustration.getLayoutParams();
        art.width = Math.max(1, Math.min(width - dp(28), dp(360 * scale)));
        art.height = Math.round(art.width * (float) illustration.getDrawable().getIntrinsicHeight()
                / illustration.getDrawable().getIntrinsicWidth());
        art.topMargin = dp(35 * scale) - art.height;
        super.onMeasure(widthSpec, heightSpec);
    }

    void open() {
        awaitingLayout = true;
        sheet.setVisibility(INVISIBLE);
        veil.setAlpha(0f);
        requestLayout();
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (!awaitingLayout) return;
        awaitingLayout = false;
        sheet.setVisibility(VISIBLE);
        AndroidGameAudio audio = AndroidGameAudio.from(this);
        if (audio != null) audio.tutorialVoice(this, "farewell");
        animateSheet(true, () -> button.setEnabled(true));
    }

    private void close() {
        if (closing || !button.isEnabled() || !acknowledge.getAsBoolean()) return;
        closing = true;
        button.accepted();
        AndroidHaptics.emit(this, AndroidHaptics.Style.LIGHT);
        button.setEnabled(false);
        AndroidGameAudio.cue(this, "cta");
        animateSheet(false, closed);
    }

    private void animateSheet(boolean opening, Runnable complete) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            sheet.setTranslationY(0);
            veil.setAlpha(opening ? 1 : 0);
            complete.run();
            return;
        }
        ValueAnimator track = ValueAnimator.ofFloat(0, 1);
        motion = track;
        track.setInterpolator(new LinearInterpolator());
        track.setDuration(opening ? 780 : 280);
        track.addUpdateListener(frame -> {
            float t = (float) frame.getAnimatedValue();
            float offset = opening ? entrance(t) : t * t * t;
            sheet.setTranslationY(sheet.getHeight() * offset);
            veil.setAlpha(opening ? Math.min(1, t * 2.45f) : 1 - t);
        });
        track.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (motion != animation) return;
                motion = null;
                if (isAttachedToWindow()) complete.run();
            }
        });
        track.start();
        setForeground(hasWindowFocus());
    }

    private static float entrance(float t) {
        if (t < .66f) return 1 - 1.045f * smooth(t / .66f);
        if (t < .86f) return -.045f + .053f * smooth((t - .66f) / .20f);
        return .008f * (1 - smooth((t - .86f) / .14f));
    }

    private static float smooth(float t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    void setForeground(boolean active) {
        if (motion == null) return;
        if (active && motion.isPaused()) motion.resume();
        else if (!active && !motion.isPaused()) motion.pause();
    }

    @Override protected void onDetachedFromWindow() {
        ValueAnimator retired = motion;
        motion = null;
        if (retired != null) retired.cancel();
        super.onDetachedFromWindow();
    }
}
