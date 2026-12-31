package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.Keep;
import androidx.annotation.Nullable;

import com.google.gson.JsonElement;

import java.util.ArrayList;

@Keep
public class OpenChordsSetList {
    // This gets the set from the folder object

    // Matches v1.1.0
    @Nullable
    private String id;
    @Nullable private String title;
    @Nullable private String notes;
    @Nullable private String eventDate;         // Not used by OpenSongApp
    @Nullable private ArrayList<OpenChordsSetListItem> items;
    @Nullable private ArrayList<OpenChordsSongStructureItem> structure;
    @Nullable private String lastUpdated;

    // Not used by OpenSongApp, but the server can send it.
    // Held as raw JSON so it is passed back untouched when we upload the folder
    @Nullable private JsonElement coverImage;

    @Nullable public String getId() {
        return id;
    }
    @Nullable public String getTitle() {
        return title;
    }
    @Nullable public String getNotes() {
        return notes;
    }
    @Nullable public String getEventDate() {
        return eventDate;
    }
    @Nullable public ArrayList<OpenChordsSetListItem> getItems() {
        return items;
    }
    @Nullable public String getLastUpdated() {
        return lastUpdated;
    }
    @Nullable public ArrayList<OpenChordsSongStructureItem> getStructure() {
        return structure;
    }
    @Nullable public JsonElement getCoverImage() {
        return coverImage;
    }

    public void setId(@Nullable String id) {
        this.id = id;
    }
    public void setTitle(@Nullable String title) {
        this.title = title;
    }
    public void setNotes(@Nullable String notes) {
        this.notes = notes;
    }
    public void setEventDate(@Nullable String eventDate) {
        this.eventDate = eventDate;
    }
    public void setItems(@Nullable ArrayList<OpenChordsSetListItem> items) {
        this.items = items;
    }
    public void setLastUpdated(@Nullable String lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
    public void setStructure(@Nullable ArrayList<OpenChordsSongStructureItem> structure) {
        this.structure = structure;
    }
    public void setCoverImage(@Nullable JsonElement coverImage) {
        this.coverImage = coverImage;
    }
}