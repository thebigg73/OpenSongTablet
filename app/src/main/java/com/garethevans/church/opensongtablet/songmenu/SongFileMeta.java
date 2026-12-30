package com.garethevans.church.opensongtablet.songmenu;

/**
 * File metadata captured while listing the Songs folder.
 * lastModified is milliseconds since epoch; 0 means the provider did not report a date.
 * size is bytes; a negative value means the provider did not report a size.
 */
public final class SongFileMeta {

    public final long lastModified;
    public final long size;

    public SongFileMeta(long lastModified, long size) {
        this.lastModified = lastModified;
        this.size = size;
    }
}
