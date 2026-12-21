package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.Keep;

import java.util.ArrayList;

@Keep
public class OpenChordsConflictCheck {

    // Gson leaves this null if the saved json file is empty or missing the list,
    // so the getter always makes sure we have a list (and keeps hold of it)
    private ArrayList<OpenChordsConflictObject> conflictObjects;

    public ArrayList<OpenChordsConflictObject> getConflictObjects() {
        if (conflictObjects == null) {
            conflictObjects = new ArrayList<>();
        }
        return conflictObjects;
    }

    public void setConflictObjects(ArrayList<OpenChordsConflictObject> conflictObjects) {
        this.conflictObjects = conflictObjects == null ? new ArrayList<>() : conflictObjects;
    }

    // The original (misspelled) name is kept so existing code still compiles
    public void setConflictObects(ArrayList<OpenChordsConflictObject> conflictObjects) {
        setConflictObjects(conflictObjects);
    }
}