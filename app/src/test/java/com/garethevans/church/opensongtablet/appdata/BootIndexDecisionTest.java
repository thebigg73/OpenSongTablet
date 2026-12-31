package com.garethevans.church.opensongtablet.appdata;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BootIndexDecisionTest {

    @Test
    public void firstStartOffersTheIndexDialogWhenSkipIsAllowed() {
        assertTrue(BootIndexDecision.shouldOfferIndexDialog(false, false, true));
        assertFalse(BootIndexDecision.shouldForceFullIndex(false, false, true));
    }

    @Test
    public void missingPreviousIndexStillForcesAFullIndex() {
        assertTrue(BootIndexDecision.shouldForceFullIndex(false, false, false));
        assertFalse(BootIndexDecision.shouldOfferIndexDialog(false, false, false));
    }

    @Test
    public void appUpdateStillForcesAFullIndex() {
        assertTrue(BootIndexDecision.shouldForceFullIndex(false, true, true));
    }

    @Test
    public void secondBootCheckDoesNotForceAFullIndexAfterQuickIndexStarted() {
        // The quick index clears indexSkipAllowed. A repeated startup check must not
        // treat that as "index never completed" and start a full index.
        assertFalse(BootIndexDecision.shouldForceFullIndex(true, false, false));
        assertFalse(BootIndexDecision.shouldOfferIndexDialog(true, false, false));
    }
}
