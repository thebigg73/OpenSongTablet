package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.Keep;
import androidx.annotation.Nullable;

@Keep
public class OpenChordsSongMetaDataItem {

    // This contains metadata for a link attached to a song
    // Matches OpenChords API v1.0.7 (SongMetadataItem): a simple key/value pair
    // Currently supported keys: youtubeUrl, audioUrl, spotifyId
    // Only used if they are web based (don't match local files)
    //
    // The JSON sent to/received from the server is exactly: {"key":"youtubeUrl","value":"https://..."}
    // Gson only uses the two fields below. The convenience methods further down are NOT serialised,
    // so existing code that calls getYoutubeUrl() etc. keeps working and now reads real server data.

    public static final String KEY_YOUTUBE = "youtubeUrl";  // Matched to linkyoutube
    public static final String KEY_AUDIO = "audioUrl";      // Matched to linkaudio
    public static final String KEY_SPOTIFY = "spotifyId";   // Matched to linkother

    @Nullable private String key;
    @Nullable private String value;

    // The real getters and setters
    @Nullable public String getKey() {
        return key;
    }
    @Nullable public String getValue() {
        return value;
    }
    public void setKey(@Nullable String key) {
        this.key = key;
    }
    public void setValue(@Nullable String value) {
        this.value = value;
    }

    // Convenience getters.  These only return a value if this item is of that type
    @Nullable public String getYoutubeUrl() {
        return KEY_YOUTUBE.equals(key) ? value : null;
    }
    @Nullable public String getAudioUrl() {
        return KEY_AUDIO.equals(key) ? value : null;
    }
    @Nullable public String getSpotifyId() {
        return KEY_SPOTIFY.equals(key) ? value : null;
    }

    // Convenience setters.  These turn this item into an item of that type
    public void setYoutubeUrl(@Nullable String youtubeUrl) {
        this.key = KEY_YOUTUBE;
        this.value = youtubeUrl;
    }
    public void setAudioUrl(@Nullable String audioUrl) {
        this.key = KEY_AUDIO;
        this.value = audioUrl;
    }
    public void setSpotifyId(@Nullable String spotifyId) {
        this.key = KEY_SPOTIFY;
        this.value = spotifyId;
    }
}
