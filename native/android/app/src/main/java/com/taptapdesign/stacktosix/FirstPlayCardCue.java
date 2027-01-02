package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

/** The live card supplies the pose, while this view owns the finite prompt reveal. */
final class FirstPlayCardCue extends View {
    private static final PathInterpolator ENTER = new PathInterpolator(.42f, 0, .2f, 1);
    private static final PathInterpolator SETTLE = new PathInterpolator(.42f, 0, .58f, 1);
    private final View card;
    private final Drawable hand;
    private final Drawable paper;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF hint = new RectF();
    private final float density;
    private final String label;
    private ValueAnimator clock;
    private float cueScale = 1;
    private View shade;

    FirstPlayCardCue(Context context, View card) {
        super(context);
        this.card = card;
        density = getResources().getDisplayMetrics().density;
        label = getResources().getString(R.string.tutorial_tap_card);
        hand = context.getDrawable(R.drawable.tutorial_drag_hand).mutate();
        paper = context.getDrawable(R.drawable.tutorial_paper).mutate();
        ink.setTextSize(17 * density);
        ink.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void enter(View shade) {
        this.shade = shade;
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        cueScale = 0;
        shade.setAlpha(0);
        run(1050, time -> {
            shade.setAlpha(Math.min(1, time / 320));
            cueScale = time < 780 ? 1.025f * ENTER.getInterpolation(time / 780)
                    : 1.025f - .025f * SETTLE.getInterpolation((time - 780) / 270);
            invalidate();
        });
    }

    void dismiss(Runnable completed) {
        float opacity = shade.getAlpha();
        run(ValueAnimator.areAnimatorsEnabled() ? 280 : 150, time -> {
            float alpha = 1 - time;
            shade.setAlpha(opacity * alpha);
            setAlpha(alpha);
        }, completed);
    }

    private void run(int duration, java.util.function.Consumer<Float> sample) {
        run(duration, time -> sample.accept(time * duration), () -> {});
    }

    private void run(int duration, java.util.function.Consumer<Float> sample, Runnable completed) {
        retire();
        clock = ValueAnimator.ofFloat(0, 1);
        clock.setDuration(duration);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(frame -> sample.accept((Float) frame.getAnimatedValue()));
        clock.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (clock != animation) return;
                clock = null;
                completed.run();
            }
        });
        clock.start();
        setForeground(hasWindowFocus());
    }

    void setForeground(boolean focused) {
        if (clock == null || !clock.isStarted()) return;
        if (focused && clock.isPaused()) clock.resume();
        else if (!focused && !clock.isPaused()) clock.pause();
    }

    void retire() {
        ValueAnimator retired = clock;
        clock = null;
        if (retired != null) retired.cancel();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (card.getWidth() == 0 || cueScale <= 0) return;
        int saved = canvas.save();
        canvas.translate(card.getLeft(), card.getTop());
        canvas.concat(card.getMatrix());
        float mid = card.getWidth() / 2f;
        hint.set(mid - 75 * density, -48 * density, mid + 75 * density, -8 * density);
        canvas.scale(cueScale, cueScale, hint.centerX(), hint.centerY());
        ink.setColor(0x30ad6633);
        canvas.drawRoundRect(hint.left, hint.top + 4 * density, hint.right,
                hint.bottom + 4 * density, 12 * density, 12 * density, ink);
        paper.setAlpha(220);
        paper.setBounds(Math.round(hint.left), Math.round(hint.top), Math.round(hint.right), Math.round(hint.bottom));
        paper.draw(canvas);
        float left = hint.centerX() - ink.measureText(label) / 2;
        float baseline = hint.centerY() - (ink.ascent() + ink.descent()) / 2;
        ink.setColor(0xffcf9373);
        canvas.drawText(label, left, baseline, ink);
        ink.setColor(0xffe77449);
        canvas.drawText(label, 0, label.indexOf(' '), left, baseline, ink);
        canvas.restoreToCount(saved);

        float width = Math.min(getWidth() * .34f, 190 * density) * .7f;
        float height = width * hand.getIntrinsicHeight() / hand.getIntrinsicWidth();
        float[] anchor = {mid + width * .38f + 32 * density,
                card.getHeight() / 2f + height * .18f - 10 * density};
        card.getMatrix().mapPoints(anchor);
        float x = card.getLeft() + anchor[0], y = card.getTop() + anchor[1];
        saved = canvas.save();
        canvas.scale(cueScale, cueScale, x, y);
        hand.setBounds(Math.round(x - width * .72f), Math.round(y - height * .22f),
                Math.round(x + width * .28f), Math.round(y + height * .78f));
        hand.draw(canvas);
        canvas.restoreToCount(saved);
    }
}
