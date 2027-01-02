package com.taptapdesign.stacktosix;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.ArrayList;
import java.util.Map;
import java.util.Random;

/** Bounded, board-space copy of the iOS NativeDragTrail cadence and particle poses. */
final class BoardDragTrail {
    private static final int CAPACITY = 128;
    private static final int[] WOOD = {0xF4EEE7, 0xFBE3C5, 0xECD7C2, 0xE5C7AD, 0xFADEC0};
    private static final Map<String, int[]> PALETTES = Map.ofEntries(
            Map.entry("wild", new int[]{0xF3D7B8, 0xF7E8D7, 0xFCC57C, 0xFDA74C}),
            Map.entry("wild-juice", new int[]{0xFBD295, 0xF9BE9C, 0xF6E6C8, 0xF99D77}),
            Map.entry("wild-magnet", new int[]{0xF26034, 0xF57A5A, 0xF89480, 0xFBAEA6, 0xFDC8CC}),
            Map.entry("wild-tnt", new int[]{0xE85C3A, 0xEB7A5A, 0xF09880, 0xF5B6A6}),
            Map.entry("baloon", new int[]{0xF4E2CD, 0x95D0F9, 0x5BB6F9}),
            Map.entry("fish", new int[]{0xF5D8BF, 0xFDAC78, 0xFDA458, 0xFD7C41}),
            Map.entry("kanta", new int[]{0xEBC29B, 0xDDAD7F, 0xDCFEFB, 0x9CFDFC}),
            Map.entry("bloob", new int[]{0xDAFCEF, 0xA5F8ED, 0x6CDDE8, 0x57C8DA}),
            Map.entry("bloob-ball", new int[]{0x09E8FD, 0xB77D49, 0xE3B484}),
            Map.entry("kite", new int[]{0xE9F3A5, 0xD1E076, 0x8FD593, 0x5DAC6C}),
            Map.entry("bee", new int[]{0xFAF4ED, 0xFAE0BB, 0xDB8265, 0xD68E62}),
            Map.entry("laser-gun", new int[]{0xFEDFAD, 0xFDC37E, 0xE5CCA4, 0x97E9FD}),
            Map.entry("spaceship", new int[]{0xF8DCBF, 0xEFBE8F, 0x7CFBFD, 0x8AEEFE}),
            Map.entry("bottle", new int[]{0xFDCA89, 0xD8E9CA, 0xC8ECD0, 0xAEE9E6}),
            Map.entry("honey", new int[]{0xFBD099, 0xFEE4B8, 0xFDCD55, 0xF9AF3A}),
            Map.entry("flower", new int[]{0xFFE4D4, 0xFFBBAD, 0xF9999F, 0xFFD257}),
            Map.entry("coconut", new int[]{0xFBC68E, 0xD27B45, 0xBB623A, 0xA34C30}),
            Map.entry("barell", new int[]{0xD7C3BC, 0xE2CDC0, 0xF5BD65, 0xEAAD61}),
            Map.entry("mushroom", new int[]{0xFFE1C8, 0xFFEDD9, 0xFF9A80, 0xFF7D61}),
            Map.entry("robo-cube", new int[]{0xFED49C, 0xE99D5F, 0xAA9482, 0x8AEEFE}),
            Map.entry("beach-ball", new int[]{0x4BC9FC, 0xDD94EB, 0xFDA4A7, 0xFDEB8C}));

    private record Particle(long born, float life, int color, boolean round, float width, float height,
                            float x, float y, float endX, float endY, float rotation, float turn, float opacity) {}

    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final ArrayList<Particle> tails = new ArrayList<>(CAPACITY);
    private float lastX, lastY, carry;
    private long lastTime;
    private boolean wild, round, tntHighlights;
    private int[] palette = WOOD;

    void begin(float x, float y, long time, String archetype, String variant) {
        lastX = x;
        lastY = y;
        lastTime = time;
        carry = 0;
        wild = !archetype.isEmpty();
        round = !wild || switch (variant) {
            case "baloon", "fish", "beach-ball", "bottle" -> true;
            case "" -> archetype.equals("wild-juice");
            default -> false;
        };
        tntHighlights = archetype.equals("wild-tnt") && !variant.equals("coconut") && !variant.equals("bloob-ball");
        palette = PALETTES.getOrDefault(variant, PALETTES.getOrDefault(archetype, WOOD));
    }

    void move(float x, float y, long now, float scale) {
        float dx = x - lastX, dy = y - lastY;
        float previousX = lastX, previousY = lastY;
        float distance = (float) Math.hypot(dx, dy);
        long elapsed = Math.max(1, now - lastTime);
        lastX = x;
        lastY = y;
        lastTime = now;
        if (distance < .01f || scale <= 0) return;
        float spacing = scale * (wild ? 26 : 28);
        float offset = Math.max(0, spacing - carry);
        carry += distance;
        if (carry < spacing) return;
        carry %= spacing;
        float ratio = Math.min(1, offset / distance);
        float originX = previousX + dx * ratio, originY = previousY + dy * ratio;
        boolean fast = distance / elapsed / scale >= .65f;
        int count = wild ? (fast ? 2 : 1) : (fast ? 4 : 3);
        for (int i = 0; i < count && tails.size() < CAPACITY; i++) {
            tails.add(wild ? wildParticle(originX, originY, now, scale) : woodParticle(originX, originY, now, scale));
        }
    }

    private float between(float start, float length) {
        return start + random.nextFloat() * length;
    }

    private Particle woodParticle(float x, float y, long now, float scale) {
        float category = random.nextFloat();
        float radius = category < .33f ? between(3, 3) : category < .66f ? between(4, 6) : between(5, 8);
        float diameter = radius * 2 * scale;
        int color = palette[random.nextInt(palette.length)];
        float startX = x + between(-40, 80) * scale, startY = y - between(-40, 80) * scale;
        return new Particle(now, between(900, 500), color, true, diameter, diameter,
                startX, startY, startX, startY + between(20, 15) * scale, 0, 0, .64f);
    }

    private Particle wildParticle(float x, float y, long now, float scale) {
        int index = random.nextInt(palette.length + (tntHighlights ? 2 : 0));
        int color = index < palette.length ? palette[index] : index == palette.length ? 0xFFD966 : 0xFFE699;
        float width = (round ? between(8, 8) * 2 : between(12, 12)) * 1.04f * scale;
        float height = round ? width : between(16, 16) * 1.04f * scale;
        double angle = random.nextDouble() * 2 * Math.PI;
        float distance = 96 * between(.1f, .6f) * .9f * scale;
        float startX = x + (float) Math.cos(angle) * distance;
        float startY = y - (float) Math.sin(angle) * distance;
        float rotation = -between(0, 360);
        double endAngle = angle + between(-.5f, 1);
        float endDistance = distance * between(1.5f, .5f);
        return new Particle(now, between(300, 300), color, round, width, height, startX, startY,
                x + (float) Math.cos(endAngle) * endDistance, y - (float) Math.sin(endAngle) * endDistance,
                rotation, between(-180, 360), .8464f);
    }

    boolean draw(Canvas canvas, long now) {
        for (int i = tails.size() - 1; i >= 0; i--) {
            Particle particle = tails.get(i);
            float time = Math.max(0, (now - particle.born()) / particle.life());
            if (time >= 1) {
                tails.remove(i);
                continue;
            }
            float fade = (1 - time) * (1 - time);
            float t = 1 - fade;
            float x = ForestDragMotion.mix(particle.x(), particle.endX(), t);
            float y = ForestDragMotion.mix(particle.y(), particle.endY(), t);
            brush.setColor(0xff000000 | particle.color());
            brush.setAlpha(Math.round(255 * fade * particle.opacity()));
            float halfWidth = particle.width() / 2, halfHeight = particle.height() / 2;
            if (particle.round()) {
                canvas.drawCircle(x, y, halfWidth, brush);
            } else {
                int saved = canvas.save();
                canvas.rotate(particle.rotation() + particle.turn() * t, x, y);
                canvas.drawRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight, brush);
                canvas.restoreToCount(saved);
            }
        }
        return !tails.isEmpty();
    }

    void clear() {
        tails.clear();
    }
}
