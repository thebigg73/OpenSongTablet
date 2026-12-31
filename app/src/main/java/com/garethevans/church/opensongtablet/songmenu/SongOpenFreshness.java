package com.garethevans.church.opensongtablet.songmenu;

/**
 * Decides whether opening a song may use the database copy.
 * PDF and image songs, and loads during indexing, skip the file check.
 */
public final class SongOpenFreshness {

    public enum Action {
        USE_DATABASE,
        RELOAD_FROM_FILE,
        FILE_MISSING,
        SKIP_CHECK
    }

    private SongOpenFreshness() {}

    public static Action decide(boolean indexing,
                                boolean pdfOrImage,
                                boolean fileExists,
                                Long storedLastModified,
                                Long storedSize,
                                SongFileMeta current) {
        if (indexing || pdfOrImage) {
            return Action.SKIP_CHECK;
        }
        if (!fileExists || current == null) {
            return Action.FILE_MISSING;
        }
        if (current.lastModified < 0L) {
            return Action.RELOAD_FROM_FILE;
        }
        if (SongIndexChangeDetector.needsReindex(false, storedLastModified, storedSize, current)) {
            return Action.RELOAD_FROM_FILE;
        }
        return Action.USE_DATABASE;
    }
}
