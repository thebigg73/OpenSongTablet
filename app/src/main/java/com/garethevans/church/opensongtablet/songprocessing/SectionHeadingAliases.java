package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;

import com.garethevans.church.opensongtablet.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * Recognises current localised section headings plus English and legacy German labels.
 * Display strings can change (for example Vers → Strophe) without breaking existing songs.
 */
public final class SectionHeadingAliases {

    private SectionHeadingAliases() {}

    public static String[] verse(Context c) {
        return unique(c.getString(R.string.verse),
                "Verse", "Vers", "Strophe");
    }

    public static String[] chorus(Context c) {
        return unique(c.getString(R.string.chorus),
                "Chorus", "Refrain");
    }

    public static String[] prechorus(Context c) {
        return unique(c.getString(R.string.prechorus),
                "Pre-Chorus", "Prechorus", "Pre Chorus", "Vorspiel");
    }

    public static String[] bridge(Context c) {
        return unique(c.getString(R.string.bridge),
                "Bridge", "Zwischenteil");
    }

    public static String[] tag(Context c) {
        return unique(c.getString(R.string.tag),
                "Tag", "Markierung");
    }

    public static boolean startsWithAny(String text, String[] aliases) {
        if (text == null) {
            return false;
        }
        for (String alias : sortedByLength(aliases)) {
            if (startsWithIgnoreCase(text, alias) || startsWithIgnoreCase(text, "[" + alias)) {
                return true;
            }
        }
        return false;
    }

    public static boolean containsAny(String text, String[] aliases) {
        if (text == null) {
            return false;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String alias : aliases) {
            if (alias != null && !alias.isEmpty() && lower.contains(alias.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public static String replaceHeadingAliases(String line, String shortCode, String[] aliases) {
        if (line == null) {
            return null;
        }
        for (String alias : sortedByLength(aliases)) {
            line = line.replace("[" + alias + " ", "[" + shortCode);
            line = line.replace("[" + alias, "[" + shortCode);
            // Case variants used by older files
            line = line.replace("[" + alias.toLowerCase(Locale.ROOT) + " ", "[" + shortCode);
            line = line.replace("[" + alias.toLowerCase(Locale.ROOT), "[" + shortCode);
            line = line.replace("[" + alias.toUpperCase(Locale.ROOT) + " ", "[" + shortCode);
            line = line.replace("[" + alias.toUpperCase(Locale.ROOT), "[" + shortCode);
            if (startsWithIgnoreCase(line, alias) && !line.startsWith("[")) {
                line = shortCode + line.substring(alias.length());
            }
        }
        return line;
    }

    public static String replaceBadHeadingAliases(String line, String shortCode, String[] aliases) {
        if (line == null) {
            return null;
        }
        for (String alias : sortedByLength(aliases)) {
            line = replaceToken(line, alias, shortCode);
            line = replaceToken(line, alias.toLowerCase(Locale.ROOT), shortCode);
            line = replaceToken(line, alias.toUpperCase(Locale.ROOT), shortCode);
        }
        return line;
    }

    public static String convertBracketHeadings(String lyrics, String shortCode, String[] aliases) {
        if (lyrics == null) {
            return null;
        }
        for (String alias : sortedByLength(aliases)) {
            lyrics = lyrics.replace("[" + alias + "]", "[" + shortCode + "]");
            for (int i = 1; i <= 9; i++) {
                lyrics = lyrics.replace("[" + alias + " " + i + "]", "[" + shortCode + i + "]");
                lyrics = lyrics.replace("[" + alias + i + "]", "[" + shortCode + i + "]");
            }
        }
        return lyrics;
    }

    private static String replaceToken(String line, String alias, String shortCode) {
        if (alias == null || alias.isEmpty()) {
            return line;
        }
        if (line.contains(alias)) {
            line = line.replace(alias + " ", shortCode);
            line = line.replace(alias, shortCode);
        }
        return line;
    }

    private static boolean startsWithIgnoreCase(String text, String prefix) {
        return text.regionMatches(true, 0, prefix, 0, prefix.length());
    }

    private static String[] unique(String localised, String... extras) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        if (localised != null && !localised.isEmpty()) {
            set.add(localised);
        }
        set.addAll(Arrays.asList(extras));
        return set.toArray(new String[0]);
    }

    private static List<String> sortedByLength(String[] aliases) {
        List<String> list = new ArrayList<>();
        for (String alias : aliases) {
            if (alias != null && !alias.isEmpty()) {
                list.add(alias);
            }
        }
        list.sort((a, b) -> Integer.compare(b.length(), a.length()));
        return list;
    }
}
