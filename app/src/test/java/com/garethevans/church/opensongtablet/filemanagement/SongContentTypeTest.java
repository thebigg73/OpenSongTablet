package com.garethevans.church.opensongtablet.filemanagement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

public class SongContentTypeTest {

    @Test
    public void pdfHeaderIsDetectedEvenWithoutExtension() {
        byte[] header = "%PDF-1.4\r\n%".getBytes(StandardCharsets.ISO_8859_1);
        assertEquals(SongContentType.PDF, SongContentType.fromHeader(header, header.length));
    }

    @Test
    public void pngAndJpegHeadersAreImages() {
        byte[] png = new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        byte[] jpeg = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00};
        assertEquals(SongContentType.IMG, SongContentType.fromHeader(png, png.length));
        assertEquals(SongContentType.IMG, SongContentType.fromHeader(jpeg, jpeg.length));
    }

    @Test
    public void openSongXmlIsNotTreatedAsBinary() {
        byte[] xml = "<?xml version=\"1.0\"?><song><title>Test</title></song>".getBytes(StandardCharsets.UTF_8);
        assertNull(SongContentType.fromHeader(xml, xml.length));
        assertTrue(SongContentType.looksLikeXml(new String(xml, StandardCharsets.UTF_8)));
    }

    @Test
    public void pdfTextIsNotRepairableXml() {
        assertFalse(SongContentType.looksLikeXml("%PDF-1.4 binary"));
        assertTrue(SongContentType.isBinarySongType("PDF"));
        assertFalse(SongContentType.isBinarySongType("XML"));
    }

    @Test
    public void failedRepairIsNotOfferedAgain() {
        String stored = SongRepairTracker.format(Collections.singleton(
                SongRepairTracker.songKey("ICF", "Niemand gleicht dem Herrn (Wir krön'n dich)-chords-C")));
        assertTrue(SongRepairTracker.parse(stored).contains(
                "ICF/Niemand gleicht dem Herrn (Wir krön'n dich)-chords-C"));
        assertEquals(Collections.singletonList("MAIN/Other"),
                SongRepairTracker.stillPending(
                        Arrays.asList("ICF/Niemand gleicht dem Herrn (Wir krön'n dich)-chords-C", "MAIN/Other"),
                        SongRepairTracker.parse(stored)));
    }
}
