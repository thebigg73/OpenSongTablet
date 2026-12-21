package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.Keep;
import androidx.annotation.Nullable;

import java.util.ArrayList;

@Keep
public class OpenChordsSetListSongItem {

    // This holds the basic information required for a song in the set list

    // Matches v1.0.7 (SetlistSongItem)
    @Nullable private String songId;
    //@Nullable private Integer capo;
    @Nullable private String transpose;

    // Not used by OpenSongApp, but the server can send it.
    // We keep it so it isn't lost when we upload the folder back to the server
    @Nullable private ArrayList<OpenChordsSongStructureItem> structure;

    @Nullable public String getSongId() {
        return songId;
    }
    /*@Nullable public Integer getCapo() {
        return capo;
    }*/
    @Nullable public String getTranspose() {
        return transpose;
    }
    @Nullable public ArrayList<OpenChordsSongStructureItem> getStructure() {
        return structure;
    }

    public void setSongId(@Nullable String songId) {
        this.songId = songId;
    }
    //public void setCapo(@Nullable Integer capo) {
    //    this.capo = capo;
    //}
    public void setTranspose(@Nullable String transpose) {
        this.transpose = transpose;
    }
    public void setStructure(@Nullable ArrayList<OpenChordsSongStructureItem> structure) {
        this.structure = structure;
    }
}