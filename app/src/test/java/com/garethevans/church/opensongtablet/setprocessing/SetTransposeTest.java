package com.garethevans.church.opensongtablet.setprocessing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SetTransposeTest {

    @Test
    public void cacheCopyIsRecognisedFromTheSetDisplay() {
        assertTrue(SetTranspose.isSetCacheCopy("../Variations/_cache", "Band_Song_K-E"));
        assertFalse(SetTranspose.isSetCacheCopy("Band", "Song"));
        assertFalse(SetTranspose.isSetCacheCopy("../Variations/_cache", "Band_Song"));
    }

    @Test
    public void transposeUsesTheOriginalSongKeyNotTheCacheKey() {
        // Original song is in A. The set copy is shown in E. The user picks D.
        assertEquals(5, SetTranspose.semitonesUp("A", "D"));
        assertEquals("+1", SetTranspose.directionFor(5));
        assertEquals(5, SetTranspose.stepsFor(5));

        // Measuring from the cache key E would be a different move.
        assertEquals(10, SetTranspose.semitonesUp("E", "D"));
        assertEquals("-1", SetTranspose.directionFor(10));
        assertEquals(2, SetTranspose.stepsFor(10));
    }

    @Test
    public void savingTheOriginalKeepsTheChosenSetKey() {
        assertEquals("D", SetTranspose.setKeyAfterSavingOriginal("D"));
        assertEquals(0, SetTranspose.semitonesUp("D", "D"));
    }
}
