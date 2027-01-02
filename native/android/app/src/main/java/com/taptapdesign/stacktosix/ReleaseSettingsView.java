package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Dialog;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

@SuppressLint("ViewConstructor")
final class ReleaseSettingsView extends FrameLayout {
    static final String HAPTICS = "hapticsEnabled";
    static final String CLASSIC_DICE = "debugClassicDice";
    static final String FIRST_TIME = "debugFirstTime";
    static final String FIXED_SEED = "debugFixedTutorialSeed";
    private static final int BROWN = 0xffcf9373;
    private static final int ORANGE = 0xffe8744a;
    private final ReleaseNavigationHeader header;
    private final ScrollView scroll;
    private final LinearLayout column;
    private final List<View> cards = new ArrayList<>();
    private final List<PreferenceRow> preferenceRows = new ArrayList<>();
    private static final long[] ROW_PERIOD = {3600, 4200, 3900};
    private static final float[] ROW_PEAK = {.42f, .52f, .58f};
    private static final float[] ROW_X = {-1.35f, 1.65f, -.75f};
    private static final float[] ROW_Y = {.75f, 1.1f, 1};
    private static final float[] ROW_TILT = {.31f, -.36f, .24f};
    private ValueAnimator idle;
    private boolean idleRequested;
    private Dialog sheet;
    private Animator sheetMotion;
    private ReleaseStoryView story;
    private boolean privacyClosing;
    private int storyHeaderAccessibility;
    private int storyScrollAccessibility;
    private ImageView creatorHeart;
    private final SharedPreferences preferences;
    private final boolean developer;
    private final Bitmap rowPaper;
    private int bottomInset;

    ReleaseSettingsView(Context context, SharedPreferences preferences, boolean developer,
                        Runnable back, Runnable openDeveloper, Runnable replay, Runnable resetStage,
                        Runnable wood, Runnable endGame, Runnable wildDrag,
                        Runnable forest, Runnable area55, Runnable beach, AndroidDeveloperTools tools) {
        super(context);
        this.preferences = preferences;
        this.developer = developer && BuildConfig.DEBUG;
        rowPaper = BitmapFactory.decodeResource(getResources(), R.drawable.tutorial_paper);
        addView(new AppPaperSurface(context), new LayoutParams(-1, -1));

        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(!this.developer);
        scroll.setClipToPadding(false);
        addView(scroll, new LayoutParams(-1, -1, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setClipChildren(false);
        scroll.addView(column, new ScrollView.LayoutParams(-1, -2));

        if (this.developer) {
            addDeveloperPanel(replay, resetStage, wood, endGame, wildDrag, forest, area55, beach, tools);
        } else {
            addPreference(R.string.settings_sounds, R.drawable.settings_sounds, "gameSoundsEnabled", true);
            addPreference(R.string.settings_music, R.drawable.settings_music, "musicEnabled", true);
            addPreference(R.string.settings_vibration, R.drawable.settings_vibration, HAPTICS, true);
            column.addView(new View(context), new LinearLayout.LayoutParams(1, dp(45), 1));
            addFooter(true);
        }

        boolean openTools = BuildConfig.DEBUG && !this.developer;
        header = new ReleaseNavigationHeader(context,
                this.developer ? R.string.developer : R.string.settings,
                this.developer ? R.string.back_to_settings : R.string.back_to_home, back,
                openTools ? R.drawable.nav_settings : 0, R.string.open_developer,
                openTools ? openDeveloper : null);
        addView(header, new LayoutParams(-1, header.paintedHeight()));
        setOnApplyWindowInsetsListener((view, insets) -> {
            int bottom = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom : insets.getStableInsetBottom();
            if (bottomInset != bottom) {
                bottomInset = bottom;
                requestLayout();
            }
            return insets;
        });
    }

    private void addPreference(int label, int icon, String key, boolean defaultValue) {
        PreferenceRow row = new PreferenceRow(getContext());
        FrameLayout slot = new FrameLayout(getContext());
        slot.setClipChildren(false);
        slot.addView(row, new LayoutParams(-1, -1));
        row.slot = slot;
        preferenceRows.add(row);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), 0, dp(25), 0);
        if (rowPaper != null) {
            float crop = icon == R.drawable.settings_sounds ? .20f
                    : icon == R.drawable.settings_music ? .62f : .84f;
            float shadowUnit = developer ? 0 : getResources().getDisplayMetrics().density;
            row.setBackground(new WrinkledPaper(rowPaper, dp(22), dp(1), crop, false, shadowUnit));
        } else {
            row.setBackground(rounded(0xfffdf8f0, 22));
        }
        if (developer || rowPaper == null) {
            row.setElevation(dp(6));
            row.setOutlineAmbientShadowColor(0xffa7683d);
            row.setOutlineSpotShadowColor(0xffb37446);
        }
        if (!developer) {
            row.setRotation(icon == R.drawable.settings_sounds ? -1.35f
                    : icon == R.drawable.settings_music ? .95f : -.35f);
        }
        ImageView artwork = image(icon);
        row.artwork = artwork;
        row.addView(artwork, new LinearLayout.LayoutParams(dp(64), dp(64)));

        PreferenceCopy copy = new PreferenceCopy(getContext(), getResources().getString(label),
                font(true), font(false));
        LinearLayout.LayoutParams copyPosition = new LinearLayout.LayoutParams(0, -1, 1);
        copyPosition.setMarginStart(dp(11));
        row.addView(copy, copyPosition);

        ReleaseSettingsToggle toggle = new ReleaseSettingsToggle(getContext());
        toggle.setContentDescription(getResources().getString(label));
        toggle.setChecked(preferences.getBoolean(key, defaultValue));
        row.copy = copy;
        row.setPreference(toggle.isChecked(), false);
        toggle.setOnCheckedChangeListener((button, checked) -> {
            boolean enableVibration = HAPTICS.equals(key) && checked;
            if (!developer && !enableVibration) AndroidHaptics.contact(button);
            preferences.edit().putBoolean(key, checked).apply();
            row.setPreference(checked, !developer);
            if (!developer) AndroidGameAudio.cue(this, "cta");
            if (!developer && enableVibration) AndroidHaptics.contact(button);
        });
        row.addView(toggle, new LinearLayout.LayoutParams(dp(67), dp(52)));
        row.setOnClickListener(view -> toggle.performClick());
        row.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addCard(slot, developer ? 105 : 113, developer ? 16 : 21);
    }

    private void addFooter(boolean legal) {
        LinearLayout footer = new LinearLayout(getContext());
        footer.setGravity(Gravity.CENTER);
        footer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout creatorBlock = new LinearLayout(getContext());
        creatorBlock.setClipChildren(false);
        creatorBlock.setGravity(Gravity.CENTER);
        creatorBlock.setOrientation(LinearLayout.VERTICAL);
        footer.addView(creatorBlock, new LinearLayout.LayoutParams(-1, -2));
        if (legal) {
            creatorBlock.setContentDescription(getResources().getString(R.string.settings_story));
            creatorBlock.setOnClickListener(view -> openStory());
            creatorBlock.setFocusable(true);
        }
        android.graphics.Bitmap artwork = android.graphics.BitmapFactory.decodeResource(
                getResources(), R.drawable.settings_creator_art);
        if (artwork != null) {
            float x = artwork.getWidth() / 1572f;
            float y = artwork.getHeight() / 1001f;
            IconTapFeedback.Image heart = new IconTapFeedback.Image(getContext());
            heart.setImageBitmap(android.graphics.Bitmap.createBitmap(artwork,
                    Math.round(850 * x), Math.round(80 * y), Math.round(230 * x), Math.round(212 * y)));
            ReleaseMotion.filter(heart.getDrawable());
            heart.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams heartPosition = new LinearLayout.LayoutParams(dp(48), dp(44));
            heartPosition.bottomMargin = dp(7);
            creatorBlock.addView(heart, heartPosition);
            if (legal) {
                creatorHeart = heart;
                heart.contact.bind(creatorBlock, true, this::openStory);
            }
        }
        TextView creator = text(18, true, BROWN);
        creator.setText(R.string.settings_creator);
        creator.setGravity(Gravity.CENTER);
        creatorBlock.addView(creator);
        TextView credit = text(16, false, BROWN);
        credit.setText(R.string.settings_credit);
        credit.setGravity(Gravity.CENTER);
        creatorBlock.addView(credit);
        TextView version = text(14, false, ORANGE);
        version.setText(getResources().getString(R.string.settings_version, BuildConfig.VERSION_NAME));
        version.setGravity(Gravity.CENTER);
        if (legal) {
            LinearLayout links = row();
            links.setGravity(Gravity.CENTER);
            links.addView(version);
            TextView dot = text(14, false, BROWN);
            dot.setText("·");
            dot.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams divider = new LinearLayout.LayoutParams(-2, -2);
            divider.setMarginStart(dp(12));
            divider.setMarginEnd(dp(12));
            links.addView(dot, divider);
            Button privacy = new Button(getContext());
            privacy.setAllCaps(false);
            privacy.setTypeface(font(false));
            privacy.setTextSize(14);
            privacy.setTextColor(ORANGE);
            privacy.setText(R.string.settings_privacy);
            privacy.setMinWidth(0);
            privacy.setPadding(0, 0, 0, 0);
            privacy.setBackgroundColor(Color.TRANSPARENT);
            privacy.setOnClickListener(view -> openPrivacy());
            links.addView(privacy, new LinearLayout.LayoutParams(-2, dp(48)));
            LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(-1, dp(48));
            position.topMargin = dp(19);
            footer.addView(links, position);
        } else {
            footer.addView(version);
        }
        addCard(footer, -2, legal ? 0 : 32);
    }

    private void openStory() {
        if (story != null || sheet != null || !isAttachedToWindow()) return;
        stopIdle();
        storyHeaderAccessibility = header.getImportantForAccessibility();
        storyScrollAccessibility = scroll.getImportantForAccessibility();
        header.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        story = new ReleaseStoryView(getContext(), this::finishStory);
        addView(story, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        story.requestApplyInsets();
        story.enter();
    }

    void playBackContact() {
        header.playBackContact();
    }

    void playDeveloperContact() {
        header.playTrailingContact();
    }

    boolean hasPrivacyDialog() {
        return sheet != null && sheet.isShowing();
    }

    boolean dismissStory() {
        if (story == null) return false;
        story.requestClose();
        return true;
    }

    private void finishStory() {
        if (story == null) return;
        removeView(story);
        story = null;
        header.setImportantForAccessibility(storyHeaderAccessibility);
        scroll.setImportantForAccessibility(storyScrollAccessibility);
        if (idleRequested) startIdle();
    }

    private void openPrivacy() {
        showPrivacySheet(new int[] {
                R.string.settings_privacy_data, R.string.settings_privacy_local,
                R.string.settings_privacy_services, R.string.settings_privacy_deleting,
                R.string.settings_privacy_contact, R.string.settings_privacy_effective
        });
    }

    private void showPrivacySheet(int[] paragraphs) {
        if (story != null || sheet != null || !isAttachedToWindow()) return;
        stopIdle();
        Dialog modal = new Dialog(getContext());
        modal.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        modal.setCanceledOnTouchOutside(true);
        sheet = modal;
        privacyClosing = false;
        JourneyPaperMotion.Idle privacyIdle = new JourneyPaperMotion.Idle();
        class PrivacyPaperHost extends FrameLayout {
            ModalVerticalDrag pan;

            PrivacyPaperHost() {
                super(ReleaseSettingsView.this.getContext());
                setClipChildren(false);
                setClipToPadding(false);
            }

            @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
                return pan.dispatch(event, super::dispatchTouchEvent);
            }

            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                if (!focused) pan.cancel(false);
            }

            @Override protected void onDetachedFromWindow() {
                pan.cancel(true);
                super.onDetachedFromWindow();
            }
        }
        PrivacyPaperHost host = new PrivacyPaperHost();
        FrameLayout card = new FrameLayout(getContext()) {
            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                privacyIdle.setForeground(focused);
            }

            @Override protected void onDetachedFromWindow() {
                privacyIdle.stop();
                super.onDetachedFromWindow();
            }
        };
        card.setClickable(true);
        card.setSoundEffectsEnabled(false);
        card.setBackground(rowPaper == null ? rounded(0xfffdf8f0, 24)
                : new WrinkledPaper(rowPaper, dp(24), dp(1), .5f, true));
        ScrollView body = new ScrollView(getContext());
        body.setVerticalScrollBarEnabled(false);
        LayoutParams bodyPosition = new LayoutParams(-1, -1);
        bodyPosition.topMargin = dp(48);
        bodyPosition.bottomMargin = dp(18);
        card.addView(body, bodyPosition);
        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24), 0, dp(24), dp(14));
        body.addView(content, new ScrollView.LayoutParams(-1, -2));
        TextView heading = text(28, true, 0xffbe7c59);
        heading.setText(R.string.settings_privacy);
        heading.setGravity(Gravity.CENTER);
        content.addView(heading);
        for (int paragraph : paragraphs) {
            TextView copy = text(18, false, BROWN);
            copy.setText(paragraph);
            LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(-1, -2);
            position.topMargin = dp(12);
            content.addView(copy, position);
        }
        TextView link = text(16, true, ORANGE);
        link.setText(R.string.settings_privacy_read);
        link.setGravity(Gravity.CENTER);
        link.setFocusable(true);
        link.setOnClickListener(view -> openPolicyLink());
        content.addView(link, new LinearLayout.LayoutParams(-1, dp(48)));

        IconTapFeedback.Image close = new IconTapFeedback.Image(getContext());
        close.setImageResource(R.drawable.settings_dismiss);
        close.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ReleaseMotion.filter(close.getDrawable());
        close.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        close.setContentDescription(getResources().getString(R.string.settings_close_sheet));
        close.setPadding(dp(11), dp(11), dp(11), dp(11));
        close.setFocusable(true);
        Runnable closePrivacy = () -> {
            host.pan.cancel(true);
            privacyIdle.stop();
            if (privacyClosing) return;
            privacyClosing = true;
            AndroidHaptics.contact(host);
            AndroidGameAudio.modalClose(this);
            dismissPaperSheet(modal, card);
        };
        close.contact.bind(close, true, closePrivacy);
        LayoutParams closePosition = new LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.START);
        closePosition.leftMargin = dp(8);
        closePosition.topMargin = dp(2);
        card.addView(close, closePosition);
        host.addView(card, new LayoutParams(-1, -1));
        host.pan = new ModalVerticalDrag(host, card,
                () -> sheet == modal && !privacyClosing && sheetMotion == null && host.hasWindowFocus(),
                event -> ModalVerticalDrag.hits(close, event) || ModalVerticalDrag.hits(link, event)
                        || ModalVerticalDrag.hits(body, event)
                            && (body.canScrollVertically(-1) || body.canScrollVertically(1)),
                active -> privacyIdle.setForeground(!active && host.hasWindowFocus()), closePrivacy);
        modal.setContentView(host);
        modal.setOnDismissListener(dialog -> settleDismissal(modal));
        modal.setOnCancelListener(dialog -> {
            if (!privacyClosing) {
                AndroidHaptics.contact(host);
                AndroidGameAudio.modalClose(this);
            }
        });
        AndroidHaptics.contact(this);
        modal.show();
        AndroidGameAudio.cue(this, "cta");
        AndroidGameAudio.cue(this, "modalWhoosh");
        android.view.Window window = modal.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setDimAmount(.32f);
            window.setWindowAnimations(0);
            window.setLayout(Math.min(getWidth() - dp(44), dp(470)), Math.min(getHeight() - dp(104),
                    dp(510)));
        }
        if (ValueAnimator.areAnimatorsEnabled()) {
            Animator entry = ReleaseMotion.spring(card, true, .86f, dp(18), 430, 0, 1.5f);
            sheetMotion = entry;
            entry.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (sheetMotion == animation && sheet == modal) {
                        sheetMotion = null;
                        privacyIdle.start(card, JourneyPaperMotion.IDLE_MS,
                                getResources().getDisplayMetrics().density, false, false);
                    }
                }
            });
            entry.start();
        }
    }

    private void settleDismissal(Dialog modal) {
        if (sheet != modal) return;
        sheet = null;
        cancelSheetMotion();
        if (idleRequested && hasWindowFocus()) startIdle();
    }

    private void dismissPaperSheet(Dialog modal, View card) {
        if (sheet != modal) return;
        cancelSheetMotion();
        if (!ValueAnimator.areAnimatorsEnabled()) {
            modal.dismiss();
            return;
        }
        Animator exit = ReleaseMotion.spring(card, false, .86f, dp(18), 235, 0, 1.4f);
        sheetMotion = exit;
        exit.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (sheetMotion == animation && sheet == modal) modal.dismiss();
            }
        });
        exit.start();
    }

    private void cancelSheetMotion() {
        Animator previous = sheetMotion;
        sheetMotion = null;
        if (previous != null) previous.cancel();
    }

    private void openPolicyLink() {
        android.net.Uri policy = android.net.Uri.parse(
                "https://taptapdesign.com/stacktosix-privacy-policy/");
        try {
            getContext().startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, policy));
        } catch (android.content.ActivityNotFoundException noBrowser) {
            new android.app.AlertDialog.Builder(getContext())
                    .setTitle(R.string.settings_privacy)
                    .setMessage(policy.toString())
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }
    }

    private record Command(int title, int tint, Runnable action) {}

    private void addDeveloperPanel(Runnable replay, Runnable resetStage, Runnable wood, Runnable endGame, Runnable wildDrag,
                                   Runnable forest, Runnable area55, Runnable beach, AndroidDeveloperTools tools) {
        TextView heading = text(28, true, ORANGE);
        heading.setText(R.string.dev_heading);
        addCard(heading, -2, 22);
        int warm = 0xffe8a03a;
        int neutral = 0xffad8775;
        int dark = 0xff735c4c;
        Button classic = command(R.string.dev_classic_off, ORANGE, null);
        bindDevToggle(classic, CLASSIC_DICE, R.string.dev_classic_on, R.string.dev_classic_off);
        addCommandRow(new Command(R.string.dev_show, ORANGE, () -> tools.pickCardVisibility(true)),
                new Command(R.string.dev_hide, neutral, () -> tools.pickCardVisibility(false)), new Command(R.string.dev_legendary, 0xffd6a13d, null));
        addCommandRow(new Command(R.string.dev_reset, dark, resetStage),
                new Command(R.string.dev_new, 0xfff35f37, tools::previewNewCard), new Command(R.string.dev_clean, warm, null));
        addCommandRow(new Command(R.string.dev_clean_arcade, warm, null),
                new Command(R.string.dev_clean_beach, warm, null), new Command(R.string.dev_clean_area, warm, null));
        addCommandRow(new Command(R.string.dev_fail, ORANGE, null),
                new Command(R.string.dev_end_game, ORANGE, endGame), new Command(R.string.dev_last_merge, ORANGE, tools::pickLastMerge));
        addCommandRow(new Command(R.string.dev_intro, ORANGE, null),
                new Command(R.string.dev_magnet, 0xff52924d, null), new Command(R.string.dev_wood, ORANGE, wood));

        LinearLayout finalRow = row();
        addCommandToRow(finalRow, classic);
        addCommandToRow(finalRow, command(R.string.dev_wild_drag, ORANGE, wildDrag));
        addCommandToRow(finalRow, new View(getContext()));
        addCard(finalRow, 58, 9);
        Button firstTime = command(R.string.dev_first_off, neutral, null);
        bindDevToggle(firstTime, FIRST_TIME, R.string.dev_first_on, R.string.dev_first_off);
        addCard(firstTime, 58, 12);
        addFooter(false);

        TextView unavailable = text(14, false, BROWN);
        unavailable.setText(R.string.dev_pending);
        addCard(unavailable, -2, 16);
        addCard(command(R.string.dev_replay, ORANGE, replay), 48, 9);
        addCommandRow(new Command(R.string.forest_title, ORANGE, forest),
                new Command(R.string.area55_title, ORANGE, area55), new Command(R.string.beach_title, ORANGE, beach));
        addPreference(R.string.dev_fixed_seed, R.drawable.nav_arcade, FIXED_SEED, false);
    }

    private void bindDevToggle(Button button, String key, int on, int off) {
        button.setEnabled(true);
        button.setAlpha(1);
        button.setText(preferences.getBoolean(key, false) ? on : off);
        button.setOnClickListener(view -> {
            boolean enabled = !preferences.getBoolean(key, false);
            preferences.edit().putBoolean(key, enabled).apply();
            button.setText(enabled ? on : off);
        });
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private void addCommandRow(Command... commands) {
        LinearLayout row = row();
        for (Command item : commands) addCommandToRow(row, command(item.title(), item.tint(), item.action()));
        addCard(row, 58, 9);
    }

    private void addCommandToRow(LinearLayout row, View view) {
        LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, -1, 1);
        if (row.getChildCount() != 0) cell.setMarginStart(dp(8));
        row.addView(view, cell);
    }

    private Button command(int label, int tint, Runnable action) {
        Button button = new Button(getContext());
        button.setAllCaps(false);
        button.setTypeface(font(true));
        button.setTextColor(0xfffff4de);
        button.setTextSize(15);
        button.setText(label);
        button.setMaxLines(2);
        button.setMinWidth(0);
        button.setStateListAnimator(null);
        GradientDrawable depth = rounded(Color.rgb(Color.red(tint) * 4 / 5,
                Color.green(tint) * 4 / 5, Color.blue(tint) * 4 / 5), 18);
        GradientDrawable face = rounded(tint, 18);
        android.graphics.drawable.LayerDrawable sculpted =
                new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {depth, face});
        sculpted.setLayerInset(1, 0, 0, 0, dp(5));
        button.setBackground(sculpted);
        button.setPadding(dp(3), 0, dp(3), dp(5));
        button.setEnabled(action != null);
        if (action == null) button.setAlpha(.48f);
        else button.setOnClickListener(view -> action.run());
        return button;
    }

    private void addCard(View view, int height, int margin) {
        LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(-1, height < 0 ? height : dp(height));
        position.bottomMargin = dp(margin);
        column.addView(view, position);
        cards.add(view);
    }

    List<Animator> motion(boolean entering, long handoff) {
        List<Animator> tracks = new ArrayList<>(header.motion(entering, false, handoff));
        for (int i = 0; i < cards.size(); i++) {
            View card = cards.get(i);
            if (developer) {
                tracks.add(ReleaseMotion.spring(card, entering, .92f, dp(18),
                        entering ? 400 : 285, (entering ? 90 : 0) + i * 36L, 1.65f));
            } else if (entering) {
                long delay = i < preferenceRows.size() ? 50 + i * 160L : 450;
                tracks.add(ReleaseMotion.spring(card, true, 0, 0, 500, delay, 1.7f));
            } else {
                card.setPivotY(card.getHeight() * .54f);
                long delay = i < preferenceRows.size() ? (preferenceRows.size() - 1 - i) * 80L : 200;
                tracks.add(ReleaseMotion.islandExit(card, false, delay));
            }
        }
        return tracks;
    }

    void setIdle(boolean active) {
        idleRequested = active;
        if (active) startIdle();
        else stopIdle();
    }

    private void startIdle() {
        if (developer || idle != null || story != null || sheet != null || !isAttachedToWindow()
                || !hasWindowFocus() || !ValueAnimator.areAnimatorsEnabled()) return;
        idle = ReleaseMotion.idleClock(60000, clock -> {
            long time = clock.getCurrentPlayTime();
            for (int index = 0; index < preferenceRows.size(); index++) {
                FrameLayout slot = preferenceRows.get(index).slot;
                float phase = (time % ROW_PERIOD[index]) / (float) ROW_PERIOD[index];
                float amount = ReleaseMotion.idlePeak(phase, ROW_PEAK[index]);
                slot.setTranslationX(dp(ROW_X[index]) * amount);
                slot.setTranslationY(dp(ROW_Y[index]) * amount);
                slot.setRotation(ROW_TILT[index] * amount);
                slot.setScaleX(1 + .009f * amount);
                slot.setScaleY(1 + .009f * amount);
            }
            if (creatorHeart != null) {
                float phase = (time % 3000) / 3000f;
                creatorHeart.setRotation(-24 * ReleaseMotion.idlePeak(phase, .58f));
            }
        });
        idle.start();
    }

    private void stopIdle() {
        if (idle != null) idle.cancel();
        idle = null;
        for (PreferenceRow row : preferenceRows) {
            row.resetContact();
            FrameLayout slot = row.slot;
            slot.setTranslationX(0);
            slot.setTranslationY(0);
            slot.setRotation(0);
            slot.setScaleX(1);
            slot.setScaleY(1);
        }
        if (creatorHeart != null) creatorHeart.setRotation(0);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) {
            // Keep painted route transforms if the app backgrounds mid-transition.
            if (idle != null) stopIdle();
            else for (PreferenceRow row : preferenceRows) row.resetContact();
        } else if (idleRequested) {
            startIdle();
        }
    }

    @Override protected void onDetachedFromWindow() {
        idleRequested = false;
        if (idle != null) stopIdle();
        cancelSheetMotion();
        if (sheet != null) sheet.dismiss();
        super.onDetachedFromWindow();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        LayoutParams scrollPosition = (LayoutParams) scroll.getLayoutParams();
        scrollPosition.width = Math.min(width, dp(540));
        header.getLayoutParams().height = header.paintedHeight();
        scrollPosition.topMargin = developer ? header.paintedHeight() : header.paperEdgeHeight();
        int horizontal = developer ? dp(24) : Math.round(scrollPosition.width * .095f);
        column.setPadding(horizontal, dp(developer ? 28 : 73), horizontal, bottomInset + dp(16));
        super.onMeasure(widthSpec, heightSpec);
    }

    private ImageView image(int art) {
        ImageView image = new ImageView(getContext());
        image.setImageResource(art);
        ReleaseMotion.filter(image.getDrawable());
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    private TextView text(int size, boolean bold, int color) {
        TextView text = new TextView(getContext());
        text.setTextSize(size);
        text.setTypeface(font(bold));
        text.setTextColor(color);
        text.setIncludeFontPadding(false);
        return text;
    }

    private Typeface font(boolean bold) {
        return getResources().getFont(bold ? R.font.baloo_extra_bold : R.font.baloo_medium);
    }

    private GradientDrawable rounded(int fill, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private final class PreferenceRow extends LinearLayout {
        private FrameLayout slot;
        private ImageView artwork;
        private PreferenceCopy copy;
        private ValueAnimator contact;
        private boolean checked;

        PreferenceRow(Context context) {
            super(context);
            setClipChildren(false);
        }

        void setPreference(boolean value, boolean animate) {
            checked = value;
            copy.setOn(value);
            if (!animate || !ValueAnimator.areAnimatorsEnabled() || !isAttachedToWindow()) {
                resetContact();
                return;
            }

            float baseX = getScaleX() - 1;
            float baseY = getScaleY() - 1;
            float baseOffset = getTranslationY();
            float iconX = artwork.getScaleX() - 1;
            float iconY = artwork.getScaleY() - 1;
            float iconOffset = artwork.getTranslationY();
            float fromAlpha = artwork.getAlpha();
            float targetAlpha = value ? 1 : .5f;
            cancelContact();
            float density = getResources().getDisplayMetrics().density;
            contact = ReleaseMotion.contactClock(phase -> {
                float start = ReleaseMotion.contactStartBlend(phase);
                float y = ReleaseMotion.contactOffset(phase) * density;
                setScaleX(ReleaseMotion.contactScaleX(phase, .35f) + baseX * start);
                setScaleY(ReleaseMotion.contactScaleY(phase, .35f) + baseY * start);
                setTranslationY(y * .35f + baseOffset * start);
                artwork.setScaleX(ReleaseMotion.contactScaleX(phase, 1) + iconX * start);
                artwork.setScaleY(ReleaseMotion.contactScaleY(phase, 1) + iconY * start);
                artwork.setTranslationY(y + iconOffset * start);
                float fade = Math.max(0, Math.min(1, (phase * 400 - 80) / 140));
                float amount = (1 - (float) Math.cos(Math.PI * fade)) / 2;
                artwork.setAlpha(fromAlpha + (targetAlpha - fromAlpha) * amount);
                copy.contactPhase = phase;
                copy.invalidate();
            });
            contact.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (contact != animation) return;
                    contact = null;
                    resetContact();
                }
            });
            contact.start();
        }

        private void cancelContact() {
            ValueAnimator previous = contact;
            contact = null;
            if (previous != null) previous.cancel();
        }

        void resetContact() {
            cancelContact();
            setScaleX(1);
            setScaleY(1);
            setTranslationY(0);
            artwork.setScaleX(1);
            artwork.setScaleY(1);
            artwork.setTranslationY(0);
            artwork.setAlpha(checked ? 1 : .5f);
            copy.contactPhase = 1;
            copy.invalidate();
        }

        @Override protected void onDetachedFromWindow() {
            resetContact();
            super.onDetachedFromWindow();
        }
    }

    private static final class PreferenceCopy extends View {
        private final String label;
        private final Paint statusInk = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint labelInk = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Rect statusBounds = new Rect();
        private final Rect labelBounds = new Rect();
        private final float gap;
        private boolean on;
        private float contactPhase = 1;

        PreferenceCopy(Context context, String label, Typeface bold, Typeface medium) {
            super(context);
            this.label = label;
            statusInk.setTypeface(bold);
            labelInk.setTypeface(medium);
            statusInk.setTextSize(android.util.TypedValue.applyDimension(
                    android.util.TypedValue.COMPLEX_UNIT_SP, 32, getResources().getDisplayMetrics()));
            labelInk.setTextSize(android.util.TypedValue.applyDimension(
                    android.util.TypedValue.COMPLEX_UNIT_SP, 18, getResources().getDisplayMetrics()));
            labelInk.setColor(BROWN);
            gap = 9 * getResources().getDisplayMetrics().density;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setOn(boolean on) {
            this.on = on;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            String status = getResources().getString(on ? R.string.preference_on : R.string.preference_off);
            statusInk.setColor(on ? ORANGE : BROWN);
            statusInk.getTextBounds(status, 0, status.length(), statusBounds);
            labelInk.getTextBounds(label, 0, label.length(), labelBounds);
            float top = (getHeight() - statusBounds.height() - gap - labelBounds.height()) / 2f;
            int save = canvas.save();
            ReleaseMotion.applyContact(canvas, contactPhase, statusBounds.exactCenterX(),
                    top + statusBounds.height() / 2f, getResources().getDisplayMetrics().density);
            canvas.drawText(status, 0, top - statusBounds.top, statusInk);
            canvas.restoreToCount(save);
            canvas.drawText(label, 0, top + statusBounds.height() + gap - labelBounds.top, labelInk);
        }
    }

    static final class WrinkledPaper extends Drawable {
        private final Bitmap bitmap;
        private final BitmapShader texture;
        private final float radius;
        private final float nick;
        private final float crop;
        private final boolean opaqueBase;
        private final Path edge = new Path();
        private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint exteriorShadow;
        private final Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        static WrinkledPaper arcadeFooter(Bitmap bitmap, float radius) {
            WrinkledPaper paper = new WrinkledPaper(bitmap, radius, 0, .5f, false);
            paper.base.setAlpha(0);
            paper.grain.setAlpha(Math.round(255 * .63f));
            return paper;
        }

        WrinkledPaper(Bitmap bitmap, float radius, float nick, float crop, boolean opaqueBase) {
            this(bitmap, radius, nick, crop, opaqueBase, 0);
        }

        WrinkledPaper(Bitmap bitmap, float radius, float nick, float crop, boolean opaqueBase, float shadowUnit) {
            this.bitmap = bitmap;
            this.radius = radius;
            this.nick = nick;
            this.crop = crop;
            this.opaqueBase = opaqueBase;
            texture = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            base.setColor(opaqueBase ? 0xfff8eee1 : 0x38f8eee1);
            if (shadowUnit > 0) {
                exteriorShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
                exteriorShadow.setShadowLayer(6 * shadowUnit, 0, 4 * shadowUnit, 0x2ead6633);
            } else {
                exteriorShadow = null;
            }
            grain.setAlpha(204);
            grain.setShader(texture);
        }

        @Override protected void onBoundsChange(Rect bounds) {
            float scale = Math.max(bounds.width() / (float) bitmap.getWidth(),
                    bounds.height() / (float) bitmap.getHeight());
            Matrix projection = new Matrix();
            projection.setScale(scale, scale);
            projection.postTranslate(bounds.left, bounds.top - (scale * bitmap.getHeight() - bounds.height()) * crop);
            texture.setLocalMatrix(projection);
            edge.reset();
            edge.addRoundRect(new RectF(bounds), radius, radius, Path.Direction.CW);
            Path nicks = new Path();
            for (int i = 1; i <= 7; i++) {
                float x = bounds.left + bounds.width() * (i + crop * .4f) / 8.5f;
                nicks.addCircle(x, bounds.top - .2f * nick, nick, Path.Direction.CW);
                nicks.addCircle(x + 2 * nick, bounds.bottom + .25f * nick, nick * .8f, Path.Direction.CW);
            }
            edge.op(nicks, Path.Op.DIFFERENCE);
        }

        @Override public void draw(Canvas canvas) {
            if (exteriorShadow == null) {
                canvas.drawPath(edge, base);
            } else {
                // A translucent sheet must not reveal a second silhouette from the cast shadow.
                int saved = canvas.save();
                canvas.clipOutPath(edge);
                canvas.drawPath(edge, exteriorShadow);
                canvas.restoreToCount(saved);
            }
            canvas.drawPath(edge, grain);
        }

        @Override public void getOutline(Outline outline) {
            outline.setRoundRect(getBounds(), radius);
        }

        @Override public void setAlpha(int alpha) {
            base.setAlpha(opaqueBase ? alpha : Math.round(alpha * .22f));
            grain.setAlpha(Math.round(alpha * .80f));
            if (exteriorShadow != null) exteriorShadow.setAlpha(alpha);
            invalidateSelf();
        }

        @Override public void setColorFilter(ColorFilter filter) {
            base.setColorFilter(filter);
            grain.setColorFilter(filter);
            invalidateSelf();
        }

        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
