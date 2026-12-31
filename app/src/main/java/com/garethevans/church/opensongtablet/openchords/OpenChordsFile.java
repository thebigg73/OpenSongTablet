package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.Keep;
import androidx.annotation.Nullable;

@Keep
public class OpenChordsFile {

    // Matches 1.1.0
    @Nullable
    private String id;
    private String mimeType;    // [ image/jpeg, image/png, image/heic, application/pdf ]
    private String lastUpdated;

    // The getters
    @Nullable public String getId() {
        return id;
    }
    @Nullable public String getMimeType() {
        return mimeType;
    }
    @Nullable public String getLastUpdated() {
        return lastUpdated;
    }

    // The setters
    public void setId(@Nullable String id) {
        this.id = id;
    }
    public void setMimeType(@Nullable String mimeType) {
        this.mimeType = mimeType;
    }
    public void setLastUpdated(@Nullable String lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

}
