package com.garethevans.church.opensongtablet;

import android.content.ComponentName;
import android.content.Context;

/**
 * Component names must use the Java namespace, not the runtime applicationId.
 * getPackageName() returns the applicationId, which can differ from the package
 * that holds activity and alias classes.
 */
public final class AppComponents {

    private AppComponents() {
    }

    public static ComponentName youtubeShareAlias(Context context) {
        return new ComponentName(
                context.getPackageName(),
                MainActivity.class.getPackage().getName() + ".YouTubeShareAlias");
    }
}
