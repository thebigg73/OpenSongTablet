package com.garethevans.church.opensongtablet.pdf.chart;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChordChartParserTest {

    private final ChordChartParser parser = new ChordChartParser();

    @Test
    public void alignsChordsByXEvenWhenChordAndLyricIndentsDiffer() {
        List<PositionedText> glyphs = new ArrayList<>();
        // Chord sits at the section margin; lyric line is indented further right.
        addWord(glyphs, "D", 64f, 120f, 9f, 12f, 0);
        addProportional(glyphs, "Du warst das Wort", 84f, 132f, 12f, 0);
        addWord(glyphs, "G", 111f, 145f, 9f, 12f, 0);
        addWord(glyphs, "Bm", 170f, 145f, 16f, 12f, 0);
        addWord(glyphs, "A", 225f, 145f, 9f, 12f, 0);
        addProportional(glyphs, "Eins mit Gott, dem hochsten Herrn", 64f, 157f, 12f, 0);

        ChordChartSong song = parser.parse(withMinimumPadding(glyphs));
        assertTrue(song.usable);

        String lyrics = song.lyrics;
        assertTrue(lyrics.contains("[V1]"));
        String[] lines = lyrics.split("\n");
        String firstChord = findChordAbove(lines, "Du warst das Wort");
        String secondChord = findChordAbove(lines, "Eins mit Gott, dem hochsten Herrn");

        assertEquals('D', firstChord.charAt(indexOfLyric(lines, "Du warst das Wort", "Du")));
        assertEquals('G', secondChord.charAt(indexOfLyric(lines, "Eins mit Gott, dem hochsten Herrn", "Gott")));
        assertEquals("Bm", secondChord.substring(indexOfLyric(lines, "Eins mit Gott, dem hochsten Herrn", "hochsten"),
                indexOfLyric(lines, "Eins mit Gott, dem hochsten Herrn", "hochsten") + 2));
        assertEquals('A', secondChord.charAt(indexOfLyric(lines, "Eins mit Gott, dem hochsten Herrn", "Herrn")));
    }

    @Test
    public void keepsHyphenatedSyllablesAndPlacesChordOnLaterSyllable() {
        List<PositionedText> glyphs = new ArrayList<>();
        addWord(glyphs, "G", 137f, 421f, 9f, 12f, 0);
        addWord(glyphs, "Bm", 179f, 421f, 16f, 12f, 0);
        addWord(glyphs, "A", 228f, 421f, 9f, 12f, 0);
        addWord(glyphs, "So", 64f, 433f, 14f, 12f, 0);
        addWord(glyphs, "brachtes", 81f, 433f, 50f, 12f, 0);
        addWord(glyphs, "Du,", 137f, 433f, 20f, 12f, 0);
        addWord(glyphs, "Je", 159f, 433f, 12f, 12f, 0);
        addWord(glyphs, "-", 172f, 433f, 5f, 12f, 0);
        addWord(glyphs, "sus,", 179f, 433f, 22f, 12f, 0);
        addWord(glyphs, "ihn", 207f, 433f, 16f, 12f, 0);
        addWord(glyphs, "her", 228f, 433f, 18f, 12f, 0);

        ChordChartSong song = parser.parse(withMinimumPadding(glyphs));
        assertTrue(song.lyrics.contains("Je - sus") || song.lyrics.contains("Je-sus") || song.lyrics.contains("Je - sus,"));
        String[] lines = song.lyrics.split("\n");
        String lyric = findLyric(lines, "sus");
        String chord = findChordAbove(lines, lyric.trim());
        int sus = lyric.indexOf("sus");
        assertTrue("Chord line should place Bm on 'sus': " + chord + " / " + lyric, chord.indexOf("Bm") == sus || chord.indexOf("Bm") == sus - 1);
        assertEquals('A', chord.charAt(lyric.indexOf("her")));
    }

    @Test
    public void mergesSuperscriptSeventhsIntoChordNames() {
        List<PositionedText> glyphs = new ArrayList<>();
        addWord(glyphs, "Bm", 154f, 79f, 20f, 12f, 0);
        glyphs.add(new PositionedText("7", 174f, 76.5f, 5f, 7f, 7f, 0));
        addWord(glyphs, "F#m", 271f, 79f, 24f, 12f, 0);
        glyphs.add(new PositionedText("7", 297f, 76.5f, 5f, 7f, 7f, 0));
        addProportional(glyphs, "Und Sunde und Grab schweigen vor Dir", 64f, 91f, 12f, 0);

        ChordChartSong song = parser.parse(withMinimumPadding(glyphs));
        assertTrue(song.lyrics.contains("Bm7"));
        assertTrue(song.lyrics.contains("F#m7"));
        assertFalse(song.lyrics.contains(".7"));
    }

    @Test
    public void parsesMetadataSectionsAndMultiPageFooter() {
        List<PositionedText> glyphs = new ArrayList<>();
        addProportional(glyphs, "Sample Chart Title", 40f, 33f, 14f, 0);
        addProportional(glyphs, "Ada Writer | Bea Composer", 40f, 54f, 9f, 0);
        addProportional(glyphs, "Deutsch: Cara Ubersetzer", 40f, 64f, 9f, 0);
        addProportional(glyphs, "Key - D | Tempo - 68 | Time - 4/4", 40f, 75f, 10f, 0);
        addProportional(glyphs, "VERS 1", 40f, 101f, 14f, 0);
        addWord(glyphs, "D", 64f, 120f, 9f, 12f, 0);
        addProportional(glyphs, "Erste Zeile mit Text", 84f, 132f, 12f, 0);
        addProportional(glyphs, "CHORUS 1", 40f, 239f, 14f, 0);
        addWord(glyphs, "G", 120f, 258f, 9f, 12f, 0);
        addProportional(glyphs, "Zweite Zeile im Refrain", 64f, 270f, 12f, 0);

        addProportional(glyphs, "Sample Chart Title - 2", 430f, 19f, 8f, 1);
        addProportional(glyphs, "BRIDGE 1", 40f, 31f, 14f, 1);
        addWord(glyphs, "A", 160f, 50f, 9f, 12f, 1);
        addProportional(glyphs, "Brucke mit ein paar Worten", 64f, 62f, 12f, 1);
        addProportional(glyphs, "SCHLUSS", 40f, 470f, 14f, 1);
        addProportional(glyphs, "CCLI Song # 1234567", 250f, 574f, 9f, 1);
        addProportional(glyphs, "© 2016 Example Music Publishing", 220f, 583f, 9f, 1);
        addProportional(glyphs, "For use solely with the SongSelect Terms of Use. www.ccli.com", 140f, 593f, 8f, 1);
        addProportional(glyphs, "CCLI License # 7654321", 250f, 602f, 9f, 1);

        ChordChartSong song = parser.parse(glyphs);
        assertTrue(song.usable);
        assertEquals("Sample Chart Title", song.title);
        assertTrue(song.author.contains("Ada Writer"));
        assertTrue(song.author.contains("Cara Ubersetzer"));
        assertEquals("D", song.key);
        assertEquals("68", song.tempo);
        assertEquals("4/4", song.timeSig);
        assertEquals("1234567", song.ccli);
        assertTrue(song.copyright.contains("2016"));
        assertTrue(song.lyrics.contains("[V1]"));
        assertTrue(song.lyrics.contains("[C1]"));
        assertTrue(song.lyrics.contains("[B1]"));
        assertTrue(song.lyrics.contains("[T]"));
        assertFalse(song.lyrics.contains("SongSelect"));
        assertFalse(song.lyrics.contains("CCLI License"));
        assertFalse(song.lyrics.contains("Sample Chart Title - 2"));
    }

    @Test
    public void rejectsSparseTextSoOcrCanRunInstead() {
        List<PositionedText> glyphs = new ArrayList<>();
        addWord(glyphs, "Hi", 10f, 10f, 10f, 10f, 0);
        ChordChartSong song = parser.parse(glyphs);
        assertFalse(song.usable);
    }

    @Test
    public void placesChordInWordGapAndWidensLyricWhenGapIsTooNarrow() {
        List<PositionedText> glyphs = new ArrayList<>();
        addWord(glyphs, "Bm", 64f, 170f, 20f, 12f, 0);
        addWord(glyphs, "A/C#", 236f, 170f, 28f, 12f, 0);
        addWord(glyphs, "D", 275f, 170f, 9f, 12f, 0);
        addWord(glyphs, "Die", 95f, 182f, 18f, 12f, 0);
        addWord(glyphs, "Pracht", 116f, 182f, 36f, 12f, 0);
        addWord(glyphs, "verborgen", 156f, 182f, 58f, 12f, 0);
        addWord(glyphs, "in", 217f, 182f, 10f, 12f, 0);
        addWord(glyphs, "der", 253f, 182f, 19f, 12f, 0);
        addWord(glyphs, "Schopfung", 275f, 182f, 60f, 12f, 0);

        ChordChartSong song = parser.parse(withMinimumPadding(glyphs));
        String[] lines = song.lyrics.split("\n");
        String lyric = findLyric(lines, "verborgen");
        String chord = findChordAbove(lines, "verborgen");
        int gap = lyric.indexOf("in") + 2;
        int nextWord = lyric.indexOf("der", gap);
        int chordAt = chord.indexOf("A/C#");
        assertTrue("A/C# should sit in the gap after 'in':\n" + chord + "\n" + lyric,
                chordAt >= gap && chordAt < nextWord);
        assertTrue("Lyric gap should be widened so the chord fits:\n" + lyric, nextWord - gap >= "A/C#".length());
        assertEquals('D', chord.charAt(lyric.indexOf("Schopfung")));
        assertEquals(lyric.length(), Math.max(lyric.length(), chord.length()));
        assertTrue(chord.startsWith("."));
        assertTrue(lyric.startsWith(" "));
    }

    @Test
    public void spacesChordOnlyLinesFromXPositions() {
        List<PositionedText> glyphs = new ArrayList<>();
        addProportional(glyphs, "INSTRUMENTAL", 40f, 40f, 14f, 0);
        addWord(glyphs, "|", 64f, 70f, 6f, 12f, 0);
        addWord(glyphs, "G", 90f, 70f, 9f, 12f, 0);
        addWord(glyphs, "|", 150f, 70f, 6f, 12f, 0);
        addWord(glyphs, "A", 176f, 70f, 9f, 12f, 0);
        addWord(glyphs, "|", 236f, 70f, 6f, 12f, 0);
        addWord(glyphs, "Bm7", 262f, 70f, 22f, 12f, 0);
        addProportional(glyphs, "Eine Textzeile damit die Erkennung greift", 64f, 110f, 12f, 0);

        ChordChartSong song = parser.parse(withMinimumPadding(glyphs));
        String chordOnly = null;
        for (String line : song.lyrics.split("\n")) {
            if (line.startsWith(".") && line.contains("Bm7") && line.contains("|")) {
                chordOnly = line;
            }
        }
        assertTrue("Expected a spaced instrumental chord line in:\n" + song.lyrics, chordOnly != null);
        int g = chordOnly.indexOf('G');
        int a = chordOnly.indexOf('A');
        int bm = chordOnly.indexOf("Bm7");
        assertTrue(g > 1);
        assertTrue("Relative spacing should keep A after G with a gap", a > g + 2);
        assertTrue("Relative spacing should keep Bm7 after A with a gap", bm > a + 2);
    }

    @Test
    public void recognisesExtendedChordsWithoutTreatingLyricAAsChordLine() {
        assertTrue(ChordChartParser.looksLikeChordToken("Bm7b5"));
        assertTrue(ChordChartParser.looksLikeChordToken("Bm7(b5)"));
        assertTrue(ChordChartParser.looksLikeChordToken("C7#9"));
        assertTrue(ChordChartParser.looksLikeChordToken("E7(#9)"));
        assertTrue(ChordChartParser.looksLikeChordToken("G7b9"));
        assertTrue(ChordChartParser.looksLikeChordToken("Csus2"));
        assertTrue(ChordChartParser.looksLikeChordToken("Csus4"));
        assertTrue(ChordChartParser.looksLikeChordToken("Am7"));
        assertTrue(ChordChartParser.looksLikeChordToken("Cmmaj7"));
        assertTrue(ChordChartParser.looksLikeChordToken("C6/9"));
        assertTrue(ChordChartParser.looksLikeChordToken("Bø"));
        assertTrue(ChordChartParser.looksLikeChordToken("C°"));
        assertTrue(ChordChartParser.looksLikeChordToken("(G)"));
        assertTrue(ChordChartParser.looksLikeChordToken("(D/F#)"));
        assertTrue(ChordChartParser.isRepeatMarker("x2"));
        assertTrue(ChordChartParser.isRepeatMarker("2x"));
        assertTrue(ChordChartParser.isRepeatMarker("(2x)"));
        assertTrue(ChordChartParser.isRepeatMarker("'x2'"));
        assertTrue(ChordChartParser.isPassingMarker("-"));
        assertTrue(ChordChartParser.isPassingMarker("/"));

        List<PositionedText> glyphs = new ArrayList<>();
        addProportional(glyphs, "A mighty fortress is our God", 64f, 80f, 12f, 0);
        addProportional(glyphs, "A bulwark never failing", 64f, 100f, 12f, 0);
        addWord(glyphs, "Bm7b5", 64f, 130f, 36f, 12f, 0);
        addWord(glyphs, "C7#9", 120f, 130f, 28f, 12f, 0);
        addWord(glyphs, "(2x)", 170f, 130f, 22f, 12f, 0);
        addProportional(glyphs, "Unsere Burg und unser Gott", 64f, 146f, 12f, 0);

        ChordChartSong song = parser.parse(withMinimumPadding(glyphs));
        assertTrue(song.lyrics.contains(" A mighty fortress is our God"));
        assertFalse(song.lyrics.contains(".A mighty"));
        assertTrue(song.lyrics.contains("Bm7b5"));
        assertTrue(song.lyrics.contains("C7#9"));
        assertTrue(song.lyrics.contains("(2x)"));
    }

    @Test
    public void parsesGermanSongSelectMetadataAndIntroChordLine() {
        List<PositionedText> glyphs = new ArrayList<>();
        addProportional(glyphs, "Niemand gleicht dem Herrn", 40f, 33f, 14f, 0);
        addProportional(glyphs, "Aliyah Stamper | Eniola Abioye", 40f, 54f, 9f, 0);
        addProportional(glyphs, "Tonart - C#m | Tempo - 72 | Taktart - 4/4", 40f, 75f, 10f, 0);
        addProportional(glyphs, "INTRO", 40f, 101f, 14f, 0);
        // Same token spacing as the German SongSelect chart, including bars glued to chords.
        addWord(glyphs, "||:", 40f, 120f, 16f, 12f, 0);
        addWord(glyphs, "C#m", 64f, 120f, 22f, 12f, 0);
        addWord(glyphs, "Bsus/D#", 110f, 120f, 42f, 12f, 0);
        addWord(glyphs, "|E", 170f, 120f, 14f, 12f, 0);
        addWord(glyphs, "F#m7", 210f, 120f, 28f, 12f, 0);
        addWord(glyphs, "|A", 260f, 120f, 14f, 12f, 0);
        addWord(glyphs, "Bsus", 290f, 120f, 28f, 12f, 0);
        addWord(glyphs, "|", 330f, 120f, 6f, 12f, 0);
        addWord(glyphs, "C#m", 350f, 120f, 22f, 12f, 0);
        addWord(glyphs, ":||", 390f, 120f, 16f, 12f, 0);
        addProportional(glyphs, "VERS 1", 40f, 150f, 14f, 0);
        addWord(glyphs, "E", 64f, 170f, 9f, 12f, 0);
        addProportional(glyphs, "Einer sitzt auf dem Thron", 84f, 182f, 12f, 0);

        ChordChartSong song = parser.parse(glyphs);
        assertTrue(song.usable);
        assertEquals("C#m", song.key);
        assertEquals("72", song.tempo);
        assertEquals("4/4", song.timeSig);
        assertTrue(song.lyrics.contains("[I]"));

        String intro = null;
        for (String line : song.lyrics.split("\n")) {
            if (line.startsWith(".") && line.contains("Bsus/D#") && line.contains("F#m7")) {
                intro = line;
            }
        }
        assertTrue("INTRO line should be a chord line:\n" + song.lyrics, intro != null);
        int csm = intro.indexOf("C#m");
        int bsus = intro.indexOf("Bsus/D#");
        int fshm = intro.indexOf("F#m7");
        assertTrue(csm > 0);
        assertTrue("Bsus/D# should stay to the right of the first C#m", bsus > csm + 3);
        assertTrue("F#m7 should stay to the right of Bsus/D#", fshm > bsus + 6);
    }

    @Test
    public void germanSectionHeadingsBecomeOpenSongTags() {
        assertEquals("[V1]", parser.toOpenSongTag("VERS 1"));
        assertEquals("[V2]", parser.toOpenSongTag("STROPHE 2"));
        assertEquals("[C1]", parser.toOpenSongTag("CHORUS 1"));
        assertEquals("[C]", parser.toOpenSongTag("REFRAIN"));
        assertEquals("[B1]", parser.toOpenSongTag("BRIDGE 1"));
        assertEquals("[I]", parser.toOpenSongTag("INSTRUMENTAL"));
        assertEquals("[T]", parser.toOpenSongTag("SCHLUSS"));
    }

    private List<PositionedText> withMinimumPadding(List<PositionedText> glyphs) {
        // Parser requires a usable amount of text before treating a page as a chart.
        addProportional(glyphs, "Padding words for text layer detection threshold", 40f, 20f, 10f, 0);
        return glyphs;
    }

    private void addProportional(List<PositionedText> glyphs, String text, float x, float y, float fontSize, int page) {
        float cursor = x;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            float width = c == ' ' ? fontSize * 0.33f : fontSize * (0.45f + (c % 5) * 0.04f);
            glyphs.add(new PositionedText(String.valueOf(c), cursor, y, width, fontSize, fontSize, page));
            cursor += width;
        }
    }

    private void addWord(List<PositionedText> glyphs, String text, float x, float y, float width, float fontSize, int page) {
        float charWidth = width / Math.max(text.length(), 1);
        for (int i = 0; i < text.length(); i++) {
            glyphs.add(new PositionedText(String.valueOf(text.charAt(i)), x + i * charWidth, y, charWidth, fontSize, fontSize, page));
        }
    }

    private String findLyric(String[] lines, String snippet) {
        for (String line : lines) {
            if (line.startsWith(" ") && line.contains(snippet)) {
                return line;
            }
        }
        throw new AssertionError("Lyric line containing '" + snippet + "' not found in:\n" + join(lines));
    }

    private String findChordAbove(String[] lines, String lyricSnippet) {
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].startsWith(" ") && lines[i].contains(lyricSnippet) && lines[i - 1].startsWith(".")) {
                return lines[i - 1];
            }
        }
        throw new AssertionError("Chord line above '" + lyricSnippet + "' not found in:\n" + join(lines));
    }

    private int indexOfLyric(String[] lines, String lyricSnippet, String word) {
        String lyric = findLyric(lines, lyricSnippet);
        int index = lyric.indexOf(word);
        assertTrue(index >= 0);
        // OpenSong lyric lines start with a leading space, chord lines with '.'.
        return index;
    }

    private String join(String[] lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line).append('\n');
        }
        return sb.toString();
    }
}
