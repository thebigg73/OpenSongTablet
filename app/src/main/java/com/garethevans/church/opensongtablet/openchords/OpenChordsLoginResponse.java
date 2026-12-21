package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.Keep;

@Keep
public class OpenChordsLoginResponse {
    private String token;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }
}
