package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.Keep;
import androidx.annotation.Nullable;

@Keep
public class OpenChordsSetListItem {

    // This lists the items in the setlist

    // Matches 1.1.0
    @Nullable private String id;
    @Nullable private String title;
    @Nullable private String type;    // song: a song of the folder (songItem). divider: a heading between songs (title, color). slide: a text page, e.g. an announcement (title, notes).
    @Nullable private OpenChordsSetListSongItem songItem;
    @Nullable private OpenChordsSong song;
    @Nullable private String notes;
    @Nullable private String color;             // Not used by OpenSongApp
    @Nullable private String customData;        // Not used by OpenSongApp - App-specific data as a JSON string; other apps ignore it (and may not keep it). JustChords: {"alignment":"leading"} for dividers shown as a left-aligned section label.
    @Nullable private String lastUpdated;

    @Nullable public String getId() {
        return id;
    }
    @Nullable public String getTitle() {
        return title;
    }
    @Nullable public String getType() {
        return type;
    }
    @Nullable public OpenChordsSetListSongItem getSongItem() {
        return songItem;
    }
    @Nullable public OpenChordsSong getSong() {
        return song;
    }
    @Nullable public String getNotes() {
        return notes;
    }
    @Nullable public String getColor() {
        return color;
    }
    @Nullable public String getCustomData() {
        return customData;
    }
    @Nullable public String getLastUpdated() {
        return lastUpdated;
    }

    public void setId(@Nullable String id) {
        this.id = id;
    }
    public void setTitle(@Nullable String title) {
        this.title = title;
    }
    public void setType(@Nullable String type) {
        this.type = type;
    }
    public void setSongItem(@Nullable OpenChordsSetListSongItem songItem) {
        this.songItem = songItem;
    }
    public void setSong(@Nullable OpenChordsSong song) {
        this.song = song;
    }
    public void setNotes(@Nullable String notes) {
        this.notes = notes;
    }
    public void setColor(@Nullable String color) {
        this.color = color;
    }
    public void setCustomData(@Nullable String customData) {
        this.customData = customData;
    }
    public void setLastUpdated(@Nullable String lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
}
