package com.garethevans.church.opensongtablet.variations;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyVariationCacheTest {

    @Test
    public void emptyOrTruncatedCacheMustBeRebuilt() {
        assertFalse(KeyVariationCache.isUsable(null, "D"));
        assertFalse(KeyVariationCache.isUsable("", "D"));
        assertFalse(KeyVariationCache.isUsable("   ", "D"));
        assertFalse(KeyVariationCache.isUsable("<song><key>D</key>", "D"));
    }

    @Test
    public void cacheInTheRequestedKeyIsUsable() {
        String xml = "<song><title>Test</title><key>D</key><lyrics>G</lyrics></song>";
        assertTrue(KeyVariationCache.isUsable(xml, "D"));
        assertTrue(KeyVariationCache.isUsable(xml, " D "));
    }

    @Test
    public void cacheStillInTheOldKeyIsNotUsable() {
        String xml = "<song><key>C</key><lyrics>C G</lyrics></song>";
        assertFalse(KeyVariationCache.isUsable(xml, "D"));
    }

    @Test
    public void enharmonicCacheKeyStillCountsWhenItLeftTheOriginalKey() {
        String xml = "<song><key>C#</key><lyrics>C#</lyrics></song>";
        assertTrue(KeyVariationCache.isUsableForSet(xml, "Db", "C"));
        assertFalse(KeyVariationCache.isUsableForSet(xml, "Db", "C#"));
        assertFalse(KeyVariationCache.isUsableForSet("", "Db", "C"));
    }

    @Test
    public void cacheFolderMustNotBeUsedToBuildTheFilename() {
        assertTrue(KeyVariationCache.folderCanNameCacheFile("Band"));
        assertTrue(KeyVariationCache.folderCanNameCacheFile("MAIN"));
        assertFalse(KeyVariationCache.folderCanNameCacheFile("../Variations/_cache"));
        assertFalse(KeyVariationCache.folderCanNameCacheFile("**Variation"));
    }
}
