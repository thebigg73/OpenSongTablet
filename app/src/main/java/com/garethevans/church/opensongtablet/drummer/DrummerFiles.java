package com.garethevans.church.opensongtablet.drummer;

/**
 * Filename helpers for saved drum tracks in OpenSong/Drummer/.
 * Files are stored as name_beats_divisions.json, for example Worship_4_4.json.
 */
public final class DrummerFiles {

    private DrummerFiles() {
    }

    /**
     * True only when the filename ends with the exact time-signature suffix.
     * A plain contains check would treat Song_14_4.json as a 4/4 track.
     */
    public static boolean matchesTimeSignature(String filename, String timeSig) {
        if (filename == null || timeSig == null || !timeSig.contains("/")) {
            return false;
        }
        String suffix = "_" + timeSig.trim().replace("/", "_") + ".json";
        return filename.endsWith(suffix);
    }

    public static boolean isUnassigned(String drummerFilename) {
        return drummerFilename == null
                || drummerFilename.trim().isEmpty()
                || drummerFilename.trim().equals(".json");
    }
}
