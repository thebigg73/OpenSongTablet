package com.garethevans.church.opensongtablet.songprocessing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ChordLyricSpacingTest {

    @Test
    public void extraSpacesBeforeAChordMoveItsColumn() {
        String lyric = pad(" Hello world", 16);
        int close = firstChordStart(".G C", lyric);
        int spaced = firstChordStart(".G     C", lyric);
        assertEquals(3, close);
        assertEquals(7, spaced);
        assertTrue(spaced > close);
    }

    @Test
    public void moreChordSpacesKeepMovingTheChord() {
        String lyric = pad(" Du bist Herr", 20);
        int previous = firstChordStart(".D A", lyric);
        for (int extra = 1; extra <= 6; extra++) {
            int spaces = 1 + extra;
            String chord = ".D" + repeat(' ', spaces) + "A";
            int current = firstChordStart(chord, lyric);
            assertTrue("extra=" + extra + " previous=" + previous + " current=" + current,
                    current > previous);
            previous = current;
        }
    }

    @Test
    public void lyricSpacesUsedToPlaceAChordStayInsideTheSegment() {
        String chord = pad(".G C", 18);
        String lyric = pad(" Hello     world", 18);
        String[] positions = ChordLyricSpacing.getChordPositions(chord, lyric);
        String segment = lyric.substring(Integer.parseInt(positions[0]));
        assertTrue(segment.contains("     "));
        assertTrue(segment.startsWith("llo     world"));
    }

    @Test
    public void collapsingSpacesWouldEraseLyricPositioning() {
        String segment = "llo     world";
        String collapsed = segment.replaceAll("\\s+", " ");
        assertEquals("llo world", collapsed);
        assertFalse(collapsed.contains("     "));
    }

    @Test
    public void chordDisplayMustNotCollapseAlignmentSpaces() {
        assertFalse(ChordLyricSpacing.shouldCollapseLyricSpaces(true, true));
        assertTrue(ChordLyricSpacing.shouldCollapseLyricSpaces(false, true));
        assertFalse(ChordLyricSpacing.shouldCollapseLyricSpaces(false, false));
    }

    @Test
    public void leadingSpacesBeforeTheDotStillMakeAChordLine() {
        assertEquals(".  G    C", ChordLyricSpacing.repairChordLineMarker("  .G    C"));
        assertEquals(".G C", ChordLyricSpacing.repairChordLineMarker(".G C"));
        assertEquals(" Hello", ChordLyricSpacing.repairChordLineMarker(" Hello"));
    }

    @Test
    public void nonBreakingSpacesCountAsChordSeparators() {
        String lyric = pad(" Hello world", 16);
        String prepared = ChordLyricSpacing.prepareLyricsForAlignment(".G\u00A0\u00A0\u00A0C\n Hello world");
        assertTrue(prepared.startsWith(".G   C\n"));
        String[] positions = ChordLyricSpacing.getChordPositions(pad(".G   C", 16), lyric);
        assertEquals(5, Integer.parseInt(positions[0]));
        // The position finder also treats a non-breaking space as a separator.
        String[] raw = ChordLyricSpacing.getChordPositions(pad(".G\u00A0\u00A0\u00A0C", 16), lyric);
        assertEquals(5, Integer.parseInt(raw[0]));
    }

    @Test
    public void thinSpacesAreNormalisedWithoutCollapsingRuns() {
        String prepared = ChordLyricSpacing.prepareLyricsForAlignment(".G\u2009\u2009C\n Hello  world");
        assertEquals(".G  C\n Hello  world", prepared);
    }

    @Test
    public void songFileKeepsTrailingSpacesOnTheLastLyricLine() {
        String lyrics = "[V]\n.G              C\n Hello   ";
        assertEquals(lyrics, ChordLyricSpacing.lyricsForSongFile(lyrics));
        assertFalse(lyrics.equals(lyrics.trim()));
    }

    @Test
    public void prepareRepairsEveryChordLineAndLeavesLyrics() {
        String lyrics = "[V]\n  .G    C\n Hello     world\n";
        String prepared = ChordLyricSpacing.prepareLyricsForAlignment(lyrics);
        assertEquals("[V]\n.  G    C\n Hello     world\n", prepared);
    }

    private static int firstChordStart(String chord, String lyric) {
        String[] positions = ChordLyricSpacing.getChordPositions(pad(chord, lyric.length()), lyric);
        return Integer.parseInt(positions[0]);
    }

    private static String pad(String text, int length) {
        StringBuilder sb = new StringBuilder(text);
        while (sb.length() < length) {
            sb.append(' ');
        }
        return sb.toString();
    }

    private static String repeat(char c, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(c);
        }
        return sb.toString();
    }
}
