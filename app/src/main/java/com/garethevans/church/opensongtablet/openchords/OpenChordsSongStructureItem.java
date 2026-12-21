package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.Keep;
import androidx.annotation.Nullable;

@Keep
public class OpenChordsSongStructureItem {

    // This contains information about the song structure (Presentation order)
    // Matches OpenChords API v1.0.7 (SongStructureItem)

    private String instructionBefore;   // Unlikely to use in OpenSongApp
    private String instructionAfter;    // Unlikely to use in OpenSongApp
    private String sectionName;         // This will be like 'Verse 1'

    // Not used by OpenSongApp, but the server can send it.
    // We keep it so it isn't lost when we upload the folder back to the server
    @Nullable private Integer transposeSteps;

    public String getInstructionBefore() {
        return instructionBefore;
    }
    public String getInstructionAfter() {
        return instructionAfter;
    }
    public String getSectionName() {
        return sectionName;
    }
    @Nullable public Integer getTransposeSteps() {
        return transposeSteps;
    }
    public void setInstructionBefore(String instructionBefore) {
        this.instructionBefore = instructionBefore;
    }
    public void setInstructionAfter(String instructionAfter) {
        this.instructionAfter = instructionAfter;
    }
    public void setSectionName(String sectionName) {
        this.sectionName = sectionName;
    }
    public void setTransposeSteps(@Nullable Integer transposeSteps) {
        this.transposeSteps = transposeSteps;
    }
}