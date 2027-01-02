package com.taptapdesign.stacktosix;

enum ArcadeMode {
    ENDURANCE(0, R.string.arcade_endurance, R.string.arcade_endurance_description, R.drawable.arcade_endurance_card),
    SLOW_BURN(1, R.string.arcade_slow, R.string.arcade_slow_description, R.drawable.arcade_slow_card),
    LUCKY(2, R.string.arcade_lucky, R.string.arcade_lucky_description, R.drawable.arcade_lucky_card);

    final int bridgeIndex;
    final int title;
    final int description;
    final int artwork;

    ArcadeMode(int bridgeIndex, int title, int description, int artwork) {
        this.bridgeIndex = bridgeIndex;
        this.title = title;
        this.description = description;
        this.artwork = artwork;
    }
}
