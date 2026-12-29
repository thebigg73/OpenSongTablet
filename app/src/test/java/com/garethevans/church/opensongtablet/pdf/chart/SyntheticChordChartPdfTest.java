package com.garethevans.church.opensongtablet.pdf.chart;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Builds a synthetic SongSelect-like PDF with proportional fonts, different
 * chord/lyric indents, hyphenated syllables, superscript chord extensions and
 * two pages, then checks x-based alignment after text-layer extraction.
 */
public class SyntheticChordChartPdfTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void extractsAndAlignsSyntheticSongSelectLayout() throws Exception {
        File pdf = temporaryFolder.newFile("synthetic-chart.pdf");
        writeSyntheticChart(pdf);

        List<PositionedText> glyphs = extractGlyphs(pdf);
        ChordChartSong song = new ChordChartParser().parse(glyphs);

        assertTrue(song.usable);
        assertEquals("Synthetic Chart", song.title);
        assertEquals("D", song.key);
        assertEquals("68", song.tempo);
        assertEquals("4/4", song.timeSig);
        assertEquals("1234567", song.ccli);
        assertTrue(song.lyrics.contains("[V1]"));
        assertTrue(song.lyrics.contains("[C1]"));
        assertTrue(song.lyrics.contains("[B1]"));
        assertTrue(song.lyrics.contains("Je - sus") || song.lyrics.contains("Je"));
        assertTrue(song.lyrics.contains("Bm7") || song.lyrics.contains("Bm"));
        assertFalse(song.lyrics.contains("SongSelect"));

        String[] lines = song.lyrics.split("\n");
        assertChordOver(lines, "Du warst das Wort direkt am Anfang", "D", "Du");
        assertChordOver(lines, "Eins mit Gott, dem hochsten Herrn", "G", "Gott");
        assertChordOver(lines, "Eins mit Gott, dem hochsten Herrn", "Bm", "hochsten");
        assertChordOver(lines, "Eins mit Gott, dem hochsten Herrn", "A", "Herrn");
        assertChordOver(lines, "So brachtes Du, Je - sus, ihn her", "Bm", "sus");
        assertChordOver(lines, "Und Sunde und Grab schweigen vor Dir", "Bm7", "Grab");
    }

    private void writeSyntheticChart(File pdf) throws IOException {
        PDDocument document = new PDDocument();
        PDType1Font lyricFont = PDType1Font.HELVETICA;
        PDType1Font chordFont = PDType1Font.HELVETICA_BOLD;
        PDType1Font titleFont = PDType1Font.HELVETICA_BOLD;

        PDPage page1 = new PDPage(PDRectangle.A4);
        document.addPage(page1);
        PDPageContentStream c1 = new PDPageContentStream(document, page1);
        draw(c1, titleFont, 16, 40, 800, "Synthetic Chart");
        draw(c1, lyricFont, 9, 40, 782, "Ada Writer | Bea Composer");
        draw(c1, lyricFont, 9, 40, 770, "Deutsch: Cara Ubersetzer");
        draw(c1, lyricFont, 10, 40, 756, "Key - D | Tempo - 68 | Time - 4/4");
        draw(c1, titleFont, 14, 40, 730, "VERS 1");
        draw(c1, chordFont, 12, 64, 708, "D");
        draw(c1, lyricFont, 12, 84, 694, "Du warst das Wort direkt am Anfang");
        float gottX = 84f + width(lyricFont, 12, "Eins mit ");
        float hochstenX = 84f + width(lyricFont, 12, "Eins mit Gott, dem ");
        float herrnX = 84f + width(lyricFont, 12, "Eins mit Gott, dem hochsten ");
        // Second lyric line uses the section margin, unlike the indented first line.
        gottX = 64f + width(lyricFont, 12, "Eins mit ");
        hochstenX = 64f + width(lyricFont, 12, "Eins mit Gott, dem ");
        herrnX = 64f + width(lyricFont, 12, "Eins mit Gott, dem hochsten ");
        draw(c1, chordFont, 12, gottX, 676, "G");
        draw(c1, chordFont, 12, hochstenX, 676, "Bm");
        draw(c1, chordFont, 12, herrnX, 676, "A");
        draw(c1, lyricFont, 12, 64, 662, "Eins mit Gott, dem hochsten Herrn");
        draw(c1, titleFont, 14, 40, 630, "CHORUS 1");
        float istX = 64f + width(lyricFont, 12, "Oh wie schon dieser Name ");
        draw(c1, chordFont, 12, istX, 608, "D");
        draw(c1, lyricFont, 12, 64, 594, "Oh wie schon dieser Name ist");
        float susX = 64f + width(lyricFont, 12, "So brachtes Du, Je - ");
        float herX = 64f + width(lyricFont, 12, "So brachtes Du, Je - sus, ihn ");
        draw(c1, chordFont, 12, susX, 572, "Bm");
        draw(c1, chordFont, 12, herX, 572, "A");
        draw(c1, lyricFont, 12, 64, 558, "So brachtes Du, Je - sus, ihn her");
        c1.close();

        PDPage page2 = new PDPage(PDRectangle.A4);
        document.addPage(page2);
        PDPageContentStream c2 = new PDPageContentStream(document, page2);
        draw(c2, lyricFont, 8, 430, 820, "Synthetic Chart - 2");
        draw(c2, titleFont, 14, 40, 800, "BRIDGE 1");
        float grabX = 64f + width(lyricFont, 12, "Und Sunde und ");
        draw(c2, chordFont, 12, grabX, 778, "Bm");
        draw(c2, chordFont, 7, grabX + width(chordFont, 12, "Bm"), 784, "7");
        draw(c2, lyricFont, 12, 64, 764, "Und Sunde und Grab schweigen vor Dir");
        draw(c2, lyricFont, 9, 250, 80, "CCLI Song # 1234567");
        draw(c2, lyricFont, 9, 220, 68, "© 2016 Example Music Publishing");
        draw(c2, lyricFont, 8, 120, 56, "For use solely with the SongSelect Terms of Use. www.ccli.com");
        draw(c2, lyricFont, 9, 250, 44, "CCLI License # 7654321");
        c2.close();

        document.save(pdf);
        document.close();
    }

    private List<PositionedText> extractGlyphs(File pdf) throws IOException {
        final List<PositionedText> glyphs = new ArrayList<>();
        PDDocument document = PDDocument.load(pdf);
        PDFTextStripper stripper = new PDFTextStripper() {
            private int pageIndex;

            @Override
            protected void startPage(PDPage page) throws IOException {
                pageIndex = Math.max(getCurrentPageNo() - 1, 0);
                super.startPage(page);
            }

            @Override
            protected void writeString(String text, List<TextPosition> textPositions) {
                for (TextPosition position : textPositions) {
                    String unicode = position.getUnicode();
                    if (unicode == null || unicode.isEmpty()) {
                        continue;
                    }
                    float x = position.getXDirAdj();
                    float y = position.getYDirAdj();
                    float width = position.getWidthDirAdj();
                    float height = position.getHeightDir();
                    float fontSize = position.getFontSizeInPt();
                    float charWidth = width / unicode.length();
                    for (int i = 0; i < unicode.length(); i++) {
                        glyphs.add(new PositionedText(String.valueOf(unicode.charAt(i)),
                                x + i * charWidth, y, charWidth, height, fontSize, pageIndex));
                    }
                }
            }
        };
        stripper.setSortByPosition(true);
        stripper.getText(document);
        document.close();
        return glyphs;
    }

    private void assertChordOver(String[] lines, String lyricSnippet, String chord, String syllable) {
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].startsWith(" ") && lines[i].contains(lyricSnippet) && lines[i - 1].startsWith(".")) {
                String lyric = lines[i];
                String chordLine = lines[i - 1];
                int syllableIndex = lyric.indexOf(syllable);
                int chordIndex = chordLine.indexOf(chord);
                assertTrue("Missing syllable " + syllable + " in " + lyric, syllableIndex >= 0);
                assertTrue("Missing chord " + chord + " in " + chordLine + " above " + lyric, chordIndex >= 0);
                assertEquals("Chord " + chord + " should sit on '" + syllable + "'\n" + chordLine + "\n" + lyric,
                        syllableIndex, chordIndex);
                return;
            }
        }
        throw new AssertionError("Could not find lyric '" + lyricSnippet + "' in:\n" + join(lines));
    }

    private void draw(PDPageContentStream stream, PDType1Font font, float size, float x, float y, String text) throws IOException {
        stream.beginText();
        stream.setFont(font, size);
        stream.newLineAtOffset(x, y);
        stream.showText(text);
        stream.endText();
    }

    private float width(PDType1Font font, float size, String text) throws IOException {
        return font.getStringWidth(text) / 1000f * size;
    }

    private String join(String[] lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line).append('\n');
        }
        return sb.toString();
    }
}
