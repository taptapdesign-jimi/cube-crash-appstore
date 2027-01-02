package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** The four Journey HUD groups. The Stage owns their shared finite entry clock. */
final class ForestBoardHud extends FrameLayout {
    static final float ENTRY_WAIT = .100f;
    static final float NAVIGATION_SPEED = 1.56f;
    private final ImageView close;
    private final IconTapFeedback.Image backpack;
    private final FrameLayout backpackGroup;
    private final BackpackAlertView backpackAlert;
    private boolean backpackPresented, backpackUnread;
    private boolean backpackAlertRequested;
    private final boolean arcade;
    private final Counter score;
    private final Counter combo;
    private final View[] entryOrder;
    private final float density;

    ForestBoardHud(Context context, boolean arcade, Runnable exit, Runnable openBackpack, Runnable openScore, Runnable openCombo) {
        super(context);
        this.arcade = arcade;
        density = getResources().getDisplayMetrics().density;
        setClipChildren(false);
        setClipToPadding(false);
        close = action(R.drawable.settings_dismiss, R.string.settings_close_sheet, exit);
        backpack = action(arcade ? R.drawable.arcade_box : R.drawable.nav_journey,
                arcade ? R.string.arcade_open_box : R.string.tutorial_open_backpack, openBackpack);
        backpackGroup = new FrameLayout(context);
        backpackGroup.setClipChildren(false);
        backpackGroup.setClipToPadding(false);
        backpackGroup.addView(backpack, new LayoutParams(-1, -1));
        backpackAlert = new BackpackAlertView(context, R.drawable.backpack_unread, true, 0, .4f);
        if (!arcade) backpackGroup.addView(backpackAlert, new LayoutParams(0, 0, Gravity.TOP | Gravity.LEFT));
        score = new Counter(context, true);
        combo = new Counter(context, false);
        score.contact.bind(score, false, openScore);
        combo.contact.bind(combo, false, openCombo);
        score.setFocusable(true);
        combo.setFocusable(true);
        entryOrder = new View[]{score, close, combo, backpackGroup};
        for (View group : entryOrder) addView(group, new LayoutParams(0, 0, Gravity.TOP | Gravity.LEFT));
    }

    private IconTapFeedback.Image action(int resource, int description, Runnable pressed) {
        IconTapFeedback.Image icon = new IconTapFeedback.Image(getContext());
        icon.setImageResource(resource);
        ReleaseMotion.filter(icon.getDrawable());
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setContentDescription(getResources().getString(description));
        icon.setFocusable(true);
        if (resource == R.drawable.nav_journey || resource == R.drawable.arcade_box) icon.setOnClickListener(v -> pressed.run());
        else icon.contact.bind(icon, false, pressed);
        return icon;
    }

    void showGroups(boolean visible, boolean showCombo, boolean showClose, boolean allowActions,
                    boolean allowBackpack) {
        score.setVisibility(visible ? VISIBLE : INVISIBLE);
        combo.setVisibility(visible && showCombo ? VISIBLE : INVISIBLE);
        close.setVisibility(visible && showClose ? VISIBLE : INVISIBLE);
        backpackGroup.setVisibility(visible ? VISIBLE : INVISIBLE);
        close.setEnabled(allowActions);
        score.setEnabled(allowActions);
        combo.setEnabled(allowActions);
        backpack.setEnabled(allowActions && allowBackpack);
    }

    boolean hitsAction(float x, float y) {
        return hits(close, x, y) || hits(score, x, y) || hits(combo, x, y)
                || backpack.isEnabled() && hits(backpackGroup, x, y);
    }

    private static boolean hits(View action, float x, float y) {
        return action.getVisibility() == VISIBLE && action.isEnabled()
                && x >= action.getX() && x < action.getX() + action.getWidth()
                && y >= action.getY() && y < action.getY() + action.getHeight();
    }

    android.graphics.PointF trophyCenter() {
        return new android.graphics.PointF(getX() + score.getX() + score.iconCenterX(),
                getY() + score.getY() + score.getHeight() / 2f);
    }

    android.graphics.PointF tutorialTarget(boolean collection) {
        View target = collection ? backpackGroup : combo;
        if (target.getVisibility() != VISIBLE || target.getWidth() == 0) return null;
        float center = collection ? target.getWidth() / 2f : combo.iconCenterX();
        return new android.graphics.PointF(getX() + target.getX() + center,
                getY() + target.getY() + target.getHeight() / 2f);
    }

    void creditCoin(int currentScore) {
        score.value(currentScore);
        score.pulseCoin();
    }

    void setValues(int currentScore, int currentCombo) {
        score.value(currentScore);
        setCombo(currentCombo);
    }

    void setCombo(int currentCombo) {
        combo.value(currentCombo);
    }

    Bitmap historyIcon(boolean comboHistory) {
        return (comboHistory ? combo : score).art[0];
    }

    void setBackpackUnread(boolean unread) {
        backpackUnread = !arcade && unread;
        backpackAlert.setUnread(backpackUnread && !backpackPresented);
    }

    void setBackpackAlertActive(boolean active) {
        backpackAlertRequested = active;
        refreshBackpackAlertMotion();
    }

    private void refreshBackpackAlertMotion() {
        backpackAlert.setMotionActive(backpackAlertRequested && backpackGroup.getAlpha() > .01f);
    }

    void setBackpackPresented(boolean presented) {
        if (backpackPresented == presented) return;
        backpackPresented = presented;
        if (presented) backpackAlert.dismissFromHud();
        else backpackAlert.setUnread(backpackUnread);
        backpack.setImageResource(arcade ? (presented ? R.drawable.arcade_box_open : R.drawable.arcade_box)
                : (presented ? R.drawable.nav_backpack_open : R.drawable.nav_journey));
        ReleaseMotion.filter(backpack.getDrawable());
        backpack.contact.play();
    }

    int place(float width, ForestBoardGeometry geometry) {
        boolean tablet = geometry.tablet();
        float scale = tablet ? 1.4f : 1;
        float phoneScale = width / 390;
        float closeX = 44.1f * phoneScale, backpackX = 338.9f * phoneScale;
        float scoreX = 117.8f * phoneScale;
        float row = geometry.valueRow();
        float bagSize = tablet ? 40 * scale : 36.8f;
        float comboX = width - 36 - (combo.artWidth() / density + 4 + combo.labelWidth()) / 2
                - Math.round(width * .05f) - 67.4f * phoneScale;
        if (tablet) {
            float left = geometry.left(), right = left + geometry.width();
            closeX = left + 22 * scale;
            backpackX = right - bagSize / 2;
            float step = (backpackX - closeX) / 3;
            scoreX = closeX + step;
            comboX = closeX + 2 * step;
        }
        positionAction(close, closeX, tablet ? row : phoneNavRow(44) - .4f, 24 * scale, 44 * scale);
        float bagRow = tablet ? row : phoneNavRow(346) - 1.6f;
        position(backpackGroup, backpackX - 22 * scale, bagRow - 22 * scale, 44 * scale, 44 * scale);
        int bagPadding = pixels((44 * scale - bagSize) / 2);
        backpack.setPadding(bagPadding, bagPadding, bagPadding, bagPadding);
        if (!arcade) {
            position(backpackAlert, (34 - 23f / 2) * scale, (9 - 23f * 46 / 48 / 2) * scale,
                    23 * scale, 23f * 46 / 48 * scale);
        }
        close.setRotation(14);
        backpackGroup.setRotation(-14);
        // The iPhone's interior values sit below the outer navigation controls.
        // Keep the arc independent of tall phones' board and meter geometry.
        float scoreRow = tablet ? row : phoneNavRow(117.8f) - .2f;
        float comboRow = tablet ? row : phoneNavRow(comboX / phoneScale) - 1.5f;
        positionCounter(score, scoreX, scoreRow, scale, width);
        positionCounter(combo, comboX, comboRow, scale, width);
        return pixels(Math.max(scoreRow, comboRow) + 28 * scale);
    }

    private float phoneNavRow(float designX) {
        float top = 47 + 844 * .02f - 16;
        float row = top + 26 - ((top + 66) - (top + 66) * .8f) / 2 + 8;
        float depth = 49 * .288f, u = designX / 390;
        return row + 4 * depth * u * (1 - u) - depth;
    }

    private void positionAction(ImageView view, float x, float y, float side, float hitSide) {
        int padding = pixels((hitSide - side) / 2);
        view.setPadding(padding, padding, padding, padding);
        position(view, x - hitSide / 2, y - hitSide / 2, hitSide, hitSide);
    }

    private void positionCounter(Counter view, float x, float y, float scale, float viewport) {
        float iconSide = 28 * scale, height = 40 * scale;
        // Reserve ink for the trophy contact and coin pulses at their largest pose.
        float overscan = view.trophy ? 8 * scale : 0;
        float left = x - iconSide / 2 - overscan;
        view.layoutArt(scale, left, viewport, overscan);
        float counterWidth = Math.min(92 * scale + overscan, viewport - left);
        position(view, left, y - height / 2 - overscan, counterWidth, height + 2 * overscan);
    }

    private void position(View view, float x, float y, float width, float height) {
        LayoutParams params = (LayoutParams) view.getLayoutParams();
        params.width = pixels(width);
        params.height = pixels(height);
        params.leftMargin = pixels(x);
        params.topMargin = pixels(y);
    }

    private int pixels(float logical) {
        return Math.round(logical * density);
    }

    void paintEntry(float seconds) {
        for (int index = 0; index < entryOrder.length; index++) {
            float elapsed = (seconds - ENTRY_WAIT) * NAVIGATION_SPEED;
            float progress = ForestDragMotion.unit((elapsed - .10f - .13f * index) / .56f);
            float spring = ForestDragMotion.backOut(progress, 1.8f);
            float scale = ForestDragMotion.mix(.65f, 1, spring);
            if (index == 0 && scale > 1) scale = 1 + (scale - 1) * 1.2f;
            View group = entryOrder[index];
            group.setScaleX(scale);
            group.setScaleY(scale);
            group.setTranslationY(-30 * density * (1 - spring));
            group.setAlpha(ForestDragMotion.unit(spring));
        }
    }

    void paintClearedExit(float seconds) {
        int[] order = {3, 0, 2, 1};
        for (int index = 0; index < entryOrder.length; index++) {
            float delay = ClearedBoardDeparture.HUD_LEAD_SECONDS + order[index] * ClearedBoardDeparture.STAGGER_SECONDS;
            float progress = ForestDragMotion.unit((seconds - delay) / ClearedBoardDeparture.ELEMENT_SECONDS);
            float spring = ForestDragMotion.backOut(1 - progress, 1.8f);
            float scale = ForestDragMotion.mix(.65f, 1, spring);
            if (index == 0 && scale > 1) scale = 1 + (scale - 1) * 1.2f;
            View group = entryOrder[index];
            group.setScaleX(scale);
            group.setScaleY(scale);
            group.setTranslationY(-30 * density * (1 - spring));
            group.setAlpha(ForestDragMotion.unit(spring));
        }
    }

    void paintTutorialEntry(float seconds) {
        tutorialArrive(score, seconds);
        tutorialArrive(combo, seconds - .13f / NAVIGATION_SPEED);
        tutorialArrive(backpackGroup, seconds - .26f / NAVIGATION_SPEED);
        refreshBackpackAlertMotion();
    }

    private void tutorialArrive(View group, float seconds) {
        group.setTranslationY(18 * density * (1 - ForestDragMotion.cubicOut(seconds / .43f)));
        group.setAlpha(ForestDragMotion.unit(seconds / .34f));
    }

    /** Cached original art and digits, with the score following the divider tangent. */
    private final class Counter extends View {
        private final IconTapFeedback contact = new IconTapFeedback(this);
        private final Bitmap[] art;
        private final boolean trophy;
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF target = new RectF();
        private String digits = "";
        private float side, viewportWidth, localLeft, textSize, inkInset;
        private int artwork;
        private long coinStart;
        private int coinBurst;
        private float iconStart = 1, numberStart = 1, numberPeak = 1, numberRise;

        Counter(Context context, boolean trophy) {
            super(context);
            this.trophy = trophy;
            art = trophy ? new Bitmap[]{load(R.drawable.board_hud_score)}
                    : new Bitmap[]{load(R.drawable.board_hud_combo), load(R.drawable.board_hud_combo_extra),
                    load(R.drawable.board_hud_combo_mega)};
            brush.setTypeface(getResources().getFont(R.font.baloo_bold));
            brush.setColor(trophy ? 0xffcf9373 : 0xffe77449);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            layoutArt(1, 0, 390, 0);
            value(0);
        }

        private Bitmap load(int resource) {
            return BitmapFactory.decodeResource(getResources(), resource);
        }

        void value(int number) {
            String next = displayNumber(number);
            if (digits.equals(next)) return;
            digits = next;
            artwork = trophy || number < 5 ? 0 : number < 10 ? 1 : 2;
            setContentDescription(getResources().getString(trophy ? R.string.journey_result_score
                    : R.string.board_history_combo_action, number));
            invalidate();
        }

        void pulseCoin() {
            if (!ValueAnimator.areAnimatorsEnabled()) {
                coinStart = 0;
                coinBurst = 0;
                invalidate();
                return;
            }
            long now = SystemClock.uptimeMillis();
            float previous = coinStart == 0 ? Float.POSITIVE_INFINITY : (now - coinStart) / 1000f;
            iconStart = trophyScale(previous);
            numberStart = scoreScale(previous);
            coinBurst = previous >= numberRise + 1.05f ? 1 : Math.min(coinBurst + 1, 6);
            numberPeak = Math.min(1.79f, 1.46f + (coinBurst - 1) * .084f);
            numberRise = Math.max(.08f, .16f - (numberStart - 1) * .06f);
            coinStart = now;
            invalidate();
        }

        private float trophyScale(float time) {
            if (time >= .23f) return 1;
            return time < .08f
                    ? ForestDragMotion.mix(iconStart, 1.30f, ForestDragMotion.cubicOut(time / .08f))
                    : ForestDragMotion.mix(1.30f, 1, ForestDragMotion.backOut((time - .08f) / .15f, 1.7f));
        }

        private float scoreScale(float time) {
            float release = numberRise - .01f;
            if (time >= release + 1.05f) return 1;
            float peak = ForestDragMotion.mix(numberStart, numberPeak,
                    ForestDragMotion.backOut(Math.min(time, release) / numberRise, 3));
            return time < release ? peak
                    : ForestDragMotion.mix(peak, 1, ForestDragMotion.cubicOut((time - release) / 1.05f));
        }

        void layoutArt(float scale, float left, float viewport, float overscan) {
            inkInset = overscan * density;
            side = 28 * scale * density;
            textSize = 18 * scale * density;
            brush.setTextSize(textSize);
            localLeft = left * density;
            viewportWidth = viewport * density;
        }

        float artWidth() {
            return side * art[0].getWidth() / Math.max(art[0].getWidth(), art[0].getHeight());
        }

        float labelWidth() {
            brush.setTextSize(14 * density);
            float width = brush.measureText("x");
            brush.setTextSize(textSize);
            return (width + brush.measureText("0")) / density;
        }

        float iconCenterX() { return inkInset + side / 2; }

        @Override protected void onDraw(Canvas canvas) {
            float x = iconCenterX(), y = getHeight() / 2f, scale = side / (28 * density);
            Bitmap image = art[artwork];
            float artScale = side / Math.max(image.getWidth(), image.getHeight());
            float halfWidth = image.getWidth() * artScale / 2;
            float halfHeight = image.getHeight() * artScale / 2;
            target.set(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight);
            int angle = canvas.save();
            canvas.rotate(trophy ? 3.422355f : -2.374914f, x, y);
            int icon = canvas.save();
            contact.paint(canvas, x, y);
            float coinTime = coinStart == 0 ? Float.POSITIVE_INFINITY : (SystemClock.uptimeMillis() - coinStart) / 1000f;
            if (trophy) {
                float pulse = trophyScale(coinTime);
                canvas.scale(pulse, pulse, x, y);
            }
            canvas.drawBitmap(image, null, target, brush);
            canvas.restoreToCount(icon);
            float labelLeft = x + artWidth() / 2 + (trophy ? 6 : 4) * scale * density;
            if (!trophy) {
                brush.setTextSize(14 * scale * density);
                canvas.drawText("x", labelLeft, baseline(y), brush);
                labelLeft += brush.measureText("x");
                brush.setTextSize(textSize);
                canvas.drawText(digits, labelLeft, baseline(y), brush);
            }
            canvas.restoreToCount(angle);
            if (trophy) {
                int number = canvas.save();
                float pulse = scoreScale(coinTime);
                canvas.scale(pulse, pulse, labelLeft, y);
                drawArchedScore(canvas, labelLeft, y);
                canvas.restoreToCount(number);
                if (coinTime < numberRise + 1.05f) postInvalidateOnAnimation();
            }
        }

        private float baseline(float centerY) {
            return centerY - (brush.ascent() + brush.descent()) / 2;
        }

        private void drawArchedScore(Canvas canvas, float left, float centerY) {
            float position = left;
            float depth = 14.112f * density;
            float start = (localLeft + left) / viewportWidth;
            for (int index = 0; index < digits.length(); index++) {
                float advance = brush.measureText(digits, index, index + 1);
                float middle = position + advance / 2;
                float u = (localLeft + middle) / viewportWidth;
                float y = centerY + 4 * depth * (u * (1 - u) - start * (1 - start));
                float tilt = (float) Math.toDegrees(Math.atan(4 * depth * (1 - 2 * u) / viewportWidth));
                int saved = canvas.save();
                canvas.rotate(tilt, middle, y);
                canvas.drawText(digits, index, index + 1, position, baseline(y), brush);
                canvas.restoreToCount(saved);
                position += advance;
            }
        }
    }

    static String displayNumber(int value) {
        String text = Integer.toString(value);
        int first = value < 0 ? 1 : 0;
        if (text.length() - first <= 3) return text;
        StringBuilder grouped = new StringBuilder(text);
        for (int position = text.length() - 3; position > first; position -= 3) {
            grouped.insert(position, '.');
        }
        return grouped.toString();
    }
}
