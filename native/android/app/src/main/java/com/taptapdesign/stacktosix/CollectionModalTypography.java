package com.taptapdesign.stacktosix;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.TextView;

import java.util.Locale;

/** The shared iOS collection Story title palette and subtitle line height. */
final class CollectionModalTypography {
    private CollectionModalTypography() {}

    static void setTitle(TextView title, String name) {
        String[] words = name.toLowerCase(Locale.ROOT).split(" ");
        for (int i = 0; i < words.length; i++) {
            if (!words[i].isEmpty()) words[i] = Character.toUpperCase(words[i].charAt(0)) + words[i].substring(1);
        }
        String text = name.equalsIgnoreCase("TNT") ? "TNT" : String.join(" ", words);
        SpannableString display = new SpannableString(text);
        if (words.length == 2) {
            display.setSpan(new ForegroundColorSpan(0xffe8744a), 0, words[0].length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        title.setIncludeFontPadding(false);
        title.setText(display);
    }

    static void setSubtitleRhythm(TextView copy) {
        copy.setIncludeFontPadding(false);
        copy.setLineHeight(Math.round(copy.getTextSize() * 1.3f));
    }
}
