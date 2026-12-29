package com.garethevans.church.opensongtablet.pdf.chart;

/**
 * Result of parsing a chord chart from positioned text.
 */
public class ChordChartSong {
    public String title = "";
    public String author = "";
    public String key = "";
    public String tempo = "";
    public String timeSig = "";
    public String copyright = "";
    public String ccli = "";
    public String lyrics = "";
    public boolean usable;

    public boolean hasLyrics() {
        return lyrics != null && lyrics.trim().length() > 0;
    }
}
