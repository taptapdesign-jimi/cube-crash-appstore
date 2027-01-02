package com.taptapdesign.stacktosix;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Source finite Juice birth budget and actual-paint retirement. */
final class BoardJuiceBubbleField {
    static final double SAFETY_DURATION = 5.4;
    private static final double BIRTH_CUTOFF = 3.9;
    private static final int CAPACITY = 34, TOTAL_BIRTHS = 66;

    private final double width, height;
    private final Random random;
    private final List<BoardCoreFinaleMotion.Bubble> bubbles = new ArrayList<>(CAPACITY);
    private int births, frames = 1;
    private double lastPaint = -1, lastTick, budget, largestOpening;
    private boolean lateBurst;

    BoardJuiceBubbleField(double width, double height, Random random) {
        this.width = width;
        this.height = height;
        this.random = random;
        for (int i = 0; i < 9; i++) admit(0);
        advance(0);
    }

    private void admit(double time) {
        var bubble = BoardCoreFinaleMotion.bubble(width, height, time, random);
        if (time == 0) largestOpening = Math.max(largestOpening, bubble.initial());
        bubbles.add(bubble);
        births++;
    }

    void advance(double time) {
        if (time <= lastPaint) return;
        lastPaint = time;
        for (int i = bubbles.size() - 1; i >= 0; i--) {
            var bubble = bubbles.get(i);
            if (time >= bubble.birth() + bubble.duration()) bubbles.remove(i);
        }
        if (++frames % 2 != 0 || time >= BIRTH_CUTOFF || births >= TOTAL_BIRTHS) return;
        double delta = Math.max(.001, time - lastTick);
        lastTick = time;
        if (!lateBurst && time >= 1.125) {
            lateBurst = true;
            budget += 18;
        }
        budget += 32 * delta;
        int attempts = Math.min(3, (int) budget);
        budget -= attempts;
        int accepted = Math.min(attempts, Math.min(TOTAL_BIRTHS - births, CAPACITY - bubbles.size()));
        for (int i = 0; i < accepted; i++) admit(time);
    }

    boolean finished(double time, double propsEnd) {
        return time >= SAFETY_DURATION || time >= BIRTH_CUTOFF && births < TOTAL_BIRTHS
                || births == TOTAL_BIRTHS && bubbles.isEmpty() && time >= Math.max(2.15, propsEnd);
    }

    double scaleLimit(BoardCoreFinaleMotion.Bubble bubble) {
        return bubble.birth() >= 1.125 ? largestOpening : Double.POSITIVE_INFINITY;
    }

    List<BoardCoreFinaleMotion.Bubble> bubbles() { return bubbles; }
}
