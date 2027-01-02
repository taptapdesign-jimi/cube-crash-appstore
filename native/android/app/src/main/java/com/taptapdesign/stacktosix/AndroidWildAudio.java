package com.taptapdesign.stacktosix;

import android.view.View;

/** Maps accepted board contacts and painted finale moments onto the release cue families. */
final class AndroidWildAudio {
    private static final String BLOOB = "assets/sound/Wild and special kockice/bloob ball/";

    static void prepareMerge(View board, String archetype, String variant) {
        AndroidGameAudio audio = AndroidGameAudio.from(board);
        if (audio == null) return;
        String group = switch (variant) {
            case "baloon" -> "baloonMerge";
            case "bloob" -> "foundation";
            case "bloob-ball", "barell" -> "barrel";
            case "beach-ball" -> "ball";
            case "laser-gun" -> "laser";
            case "robo-cube" -> "robo";
            case "bottle", "honey", "spaceship" -> "magnet";
            case "", "mushroom" -> switch (archetype) {
                case "wild-tnt" -> "tnt";
                case "wild-magnet" -> "magnet";
                case "wild" -> "foundation";
                default -> "poof";
            };
            default -> variant;
        };
        if (variant.isEmpty() && "wild-juice".equals(archetype)) {
            audio.prepareWildContact(board, "poof", "juice-bubble", "juice-introBubble",
                    "juice-straw", "juice-lid", "juice-cup");
        } else if ("bottle".equals(variant)) {
            audio.prepareWildContact(board, group, "bottleForce", "bottlePull");
        } else if ("honey".equals(variant)) {
            audio.prepareWildContact(board, group, "honeyForce", "honeyPull", "honeyPost");
        } else if ("wild-magnet".equals(archetype)) {
            if ("spaceship".equals(variant)) {
                audio.prepareWildContact(board, group, "magnetPull", "spaceshipStart", "spaceshipBeam");
            } else {
                audio.prepareWildContact(board, group, "magnetPull");
            }
        } else {
            audio.prepareWildContact(board, group);
        }
    }

    static void merge(View board, String archetype, String variant, OrdinaryBoardSound ordinary) {
        merge(board, archetype, variant, ordinary, null);
    }

    static void merge(View board, String archetype, String variant, OrdinaryBoardSound ordinary,
                      BoardWildFinale finale) {
        AndroidGameAudio audio = AndroidGameAudio.from(board);
        if (audio == null || !audio.canPlaySounds()) return;
        audio.play(board, "poof");
        switch (variant) {
            case "baloon" -> {
                audio.play(board, "foundation");
                audio.play(board, "baloonMerge");
            }
            case "bloob" -> {
                audio.play(board, "foundation");
                audio.clip(board, BLOOB + "paint splat.wav", .84f, 0);
                audio.clip(board, BLOOB + "splat.wav", .504f, 1.6);
                audio.clip(board, BLOOB + "bluub" + (1 + audio.choose("bloob", 4)) + ".wav", .9509359f, 0);
            }
            case "bloob-ball" -> {
                audio.playBloobBallBarrelLayer(board, "barrel");
                audio.clip(board, BLOOB + "massive gas leak.wav", .6f, 0);
                audio.clip(board, "assets/sound/Wild and special kockice/gun/beam1.wav", .4284f, 0);
            }
            case "bee" -> audio.play(board, "bee", ordinary.beeFoundation() ? "regular-merge6-" : null);
            case "kanta" -> {
                if (finale == null) audio.play(board, variant);
                else finale.startKantaContact(board, audio);
            }
            case "fish", "flower", "spaceship", "cubero", "coconut", "kite" ->
                    audio.play(board, variant);
            case "beach-ball" -> audio.play(board, "ball");
            case "barell" -> audio.play(board, "barrel");
            case "laser-gun" -> audio.play(board, "laser");
            case "robo-cube" -> audio.play(board, "robo");
            case "" -> {
                if ("wild-tnt".equals(archetype)) audio.play(board, "tnt");
                if ("wild".equals(archetype)) audio.play(board, "star" + audio.choose("star", 4));
            }
            default -> { }
        }
        if ("wild-magnet".equals(archetype) || "bottle".equals(variant)
                || "spaceship".equals(variant) || "honey".equals(variant)) {
            audio.play(board, "magnet");
        }
        if ("honey".equals(variant)) audio.play(board, "honey");
    }

    static void pull(View board, String variant) {
        switch (variant) {
            case "bottle" -> {
                AndroidGameAudio audio = AndroidGameAudio.from(board);
                if (audio == null) return;
                audio.play(board, "bottlePull", "bottle-pull-merge-bubsplat");
                audio.play(board, "bottleForce");
                audio.play(board, "bottlePull", "bottle-pull-merge-glass-crack");
            }
            case "honey" -> {
                AndroidGameAudio.cue(board, "honeyForce");
                AndroidGameAudio.cue(board, "honeyPull");
            }
            default -> AndroidGameAudio.cue(board, "magnetPull");
        }
    }

    static int[] impactOrder() {
        int[] order = {0, 1, 2, 3, 4};
        var random = java.util.concurrent.ThreadLocalRandom.current();
        for (int index = order.length - 1; index > 0; index--) {
            int swap = random.nextInt(index + 1);
            int value = order[index];
            order[index] = order[swap];
            order[swap] = value;
        }
        return order;
    }

    static void impact(View board, String variant, int index, int[] order) {
        AndroidGameAudio audio = AndroidGameAudio.from(board);
        if (audio == null) return;
        int slot = Math.min(3, index);
        if (variant.equals("bloob-ball")) {
            audio.playBloobBallBarrelLayer(board, impactGroup(slot, order));
        } else {
            audio.play(board, impactGroup(slot, order));
        }
        if (variant.equals("laser-gun")) {
            audio.play(board, "laserImpact" + slot, "core-tnt-bonus-impact-");
        }
    }

    static void prepareTntBonusImpacts(View board, int[] order, OrdinaryBoardSound barrelSound) {
        AndroidGameAudio audio = AndroidGameAudio.from(board);
        if (audio == null) return;
        audio.prepareTntBonusImpacts(board, java.util.List.of(impactGroup(0, order), impactGroup(1, order),
                impactGroup(2, order), impactGroup(3, order)), barrelSound);
    }

    private static String impactGroup(int slot, int[] order) {
        return "tntImpact-" + slot + "-" + order[slot];
    }

    static void gasRise(View board) {
        AndroidGameAudio audio = AndroidGameAudio.from(board);
        if (audio == null) return;
        audio.clip(board, BLOOB + "radio break.wav", .18f, 0);
        audio.clip(board, BLOOB + "air.wav", .6f, 0);
    }

    static void gasBurst(View board) {
        AndroidGameAudio audio = AndroidGameAudio.from(board);
        if (audio == null) return;
        audio.playBloobBallBarrelLayer(board, "barrelSmoke");
        audio.clip(board, "assets/sound/CTA/poping.wav", .6f, 0);
        audio.clip(board, BLOOB + "bum puf.wav", .6f, 0);
        audio.clip(board, BLOOB + "splat.wav", .42f, 0);
        audio.clip(board, "assets/sound/Wild and special kockice/juice/mini2.mp3", .39f, .09);
    }

    static void beeWithoutPresentation(View board) {
        AndroidGameAudio audio = AndroidGameAudio.from(board);
        if (audio != null) audio.play(board, "beeFinale", null, 1.6);
    }
}
