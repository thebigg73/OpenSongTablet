package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.Keep;

@Keep
public class OpenChordsConflictItemObject {
    private String date;
    private String action;
    private String item;

    public String getDate() {
        return date;
    }
    public String getAction() {
        return action;
    }
    public String getItem() {
        return item;
    }

    public void setDate(String date) {
        this.date = date;
    }
    public void setAction(String action) {
        this.action = action;
    }
    public void setItem(String item) {
        this.item = item;
    }
}
