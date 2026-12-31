package com.garethevans.church.opensongtablet.setprocessing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SetCapoTest {

    @Test
    public void emptySetCapoDoesNotReplaceTheSongCapo() {
        assertEquals("2", SetCapo.capoForDisplay("2", ""));
        assertEquals("2", SetCapo.capoForDisplay("", "2"));
        assertEquals("2", SetCapo.capoForDisplay(null, "2"));
        assertEquals("", SetCapo.capoForDisplay("", ""));
        assertEquals("", SetCapo.capoForDisplay("0", ""));
    }

    @Test
    public void cacheWithoutTheSongCapoMustBeRebuilt() {
        String withCapo = "<song><key>D</key><capo print=\"false\">2</capo><lyrics>.G</lyrics></song>";
        String withoutCapo = "<song><key>D</key><capo print=\"\"></capo><lyrics>.G</lyrics></song>";
        assertEquals("2", SetCapo.storedCapo(withCapo));
        assertTrue(SetCapo.cacheKeepsCapo(withCapo, "2"));
        assertFalse(SetCapo.cacheKeepsCapo(withoutCapo, "2"));
        assertTrue(SetCapo.cacheKeepsCapo(withoutCapo, ""));
    }
}
