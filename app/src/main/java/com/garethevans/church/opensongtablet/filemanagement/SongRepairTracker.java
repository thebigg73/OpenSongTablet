package com.garethevans.church.opensongtablet.filemanagement;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Remembers songs that an automatic XML repair could not fix,
 * so the same file is not offered again on every index.
 */
public final class SongRepairTracker {

    private SongRepairTracker() {}

    public static String songKey(String folder, String filename) {
        return (folder == null ? "" : folder) + "/" + (filename == null ? "" : filename);
    }

    public static Set<String> parse(String stored) {
        Set<String> keys = new LinkedHashSet<>();
        if (stored == null || stored.trim().isEmpty()) {
            return keys;
        }
        for (String line : stored.split("\n")) {
            String key = line.trim();
            if (!key.isEmpty()) {
                keys.add(key);
            }
        }
        return keys;
    }

    public static String format(Set<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String key : keys) {
            if (key == null || key.trim().isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append('\n');
            }
            out.append(key.trim());
        }
        return out.toString();
    }

    public static List<String> stillPending(List<String> songKeys, Set<String> alreadyFailed) {
        List<String> pending = new ArrayList<>();
        if (songKeys == null) {
            return pending;
        }
        for (String key : songKeys) {
            if (key != null && (alreadyFailed == null || !alreadyFailed.contains(key))) {
                pending.add(key);
            }
        }
        return pending;
    }
}
