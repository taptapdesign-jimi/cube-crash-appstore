#!/usr/bin/env python3
"""Verify the Android Wild Merge 6 paint clock without an emulator."""
from pathlib import Path
import subprocess
import tempfile


SOURCE = Path(__file__).resolve().parents[1] / "app/src/main/java/com/taptapdesign/stacktosix"
PROBE = """
package com.taptapdesign.stacktosix;

final class WildRefillProbe {
    private static void require(boolean valid, String reason) {
        if (!valid) throw new AssertionError(reason);
    }

    public static void main(String[] args) {
        var primary = new ForestWildRefill(ForestWildRefill.Kind.NUMBER, null, 100, 0);
        var second = new ForestWildRefill(ForestWildRefill.Kind.NUMBER, primary, 100, 50);
        var third = new ForestWildRefill(ForestWildRefill.Kind.NUMBER, primary, 100, 150);
        primary.paint(500);
        second.paint(500);
        require(primary.started() && primary.scale() == 0, "late first paint must start at zero");
        require(!second.started(), "second die must wait for primary paint completion");
        primary.paint(900);
        require(primary.scale() > 0 && primary.scale() < .15f, "a stalled frame consumed the entrance");
        primary.shift(1000);
        primary.paint(1900);
        require(primary.scale() < .15f, "paused time was counted as growth");
        long time = 1900;
        for (int frames = 0; frames < 40 && !primary.done(); frames++) primary.paint(time += 17);
        require(primary.done() && primary.scale() == 1, "primary did not settle to full scale");
        second.paint(time);
        third.paint(time);
        second.paint(time + 50);
        third.paint(time + 50);
        require(second.started() && second.scale() == 0 && !third.started(), "locked cells must stagger");
        second.paint(time + 67);
        require(second.scale() > 0 && second.scale() < .15f, "second die flashed its full face");
        third.paint(time + 150);
        require(third.started() && third.scale() == 0, "third die skipped its first frame");

        var blast = ForestDragMotion.tntBlast(100, 0, 100, new java.util.Random(1));
        require(blast.amount(0) == 0 && blast.dx() >= 40 && blast.dx() <= 52,
                "Core TNT blast must start at rest and travel away from the contact");
        require(Math.abs(blast.amount(510) - blast.amount(510.01f)) < .001f,
                "Core TNT board return must begin from the live blast pose");
        require(blast.end() >= 1090 && blast.end() <= 1210 && blast.amount(blast.end()) == 0,
                "Core TNT targets must return to rest before bonus replacements");

        var impact = new ForestWildRefill(ForestWildRefill.Kind.IMPACT, null, 0, 200);
        var laser = new ForestWildRefill(ForestWildRefill.Kind.IN_PLACE_IMPACT, null, 0, 200);
        impact.paint(199);
        laser.paint(199);
        require(!impact.started() && !laser.started(), "the old face should own the pre-impact window");
        impact.paint(200);
        laser.paint(200);
        require(impact.scale() == 0 && laser.scale() == 1, "Laser must retain its same-die body");
        impact.shift(1000);
        impact.paint(1200);
        require(impact.scale() == 0, "paused time was counted as Blossom growth");
        impact.paint(1760);
        require(impact.done() && impact.scale() == 1, "late paint prolonged the old Blossom holder");
        require(ForestWildRefill.impactDelay("", 2) == 400
                && ForestWildRefill.impactDelay("flower", 2) == 1100
                && ForestWildRefill.impactDelay("barell", 2) == 1400
                && ForestWildRefill.impactDelay("beach-ball", 3) == 900,
                "release impact cadence changed");

        var ordinary = new ForestWildRefill(ForestWildRefill.Kind.NUMBER, null, 100, 0);
        ordinary.paint(99);
        require(!ordinary.usable(), "ordinary release may not pick up a hidden refill");
        ordinary.paint(600);
        require(!ordinary.usable() && ordinary.scale() == 0, "delayed first paint must not release an unseen die");
        ordinary.paint(616);
        require(ordinary.usable() && ordinary.scale() > 0, "painted ordinary refill should admit pickup");

        // An overlapping Wild finale can delay the board's first paint past
        // all nominal slot deadlines. Each ordinary face still opens in order.
        var firstRefill = ForestWildRefill.ordinary(ForestWildRefill.Kind.NUMBER, null, 0);
        var nextRefill = ForestWildRefill.ordinary(ForestWildRefill.Kind.NUMBER, firstRefill, 0);
        var lastRefill = ForestWildRefill.ordinary(ForestWildRefill.Kind.NUMBER, nextRefill, 0);
        firstRefill.paint(600);
        nextRefill.paint(600);
        lastRefill.paint(600);
        require(firstRefill.started() && !nextRefill.started() && !lastRefill.started(),
                "a late first paint collapsed the ordinary refill batch");
        nextRefill.paint(699);
        require(!nextRefill.started(), "second opening skipped its stagger");
        nextRefill.paint(700);
        lastRefill.paint(700);
        require(nextRefill.started() && nextRefill.scale() == 0 && !lastRefill.started(),
                "second opening must start at zero while the third waits");
        lastRefill.paint(800);
        require(lastRefill.started() && lastRefill.scale() == 0,
                "third opening must keep its own zero-scale first paint");

        require(ForestDragMotion.sixHeroScale(0) == 1
                && ForestDragMotion.sixHeroScale(105) > 1.15f
                && ForestDragMotion.sixHeroScale(275) == 1,
                "destination Six must own the authored hero bounce");

        var pull = ForestDragMotion.MagnetPull.make(0, 0, 100, 0, 50, 0, 2, new java.util.Random(1));
        require(pull.sample(435).scale() == 1, "Honey pull shrank before its iOS hold ended");
        require(Math.abs(pull.sample(575).scale() - .7f) < .001f, "Honey pull missed its halfway scale");
        require(Math.abs(pull.sample(pull.end()).scale() - .4f) < .001f && pull.sample(pull.end()).converged(),
                "Honey pull did not converge on the final iOS pose");
        var catchStart = ForestDragMotion.MagnetImpact.sample(0);
        var catchPeak = ForestDragMotion.MagnetImpact.sample(80);
        var catchRaised = ForestDragMotion.MagnetImpact.sample(650);
        var catchRest = ForestDragMotion.MagnetImpact.sample(1090);
        require(catchStart.x() == .88f && catchStart.y() == .88f,
                "Magnet receiver must show the iOS first contact squash");
        require(catchPeak.x() == 1.30f && catchPeak.y() == .74f,
                "Magnet receiver lost the asymmetric iOS compression");
        require(Math.abs(catchRaised.degrees() - Math.toDegrees(.18)) < .001
                && catchRest.x() == 1 && catchRest.y() == 1 && Math.abs(catchRest.degrees()) < .001,
                "Magnet receiver tilt must wait for the full scale timeline before returning");
        var bottleWave = new ForestDragMotion.Blast(1, 0, 100, 400, 640, .36f);
        require(bottleWave.heldAmount(600, Float.POSITIVE_INFINITY) == 1,
                "Bottle board wave must hold while the pull is unsettled");
        require(Math.abs(bottleWave.heldAmount(749.99f, 750) - bottleWave.heldAmount(750, 750)) < .001
                && bottleWave.heldAmount(1390, 750) == 0,
                "Bottle board wave must return from its live displacement");
        var honey = new BoardHoneyIdleMotion(() -> .5);
        for (int tick = 0; tick < 52; tick++) honey.advance(1 / 64.0);
        require(honey.bees.length == 3 && honey.bees[0].alpha == 1, "Honey idle entry must reveal three bees");
        honey.setDragging(true);
        double beforeDrag = honey.bees[0].x;
        honey.drag(80, 14, .28, .10);
        require(Math.abs(honey.bees[0].x + 80 - beforeDrag) < 1e-8,
                "Honey bees must stay at the last screen position when their pot moves");
        honey.advance(1 / 64.0);
        require(honey.bees[0].x != beforeDrag - 80, "Honey chase must advance through the captured spring");
        var shimmer = new BoardMagnetShimmerMotion(7);
        shimmer.advance(3.99);
        require(shimmer.local() < 0, "Magnet shimmer must wait for its captured four-to-eight second interval");
        for (int tick = 0; tick < 45 && shimmer.local() < 0; tick++) shimmer.advance(.1);
        require(shimmer.local() >= 0 && shimmer.local() < .1, "Magnet shimmer must start at the sweep edge");
        require(BoardMagnetShimmerMotion.alpha(0) == 0 && BoardMagnetShimmerMotion.alpha(.28) == .3
                && Math.abs(BoardMagnetShimmerMotion.alpha(2.56)) < 1e-8,
                "Magnet shimmer must fade before and after the held sweep alpha");
        require(BoardMagnetShimmerMotion.position(0) == -.8
                && Math.abs(BoardMagnetShimmerMotion.position(1.28)) < 1e-8
                && Math.abs(BoardMagnetShimmerMotion.position(2.56) - .8) < 1e-8,
                "Magnet shimmer must sweep across both diagonal endpoints");

        var holder = new ForestWildRefill(ForestWildRefill.Kind.HOLDER, null, 0, 150);
        holder.paint(150);
        require(holder.scale() == 0, "a locked bonus holder must also first paint at zero");
        for (int tick = 166; tick <= 630; tick += 16) holder.paint(tick);
        require(holder.done() && holder.scale() == 1, "locked bonus used the wrong settle time");

        var ordinaryRecoil = MergeSixShake.ordinary(2, 42);
        boolean decorInterpolatesOverSignChange = false;
        for (int tick = 0; tick <= ordinaryRecoil.duration(); tick++) {
            require(ordinaryRecoil.decorY(tick) >= 0, "decor must stay at or below its rest position");
            decorInterpolatesOverSignChange |= ordinaryRecoil.y(tick) < 0 && ordinaryRecoil.decorY(tick) > 0;
        }
        require(decorInterpolatesOverSignChange, "decor clamps waypoints before interpolation");
        requireShake(ordinaryRecoil, 440, 7);
        requireShake(MergeSixShake.wild("wild", false, 0, 42), 640, 25);
        requireShake(MergeSixShake.wild("wild-juice", true, 0, 42), 640, 20);
        requireShake(MergeSixShake.wild("wild-magnet", false, 0, 42), 377, 20);
        requireShake(MergeSixShake.wild("wild-tnt", false, 3, 42), 377, 40);
        requireShake(MergeSixShake.magnetPull(42), 480, 28);
    }

    private static void requireShake(MergeSixShake shake, int end, int strength) {
        require(shake.x(0) == 0 && shake.y(0) == 0, "shake must begin at contact without a jump");
        float peak = 0;
        for (int tick = 1; tick < end; tick++) {
            peak = Math.max(peak, Math.max(Math.abs(shake.x(tick)), Math.abs(shake.y(tick))));
        }
        require(peak > strength * .7f && peak <= strength, "unexpected shake amplitude");
        require(shake.x(end - 1) != 0, "shake ended before the recovery tail");
        require(shake.x(end) == 0 && shake.y(end) == 0, "shake must return to the exact rest pose");
    }
}
"""

with tempfile.TemporaryDirectory() as directory:
    probe = Path(directory) / "WildRefillProbe.java"
    probe.write_text(PROBE)
    subprocess.run(["javac", "-d", directory, SOURCE / "ForestDragMotion.java",
                    SOURCE / "ForestWildRefill.java", SOURCE / "MergeSixShake.java",
                    SOURCE / "BoardHoneyIdleMotion.java", SOURCE / "BoardMagnetShimmerMotion.java", probe], check=True)
    subprocess.run(["java", "-cp", directory, "com.taptapdesign.stacktosix.WildRefillProbe"], check=True)

print("PASS: ordinary/Wild first paint and pickup, stagger, long-frame cap, focus pause, impact, locked holder, Merge 6 hero, recoil and decor")
