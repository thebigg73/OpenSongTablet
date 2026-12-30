package com.garethevans.church.opensongtablet.songmenu;

/**
 * Decides whether a quick index must re-read a song file.
 * Full indexing always re-reads. A missing fingerprint, a missing stored value,
 * a provider date of 0, or a changed date or size all require a re-read.
 */
public final class SongIndexChangeDetector {

    private SongIndexChangeDetector() {}

    public static boolean needsReindex(boolean fullIndex,
                                       Long storedLastModified,
                                       Long storedSize,
                                       SongFileMeta current) {
        if (fullIndex) {
            return true;
        }
        if (current == null) {
            // The file was not seen in the latest folder listing.
            return true;
        }
        if (current.lastModified <= 0L) {
            // Provider reported 0 / unknown. Do not trust "unchanged".
            return true;
        }
        if (storedLastModified == null || storedSize == null) {
            // Upgraded database, or a row that has never stored file metadata.
            return true;
        }
        if (storedLastModified != current.lastModified) {
            return true;
        }
        if (current.size >= 0L && storedSize.longValue() != current.size) {
            return true;
        }
        // Date matches. If the provider omitted the size, keep the stored song.
        return false;
    }
}
