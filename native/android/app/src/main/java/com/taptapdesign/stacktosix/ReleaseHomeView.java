package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Color;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.VelocityTracker;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

@SuppressLint("ViewConstructor")
final class ReleaseHomeView extends FrameLayout {
    private static final int[] TITLES = {R.string.journey, R.string.arcade, R.string.settings};
    private static final int[] HEROES = {R.drawable.hero_journey, R.drawable.hero_arcade, R.drawable.hero_settings};
    private final FrameLayout[] pages = new FrameLayout[3];
    private final ImageView[] heroArtwork = new ImageView[3];
    private final HomeAmbient ambient;
    private final FooterIcon[] navigation = new FooterIcon[3];
    private final List<ArtworkSlot> artwork = new ArrayList<>();
    private final TextView[] buttons = new TextView[3];
    private final ReleaseCtaFace[] buttonFaces = new ReleaseCtaFace[3];
    private long shimmerEpoch = -1;
    private final FrameLayout[] buttonSlots = new FrameLayout[3];
    private final FrameLayout[] buttonTracks = new FrameLayout[3];
    private final FrameLayout[] buttonPressShells = new FrameLayout[3];
    private Animator pressMotion;
    private Animator cartoonContact;
    private final ImageView wordmark;
    private final ArchedFooter footer;
    private Animator pageMotion;
    private final List<ImageView> clouds = new ArrayList<>();
    private final List<Float> cloudOpacity = new ArrayList<>();
    private final List<ImageView> logoShards = new ArrayList<>();
    private static final long[] HERO_PERIODS = {4000, 3000, 3500};
    private static final float[] HERO_LIFT = {-6, -8, -7};
    private static final float[] HERO_TILT = {-1, 1, 2};
    private static final float[] HERO_GROW = {.05f, .02f, .03f};
    private static final float[] CLOUD_TIMES = {0, .30f, .72f, 1};
    private static final float[] CLOUD_X = {0, 1, -.3125f, 0};
    private static final float[] CLOUD_Y = {0, 1, -.7222f, 0};
    private static final float[] CLOUD_SCALE_X = {0, 1, -.30f, 0};
    private static final float[] CLOUD_SCALE_Y = {0, .75f, .20f, 0};
    private final List<Animator> idle = new ArrayList<>();
    private final List<Animator> sliderIdle = new ArrayList<>();
    private boolean pageInitialized;
    private final int swipeThreshold;
    private float downX;
    private float downY;
    private float dragOrigin;
    private float dragStartX;
    private float slidePosition;
    private boolean dragging;
    private VelocityTracker velocity;
    private int selected;
    private int cutoutTop;
    private int cutoutBottom;
    private int cutoutSide;

    // The existing phone composition spans from the 5% safe area to the footer at 87%.
    private static final float DESIGN_TOP = .05f;
    private static final float DESIGN_SPAN = .82f;

    ReleaseHomeView(Context context, Runnable openJourney, Runnable openArcade, Runnable openSettings) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);
        setId(R.id.release_home);
        setBackgroundColor(Color.rgb(243, 238, 232));
        setOnApplyWindowInsetsListener((view, insets) -> {
            updateCutout(insets);
            return insets;
        });
        swipeThreshold = ViewConfiguration.get(context).getScaledTouchSlop();

        addView(AppPaperSurface.textureOnly(context, .60f), new LayoutParams(-1, -1));
        ambient = new HomeAmbient(context);
        addAmbientPlane(HomeAmbient.REAR);
        addCloud(R.drawable.cloud_small, 0.015f, 0.16f, 0.47f, 0.17f, 0.76f);
        addAmbientPlane(HomeAmbient.MIDDLE);
        addCloud(R.drawable.cloud_middle, 0.18f, 0.41f, 0.82f, 0.31f, 0.74f);
        addCloud(R.drawable.cloud_left, 0.91f, 0.43f, 0.63f, 0.26f, 0.74f);
        addCloud(R.drawable.cloud_left, 0.11f, 0.58f, 0.68f, 0.29f, 0.70f);
        addCloud(R.drawable.cloud_middle, 0.79f, 0.61f, 0.78f, 0.28f, 0.72f);
        addCloud(R.drawable.cloud_small, 0.59f, 0.79f, 0.44f, 0.17f, 0.75f);
        addCloud(R.drawable.cloud_small, 0.94f, 0.79f, 0.35f, 0.14f, 0.68f);
        addAmbientPlane(HomeAmbient.STAGE);

        shard(R.drawable.logo_shard_top_left);
        shard(R.drawable.logo_shard_top_right);
        shard(R.drawable.logo_shard_bottom);
        shard(R.drawable.logo_shard_bottom).setScaleX(-1);
        wordmark = addImage(R.drawable.stack_to_six_wordmark);
        wordmark.setContentDescription(getResources().getString(R.string.app_name));
        place(wordmark, 0.50f, 0.181f, 0.49f, 0.152f);

        for (int page = 0; page < pages.length; page++) {
            FrameLayout hero = new FrameLayout(context);
            hero.setClipChildren(false);
            hero.setClipToPadding(false);
            pages[page] = hero;
            ImageView image = new ImageView(context);
            image.setImageResource(HEROES[page]);
            ReleaseMotion.filter(image.getDrawable());
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            heroArtwork[page] = image;
            addView(hero, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            hero.addView(image, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            float size = page == 1 ? 0.88f : 0.94f;
            place(pages[page], 0.50f, 0.477f, size, 0.43f);
        }
        for (int page = 0; page < pages.length; page++) {
            pages[page].setSoundEffectsEnabled(false);
            addButton(page, openJourney, openArcade, openSettings);
        }
        pages[0].setContentDescription(getResources().getString(R.string.journey));
        pages[2].setContentDescription(getResources().getString(R.string.open_settings));
        Runnable[] destinations = {openJourney, openArcade, openSettings};
        String[] voices = {"home-journey", "home-arcade", "home-settings"};
        for (int page = 0; page < pages.length; page++) {
            int destination = page;
            pages[page].setOnClickListener(view -> {
                if (destination != selected || dragging) return;
                playCartoonContact(heroArtwork[destination]);
                AndroidHaptics.contact(this);
                AndroidGameAudio.cue(this, "cta");
                AndroidGameAudio.navigationVoice(this, voices[destination]);
                destinations[destination].run();
            });
        }

        footer = new ArchedFooter(context);
        addView(footer);
        int[] icons = {R.drawable.nav_journey, R.drawable.nav_arcade, R.drawable.nav_settings};
        for (int page = 0; page < navigation.length; page++) {
            int destination = page;
            FooterIcon icon = new FooterIcon(context, icons[page], page);
            addView(icon);
            icon.setContentDescription(getResources().getString(TITLES[page]));
            icon.contact.bind(icon, true, () -> {
                AndroidHaptics.contact(this);
                AndroidGameAudio.cue(this, "tab");
                if (selected != destination) {
                    AndroidGameAudio.cue(this, "swipe");
                    selectPage(destination);
                }
            });
            icon.setSoundEffectsEnabled(false);
            icon.setFocusable(true);
            navigation[page] = icon;
        }
        addAmbientPlane(HomeAmbient.FRONT);
        selectPage(0);
    }

    private void addAmbientPlane(int depth) {
        addView(ambient.plane(depth), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void addButton(int page, Runnable openJourney, Runnable openArcade, Runnable openSettings) {
        FrameLayout track = new FrameLayout(getContext());
        FrameLayout slot = new FrameLayout(getContext());
        buttonTracks[page] = track;
        buttonSlots[page] = slot;
        track.setClipChildren(false);
        slot.setClipChildren(false);
        track.setClipToPadding(false);
        slot.setClipToPadding(false);
        addView(track);
        track.addView(slot, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        FrameLayout pressShell = new FrameLayout(getContext());
        pressShell.setClipChildren(false);
        pressShell.setClipToPadding(false);
        buttonPressShells[page] = pressShell;
        slot.addView(pressShell, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        FrameLayout contactShell = new FrameLayout(getContext());
        contactShell.setClipChildren(false);
        contactShell.setClipToPadding(false);
        pressShell.addView(contactShell, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        TextView button = new TextView(getContext()) {
            private boolean contactPressed;

            @Override protected void drawableStateChanged() {
                super.drawableStateChanged();
                boolean pressed = isPressed();
                if (contactPressed == pressed) return;
                contactPressed = pressed;
                if (page != selected || !isAttachedToWindow()) return;
                if (pressed && !dragging) playCartoonContact(contactShell);
                animateContact(pressed);
            }
        };
        buttons[page] = button;
        button.setGravity(Gravity.CENTER);
        button.setTypeface(getResources().getFont(R.font.baloo_extra_bold));
        button.setTextColor(0xfffff6e1);
        button.setTextSize(28);
        button.getPaint().setSubpixelText(true);
        button.getPaint().setLinearText(true);
        button.setText(TITLES[page]);
        float density = getResources().getDisplayMetrics().density;
        buttonFaces[page] = new ReleaseCtaFace(density, true);
        button.setBackground(buttonFaces[page]);
        button.setIncludeFontPadding(false);
        button.setPadding(0, 0, 0, Math.round(6 * density));
        contactShell.addView(button, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        button.setSoundEffectsEnabled(false);
        button.setOnClickListener(view -> {
            if (page != selected || dragging) return;
            AndroidHaptics.contact(this);
            AndroidGameAudio.cue(this, "cta");
            if (pressMotion == null) {
                playCartoonContact(contactShell);
                animateContact(false);
            }
            if (page == 0) openJourney.run();
            else if (page == 1) openArcade.run();
            else if (page == 2) openSettings.run();
        });
    }

    private ImageView addImage(int resource) {
        return addImage(resource, ImageView.ScaleType.FIT_CENTER);
    }

    private ImageView addImage(int resource, ImageView.ScaleType scaleType) {
        ImageView result = new ImageView(getContext());
        result.setImageResource(resource);
        ReleaseMotion.filter(result.getDrawable());
        result.setScaleType(scaleType);
        addView(result, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        return result;
    }

    private void addCloud(int resource, float x, float y, float width, float height, float alpha) {
        ImageView cloud = addImage(resource);
        cloud.setAlpha(alpha);
        clouds.add(cloud);
        cloudOpacity.add(alpha);
        place(cloud, x, y, width, height);
    }

    private ImageView shard(int id) {
        ImageView image = addImage(id);
        logoShards.add(image);
        return image;
    }

    private static void resetIdlePose(View view, float y, float mirror) {
        view.setTranslationX(0);
        view.setTranslationY(y);
        view.setRotation(0);
        view.setScaleX(mirror);
        view.setScaleY(1);
    }

    void setIdle(boolean active) {
        if (active && pageMotion != null && pageMotion.isPaused()) pageMotion.resume();
        if (active && pressMotion != null && pressMotion.isPaused()) pressMotion.resume();
        if (active && android.animation.ValueAnimator.areAnimatorsEnabled() && !idle.isEmpty()) {
            for (Animator animation : idle) if (animation.isPaused()) animation.resume();
            for (Animator animation : sliderIdle) if (animation.isPaused()) animation.resume();
            return;
        }
        for (Animator animation : idle) animation.cancel();
        idle.clear();
        float density = getResources().getDisplayMetrics().density;
        stopSliderIdle();
        if (active) {
            settleClouds();
            resetLogoPose();
        }
        if (!active || !ValueAnimator.areAnimatorsEnabled()) return;

        ambient.startIdle();
        for (int index = 0; index < clouds.size(); index++) {
            ImageView cloud = clouds.get(index);
            boolean ownsAmbientClock = index == 0;
            float direction = index % 2 == 0 ? 1 : -1;
            float driftX = (.022f + .002f * index) * 1.55f * .9f * 1.6f * direction;
            float driftY = (24 + index * 2) * density * .9f * -direction;
            float puff = .06f + index * .005f;
            idle.add(ReleaseMotion.idleClock(5100 + index * 290L, clock -> {
                float phase = (float) clock.getAnimatedValue();
                cloud.setTranslationX(cloudPanorama()
                        + getWidth() * driftX * ReleaseMotion.idleSample(phase, CLOUD_TIMES, CLOUD_X));
                cloud.setTranslationY(driftY * ReleaseMotion.idleSample(phase, CLOUD_TIMES, CLOUD_Y));
                cloud.setScaleX(1 + puff * ReleaseMotion.idleSample(phase, CLOUD_TIMES, CLOUD_SCALE_X));
                cloud.setScaleY(1 + puff * ReleaseMotion.idleSample(phase, CLOUD_TIMES, CLOUD_SCALE_Y));
                if (ownsAmbientClock) ambient.idle(clock.getCurrentPlayTime());
            }));
        }
        idle.add(ReleaseMotion.idlePose(wordmark, 5920, .57f, 2.4f * density, -3.2f * density,
                .85f, .025f, 0, 0, 1));
        for (int i = 0; i < logoShards.size(); i++) {
            float sign = i % 2 == 0 ? 1 : -1;
            idle.add(ReleaseMotion.idlePose(logoShards.get(i), 4100 + i * 570L, .44f + i * .04f,
                    sign * 4 * density, -3 * density, sign * 2, .03f, 0, 0, i == 3 ? -1 : 1));
        }
        for (Animator animation : idle) animation.start();
        startSliderIdle();
    }

    private void stopSliderIdle() {
        for (Animator animation : sliderIdle) animation.cancel();
        sliderIdle.clear();
        resetCtaShimmer();
        resetIdlePose(buttonSlots[selected], 0, 1);
        for (View page : pages) {
            float slideX = page.getTranslationX();
            resetIdlePose(page, 0, 1);
            page.setTranslationX(slideX);
        }
        for (View icon : navigation) resetIdlePose(icon, 0, 1);
    }

    private void startSliderIdle() {
        if (!ValueAnimator.areAnimatorsEnabled() || pageMotion != null || dragging) return;
        float density = getResources().getDisplayMetrics().density;
        int page = selected;
        sliderIdle.add(ReleaseMotion.idlePose(pages[page], HERO_PERIODS[page], .5f, 0,
                HERO_LIFT[page] * density, HERO_TILT[page], HERO_GROW[page], 0, 0, 1));
        ValueAnimator ctaIdle = ReleaseMotion.ctaIdle(buttonSlots[page], Math.round(HERO_PERIODS[page] * 1.21),
                .44f + page * .05f, (page == 1 ? -4 : 4) * density, (5 + page) * density,
                page == 1 ? -1.05f : .95f, HERO_GROW[page], density);
        ctaIdle.addUpdateListener(clock -> {
            long now = clock.getCurrentPlayTime();
            if (shimmerEpoch < 0) shimmerEpoch = now;
            buttonFaces[page].sampleShimmer(ValueAnimator.areAnimatorsEnabled() ? Math.max(0, now - shimmerEpoch) : 0);
        });
        sliderIdle.add(ctaIdle);
        for (int i = 0; i < navigation.length; i++) {
            View icon = navigation[i];
            if (i == 1 && page == 1) {
                float[] times = {0, 1f/6, 2f/6, .5f, 4f/6, 5f/6, 1};
                float[] angles = new float[7];
                float side = Math.random() < .5 ? 1 : -1;
                for (int step = 1; step <= 5; step++) {
                    angles[step] = side * (1.5f + (float) Math.random() * 1.5f);
                    side = -side;
                }
                sliderIdle.add(ReleaseMotion.idleClock(15000, clock -> icon.setRotation(
                        ReleaseMotion.idleSample((float) clock.getAnimatedValue(), times, angles))));
            } else {
                sliderIdle.add(ReleaseMotion.idlePose(icon, 4250 + i * 800L, .42f + i * .07f, 0,
                        -(4.5f + i) * density, i == 1 ? -1.5f : 1.5f, .025f, 0, 0, 1));
            }
        }
        for (Animator animation : sliderIdle) animation.start();
    }

    private void resetCtaShimmer() {
        shimmerEpoch = -1;
        buttonFaces[selected].sampleShimmer(0);
    }

    void pauseIdle() {
        cancelCartoonContact();
        resetCtaShimmer();
        for (Animator animation : idle) if (animation.isStarted()) animation.pause();
        for (Animator animation : sliderIdle) if (animation.isStarted()) animation.pause();
        if (pageMotion != null) pageMotion.pause();
        if (pressMotion != null) pressMotion.pause();
    }

    private void place(View view, float x, float y, float width, float height) {
        artwork.add(new ArtworkSlot(view, x, y, width, height));
    }

    int selectedPage() {
        return selected;
    }

    void selectPage(int page) {
        int next = Math.max(0, Math.min(page, pages.length - 1));
        boolean wasIdle = !idle.isEmpty();
        if (!sliderIdle.isEmpty()) stopSliderIdle();
        cancelSlideMotion();
        boolean changedPage = next != selected;
        if (changedPage) {
            cancelCartoonContact();
            if (pressMotion != null) pressMotion.cancel();
            resetIdlePose(buttonPressShells[selected], 0, 1);
        }
        boolean animate = pageInitialized && isShown() && ValueAnimator.areAnimatorsEnabled();
        selected = next;
        ambient.select(next);
        pageInitialized = true;
        float[] navStart = new float[navigation.length * 2];
        for (int index = 0; index < pages.length; index++) {
            navigation[index].setSelected(selected == index);
            navStart[2 * index] = navigation[index].selection;
            navStart[2 * index + 1] = navigation[index].lift;
        }
        if (!animate || (!changedPage && Math.abs(slidePosition - next) < .001f)) {
            finishSlide();
            if (wasIdle) startSliderIdle();
            return;
        }
        float start = slidePosition;
        ValueAnimator snap = ValueAnimator.ofFloat(0, changedPage ? 910 : 650);
        snap.setDuration(changedPage ? 910 : 650);
        snap.setInterpolator(new android.view.animation.LinearInterpolator());
        snap.addUpdateListener(clock -> {
            float elapsed = (float) clock.getAnimatedValue();
            float remaining = 1 - Math.min(1, elapsed / 650);
            paintSlide(next + (start - next) * remaining * remaining * remaining);
            paintNavigation(navStart, elapsed);
            if (changedPage) {
                float hero = ReleaseMotion.selectionScale(elapsed);
                pages[next].setScaleX(hero);
                pages[next].setScaleY(hero);
                float button = 1 + (ReleaseMotion.selectionScale(elapsed - 100) - 1) * .5f;
                buttonSlots[next].setScaleX(button);
                buttonSlots[next].setScaleY(button);
            }
        });
        snap.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (pageMotion != animation) return;
                pageMotion = null;
                finishSlide();
                if (wasIdle && !idle.isEmpty() && sliderIdle.isEmpty()) startSliderIdle();
            }
        });
        pageMotion = snap;
        snap.start();
    }

    private void cancelSlideMotion() {
        Animator previous = pageMotion;
        pageMotion = null;
        if (previous != null) {
            previous.cancel();
            pages[selected].setScaleX(1);
            pages[selected].setScaleY(1);
            buttonSlots[selected].setScaleX(1);
            buttonSlots[selected].setScaleY(1);
        }
    }

    private void finishSlide() {
        paintSlide(selected);
        paintNavigation(null, 380);
        for (int index = 0; index < pages.length; index++) {
            int visibility = index == selected ? View.VISIBLE : View.INVISIBLE;
            pages[index].setVisibility(visibility);
            buttonTracks[index].setVisibility(visibility);
        }
    }

    private void paintNavigation(float[] from, float elapsed) {
        float tail = 1 - Math.min(1, elapsed / 380);
        for (int index = 0; index < navigation.length; index++) {
            float target = index == selected ? 1 : 0;
            float positionEase = 1 - tail * tail * tail * tail;
            float sizeEase = index == selected ? positionEase : 1 - tail * tail * tail;
            float start = from == null ? target : from[2 * index];
            float startLift = from == null ? target : from[2 * index + 1];
            navigation[index].paintSelection(start + (target - start) * sizeEase,
                    startLift + (target - startLift) * positionEase);
        }
    }

    private void paintSlide(float position) {
        slidePosition = position;
        ambient.placeSlide(position);
        for (int index = 0; index < pages.length; index++) {
            int visibility = Math.abs(index - position) < 1.15f ? View.VISIBLE : View.INVISIBLE;
            float offset = (index - position) * getWidth();
            pages[index].setVisibility(visibility);
            pages[index].setTranslationX(offset);
            buttonTracks[index].setVisibility(visibility);
            buttonTracks[index].setTranslationX(offset);
        }
    }

    private void playCartoonContact(View artwork) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        float startX = artwork.getScaleX() - 1;
        float startY = artwork.getScaleY() - 1;
        float startOffset = artwork.getTranslationY();
        cancelCartoonContact();
        float density = getResources().getDisplayMetrics().density;
        ValueAnimator motion = ReleaseMotion.contactClock(phase -> {
            float blend = ReleaseMotion.contactStartBlend(phase);
            artwork.setScaleX(ReleaseMotion.contactScaleX(phase, 1) + startX * blend);
            artwork.setScaleY(ReleaseMotion.contactScaleY(phase, 1) + startY * blend);
            artwork.setTranslationY(ReleaseMotion.contactOffset(phase) * density + startOffset * blend);
        });
        motion.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                resetIdlePose(artwork, 0, 1);
                if (cartoonContact == animation) cartoonContact = null;
            }
        });
        cartoonContact = motion;
        motion.start();
    }

    private void cancelCartoonContact() {
        if (cartoonContact != null) cartoonContact.cancel();
    }

    private void animateContact(boolean pressed) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        if (pressMotion != null) pressMotion.cancel();
        View cta = buttonPressShells[selected];
        float density = getResources().getDisplayMetrics().density;
        float start = cta.getScaleX();
        float startY = cta.getTranslationY();
        ValueAnimator contact = ValueAnimator.ofFloat(0, 1);
        contact.setDuration(pressed ? 120 : 260);
        contact.setInterpolator(pressed ? t -> 1 - (1 - t) * (1 - t)
                : new android.view.animation.OvershootInterpolator(2.1f));
        contact.addUpdateListener(clock -> {
            float t = (float) clock.getAnimatedValue();
            float scale = start + ((pressed ? .84f : 1) - start) * t;
            cta.setScaleX(scale);
            cta.setScaleY(scale);
            cta.setTranslationY(startY + ((pressed ? 4 * density : 0) - startY) * t);
        });
        contact.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (pressMotion == animation) pressMotion = null;
            }
        });
        pressMotion = contact;
        contact.start();
    }

    private void addRevealHaptics(ValueAnimator clock) {
        long[] beats = {200, 355, 485};
        clock.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            private int nextBeat;

            @Override public void onAnimationUpdate(ValueAnimator frame) {
                long time = frame.getCurrentPlayTime() + frame.getStartDelay();
                if (nextBeat == beats.length || time < beats[nextBeat]) return;
                // Keep the remaining reveal contacts on this route's clock. A
                // frame gap should not replay several obsolete beats at once.
                while (nextBeat + 1 < beats.length && time >= beats[nextBeat + 1]) nextBeat++;
                long beat = beats[nextBeat++];
                if (time - beat < 100) AndroidHaptics.emit(ReleaseHomeView.this, AndroidHaptics.Style.LIGHT);
            }
        });
    }

    private float cloudPanorama() {
        float page = Math.max(0, Math.min(2, slidePosition));
        float density = getResources().getDisplayMetrics().density;
        return (page - 1) * Math.min(32 * density, getWidth() * .08f) * 4.9152f;
    }

    private void settleClouds() {
        float panorama = cloudPanorama();
        for (int index = 0; index < clouds.size(); index++) {
            ImageView cloud = clouds.get(index);
            resetIdlePose(cloud, 0, 1);
            cloud.setTranslationX(panorama);
            cloud.setAlpha(cloudOpacity.get(index));
        }
    }

    private void resetLogoPose() {
        resetIdlePose(wordmark, 0, 1);
        for (int i = 0; i < logoShards.size(); i++) resetIdlePose(logoShards.get(i), 0, i == 3 ? -1 : 1);
    }

    void settlePresentation() {
        settleClouds();
        resetLogoPose();
        for (View view : new View[] {buttonSlots[selected], footer, pages[selected]}) {
            view.setScaleX(1);
            view.setScaleY(1);
            view.setAlpha(1);
            view.setTranslationX(0);
            view.setTranslationY(0);
        }
        for (View icon : navigation) {
            icon.setAlpha(1);
        }
    }

    List<Animator> motion(boolean entering, boolean reduced) {
        if (entering) cancelCartoonContact();
        else if (pressMotion != null && pressMotion.isPaused()) pressMotion.resume();
        List<Animator> motions = new ArrayList<>();
        if (reduced) {
            motions.add(ReleaseMotion.fade(this, entering, entering ? 200 : 160, 0));
            return motions;
        }
        cancelSlideMotion();
        dragging = false;
        finishSlide();
        if (entering) settleClouds();
        Animator heroMotion = entering
                ? ReleaseMotion.spring(pages[selected], true, 0, 0, 650, 45, 1.7f)
                : ReleaseMotion.islandExit(pages[selected], true, 0);
        if (entering && heroMotion instanceof ValueAnimator heroClock) {
            addRevealHaptics(heroClock);
        }
        motions.add(heroMotion);
        motions.add(ambient.route(entering));
        motions.add(ReleaseMotion.homeLogoPiece(wordmark, entering, 1));
        for (int index = 0; index < logoShards.size(); index++) {
            motions.add(ReleaseMotion.homeLogoPiece(logoShards.get(index), entering, index == 3 ? -1 : 1));
        }
        motions.add(ReleaseMotion.spring(buttonSlots[selected], entering, 0, 18 * getResources().getDisplayMetrics().density,
                entering ? 340 : 310, entering ? 95 : 180, 1.8f));
        motions.add(ReleaseMotion.fade(footer, entering, entering ? 430 : 460, entering ? 0 : 250));
        for (int index = 0; index < clouds.size(); index++) {
            motions.add(ReleaseMotion.homeCloudCascade(clouds.get(index), entering,
                    index, cloudOpacity.get(index)));
        }
        for (int index = 0; index < navigation.length; index++) {
            motions.add(ReleaseMotion.spring(navigation[index], entering, .65f,
                    30 * getResources().getDisplayMetrics().density, 431,
                    (entering ? 77 : 0) + index * 100L, 1.7f));
        }
        return motions;
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (oldWidth == 0 && width > 0) {
            float panorama = cloudPanorama();
            for (View cloud : clouds) cloud.setTranslationX(panorama);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelSlideMotion();
        dragging = false;
        finishSlide();
        if (pressMotion != null) pressMotion.cancel();
        cancelCartoonContact();
        if (velocity != null) velocity.recycle();
        velocity = null;
        setIdle(false);
        ambient.retire();
        super.onDetachedFromWindow();
    }

    private void updateCutout(WindowInsets insets) {
        var cutout = insets.getDisplayCutout();
        int top = cutout == null ? 0 : cutout.getSafeInsetTop();
        int bottom = cutout == null ? 0 : cutout.getSafeInsetBottom();
        int side = cutout == null ? 0 : Math.max(cutout.getSafeInsetLeft(), cutout.getSafeInsetRight());
        if (top != cutoutTop || bottom != cutoutBottom || side != cutoutSide) {
            cutoutTop = top;
            cutoutBottom = bottom;
            cutoutSide = side;
            requestLayout();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        float density = getResources().getDisplayMetrics().density;
        float widthDp = Math.max(1, width - 2 * cutoutSide) / density;
        float heightDp = height / density;
        boolean tablet = widthDp >= 600 && heightDp >= 850 && height > width;
        float tabletScale = tablet ? Math.max(1, widthDp / 820) : 1;
        float footerScale = Math.min(1, Math.max(.60f, heightDp / 620));
        float shadowHeight = Math.max(49, (widthDp * 1.2f - 96) * 49 / 390);
        int trayHeight = Math.round((99.5f + shadowHeight / 2) * density * footerScale);
        int footerTop = height - cutoutBottom - trayHeight;

        float safeTop = Math.max(cutoutTop, height * DESIGN_TOP);
        float availableHeight = Math.max(0, footerTop - safeTop);
        float contentWidth = Math.min(widthDp * density, height * .70f);
        float stageHeight = Math.min(availableHeight, contentWidth * 1.95f);
        float stageTop = safeTop + (availableHeight - stageHeight) * .18f;
        float designHeight = stageHeight / DESIGN_SPAN;
        float logoLift = Math.min(24 * density, designHeight * .025f);
        float ctaCenterY = stageTop + (.755f - DESIGN_TOP) * designHeight;
        // The iOS Home buttons share the measured Settings width and fuller face height.
        // Project the 390pt phone composition onto the actual Android content lane.
        float ctaScale = Math.max(.86f, Math.min(1.13f, contentWidth / (390 * density)));
        float titleSize = 28 * density * ctaScale;
        for (TextView button : buttons) {
            if (Math.abs(button.getTextSize() - titleSize) > .01f) {
                button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, titleSize);
            }
        }
        float journeyLabel = buttons[0].getPaint().measureText(getResources().getString(TITLES[0]));
        float settingsLabel = buttons[0].getPaint().measureText(getResources().getString(TITLES[2]));
        float available = Math.max(1, contentWidth - 48 * density * ctaScale);
        float faceWidth = 176 * density * ctaScale * settingsLabel / Math.max(1, journeyLabel) * 1.05f;
        int ctaWidth = Math.round(Math.min(available, Math.min(available, faceWidth) * 1.10f) * .96f);
        int ctaHeight = Math.round(Math.max(48 * density,
                Math.min(80.64f * .96f * density * ctaScale, stageHeight * .125f)));
        int ctaTop = Math.round(ctaCenterY - ctaHeight / 2f);
        for (ArtworkSlot slot : artwork) {
            LayoutParams params = (LayoutParams) slot.view().getLayoutParams();
            boolean cloud = clouds.contains(slot.view());
            float centerY = cloud ? slot.y() * height : stageTop + (slot.y() - DESIGN_TOP) * designHeight;
            float slotHeight = slot.height() * (cloud ? height : designHeight);
            if (slot.view() == wordmark) {
                centerY -= logoLift;
            } else if (!cloud) {
                // Leave room for the hero's idle motion and the CTA on short windows.
                float heroBottom = ctaTop - Math.min(12 * density, stageHeight * .03f);
                slotHeight = Math.min(slotHeight, Math.max(0, (heroBottom - centerY) * 2));
            }
            params.width = Math.round(slot.width() * contentWidth);
            params.height = Math.round(slotHeight);
            params.leftMargin = Math.round(width / 2f + (slot.x() - .5f) * contentWidth - params.width / 2f);
            params.topMargin = Math.round(centerY - params.height / 2f);
            params.gravity = Gravity.TOP;
        }
        layoutLogoShards(tablet, density);
        for (FrameLayout track : buttonTracks) {
            LayoutParams params = (LayoutParams) track.getLayoutParams();
            params.width = ctaWidth;
            params.height = ctaHeight;
            params.leftMargin = (width - ctaWidth) / 2;
            params.topMargin = ctaTop;
            params.gravity = Gravity.TOP | Gravity.LEFT;
        }
        ambient.geometry(width, height, tablet, ambientOrigin(0, .43f), ambientOrigin(1, .30f),
                ambientOrigin(2, .30f), ((LayoutParams) pages[1].getLayoutParams()).width);
        LayoutParams tray = (LayoutParams) footer.getLayoutParams();
        tray.width = width;
        tray.height = trayHeight + cutoutBottom;
        tray.topMargin = footerTop;
        tray.gravity = Gravity.TOP | Gravity.LEFT;
        float iconScale = Math.min(footerScale, Math.min(1, widthDp / 300));
        float inactive = (tablet ? 76 * tabletScale : 64) * iconScale;
        float active = (tablet ? 84 * tabletScale : 72) * iconScale;
        float rowWidth = tablet ? Math.min(600 * tabletScale, widthDp - 64) : (widthDp - 32) * .935f;
        float group = inactive * 2 + active;
        float gap = (rowWidth - 24 - group) / 2 * (tablet ? .8f : 1);
        float left = tablet ? (widthDp - group - gap * 2) / 2 : (widthDp - rowWidth) / 2 + 12;
        float step = gap + (inactive + active) / 2;
        int hit = Math.round((active * 1.1f + 20) * density);
        for (int index = 0; index < navigation.length; index++) {
            FooterIcon view = navigation[index];
            LayoutParams icon = (LayoutParams) view.getLayoutParams();
            float archAnchor = cutoutSide / density + left + inactive / 2 + index * step;
            float center = archAnchor + (1 - index) * 8;
            float fraction = archAnchor * density / Math.max(1, width);
            float depth = ReleaseNavigationHeader.DIVIDER_DEPTH_DP;
            float shift = depth * (1 - 4 * fraction * (1 - fraction));
            float bottom = 28 + (tablet ? 8 : 0) - (index == 1 ? 0 : 4) - shift;
            icon.leftMargin = Math.round(center * density - hit / 2f);
            icon.topMargin = height - cutoutBottom - Math.round(bottom * density * footerScale) - hit;
            icon.width = hit;
            icon.height = hit + Math.round(12 * density);
            icon.gravity = Gravity.TOP | Gravity.LEFT;
            view.configure(inactive * .9f * density, active * 1.1f * density, hit,
                    (float) Math.toDegrees(Math.atan(-4 * depth * (1 - 2 * fraction) / Math.max(1, widthDp))));
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    // JimiV9HomeView's 59pt shard shells, measured from the center of the 208pt wordmark.
    private static final float[][] SHARD_CENTERS = {
            {-99.46f, -54.32f}, {99.14f, -54.32f}, {-79.156f, 23.079f}, {70.244f, 30.413f}
    };
    private static final int[][] TABLET_SHARD_OFFSETS = {{-6, -4}, {4, 4}, {-4, 4}, {10, 4}};

    private void layoutLogoShards(boolean tablet, float density) {
        LayoutParams logo = (LayoutParams) wordmark.getLayoutParams();
        // FIT_CENTER may constrain the wordmark by height on compact screens.
        float paintedWidth = Math.min(logo.width, logo.height * 280f / 168);
        float scale = paintedWidth / 208;
        float centerX = logo.leftMargin + logo.width / 2f;
        float centerY = logo.topMargin + logo.height / 2f;
        int side = Math.round(59 * scale);
        for (int index = 0; index < logoShards.size(); index++) {
            LayoutParams shard = (LayoutParams) logoShards.get(index).getLayoutParams();
            float tabletX = tablet ? TABLET_SHARD_OFFSETS[index][0] * density : 0;
            float tabletY = tablet ? TABLET_SHARD_OFFSETS[index][1] * density : 0;
            shard.width = side;
            shard.height = side;
            shard.leftMargin = Math.round(centerX + SHARD_CENTERS[index][0] * scale + tabletX - side / 2f);
            shard.topMargin = Math.round(centerY + SHARD_CENTERS[index][1] * scale + tabletY - side / 2f);
            shard.gravity = Gravity.TOP;
        }
    }

    private float ambientOrigin(int page, float artworkOffset) {
        ImageView hero = heroArtwork[page];
        LayoutParams frame = (LayoutParams) pages[page].getLayoutParams();
        float drawableHeight = hero.getDrawable().getIntrinsicHeight();
        float drawableWidth = Math.max(1, hero.getDrawable().getIntrinsicWidth());
        float paintedHeight = Math.min(frame.height, frame.width * drawableHeight / drawableWidth);
        return frame.topMargin + frame.height / 2f + paintedHeight * artworkOffset;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (velocity != null) velocity.recycle();
            velocity = VelocityTracker.obtain();
            downX = event.getX();
            downY = event.getY();
        }
        if (velocity != null) velocity.addMovement(event);
        boolean handled = super.dispatchTouchEvent(event);
        if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) && velocity != null) {
            velocity.recycle();
            velocity = null;
        }
        return handled;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return event.getActionMasked() == MotionEvent.ACTION_MOVE && beginSlideDrag(event);
    }

    private boolean beginSlideDrag(MotionEvent event) {
        float distance = event.getX() - downX;
        if (Math.abs(distance) <= swipeThreshold || Math.abs(distance) <= Math.abs(event.getY() - downY)) {
            return false;
        }
        cancelSlideMotion();
        stopSliderIdle();
        cancelCartoonContact();
        dragOrigin = slidePosition;
        dragStartX = event.getX();
        dragging = true;
        return true;
    }

    private void updateSlideDrag(float x) {
        if (!ValueAnimator.areAnimatorsEnabled() || getWidth() <= 0) return;
        float delta = x - dragStartX;
        boolean edge = (selected == 0 && delta > 0) || (selected == pages.length - 1 && delta < 0);
        paintSlide(dragOrigin - delta / getWidth() * (edge ? .1f : 1));
    }

    // The three tab buttons also expose slide selection to accessibility.
    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        float distance = event.getX() - downX;
        if (action == MotionEvent.ACTION_MOVE && (dragging || beginSlideDrag(event))) {
            updateSlideDrag(event.getX());
        } else if (dragging && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
            if (action == MotionEvent.ACTION_UP) updateSlideDrag(event.getX());
            float density = getResources().getDisplayMetrics().density;
            float speed = 0;
            if (velocity != null) {
                velocity.computeCurrentVelocity(1);
                speed = velocity.getXVelocity() / density;
            }
            int next = selected;
            if (action == MotionEvent.ACTION_UP && (Math.abs(distance) > 100 * density || Math.abs(speed) >= .35f)) {
                next += (distance == 0 ? speed : distance) < 0 ? 1 : -1;
            }
            next = Math.max(0, Math.min(next, pages.length - 1));
            if (next != selected) {
                AndroidHaptics.contact(this);
                AndroidGameAudio.cue(this, "swipe");
            }
            dragging = false;
            selectPage(next);
        }
        return true;
    }

    private static final class FooterIcon extends View {
        private static final float[] INK_OFFSET = {-1.5f / 64, 1f / 56, -1f / 48};
        private final Bitmap artwork;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Bitmap shadowArtwork;
        private final RectF target = new RectF();
        private final float density;
        private final float inkOffset;
        private float small, large, floor, tilt;
        private float selection, lift;
        private final IconTapFeedback contact = new IconTapFeedback(this);

        FooterIcon(Context context, int resource, int index) {
            super(context);
            artwork = BitmapFactory.decodeResource(getResources(), resource);
            density = getResources().getDisplayMetrics().density;
            inkOffset = INK_OFFSET[index];
            int width = Math.round(78 * density), height = Math.round(33 * density);
            shadowArtwork = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
            ink.setColor(0xcceedaca);
            ink.setMaskFilter(new android.graphics.BlurMaskFilter(3 * density, android.graphics.BlurMaskFilter.Blur.NORMAL));
            new Canvas(shadowArtwork).drawOval(width / 2f - 30 * density, height / 2f - 7.5f * density,
                    width / 2f + 30 * density, height / 2f + 7.5f * density, ink);
        }

        void configure(float small, float large, float floor, float tilt) {
            this.small = small;
            this.large = large;
            this.floor = floor;
            this.tilt = tilt;
            invalidate();
        }

        void paintSelection(float selection, float lift) {
            this.selection = selection;
            this.lift = lift;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float size = small + (large - small) * selection;
            float center = getWidth() / 2f, y = floor - size - 12 * density * lift;
            float x = center - size / 2 + size * inkOffset;
            target.set(x, y, x + size, y + size);
            int save = canvas.save();
            canvas.rotate(tilt, center, floor - size / 2);
            if (selection > 0) {
                canvas.save();
                shadow.setAlpha(Math.round(selection * 255));
                canvas.drawBitmap(shadowArtwork, center - shadowArtwork.getWidth() / 2f,
                        floor - 11.5f * density - shadowArtwork.getHeight() / 2f, shadow);
                canvas.restore();
            }
            contact.paint(canvas, target.centerX(), target.centerY());
            canvas.drawBitmap(artwork, null, target, paint);
            canvas.restoreToCount(save);
        }
    }

    private static final class ArchedFooter extends View {
        private final Bitmap texture;
        private final Bitmap divider;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private Bitmap rendered;

        ArchedFooter(Context context) {
            super(context);
            texture = BitmapFactory.decodeResource(getResources(), R.drawable.home_footer);
            divider = BitmapFactory.decodeResource(getResources(), R.drawable.navigation_shadow);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            if (width <= 0 || height <= 0) return;
            if (rendered != null && rendered.getWidth() == width && rendered.getHeight() == height) return;
            float density = getResources().getDisplayMetrics().density;
            float depth = ReleaseNavigationHeader.DIVIDER_DEPTH_DP * density;
            rendered = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas target = new Canvas(rendered);
            Path clip = new Path();
            clip.moveTo(0, depth);
            clip.quadTo(width / 2f, -depth, width, depth);
            clip.lineTo(width, height);
            clip.lineTo(0, height);
            clip.close();
            target.clipPath(clip);
            paint.setAlpha(128);
            target.drawBitmap(texture, null, new RectF(0, 0, width, height), paint);
            float band = Math.max(49 * density, (width * 1.2f - 96 * density) * 49 / 390);
            ReleaseNavigationHeader.drawDivider(target, divider, paint, width, height, depth, -depth, band, .095f);
            paint.setAlpha(255);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (rendered != null) canvas.drawBitmap(rendered, 0, 0, paint);
        }
    }

    private record ArtworkSlot(View view, float x, float y, float width, float height) {}
}
