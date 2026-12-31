package com.garethevans.church.opensongtablet.songmenu;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SongOpenFreshnessTest {

    private final SongFileMeta unchanged = new SongFileMeta(1_700_000_000_000L, 1200L);

    @Test
    public void unchangedSongUsesTheDatabase() {
        assertEquals(SongOpenFreshness.Action.USE_DATABASE,
                SongOpenFreshness.decide(false, false, true, 1_700_000_000_000L, 1200L, unchanged));
    }

    @Test
    public void changedDateOrSizeReloadsTheFile() {
        assertEquals(SongOpenFreshness.Action.RELOAD_FROM_FILE,
                SongOpenFreshness.decide(false, false, true, 1_700_000_000_000L, 1200L,
                        new SongFileMeta(1_700_000_000_500L, 1200L)));
        assertEquals(SongOpenFreshness.Action.RELOAD_FROM_FILE,
                SongOpenFreshness.decide(false, false, true, 1_700_000_000_000L, 1200L,
                        new SongFileMeta(1_700_000_000_000L, 1400L)));
    }

    @Test
    public void missingFingerprintOrUnknownDateReloadsTheFile() {
        assertEquals(SongOpenFreshness.Action.RELOAD_FROM_FILE,
                SongOpenFreshness.decide(false, false, true, null, null, unchanged));
        assertEquals(SongOpenFreshness.Action.RELOAD_FROM_FILE,
                SongOpenFreshness.decide(false, false, true, 1_700_000_000_000L, 1200L,
                        new SongFileMeta(0L, 1200L)));
    }

    @Test
    public void failedMetadataQueryReloadsInsteadOfDeleting() {
        assertEquals(SongOpenFreshness.Action.RELOAD_FROM_FILE,
                SongOpenFreshness.decide(false, false, true, 1_700_000_000_000L, 1200L,
                        new SongFileMeta(-1L, -1L)));
    }

    @Test
    public void missingFileIsReported() {
        assertEquals(SongOpenFreshness.Action.FILE_MISSING,
                SongOpenFreshness.decide(false, false, false, 1_700_000_000_000L, 1200L, null));
    }

    @Test
    public void indexingAndPdfOrImageSkipTheCheck() {
        assertEquals(SongOpenFreshness.Action.SKIP_CHECK,
                SongOpenFreshness.decide(true, false, true, null, null, unchanged));
        assertEquals(SongOpenFreshness.Action.SKIP_CHECK,
                SongOpenFreshness.decide(false, true, false, null, null, null));
    }
}
