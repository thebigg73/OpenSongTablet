package com.garethevans.church.opensongtablet.sqlite;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SongIndexSchemaTest {

    @Test
    public void upgradeFromVersion11AddsFingerprintColumnsWithoutDroppingSongs() {
        String[] statements = SongIndexSchema.upgradeStatements(11);
        assertEquals(2, statements.length);
        assertTrue(statements[0].contains("ADD COLUMN " + SQLite.COLUMN_FILE_LAST_MODIFIED));
        assertTrue(statements[1].contains("ADD COLUMN " + SQLite.COLUMN_FILE_SIZE));
        for (String statement : statements) {
            assertFalseDrop(statement);
        }
    }

    @Test
    public void upgradeFromCurrentVersionDoesNothing() {
        assertEquals(0, SongIndexSchema.upgradeStatements(SongIndexSchema.DATABASE_VERSION).length);
    }

    @Test
    public void createTableIncludesFingerprintColumns() {
        assertTrue(SQLite.CREATE_TABLE.contains(SQLite.COLUMN_FILE_LAST_MODIFIED));
        assertTrue(SQLite.CREATE_TABLE.contains(SQLite.COLUMN_FILE_SIZE));
        assertTrue(SQLite.CREATE_TABLE.contains(SQLite.COLUMN_LYRICS));
    }

    private static void assertFalseDrop(String statement) {
        assertTrue(statement.startsWith("ALTER TABLE"));
        assertTrue(!statement.toUpperCase().contains("DROP"));
    }
}
