package com.garethevans.church.opensongtablet.sqlite;

/**
 * Schema helpers for the song index database.
 * Version 12 adds per-file modified time and size so a quick index can skip unchanged files.
 * Existing rows keep their song data; the new columns start empty and are filled on the next index.
 */
public final class SongIndexSchema {

    public static final int DATABASE_VERSION = 12;
    public static final int VERSION_WITH_FILE_FINGERPRINT = 12;

    private SongIndexSchema() {}

    public static String[] upgradeStatements(int oldVersion) {
        if (oldVersion < VERSION_WITH_FILE_FINGERPRINT) {
            return new String[] {
                    "ALTER TABLE " + SQLite.TABLE_NAME + " ADD COLUMN " + SQLite.COLUMN_FILE_LAST_MODIFIED + " INTEGER",
                    "ALTER TABLE " + SQLite.TABLE_NAME + " ADD COLUMN " + SQLite.COLUMN_FILE_SIZE + " INTEGER"
            };
        }
        return new String[0];
    }
}
