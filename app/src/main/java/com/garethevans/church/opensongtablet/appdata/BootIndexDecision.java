package com.garethevans.church.opensongtablet.appdata;

/**
 * Startup indexing choice.
 * A second boot check must not replace an already chosen quick index with a full index.
 */
public final class BootIndexDecision {

    private BootIndexDecision() {}

    public static boolean shouldOfferIndexDialog(boolean bootAlreadyStarted,
                                                 boolean showUpdateInfo,
                                                 boolean indexSkipAllowed) {
        return !bootAlreadyStarted && !showUpdateInfo && indexSkipAllowed;
    }

    public static boolean shouldForceFullIndex(boolean bootAlreadyStarted,
                                               boolean showUpdateInfo,
                                               boolean indexSkipAllowed) {
        return !bootAlreadyStarted && (showUpdateInfo || !indexSkipAllowed);
    }
}
