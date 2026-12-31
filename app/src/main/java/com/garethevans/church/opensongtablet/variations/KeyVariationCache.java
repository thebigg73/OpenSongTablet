package com.garethevans.church.opensongtablet.variations;

/**
 * Pure checks for temporary set key-variation files in Variations/_cache.
 * A cache file that exists but is empty, truncated, or still in the wrong key
 * must be rebuilt. Treating "file exists" as success leaves transpose stuck
 * until the cache is wiped on the next app start.
 */
public final class KeyVariationCache {

    private KeyVariationCache() {
    }

    public static boolean isUsable(String xml, String expectedKey) {
        if (xml == null) {
            return false;
        }
        String trimmed = xml.trim();
        if (trimmed.isEmpty() || !trimmed.contains("<song") || !trimmed.contains("</song>")) {
            return false;
        }
        if (expectedKey == null || expectedKey.trim().isEmpty()) {
            return true;
        }
        String storedKey = extractTag(trimmed, "key");
        return storedKey != null && expectedKey.trim().equals(storedKey.trim());
    }

    public static String storedKey(String xml) {
        if (xml == null) {
            return "";
        }
        String storedKey = extractTag(xml, "key");
        return storedKey == null ? "" : storedKey.trim();
    }

    /**
     * Accept a cache file whose key spelling differs from the set key (C# / Db)
     * as long as it is no longer the original song key.
     */
    public static boolean isUsableForSet(String xml, String expectedKey, String originalKey) {
        if (isUsable(xml, expectedKey)) {
            return true;
        }
        if (!isUsable(xml, null)) {
            return false;
        }
        String storedKey = storedKey(xml);
        if (storedKey.isEmpty()) {
            return false;
        }
        return originalKey == null || originalKey.trim().isEmpty() || !storedKey.equals(originalKey.trim());
    }

    public static boolean isUsableForSet(String xml, String expectedKey, String originalKey, String originalCapo) {
        return isUsableForSet(xml, expectedKey, originalKey)
                && com.garethevans.church.opensongtablet.setprocessing.SetCapo.cacheKeepsCapo(xml, originalCapo);
    }

    /**
     * Cache names are built from the original song folder. Passing the cache
     * folder itself drops that prefix, so the loader looks for the wrong file.
     */
    public static boolean folderCanNameCacheFile(String folder) {
        if (folder == null) {
            return false;
        }
        return !folder.contains("../") && !folder.contains("**");
    }

    static String extractTag(String xml, String tag) {
        String open = "<" + tag + ">";
        String close = "</" + tag + ">";
        int start = xml.indexOf(open);
        int end = xml.indexOf(close);
        if (start < 0 || end < 0 || end < start) {
            return null;
        }
        return xml.substring(start + open.length(), end);
    }
}
