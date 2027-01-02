package com.taptapdesign.stacktosix;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** TNT-family bonus hits route each accepted target through the iOS regular Merge 6 particle recipe. */
record BoardTntBonusImpact(int column, int row, float birth,
                         List<ForestDragMotion.Shard> shards, List<ForestDragMotion.Puff> smoke) {
    static BoardTntBonusImpact make(int column, int row, float birth, int pattern, float hotFactor, long seed) {
        Random random = new Random(seed);
        List<ForestDragMotion.Shard> shards = ForestDragMotion.shards(random, pattern);
        // NativeSharedSmokeRecipes.regularSix and its organic radial root values.
        int count = Math.max(6, Math.round((44 + random.nextFloat() * 14) * 1.3f * .9f * hotFactor));
        int bursts = Math.max(3, Math.round(5 * hotFactor));
        int perBurst = (count + bursts - 1) / bursts;
        List<ForestDragMotion.Puff> smoke = new ArrayList<>(bursts * perBurst);
        for (int burst = 0; burst < bursts; burst++) {
            for (int index = 0; index < perBurst; index++) {
                float radius = ForestDragMotion.mix(9, 42, random.nextFloat());
                if (random.nextFloat() < .2f) radius *= 1.3f;
                if (random.nextFloat() < .1f) radius *= 1.1f + random.nextFloat() * .3f;
                boolean ellipse = random.nextFloat() < .62f;
                float aspect = ellipse ? ForestDragMotion.mix(.58f, 1.42f, random.nextFloat()) : 1;
                float rotation = ellipse ? random.nextFloat() * 360 : 0;
                double direction = random.nextFloat() * Math.PI * 2;
                double startRadius = Math.pow(random.nextFloat(), 1.35) * .62;
                double heading = direction + (random.nextFloat() - .5f) * 1.35;
                float distance = ForestDragMotion.mix(.06f, .46f, random.nextFloat()) * 1.2f;
                float lateral = (random.nextFloat() - .5f) * .16f * 1.2f;
                float x = (float) (Math.cos(direction) * startRadius);
                float y = (float) (Math.sin(direction) * startRadius);
                float endX = x + (float) (Math.cos(heading) * distance - Math.sin(heading) * lateral)
                        + (random.nextFloat() - .5f) * .06f * 1.2f;
                float endY = y + (float) (Math.sin(heading) * distance + Math.cos(heading) * lateral)
                        + (random.nextFloat() - .5f) * .06f * 1.2f;
                float fadeIn = ForestDragMotion.mix(18, 40, random.nextFloat()) * .9f;
                float travel = ForestDragMotion.mix(160, 280, random.nextFloat()) * .9f;
                float hold = ForestDragMotion.mix(20, 50, random.nextFloat()) * .9f;
                float fadeOut = ForestDragMotion.mix(80, 140, random.nextFloat()) * .9f;
                float scale = ForestDragMotion.mix(.65f, .9f, random.nextFloat()) * 1.36f;
                float stagger = burst * 35 + random.nextFloat() * 18;
                float center = 1 - ForestDragMotion.unit((float) Math.hypot(x, y) / .625f);
                float alpha = Math.max(.3f, ForestDragMotion.unit(
                        .34f + center * .64f + (random.nextFloat() - .5f) * .16f));
                smoke.add(new ForestDragMotion.Puff(x, y, endX, endY,
                        Math.min(radius / 128, .18f) * scale, aspect, rotation,
                        stagger, fadeIn, travel, hold, fadeOut, alpha));
            }
        }
        return new BoardTntBonusImpact(column, row, birth, shards, smoke);
    }
}
