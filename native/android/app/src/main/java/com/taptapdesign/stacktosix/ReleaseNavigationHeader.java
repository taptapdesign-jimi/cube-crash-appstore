package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

final class ReleaseNavigationHeader extends FrameLayout {
    static final int CONTENT_HEIGHT_DP = 66;
    static final float DIVIDER_DEPTH_DP = 14.112f;
    private static final int SHADOW_BAND_DP = 49;
    private static final int PAPER_CLEARANCE_DP = 12;
    private final HeaderPaper paper;
    private final IconTapFeedback.Image leading;
    private final View backTarget;
    private final IconTapFeedback.Image trailing;
    private final BackpackAlertView unread;
    private final TextView title;
    private int topInset;

    ReleaseNavigationHeader(Context context, int label, int backLabel, Runnable back, boolean backpack) {
        this(context, label, backLabel, back, backpack ? R.drawable.nav_journey : 0,
                backpack ? R.string.backpack : 0, null);
    }

    ReleaseNavigationHeader(Context context, int label, int backLabel, Runnable back,
                            int trailingIcon, int trailingLabel, Runnable trailingAction) {
        this(context, label, backLabel, back, trailingIcon, trailingLabel, trailingAction, R.drawable.navigation_back);
    }

    ReleaseNavigationHeader(Context context, int label, int backLabel, Runnable back,
                            int trailingIcon, int trailingLabel, Runnable trailingAction, int leadingIcon) {
        super(context);
        setClipChildren(false);

        paper = new HeaderPaper(context);
        addView(paper);

        title = new TextView(context);
        title.setText(label);
        title.setTextSize(28);
        title.setTextColor(Color.rgb(207, 147, 115));
        title.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        title.setGravity(Gravity.CENTER);
        addView(title);

        leading = new IconTapFeedback.Image(context);
        leading.setImageResource(leadingIcon);
        ReleaseMotion.filter(leading.getDrawable());
        leading.setPadding(dp(13), dp(13), dp(13), dp(13));
        leading.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(leading);
        backTarget = new View(context);
        backTarget.setContentDescription(getResources().getString(backLabel));
        backTarget.setOnClickListener(view -> back.run());
        backTarget.setFocusable(true);
        backTarget.setSoundEffectsEnabled(false);
        addView(backTarget);

        trailing = new IconTapFeedback.Image(context);
        if (trailingIcon != 0) {
            trailing.setImageResource(trailingIcon);
            ReleaseMotion.filter(trailing.getDrawable());
            trailing.setContentDescription(getResources().getString(trailingLabel));
            if (trailingAction != null) {
                trailing.setOnClickListener(view -> trailingAction.run());
                trailing.setFocusable(true);
                trailing.setSoundEffectsEnabled(false);
            }
            addView(trailing);
        }
        unread = new BackpackAlertView(context, R.drawable.backpack_unread, true, 2, 1);
        if (trailingIcon == R.drawable.nav_journey && trailingAction != null) {
            addView(unread);
        }
        setOnApplyWindowInsetsListener((view, insets) -> {
            int inset = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top
                    : Math.max(insets.getStableInsetTop(),
                            insets.getDisplayCutout() == null ? 0 : insets.getDisplayCutout().getSafeInsetTop());
            if (topInset != inset) {
                topInset = inset;
                requestLayout();
            }
            return insets;
        });
    }


    void playTrailingContact() {
        trailing.contact.play();
    }

    void playBackContact() {
        leading.contact.play();
    }

    boolean hitsVisibleBack(android.view.MotionEvent event) {
        return isShown() && getAlpha() > .1f && leading.getAlpha() > .1f
                && ModalVerticalDrag.hits(backTarget, event);
    }

    void setTrailingIcon(int resource) {
        if (trailing.getParent() != this) return;
        trailing.setImageResource(resource);
        ReleaseMotion.filter(trailing.getDrawable());
    }

    void setTrailingUnread(boolean visible) {
        if (unread.getParent() == this) unread.setUnread(visible);
    }

    void setBackpackAlertActive(boolean active) {
        unread.setMotionActive(active);
    }

    Animator backpackIdle() {
        return ReleaseMotion.idleClock(9000, clock -> paintBackpackIdle(clock.getCurrentPlayTime()));
    }

    void paintBackpackIdle(long elapsedMillis) {
        float lift = -(float) Math.sin((elapsedMillis % 9000L) * 2 * Math.PI / 9000) * dp(4.8f);
        trailing.setTranslationY(lift);
        unread.setTranslationY(lift);
    }

    void resetBackpackIdle() {
        paintBackpackIdle(0);
    }

    void setCloseArtworkSize(int size) {
        int inset = dp((54 - size) / 2f);
        leading.setPadding(inset, inset, inset, inset);
    }

    int rowHeight() {
        return Math.round((topInset + dp(CONTENT_HEIGHT_DP)) * 0.8f);
    }

    int paperEdgeHeight() {
        return rowHeight() + dp(PAPER_CLEARANCE_DP) + dp(DIVIDER_DEPTH_DP);
    }

    int paintedHeight() {
        return paperEdgeHeight() + dp(SHADOW_BAND_DP);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = paintedHeight();
        float center = topInset + dp(34) - (topInset + dp(CONTENT_HEIGHT_DP) - rowHeight()) / 2f;
        place(paper, 0, 0, width, height);
        place(title, dp(72), Math.round(center) - dp(20), Math.max(0, width - dp(144)), dp(40));
        place(leading, dp(10), Math.round(center) - dp(27), dp(54), dp(54));
        place(backTarget, dp(10), Math.round(center) - dp(27), dp(54), dp(54));
        leading.setRotation((float) Math.toDegrees(Math.atan(4.0 * dp(DIVIDER_DEPTH_DP)
                * (1 - 2.0 * dp(37) / Math.max(1, width)) / Math.max(1, width))));
        if (trailing.getParent() == this) {
            place(trailing, width - dp(58), Math.round(center) - dp(20), dp(40), dp(40));
            trailing.setRotation(-leading.getRotation());
        }
        if (unread.getParent() == this) {
            place(unread, width - dp(37), Math.round(center) - dp(28), dp(28), dp(28));
        }
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    List<Animator> motion(boolean entering, boolean reduced, long handoff) {
        List<Animator> result = new ArrayList<>();
        if (reduced) {
            result.add(ReleaseMotion.fade(this, entering, entering ? 167 : 133, 0));
            return result;
        }
        result.add(ReleaseMotion.headerCaption(title, entering, handoff + (entering ? 0 : 167)));
        result.add(ReleaseMotion.headerCaption(leading, entering, handoff + (entering ? 64 : 0)));
        if (trailing.getParent() == this) {
            result.add(ReleaseMotion.headerCaption(trailing, entering, handoff + (entering ? 147 : 83)));
        }
        if (unread.getParent() == this) {
            result.add(ReleaseMotion.headerCaption(unread, entering, handoff + (entering ? 147 : 83)));
        }
        result.add(ReleaseMotion.fade(paper, entering, entering ? 120 : 359, handoff + (entering ? 0 : 42)));
        if (!entering) {
            result.add(ReleaseMotion.offset(paper, 0, dp(10.08f), 359, 42));
        } else {
            paper.setTranslationY(0);
        }
        return result;
    }

    private void place(View view, int x, int y, int width, int height) {
        LayoutParams params = (LayoutParams) view.getLayoutParams();
        params.gravity = Gravity.TOP;
        params.leftMargin = x;
        params.topMargin = y;
        params.width = width;
        params.height = height;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class HeaderPaper extends View {
        private final Bitmap texture;
        private final Bitmap sourceShadow;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private Bitmap rendered;

        HeaderPaper(Context context) {
            super(context);
            texture = BitmapFactory.decodeResource(getResources(), R.drawable.home_footer);
            sourceShadow = BitmapFactory.decodeResource(getResources(), R.drawable.navigation_shadow);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            if (width <= 0 || height <= 0) {
                return;
            }
            rendered = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas target = new Canvas(rendered);
            float row = rowHeight() + dp(PAPER_CLEARANCE_DP);
            float arch = dp(DIVIDER_DEPTH_DP);
            Path edge = new Path();
            edge.moveTo(0, row);
            edge.quadTo(width / 2f, row + 2 * arch, width, row);
            edge.lineTo(width, height);
            edge.lineTo(0, height);
            edge.close();
            target.drawColor(Color.argb(204, 243, 238, 232));
            paint.setAlpha(128);
            target.drawBitmap(texture, null, new RectF(0, 0, width, row + arch), paint);
            Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
            mask.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT));
            target.drawPath(edge, mask);

            drawDivider(target, sourceShadow, paint, width, height, row, arch, dp(SHADOW_BAND_DP), .10f);
            paint.setAlpha(255);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (rendered != null) {
                canvas.drawBitmap(rendered, 0, 0, paint);
            }
        }
    }

    /** Paint the original shadow in pixel-aligned strips along the paper curve. */
    static void drawDivider(Canvas canvas, Bitmap source, Paint paint, int width, int height,
                            float edgeY, float depth, float band, float inset) {
        if (source == null) return;
        paint.setAlpha(140);
        RectF frame = new RectF(width * inset, 0, width * (1 - inset), band);
        Matrix warp = new Matrix();
        for (int slice = 0; slice < 32; slice++) {
            int x0 = Math.round(width * slice / 32f);
            int x1 = Math.round(width * (slice + 1) / 32f);
            if (x1 <= x0) continue;
            float t0 = x0 / (float) width, t1 = x1 / (float) width;
            float y0 = 4 * depth * t0 * (1 - t0);
            float y1 = 4 * depth * t1 * (1 - t1);
            float slope = (y1 - y0) / (x1 - x0);
            int section = canvas.save();
            canvas.clipRect(x0, 0, x1, height);
            warp.setValues(new float[]{1, 0, 0, slope, 1, edgeY + y0 - slope * x0, 0, 0, 1});
            canvas.concat(warp);
            canvas.drawBitmap(source, null, frame, paint);
            canvas.restoreToCount(section);
        }
    }
}
