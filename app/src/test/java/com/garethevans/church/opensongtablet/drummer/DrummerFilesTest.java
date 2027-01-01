package com.garethevans.church.opensongtablet.drummer;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DrummerFilesTest {

    @Test
    public void matchesExactTimeSignatureSuffix() {
        assertTrue(DrummerFiles.matchesTimeSignature("Worship_4_4.json", "4/4"));
        assertTrue(DrummerFiles.matchesTimeSignature("My_Song_3_4.json", "3/4"));
        assertFalse(DrummerFiles.matchesTimeSignature("Song_14_4.json", "4/4"));
        assertFalse(DrummerFiles.matchesTimeSignature("Worship_3_4.json", "4/4"));
        assertFalse(DrummerFiles.matchesTimeSignature("Worship_4_4.json", ""));
        assertFalse(DrummerFiles.matchesTimeSignature(null, "4/4"));
    }

    @Test
    public void unassignedDrumTrackIsNotASavedFilename() {
        assertTrue(DrummerFiles.isUnassigned(null));
        assertTrue(DrummerFiles.isUnassigned(""));
        assertTrue(DrummerFiles.isUnassigned(".json"));
        assertFalse(DrummerFiles.isUnassigned("Worship_4_4.json"));
    }
}
