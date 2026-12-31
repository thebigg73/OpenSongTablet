package com.garethevans.church.opensongtablet.songmenu;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SongIndexChangeDetectorTest {

    @Test
    public void fullIndexAlwaysReReads() {
        SongFileMeta unchanged = new SongFileMeta(1_700_000_000_000L, 1200L);
        assertTrue(SongIndexChangeDetector.needsReindex(true, 1_700_000_000_000L, 1200L, unchanged));
    }

    @Test
    public void unchangedFileIsSkipped() {
        SongFileMeta current = new SongFileMeta(1_700_000_000_000L, 1200L);
        assertFalse(SongIndexChangeDetector.needsReindex(false, 1_700_000_000_000L, 1200L, current));
    }

    @Test
    public void changedDateIsReRead() {
        SongFileMeta current = new SongFileMeta(1_700_000_000_500L, 1200L);
        assertTrue(SongIndexChangeDetector.needsReindex(false, 1_700_000_000_000L, 1200L, current));
    }

    @Test
    public void changedSizeIsReRead() {
        SongFileMeta current = new SongFileMeta(1_700_000_000_000L, 1400L);
        assertTrue(SongIndexChangeDetector.needsReindex(false, 1_700_000_000_000L, 1200L, current));
    }

    @Test
    public void providerDateZeroIsTreatedAsUnknown() {
        SongFileMeta current = new SongFileMeta(0L, 1200L);
        assertTrue(SongIndexChangeDetector.needsReindex(false, 1_700_000_000_000L, 1200L, current));
    }

    @Test
    public void missingStoredFingerprintIsReRead() {
        SongFileMeta current = new SongFileMeta(1_700_000_000_000L, 1200L);
        assertTrue(SongIndexChangeDetector.needsReindex(false, null, null, current));
        assertTrue(SongIndexChangeDetector.needsReindex(false, 1_700_000_000_000L, null, current));
    }

    @Test
    public void missingListingIsReRead() {
        assertTrue(SongIndexChangeDetector.needsReindex(false, 1_700_000_000_000L, 1200L, null));
    }

    @Test
    public void unknownSizeWithMatchingDateIsSkipped() {
        SongFileMeta current = new SongFileMeta(1_700_000_000_000L, -1L);
        assertFalse(SongIndexChangeDetector.needsReindex(false, 1_700_000_000_000L, 1200L, current));
    }
}
