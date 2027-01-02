package com.taptapdesign.stacktosix;

import java.util.concurrent.ThreadLocalRandom;

/** Matches the clean headline roster in NativeResultHeadlines. */
final class JourneyResultHeadline {
    private static final String[] CLEAN = {
        "Outstanding!", "Amazing!", "Excellent!", "Fantastic!", "Incredible!",
        "Perfect!", "Brilliant!", "Superb!", "Awesome!", "Spectacular!",
        "Magnificent!", "Phenomenal!", "Marvelous!", "Exceptional!", "Stellar!",
        "Remarkable!", "Impressive!", "Unbelievable!", "Wonderful!", "Fabulous!",
        "Sensational!", "Terrific!", "Splendid!", "Exquisite!", "Divine!",
        "Glorious!", "Masterful!", "Flawless!", "Supreme!", "Epic!",
        "Legendary!", "Radiant!", "Majestic!", "Unstoppable!", "Victorious!",
        "Triumphant!", "Dominant!", "Epicness!", "Powerful!", "Heroic!",
        "Gorgeous!", "Sparkling!", "Blazing!", "Vibrant!", "Shining!",
        "Golden!", "Prime!", "Royal!", "Ace!", "Infinite!",
        "Titanic!", "Grand!", "Mythic!", "Immortal!", "Mega!",
        "Ultra!", "Primeval!", "Booming!", "Nice win!", "Clean board!",
        "Cleared it!", "Nailed it!", "You won!", "Yesss!", "Wooow!",
        "Sweet win!", "Easy win!", "Big win!", "Smooth!", "So clean!",
        "Well played!", "Nice one!", "Great job!", "Boom!", "Dicely done!",
        "Dice cleared!", "Dice master!", "Rollin’!", "Perfect roll!", "Lucky six!",
        "Stack cleared!", "Stack complete!", "Stack attack!", "Stack magic!", "Board smashed!",
        "Board cleared!", "Clean sweep!", "Full clear!", "Total clear!", "Perfect clear!",
        "All gone!", "Done & dusted!", "Crushed it!", "Smashed it!", "Owned it!",
        "Got ’em!", "That’s it!", "Oh yeah!", "Heck yeah!", "Let’s gooo!",
        "Too easy!", "So good!", "Super clean!", "Mega win!", "Epic clear!",
        "Dicey nice!", "Roll star!", "Stack star!", "Dice-lightful!", "Ultra win!"
    };

    private JourneyResultHeadline() {}

    static String clean() {
        return CLEAN[ThreadLocalRandom.current().nextInt(CLEAN.length)];
    }
}
