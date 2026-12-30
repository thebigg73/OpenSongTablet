package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ConvertChoPro {

    private final String TAG = "ConvertChoPro";
    private final Context c;
    private final MainActivityInterface mainActivityInterface;

    // Declare the variables;
    private String title;
    private String author;
    private String key;
    private String copyright;
    private String ccli;
    private String tempo;
    private String time_sig;
    private String duration;
    private String lyrics;
    private String oldSongFileName;
    private String newSongFileName;
    private String songSubFolder;
    private String[] lines;
    private StringBuilder parsedLines;

    public ConvertChoPro(Context c) {
        this.c = c;
        mainActivityInterface = (MainActivityInterface) c;
    }

    public Song convertChoProToOpenSong(Song thisSong, String filecontent) {
        lyrics = parseLyrics(filecontent);
        return setValues(thisSong);
    }

    private String parseLyrics(String lyrics) {
        initialiseTheVariables();

        // Fix line breaks and slashes
        lyrics = mainActivityInterface.getProcessSong().fixLineBreaksAndSlashes(lyrics);

        // Make tag lines common
        lyrics = makeTagsCommon(lyrics);

        // Fix content we recognise
        lyrics = fixRecognisedContent(lyrics);

        // Now that we have the basics in place, we will go back through the song and extract headings
        // We have to do this separately as [] were previously identifying chords, not tags.
        // Chords have now been extracted to chord lines
        lyrics = removeOtherTags(lyrics);

        // Get rid of multilple line breaks (max of 3 together)
        lyrics = getRidOfExtraLines(lyrics);

        // Add spaces to beginnings of lines that aren't comments, chords or tags
        lyrics = addSpacesToLines(lyrics);

        return lyrics;
    }

    private Song setValues(Song thisSong) {
        thisSong.setFilename(newSongFileName);
        thisSong.setTitle(title);
        thisSong.setAuthor(author);
        thisSong.setCopyright(copyright);
        thisSong.setKey(key);
        thisSong.setTimesig(time_sig);
        thisSong.setCcli(ccli);
        thisSong.setLyrics(lyrics);
        return thisSong;
    }

    public Song convertTextToTags(Uri uri, Song thisSong) {
        initialiseTheVariables();

        lyrics = parseLyrics(thisSong.getLyrics());

        // If we received a null uri, we just want the content processed, so ignore some stuff
        if (uri==null) {
            newSongFileName = title;
        } else {
            // Get the filename and subfolder (if any) that the original song was in by parsing the uri
            oldSongFileName = getOldSongFileName(uri);
            songSubFolder = getSongFolderLocation(uri, oldSongFileName);

            // Prepare the new song filename
            newSongFileName = getNewSongFileName(uri, title);

            // Set the correct values
            setCorrectXMLValues(thisSong);

            // Now prepare the new songXML file
            String newXML = mainActivityInterface.getProcessSong().getXML(thisSong);

            // Get a unique uri for the new song
            Uri newUri = getNewSongUri(songSubFolder, newSongFileName);

            // Now write the modified song as long as it isn't an import in progress (from Variations/_cache)
            // And as long as it isn't a PDF file
            if (!songSubFolder.contains("Variations/_cache") &&
                    thisSong.getFilename()!=null &&
                    !thisSong.getFilename().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                writeTheImprovedSong(thisSong, oldSongFileName, newSongFileName, songSubFolder, newUri, uri, newXML);
            }
        }
        return setValues(thisSong);
    }

    private void initialiseTheVariables() {
        title = "";
        author = "";
        key = "";
        copyright = "";
        ccli = "";
        tempo = "";
        time_sig = "";
        duration = "";
        oldSongFileName = "";
        newSongFileName = "";
        songSubFolder = "";
        lines = null;
        parsedLines = new StringBuilder();
    }

    public String makeTagsCommon(String s) {
        s = s.replace("{ns", "{new_song");
        s = s.replace("{title :", "{title:");
        s = s.replace("{Title:", "{title:");
        s = s.replace("{t:", "{title:");
        s = s.replace("{t :", "{title:");
        s = s.replace("{T:", "{title:");
        s = s.replace("{subtitle :", "{subtitle:");
        s = s.replace("{Subtitle:", "{subtitle:");
        s = s.replace("{St:", "{subtitle:");
        s = s.replace("{st:", "{subtitle:");
        s = s.replace("{st :", "{subtitle:");
        s = s.replace("{su:", "{subtitle:");
        s = s.replace("{su :", "{subtitle:");
        s = s.replace("{comments :", "{comments:");
        s = s.replace("{duration :","{duration:");
        s = s.replace("{c:", "{comments:");
        s = s.replace("{c :", "{comments:");
        s = s.replace("{sot", "{start_of_tab");
        s = s.replace("{sob", "{start_of_bridge");
        s = s.replace("{sov", "{start_of_verse");
        s = s.replace("{eot", "{end_of_tab");
        s = s.replace("{eob", "{end_of_bridge");
        s = s.replace("{eov", "{end_of_verse");
        s = s.replace("{soc", "{start_of_chorus");
        s = s.replace("{eoc", "{end_of_chorus");
        s = s.replace("{comment_italic :", "{comments:");
        s = s.replace("{ci:", "{comments:");
        s = s.replace("{ci :", "{comments:");
        s = s.replace("{textfont :", "{textfont:");
        s = s.replace("{textsize :", "{textsize:");
        s = s.replace("{chordfont :", "{chordfont:");
        s = s.replace("{chordsize :", "{chordsize:");
        s = s.replace("{ng", "{nogrid");
        s = s.replace("{g}", "{grid}");
        s = s.replace("{d:", "{define:");
        s = s.replace("{titles :", "{titles:");
        s = s.replace("{npp", "{new_physical_page");
        s = s.replace("{np", "{new_page");
        s = s.replace("{columns :", "{columns:");
        s = s.replace("{col:", "{columns:");
        s = s.replace("{col :", "{columns:");
        s = s.replace("{column_break :", "{column_break:");
        s = s.replace("{colb:", "{column_break:");
        s = s.replace("{colb :", "{column_break:");
        s = s.replace("{pagetype :", "{pagetype:");
        return s;
    }

    // Convert recognised ChordPro lines into OpenSong fields
    private String fixRecognisedContent(String l) {
        // Break the filecontents into lines
        lines = l.split("\n");

        // This will be the new lyrics lines
        parsedLines = new StringBuilder();
        for (String line : lines) {
            // Get rid of any extra whitespace
            line = line.trim();

            // IV - SongSelect chordpro files end with a CCLI info block. The english start is 'CCLI Song # ....'.
            // IV - It is localised with most starting 'CCLI ' (following space is important as onsong files may have CCLI:)
            // IV - When we find an info block, stop adding lines as we are at the end of the lyrics
            if (line.startsWith("CCLI ") || line.startsWith("Número de la canción CCLI") || line.startsWith("Música CCLI")) {break;}

            // Remove directive lines we don't need
            line = removeObsolete(line);

            if (line.contains("{title:")) {
                // Extract the title and empty the line (don't need to keep it)
                title = removeTags(line, "{title:");
                line = "";

            } else if (line.contains("{artist:")) {
                // Extract the author and empty the line (don't need to keep it)
                author = removeTags(line, "{artist:");
                line = "";

            } else if (line.contains("{copyright:")) {
                // Extract the copyright and empty the line (don't need to keep it)
                // IV - Replace use of " |" or ";" as copyright holder separator with ,
                copyright = removeTags(line, "{copyright:").replace(" |",",").replace(";",",");
                line = "";

            } else if (line.contains("{subtitle:")) {
                // Extract the subtitles.  Add it back as a comment line
                String subtitle = removeTags(line, "{subtitle:");
                if (author.isEmpty()) {
                    author = subtitle;
                }
                if (copyright.isEmpty()) {
                    copyright = subtitle;
                }
                line = ";" + subtitle;

            } else if (line.contains("{ccli:")) {
                // Extract the ccli (not really a chordpro tag, but works for songselect and worship together
                ccli = removeTags(line, "{ccli:");
                line = "";

            } else if (line.contains("{duration:")) {
                duration = removeTags(line, "{duration:");
                int secs = 0;
                if (duration.contains(":")) {
                    String[] split = duration.split(":");
                    if (split.length>1) {
                        int mins = 0;
                        String minsString = split[0].replaceAll("\\D","");
                        String secsString = split[1].replaceAll("\\D","");
                        if (!minsString.isEmpty()) {
                            mins = Integer.parseInt(minsString);
                        }
                        if (!secsString.isEmpty()) {
                            secs = Integer.parseInt(secsString);
                        }
                        secs = (mins * 60) + secs;
                    }
                } else if (!duration.replaceAll("\\D","").isEmpty()) {
                    secs = Integer.parseInt(duration.replaceAll("\\D",""));
                }
                if (secs!=0) {
                    duration = String.valueOf(secs);
                }
                line = "";

            } else if (line.contains("{key:")) {
                // Extract the key
                key = removeTags(line, "{key:");
                // Key may be from import of a Solfege SongSelect song, transpose any Solfege key just in case
                final String[] fromSongSelectSolfege =  "LA SI DO RE MI FA SOL".split(" ");
                final String[] toStandard =  "A B C D E F G".split(" ");
                for (int z = 0; z < fromSongSelectSolfege.length; z++) key = key.replace(fromSongSelectSolfege[z], toStandard[z]);
                // Check the key is a Standard key - if not set no key
                int index = -1;
                List<String> key_choice = Arrays.asList(c.getResources().getStringArray(R.array.key_choice));
                for (int w = 0; w < key_choice.size();w++) {
                    if (key.equals(key_choice.get(w))) {
                        index = w;
                    }
                }
                if (index == -1) {
                    key = "";
                }
                line = "";

            } else if (line.contains("{tempo:")) {
                // Extract the tempo
                tempo = removeTags(line, "{tempo:");
                line = "";

            } else if (line.contains("{time:")) {
                // Extract the timesig
                time_sig = removeTags(line, "{time:");
                line = "";

            } else if (line.startsWith("#")) {
                // Change lines that start with # into comment lines
                line = line.replaceFirst("#", ";");

            } else if (line.contains("{comments:") || line.contains("{comment:")) {
                // Change comment lines
                line = ";" + removeTags(line, "{comments:");
                line = ";" + removeTags(line, "{comment:");
            }

            // Get rid of GuitarTapp text
            if (line.contains("GuitarTapp")) {
                line = getRidOfGuitarTapp(line);
            }

            // Fix guitar tab so it fits OpenSongApp formatting ;e |
            line = tryToFixTabLine(line);

            if (line.startsWith(";;")) {
                line = line.replace(";;", ";");
            }

            // Now split lines with chords in them into two lines of chords then lyrics
            line = extractChordLines(line);

            parsedLines.append(line).append("\n");
        }
        return parsedLines.toString();
    }

    public String removeObsolete(String s) {
        // IV - Added removal of SongSelect license and footer tag
        if (s.contains("{new_song")
                || s.contains("{ccli_license")
                || s.contains("{footer")
                || s.contains("{inline")
                || s.contains("{define")
                || s.contains("{textfont")
                || s.contains("{textsize")
                || s.contains("{chordfont")
                || s.contains("{chordsize")
                || s.contains("{nogrid")
                || s.contains("{grid")
                || s.contains("{titles")
                || s.contains("{new_physical_page")
                || s.contains("{new_page")
                || s.contains("{columns")
                || s.contains("{column_break")
                || s.contains("{pagetype")) {
            s = "";
        }
        if (s.startsWith("&") && s.contains(":") && s.indexOf(":") < 10) {
            // Remove colour tags (mostly onsong stuff)
            while (s.contains("&") && s.contains(":") && s.indexOf("&") < s.indexOf(":")) {
                String bittoremove = s.substring(s.indexOf("&"), s.indexOf(":") + 1);
                s = s.replace(bittoremove, "");
            }
        }
        s = s.replace(">gray:", "");

        return s;
    }

    public String removeTags(String s, String tagstart) {
        s = s.replace(tagstart, "");
        s = s.replace("}", "");
        s = s.trim();
        return s;
    }

    public String tryToFixTabLine(String l) {
        if (mainActivityInterface.getProcessSong().looksLikeGuitarTab(l)) {
            // This is a tab
            l = mainActivityInterface.getProcessSong().fixGuitarTabLine(l);
        }
        return l;
    }

    public String extractChordLines(String s) {
        // IV - ChordPro, by design, requires processing to improve layout when presented in chords over lyrics format
        // IV - OpenSongApp adopts a SongSelect-ish approach to layout below
        // IV - As a result, a SongSelect extract will have an OpenSong layout close to that of a SongSelect chord sheet (Yeah!)
        // IV - All ChordPro files will get this layout - our layout may or may not be liked!

        StringBuilder tempchordline = new StringBuilder();
        StringBuilder templyricline = new StringBuilder();
        if (!s.startsWith("#") && !s.startsWith(";") && !s.startsWith("{")) {
            int spos;
            // IV - We need one [ for  processing of lines with no chords
            s = s + "[";

            // IV - Append  lyrics before [
            spos = s.indexOf("[");
            templyricline = templyricline.append(s.substring(0,spos));

            s = s.substring(spos);

            // Look for [ and ] signifying a chord
            while (s.contains("[") && s.contains("]")) {
                // IV - Make lines the same length
                for (int z = tempchordline.length(); z < (templyricline.length()); z++) tempchordline.append(" ");
                for (int z = templyricline.length(); z < (tempchordline.length()); z++) templyricline.append(" ");

                boolean chordStartsOverSpace = s.substring(s.indexOf("]")).startsWith("] ");

                // IV - Ensure spacing between sections
                if (tempchordline.length() > 0) {
                    // IV - If we are at a space in the lyrics, make sure there is a double space or equivalent before the following chord
                    while ((templyricline.toString().endsWith(" ") || chordStartsOverSpace) &&
                            (!(tempchordline.toString().endsWith("  ") || tempchordline.toString().endsWith("| ") || tempchordline.toString().endsWith(": ")))) {
                        tempchordline = tempchordline.append(" ");
                        templyricline = templyricline.append(" ");
                    }

                    // IV - Make sure there is a space before a chord over a space
                    if (chordStartsOverSpace && !templyricline.toString().endsWith(" ")) {
                        tempchordline = tempchordline.append(" ");
                        templyricline = templyricline.append(" ");
                    }
                }

                // Add the chord to the tempchordline
                spos = s.indexOf("]");
                tempchordline = tempchordline.append(s.substring(1,spos));

                boolean chordSeparator = (s.substring(1,2).matches("[|:]"));

                // IV - Consider lyric spacing
                // IV - chord starting over a space -> over all spaces with 1 following space
                // IV - chord starting over a lyric part and also over a space' -> over starting lyric part and spaces with 2 following spaces
                // IV - Spaces are inserted when needed

                s = s.substring(spos + 1);

                while (s.contains(" ") && s.indexOf(" ") < s.indexOf("[") && s.indexOf(" ") < (spos - 1)) {
                    // IV - Add a space after the last space found - is this space is under the chord it is considered on the next loop
                    // IV - This intentionally ensures 1 lyric space following the chord
                    s = s.replaceFirst(" ", "¦");
                    if (!s.contains("¦ ")) {
                        s = s.replace("¦", "¬ ");
                    } else {
                        s = s.replace("¦", "¬");
                    }
                }

                // IV - Ensure there are 2 lyric spaces following a chord starting over a space
                if (chordStartsOverSpace && !chordSeparator && !(s.contains("¬  "))) {
                    s = s.replaceFirst("¬", "¬¬");
                }

                s = s.replace("¬", " ");

                // IV - Append lyrics before [
                spos = s.indexOf("[");
                templyricline = templyricline.append(s.substring(0, spos));

                s = s.substring(spos);
            }

            // IV - Return lines end trimmed which keeps any intended leading spaces
            if (tempchordline.toString().trim().isEmpty()) {
                return (" " + templyricline).replaceAll("\\s+$", "");
            } else {
                if (templyricline.toString().trim().isEmpty()) {
                    return ("." + tempchordline).replaceAll("\\s+$", "");
                } else {
                    return ("." + tempchordline).replaceAll("\\s+$", "") + "\n" + (" " + templyricline).replaceAll("\\s+$", "");
                }
            }
        }
        // IV - Return line end trimmed which keeps any intended leading spaces
        return s.replaceAll("\\s+$", "");
    }

    public boolean containsRtlCharacters(String text) {
        if (text == null || text.isEmpty()) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            // Check Unicode ranges for Hebrew (\u0590-\u05FF) and Arabic (\u0600-\u06FF)
            if ((c >= '\u0590' && c <= '\u05FF') || (c >= '\u0600' && c <= '\u06FF')) {
                return true;
            }
        }
        return false;
    }

    public String convertRtlChordProToOpenSong(String s) {
        if (s == null || s.trim().isEmpty()) {
            return s;
        }

        // If it doesn't contain chords or tags, fallback safely
        if (!s.contains("[")) {
            return " " + s;
        }

        // Tokenize the line into pairs of [Chord] + Text chunks
        // e.g., "[Bm]סתיו ברחובות [G]עובר" -> pairs
        java.util.List<ChordTextPair> pairs = new java.util.ArrayList<>();

        // Handle any leading text before the first chord
        int firstBrace = s.indexOf("[");
        String leadingText = "";
        if (firstBrace > 0) {
            leadingText = s.substring(0, firstBrace);
            s = s.substring(firstBrace);
        }

        // Parse out [Chord] and the following lyric chunk until the next [
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\[([^\\]]+)\\]([^\\[]*)").matcher(s);
        while (matcher.find()) {
            String chord = matcher.group(1);
            String text = matcher.group(2);
            pairs.add(new ChordTextPair(chord, text));
        }

        // Reverse the pairs so that the rightmost Hebrew text chunk + its chord
        // maps to OpenSong's starting column on the left edge.
        java.util.Collections.reverse(pairs);

        // Reassemble into standard ChordPro format with reversed order
        StringBuilder reordered = new StringBuilder(leadingText);
        for (int i = 0; i < pairs.size(); i++) {
            ChordTextPair pair = pairs.get(i);
            reordered.append("[").append(pair.chord).append("]").append(pair.text);
            // Add a space between tokens if it makes sense for readability
            if (i < pairs.size() - 1 && !pair.text.endsWith(" ")) {
                reordered.append(" ");
            }
        }

        // Now pass the cleanly reordered string right into your standard LTR extraction engine!
        return extractChordLines(reordered.toString());
    }

    // Simple helper holder class for tokens
    private static class ChordTextPair {
        String chord;
        String text;
        ChordTextPair(String chord, String text) {
            this.chord = chord;
            this.text = text;
        }
    }

    public String removeOtherTags(String l) {
        // Break it apart again
        lines = l.split("\n");
        parsedLines = new StringBuilder();

        for (String line : lines) {
            // If line is just empty spaces, clear them
            if (!line.isEmpty() && line.trim().isEmpty()) {
                line = "";
            }

            // Try to guess tags used
            if (!line.isEmpty()) {
                line = guessTags(line);
            }

            //Removes comment tags in front of heading identifier [
            line = fixHeadings(line);

            // Replace start_of tags with OpenSong format
            line = convertChordProDirectiveIntoOpenSongHeading(line);
            line = mainActivityInterface.getProcessSong().simplifySectionHeading(line);

            // Remove inline
            line = removeInline(line);

            // Remove {start_of and {end_of tags for choruses, verses, bridges, etc.
            line = removeStartOfEndOfTags(line);

            parsedLines.append(line).append("\n");
        }

        return parsedLines.toString();
    }

    public String getRidOfExtraLines(String s) {
        // Get rid of double/triple line breaks
        // Fix spaces between line breaks
        s = s.replace("; ", ";");
        s = s.replace(";\n", "\n");
        s = s.replace("\n \n", "\n\n");

        while (s.contains("\n\n\n")) {
            s = s.replace("\n\n\n", "\n\n");
        }

        while (s.contains(";\n\n;")) {
            s = s.replace(";\n\n;", ";\n");
        }

        while (s.contains("]\n[]\n")) {
            s = s.replace("]\n[]\n", "]\n");
        }
        while (s.contains("]\n\n[]\n")) {
            s = s.replace("]\n\n[]\n", "]\n");
        }

        while (s.contains("[]\n[")) {
            s = s.replace("[]\n[", "[");
        }

        while (s.contains("[]\n\n[")) {
            s = s.replace("[]\n\n[", "\n[");
        }

        // IV - Trim and remove any trailing [] empty section
        s = s.trim().replaceAll("\n\\Q[]\\E$","");

        return s;
    }

    public String addSpacesToLines(String s) {
        lines = s.split("\n");

        // Reset the parsed lines
        parsedLines = new StringBuilder();

        for (String line : lines) {
            line = line.trim();
            if (!line.startsWith("[") && !line.startsWith(".") && !line.startsWith(";") && !s.isEmpty()) {
                // Must be a lyric line, so add a space
                line = " " + line;
            }
            line = line + "\n";
            parsedLines.append(line);
        }

        return parsedLines.toString();
    }

    public Uri getNewSongUri(String songSubFolder, String nsf) {
        newSongFileName = nsf;
        Uri n = mainActivityInterface.getStorageAccess().getUriForItem("Songs", songSubFolder, newSongFileName);

        // Unless we are in a the Variations/_cache folder (when importing), we check that the file
        // doesn't already exist as we don't want to automatically overwrite an existing file
        // We try to append _ to the filename up to 5 times
        if (!songSubFolder.contains("Variation")) {
            int attempts = 0;
            while (mainActivityInterface.getStorageAccess().uriExists(n) && attempts<5) {
                newSongFileName = newSongFileName + "_";
                n = mainActivityInterface.getStorageAccess().getUriForItem("Songs", songSubFolder, newSongFileName);
                attempts += 1;
            }
        }
        if (!songSubFolder.contains("Variation")) {
            mainActivityInterface.getStorageAccess().updateFileActivityLog(TAG+" getNewSongUri Create Songs/"+songSubFolder+"/"+newSongFileName+" deleteOld=true");
            mainActivityInterface.getStorageAccess().lollipopCreateFileForOutputStream(true, n, null, "Songs", songSubFolder, newSongFileName);
        }
        return n;
    }

    String getOldSongFileName(Uri uri) {
        String fn = "_";
        if (uri != null && uri.getLastPathSegment() != null) {
            fn = uri.getLastPathSegment();
            // Since this is likely to be from a treeUri, look again (last bit after the final /)
            if (fn.contains("/")) {
                fn = fn.substring(fn.lastIndexOf("/"));
                fn = fn.replace("/", "");
            }
        }
        return fn;
    }

    String getNewSongFileName(Uri uri, String title) {
        String fn = uri.getLastPathSegment();
        if (fn == null) {
            fn = "";
        }
        // Since the file is likely a treeUri, get the last bit again
        if (fn.contains("/")) {
            fn = fn.substring(fn.lastIndexOf("/") + 1);
        }
        if (title != null && !title.isEmpty()) {
            fn = title;
        } else {
            // No title found, so use the filename and get rid of extensions
            fn = fn.replace(".pro", "");
            fn = fn.replace(".PRO", "");
            fn = fn.replace(".chopro", "");
            fn = fn.replace(".chordpro", "");
            fn = fn.replace(".CHOPRO", "");
            fn = fn.replace(".CHORDPRO", "");
            fn = fn.replace(".cho", "");
            fn = fn.replace(".CHO", "");
            fn = fn.replace(".crd", "");
            fn = fn.replace(".CRD", "");
            fn = fn.replace(".txt", "");
            fn = fn.replace(".TXT", "");
            fn = fn.replace(".onsong", "");
            fn = fn.replace(".ONSONG", "");
            fn = fn.replace(".usr", "");
            fn = fn.replace(".USR", "");
        }
        fn = mainActivityInterface.getProcessSong().fixLineBreaksAndSlashes(fn);
        fn = mainActivityInterface.getStorageAccess().safeFilename(fn);
        return fn;
    }

    String getSongFolderLocation(Uri uri, String oldSongFileName) {
        String sf = mainActivityInterface.getStorageAccess().getPartOfUri(uri);
        sf = sf.replace("OpenSong/Songs","");
        sf = sf.replace("OpenSong/", "");
        sf = sf.replace(oldSongFileName, "");
        sf = sf.replace("//", "/");
        if (sf.startsWith("/")) {
            sf = sf.replaceFirst("/", "");
        }
        if (sf.endsWith("/")) {
            sf = sf.substring(0, sf.lastIndexOf("/"));
        }

        if (sf.startsWith("Variation")) {
            sf = "../" + sf;
        }

        return sf;
    }

    void writeTheImprovedSong(Song thisSong, String oldSongFileName, String nsf,
                              String songSubFolder, Uri newUri, Uri oldUri, String newXML) {

        newSongFileName = nsf;
        // Only do this for songs that exist!
        if (oldSongFileName != null && !oldSongFileName.isEmpty() && newSongFileName != null && !newSongFileName.isEmpty()
                && oldUri != null && newUri != null && mainActivityInterface.getStorageAccess().uriExists(oldUri)) {
            mainActivityInterface.getStorageAccess().updateFileActivityLog(TAG+" writeTheImprovedSong Create Songs/"+songSubFolder+"/"+newSongFileName+" deleteOld=true");

            if (mainActivityInterface.getStorageAccess().writeFileFromString("Songs",songSubFolder,newSongFileName,newXML, false)) {
                // The new file was successfully written
                mainActivityInterface.getStorageAccess().updateFileActivityLog(TAG+" writeTheImprovedSong deleteFile "+oldUri);
                Log.d(TAG, "attempt to deletefile=" + mainActivityInterface.getStorageAccess().deleteFile(oldUri));

                // Remove old song from database
                mainActivityInterface.getSQLiteHelper().deleteSong(songSubFolder, oldSongFileName);
            }

            // Update the song filename
            thisSong.setFilename(newSongFileName);

            // Now change the database references
            if (songSubFolder == null || songSubFolder.isEmpty()) {
                songSubFolder = c.getString(R.string.mainfoldername);
            }

            if (!mainActivityInterface.getSQLiteHelper().songExists(songSubFolder, newSongFileName)) {
                mainActivityInterface.getSQLiteHelper().createSong(songSubFolder, newSongFileName);
            }

            // Write the song object (full details) back to the database;
            mainActivityInterface.getSQLiteHelper().updateSong(thisSong);

        }
    }

    private void setCorrectXMLValues(Song thisSong) {
        if (title==null || title.isEmpty()) {
            title = newSongFileName;
        }
        thisSong.setTitle(title.trim());
        thisSong.setAuthor(author.trim());
        thisSong.setCopyright(copyright.trim());
        thisSong.setTempo(tempo.trim());
        thisSong.setAutoscrolllength(duration.trim());
        thisSong.setTimesig(time_sig.trim());
        thisSong.setCcli(ccli.trim());
        thisSong.setKey(key.trim());
        thisSong.setLyrics(lyrics.trim());
    }

    private String getRidOfGuitarTapp(String s) {
        s = s.replace("ChordPro file generated by GuitarTapp", "");
        s = s.replace("For more info about ChordPro syntax available in GuitarTapp, check our website:", "");
        s = s.replace("http://www.845tools.com/GuitarTapp", "");
        s = s.replace("Follow us on Facebook to stay updated on what's happening with GuitarTapp:", "");
        s = s.replace("http://facebook.com/GuitarTapp", "");
        s = s.trim();
        return s;
    }

    private String guessTags(String s) {
        // Only check for definite comment lines on lines that are short enough to maybe be headings
        if (s.startsWith(";") || s.startsWith("#") | s.length() < 16) {
            // IV - First deal with special cases that use brackets
            s = s.replace("(VERSE)", "[V]");
            s = s.replace("(Verse 1)", "[V1]");
            s = s.replace("(Verse 2)", "[V2]");
            s = s.replace("(Verse 3)", "[V3]");
            s = s.replace("(Verse 4)", "[V4]");
            s = s.replace("(Chorus)", "[C]");


            // IV - Process lines except those that start ;( which we will treat as 'as-is' comments
            // IV - Further commonly used 'Tags' have been added
            if (!(s.startsWith(";") && (s.substring(1).replace(" ","").startsWith("(")))) {
                // IV - Sub-routine supports number variatons of each tags
                s = guessTagsReplaces(s, "Intro", "Intro");
                s = guessTagsReplaces(s, "Outro", "Outro");
                s = guessTagsReplaces(s, "Ending", "Ending");
                s = guessTagsReplaces(s, "Turnaround", "Turnaround");
                s = guessTagsReplaces(s, "Instrumental", "Instrumental");
                s = guessTagsReplaces(s, "Interlude", "Interlude");
                s = guessTagsReplaces(s, "Verse", "V");
                s = guessTagsReplaces(s, "Prechorus", "P");
                s = guessTagsReplaces(s, "Pre-chorus", "P");
                s = guessTagsReplaces(s, "Pre-Chorus","P");
                s = guessTagsReplaces(s, "Chorus", "C");
                s = guessTagsReplaces(s, "Bridge", "B");
                s = guessTagsReplaces(s, "Tag", "T");
                if (s.endsWith(":") && s.length() < 12) {
                    // Likely to be another custom tag
                    s = "[" + s.replace(":", "") + "]";
                }
                s = s.replace("[[", "[");
                s = s.replace("]]", "]");
            }
        }
        return s;
    }

    private String guessTagsReplaces(String s, String m, String r) {
        // IV - s incoming string, m matched word, r start of returned heading
        String wm = m;
        // IV - Lots of variations are considered!
        s = s.replace(wm + ":", "[¬¹").
                replace(wm + " 1:", "[¬ 1¹").
                replace(wm + " 2:", "[¬ 2¹").
                replace(wm + " 3:", "[¬ 3¹").
                replace(wm + " 4:", "[¬ 4¹").
                replace(wm + " 5:", "[¬ 5¹").
                replace(wm + " 1", "[¬ 1¹").
                replace(wm + " 2", "[¬ 2¹").
                replace(wm + " 3", "[¬ 3¹").
                replace(wm + " 4", "[¬ 4¹").
                replace(wm + " 5", "[¬ 5¹").
                replace(wm, "[¬¹");
        // IV - And when uppercase
        wm = wm.toUpperCase();
        s = s.replace(wm + ":", "[¬¹").
                replace(wm + " 1:", "[¬ 1¹").
                replace(wm + " 2:", "[¬ 2¹").
                replace(wm + " 3:", "[¬ 3¹").
                replace(wm + " 4:", "[¬ 4¹").
                replace(wm + " 5:", "[¬ 5¹").
                replace(wm + " 1", "[¬ 1¹").
                replace(wm + " 2", "[¬ 2¹").
                replace(wm + " 3", "[¬ 3¹").
                replace(wm + " 4", "[¬ 4¹").
                replace(wm + " 5", "[¬ 5¹").
                replace(wm, "[¬¹");

        // IV - A complete replace has · at the end.
        if (s.endsWith("¹")) {
            // IV - Single character 'start of returned heading' (V etc.) have no following space
            if (r.length() == 1) {
                s = s.replace("¬ ", "¬");
            }
            s = s.replace("¬", r).replace("¹","]");
        } else {
            // IV - For any partial replace, re-work to only replace the matched word
            // IV - For example 'CHORUS1a:' ->  '[¬¹1a:' -> 'Chorus1a:'
            s = s.replace("[¬",m).replace("¹","");
        }
        return s;
    }

    private String fixHeadings(String s) {
        s = s.replace(";[","[");
        s = s.replace("#[","[");
        s = s.replace("; [", "[");
        s = s.replace(";- [", "[");
        s = s.replace("-[", "[");
        s = s.replace("- [", "[");
        s = s.trim();
        if (s.startsWith("[") && s.contains("]") && !s.endsWith("]")) {
            s = s.replace("]", "]\n");
        }
        if (s.contains("[") && s.contains("]") && !s.startsWith("[")) {
            s = s.replace("[", "\n[");
        }
        return s.trim();
    }

    private String removeStartOfEndOfTags(String s) {
        if (s.contains("{start_of_tab")) {
            // Remove tab tags and replace them
            s = "["+c.getString(R.string.tab)+"]";

        } else if (s.contains("{start_of_verse")) {
            // Remove verse tags and replace them
            s = "[" + s.replace("{start_of_verse", "").trim();
            s = s.replace("[ ", "[");
            s = s.replace("[:", "[");
            s = s.replace("}", "]");

        } else if (s.contains("{start_of_chorus")) {
            // Remove chorus tags and replace them
            s = "[C]";

        } else if (s.contains("{start_of_bridge") || s.contains("{sob")) {
            // Remove bridge tags and replace them
            s = "[B]";

        } else if (s.contains("{start_of_part")) {
            // Try to make this a custom tag
            s = "[" + s.replace("{start_of_part", "").trim();
            s = s.replace("[ ", "[");
            s = s.replace("[:", "[");
            s = s.replace("}", "]");

        } else if (s.contains("{end_of") || s.contains("{eoc") || s.contains("{eob")) {
            // Replace end tags with blank tag - to keep sections separate (verses not always specified)
            s = "[]";
        }
        return s.trim();
    }

    private String removeInline(String l) {
        if (l.contains("{inline")) {
            l = l.replace("{inline:", "");
            l = l.replace("{inline :", "");
            l = l.replace("{inline", "");
            l = l.replace("}", "");
        }
        return l;
    }

    public String fromOpenSongToChordPro(String lyrics) {
        // This receives the text from the edit song lyrics editor and changes the format
        // Allows users to enter their song as chordpro/onsong format
        // The app will convert it into OpenSong before saving.
        StringBuilder newlyrics = new StringBuilder();

        // IV - Protect any chord repeat barlines. Split the lyrics into separate lines
        String[] lines = lyrics.replace("||:","··>").replace(":||", "<··").split("\n");
        ArrayList<String> type = new ArrayList<>();
        int linenums = lines.length;

        // Determine the line types
        for (String l:lines) {
            type.add(mainActivityInterface.getProcessSong().determineLineTypes(l));
        }

        // Go through each line and add the appropriate lyrics with chords in them
        for (int y = 0; y < linenums; y++) {
            // Go through the section a line at a time
            String thislinetype;
            String nextlinetype = "";
            String previouslinetype = "";
            thislinetype = type.get(y);
            if (y < linenums - 1) {
                nextlinetype = type.get(y+1);
            }
            if (y > 0) {
                previouslinetype = type.get(y-1);
            }

            String[] positions_returned;
            String[] chords_returned;
            String[] lyrics_returned;

            String thisLine;
            String nextLine;
            thisLine = lines[y].replaceAll("\\s+$", "");

            String howToProcess = mainActivityInterface.getProcessSong().howToProcessLines(y, linenums, thislinetype, nextlinetype, previouslinetype);
            switch (howToProcess) {
                // If this is a chord line followed by a lyric line.
                case "chord_then_lyric":
                    nextLine = lines[y + 1].replaceAll("\\s+$", "");
                    if (thisLine.length() < nextLine.length()) {
                        thisLine = mainActivityInterface.getProcessSong().fixLineLength(thisLine, nextLine.length());
                    } else {
                        nextLine = mainActivityInterface.getProcessSong().fixLineLength(nextLine, thisLine.length());
                    }
                    thisLine = thisLine.replaceFirst(".","");
                    nextLine = nextLine.replaceFirst(" ","");

                    positions_returned = mainActivityInterface.getProcessSong().getChordPositions(thisLine, nextLine);
                    chords_returned = mainActivityInterface.getProcessSong().getSections(thisLine, positions_returned);
                    lyrics_returned = mainActivityInterface.getProcessSong().getSections(nextLine, positions_returned);

                    boolean isLineRtl = containsRtlCharacters(nextLine);

                    // Build pairs of chords and lyrics so we can handle RTL reversal cleanly
                    List<ChordTextPair> exportPairs = new ArrayList<>();
                    int maxLen = Math.max(chords_returned.length, lyrics_returned.length);
                    for (int w = 0; w < maxLen; w++) {
                        String chord = "";
                        if (w < chords_returned.length && chords_returned[w] != null) {
                            chord = chords_returned[w].trim();
                        }
                        String lyric = "";
                        if (w < lyrics_returned.length && lyrics_returned[w] != null) {
                            lyric = lyrics_returned[w];
                        }
                        exportPairs.add(new ChordTextPair(chord, lyric));
                    }

                    // If it's RTL, reverse the chunk pairs so ChordPro writes right-to-left correctly
                    if (isLineRtl) {
                        java.util.Collections.reverse(exportPairs);
                    }

                    // Mark the beginning of the line
                    newlyrics.append("¬");
                    for (ChordTextPair pair : exportPairs) {
                        String chord_to_add = "";
                        if (!pair.chord.isEmpty()) {
                            if (pair.chord.startsWith(".") || pair.chord.startsWith(":")) {
                                chord_to_add = pair.chord;
                            } else {
                                chord_to_add = "[" + pair.chord + "]";
                            }
                        }
                        newlyrics.append(chord_to_add).append(pair.text);
                    }
                    break;

                // If this is a chord line followed by a comment line.
                case "chord_then_comment":
                    // IV - We have a next line - make lines the same length.
                    nextLine = lines[y + 1].replaceAll("\\s+$", "");
                    if (thisLine.length() < nextLine.length()) {
                        thisLine = mainActivityInterface.getProcessSong().fixLineLength(thisLine, nextLine.length());
                    } else {
                        nextLine = mainActivityInterface.getProcessSong().fixLineLength(nextLine, thisLine.length());
                    }
                    thisLine = thisLine.replaceFirst(".","");
                    nextLine = nextLine.replaceFirst(";","#");

                    positions_returned = mainActivityInterface.getProcessSong().getChordPositions(thisLine, nextLine);
                    chords_returned = mainActivityInterface.getProcessSong().getSections(thisLine, positions_returned);
                    lyrics_returned = mainActivityInterface.getProcessSong().getSections(nextLine, positions_returned);

                    boolean isCommentRtl = containsRtlCharacters(nextLine);

                    List<ChordTextPair> commentPairs = new ArrayList<>();
                    int maxCommentLen = Math.max(chords_returned.length, lyrics_returned.length);
                    for (int w = 0; w < maxCommentLen; w++) {
                        String chord = (w < chords_returned.length && chords_returned[w] != null) ? chords_returned[w].trim() : "";
                        String lyric = (w < lyrics_returned.length && lyrics_returned[w] != null) ? lyrics_returned[w] : "";
                        commentPairs.add(new ChordTextPair(chord, lyric));
                    }

                    if (isCommentRtl) {
                        java.util.Collections.reverse(commentPairs);
                    }

                    // Mark the beginning of the line
                    newlyrics.append("¬");
                    for (ChordTextPair pair : commentPairs) {
                        String chord_to_add = "";
                        if (!pair.chord.isEmpty()) {
                            if (pair.chord.startsWith(".") || pair.chord.startsWith(":")) {
                                chord_to_add = pair.chord;
                            } else {
                                chord_to_add = "[" + pair.chord + "]";
                            }
                        }
                        newlyrics.append(chord_to_add).append(pair.text);
                    }
                    break;

                case "chord_only":
                    // Use same logic as chord_then_lyric to guarantee consistency
                    String tempString = mainActivityInterface.getProcessSong().fixLineLength("", thisLine.length());
                    // IV - Chord positioning now uses a lyric line - in this case no lyrics!
                    positions_returned = mainActivityInterface.getProcessSong().getChordPositions(thisLine, tempString);
                    chords_returned = mainActivityInterface.getProcessSong().getSections(thisLine, positions_returned);
                    lyrics_returned = mainActivityInterface.getProcessSong().getSections(tempString, positions_returned);

                    // Chord-only lines in OpenSong don't have Hebrew text per se, but if the row needs a right-to-left treatment,
                    // you can safely apply the pairing loop or check your context. For safety, we can process via pairs too:
                    List<ChordTextPair> chordOnlyPairs = new ArrayList<>();
                    int maxChordLen = Math.max(chords_returned.length, lyrics_returned.length);
                    for (int w = 0; w < maxChordLen; w++) {
                        String chord = (w < chords_returned.length && chords_returned[w] != null) ? chords_returned[w].trim() : "";
                        String lyric = (w < lyrics_returned.length && lyrics_returned[w] != null) ? lyrics_returned[w] : "";
                        chordOnlyPairs.add(new ChordTextPair(chord, lyric));
                    }

                    // Mark the beginning of the line
                    newlyrics.append("¬");
                    for (ChordTextPair pair : chordOnlyPairs) {
                        String chord_to_add = "";
                        if (!pair.chord.isEmpty()) {
                            if (pair.chord.startsWith(".") || pair.chord.startsWith(":")) {
                                chord_to_add = "[" + pair.chord.replace(".", "").replace(":", "") + "]";
                            } else {
                                chord_to_add = "[" + pair.chord + "]";
                            }
                        }
                        newlyrics.append(chord_to_add).append(pair.text);
                    }
                    break;

                case "lyric_no_chord":
                    // Another place to end a Chorus, or verse, bridge, or part
                    if (thisLine.replace(" ", "").isEmpty()) {
                        newlyrics.append(addChordProEndOfDirective());
                        /*if (dealingwithchorus) {
                            // We've finished with the chorus,
                            dealingwithchorus = false;
                            newlyrics.append("{eoc}\n");
                        } else if (dealingwithbridge) {
                            // We've finished with the bridge
                            dealingwithbridge = false;
                            newlyrics.append("{eob}\n");)
                        } else if (dealingwithpart) {
                            // We've finished dealing with the part
                            dealingwithpart = false;
                            newlyrics.append("{eop}\n");
                        } else if (dealingwithverse) {
                            // We've finished with the verse
                            dealingwithverse = false;
                            newlyrics.append("{eov}\n");
                        }*/
                    }
                    // Mark the beginning of the line
                    newlyrics.append("¬");
                    newlyrics.append(thisLine);
                    break;

                case "comment_no_chord":
                    newlyrics.append("{c:").append(thisLine.replaceFirst(";","")).append("}");
                    break;

                case "tab":
                case "guitar_tab":
                case "heading":
                    newlyrics.append(convertOpenSongHeadingsIntoChordPro(thisLine));
                    //newlyrics.append("{sot}\n").append(thisLine.replaceFirst(";","")).append("\n{eot}");
                    break;

                default:
                    // Check for end of directives
                    if (thisLine.trim().isEmpty()) {
                        // Add just a line beginning (trim the line)
                        newlyrics.append("¬");
                        newlyrics.append(addChordProEndOfDirective());
                    }
                    break;
            }
            newlyrics.append("\n");

        }

        // We end any active directives processing at the end of the song
        newlyrics.append(addChordProEndOfDirective());
        newlyrics.append("\n");

        // Tidy up
        newlyrics = new StringBuilder(newlyrics.toString().replace("\n\n", "\n"));
        // Remove one space from the marked points of chord/lyric lines
        newlyrics = new StringBuilder(newlyrics.toString().replace("¬ ", "¬"));
        // Remove beginning of line marker, it has done the job
        newlyrics = new StringBuilder(newlyrics.toString().replace("¬", ""));

        if (newlyrics.toString().startsWith("\n")) {
            newlyrics = new StringBuilder(newlyrics.toString().replaceFirst("\n", ""));
        }

        //IV - Reset any chord repeat bar lines
        newlyrics = new StringBuilder(newlyrics.toString().replace("··>","||:").replace("<··", ":||"));

        // If we have tab, get rid of end/start tags inbetween concurrent lines
        //if (newlyrics.toString().contains("\n{eot}\n{sot}")) {
        //    newlyrics = new StringBuilder(newlyrics.toString().replace("\n{eot}\n{sot}",""));
        //}

        // If we have tab with a separate section header, combine these
        if (newlyrics.toString().contains("{eot}\n{eov}")) {
            newlyrics = new StringBuilder(newlyrics.toString().replace("\n{eot}\n{sov:", "{eot}\n"));
            // Pattern explanation:
            // Matches {sov:Title}
            // Matches anything (reluctantly) until it hits {sot}
            // Captures the title and the tab content
            // 1. (?is) -> 'i' makes it case-insensitive, 's' lets dots match newlines
            // 2. [^}]* -> replaces (.*?) for the title to prevent it from jumping across tags
            // 3. $1 and $2 are your Title and Tab Content
            String regex = "(?is)\\{sov:\\s*([^}]*?)\\s*\\}\\s*\\{sot\\}(.*?)\\{eot\\}\\s*\\{eov\\}";
            String replacement = "{sot:$1}$2{eot}";

            newlyrics = new StringBuilder(newlyrics.toString().replaceAll(regex, replacement));
        }

        return newlyrics.toString();
    }

    private String extractCommentLines(String line) {
        if (line.startsWith("{comments") || line.startsWith("{c:")) {
            line = line.replace("{comments:","");
            line = line.replace("{comments :","");
            line = line.replace("{c:","");
            line = line.replace("{c :","");
            line = line.replace("}","");
            line = ";"+line;
        }
        return line;
    }

    public String fromChordProToOpenSong(String lyrics) {
        // This receives the text from the edit song lyrics editor and changes the format
        // This changes ChordPro formatted songs back to OpenSong format
        // The app will convert it into OpenSong before saving.
        StringBuilder newlyrics = new StringBuilder();

        if (lyrics==null) {
            lyrics = "";
        }
        // Extract tabs
        if ((lyrics.contains("{sot") || lyrics.contains("{start_of_tab")) &&
                (lyrics.contains("{eot") || lyrics.contains("{end_of_tab}"))) {
            // Go through the lines and between these positions, add comments
            String[] line = lyrics.split("\n");
            boolean addComment = false;
            StringBuilder tempLyrics = new StringBuilder();
            for (String l:line) {
                if (l.contains("{sot") || l.contains("{start_of_tab")) {
                    addComment = true;
                    l = null;
                } else if (l.contains("{eot") || l.contains("{end_of_tab")) {
                    addComment = false;
                    l = null;
                }
                if (l!=null && addComment) {
                    tempLyrics.append(";").append(l).append("\n");
                } else if (l!=null) {
                    tempLyrics.append(l).append("\n");
                }
            }
            lyrics = tempLyrics.toString();
        }

        // Split the lyrics into separate lines
        String[] line = lyrics.split("\n");
        int numlines = line.length;

        for (int x = 0; x < numlines; x++) {
            // Get rid of any extra whitespace and fix the lines
            if (line[x].trim().isEmpty()) {
                newlyrics.append("\n");
            } else {
                line[x] = makeTagsCommon(line[x]);
                line[x] = removeObsolete(line[x]);
                // Check if this line contains Hebrew/RTL characters before standard chord extraction
                if (containsRtlCharacters(line[x])) {
                    // Custom handling or token reversal for RTL ChordPro lines
                    line[x] = convertRtlChordProToOpenSong(line[x]);
                } else {
                    line[x] = extractChordLines(line[x]);
                }
                line[x] = convertChordProDirectiveIntoOpenSongHeading(line[x]);
                line[x] = fixHeadings(line[x]);
                line[x] = mainActivityInterface.getProcessSong().simplifySectionHeading(line[x]);
                line[x] = guessTags(line[x]);
                line[x] = extractCommentLines(line[x]);

                // IV - Treat start of chorus as a comment - allows song autofix to fix when it fixes comments
                line[x] = line[x].replace("{start_of_chorus}", ";Chorus");
                line[x] = line[x].replace("{soc}",";Chorus");

                // IV - For unprocessed lines add a leading space - a fix for mis-aligned lyric only lines
                if (!line[x].isEmpty()) {
                    String test = ";. {[";
                    if (!test.contains(line[x].substring(0, 1))) {
                        line[x] = " " + line[x];
                    }
                }
                // Join the individual lines back up (unless they are end of chorus or empty
                if (!line[x].contains("{end_of_chorus}") && !line[x].contains("{eoc}") && !line[x].isEmpty()) {
                    newlyrics.append(line[x]).append("\n");
                }
            }
        }

        // Final polish
        // Remove double reporting of a Chorus
        newlyrics = new StringBuilder(newlyrics.toString().replace(";Chorus\n[C", "[C"));
        // Imports can leave fields which need a leading space
        newlyrics = new StringBuilder(newlyrics.toString().replace("{", " {"));

        return newlyrics.toString();
    }



    private boolean dealingWithChorus = false, dealingWithVerse = false, dealingWithBridge = false,
            dealingWithPart = false, dealingWithTab = false;
    public String convertOpenSongHeadingsIntoChordPro(String line) {
        // If this line is an OpenSong heading it will currently look like #[...]
        // We will replace it with the ChordPro formatted version
        // [Verse],    #[V],        [V1],         [Verse 1], etc. need to be converted to
        // {sov:Verse}, {sov:Verse}  {sov:Verse 1}  {sov:Verse 1} etc.
        // The same for [Bridge], [Chorus] and custom tags (which become {sov:})
        String returnString;
        if (line.startsWith("[") && line.endsWith("]")) {
            // Check for ending previous parts
            returnString = addChordProEndOfDirective();

            // This is a heading line.  Try to detect which
            String textOnly = line.replaceAll("\\d","");
            String numberOnly = line.replaceAll("\\D", "");
            String simpleText = textOnly;
            simpleText = SectionHeadingAliases.replaceBadHeadingAliases(simpleText, "P", SectionHeadingAliases.prechorus(c));
            simpleText = SectionHeadingAliases.replaceBadHeadingAliases(simpleText, "V", SectionHeadingAliases.verse(c));
            simpleText = SectionHeadingAliases.replaceBadHeadingAliases(simpleText, "B", SectionHeadingAliases.bridge(c));
            simpleText = SectionHeadingAliases.replaceBadHeadingAliases(simpleText, "C", SectionHeadingAliases.chorus(c));
            simpleText = simpleText.toLowerCase().trim();

            // Now we should have something like [c],[b],[v], [p], or [....]
            if (simpleText.equals("[c]")) {
                dealingWithChorus = true;
                returnString = returnString + "{soc:"+c.getString(R.string.chorus);

            } else if (simpleText.equals("[b]")) {
                dealingWithBridge = true;
                returnString = returnString + "{sob:"+c.getString(R.string.bridge);

            } else if (simpleText.equals("[v]")) {
                dealingWithVerse = true;
                returnString = returnString + "{sov:"+c.getString(R.string.verse);

            } else if (simpleText.startsWith("[") && simpleText.endsWith("]")) {
                dealingWithPart = true;
                returnString = returnString + "{sov:"+line.replace("[","").replace("]","");
            }

            if (!numberOnly.isEmpty()) {
                returnString = returnString + " " + numberOnly + "}";
            } else {
                returnString = returnString + "}";
            }
        } else if (line.trim().isEmpty()) {
            // Check for ending previous parts
            returnString = addChordProEndOfDirective();

        } else if (line.startsWith(";") && line.contains("|") && line.indexOf("|") == 3) {
            // Check if we have already added the tab directive, if not, add it
            if (!dealingWithTab) {
                // This is a tab line that we haven't dealt with yet
                dealingWithTab = true;
                returnString = "{sot}\n" + line.replaceFirst(";", "");
            } else {
                returnString = line.replaceFirst(";", "");
            }

        } else {
            // A normal line that can just continue
            returnString = line;
        }

        return returnString;
    }

    private String addChordProEndOfDirective() {
        // Add end of parts in order (might be more than one nested)
        String returnString = "";
        if (dealingWithTab) {
            dealingWithTab = false;
            returnString = returnString + "{eot}\n";
        }

        if (dealingWithChorus) {
            dealingWithChorus = false;
            returnString = returnString + "{eoc}\n";
        }

        if (dealingWithVerse) {
            dealingWithVerse = false;
            returnString = returnString + "{eov}\n";
        }

        if (dealingWithBridge) {
            dealingWithBridge = false;
            returnString = returnString + "{eob}\n";
        }

        if (dealingWithPart) {
            dealingWithPart = false;
            returnString = returnString + "{eov}\n";
        }

        return returnString;
    }

    private String convertChordProDirectiveIntoOpenSongHeading(String line) {
        // We look for ChordPro directives {soc, {sov, {sob, {sot
        // We then convert them back into OpenSong headings [..]
        // If the directive has :...., then this is the name of the section
        // If it is anything other than a verse, chorus, bridge, or tab, we pretend it is a verse

        String returnString = line;
        // Firstly deal with 'end_of_ directives
        if (line.contains("{eo") || line.contains("{end_of_") && line.endsWith("}")) {
            returnString = "";

        } else if (line.contains("{so") || line.contains("{start_of") && line.endsWith("}")) {
            // Now we must figure out the directive name
            String directiveName;
            line = line.replace("{start_of_verse", "{sov");
            line = line.replace("{start_of_chorus", "{soc");
            line = line.replace("{start_of_bridge", "{sob");
            line = line.replace("{start_of_tab", "{sot");
            if (line.contains(":") && line.contains("}") &&
                    line.indexOf(":") < line.indexOf("}")) {
                directiveName = line.substring(line.indexOf(":") + 1, line.indexOf("}"));
            } else if (line.contains("{sov")) {
                directiveName = c.getString(R.string.verse);
            } else if (line.contains("{sob")) {
                directiveName = c.getString(R.string.bridge);
            } else if (line.contains("{soc")) {
                directiveName = c.getString(R.string.chorus);
            } else if (line.contains("{sot")) {
                directiveName = "";
            } else {
                directiveName = line.replace("{", "").replace("}", "");
            }
            if (!directiveName.isEmpty()) {
                returnString = mainActivityInterface.getProcessSong().fixHeadingLine(directiveName);
            } else {
                returnString = "[ ]";
            }
        }
        return returnString;
    }
}
