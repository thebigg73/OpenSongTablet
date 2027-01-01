package com.garethevans.church.opensongtablet.songprocessing;

import java.util.ArrayList;

/**
 * Keeps the spaces that place chords over lyrics.
 * OpenSong chord lines start with '.', lyric lines start with a space, and
 * columns on those two lines must stay aligned.
 */
public final class ChordLyricSpacing {

    private ChordLyricSpacing() {}

    public static boolean isAlignmentSpace(char c) {
        return c == ' ' || c == '\u00A0' || c == '\u2007' || c == '\u202F'
                || c == '\u2009' || c == '\u200A' || c == '\u2002' || c == '\u2003'
                || c == '\u3000' || c == '\t';
    }

    public static String normalizeAlignmentWhitespace(String lyrics) {
        if (lyrics == null || lyrics.isEmpty()) {
            return lyrics == null ? "" : lyrics;
        }
        StringBuilder out = new StringBuilder(lyrics.length());
        for (int i = 0; i < lyrics.length(); i++) {
            char c = lyrics.charAt(i);
            if (c == '\r') {
                if (i + 1 < lyrics.length() && lyrics.charAt(i + 1) == '\n') {
                    continue;
                }
                out.append('\n');
            } else if (c != '\n' && isAlignmentSpace(c)) {
                out.append(' ');
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /**
     * "  .G  C" becomes ".  G  C" so the line is recognised as a chord line
     * and the chords keep their columns.
     */
    public static String repairChordLineMarker(String line) {
        if (line == null || line.isEmpty() || line.charAt(0) == '.') {
            return line == null ? "" : line;
        }
        int i = 0;
        while (i < line.length() && isAlignmentSpace(line.charAt(i))) {
            i++;
        }
        if (i > 0 && i < line.length() && line.charAt(i) == '.') {
            return "." + line.substring(0, i) + line.substring(i + 1);
        }
        return line;
    }

    public static String prepareLyricsForAlignment(String lyrics) {
        String normalized = normalizeAlignmentWhitespace(lyrics);
        String[] lines = normalized.split("\n", -1);
        StringBuilder out = new StringBuilder(normalized.length());
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                out.append('\n');
            }
            out.append(repairChordLineMarker(lines[i]));
        }
        return out.toString();
    }

    /** Lyrics written to the song file must keep leading and trailing spaces. */
    public static String lyricsForSongFile(String lyrics) {
        return lyrics == null ? "" : lyrics;
    }

    public static boolean startsWithAlignmentSpace(String text, int offset) {
        return text != null && offset >= 0 && offset < text.length() && isAlignmentSpace(text.charAt(offset));
    }

    public static String[] getChordPositions(String chord, String lyric) {
        ArrayList<String> chordpositions = new ArrayList<>();
        if (chord == null || lyric == null) {
            return new String[0];
        }

        boolean prevchordcharempty = false;
        boolean prevlyricempty = true;

        for (int x = 1; x < chord.length(); x++) {
            boolean thischordcharempty = startsWithAlignmentSpace(chord, x);
            boolean prevlyriccharempty = startsWithAlignmentSpace(lyric, x - 1);
            prevlyricempty = prevlyricempty && prevlyriccharempty;

            if (!thischordcharempty && prevchordcharempty) {
                if (prevlyricempty && startsWithAlignmentSpace(lyric, x) && !chordpositions.isEmpty()) {
                    chordpositions.remove(chordpositions.size() - 1);
                }
                chordpositions.add(String.valueOf(x));
                prevlyricempty = true;
            } else if (thischordcharempty && !prevchordcharempty && prevlyriccharempty) {
                if (lyric.startsWith(";;")) {
                    chordpositions.add(String.valueOf(x - 2));
                } else {
                    chordpositions.add(String.valueOf(x));
                }
                prevlyricempty = true;
            }

            prevchordcharempty = thischordcharempty;
        }

        return chordpositions.toArray(new String[0]);
    }

    /**
     * Collapsing repeated spaces is only safe when chords are hidden.
     * With chords visible those spaces are the alignment columns.
     */
    public static boolean shouldCollapseLyricSpaces(boolean showChords, boolean trimWordSpacing) {
        return trimWordSpacing && !showChords;
    }
}
