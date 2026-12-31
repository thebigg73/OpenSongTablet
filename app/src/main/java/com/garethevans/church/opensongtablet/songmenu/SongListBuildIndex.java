package com.garethevans.church.opensongtablet.songmenu;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.Log;
import android.view.View;

import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.drawable.DrawableCompat;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.MyMaterialSimpleTextView;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.garethevans.church.opensongtablet.songprocessing.Song;
import com.garethevans.church.opensongtablet.sqlite.SQLite;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;

public class SongListBuildIndex {

    // This class is used to index all the songs in the user's folder
    // It builds the search index and prepares the required stuff for the song menus (name, author, key)
    // It updates the entries in the user sqlite database
    // It loads contents into a temp song on the mainactivity called indexingSong;

    private final Context c;
    private final MainActivityInterface mainActivityInterface;
    @SuppressWarnings({"unused","FieldCanBeLocal"})
    private final String TAG = "SongListBuildIndex";
    private boolean logIndexing;
    private StringBuilder logIndex = new StringBuilder();
    private MyMaterialSimpleTextView progressText;

    public SongListBuildIndex(Context c) {
        this.c = c;
        mainActivityInterface = (MainActivityInterface) c;
        logIndexing = mainActivityInterface.getPreferences().getMyPreferenceBoolean("logIndexing",false);
    }

    // This is true if we need to scan the song folder (quick or full)
    private boolean indexRequired;
    public void setIndexRequired(boolean indexRequired) {
        this.indexRequired = indexRequired;
    }
    public boolean getIndexRequired() {
        return indexRequired;
    }

    public void setLogIndexing(boolean logIndexing) {
        this.logIndexing = logIndexing;
        mainActivityInterface.getPreferences().setMyPreferenceBoolean("logIndexing",logIndexing);
    }
    public boolean getLogIndexing() {
        return logIndexing;
    }

    private boolean checkForUUIDLastMod = false;
    public void setCheckForUUIDLastMod(boolean checkForUUIDLastMod) {
        this.checkForUUIDLastMod = checkForUUIDLastMod;
    }

    // This is true if we need to run the full scan (rather than quick)
    private boolean fullIndexRequired;
    public void setFullIndexRequired(boolean fullIndexRequired) {
        this.fullIndexRequired = fullIndexRequired;
    }
    public boolean getFullIndexRequired() {
        return fullIndexRequired;
    }


    // Once the song indexing has completed, keep a note here (so we don't run again while active)
    private boolean indexComplete;
    public void setIndexComplete(boolean indexComplete) {
        this.indexComplete = indexComplete;
        if (indexComplete) {
            mainActivityInterface.getSetActions().updateSetTitlesAndIndexes();
        }
    }
    public boolean getIndexComplete() {
        return indexComplete;
    }


    // Are we still indexing?
    private boolean currentlyIndexing = false;
    public void setCurrentlyIndexing(boolean currentlyIndexing) {
        this.currentlyIndexing = currentlyIndexing;
    }
    public boolean getCurrentlyIndexing() {
        return currentlyIndexing;
    }


    // This creates a basic database from the song files.
    // This is only called when we are full indexing
    public void buildBasicFromFiles() {
        mainActivityInterface.getShowToast().doIt(c.getString(R.string.index_songs_start));
        if (mainActivityInterface.getSongMenuFragment()!=null) {
            progressText = mainActivityInterface.getSongMenuFragment().getProgressText();
        }

        addStringToLogIndex("Building the list of songs and initialise database");
        ArrayList<String> songIds = mainActivityInterface.getStorageAccess().listSongs(false);
        addArrayToLogIndex(songIds);

        boolean written = mainActivityInterface.getStorageAccess().writeSongIDFile(songIds);
        if (!written) {
            addStringToLogIndex("Couldn't write song ID file - leaving existing database untouched");
            return;   // don't rebuild from a stale SongIds.txt
        }

        if (fullIndexRequired) {
            mainActivityInterface.getSQLiteHelper().resetDatabase();
        }
        mainActivityInterface.getSQLiteHelper().insertFast();
        mainActivityInterface.getSQLiteHelper().removeOldSongs(
                mainActivityInterface.getStorageAccess().getSongIDsFromFile());
    }

    // This scans the files (quick and full).
    // Quick scan only updates newer files than the database
    public String fullIndex(MyMaterialSimpleTextView useableProgressText, String specificFolder) {
        // The basic database was created on boot.
        // Now comes the time-consuming bit that fully indexes the songs into the database
        currentlyIndexing = true;
        indexComplete = false;
        progressText = useableProgressText;

        addStringToLogIndex("\nBuilding the full index\n");
        Log.d(TAG,"fullIndex()");
        // Refresh date and size for every song with one query per folder.
        // New and deleted files are applied by buildBasicFromFiles() before this runs.
        mainActivityInterface.getStorageAccess().listSongs(false);
        if (useableProgressText!=null) {
            useableProgressText.post(() -> {
                if (useableProgressText!=null) {
                    Drawable drawable = AppCompatResources.getDrawable(c, R.drawable.rectangle);
                    if (drawable != null) {
                        DrawableCompat.setTint(drawable, mainActivityInterface.getPalette().secondary);
                    }
                    useableProgressText.setBackground(drawable);
                    int padding = Math.round(c.getResources().getDimension(R.dimen.box_padding));
                    useableProgressText.setPadding(padding, padding, padding, padding);
                    useableProgressText.setText("0%");
                    useableProgressText.setPalette(mainActivityInterface.getPalette());
                    useableProgressText.setTextColor(mainActivityInterface.getPalette().textColor);
                    useableProgressText.setVisibility(View.VISIBLE);
                }
            });
        }

        StringBuilder returnString = new StringBuilder();
        SQLiteDatabase db = mainActivityInterface.getSQLiteHelper().getWritableDatabase();
        Cursor cursor = null;
        boolean completed = false;

        try {
            // Go through each entry in the database and get the folder and filename.
            // Then load the file and write the values into the SQL table
            boolean needToSaveAgain = false;
            mainActivityInterface.getPreferences().setMyPreferenceBoolean("needToSaveAgain",false);
            /*String folderMatch = "";
            if (specificFolder!=null) {
                folderMatch = " WHERE " + SQLite.COLUMN_FOLDER + " = '"+specificFolder+"'";
            }*/

            /*String altquery = "SELECT " + SQLite.COLUMN_ID + ", " + SQLite.COLUMN_FOLDER + ", " + SQLite.COLUMN_FILENAME +
                    " FROM " + SQLite.TABLE_NAME + folderMatch;
*/
            String altquery = "SELECT " + SQLite.COLUMN_ID + ", " + SQLite.COLUMN_FOLDER + ", " + SQLite.COLUMN_FILENAME +
                    ", " + SQLite.COLUMN_FILE_LAST_MODIFIED + ", " + SQLite.COLUMN_FILE_SIZE +
                    ", " + SQLite.COLUMN_FILETYPE +
                    " FROM " + SQLite.TABLE_NAME;
            String[] altArgs = null;
            if (specificFolder != null) {
                altquery += " WHERE " + SQLite.COLUMN_FOLDER + " = ?";
                altArgs = new String[]{specificFolder};
            }

            // Start the transaction
            db.beginTransaction();
            cursor = db.rawQuery(altquery, altArgs);

            if (cursor.getCount()>0) {
                // Get the total song number
                int totalSongs = cursor.getCount();
                cursor.moveToFirst();

                addStringToLogIndex("Songs in the database to update:"+cursor.getCount()+"\n");
                // We now iterate through each song in turn!
                do {
                    // Check if the thread has been interrupted (e.g. app closing / shutdownNow called)
                    if (Thread.currentThread().isInterrupted()) {
                        Log.d(TAG, "Indexing thread was interrupted, stopping early.");
                        Log.d(TAG,"stating we do need to reindex");
                        mainActivityInterface.getPreferences().setMyPreferenceBoolean("indexSkipAllowed",false);
                        break;
                    }

                    mainActivityInterface.setIndexingSong(new Song());

                    // Set the folder and filename from the database entry
                    int indexId = cursor.getColumnIndex(SQLite.COLUMN_ID);
                    int indexFolder = cursor.getColumnIndex(SQLite.COLUMN_FOLDER);
                    int indexFilename = cursor.getColumnIndex(SQLite.COLUMN_FILENAME);
                    int indexFileModified = cursor.getColumnIndex(SQLite.COLUMN_FILE_LAST_MODIFIED);
                    int indexFileSize = cursor.getColumnIndex(SQLite.COLUMN_FILE_SIZE);
                    int indexFiletype = cursor.getColumnIndex(SQLite.COLUMN_FILETYPE);

                    if (indexId >= 0 && indexFolder >= 0 && indexFilename >= 0) {
                        mainActivityInterface.getIndexingSong().setId(cursor.getInt(indexId));
                        mainActivityInterface.getIndexingSong().setFolder(cursor.getString(indexFolder));
                        mainActivityInterface.getIndexingSong().setFilename(cursor.getString(indexFilename));
                        String storedFiletype = indexFiletype >= 0 ? cursor.getString(indexFiletype) : null;

                        Long storedModified = null;
                        Long storedSize = null;
                        if (indexFileModified >= 0 && !cursor.isNull(indexFileModified)) {
                            storedModified = cursor.getLong(indexFileModified);
                        }
                        if (indexFileSize >= 0 && !cursor.isNull(indexFileSize)) {
                            storedSize = cursor.getLong(indexFileSize);
                        }
                        SongFileMeta currentMeta = mainActivityInterface.getStorageAccess().getSongFileMeta(
                                mainActivityInterface.getIndexingSong().getFolder(),
                                mainActivityInterface.getIndexingSong().getFilename());

                        String songinfo = "";
                        // Now we have the info to open the file and extract what we need
                        if (!mainActivityInterface.getIndexingSong().getFilename().isEmpty()) {
                            // Check if we need to index. Unchanged files are not opened.
                            boolean needToUpdate = SongIndexChangeDetector.needsReindex(
                                    fullIndexRequired, storedModified, storedSize, currentMeta);

                            Uri uri = null;
                            String detectedType = null;
                            boolean binarySong = false;
                            String filenameForType = mainActivityInterface.getIndexingSong().getFilename();
                            // Unchanged OpenSong files stay closed. An extensionless file already stored
                            // as XML may actually be a PDF saved without ".pdf", so its header is checked
                            // until the database says PDF or IMG.
                            boolean storedBinary = com.garethevans.church.opensongtablet.filemanagement.SongContentType.isBinarySongType(storedFiletype);
                            if (needToUpdate || (!storedBinary && filenameForType != null && !filenameForType.contains("."))) {
                                uri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",
                                        mainActivityInterface.getIndexingSong().getFolder(),
                                        filenameForType);
                                detectedType = mainActivityInterface.getStorageAccess().resolveFileType(filenameForType, uri);
                                binarySong = com.garethevans.church.opensongtablet.filemanagement.SongContentType.isBinarySongType(detectedType);
                            }
                            // Now try to get the file as an XML.  If it encounters an error, it is treated in the catch statements
                            // We only do this if we either need to update (newer than last database), or fullIndexing
                            // Both are caught now by the needToUpdate boolean
                            if (!binarySong && needToUpdate && filenameIsOk(mainActivityInterface.getIndexingSong().getFilename())) {
                                try {
                                    // All going well all the other details for sqLite are now set!

                                    // Assume XML for now!
                                    mainActivityInterface.getIndexingSong().setFiletype("XML");

                                    uri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",
                                            mainActivityInterface.getIndexingSong().getFolder(),
                                            mainActivityInterface.getIndexingSong().getFilename());
                                    String utf = mainActivityInterface.getStorageAccess().getUTFEncoding(uri);
                                    mainActivityInterface.getLoadSong().readFileAsXML(mainActivityInterface.getIndexingSong(), "Songs",
                                            uri, utf, true);
                                    songinfo = songinfo + "XML file read correctly";

                                } catch (Exception e) {
                                    // OK, so this wasn't an XML file.  Try to extract as something else
                                    songinfo = songinfo + "Not XML file";
                                    if (uri == null) {
                                        uri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",
                                                mainActivityInterface.getIndexingSong().getFolder(),
                                                mainActivityInterface.getIndexingSong().getFilename());
                                    }
                                    mainActivityInterface.setIndexingSong(tryToFixSong(mainActivityInterface.getIndexingSong(), uri));
                                }
                            } else if (binarySong || needToUpdate) {
                                String folder = mainActivityInterface.getIndexingSong().getFolder();
                                String filename = mainActivityInterface.getIndexingSong().getFilename();
                                // Look for data in the nonopensong persistent database import
                                Song nonOpenSongSong = mainActivityInterface.getNonOpenSongSQLiteHelper().getSpecificSong(folder, filename);
                                if (nonOpenSongSong != null) {
                                    mainActivityInterface.setIndexingSong(nonOpenSongSong);
                                    if (mainActivityInterface.getIndexingSong().getFolder() == null || mainActivityInterface.getIndexingSong().getFolder().isEmpty()) {
                                        mainActivityInterface.getIndexingSong().setFolder(folder);
                                    }
                                    if (mainActivityInterface.getIndexingSong().getFilename() == null || mainActivityInterface.getIndexingSong().getFilename().isEmpty()) {
                                        mainActivityInterface.getIndexingSong().setFilename(filename);
                                    }
                                }
                                if ("PDF".equals(detectedType) || mainActivityInterface.getStorageAccess().isSpecificFileExtension("pdf", filename)) {
                                    mainActivityInterface.getIndexingSong().setFiletype("PDF");
                                    songinfo = songinfo + "PDF file";
                                } else if ("IMG".equals(detectedType) || mainActivityInterface.getStorageAccess().isSpecificFileExtension("image", filename)) {
                                    mainActivityInterface.getIndexingSong().setFiletype("IMG");
                                    songinfo = songinfo + "IMG file";
                                } else {
                                    mainActivityInterface.getIndexingSong().setFiletype("?");
                                    songinfo = songinfo + "Unknown file";
                                }
                            }

                            if (binarySong || needToUpdate) {
                                if (currentMeta != null) {
                                    mainActivityInterface.getIndexingSong().setFileLastModified(currentMeta.lastModified);
                                    mainActivityInterface.getIndexingSong().setFileSize(currentMeta.size);
                                }
                                // Only check this until we find a song (or if we are actually fixing them)
                                if (!needToSaveAgain || checkForUUIDLastMod) {
                                    boolean newUUID = false;
                                    boolean newLastModified = false;
                                    // If the file doesn't have an uuid or lastModifiedDate in it (older file), add one
                                    if (mainActivityInterface.getIndexingSong().getUuid() == null || mainActivityInterface.getIndexingSong().getUuid().isEmpty()) {
                                        mainActivityInterface.getIndexingSong().setUuid(String.valueOf(UUID.randomUUID()));
                                        Log.d(TAG,"song:"+mainActivityInterface.getIndexingSong().getFolder()+"/"+mainActivityInterface.getIndexingSong().getFilename()+"  doesn't have a UUID");
                                        songinfo = songinfo + ", didn't have uuid";
                                        needToSaveAgain = true;
                                        newUUID = true;
                                    }
                                    if (mainActivityInterface.getIndexingSong().getLastModified() == null || mainActivityInterface.getIndexingSong().getLastModified().isEmpty()) {
                                        mainActivityInterface.getIndexingSong().setLastModified(mainActivityInterface.getTimeTools().getNowIsoTime());
                                        Log.d(TAG,"song:"+mainActivityInterface.getIndexingSong().getFolder()+"/"+mainActivityInterface.getIndexingSong().getFilename()+"  doesn't have a last modified date");
                                        songinfo = songinfo + ", didn't have last modified";
                                        needToSaveAgain = true;
                                        newLastModified = true;
                                    }

                                    // Only update the files if we have specificically asked to do so
                                    if (needToSaveAgain && checkForUUIDLastMod && (newUUID || newLastModified)) {
                                        mainActivityInterface.getSaveSong().updateSong(mainActivityInterface.getIndexingSong(), false);
                                    }
                                }

                                // Update the database entry
                                mainActivityInterface.getIndexingSong().setSongid(mainActivityInterface.getCommonSQL().getAnySongId(
                                        mainActivityInterface.getIndexingSong().getFolder(), mainActivityInterface.getIndexingSong().getFilename()));
                                mainActivityInterface.getCommonSQL().updateSong(db, mainActivityInterface.getIndexingSong());

                                songinfo = songinfo + ", updating database entry for " + mainActivityInterface.getIndexingSong().getFolder()+"/"+mainActivityInterface.getIndexingSong().getFilename();
                                // If the file is a PDF or IMG file, then we need to check it is in the persistent DB
                                // If not, add it.  Call update, if it fails (no match), the method catches it and creates the entry
                                if (mainActivityInterface.getIndexingSong().getFiletype()==null) {
                                    mainActivityInterface.getIndexingSong().setFiletype(mainActivityInterface.getStorageAccess().tryToFixFileTypeFromNull(mainActivityInterface.getIndexingSong().getFilename()));
                                }

                                if (mainActivityInterface.getIndexingSong().getFiletype().equals("PDF") ||
                                        mainActivityInterface.getIndexingSong().getFiletype().equals("IMG")) {
                                    mainActivityInterface.getNonOpenSongSQLiteHelper().updateSong(mainActivityInterface.getIndexingSong());
                                }
                            }
                        }
                        mainActivityInterface.getSongListBuildIndex().addStringToLogIndex((cursor.getPosition()+1)+". Updating song "+mainActivityInterface.getIndexingSong().getFolder()+"/"+mainActivityInterface.getIndexingSong().getFilename() + " " + songinfo);
                    }
                    int position = cursor.getPosition();
                    if (useableProgressText!=null) {
                        useableProgressText.post(() -> {
                            String progValue = (Math.round(Math.floor(((float) position / (float) totalSongs) * 100))) + "%  (" + position + "/" + totalSongs + ")";
                            useableProgressText.setText(progValue);
                        });
                    }

                } while (cursor.moveToNext());

            }
            db.setTransactionSuccessful();
            completed = !Thread.currentThread().isInterrupted();

            if (useableProgressText!=null) {
                useableProgressText.post(() -> useableProgressText.setVisibility(View.GONE));
            }
            cursor.close();
            indexRequired = false;
            setIndexComplete(true);
            fullIndexRequired = false;
            if (checkForUUIDLastMod) {
                needToSaveAgain = false;
            }
            setCheckForUUIDLastMod(false);
            mainActivityInterface.getPreferences().setMyPreferenceBoolean("needToSaveAgain",needToSaveAgain);
            mainActivityInterface.getStorageAccess().setDatabaseLastUpdate(0);

            mainActivityInterface.getSetActions().checkMissingKeys();
            if (!Thread.currentThread().isInterrupted()) {
                Log.d(TAG,"stating we don't need to reindex");
                mainActivityInterface.getPreferences().setMyPreferenceBoolean("indexSkipAllowed", true);
            }
            returnString.append(c.getString(R.string.index_songs_end)).append("\n");


        } catch (Exception e) {
            e.printStackTrace();
            returnString.append(c.getString(R.string.index_songs_error)).append("\n");
        } catch (OutOfMemoryError oom) {
            mainActivityInterface.getShowToast().doIt("Out of memory: " +
                    mainActivityInterface.getIndexingSong().getFolder() + "/" +
                    mainActivityInterface.getIndexingSong().getFilename());
            returnString.append(c.getString(R.string.index_songs_error)).append(": ").
                    append(mainActivityInterface.getIndexingSong().getFolder()).append("/").
                    append(mainActivityInterface.getIndexingSong().getFilename()).append("\n");
        } finally {
            if (cursor != null && !cursor.isClosed()) cursor.close();
            if (db != null && db.isOpen() && db.inTransaction()) db.endTransaction();
        }
        // Transaction ended and cursor closed, so the WAL can now be folded back in
        mainActivityInterface.getCommonSQL().checkpointWal(db);

        // Make sure we hide the progress text
        if (useableProgressText!=null) {
            useableProgressText.post(() -> useableProgressText.setVisibility(View.GONE));
        }
        if (progressText!=null) {
            progressText.post(() -> {
                if (progressText != null) {
                    progressText.setVisibility(View.GONE);
                }
            });
        }

        currentlyIndexing = false;

        // Get a timestamp of this update into preferences
        if (completed) {
            mainActivityInterface.getStorageAccess().setDatabaseLastUpdate(System.currentTimeMillis());
        }

        // If this was called from OpenChordsFragment, we need to tell it to query the server again
        if (mainActivityInterface.getWhattodo().equals("openChordsSyncWait")) {
            mainActivityInterface.setWhattodo("");
            mainActivityInterface.getOpenChordsAPI().delayedQueryServer(0);
        }

        saveIndexLog();
        progressText = null;

        // Any songs with rogue endings would've been logged, so fix if needed
        mainActivityInterface.getLoadSong().promptToFixSongs();

        return returnString.toString();
    }

    private boolean filenameIsOk(String f) {
        f = f.toLowerCase(Locale.ROOT);
        if (f.contains(".")) {
            f = f.substring(f.lastIndexOf("."));
            String badendings = ".pdf.png.jpg.jpeg.gif.jpeg.doc.docx.sqlite.db";
            return !badendings.contains(f);
        }
        return true;
    }

    private boolean isChordPro(String f) {
        f = f.toLowerCase(Locale.ROOT);
        if (f.contains(".")) {
            f = f.substring(f.lastIndexOf("."));
            String chordproendings = ".chopro.crd.chordpro.pro.cho";
            return chordproendings.contains(f);
        }
        return false;
    }

    private Song tryToFixSong(Song thisSong, Uri uri) {
        if (uri != null) {
            InputStream inputStream = mainActivityInterface.getStorageAccess().getInputStream(uri);
            if (isChordPro(thisSong.getFilename())) {
                thisSong.setFiletype("CHO");
                // This is a chordpro file
                // Load the current text contents
                try {
                    String filecontents = mainActivityInterface.getStorageAccess().readTextFileToString(inputStream);
                    thisSong.setLyrics(filecontents);
                    thisSong = mainActivityInterface.getConvertChoPro().convertTextToTags(uri, thisSong);
                } catch (Exception e) {
                    e.printStackTrace();
                }

            } else if (thisSong.getFilename().toLowerCase(Locale.ROOT).endsWith(".onsong")) {
                try {
                    thisSong.setFiletype("iOS");
                    String filecontents = mainActivityInterface.getStorageAccess().readTextFileToString(inputStream);
                    thisSong.setLyrics(filecontents);
                    thisSong = mainActivityInterface.getConvertOnSong().convertTextToTags(uri, thisSong);

                } catch (Exception e) {
                    e.printStackTrace();
                }

            } else if (mainActivityInterface.getStorageAccess().isTextFile(uri)) {
                try {
                    thisSong.setFiletype("TXT");
                    String filecontents = mainActivityInterface.getStorageAccess().readTextFileToString(inputStream);
                    thisSong.setTitle(thisSong.getFilename());
                    thisSong.setUuid(String.valueOf(UUID.randomUUID()));
                    thisSong.setAuthor("");
                    thisSong.setCopyright("");
                    thisSong.setKey("");
                    thisSong.setTimesig("");
                    thisSong.setCcli("");
                    thisSong.setLyrics(mainActivityInterface.getConvertTextSong().convertText(filecontents));


                } catch (Exception e) {
                    thisSong.setTitle(thisSong.getFilename());
                    thisSong.setUuid(String.valueOf(UUID.randomUUID()));
                    thisSong.setAuthor("");
                    thisSong.setCopyright("");
                    thisSong.setKey("");
                    thisSong.setTimesig("");
                    thisSong.setCcli("");
                    thisSong.setLyrics("");

                }
            } else {
                thisSong.setTitle(thisSong.getFilename());
                thisSong.setUuid(String.valueOf(UUID.randomUUID()));
                thisSong.setAuthor("");
                thisSong.setCopyright("");
                thisSong.setKey("");
                thisSong.setTimesig("");
                thisSong.setCcli("");
                thisSong.setLyrics("");
            }
            // Just in case there was an error, clear the inputStream
            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }

        return thisSong;
    }

    public void addStringToLogIndex(String string) {
        if (logIndexing && logIndex!=null && string!=null) {
            logIndex.append(string).append("\n");
        }
    }
    public void addArrayToLogIndex(ArrayList<String> arrayList) {
        if (logIndexing && logIndex!=null && arrayList!=null) {
            for (int i=0; i<arrayList.size(); i++) {
                logIndex.append(arrayList.get(i)).append("\n");
            }
        }
    }
    private void saveIndexLog() {
        if (logIndexing && logIndex!=null) {
            mainActivityInterface.getStorageAccess().makeSureFileIsRegistered("Settings","","songIndexLog.txt",true);
            mainActivityInterface.getStorageAccess().writeFileFromString("Settings","","songIndexLog.txt",logIndex.toString(),false);
        }
        logIndex = new StringBuilder();
    }

}
