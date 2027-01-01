package com.garethevans.church.opensongtablet.openchords;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.garethevans.church.opensongtablet.MainActivity;
import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.drummer.DrumCalculations;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.garethevans.church.opensongtablet.interfaces.RetrofitInterface;
import com.garethevans.church.opensongtablet.setprocessing.CurrentSet;
import com.garethevans.church.opensongtablet.setprocessing.SetObject;
import com.garethevans.church.opensongtablet.setprocessing.SetSlideGroupObject;
import com.garethevans.church.opensongtablet.songprocessing.SectionHeadingAliases;
import com.garethevans.church.opensongtablet.songprocessing.Song;
import com.google.gson.Gson;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.UUID;

import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class OpenChordsAPI implements Callback<OpenChordsFolderObject> {
    public static final Gson gson = new Gson();

    // This deals with intents that allow us to POST and GET synchronise with JustChords using the OpenChords interface

    private final MainActivityInterface mainActivityInterface;
    private final Context c;
    @SuppressWarnings({"unused", "FieldCanBeLocal" })
    private final String TAG = "OpenChordsAPI";
    @SuppressWarnings("FieldCanBeLocal")
    private final String getAppFolderTrigger = "opensongapp://openchords?folder=",
            openChordsApiBase = "https://openchords.net/api/v2/",
            openChordsFolderBaseShareable = "https://openchords.net/?fld=",
            songFolderUUIDsFile = "songFolderUUIDs.json";
    private boolean receivedFolderLink = false, isOwner, isReadOnly, folderIsDifferentUuid;
    private String jwtToken;
    private final java.util.regex.Pattern UUID_REGEX =
            java.util.regex.Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    // The shorter custom format (the last part is only 6 characters) is also allowed
    private final java.util.regex.Pattern CUSTOM_UUID_REGEX =
            java.util.regex.Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{6}$");

    // The retrofit, server and fragment declarations
    private RetrofitInterface retrofitInterface;
    private OpenChordsFragment openChordsFragment;
    private final String conflictCheckFile = "conflictCheck.json";
    private OpenChordsConflictCheck openChordsConflictCheck;
    private ArrayList<OpenChordsConflictObject> openChordsConflictObjects = new ArrayList<>();
    private OpenSongFolderObject openSongFolderObject;
    private ArrayList<OpenSongFolderRecordObject> openSongFolderRecordObjects = new ArrayList<>();
    private ArrayList<OpenChordsConflictItemObject> conflictItemRecords = new ArrayList<>();
    private final String openChordsUsername;
    private final String openChordsPassword;

    private final Handler delayedQueryHandler;
    private final Runnable delayedQueryRunnable = new Runnable() {
        @Override
        public void run() {
            if (openChordsFragment!=null) {
                Log.d(TAG,"Runnable - about to trigger openChordsFragment.queryOpenChordsServer()");
                openChordsFragment.queryOpenChordsServer();
            }
        }
    };
    private final Runnable resetIfNoResponseRunnable = new Runnable() {
        @Override
        public void run() {
            if (openChordsFragment!=null) {
                openChordsFragment.changeButtonsEnable(true);
            }
        }
    };
    private final long delayForQuery = 1000;

    // Used to stop us looping forever if the server keeps replying 401 (not authorised)
    private volatile int authRetries = 0;

    // The sync lists are shared, so only one thing can read or change them at a time
    private final java.util.concurrent.locks.ReentrantLock syncLock = new java.util.concurrent.locks.ReentrantLock();
    // Only the answer to the most recent query matters
    private volatile Call<OpenChordsFolderObject> currentQueryCall = null;

    // A note of the songs/sets on the server when we last queried it.
    // Used to make sure nobody else has changed the server before we upload
    private volatile String serverSignature = null;
    private static final int SERVER_UNCHANGED = 0, SERVER_CHANGED = 1, SERVER_ERROR = 2;
    private static final int MAX_AUTH_RETRIES = 1;
    private final Handler waitMessageHandler = new Handler(Looper.getMainLooper());
    private final Runnable waitMessageRunnable = new Runnable() {
        @Override
        public void run() {
            if (openChordsFragment!=null) {
                // Get the text in the message and if it still says 'Wait', clear and reset
                if (openChordsFragment.getMessage().trim().equals(c.getString(R.string.wait))) {
                    openChordsFragment.changeButtonsEnable(true);
                }
            }
        }
    };

    // Initialise the class
    public OpenChordsAPI(Context c) {
        mainActivityInterface = (MainActivityInterface) c;
        this.c = c;

        delayedQueryHandler = mainActivityInterface.getMainHandler();

        // Get the login credentials
        openChordsUsername = mainActivityInterface.getPreferences().getKey(c, "openchordsusername");
        openChordsPassword = mainActivityInterface.getPreferences().getKey(c, "openchordspassword");
        openChordsUserUuid = mainActivityInterface.getPreferences().getMyPreferenceString("openChordsUserUuid",null);

        // Old versions may have used alternative UUID format, so don't check for UUID_REGEX here
        if (openChordsUserUuid == null) {
            openChordsUserUuid = newUuid();
            mainActivityInterface.getPreferences().setMyPreferenceString("openChordsUserUuid",openChordsUserUuid);
        }

        // Get our jwtToken.  If it is notset or has expired, we will get the token when we open the fragment
        SharedPreferences prefs = c.getSharedPreferences("OpenChords", Context.MODE_PRIVATE);
        jwtToken = prefs.getString("jwtToken", "notset");
    }

    private void rebuildRetrofitInterface() {

        // Only log in debug builds, and never show the Authorization header.
        // We don't log the bodies, as they hold the password and the whole song folder
        // (change HEADERS to BODY below if you ever need to see them while testing)
        boolean debuggable = (c.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.redactHeader("Authorization");
        logging.setLevel(debuggable ? HttpLoggingInterceptor.Level.HEADERS : HttpLoggingInterceptor.Level.NONE);

        AuthInterceptor interceptor = new AuthInterceptor(jwtToken);

        // Give up cleanly if the server stops answering, rather than waiting forever
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(interceptor)
                .addInterceptor(logging)
                .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                .callTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
                .build();

        retrofitInterface = new Retrofit.Builder()
                .baseUrl(openChordsApiBase)
                .addConverterFactory(GsonConverterFactory.create())
                .client(client)
                .build().create(RetrofitInterface.class);
    }

    // New ids are made in the same (upper case) format that the OpenChords server uses
    private String newUuid() {
        return UUID.randomUUID().toString().toUpperCase(java.util.Locale.ROOT);
    }

    // For songs and sets that don't have a uuid saved yet.
    // A random one would be different every time we query, so the item would look new each time.
    // This makes the same uuid every time for the same name
    private String stableUuid(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .toString().toUpperCase(java.util.Locale.ROOT);
    }

    private boolean isValidUuid(String uuid) {
        return uuid != null && (UUID_REGEX.matcher(uuid).matches() || CUSTOM_UUID_REGEX.matcher(uuid).matches());
    }

    // The song database matches uuids exactly (upper/lower case matters), but the server and
    // this app can use different cases, so try the likely versions.  Returns null if not found
    private Song getLocalSongByUuid(String uuid) {
        if (uuid == null || uuid.isEmpty()) {
            return null;
        }
        String[] versions = {uuid, uuid.toUpperCase(java.util.Locale.ROOT), uuid.toLowerCase(java.util.Locale.ROOT)};
        for (String version : versions) {
            Song song = mainActivityInterface.getSQLiteHelper().getSongByUuid(version);
            if (song != null && song.getFilename() != null && !song.getFilename().isEmpty()) {
                return song;
            }
        }
        return null;
    }

    // A key looks like a note (A-G), an optional sharp/flat, then anything after (m, min, maj7...)
    private static final java.util.regex.Pattern KEY_PARSE_PATTERN =
            java.util.regex.Pattern.compile("^([A-Ga-g])\\s*([#\\u266Fb\\u266D]?)\\s*(.*)$");
    // The server only accepts time signatures like 4/4, 6/8 or 12/8
    private static final java.util.regex.Pattern TIMESIG_PATTERN =
            java.util.regex.Pattern.compile("^[1-9]{1,2}/[1-9]$");

    // OpenSong keeps the minor in the key (e.g. Cm).  OpenChords keeps the note in 'key' (C)
    // and whether it is minor in 'keyIsMinor' (true).  The server only accepts the note A-G
    // with an optional # or b, so anything we can't understand is left out rather than sent
    private void setOpenChordsKey(OpenChordsSong openChordsSong, String openSongKey) {
        openChordsSong.setKey(null);
        openChordsSong.setKeyIsMinor(null);
        if (openSongKey == null || openSongKey.trim().isEmpty()) {
            return;
        }
        java.util.regex.Matcher matcher = KEY_PARSE_PATTERN.matcher(openSongKey.trim());
        if (!matcher.matches()) {
            Log.w(TAG, "Couldn't understand the key: " + openSongKey);
            return;
        }
        String note = matcher.group(1).toUpperCase(java.util.Locale.ROOT);
        String accidental = matcher.group(2);
        if (accidental.equals("\u266F")) {
            accidental = "#";
        } else if (accidental.equals("\u266D")) {
            accidental = "b";
        }
        // Anything after the note is minor if it starts with m (m, min, minor, m7) but not maj/major
        String rest = matcher.group(3).trim();
        boolean minor = (rest.startsWith("m") && !rest.toLowerCase(java.util.Locale.ROOT).startsWith("maj")) ||
                rest.toLowerCase(java.util.Locale.ROOT).startsWith("min");
        openChordsSong.setKey(note + accidental);
        openChordsSong.setKeyIsMinor(minor);
    }

    // The server only accepts the note (A-G with an optional # or b) for the key of a set item,
    // so Cm becomes C.  (The song itself already knows it is minor.)  Returns null if we can't understand it
    private String noteOnlyKey(String key) {
        OpenChordsSong temp = new OpenChordsSong();
        setOpenChordsKey(temp, key);
        return temp.getKey();
    }

    // The other way.  Put the m back on the end if the key is minor (without doubling it up)
    private String keyWithMinor(String key, Boolean isMinor) {
        if (key == null) {
            return null;
        }
        key = key.trim();
        if (!key.isEmpty() && isMinor != null && isMinor && !key.endsWith("m")) {
            return key + "m";
        }
        return key;
    }

    // The server checks some song fields, and a bad one can make the whole folder upload fail
    private void validateSongFieldsForUpload(OpenChordsSong song) {
        String timeSignature = song.getTimeSignature();
        if (timeSignature != null && !TIMESIG_PATTERN.matcher(timeSignature).matches()) {
            Log.w(TAG, "Leaving out the time signature the server won't accept: " + timeSignature + " on " + song.getTitle());
            song.setTimeSignature(null);
        }
    }

    // Run something on a background thread, but only when nothing else is using the sync lists
    private void runSync(Runnable runnable) {
        mainActivityInterface.getThreadPoolExecutor().execute(() -> {
            syncLock.lock();
            try {
                runnable.run();
            } finally {
                syncLock.unlock();
            }
        });
    }

    // The name we give a set item when the song can't be found on this device
    private static final String MISSING_SONG_PREFIX = "Missing song [";

    // If this is one of those placeholder names, return the song id inside it (otherwise null)
    private String getMissingSongId(String name) {
        if (name == null) {
            return null;
        }
        name = name.trim();
        if (name.startsWith(MISSING_SONG_PREFIX) && name.endsWith("]")) {
            String id = name.substring(MISSING_SONG_PREFIX.length(), name.length() - 1).trim();
            return id.isEmpty() ? null : id;
        }
        return null;
    }

    // A song in a set is only a song id on the server.  We also keep a small note of the folder and
    // filename (in the item's customData), so the song can be found again if the id doesn't match
    private static final String SONG_HINT_PREFIX = "opensong:";

    private String buildSongHint(SetSlideGroupObject slideGroupObject) {
        if (slideGroupObject == null || slideGroupObject.getName() == null || slideGroupObject.getName().trim().isEmpty()) {
            return null;
        }
        try {
            org.json.JSONObject hint = new org.json.JSONObject();
            hint.put("p", slideGroupObject.getPath() == null ? "" : slideGroupObject.getPath());
            hint.put("n", slideGroupObject.getName());
            hint.put("k", slideGroupObject.getPrefKey() == null ? "" : slideGroupObject.getPrefKey());
            return SONG_HINT_PREFIX + hint;
        } catch (org.json.JSONException e) {
            return null;
        }
    }

    // Returns {folder, filename, key} from the note, or null if there isn't a usable one
    private String[] getSongHint(String customData) {
        if (customData == null || !customData.startsWith(SONG_HINT_PREFIX)) {
            return null;
        }
        try {
            org.json.JSONObject hint = new org.json.JSONObject(customData.substring(SONG_HINT_PREFIX.length()));
            String filename = hint.optString("n", "").trim();
            if (filename.isEmpty()) {
                return null;
            }
            // Like the path in a set file.  Nothing or / means the main folder
            String folder = hint.optString("p", "").trim();
            if (folder.endsWith("/")) {
                folder = folder.substring(0, folder.length() - 1);
            }
            if (folder.isEmpty()) {
                folder = mainActivityInterface.getMainfoldername();
            }
            return new String[]{folder, filename, hint.optString("k", "")};
        } catch (Exception e) {
            return null;
        }
    }

    // Tell the user something went wrong and let them use the screen again
    // Safe to call from any thread
    private void abortQuery(int messageResId) {
        abortQuery(c.getString(messageResId));
    }
    private void abortQuery(String message) {
        mainActivityInterface.getMainHandler().post(() -> {
            mainActivityInterface.getShowToast().doIt(message);
            if (openChordsFragment != null && openChordsFragment.isAdded()) {
                openChordsFragment.changeButtonsEnable(true);
            }
        });
    }

    // The server explains errors in a small json object, e.g. {"message":"JSON validation error..."}
    // Returns an empty string if there isn't anything we can show
    private String getServerMessage(String json) {
        if (json == null || json.trim().isEmpty()) {
            return "";
        }
        try {
            OpenChordsReturnMessageObject returnMessage = gson.fromJson(json, OpenChordsReturnMessageObject.class);
            String message = null;
            if (returnMessage != null) {
                message = returnMessage.getMessage() != null ? returnMessage.getMessage() : returnMessage.getError();
            }
            if (message == null) {
                return "";
            }
            message = message.trim();
            return message.length() > 300 ? message.substring(0, 300) + "..." : message;
        } catch (Exception e) {
            return "";
        }
    }

    // This deals with getting permissions/token from the OpenChords server
    private void getJwtToken() {
        if (openChordsUsername == null || openChordsUsername.isEmpty() ||
                openChordsPassword == null || openChordsPassword.isEmpty()) {
            Log.e(TAG, "No OpenChords username/password set, so we can't log in");
            authRetries = 0;
            abortQuery(R.string.network_error);
            return;
        }

        @SuppressLint("HardwareIds") OpenChordsLoginRequest loginRequest = new OpenChordsLoginRequest(openChordsUsername,
                openChordsPassword, Settings.Secure.getString(c.getContentResolver(),
                Settings.Secure.ANDROID_ID));

        if (retrofitInterface == null) {
            rebuildRetrofitInterface();
        }

        Call<OpenChordsLoginResponse> call = retrofitInterface.getAuthToken(loginRequest);
        call.enqueue(new Callback<OpenChordsLoginResponse>() {
            @Override
            public void onResponse(@NonNull Call<OpenChordsLoginResponse> call, @NonNull Response<OpenChordsLoginResponse> response) {
                receivedResponse();
                OpenChordsLoginResponse loginResponse = response.body();
                if (response.isSuccessful() && loginResponse != null &&
                        loginResponse.getToken() != null && !loginResponse.getToken().isEmpty()) {
                    jwtToken = loginResponse.getToken();

                    SharedPreferences prefs = c.getSharedPreferences("OpenChords", Context.MODE_PRIVATE);
                    prefs.edit().putString("jwtToken", jwtToken).apply();

                    rebuildRetrofitInterface();

                    // Now we know we have the permissions, query again after a delay
                    delayedQueryServer(delayForQuery);
                } else {
                    // Login failed (e.g. wrong username/password) or we got no token
                    Log.e(TAG, "Login failed, code " + response.code());
                    authRetries = 0;
                    abortQuery(R.string.network_error);
                }
            }

            @Override
            public void onFailure(@NonNull Call<OpenChordsLoginResponse> call, @NonNull Throwable t) {
                // We received a response (even though it was a failure!)
                receivedResponse();
                Log.e(TAG, "Login request failed", t);
                authRetries = 0;

                // Alert the user to the error and allow the user interaction again
                abortQuery(R.string.sync_server_noresponse_error);
            }
        });
    }

    public void initialiseRecords() {
        // Deal with the OpenSongFolderObject
        loadAndCheckOpenSongFolderObject();

        // Deal with the conflict check json
        loadConflictObject();
    }

    public void initialiseOpenChordsFolderAndUuid() {
        // If we got here via an intent, we should look for a local folder matching the intent uuid
        if (receivedFolderLink) {
            // Look to see if we have a folder that matches the uuid already
            // The uuid was set in the intent already, so don't update that
            // Set our foldername to null or the matching folder
            openChordsFolderName = getOpenSongFolderNameFromUUID(openChordsFolderUuid);
            // If this isn't null, then we have a matching folder, so we can set that name
            // If it is null, we will get the new folder name from the server later
            if (openChordsFolderName != null) {
                // Because we have a matching folder, we want to save our new preference
                mainActivityInterface.getPreferences().setMyPreferenceString(
                        "openChordsFolderName", openChordsFolderName);
            }
            // If we come to the openChordsFragment again, we will use our preference instead
            // (unless we receive an intent again)
            receivedFolderLink = false;
        } else {
            // We set this using a local folder, so just find the uuid using our save preference
            openChordsFolderName = mainActivityInterface.getPreferences().getMyPreferenceString(
                    "openChordsFolderName", mainActivityInterface.getMainfoldername());
            openChordsFolderUuid = getOpenSongFolderUuidFromName(openChordsFolderName);
        }
    }

    // Get a reference to the openChordsFragment
    public void setOpenChordsFragment(OpenChordsFragment openChordsFragment) {
        this.openChordsFragment = openChordsFragment;
    }

    public void setReceivedFolderLink(boolean receivedFolderLink) {
        this.receivedFolderLink = receivedFolderLink;
    }

    // The objects retrieved from the server
    private OpenChordsFolderObject serverFolder;
    private String openChordsFolderName, openChordsFolderUuid, openChordsUserUuid, localFolderName;
    private ArrayList<OpenChordsSong> serverSongs = new ArrayList<>();
    private ArrayList<OpenChordsSetList> serverSetLists = new ArrayList<>();
    private ArrayList<OpenChordsTag> serverTags = new ArrayList<>();
    private final ArrayList<OpenChordsTag> newTagsForUpload = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> serverSongsCompareObjects = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> serverSetListsCompareObjects = new ArrayList<>();

    // The local objects
    private final ArrayList<OpenChordsSong> localSongs = new ArrayList<>();
    private final ArrayList<OpenChordsSetList> localSetLists = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> localSongsCompareObjects = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> localSetListsCompareObjects = new ArrayList<>();

    // The objects that hold the differences between the local and server
    private final ArrayList<OpenChordsCompareObject> songsNotOnLocal = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> setListsNotOnLocal = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> songsNotOnServer = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> setListsNotOnServer = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> songsOnLocalOlder = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> setListsOnLocalOlder = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> songsOnServerOlder = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> setListsOnServerOlder = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> localSongNeedsServerUUID = new ArrayList<>();
    private final ArrayList<OpenChordsCompareObject> localSetListNeedsServerUUID = new ArrayList<>();

    // The objects for uploading
    private ArrayList<OpenChordsSong> songsForUpload = new ArrayList<>();
    private ArrayList<OpenChordsSetList> setsForUpload = new ArrayList<>();
    private ArrayList<OpenChordsTag> tagsForUpload = new ArrayList<>();

    // The variables used to display counts
    private int songsNotOnLocalCount = 0, songsNotOnServerCount = 0,
            songsOnLocalOlderCount = 0, songsOnServerOlderCount = 0, setListsNotOnLocalCount = 0,
            setListsNotOnServerCount = 0, setListsOnLocalOlderCount = 0, setListsOnServerOlderCount = 0;
    @SuppressWarnings({"unused", "FieldCanBeLocal" })
    private int songsWithNoChangesCount = 0, setListsWithNoChangesCount = 0;

    // Get and set the folder information
    public void getFolderContentsFromUUID() {
        receivedFolderLink = false;
        if (openChordsFolderUuid == null || openChordsFolderUuid.isEmpty()) {
            // Retrofit throws an exception if we pass it a null path value
            Log.e(TAG, "No folder uuid, so we can't query the server");
            receivedResponse();
            if (openChordsFragment != null) {
                openChordsFragment.changeButtonsEnable(true);
            }
            return;
        }
        if (retrofitInterface==null) {
            rebuildRetrofitInterface();
        }
        // Only the latest query matters, so cancel an earlier one that hasn't finished
        Call<OpenChordsFolderObject> previousCall = currentQueryCall;
        if (previousCall != null) {
            previousCall.cancel();
        }
        Call<OpenChordsFolderObject> call = retrofitInterface.getOpenChordsFolder(openChordsFolderUuid, openChordsUserUuid);
        currentQueryCall = call;
        call.enqueue(this);
    }

    public String getAppFolderTrigger() {
        return getAppFolderTrigger;
    }

    public String getOpenChordsFolderName() {
        return openChordsFolderName;
    }

    public String getOpenChordsFolderUuid() {
        return openChordsFolderUuid;
    }

    public Bitmap getOpenChordsQRCode() {
        QRCodeWriter writer = new QRCodeWriter();
        try {
            BitMatrix bitMatrix = writer.encode(getOpenChordsAddress(), BarcodeFormat.QR_CODE, 800, 800);

            int w = bitMatrix.getWidth();
            int h = bitMatrix.getHeight();
            int[] pixels = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    pixels[y * w + x] = bitMatrix.get(x, y) ? Color.BLACK : Color.WHITE;
                }
            }

            Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
            return bitmap;
        } catch (Exception e) {
            mainActivityInterface.getStorageAccess().updateCrashLog(e.toString());
            return null;
        }
    }

    public String getOpenChordsAddress() {
        // The OpenChords shareable link
        return openChordsFolderBaseShareable + openChordsFolderUuid;
    }

    public void setOpenChordsFolderUuid(String openChordsFolderUuid) {
        this.openChordsFolderUuid = openChordsFolderUuid;
    }

    public void setOpenChordsFolderName(String openChordsFolderName) {
        this.openChordsFolderName = openChordsFolderName;
        mainActivityInterface.getPreferences().setMyPreferenceString(
                "openChordsFolderName", openChordsFolderName);
    }

    public String getOpenChordsUserUuid() {
        return openChordsUserUuid;
    }

    public void setOpenChordsUserUuid(String newUserUuid) {
        if (!isValidUuid(newUserUuid)) {
            Log.e(TAG, "Not a valid user uuid, so keeping the existing one");
            return;
        }
        this.openChordsUserUuid = newUserUuid;
        mainActivityInterface.getPreferences().setMyPreferenceString("openChordsUserUuid", newUserUuid);
    }

    public String getLocalFolderName() {
        if (localFolderName == null) {
            return openChordsFolderName;
        } else {
            return localFolderName;
        }
    }

    public void setLocalFolderName(String localFolderName) {
        Log.d(TAG,"setLocalFolderName("+localFolderName+")");
        if (localFolderName == null || localFolderName.isEmpty()) {
            this.localFolderName = openChordsFolderName;
        } else {
            this.localFolderName = localFolderName;
        }
    }

    // Create the local objects and populate the localCompareObjects
    private void createLocalCompareObjects() {
        // This creates OpenChords formatted songs, sets, tags from local files
        // Get a list of songs in this local folder
        // If we have received a folder from the server, we need to match it
        if (openChordsFolderName!=null && !openChordsFolderName.isEmpty()) {
            localFolderName = openChordsFolderName;
        }

        if (localFolderName != null) {
            ArrayList<Song> localOpenSongSongs = mainActivityInterface.getSQLiteHelper().openChordsSyncGetSongsFromFolder(getLocalFolderName());
            // For each found song, create an OpenChordsSong object and add it to the array
            for (int i = 0; i < localOpenSongSongs.size(); i++) {
                Song localOpenSongSong = localOpenSongSongs.get(i);
                // Only allow xml songs (no PDF/images)
                if (!mainActivityInterface.getStorageAccess().isIMGorPDF(localOpenSongSong)) {
                    updateProgress(c.getString(R.string.sync_checking_local_item) + "\n" + "(" + (i+1) + "/" + localOpenSongSongs.size()+") "+ localOpenSongSong.getTitle());
                    localSongs.add(convertOpenSongToOpenChords(localOpenSongSong));
                    localSongsCompareObjects.add(createOpenChordsCompareObject(localOpenSongSong.getUuid(),
                            localOpenSongSong.getFilename(), localOpenSongSong.getLastModified(), "song"));
                }
            }
            if (!localSongs.isEmpty()) {
                removePointlessStuffFromSongs(localSongs);
            }

            // Go through our sets and look for sets with a category matching OpenChords
            ArrayList<String> setNames = mainActivityInterface.getStorageAccess().listFilesInFolder("Sets", "");
            if (setNames != null && !setNames.isEmpty()) {
                for (int i = 0; i < setNames.size(); i++) {
                    String setName = setNames.get(i);
                    if (setName!=null && setName.startsWith(getOpenSongSetCategoryStart())) {
                        OpenChordsSetList openChordsSetList = convertOpenSongSetToOpenChordsSetList(setName);
                        if (openChordsSetList!=null && openChordsSetList.getTitle()!=null) {
                            openChordsSetList.setTitle(openChordsSetList.getTitle().replace("¦¦", "|"));
                            localSetLists.add(openChordsSetList);
                            localSetListsCompareObjects.add(createOpenChordsCompareObject(openChordsSetList.getId(), openChordsSetList.getTitle(), openChordsSetList.getLastUpdated(), "set"));
                        }
                    }
                }
            }
            if (!localSetLists.isEmpty()) {
                removePointlessStuffFromSetLists(localSetLists);
            }
        }
    }

    private void createServerCompareObjects() {
        // This goes through the server objects and converts them to compareObjects
        for (int i = 0; i < serverSongs.size(); i++) {
            OpenChordsSong serverObject = serverSongs.get(i);
            serverSongsCompareObjects.add(createOpenChordsCompareObject(serverObject.getId(), serverObject.getTitle(), serverObject.getLastUpdated(), "song"));
        }
        for (int i = 0; i < serverSetLists.size(); i++) {
            OpenChordsSetList serverObject = serverSetLists.get(i);
            serverSetListsCompareObjects.add(createOpenChordsCompareObject(serverObject.getId(), serverObject.getTitle(), serverObject.getLastUpdated(), "set"));
        }
    }

    private OpenChordsCompareObject createOpenChordsCompareObject(String uuid, String title,
                                                                  String lastModified, String type) {
        OpenChordsCompareObject openChordsCompareObject = new OpenChordsCompareObject();
        openChordsCompareObject.setUuid(uuid);
        String newTitle = jsonNullIfEmpty(title);
        if (newTitle!=null) {
            newTitle = newTitle.replace("|","¦¦");
        }
        openChordsCompareObject.setTitle(newTitle);
        openChordsCompareObject.setLastModified(lastModified);
        openChordsCompareObject.setType(type);

        return openChordsCompareObject;
    }

    // The comparison information between the server and local
    // Times can differ by a little because the server keeps whole seconds, so allow for that
    private static final long TIME_TOLERANCE_SECONDS = 2;

    // The key used to match uuids (case doesn't matter).  Returns null if there isn't a usable uuid
    private String uuidKey(String uuid) {
        if (uuid == null || uuid.trim().isEmpty()) {
            return null;
        }
        return uuid.trim().toLowerCase(java.util.Locale.ROOT);
    }

    // Returns 1 if the local item is newer (so the server needs updated),
    // -1 if the server item is newer (so the local needs updated), or 0 if there is no real difference
    private int compareLastModified(OpenChordsCompareObject localObject, OpenChordsCompareObject serverObject) {
        long local = getLastModifiedLong(localObject) / 1000;
        long server = getLastModifiedLong(serverObject) / 1000;
        if (local == 0 && server == 0) {
            return 0;
        } else if (server == 0) {
            // Only the local one has a date, so the server needs updated
            return 1;
        } else if (local == 0) {
            // Only the server one has a date, so the local needs updated
            return -1;
        } else if (Math.abs(local - server) <= TIME_TOLERANCE_SECONDS) {
            return 0;
        }
        return local > server ? 1 : -1;
    }

    // Compare the local and server songs in one go
    private void compareSongs() {
        java.util.HashMap<String, OpenChordsCompareObject> localByUuid = new java.util.HashMap<>();
        for (OpenChordsCompareObject localObject : localSongsCompareObjects) {
            String key = uuidKey(localObject.getUuid());
            if (key != null && !localByUuid.containsKey(key)) {
                localByUuid.put(key, localObject);
            }
        }
        java.util.HashSet<OpenChordsCompareObject> matchedLocal = new java.util.HashSet<>();
        ArrayList<OpenChordsCompareObject> serverNotMatched = new ArrayList<>();

        // First match on uuid
        for (OpenChordsCompareObject serverObject : serverSongsCompareObjects) {
            OpenChordsCompareObject localObject = localByUuid.get(uuidKey(serverObject.getUuid()));
            if (localObject == null) {
                serverNotMatched.add(serverObject);
            } else if (matchedLocal.add(localObject)) {
                int result = compareLastModified(localObject, serverObject);
                if (result > 0) {
                    songsOnServerOlder.add(localObject);
                } else if (result < 0) {
                    songsOnLocalOlder.add(serverObject);
                }
            }
        }

        // Anything left might be the same song with a different uuid
        // (same title and the same modified time).  If so, we only need to adopt the server uuid
        for (OpenChordsCompareObject serverObject : serverNotMatched) {
            OpenChordsCompareObject sameSong = null;
            if (serverObject.getTitle() != null && getLastModifiedLong(serverObject) > 0) {
                for (OpenChordsCompareObject localObject : localSongsCompareObjects) {
                    if (!matchedLocal.contains(localObject) &&
                            serverObject.getTitle().equals(localObject.getTitle()) &&
                            getLastModifiedLong(localObject) > 0 &&
                            compareLastModified(localObject, serverObject) == 0) {
                        sameSong = localObject;
                        break;
                    }
                }
            }
            if (sameSong != null) {
                matchedLocal.add(sameSong);
                localSongNeedsServerUUID.add(serverObject);
            } else {
                songsNotOnLocal.add(serverObject);
            }
        }

        // Any local songs we haven't matched aren't on the server
        for (OpenChordsCompareObject localObject : localSongsCompareObjects) {
            if (!matchedLocal.contains(localObject)) {
                songsNotOnServer.add(localObject);
            }
        }
    }

    // Compare the local and server sets in one go.  Sets can match on uuid or title
    private void compareSets() {
        java.util.HashMap<String, OpenChordsCompareObject> localByUuid = new java.util.HashMap<>();
        java.util.HashMap<String, OpenChordsCompareObject> localByTitle = new java.util.HashMap<>();
        for (OpenChordsCompareObject localObject : localSetListsCompareObjects) {
            String key = uuidKey(localObject.getUuid());
            if (key != null && !localByUuid.containsKey(key)) {
                localByUuid.put(key, localObject);
            }
            if (localObject.getTitle() != null && !localByTitle.containsKey(localObject.getTitle())) {
                localByTitle.put(localObject.getTitle(), localObject);
            }
        }
        java.util.HashSet<OpenChordsCompareObject> matchedLocal = new java.util.HashSet<>();

        for (OpenChordsCompareObject serverObject : serverSetListsCompareObjects) {
            OpenChordsCompareObject localObject = localByUuid.get(uuidKey(serverObject.getUuid()));
            boolean matchedByTitle = false;
            if (localObject == null && serverObject.getTitle() != null) {
                OpenChordsCompareObject titleMatch = localByTitle.get(serverObject.getTitle());
                if (titleMatch != null && !matchedLocal.contains(titleMatch)) {
                    localObject = titleMatch;
                    matchedByTitle = true;
                }
            }

            if (localObject == null) {
                setListsNotOnLocal.add(serverObject);
            } else if (matchedLocal.add(localObject)) {
                if (matchedByTitle) {
                    // The same set, but we need to adopt the server uuid
                    localSetListNeedsServerUUID.add(serverObject);
                }
                int result = compareLastModified(localObject, serverObject);
                if (result > 0) {
                    setListsOnServerOlder.add(localObject);
                } else if (result < 0) {
                    setListsOnLocalOlder.add(serverObject);
                }
            }
        }

        // Any local sets we haven't matched aren't on the server
        for (OpenChordsCompareObject localObject : localSetListsCompareObjects) {
            if (!matchedLocal.contains(localObject) && localObject.getTitle() != null) {
                setListsNotOnServer.add(localObject);
            }
        }
    }

    public int getSongsNotOnLocalCount() {
        songsNotOnLocalCount = songsNotOnLocal.size();
        return songsNotOnLocalCount;
    }

    public int getSongsNotOnServerCount() {
        songsNotOnServerCount = songsNotOnServer.size();
        return songsNotOnServerCount;
    }

    public int getSongsOnLocalOlderCount() {
        songsOnLocalOlderCount = songsOnLocalOlder.size();
        return songsOnLocalOlderCount;
    }

    public int getSongsOnServerOlderCount() {
        songsOnServerOlderCount = songsOnServerOlder.size();
        return songsOnServerOlderCount;
    }

    public int getSetListsNotOnLocalCount() {
        setListsNotOnLocalCount = setListsNotOnLocal.size();
        return setListsNotOnLocalCount;
    }

    public int getSetListsNotOnServerCount() {
        setListsNotOnServerCount = setListsNotOnServer.size();
        return setListsNotOnServerCount;
    }

    public int getSetListsOnLocalOlderCount() {
        setListsOnLocalOlderCount = setListsOnLocalOlder.size();
        return setListsOnLocalOlderCount;
    }

    public int getSetListsOnServerOlderCount() {
        setListsOnServerOlderCount = setListsOnServerOlder.size();
        return setListsOnServerOlderCount;
    }

    public int getUploadCount() {
        return getSongsNotOnServerCount() + getSongsOnServerOlderCount() +
                getSetListsNotOnServerCount() + getSetListsOnServerOlderCount() +
                getSongsNotOnLocalCount() + getSetListsNotOnLocalCount();
    }

    public int getDownloadCount() {
        return getSongsNotOnLocalCount() + getSongsOnLocalOlderCount() +
                getSetListsNotOnLocalCount() + getSetListsOnLocalOlderCount() +
                getSongsNotOnServerCount() + getSetListsNotOnServerCount();
    }

    public String getSongsNotOnLocalString() {
        return getStringFromCompareObjects(songsNotOnLocal);
    }

    public String getSongsNotOnServerString() {
        return getStringFromCompareObjects(songsNotOnServer);
    }

    public String getSongsOnLocalOlderString() {
        return getStringFromCompareObjects(songsOnLocalOlder);
    }

    public String getSongsOnServerOlderString() {
        return getStringFromCompareObjects(songsOnServerOlder);
    }

    public String getSetListsNotOnLocalString() {
        return getStringFromCompareObjects(setListsNotOnLocal);
    }

    public String getSetListsNotOnServerString() {
        return getStringFromCompareObjects(setListsNotOnServer);
    }

    public String getSetListsOnLocalOlderString() {
        return getStringFromCompareObjects(setListsOnLocalOlder);
    }

    public String getSetListsOnServerOlderString() {
        return getStringFromCompareObjects(setListsOnServerOlder);
    }

    // The same lists as above, but as separate titles.  Use these when you need each title on its own,
    // as a title can contain a comma (so splitting the strings above would break it into pieces)
    public ArrayList<String> getSongsNotOnLocalTitles() {
        return getTitlesFromCompareObjects(songsNotOnLocal);
    }

    public ArrayList<String> getSongsNotOnServerTitles() {
        return getTitlesFromCompareObjects(songsNotOnServer);
    }

    public ArrayList<String> getSongsOnLocalOlderTitles() {
        return getTitlesFromCompareObjects(songsOnLocalOlder);
    }

    public ArrayList<String> getSongsOnServerOlderTitles() {
        return getTitlesFromCompareObjects(songsOnServerOlder);
    }

    public ArrayList<String> getSetListsNotOnLocalTitles() {
        return getTitlesFromCompareObjects(setListsNotOnLocal);
    }

    public ArrayList<String> getSetListsNotOnServerTitles() {
        return getTitlesFromCompareObjects(setListsNotOnServer);
    }

    public ArrayList<String> getSetListsOnLocalOlderTitles() {
        return getTitlesFromCompareObjects(setListsOnLocalOlder);
    }

    public ArrayList<String> getSetListsOnServerOlderTitles() {
        return getTitlesFromCompareObjects(setListsOnServerOlder);
    }

    // Sets can use songs that aren't in the folder we are syncing.  The set still rebuilds on devices
    // that have those songs, but other apps (e.g. JustChords) will show them as missing.
    // Returns each local set that uses songs outside the folder, with how many it uses.
    // checkNew = sets not on the server yet, checkUpdated = sets that need updating on the server,
    // checkAll = every local set (e.g. for a force push)
    public java.util.LinkedHashMap<String, Integer> getSetListsUsingSongsOutsideFolder(boolean checkNew, boolean checkUpdated, boolean checkAll) {
        java.util.LinkedHashMap<String, Integer> result = new java.util.LinkedHashMap<>();

        // Don't make the screen wait if a query or sync is busy with the lists.  We just won't warn
        if (!syncLock.tryLock()) {
            return result;
        }
        try {
            // The songs that are in the folder we are syncing (locally and on the server)
            java.util.HashSet<String> folderSongIds = new java.util.HashSet<>();
            if (localSongs != null) {
                for (OpenChordsSong song : localSongs) {
                    String key = song == null ? null : uuidKey(song.getId());
                    if (key != null) {
                        folderSongIds.add(key);
                    }
                }
            }
            if (serverSongs != null) {
                for (OpenChordsSong song : serverSongs) {
                    String key = song == null ? null : uuidKey(song.getId());
                    if (key != null) {
                        folderSongIds.add(key);
                    }
                }
            }

            // The sets we are interested in
            java.util.HashSet<String> setTitles = null;
            if (!checkAll) {
                setTitles = new java.util.HashSet<>();
                if (checkNew) {
                    setTitles.addAll(getSetListsNotOnServerTitles());
                }
                if (checkUpdated) {
                    setTitles.addAll(getSetListsOnServerOlderTitles());
                }
            }

            if (localSetLists != null) {
                for (OpenChordsSetList setList : localSetLists) {
                    if (setList == null || setList.getItems() == null) {
                        continue;
                    }
                    String title = setList.getTitle() == null ? "" : setList.getTitle().trim().replace("¦¦", "|");
                    if (setTitles != null && !setTitles.contains(title)) {
                        continue;
                    }
                    int outside = 0;
                    for (OpenChordsSetListItem item : setList.getItems()) {
                        if (item != null && "song".equals(item.getType()) && item.getSongItem() != null) {
                            String key = uuidKey(item.getSongItem().getSongId());
                            // Songs we couldn't find (placeholders) also count, as they aren't in the folder
                            if (key == null || !folderSongIds.contains(key)) {
                                outside++;
                            }
                        }
                    }
                    if (outside > 0) {
                        result.put(title, outside);
                    }
                }
            }
        } finally {
            syncLock.unlock();
        }
        return result;
    }

    private ArrayList<String> getTitlesFromCompareObjects(ArrayList<OpenChordsCompareObject> compareObjects) {
        ArrayList<String> titles = new ArrayList<>();
        if (compareObjects != null) {
            for (OpenChordsCompareObject compareObject : compareObjects) {
                if (compareObject != null && compareObject.getTitle() != null &&
                        !compareObject.getTitle().trim().isEmpty()) {
                    titles.add(compareObject.getTitle().trim());
                }
            }
        }
        return titles;
    }

    public String getStringFromCompareObjects(ArrayList<OpenChordsCompareObject> compareObjects) {
        StringBuilder stringBuilder = new StringBuilder();
        for (int i = 0; i < compareObjects.size(); i++) {
            OpenChordsCompareObject compareObject = compareObjects.get(i);
            if (compareObject.getTitle() != null) {
                stringBuilder.append(compareObject.getTitle().trim()).append(", ");
            }
        }
        String string = stringBuilder.toString();
        if (string.endsWith(", ")) {
            string = string.substring(0, string.lastIndexOf(", "));
        }
        return string;
    }


    // The callbacks from the server
    @Override
    public void onResponse(@NonNull Call call, @NonNull Response response) {
        if (call != currentQueryCall) {
            Log.d(TAG, "Ignoring the answer to an old query");
            return;
        }
        runSync(() -> {
            if (call != currentQueryCall) {
                // A newer query was sent while this one was waiting its turn
                Log.d(TAG, "Ignoring the answer to an old query");
                return;
            }
            receivedResponse();
            Log.d(TAG,"response.code():"+response.code());

            int code = response.code();
            // 204/404 mean the folder isn't on the server yet (that isn't an error)
            boolean folderMissing = (code == 204 || code == 404);

            if (code == 401) {
                // Token missing/expired. Log in again, but only once per query so we can't loop forever
                if (authRetries < MAX_AUTH_RETRIES) {
                    authRetries++;
                    Log.d(TAG, "401 received, getting a new auth token");
                    getJwtToken();   // this also sends a query to try again afterwards
                } else {
                    Log.e(TAG, "401 received again after logging in - giving up");
                    authRetries = 0;
                    abortQuery(R.string.network_error);
                }

            } else if (!response.isSuccessful() && !folderMissing) {
                // Some other error (e.g. 403 or 500).
                // Don't touch the sync info, as this doesn't mean the folder is empty
                Log.e(TAG, "Query failed with code " + code);
                authRetries = 0;
                abortQuery(R.string.network_error);

            } else {
                authRetries = 0;
                Log.d(TAG,"server returned success for query");
                // Make sure we create a conflictObject for the folder if it doesn't exist
                checkForConflictObject();

                // Update the query time
                updateConflictItem("lastQuery");
                updateConflictFile();

                // Reset the list of objects found in the local and server and any differences
                clearSyncObjects();

                if (response.isSuccessful()) {
                    Log.d(TAG,"response:"+response);
                    serverFolder = (OpenChordsFolderObject) response.body();
                    folderIsDifferentUuid = false;

                    if (serverFolder != null) {
                        // Lets get the server objects we have found!
                        updateProgress(c.getString(R.string.sync_reading_remote_folder) + "\n");

                        doTestingFileWriteCheck(serverFolder,"ReceivedFolder.json");

                        // Decide if we are the folder owner
                        if (serverFolder.getIsOwner()!=null) {
                            isOwner = serverFolder.getIsOwner();
                        } else {
                            isOwner = true;
                        }
                        Log.d(TAG,"isOwner:"+isOwner);

                        // Decide if the folder is marked as read only
                        if (serverFolder.getReadonly()!=null) {
                            isReadOnly = serverFolder.getReadonly();
                        } else {
                            isReadOnly = false;
                        }
                        Log.d(TAG,"isReadOnly:"+isReadOnly);

                        if (serverFolder.getTitle() != null && !serverFolder.getTitle().isEmpty()) {
                            openChordsFolderName = mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(serverFolder.getTitle());
                            Log.d(TAG,"openChordsFolderName:"+openChordsFolderName);

                            if (serverTags==null) {
                                serverTags = new ArrayList<>();
                            }
                            serverTags.clear();
                            ArrayList<OpenChordsTag> tempServerTags = serverFolder.getTags();
                            if (tempServerTags==null) {
                                tempServerTags = new ArrayList<>();
                            }

                            // Since JC and OpenChords are the boss of the tag and the uuids, remove duplicates
                            // OpenSongApp simply copies the uuids of the server values
                            // This also strips out duplicates

                            StringBuilder serverTagsCheck = new StringBuilder();
                            for (int i=0; i<tempServerTags.size(); i++) {
                                String thisTagTitle = tempServerTags.get(i).getTitle()+"\n";
                                if (!serverTagsCheck.toString().contains(thisTagTitle)) {
                                    serverTagsCheck.append(thisTagTitle);
                                    serverTags.add(tempServerTags.get(i));
                                }
                            }

                            serverSongs = serverFolder.getSongs();
                            if (serverSongs == null) {
                                serverSongs = new ArrayList<>();
                            }
                            removePointlessStuffFromSongs(serverSongs);
                            serverSetLists = serverFolder.getSetLists();
                            if (serverSetLists == null) {
                                serverSetLists = new ArrayList<>();
                            }
                            removePointlessStuffFromSetLists(serverSetLists);

                            // Now create the server compare objects
                            createServerCompareObjects();
                        } else {
                            // This folder doesn't exist on the server
                            serverFolder = null;
                            serverSongs.clear();
                            serverTags.clear();
                            serverSetLists.clear();
                        }
                    }

                } else {
                    serverFolder = null;
                    serverSongs.clear();
                    serverTags.clear();
                    serverSetLists.clear();
                }

                // Remember what the server looks like now (so we can check before uploading)
                serverSignature = buildServerSignature(serverSongs, serverSetLists);

                // Now compare the local and server objects
                updateProgress(c.getString(R.string.sync_comparing_local_and_remote) + "\n");

                boolean haveFolder = false;
                // Do we have a local folder with the same UUID
                String localFolderName = getOpenSongFolderNameFromUUID(openChordsFolderUuid);
                if (localFolderName == null) {
                    // We don't have a folder with this UUID.
                    // Let's check if we have a folder with the same name
                    for (int i = 0; i < openSongFolderRecordObjects.size(); i++) {
                        OpenSongFolderRecordObject openSongFolderRecordObject = openSongFolderRecordObjects.get(i);
                        if (openSongFolderRecordObject.getFolderName() != null && openSongFolderRecordObject.getFolderName().equals(openChordsFolderName)) {
                            // We have this folder, but the uuid is wrong!
                            // Change the UUID and then tell the user
                            openSongFolderRecordObject.setFolderUuid(openChordsFolderUuid);
                            openSongFolderRecordObject.setFolderOwnerUuid(openChordsFolderUuid);
                            saveOpenSongFolderObject();
                            folderIsDifferentUuid = true;
                            haveFolder = true;
                            break;
                        }
                    }
                } else {
                    haveFolder = true;
                }
                // Check we don't somehow have a local folder with the same uuid, but different name
                if (!haveFolder) {
                    for (int i = 0; i < openSongFolderRecordObjects.size(); i++) {
                        OpenSongFolderRecordObject openSongFolderRecordObject = openSongFolderRecordObjects.get(i);
                        if (openSongFolderRecordObject.getFolderUuid() != null &&
                                openSongFolderRecordObject.getFolderUuid().equalsIgnoreCase(openChordsFolderUuid)) {
                            // We have somehow managed to have no folder names that match,
                            // However, one of our folders (different name) has the same uuid as the OpenChords folder
                            // We need to change the id of the offending folder to a new random value
                            changeOpenSongFolderUUID(openSongFolderRecordObject.getFolderUuid(), newUuid());
                            saveOpenSongFolderObject();
                        }
                    }
                }

                // Now compare the local and server objects
                updateProgress(c.getString(R.string.sync_reading_local_folder) + "\n");

                // Now create the local compare objects
                createLocalCompareObjects();

                // Compare the local and server items.
                // Each item ends up in exactly one place (missing on a side, needs updated, or no change)
                compareSongs();
                compareSets();

                // Send the info back to the openChordsFragment
                mainActivityInterface.setWhattodo("");

                if (openChordsFragment != null) {
                    // Make sure the folder names are matching
                    // Because this is set programmatically, it doesn't trigger the query again
                    if (serverFolder != null) {
                        openChordsFolderName = serverFolder.getTitle();
                        openChordsFragment.updateFolderTitle(openChordsFolderName);
                    }
                    openChordsFragment.logChanges();
                }
            }
        });
    }

    @Override
    public void onFailure(@NonNull Call call, @NonNull Throwable throwable) {
        if (call.isCanceled() || call != currentQueryCall) {
            // We cancelled this one because we sent a newer query, so this isn't an error
            return;
        }
        throwable.printStackTrace();
        // We received a response (even though it was a failure!)
        receivedResponse();

        // Alert the user to the error
        mainActivityInterface.getShowToast().doIt(c.getString(R.string.sync_server_noresponse_error));

        // Allow the user interaction again
        if (openChordsFragment!=null) {
            openChordsFragment.changeButtonsEnable(true);
            openChordsFragment.updateFolderMessage();
        }
    }

    private void updateProgress(String message) {
        // This displays a message to the screen.
        // If the message is 'Wait...' and nothing changes for 5 seconds, clear the message
        waitMessageHandler.removeCallbacks(waitMessageRunnable);
        if (message.trim().equals(c.getString(R.string.wait))) {
            waitMessageHandler.postDelayed(waitMessageRunnable, 5000);
        }
        if (openChordsFragment != null) {
            openChordsFragment.updateProgress(message);
        }
    }


    // Convert OpenChords objects into OpenSong objects
    public Song convertOpenChordsToOpenSong(String filename, String title, String lastModified, OpenChordsSong openChordsSong) {
        Song song = new Song();
        song.setFolder(getLocalFolderName());
        song.setFilename(filename);
        song.setTitle(title);
        song.setLastModified(lastModified);
        song.setUuid(openChordsSong.getId());
        song.setAuthor(openChordsSong.getArtist());
        song.setLyrics(mainActivityInterface.getConvertJustChords().getOpenSongLyrics(openChordsSong.getRawData()));
        song.setLyrics(song.getLyrics().replace("Pre-[C]","P"));
        song.setAutoscrolllength(getEmptyForZero(mainActivityInterface.getTimeTools().getTotalSecsFromColonTimes(openChordsSong.getDuration())));
        song.setTimesig(openChordsSong.getTimeSignature());
        song.setKey(keyWithMinor(openChordsSong.getKey(), openChordsSong.isKeyIsMinor()));
        if (openChordsSong.getTempo() != null) {
            song.setTempo(String.valueOf(openChordsSong.getTempo()));
        }
        /*if (openChordsSong.getCapo() != null) {
            song.setCapo(String.valueOf(openChordsSong.getCapo()));
        }*/
        song.setNotes(openChordsSong.getNotes());
        song.setCopyright(openChordsSong.getCopyright());
        song.setCcli(openChordsSong.getCcli());
        // Now get the tags
        song.setTheme(getTagsFromOpenChordsForOpenSong(openChordsSong));
        // Now get the presentation order
        if (openChordsSong.getStructure()!=null) {
            StringBuilder stringBuilder = new StringBuilder();
            for (int i=0; i<openChordsSong.getStructure().size(); i++) {
                String sectionHeading = openChordsSong.getStructure().get(i).getSectionName();
                String instructionBefore = openChordsSong.getStructure().get(i).getInstructionBefore();
                String instructionAfter = openChordsSong.getStructure().get(i).getInstructionAfter();
                if (instructionAfter!=null && !instructionAfter.isEmpty()) {
                    song.setLyrics(song.getLyrics().replace("["+sectionHeading+"]\n","["+sectionHeading+"]\n"+instructionAfter+"\n"));
                }
                if (instructionBefore!=null && !instructionBefore.isEmpty()) {
                    song.setLyrics(song.getLyrics().replace("["+sectionHeading+"]\n","["+sectionHeading+"]\n"+instructionBefore+"\n"));
                }
                boolean numberedSectionCheck = true;
                if (SectionHeadingAliases.startsWithAny(sectionHeading, SectionHeadingAliases.prechorus(c))) {
                    sectionHeading = replaceHeadingPrefix(sectionHeading, SectionHeadingAliases.prechorus(c), "P");
                } else if (SectionHeadingAliases.startsWithAny(sectionHeading, SectionHeadingAliases.chorus(c))) {
                    sectionHeading = replaceHeadingPrefix(sectionHeading, SectionHeadingAliases.chorus(c), "C");
                } else if (SectionHeadingAliases.startsWithAny(sectionHeading, SectionHeadingAliases.verse(c))) {
                    sectionHeading = replaceHeadingPrefix(sectionHeading, SectionHeadingAliases.verse(c), "V");
                } else if (SectionHeadingAliases.startsWithAny(sectionHeading, SectionHeadingAliases.bridge(c))) {
                    sectionHeading = replaceHeadingPrefix(sectionHeading, SectionHeadingAliases.bridge(c), "B");
                } else if (SectionHeadingAliases.startsWithAny(sectionHeading, SectionHeadingAliases.tag(c))) {
                    sectionHeading = replaceHeadingPrefix(sectionHeading, SectionHeadingAliases.tag(c), "T");
                } else {
                    numberedSectionCheck = false;
                }
                if (numberedSectionCheck && !sectionHeading.replaceAll("\\D","").isEmpty()) {
                    sectionHeading = sectionHeading.replace(" ", "");
                }

                stringBuilder.append(sectionHeading).append(" ");
            }
            String presentationOrder = stringBuilder.toString().replace("  "," ");
            song.setPresentationorder(presentationOrder.trim());
        }
        // Now check for link urls in the metadata
        if (openChordsSong.getMetadata()!=null) {
            for (int i=0;i<openChordsSong.getMetadata().size();i++) {
                if (openChordsSong.getMetadata().get(i).getYoutubeUrl() != null && openChordsSong.getMetadata().get(i).getYoutubeUrl().startsWith("http")) {
                    song.setLinkyoutube(openChordsSong.getMetadata().get(i).getYoutubeUrl());
                }
                if (openChordsSong.getMetadata().get(i).getAudioUrl() != null && openChordsSong.getMetadata().get(i).getAudioUrl().startsWith("http")) {
                    song.setLinkaudio(openChordsSong.getMetadata().get(i).getAudioUrl());
                }
                if (openChordsSong.getMetadata().get(i).getSpotifyId() != null && openChordsSong.getMetadata().get(i).getSpotifyId().contains("spotify")) {
                    song.setLinkother(openChordsSong.getMetadata().get(i).getSpotifyId());
                }
            }
        }
        return song;
    }

    private String getTagsFromOpenChordsForOpenSong(OpenChordsSong openChordsSong) {
        StringBuilder tagStringBuilder = new StringBuilder();
        String[] tags = openChordsSong.getTags();
        if (tags != null) {
            for (String tag : tags) {
                // Try to find this tag in the folder tags array
                if (serverTags!=null && !serverTags.isEmpty()) {
                    for (int j = 0; j < serverTags.size(); j++) {
                        OpenChordsTag openChordsTag = serverTags.get(j);
                        if (tag.equalsIgnoreCase(openChordsTag.getId())) {
                            tagStringBuilder.append(openChordsTag.getTitle()).append("\n");
                            break;
                        }
                    }
                }
            }
        }
        return tagStringBuilder.toString().trim().replace("\n", ";");
    }

    public String convertOpenChordsSetList(OpenChordsSetList serverSetList) {
        CurrentSet localSet = new CurrentSet(c);
        localSet.setUuid(serverSetList.getId());
        String setFilename = serverSetList.getTitle();
        if (setFilename == null) {
            setFilename = getOpenChordsFolderName() + c.getString(R.string.unknown);
        }
        if (!setFilename.startsWith(getOpenSongSetCategoryStart())) {
            setFilename = getOpenSongSetCategoryStart() + setFilename;
        }
        localSet.setSetCurrentLastName(setFilename);
        localSet.setNotes(jsonNullIfEmpty(serverSetList.getNotes()));
        localSet.setLastModified(serverSetList.getLastUpdated());

        if (serverSetList.getItems() != null) {
            ArrayList<OpenChordsSetListItem> setListItems = serverSetList.getItems();
            for (int i = 0; i < setListItems.size(); i++) {
                OpenChordsSetListItem serverSetListItem = setListItems.get(i);
                String itemId = serverSetListItem.getId();
                String itemTitle = serverSetListItem.getTitle();
                OpenChordsSetListSongItem openChordsSetListSongItem = serverSetListItem.getSongItem();

                String itemType = serverSetListItem.getType();
                String itemCustomData = serverSetListItem.getCustomData();
                String itemLastUpdated = serverSetListItem.getLastUpdated();
                String itemNotes = serverSetListItem.getNotes();

                // If itemNotes and itemCustomDate isn't empty and itemType==slide, then it is a variation
                if (itemType!=null && itemCustomData!=null && itemNotes!=null &&
                        itemType.equals("slide") && !itemCustomData.isEmpty() && !itemNotes.isEmpty()) {
                    itemType = "variation";
                }

                // Get the filename from the id
                boolean found = false;
                String filename = null;
                String key = null;
                String title = null;
                String prefKey = null;
                if (openChordsSetListSongItem!=null) {
                    prefKey = openChordsSetListSongItem.getTranspose();
                }

                if (itemType != null && itemType.equals("song")) {
                    // The song is named in songItem.songId.  The item's own id can be different to it
                    String songRefId = serverSetListItem.getId();
                    if (openChordsSetListSongItem != null && openChordsSetListSongItem.getSongId() != null &&
                            !openChordsSetListSongItem.getSongId().isEmpty()) {
                        songRefId = openChordsSetListSongItem.getSongId();
                    }
                    // Songs are normally in the folder we are syncing
                    String folderForItem = serverFolder == null ? null : serverFolder.getTitle();
                    for (int j = 0; j < serverSongs.size(); j++) {

                        OpenChordsSong openChordsSong = serverSongs.get(j);
                        if (openChordsSong.getId() != null && openChordsSong.getId().equalsIgnoreCase(songRefId) &&
                                openChordsSong.getTitle() != null) {
                            filename = mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(openChordsSong.getTitle());
                            title = serverSetListItem.getTitle();
                            key = keyWithMinor(openChordsSong.getKey(), openChordsSong.isKeyIsMinor());
                            found = true;
                        }
                        if (found) {
                            break;
                        }
                    }
                    if (!found) {
                        for (int k = 0; k < localSongs.size(); k++) {
                            OpenChordsSong openChordsSong = localSongs.get(k);
                            if (openChordsSong.getTitle() != null &&
                                    openChordsSong.getId() != null &&
                                    openChordsSong.getId().equalsIgnoreCase(songRefId)) {
                                filename = mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(openChordsSong.getTitle());
                                key = keyWithMinor(openChordsSong.getKey(), openChordsSong.isKeyIsMinor());
                                if (key == null) {
                                    key = "";
                                }
                                found = true;
                            }
                            if (found) {
                                break;
                            }
                        }
                    }

                    if (!found) {
                        // It isn't in the folder we are syncing (on the server or locally).
                        // A set can use songs from other local folders, so look for it anywhere in our library
                        Song songElsewhere = getLocalSongByUuid(songRefId);
                        if (songElsewhere != null && songElsewhere.getFilename() != null) {
                            filename = songElsewhere.getFilename();
                            title = songElsewhere.getTitle() != null ? songElsewhere.getTitle() : songElsewhere.getFilename();
                            key = songElsewhere.getKey() == null ? "" : songElsewhere.getKey();
                            folderForItem = songElsewhere.getFolder();
                            found = true;
                        } else {
                            // Still not found.  Did the app that uploaded this set leave a note about the song?
                            String[] hint = getSongHint(itemCustomData);
                            if (hint != null) {
                                folderForItem = hint[0];
                                filename = hint[1];
                                title = hint[1];
                                key = hint[2];
                                found = true;
                            } else {
                                // All we know is the song's id.  Keep the item in the set as a placeholder
                                // (the set screen tells the user a song is missing) rather than losing it.
                                // The id is in the name, so we keep pointing at the right song if the set is uploaded again
                                Log.w(TAG, "Set '" + serverSetList.getTitle() + "': couldn't find the song with id " + songRefId + ", so adding a placeholder");
                                filename = MISSING_SONG_PREFIX + songRefId + "]";
                                title = filename;
                                key = "";
                                found = true;
                            }
                        }
                    }

                    if (prefKey!=null && !prefKey.isEmpty()) {
                        // The server only keeps the note for the key in a set, so keep the song being minor
                        if (key != null && key.endsWith("m") && !prefKey.endsWith("m")) {
                            prefKey = prefKey + "m";
                        }
                        if (!prefKey.equals(key)) {
                            key = prefKey;
                        }
                    }

                    if (folderForItem!=null && !folderForItem.isEmpty() &&
                            (filename!=null || title!=null)) {
                        filename = filename == null ? title : filename;
                        title = title == null ? filename : title;
                        localSet.addItemToSet(folderForItem, filename, title, key, "",false);
                    }

                } else if (itemType != null && itemType.equals("divider")) {
                    localSet.addItemToSet("/", mainActivityInterface.getSetActions().getDividerIdentifier(),
                            mainActivityInterface.getSetActions().getDividerIdentifier(), null, "", false);

                } else if (itemTitle!=null && itemType!=null && itemType.equals("variation")) {
                    itemTitle = itemTitle.replace("# " + c.getString(R.string.variation) + " # - ","");
                    itemTitle = mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(itemTitle);
                    byte[] decodedString = Base64.decode(itemCustomData, Base64.DEFAULT);
                    String extracted = "";
                    try {
                        extracted = new String(decodedString, StandardCharsets.UTF_8);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }

                    // Save this file as a Variation song
                    mainActivityInterface.getStorageAccess().writeFileFromString("Variations","",itemTitle,extracted,false);

                    // We simply need the reference to this song
                    Song tempSong = mainActivityInterface.getProcessSong().initialiseSong("**Variation", itemTitle);
                    tempSong.setFilename(itemTitle);
                    tempSong.setTitle(itemTitle);
                    tempSong.setUuid(itemId);
                    tempSong.setLastModified(itemLastUpdated);
                    tempSong.setFolder("**Variation");
                    // Look for a key in the xml content
                    if (extracted.contains("<key>") && extracted.contains("</key>")) {
                        try {
                            String keyString = extracted.substring(extracted.indexOf("<key>")+5,extracted.indexOf("</key>"));
                            if (keyString!=null && !keyString.isEmpty()) {
                                keyString = keyString.replace("<","").replace(">","").trim();
                                tempSong.setKey(keyString);
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                    localSet.addItemToSet(tempSong);

                } else if (itemType != null && itemType.equals("slide") && itemTitle != null) {
                    itemTitle = mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(itemTitle);
                    Song tempSong = mainActivityInterface.getProcessSong().initialiseSong("**Slides", itemTitle);
                    tempSong.setLyrics(itemNotes);
                    tempSong.setUuid(itemId);
                    tempSong.setTitle(itemTitle);

                    // Save this temp song so we can recover the contents when we build the set file
                    //mainActivityInterface.getStorageAccess().saveThisSongFile(tempSong);
                    mainActivityInterface.getStorageAccess().writeSongFile(tempSong);
                    // This set was created elsewhere, so don't log here
                    localSet.addItemToSet(tempSong);
                }
            }
        }
        // Update the last modified to match the value we want (default setXML is now time)
        mainActivityInterface.getSetActions().setUseThisLastModifiedDate(serverSetList.getLastUpdated());
        String xml = mainActivityInterface.getSetActions().createSetXML(localSet);
        mainActivityInterface.getSetActions().setUseThisLastModifiedDate(null);
        return xml;
    }

    private String convertOpenChordsSetNameToOpenSongSetName(String openChordsSetName) {
        if (openChordsSetName != null && openChordsSetName.startsWith(getOpenSongSetCategoryStart())) {
            return openChordsSetName;
        } else if (openChordsSetName != null) {
            return getOpenSongSetCategoryStart() +
                    mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(openChordsSetName);
        } else {
            return null;
        }
    }

    private String getEmptyForZero(int integer) {
        return integer == 0 ? "" : String.valueOf(integer);
    }

    // Convert OpenSong objects into OpenChords objects
    public OpenChordsSong convertOpenSongToOpenChords(Song openSongSong) {
        OpenChordsSong openChordsSong = new OpenChordsSong();
        if (openSongSong.getUuid() == null || openSongSong.getUuid().trim().isEmpty()) {
            // No uuid saved yet.  Make one that is the same every time for this song
            openSongSong.setUuid(stableUuid("song/" + getLocalFolderName() + "/" + openSongSong.getFilename()));
        }
        openChordsSong.setId(openSongSong.getUuid());
        openChordsSong.setTitle(jsonNullIfEmpty(openSongSong.getFilename()));
        openChordsSong.setRawData(jsonNullIfEmpty(mainActivityInterface.getConvertJustChords().getJustChordsLyrics(openSongSong)));
        openChordsSong.setArtist(jsonNullIfEmpty(openSongSong.getAuthor()));
        openChordsSong.setDuration(jsonNullIfEmpty(openSongSong.getAutoscrolllength()));

        // Make sure tempo and timeSignature is valid!
        //mainActivityInterface.getDrumViewModel().prepareSongValues(openSongSong);
        String fixedTempoString = jsonNullIfEmpty(DrumCalculations.getFixedTempoString(openSongSong.getTempo(),false));
        try {
            openChordsSong.setTempo(fixedTempoString == null || fixedTempoString.trim().isEmpty() ?
                    null : Integer.valueOf(fixedTempoString.trim()));
        } catch (NumberFormatException e) {
            openChordsSong.setTempo(null);
        }
        openChordsSong.setTimeSignature(jsonNullIfEmpty(
                DrumCalculations.getFixedTimeSignatureString(openSongSong.getTimesig(),false)));
        // OpenChords wants the note in 'key' and the minor in 'keyIsMinor', e.g. Cm is key=C, keyIsMinor=true
        setOpenChordsKey(openChordsSong, openSongSong.getKey());
        /*String capo = openSongSong.getCapo();
        if (capo != null) {
            capo = capo.replaceAll("\\D", "").trim();
            if (!capo.isEmpty()) {
                openChordsSong.setCapo(Integer.parseInt(capo));
            }
        }*/
        // TODO
        //openChordsSong.setTranspose(jsonNullIfEmpty(key));
        openChordsSong.setNotes(jsonNullIfEmpty(openSongSong.getNotes()));
        openChordsSong.setCopyright(jsonNullIfEmpty(openSongSong.getCopyright()));
        openChordsSong.setCcli(jsonNullIfEmpty(openSongSong.getCcli()));
        openChordsSong.setLastUpdated(jsonNullIfEmpty(openSongSong.getLastModified()));
        if (openSongSong.getTheme() != null) {
            StringBuilder newTags = new StringBuilder();
            String[] localTags = openSongSong.getTheme().split(";");
            for (String rawTag : localTags) {
                String localTag = rawTag.trim();
                if (localTag.isEmpty()) {
                    continue;
                }
                String tagId = null;

                // Is this a tag the server already has?
                if (serverTags != null) {
                    for (OpenChordsTag serverTag : serverTags) {
                        if (serverTag.getId() != null && serverTag.getTitle() != null &&
                                serverTag.getTitle().trim().equalsIgnoreCase(localTag)) {
                            tagId = serverTag.getId();
                            break;
                        }
                    }
                }
                // Or one we have already made for another song?
                if (tagId == null) {
                    for (OpenChordsTag newTag : newTagsForUpload) {
                        if (newTag.getId() != null && newTag.getTitle() != null &&
                                newTag.getTitle().equalsIgnoreCase(localTag)) {
                            tagId = newTag.getId();
                            break;
                        }
                    }
                }
                // Otherwise make a new one
                if (tagId == null) {
                    tagId = newUuid();
                    OpenChordsTag newTag = new OpenChordsTag();
                    newTag.setId(tagId);
                    newTag.setTitle(localTag);
                    newTag.setColor(mainActivityInterface.getMyThemeColors().getHexFromIntNoAlpha(mainActivityInterface.getPalette().hintColor));
                    newTagsForUpload.add(newTag);
                }
                newTags.append(tagId).append("\n");
            }
            if (!newTags.toString().trim().isEmpty()) {
                String[] tags = newTags.toString().split("\n");
                openChordsSong.setTags(tags);
            }
        }
        // Now get the presentation order if it exists
        if (openSongSong.getPresentationorder()!=null &&
                !openSongSong.getPresentationorder().isEmpty()) {
            openChordsSong.setStructure(getOpenChordsStructure(openSongSong));
        }
        // Now add any http(s) link files as metadata
        ArrayList<OpenChordsSongMetaDataItem> metaDataItems = new ArrayList<>();
        String linkYouTube = jsonNullIfEmpty(openSongSong.getLinkyoutube());
        String linkAudio = jsonNullIfEmpty(openSongSong.getLinkaudio());
        String linkOther = jsonNullIfEmpty(openSongSong.getLinkother());

        // Add YouTube link if it exists and is web based
        if (linkYouTube!=null && linkYouTube.startsWith("http")) {
            OpenChordsSongMetaDataItem metaDataItem = new OpenChordsSongMetaDataItem();
            metaDataItem.setYoutubeUrl(linkYouTube);
            metaDataItems.add(metaDataItem);
        }
        // Add Audio link if it exists and is web based
        if (linkAudio!=null && linkAudio.startsWith("http")) {
            OpenChordsSongMetaDataItem metaDataItem = new OpenChordsSongMetaDataItem();
            metaDataItem.setAudioUrl(linkAudio);
            metaDataItems.add(metaDataItem);
        }
        // Add Spotify (or other) link if it exists and is web based
        if (linkOther!=null && linkOther.contains("spotify")) {
            OpenChordsSongMetaDataItem metaDataItem = new OpenChordsSongMetaDataItem();
            metaDataItem.setSpotifyId(linkOther);
            metaDataItems.add(metaDataItem);
        }
        // If any of these pieces of metadata are valid, add to the song
        if (!metaDataItems.isEmpty()) {
            openChordsSong.setMetadata(metaDataItems);
        }

        validateSongFieldsForUpload(openChordsSong);
        return openChordsSong;
    }

    private ArrayList<OpenChordsSongStructureItem> getOpenChordsStructure(Song openSongSong) {
        // OpenSong desktop looked like this: V1 V2 C B C V3
        // OpenSongApp pre v6.4.1 presentation order looked like this: Verse 1;V2;C;Break;

        ArrayList<OpenChordsSongStructureItem> structureItems = new ArrayList<>();
        // Try to extract OpenSong presentation order
        // Get a note of the section headings in the song
        openSongSong.setSongSectionHeadings(new ArrayList<>());
        openSongSong.setGroupedSections(new ArrayList<>());
        String[] lines = openSongSong.getLyrics().split("\n");
        for (String line:lines) {
            if (line.startsWith("[")) {
                openSongSong.getSongSectionHeadings().add(line.replace("[", "").replace("]", ""));
                openSongSong.getGroupedSections().add(line);
            }
        }
        mainActivityInterface.getProcessSong().matchPresentationOrder(openSongSong,false);
        if (openSongSong.getPresoOrderSongHeadings()!=null &&
                !openSongSong.getPresoOrderSongHeadings().isEmpty()) {
            for (String heading : openSongSong.getPresoOrderSongHeadings()) {
                OpenChordsSongStructureItem structureItem = new OpenChordsSongStructureItem();
                structureItem.setSectionName(heading);
                structureItems.add(structureItem);
            }
        }
        if (structureItems.isEmpty()) {
            return null;
        } else {
            return structureItems;
        }
    }

    public OpenChordsSetList convertOpenSongSetToOpenChordsSetList(String filename) {
        // This is a newer method that parsers the set into a setObject first
        if (filename!=null) {
            // The set should start with OpenChords__, but we need to check there aren't 2 of them!
            if (filename.startsWith(getOpenSongSetCategoryStart())) {
                filename = filename.replaceFirst(getOpenSongSetCategoryStart(), "");
                filename = getOpenSongSetCategoryStart() + filename;
            }
            SetObject setObject = mainActivityInterface.getSetActions().createSetObjectFromFilename(filename);

            if (setObject != null) {
                // Hopefully the setObject isn't empty and we can proceed
                OpenChordsSetList openChordsSetList = new OpenChordsSetList();
                // Put the @Nullable values into the openChordsSetList
                if (setObject.getUuid() == null || setObject.getUuid().trim().isEmpty()) {
                    // No uuid saved yet.  Make one that is the same every time for this set
                    openChordsSetList.setId(stableUuid("set/" + filename));
                } else {
                    openChordsSetList.setId(setObject.getUuid());
                }
                openChordsSetList.setLastUpdated(setObject.getLastModified());
                openChordsSetList.setNotes(jsonNullIfEmpty(setObject.getNotes()));
                String title = jsonNullIfEmpty(setObject.getSetName());
                if (title!=null) {
                    // Don't include the OpenChords category in the title here
                    title = title.replace(getOpenSongSetCategoryStart(),"");
                }
                openChordsSetList.setTitle(title);
                // Now we need to go through the set items and add them
                ArrayList<OpenChordsSetListItem> openChordsSetListItems = null;
                if (setObject.getSlideGroups() != null) {
                    ArrayList<SetSlideGroupObject> setSlideGroupObjects = setObject.getSlideGroups();
                    for (int i = 0; i < setSlideGroupObjects.size(); i++) {
                        SetSlideGroupObject slideGroupObject = setSlideGroupObjects.get(i);
                        OpenChordsSetListItem openChordsSetListItem;
                        if (slideGroupObject.getType() != null) {
                            switch (slideGroupObject.getType()) {
                                case "song":
                                    String missingSongId = getMissingSongId(slideGroupObject.getName());
                                    if (missingSongId != null) {
                                        // A placeholder made when this set was downloaded.  Keep pointing at the original song
                                        openChordsSetListItem = new OpenChordsSetListItem();
                                        openChordsSetListItem.setId(missingSongId);
                                        openChordsSetListItem.setType("song");
                                        OpenChordsSetListSongItem placeholderSongItem = new OpenChordsSetListSongItem();
                                        placeholderSongItem.setSongId(missingSongId);
                                        if (slideGroupObject.getPrefKey() != null && !slideGroupObject.getPrefKey().isEmpty()) {
                                            placeholderSongItem.setTranspose(slideGroupObject.getPrefKey());
                                        }
                                        openChordsSetListItem.setSongItem(placeholderSongItem);
                                        openChordsSetListItem.setLastUpdated(setObject.getLastModified());
                                    } else {
                                        openChordsSetListItem = mainActivityInterface.getSetActions().getOpenChordsSetListItemForSong(slideGroupObject);
                                        if (openChordsSetListItem != null) {
                                            // The server only knows the song's id.  This note lets us find the song again
                                            // by folder and filename if the id can't be matched (e.g. the song is in another folder)
                                            openChordsSetListItem.setCustomData(buildSongHint(slideGroupObject));
                                        }
                                    }
                                    if (openChordsSetListItems == null) {
                                        openChordsSetListItems = new ArrayList<>();
                                    }
                                    openChordsSetListItems.add(openChordsSetListItem);
                                    break;

                                case "divider":
                                    openChordsSetListItem = mainActivityInterface.getSetActions().getOpenChordsSetListItemForDivider(slideGroupObject);
                                    if (openChordsSetListItems == null) {
                                        openChordsSetListItems = new ArrayList<>();
                                    }
                                    openChordsSetListItems.add(openChordsSetListItem);
                                    break;

                                case "custom":
                                case "image":
                                case "scripture":
                                case "variation":
                                    openChordsSetListItem = mainActivityInterface.getSetActions().getOpenChordsSetListItemForCustom(slideGroupObject);
                                    if (openChordsSetListItems == null) {
                                        openChordsSetListItems = new ArrayList<>();
                                    }
                                    openChordsSetListItems.add(openChordsSetListItem);
                                    break;
                            }
                        }
                    }
                }
                // Tidy the items so the server accepts them
                if (openChordsSetListItems != null) {
                    ArrayList<OpenChordsSetListItem> tidyItems = new ArrayList<>();
                    java.util.HashSet<String> usedIds = new java.util.HashSet<>();
                    String setId = String.valueOf(openChordsSetList.getId());

                    for (int index = 0; index < openChordsSetListItems.size(); index++) {
                        OpenChordsSetListItem setListItem = openChordsSetListItems.get(index);
                        if (setListItem == null) {
                            // e.g. an item we couldn't build.  A null in the list makes the server reject the set
                            continue;
                        }
                        boolean isSong = "song".equals(setListItem.getType());
                        if (isSong && (setListItem.getSongItem() == null || setListItem.getSongItem().getSongId() == null)) {
                            // A song item has to say which song it is
                            continue;
                        }

                        // Every item needs its own id.  A song uses its song id, but the same song can be
                        // in a set more than once.  The other items get a new random id each time they are
                        // built, so make those the same every time.
                        String id = setListItem.getId();
                        if (!isSong || id == null || id.isEmpty() || usedIds.contains(id.toLowerCase(java.util.Locale.ROOT))) {
                            id = stableUuid("setitem/" + setId + "/" + index + "/" + setListItem.getType() + "/" +
                                    (isSong ? setListItem.getSongItem().getSongId() : String.valueOf(setListItem.getTitle())));
                            setListItem.setId(id);
                        }
                        usedIds.add(id.toLowerCase(java.util.Locale.ROOT));

                        // The server only accepts a note (no minor) for the key of a set item, so Cm must be C
                        if (setListItem.getSongItem() != null && setListItem.getSongItem().getTranspose() != null) {
                            setListItem.getSongItem().setTranspose(noteOnlyKey(setListItem.getSongItem().getTranspose()));
                        }
                        tidyItems.add(setListItem);
                    }
                    openChordsSetListItems = tidyItems;
                }

                // Add the slide groups (even if they are null)
                openChordsSetList.setItems(openChordsSetListItems);

                return openChordsSetList;

            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private String getOpenSongSetCategoryStart() {
        return "OpenChords" + mainActivityInterface.getSetActions().getSetCategorySeparator();
    }


    // The download logic
    public void prepareDownload(boolean newSongs, boolean updateSongs, boolean newSets, boolean updateSets) {
        syncLock.lock();
        try {
            prepareDownloadLocked(newSongs, updateSongs, newSets, updateSets);
        } finally {
            syncLock.unlock();
        }
    }
    private void prepareDownloadLocked(boolean newSongs, boolean updateSongs, boolean newSets, boolean updateSets) {
        checkForConflictObject();
        conflictItemRecords = new ArrayList<>();

        boolean songMenuUpdate = false;

        // If we don't yet have a matching folder, we need to create it!
        checkCreateLocalFolder();

        // If we need to update the uuid of local songs, do it
        updateLocalSongsUuid();

        // If we need to update the uuid of local sets, do it
        updateLocalSetsUuid();

        // Now we can continue!
        if (newSongs) {
            downloadNewServerSongs();
            songMenuUpdate = true;
        } else if (updateSongs) {
            updateLocalSongs();
            songMenuUpdate = true;
        } else if (newSets) {
            downloadNewServerSetLists();
        } else if (updateSets) {
            updateLocalSetLists();
        }

        updateConflictFile();

        if (songMenuUpdate) {
            updateTheSongMenu();
        }
    }

    private void downloadNewServerSongs() {
        // Go through the serverSongs and download the ones we have a record of in the compare objects
        for (int i = 0; i < serverSongs.size(); i++) {
            OpenChordsSong serverSong = serverSongs.get(i);
            for (int j = 0; j < songsNotOnLocal.size(); j++) {
                OpenChordsCompareObject compareObject = songsNotOnLocal.get(j);
                if (compareObject.getUuid() != null && compareObject.getTitle() != null &&
                        compareObject.getUuid().equalsIgnoreCase(serverSong.getId())) {
                    // This is a song we want
                    String title = compareObject.getTitle();
                    String filename = title;
                    if (title!=null) {
                        title = mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(title);
                        filename = mainActivityInterface.getStorageAccess().safeFilename(mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(title)).replace("/","-");
                    }
                    updateProgress(c.getString(R.string.sync_creating_new_item) + " (" + c.getString(R.string.song) + ")\n" + title);
                    Uri songUri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",
                            getLocalFolderName(), filename);

                    // If we already have created a song with this filename, this is because JustChords allows multiple songs to have the same title
                    // We can't do this as they will have identical titles.  We rename them by appending a number to the end
                    int num = 1;
                    String tempfilename = filename;
                    String temptitle = title;
                    while (mainActivityInterface.getStorageAccess().uriExists(songUri)) {
                        // Ok, this already exists, so try again
                        tempfilename = filename + " (" + num + ")";
                        temptitle = title + " (" + num + ")";
                        num ++;
                        songUri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",
                                getLocalFolderName(), tempfilename);
                    }
                    // If we had to change the filename above, get the new one
                    String lastModified = compareObject.getLastModified();
                    boolean resetLastModified = false;
                    if (!filename.equals(tempfilename)) {
                        filename = tempfilename;
                        title = temptitle;
                        resetLastModified = true;
                        lastModified = mainActivityInterface.getTimeTools().getNowIsoTime();
                    }

                    mainActivityInterface.getStorageAccess().lollipopCreateFileForOutputStream(false, songUri, null,
                            "Songs", getLocalFolderName(), filename);
                    Song newOpenSongSong = convertOpenChordsToOpenSong(filename, title, lastModified, serverSong);

                    // Save the song
                    mainActivityInterface.getSQLiteHelper().createSong(getLocalFolderName(), filename);
                    mainActivityInterface.getSaveSong().setResetLastModified(resetLastModified);
                    if (resetLastModified) {
                        newOpenSongSong.setLastModified(mainActivityInterface.getTimeTools().getNowIsoTime());
                    }
                    mainActivityInterface.getSaveSong().updateSong(newOpenSongSong, false);
                    mainActivityInterface.getSaveSong().setResetLastModified(true);

                    // Remove this item from the compareObjects since we have dealt with it
                    songsNotOnLocal.remove(songsNotOnLocal.get(j));

                    String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
                    for (int k = 0; k < localSetLists.size(); k++) {
                        OpenChordsSetList set = localSetLists.get(k);
                        addNewConflictItemObject(c.getString(R.string.sync_song_downloaded), set.getTitle(), nowTime);
                    }

                    // Skip to the next server song
                    break;
                }
            }
        }
        updateConflictItem("lastDownloadNewSongs");
    }

    private void updateLocalSongs() {
        // Go through the serverSongs and download the ones we have a record of in the compare objects
        // We actually only replace the necessary stuff in the existing songs though!
        String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
        for (int i = 0; i < serverSongs.size(); i++) {
            OpenChordsSong serverSong = serverSongs.get(i);
            for (int j = 0; j < songsOnLocalOlder.size(); j++) {
                OpenChordsCompareObject compareObject = songsOnLocalOlder.get(j);
                if (compareObject.getUuid() != null && serverSong.getTitle() != null && compareObject.getTitle() != null &&
                        compareObject.getUuid().equalsIgnoreCase(serverSong.getId())) {
                    // This is a song we want
                    String title = serverSong.getTitle();
                    String filename = mainActivityInterface.getStorageAccess().safeFilename(mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(title)).replace("/","-");
                    updateProgress(c.getString(R.string.sync_updating_item) + " (" + c.getString(R.string.song) + ")\n" + title);

                    // Get the existing song so we only update the info held by OpenChords
                    Song existingSong = getLocalSongByUuid(serverSong.getId());
                    if (existingSong == null) {
                        Log.e(TAG, "Couldn't find the local song for uuid " + serverSong.getId());
                        break;   // Skip to the next server song
                    }
                    Uri songUri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",
                            getLocalFolderName(), existingSong.getFilename());
                    mainActivityInterface.getStorageAccess().lollipopCreateFileForOutputStream(true, songUri, null,
                            "Songs", getLocalFolderName(), existingSong.getFilename());
                    Song newOpenSongSong = convertOpenChordsToOpenSong(filename, title, serverSong.getLastUpdated(), serverSong);

                    // If we have changed the title/filename, we need to update the database
                    //String oldtitle = existingSong.getTitle();
                    String oldfilename = mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(existingSong.getFilename());
                    if (!oldfilename.equals(filename)) {
                        mainActivityInterface.getSQLiteHelper().deleteSong(getLocalFolderName(), mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(existingSong.getFilename()));
                        mainActivityInterface.getSQLiteHelper().createSong(getLocalFolderName(), filename);
                    }

                    // Update the existing song with the info received (not all OpenSong stuff is in OpenChords!)
                    updateExistingOpenSongWithOpenChords(existingSong, newOpenSongSong);

                    // Save the song
                    mainActivityInterface.getSaveSong().setResetLastModified(false);
                    mainActivityInterface.getSaveSong().updateSong(existingSong, false);
                    mainActivityInterface.getSaveSong().setResetLastModified(true);

                    // Remove this item from the compareObjects since we have dealt with it
                    songsOnLocalOlder.remove(songsOnLocalOlder.get(j));

                    addNewConflictItemObject(c.getString(R.string.sync_song_update_downloaded), compareObject.getTitle(), nowTime);

                    // Skip to the next server song
                    break;
                }
            }
        }
        updateConflictItem("lastDownloadSongChanges");
    }

    private void downloadNewServerSetLists() {
        // Go through the serverSetLists and download the ones we have a record of in the compare objects
        String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
        for (int i = 0; i < serverSetLists.size(); i++) {
            OpenChordsSetList serverSetList = serverSetLists.get(i);
            for (int j = 0; j < setListsNotOnLocal.size(); j++) {
                OpenChordsCompareObject compareObject = setListsNotOnLocal.get(j);
                if (compareObject.getUuid() != null && compareObject.getTitle() != null &&
                        compareObject.getUuid().equalsIgnoreCase(serverSetList.getId())) {
                    // This is a setList we want
                    String title = compareObject.getTitle();
                    String filename = convertOpenChordsSetNameToOpenSongSetName(title);
                    updateProgress(c.getString(R.string.sync_creating_new_item) + " (" + c.getString(R.string.set) + ")\n" + title);

                    String setXML = convertOpenChordsSetList(serverSetList);

                    // Save the set
                    mainActivityInterface.getStorageAccess().writeFileFromString("Sets", "", filename, setXML, false);

                    // Remove this item from the compareObjects since we have dealt with it
                    setListsNotOnLocal.remove(setListsNotOnLocal.get(j));

                    addNewConflictItemObject(c.getString(R.string.sync_set_downloaded), compareObject.getTitle(), nowTime);

                    // Skip to the next server set
                    break;
                }
            }
        }
        updateConflictItem("lastDownloadNewSets");
    }

    private void updateLocalSetLists() {
        // Go through the serverSetLists and update the ones we have a record of in the compare objects
        String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
        for (int i = 0; i < serverSetLists.size(); i++) {
            OpenChordsSetList serverSetList = serverSetLists.get(i);
            for (int j = 0; j < setListsOnLocalOlder.size(); j++) {
                OpenChordsCompareObject compareObject = setListsOnLocalOlder.get(j);
                if (compareObject.getUuid() != null && serverSetList.getTitle() != null &&
                        compareObject.getUuid().equalsIgnoreCase(serverSetList.getId())) {
                    // This is a setList we want
                    String title = serverSetList.getTitle();
                    String filename = convertOpenChordsSetNameToOpenSongSetName(title);

                    updateProgress(c.getString(R.string.sync_updating_item) + " (" + c.getString(R.string.set) + ")\n" + title);

                    // Delete the old setlist if the filename has changed
                    String oldtitle = compareObject.getTitle();
                    String oldfilename = convertOpenChordsSetNameToOpenSongSetName(oldtitle);
                    if (!filename.equals(oldfilename)) {
                        try {
                            mainActivityInterface.getStorageAccess().doDeleteFile("Sets", "", oldfilename);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }

                    String setXML = convertOpenChordsSetList(serverSetList);

                    // Save the set
                    mainActivityInterface.getStorageAccess().writeFileFromString("Sets", "", filename, setXML, false);

                    // Remove this item from the compareObjects since we have dealt with it
                    setListsOnLocalOlder.remove(setListsOnLocalOlder.get(j));

                    addNewConflictItemObject(c.getString(R.string.sync_set_update_downloaded), compareObject.getTitle(), nowTime);

                    // Skip to the next server set
                    break;
                }
            }
        }
        updateConflictItem("lastDownloadSetChanges");
    }

    private void updateExistingOpenSongWithOpenChords(Song existingSong, Song newOpenSongSong) {
        // existingSong is the one currently in local storage
        // newOpenSongSong is the one received from the server
        // OpenChords only holds some song information, so just update those bits

        existingSong.setFolder(newOpenSongSong.getFolder());
        existingSong.setFilename(newOpenSongSong.getFilename());
        existingSong.setUuid(newOpenSongSong.getUuid());
        existingSong.setTitle(newOpenSongSong.getTitle());
        existingSong.setLyrics(newOpenSongSong.getLyrics());
        existingSong.setAuthor(newOpenSongSong.getAuthor());
        existingSong.setAutoscrolllength(newOpenSongSong.getAutoscrolllength());
        existingSong.setTempo(DrumCalculations.getFixedTempoString(newOpenSongSong.getTempo(),false));
        existingSong.setTimesig(DrumCalculations.getFixedTimeSignatureString(newOpenSongSong.getTimesig(),false));
        existingSong.setKey(newOpenSongSong.getKey());
        //existingSong.setCapo(newOpenSongSong.getCapo());
        existingSong.setNotes(newOpenSongSong.getNotes());
        existingSong.setCcli(newOpenSongSong.getCcli());
        existingSong.setLastModified(newOpenSongSong.getLastModified());
        existingSong.setTheme(newOpenSongSong.getTheme());
        existingSong.setPresentationorder(newOpenSongSong.getPresentationorder());
    }

    public void forcePull() {
        syncLock.lock();
        try {
            forcePullLocked();
        } finally {
            syncLock.unlock();
        }
    }
    private void forcePullLocked() {
        // We have requested a force pull.  This wipes the content of our local folder
        // It also removes any setlists with the OpenChords__ prefix
        // We then download all the server songs

        checkForConflictObject();
        conflictItemRecords = new ArrayList<>();

        // If we don't yet have a matching folder, we need to create it!
        checkCreateLocalFolder();

        // If we need to update the uuid of local songs, do it
        updateLocalSongsUuid();

        // If we need to update the uuid of local sets, do it
        updateLocalSetsUuid();

        // Clear the existing songs from the database
        updateProgress(c.getString(R.string.sync_deleting_local_items));
        ArrayList<Song> songsInFolder = mainActivityInterface.getSQLiteHelper().openChordsSyncGetSongsFromFolder(getLocalFolderName());

        String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
        for (int i = 0; i < songsInFolder.size(); i++) {
            Song song = songsInFolder.get(i);
            mainActivityInterface.getSQLiteHelper().deleteSong(getLocalFolderName(), song.getFilename());
        }
        songsInFolder.clear();

        // Now remove the song files in the local folder
        mainActivityInterface.getStorageAccess().wipeFolder("Songs", getLocalFolderName());

        // Delete OpenChords__ set files
        ArrayList<String> setFiles = mainActivityInterface.getStorageAccess().listFilesInFolder("Sets", "");
        for (int i = 0; i < setFiles.size(); i++) {
            String setFile = setFiles.get(i);
            if (setFile.startsWith(getOpenSongSetCategoryStart())) {
                mainActivityInterface.getStorageAccess().doDeleteFile("Sets", "", setFile);
            }
        }

        // Now to download the stuff from the server
        // Go through the serverSongs and download them all
        for (int i = 0; i < serverSongs.size(); i++) {
            OpenChordsSong serverSong = serverSongs.get(i);
            if (serverSong.getTitle() != null) {
                String title = serverSong.getTitle();
                updateProgress(c.getString(R.string.sync_creating_new_item) + " (" + c.getString(R.string.song) + ")\n" + title);
                String filename = mainActivityInterface.getStorageAccess().safeFilename(mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(title)).replace("/","-");
                Song newOpenSongSong = convertOpenChordsToOpenSong(filename, title, serverSong.getLastUpdated(), serverSong);
                // Save the song
                mainActivityInterface.getSQLiteHelper().createSong(getLocalFolderName(), filename);
                mainActivityInterface.getSaveSong().setResetLastModified(false);
                mainActivityInterface.getSaveSong().updateSong(newOpenSongSong, false);
                mainActivityInterface.getSaveSong().setResetLastModified(true);

                addNewConflictItemObject(c.getString(R.string.sync_song_force_downloaded), title, nowTime);
            }
        }

        // Go through the serverSongs and download them all
        for (int i = 0; i < serverSetLists.size(); i++) {
            OpenChordsSetList serverSetList = serverSetLists.get(i);
            if (serverSetList.getTitle() != null) {
                String title = mainActivityInterface.getStorageAccess().removeWhiteSpaceFromFilename(mainActivityInterface.getStorageAccess().safeFilename(serverSetList.getTitle()));
                String filename = convertOpenChordsSetNameToOpenSongSetName(title);
                updateProgress(c.getString(R.string.sync_creating_new_item) + " (" + c.getString(R.string.set_list) + ")\n" + title);

                // Get the xml for the setlist
                String xml = convertOpenChordsSetList(serverSetList);
                mainActivityInterface.getStorageAccess().writeFileFromString("Sets", "", filename, xml, false);
                addNewConflictItemObject(c.getString(R.string.sync_set_force_downloaded), title, nowTime);
            }
        }

        updateConflictItem("lastForcePull");
        updateConflictFile();

        // Now update the song menu
        updateTheSongMenu();
    }

    // The upload logic
    public void prepareUpload(boolean newSongs, boolean updateSongs, boolean newSetLists, boolean updateSetLists) {
        syncLock.lock();
        try {
            prepareUploadLocked(newSongs, updateSongs, newSetLists, updateSetLists);
        } finally {
            syncLock.unlock();
        }
    }
    private void prepareUploadLocked(boolean newSongs, boolean updateSongs, boolean newSetLists, boolean updateSetLists) {
        // Make sure we create a conflictObject for the folder if it doesn't exist
        checkForConflictObject();
        conflictItemRecords = new ArrayList<>();

        // Prepare the upload folder object
        OpenChordsFolderObject uploadFolderObject = new OpenChordsFolderObject();
        uploadFolderObject.setTitle(getLocalFolderName());
        uploadFolderObject.setOwnerId(openChordsFolderUuid);

        // If we need to update the uuid of local songs and sets (to match the server), do it
        // Otherwise the same song would be uploaded again with a different uuid
        updateLocalSongsUuid();
        updateLocalSetsUuid();

        // Deal with the songs
        updateProgress(c.getString(R.string.sync_reading_local_folder) + "\n");
        if (newSongs) {
            prepareUploadServerSongsAndNewLocal();
        } else if (updateSongs) {
            prepareUploadServerSongsAndUpdates();
        } else {
            songsForUpload = serverSongs == null ? new ArrayList<>() : new ArrayList<>(serverSongs);
        }

        // Deal with the sets
        if (newSetLists) {
            prepareUploadServerSetsAndNewLocal();
        } else if (updateSetLists) {
            prepareUploadServerSetsAndUpdates();
        } else {
            setsForUpload = serverSetLists == null ? new ArrayList<>() : new ArrayList<>(serverSetLists);
        }

        // Make sure setlists getting uploaded don't have the OpenChords__ prefix
        if (setsForUpload != null) {
            for (int i = 0; i < setsForUpload.size(); i++) {
                OpenChordsSetList setForUpload = setsForUpload.get(i);
                if (setForUpload.getTitle() != null &&
                        setForUpload.getTitle().startsWith(getOpenSongSetCategoryStart())) {
                    setForUpload.setTitle(setForUpload.getTitle().replace(getOpenSongSetCategoryStart(), "").replace("¦¦","|"));
                }
            }
        }

        // Deal with the tags
        prepareUploadServerTagsAndNewLocal();

        // Now set all item records to the same time
        String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
        for (int i = 0; i < conflictItemRecords.size(); i++) {
            OpenChordsConflictItemObject conflictItemRecord = conflictItemRecords.get(i);
            conflictItemRecord.setDate(nowTime);
        }

        uploadFolderObject.setSongs(songsForUpload);
        uploadFolderObject.setSetLists(setsForUpload);
        uploadFolderObject.setTags(tagsForUpload);

        // If we are testing, this method writes the object to a file
        doTestingFileWriteCheck(uploadFolderObject,"UploadFolder.json");

        updateProgress(c.getString(R.string.sync_uploading_changes) + "\n");

        // postFolder() checks the server's answer, then queries again
        postFolder(uploadFolderObject, this::updateConflictFile);
    }

    private void prepareUploadServerSongsAndNewLocal() {
        // Combine the current server songs with the new local songs for uploading
        if (serverSongs != null) {
            songsForUpload = new ArrayList<>(serverSongs);
        } else {
            songsForUpload = new ArrayList<>();
        }
        for (int i = 0; i < songsNotOnServer.size(); i++) {
            OpenChordsCompareObject compareObject = songsNotOnServer.get(i);
            updateProgress(c.getString(R.string.sync_preparing_item) + " (" + c.getString(R.string.song) + ")\n" + compareObject.getTitle());
            Song song = mainActivityInterface.getSQLiteHelper().getOpenChordsSong(getLocalFolderName(), compareObject.getUuid());
            if (song == null) {
                Log.e(TAG, "Couldn't get the local song to upload: " + compareObject.getTitle());
                continue;
            }
            OpenChordsSong newSong = convertOpenSongToOpenChords(song);
            newSong.setTitle(cleanSongTitleForUpload(newSong.getTitle()));
            songsForUpload.add(newSong);
            addNewConflictItemObject(c.getString(R.string.sync_song_uploaded), newSong.getTitle(), null);
        }
        if (songsNotOnServerCount > 0) {
            updateConflictItem("lastUploadNewSongs");
        }
    }

    private void prepareUploadServerSongsAndUpdates() {
        // Combine the current server songs with the newer local songs for uploading
        songsForUpload = new ArrayList<>();
        for (int i = 0; i < serverSongs.size(); i++) {
            OpenChordsSong serverSong = serverSongs.get(i);
            boolean found = false;
            for (int j = 0; j < songsOnServerOlder.size(); j++) {
                OpenChordsCompareObject compareObject = songsOnServerOlder.get(j);
                if (serverSong.getId() != null &&
                        serverSong.getId().equalsIgnoreCase(compareObject.getUuid())) {
                    updateProgress(c.getString(R.string.sync_preparing_item) + " (" + c.getString(R.string.song) + ")\n" + compareObject.getTitle());
                    Song song = mainActivityInterface.getSQLiteHelper().getSpecificSong(getLocalFolderName(), compareObject.getTitle());
                    if (song == null) {
                        // Couldn't read the local song, so keep what the server has
                        Log.e(TAG, "Couldn't get the local song to upload: " + compareObject.getTitle());
                        songsForUpload.add(serverSong);
                    } else {
                        OpenChordsSong newSong = convertOpenSongToOpenChords(song);
                        newSong.setTitle(cleanSongTitleForUpload(newSong.getTitle()));
                        songsForUpload.add(newSong);
                        addNewConflictItemObject(c.getString(R.string.sync_song_update_uploaded), newSong.getTitle(), null);
                    }
                    found = true;
                }
                if (found) {
                    break;
                }
            }
            if (!found) {
                songsForUpload.add(serverSong);
            }
        }
        if (songsOnServerOlderCount > 0) {
            updateConflictItem("lastUploadSongChanges");
        }
    }

    private void prepareUploadServerSetsAndNewLocal() {
        // Combine the current server sets with the new local sets for uploading
        if (serverSetLists != null) {
            setsForUpload = new ArrayList<>(serverSetLists);
        } else {
            setsForUpload = new ArrayList<>();
        }
        for (int i = 0; i < setListsNotOnServer.size(); i++) {
            OpenChordsCompareObject compareObject = setListsNotOnServer.get(i);
            updateProgress(c.getString(R.string.sync_preparing_item) + " (" + c.getString(R.string.set_list) + ")\n" + compareObject.getTitle());
            OpenChordsSetList openChordsSetList = convertOpenSongSetToOpenChordsSetList(getOpenSongSetCategoryStart() + compareObject.getTitle());
            if (openChordsSetList == null) {
                Log.e(TAG, "Couldn't get the local set to upload: " + compareObject.getTitle());
                continue;
            }
            setsForUpload.add(openChordsSetList);
            addNewConflictItemObject(c.getString(R.string.sync_set_uploaded), openChordsSetList.getTitle(), null);
        }
        if (setListsNotOnServerCount > 0) {
            updateConflictItem("lastUploadNewSets");
        }
    }

    private void prepareUploadServerSetsAndUpdates() {
        // Combine the current server sets with the new local sets for uploading
        setsForUpload = new ArrayList<>();
        for (int i = 0; i < serverSetLists.size(); i++) {
            OpenChordsSetList serverSetList = serverSetLists.get(i);
            boolean found = false;
            for (int j = 0; j < setListsOnServerOlder.size(); j++) {
                OpenChordsCompareObject compareObject = setListsOnServerOlder.get(j);
                if (serverSetList.getId() != null && serverSetList.getId().equalsIgnoreCase(compareObject.getUuid())) {
                    updateProgress(c.getString(R.string.sync_preparing_item) + " (" + c.getString(R.string.set) + ")\n" + compareObject.getTitle());
                    OpenChordsSetList openChordsSetList = convertOpenSongSetToOpenChordsSetList(getOpenSongSetCategoryStart() + compareObject.getTitle());
                    if (openChordsSetList == null) {
                        // Couldn't read the local set, so keep what the server has
                        Log.e(TAG, "Couldn't get the local set to upload: " + compareObject.getTitle());
                        setsForUpload.add(serverSetList);
                    } else {
                        // OpenSongApp doesn't have set cover images, so keep the one the server has
                        openChordsSetList.setCoverImage(serverSetList.getCoverImage());
                        setsForUpload.add(openChordsSetList);
                        addNewConflictItemObject(c.getString(R.string.sync_set_update_uploaded), openChordsSetList.getTitle(), null);
                    }
                    found = true;
                }
                if (found) {
                    break;
                }
            }
            if (!found) {
                setsForUpload.add(serverSetList);
            }
            if (setListsOnServerOlderCount > 0) {
                updateConflictItem("lastUploadSetChanges");
            }
        }
    }

    private void prepareUploadServerTagsAndNewLocal() {
        // Combine the current server tags with the new local song tags for uploading
        if (serverTags != null) {
            tagsForUpload = new ArrayList<>(serverTags);
        } else {
            tagsForUpload = new ArrayList<>();
        }
        tagsForUpload.addAll(newTagsForUpload);
    }

    // JustChords allows characters in song titles that we can't use in filenames.
    // Only used for songs we've made from local files (server songs are left exactly as they are)
    private String cleanSongTitleForUpload(String title) {
        if (title == null) {
            return null;
        }
        return mainActivityInterface.getStorageAccess().safeFilename(title).replace("¦¦", "|");
    }

    private String jsonNullIfEmpty(String string) {
        return (string == null || string.trim().isEmpty()) ? null : string;
    }

    private void removePointlessStuffFromSongs(ArrayList<OpenChordsSong> songobjects) {
        // This removes stuff that isn't set or required from the local or server songs
        // Empty values are set to nulls so the aren't uploaded to the json files
        for (int i = 0; i < songobjects.size(); i++) {
            OpenChordsSong songobject = songobjects.get(i);
            if (songobject!=null) {
                songobject.setTitle(trimmedOrNull(songobject.getTitle()));
                songobject.setLastUpdated(trimmedOrNull(songobject.getLastUpdated()));
                //songobject.setCapo(nullFromZero(songobject.getCapo()));
                songobject.setArtist(trimmedOrNull(songobject.getArtist()));
                songobject.setCcli(trimmedOrNull(songobject.getCcli()));
                songobject.setCopyright(trimmedOrNull(songobject.getCopyright()));
                songobject.setTempo(nullFromZero(songobject.getTempo()));
                songobject.setDuration(trimmedOrNull(songobject.getDuration()));
                songobject.setKey(trimmedOrNull(songobject.getKey()));
                if (songobject.getKey() == null) {
                    songobject.setKeyIsMinor(null);
                }
                songobject.setLastUpdated(trimmedOrNull(songobject.getLastUpdated()));
                songobject.setNotes(trimmedOrNull(songobject.getNotes()));
                songobject.setRawData(trimmedOrNull(songobject.getRawData()));
                songobject.setTimeSignature(trimmedOrNull(songobject.getTimeSignature()));
                songobject.setTranspose(trimmedOrNull(songobject.getTranspose()));
            }
        }
    }

    private void removePointlessStuffFromSetLists(ArrayList<OpenChordsSetList> setLists) {
        for (int i = 0; i < setLists.size(); i++) {
            OpenChordsSetList setList = setLists.get(i);
            setList.setTitle(trimmedOrNull(setList.getTitle()));
            setList.setNotes(trimmedOrNull(setList.getNotes()));
            setList.setLastUpdated(trimmedOrNull(setList.getLastUpdated()));
            if (setList.getItems() != null) {
                ArrayList<OpenChordsSetListItem> setListItems = setList.getItems();
                for (int j = 0; j < setListItems.size(); j++) {
                    OpenChordsSetListItem setListItem = setListItems.get(j);
                    setListItem.setTitle(trimmedOrNull(setListItem.getTitle()));
                    setListItem.setLastUpdated(trimmedOrNull(setListItem.getLastUpdated()));
                    setListItem.setNotes(trimmedOrNull(setListItem.getNotes()));
                    setListItem.setType(trimmedOrNull(setListItem.getType()));
                    setListItem.setCustomData(trimmedOrNull(setListItem.getCustomData()));
                }
            }
        }
    }

    public void deleteLocalSongs() {
        // Do this in a new thread
        runSync(() -> {
            // This gets the songs that are in the local folder that aren't in the remote one
            // These get moved to the OpenSong/Backups/ folder
            checkForConflictObject();
            String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
            for (int i = 0; i < songsNotOnServer.size(); i++) {
                OpenChordsCompareObject openChordsCompareObject = songsNotOnServer.get(i);
                updateProgress(c.getString(R.string.sync_local_song_deleted) + ":\n" + openChordsCompareObject.getTitle());

                // Get the oldUri and move to the newUri (append the .ost file extension)
                Uri uriOld = mainActivityInterface.getStorageAccess().getUriForItem("Songs",
                        mainActivityInterface.getOpenChordsAPI().getLocalFolderName(), openChordsCompareObject.getTitle());
                Uri uriNew = mainActivityInterface.getStorageAccess().getUriForItem("Backups", "",
                        openChordsCompareObject.getTitle() + ".ost");
                mainActivityInterface.getStorageAccess().renameFileFromUri(uriOld, uriNew, "Backups",
                        "", openChordsCompareObject.getTitle() + ".ost");
                addNewConflictItemObject(c.getString(R.string.sync_local_song_deleted), openChordsCompareObject.getTitle(), nowTime);
                // Remove from the database
                mainActivityInterface.getSQLiteHelper().deleteSong(getLocalFolderName(), openChordsCompareObject.getTitle());
                // Update the song menu
                updateTheSongMenu();
            }
            updateConflictFile();

            // Because we have changed something, we need to query again and compare content
            delayedQueryServer(delayForQuery);
        });
    }

    public void deleteRemoteSongs() {
        // Removes the songs from the server that aren't in the local folder
        // They are backed up to the OpenSong/Backups/ folder first
        // Do this in a new thread
        runSync(() -> {
            checkForConflictObject();
            updateProgress(c.getString(R.string.sync_delete_remote_not_in_local) + "\n" + c.getString(R.string.songs));

            // Note which songs we have locally
            java.util.HashSet<String> localIds = new java.util.HashSet<>();
            java.util.HashSet<String> localTitles = new java.util.HashSet<>();
            for (OpenChordsSong localSong : localSongs) {
                String key = uuidKey(localSong.getId());
                if (key != null) {
                    localIds.add(key);
                }
                if (localSong.getTitle() != null) {
                    localTitles.add(localSong.getTitle());
                }
            }

            // Decide which server songs we keep (they exist locally) and which get removed
            songsForUpload = new ArrayList<>();
            ArrayList<OpenChordsSong> songsToBackup = new ArrayList<>();
            for (OpenChordsSong serverSong : serverSongs) {
                String key = uuidKey(serverSong.getId());
                if ((key != null && localIds.contains(key)) ||
                        (serverSong.getTitle() != null && localTitles.contains(serverSong.getTitle()))) {
                    songsForUpload.add(serverSong);
                } else {
                    songsToBackup.add(serverSong);
                }
            }

            if (songsToBackup.isEmpty()) {
                // Nothing to remove
                delayedQueryServer(delayForQuery);
                return;
            }

            // Back up the songs we are removing first.  If we can't back one up, we keep it on the server
            String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
            for (OpenChordsSong songToBackup : songsToBackup) {
                String title = songToBackup.getTitle();
                if (title == null || title.trim().isEmpty()) {
                    title = songToBackup.getId() == null ? "backup" : songToBackup.getId();
                }
                title = mainActivityInterface.getStorageAccess().safeFilename(title);
                Song backup = convertOpenChordsToOpenSong(title, title, nowTime, songToBackup);
                backup.setFolder("Backups");
                String xml = mainActivityInterface.getProcessSong().getXML(backup);
                if (!mainActivityInterface.getStorageAccess().writeFileFromString("Backups", "", title + ".ost", xml, false)) {
                    // There was an error, so don't delete!
                    songsForUpload.add(songToBackup);
                }
            }

            OpenChordsFolderObject uploadFolderObject = new OpenChordsFolderObject();
            uploadFolderObject.setTitle(getLocalFolderName());
            uploadFolderObject.setOwnerId(openChordsFolderUuid);
            uploadFolderObject.setSongs(songsForUpload);
            uploadFolderObject.setSetLists(serverSetLists);
            uploadFolderObject.setTags(serverTags);

            updateProgress(c.getString(R.string.sync_uploading_changes) + "\n");
            // postFolder() checks the server's answer, then queries again
            postFolder(uploadFolderObject, this::updateConflictFile);
        });
    }

    public void deleteLocalSets() {
        // Do this in a new thread
        runSync(() -> {
            checkForConflictObject();
            // This gets the sets that are in the local folder that aren't in the remote one
            // These get moved to the OpenSong/Backups/ folder
            String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
            for (int i = 0; i < setListsNotOnServer.size(); i++) {
                OpenChordsCompareObject openChordsCompareObject = setListsNotOnServer.get(i);
                String title = openChordsCompareObject.getTitle();
                updateProgress(c.getString(R.string.sync_local_set_deleted) + ":\n" + title);

                // Get the oldUri and move to the newUri (append the .osts file extension)
                if (title != null && !title.startsWith(getOpenSongSetCategoryStart())) {
                    title = getOpenSongSetCategoryStart() + title;
                }
                Uri uriOld = mainActivityInterface.getStorageAccess().getUriForItem("Sets",
                        "", title);
                Uri uriNew = mainActivityInterface.getStorageAccess().getUriForItem("Backups", "",
                        title + ".osts");
                mainActivityInterface.getStorageAccess().renameFileFromUri(uriOld, uriNew, "Backups",
                        "", title + ".osts");
                addNewConflictItemObject(c.getString(R.string.sync_local_set_deleted), title, nowTime);
            }
            updateConflictFile();

            // Because we have changed something, we need to query again and compare content
            delayedQueryServer(delayForQuery);
        });
    }

    public void deleteRemoteSets() {
        // Removes the sets from the server that aren't in the local folder
        // They are backed up to the OpenSong/Backups/ folder first
        // Do this in a new thread
        runSync(() -> {
            checkForConflictObject();
            updateProgress(c.getString(R.string.sync_delete_remote_not_in_local) + "\n" + c.getString(R.string.set_lists));

            // Note which sets we have locally
            java.util.HashSet<String> localIds = new java.util.HashSet<>();
            java.util.HashSet<String> localTitles = new java.util.HashSet<>();
            for (OpenChordsSetList localSetList : localSetLists) {
                String key = uuidKey(localSetList.getId());
                if (key != null) {
                    localIds.add(key);
                }
                if (localSetList.getTitle() != null) {
                    localTitles.add(localSetList.getTitle());
                }
            }

            // Decide which server sets we keep (they exist locally) and which get removed
            setsForUpload = new ArrayList<>();
            ArrayList<OpenChordsSetList> setsToBackup = new ArrayList<>();
            for (OpenChordsSetList serverSetList : serverSetLists) {
                String key = uuidKey(serverSetList.getId());
                if ((key != null && localIds.contains(key)) ||
                        (serverSetList.getTitle() != null && localTitles.contains(serverSetList.getTitle()))) {
                    setsForUpload.add(serverSetList);
                } else {
                    setsToBackup.add(serverSetList);
                }
            }

            if (setsToBackup.isEmpty()) {
                // Nothing to remove
                delayedQueryServer(delayForQuery);
                return;
            }

            // Back up the sets we are removing first.  If we can't back one up, we keep it on the server
            String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
            for (OpenChordsSetList setToBackup : setsToBackup) {
                setToBackup.setLastUpdated(nowTime);
                String title = setToBackup.getTitle();
                title = title == null ? getOpenSongSetCategoryStart() + "backup" : title;
                if (!title.startsWith(getOpenSongSetCategoryStart())) {
                    title = getOpenSongSetCategoryStart() + title;
                }
                String xml = convertOpenChordsSetList(setToBackup);
                if (!mainActivityInterface.getStorageAccess().writeFileFromString("Backups", "", title + ".osts", xml, false)) {
                    // There was an error, so don't delete!
                    setsForUpload.add(setToBackup);
                }
            }

            OpenChordsFolderObject uploadFolderObject = new OpenChordsFolderObject();
            uploadFolderObject.setTitle(getLocalFolderName());
            uploadFolderObject.setOwnerId(openChordsFolderUuid);
            uploadFolderObject.setSongs(serverSongs);
            uploadFolderObject.setSetLists(setsForUpload);
            uploadFolderObject.setTags(serverTags);

            updateProgress(c.getString(R.string.sync_uploading_changes) + "\n");
            // postFolder() checks the server's answer, then queries again
            postFolder(uploadFolderObject, this::updateConflictFile);
        });
    }

    // Send the folder to the server.  This is the ONLY place we post the folder contents.
    // The screen is locked until the server answers.
    // If it worked, we run onSuccess and then query again.
    // If it didn't, the user is told and can use the screen again (we don't query, as nothing changed)
    private void postFolder(OpenChordsFolderObject folder, @Nullable Runnable onSuccess) {
        postFolder(folder, onSuccess, true);
    }

    // If checkServerUnchanged is true, we first make sure nobody else has changed the server since we
    // last looked.  Our upload replaces the whole folder, so otherwise their changes would be lost.
    private void postFolder(OpenChordsFolderObject folder, @Nullable Runnable onSuccess, boolean checkServerUnchanged) {
        if (openChordsFolderUuid == null || openChordsFolderUuid.isEmpty()) {
            Log.e(TAG, "No folder uuid, so we can't upload");
            abortQuery(R.string.network_error);
            return;
        }
        if (retrofitInterface == null) {
            rebuildRetrofitInterface();
        }
        ensureRequiredArrays(folder);

        // Lock the screen until we hear back.  If we never do, unlock it after 30 seconds
        if (openChordsFragment != null) {
            openChordsFragment.changeButtonsEnable(false);
        }
        delayedQueryHandler.removeCallbacks(resetIfNoResponseRunnable);
        delayedQueryHandler.postDelayed(resetIfNoResponseRunnable, 30000);

        if (!checkServerUnchanged) {
            sendFolder(folder, onSuccess);
            return;
        }

        mainActivityInterface.getThreadPoolExecutor().execute(() -> {
            int check = checkServerUnchangedSinceQuery();
            if (check == SERVER_UNCHANGED) {
                sendFolder(folder, onSuccess);
            } else if (check == SERVER_CHANGED) {
                // Someone else changed the folder.  Show the user what it looks like now
                receivedResponse();
                abortQuery(R.string.sync_server_changed);
                delayedQueryServer(delayForQuery);
            } else {
                receivedResponse();
                abortQuery(R.string.network_error);
            }
        });
    }

    // Get the folder again and see if the songs/sets are the same as when we last queried
    // This must NOT be called on the main thread
    private int checkServerUnchangedSinceQuery() {
        if (serverSignature == null) {
            return SERVER_UNCHANGED;   // Nothing to compare with
        }
        try {
            retrofit2.Response<OpenChordsFolderObject> response =
                    retrofitInterface.getOpenChordsFolder(openChordsFolderUuid, openChordsUserUuid).execute();
            if (response.code() == 401) {
                getJwtToken();   // Get a new token so the user can try again
                return SERVER_ERROR;
            }
            if (!response.isSuccessful() && response.code() != 404) {
                Log.e(TAG, "Couldn't check the server before uploading. Code " + response.code());
                return SERVER_ERROR;
            }
            OpenChordsFolderObject freshFolder = response.isSuccessful() ? response.body() : null;
            String freshSignature = freshFolder == null ? buildServerSignature(null, null) :
                    buildServerSignature(freshFolder.getSongs(), freshFolder.getSetLists());
            return freshSignature.equals(serverSignature) ? SERVER_UNCHANGED : SERVER_CHANGED;
        } catch (Exception e) {
            Log.e(TAG, "Couldn't check the server before uploading", e);
            return SERVER_ERROR;
        }
    }

    // A simple fingerprint of the songs and sets (their ids and last updated times)
    private String buildServerSignature(ArrayList<OpenChordsSong> songs, ArrayList<OpenChordsSetList> sets) {
        ArrayList<String> parts = new ArrayList<>();
        if (songs != null) {
            for (OpenChordsSong song : songs) {
                if (song != null) {
                    parts.add("s|" + signatureText(song.getId()).toLowerCase(java.util.Locale.ROOT) +
                            "|" + signatureText(song.getLastUpdated()));
                }
            }
        }
        if (sets != null) {
            for (OpenChordsSetList set : sets) {
                if (set != null) {
                    parts.add("l|" + signatureText(set.getId()).toLowerCase(java.util.Locale.ROOT) +
                            "|" + signatureText(set.getLastUpdated()));
                }
            }
        }
        java.util.Collections.sort(parts);
        StringBuilder signature = new StringBuilder();
        for (String part : parts) {
            signature.append(part).append("\n");
        }
        return signature.toString();
    }

    private String signatureText(String text) {
        return text == null ? "" : text.trim();
    }

    // Actually send the folder to the server
    private void sendFolder(OpenChordsFolderObject folder, @Nullable Runnable onSuccess) {
        retrofitInterface.postOpenChordsFolder(openChordsFolderUuid, openChordsUserUuid, folder)
                .enqueue(new Callback<ResponseBody>() {
                    @Override
                    public void onResponse(@NonNull Call<ResponseBody> call, @NonNull Response<ResponseBody> response) {
                        receivedResponse();   // this also cancels the 30 second safety net
                        final int code = response.code();
                        if (response.isSuccessful()) {
                            authRetries = 0;
                            mainActivityInterface.getThreadPoolExecutor().execute(() -> {
                                if (onSuccess != null) {
                                    onSuccess.run();
                                }
                                updateProgress(c.getString(R.string.wait) + "\n");
                                // Now the server has the changes, query again and compare
                                delayedQueryServer(delayForQuery);
                            });
                        } else {
                            // Log what the server said (this needs to be off the main thread)
                            mainActivityInterface.getThreadPoolExecutor().execute(() -> {
                                String serverError = "";
                                try {
                                    if (response.errorBody() != null) {
                                        serverError = response.errorBody().string();
                                    }
                                } catch (java.io.IOException ignored) {
                                    // Nothing more we can do
                                }
                                Log.e(TAG, "Upload failed. Code " + code + ": " + serverError);

                                // 403 means the folder is read only and we aren't the owner
                                String serverMessage = getServerMessage(serverError);
                                if (code == 403) {
                                    abortQuery(R.string.openchords_readonly);
                                } else if (code != 401 && !serverMessage.isEmpty()) {
                                    // Show what the server said, so we know what to fix
                                    abortQuery(serverMessage);
                                } else {
                                    abortQuery(R.string.network_error);
                                }
                            });
                            if (code == 401) {
                                // Get a fresh token so the user can try again
                                getJwtToken();
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                        receivedResponse();
                        Log.e(TAG, "Upload failed", t);
                        abortQuery(R.string.sync_server_noresponse_error);
                    }
                });
    }

    // The server needs songs, setlists and title.  Gson leaves out nulls, so make sure we send lists
    private void ensureRequiredArrays(OpenChordsFolderObject folder) {
        if (folder.getSongs() == null) {
            folder.setSongs(new ArrayList<>());
        }
        if (folder.getSetLists() == null) {
            folder.setSetLists(new ArrayList<>());
        }
        if (folder.getTags() == null) {
            folder.setTags(new ArrayList<>());
        }
    }

    public void addNewConflictItemObject(String action, String title, @Nullable String date) {
        OpenChordsConflictItemObject openChordsConflictItemObject = new OpenChordsConflictItemObject();
        openChordsConflictItemObject.setAction(action);
        openChordsConflictItemObject.setItem(title);
        if (date != null) {
            openChordsConflictItemObject.setDate(date);
        }
        conflictItemRecords.add(openChordsConflictItemObject);
    }

    private String trimmedOrNull(String string) {
        return (string == null || string.trim().isEmpty()) ? null : string.trim();
    }

    private Integer nullFromZero(Integer integer) {
        return (integer == null || integer == 0) ? null : integer;
    }

    public void forcePush() {
        syncLock.lock();
        try {
            forcePushLocked();
        } finally {
            syncLock.unlock();
        }
    }
    private void forcePushLocked() {
        conflictItemRecords = new ArrayList<>();
        checkForConflictObject();

        // If we need to update the uuid of local songs, do it
        updateLocalSongsUuid();

        // If we need to update the uuid of local sets, do it
        updateLocalSetsUuid();

        // This ignores the current server content and just uploads what we have on local
        updateProgress(c.getString(R.string.sync_upload_to_openchords) + "\n");

        // Prepare the upload folder object
        OpenChordsFolderObject uploadFolderObject = new OpenChordsFolderObject();
        uploadFolderObject.setTitle(getLocalFolderName());
        uploadFolderObject.setOwnerId(openChordsFolderUuid);

        // Deal with the songs
        songsForUpload = new ArrayList<>(localSongs);
        String nowTime = mainActivityInterface.getTimeTools().getNowIsoTime();
        for (int i = 0; i < localSongs.size(); i++) {
            OpenChordsSong song = localSongs.get(i);
            addNewConflictItemObject(c.getString(R.string.sync_last_force_uploaded), song.getTitle(), nowTime);
        }
        uploadFolderObject.setSongs(songsForUpload);

        // Deal with the sets
        setsForUpload = new ArrayList<>(localSetLists);
        for (int i = 0; i < localSetLists.size(); i++) {
            OpenChordsSetList set = localSetLists.get(i);
            addNewConflictItemObject(c.getString(R.string.sync_set_force_uploaded), set.getTitle(), nowTime);
        }
        uploadFolderObject.setSetLists(setsForUpload);

        // Deal with the tags
        uploadFolderObject.setTags(newTagsForUpload);

        updateConflictItem("lastForcePush");

        // If we are testing, this method writes the object to a file
        doTestingFileWriteCheck(uploadFolderObject,"UploadFolder.json");

        // postFolder() checks the server's answer, then queries again
        postFolder(uploadFolderObject, this::updateConflictFile, false);
    }


    // Update the song menu if we have downloaded files
    private void updateTheSongMenu() {
        // Now update the song menu as we have downloaded files
        mainActivityInterface.getSongListBuildIndex().setIndexRequired(true);
        mainActivityInterface.getSongListBuildIndex().setFullIndexRequired(true);
        String folder = null;
        if (serverFolder!=null) {
            folder = serverFolder.getTitle();
        }
        mainActivityInterface.setWhattodo("openChordsSyncWait");
        if (openChordsFragment!=null) {
            openChordsFragment.changeButtonsEnable(false);
            openChordsFragment.updateProgress(c.getString(R.string.processing));
        }
        mainActivityInterface.fullIndex(folder);
    }


    // Clear sync objects to free memory
    // Called when closing the OpenChordsFragment and starting sync check
    public void clearSyncObjects() {
        // The server objects
        if (serverSongs != null) {
            serverSongs.clear();
        } else {
            serverSongs = new ArrayList<>();
        }
        if (serverTags != null) {
            serverTags.clear();
        } else {
            serverTags = new ArrayList<>();
        }
        if (serverSetLists != null) {
            serverSetLists.clear();
        } else {
            serverSetLists = new ArrayList<>();
        }
        serverFolder = null;

        // The local objects
        localSongs.clear();
        localSetLists.clear();

        // The upload objects
        songsForUpload.clear();
        setsForUpload.clear();
        tagsForUpload.clear();
        newTagsForUpload.clear();

        // The comparison objects
        songsNotOnLocal.clear();
        songsNotOnServer.clear();
        songsOnLocalOlder.clear();
        songsOnServerOlder.clear();
        localSongsCompareObjects.clear();
        localSetListsCompareObjects.clear();
        setListsNotOnLocal.clear();
        setListsNotOnServer.clear();
        setListsOnLocalOlder.clear();
        setListsOnServerOlder.clear();
        serverSongsCompareObjects.clear();
        serverSetListsCompareObjects.clear();
        localSongNeedsServerUUID.clear();
        localSetListNeedsServerUUID.clear();

        // Reset the counts
        songsNotOnLocalCount = 0;
        songsNotOnServerCount = 0;
        songsWithNoChangesCount = 0;
        songsOnLocalOlderCount = 0;
        songsOnServerOlderCount = 0;
        setListsNotOnLocalCount = 0;
        setListsNotOnServerCount = 0;
        setListsOnLocalOlderCount = 0;
        setListsOnServerOlderCount = 0;
        setListsWithNoChangesCount = 0;
    }

    // Deal with maintaining the conflict file record
    public void loadConflictObject() {
        Uri conflictCheckUri = mainActivityInterface.getStorageAccess().getUriForItem("Settings", "", conflictCheckFile);
        if (!mainActivityInterface.getStorageAccess().uriExists(conflictCheckUri)) {
            openChordsConflictCheck = new OpenChordsConflictCheck();
            OpenChordsConflictObject openChordsConflictObject = new OpenChordsConflictObject();
            openChordsConflictObject.setUuid(openChordsFolderUuid);
            openChordsConflictObjects.add(openChordsConflictObject);
            openChordsConflictCheck.setConflictObects(openChordsConflictObjects);
            if (mainActivityInterface.getStorageAccess().getUriTreeHome() != null) {
                updateConflictFile();
            }
        } else {
            openChordsConflictCheck = gson.fromJson(
                    mainActivityInterface.getStorageAccess().readTextFileToString(
                            mainActivityInterface.getStorageAccess().getInputStream(conflictCheckUri)),
                    OpenChordsConflictCheck.class);
            if (openChordsConflictCheck==null) {
                openChordsConflictObjects = new ArrayList<>();
            } else {
                openChordsConflictObjects = openChordsConflictCheck.getConflictObjects();
            }
        }
    }

    private void updateConflictItem(String which) {
        for (int i = 0; i < openChordsConflictObjects.size(); i++) {
            OpenChordsConflictObject conflictObject = openChordsConflictObjects.get(i);
            if (conflictObject.getUuid() != null && conflictObject.getUuid().equalsIgnoreCase(openChordsFolderUuid)) {
                String isoTime = mainActivityInterface.getTimeTools().getNowIsoTime();
                switch (which) {
                    case "lastQuery":
                        conflictObject.setLastQuery(isoTime);
                        break;
                    case "lastUploadNewSongs":
                        conflictObject.setLastUploadNewSongs(isoTime);
                        break;
                    case "lastUploadNewSets":
                        conflictObject.setLastUploadNewSets(isoTime);
                        break;
                    case "lastUploadSongChanges":
                        conflictObject.setLastUploadSongChanges(isoTime);
                        break;
                    case "lastUploadSetChanges":
                        conflictObject.setLastUploadSetChanges(isoTime);
                        break;
                    case "lastDownloadNewSongs":
                        conflictObject.setLastDownloadNewSongs(isoTime);
                        break;
                    case "lastDownloadNewSets":
                        conflictObject.setLastDownloadNewSets(isoTime);
                        break;
                    case "lastDownloadSongChanges":
                        conflictObject.setLastDownloadSongChanges(isoTime);
                        break;
                    case "lastDownloadSetChanges":
                        conflictObject.setLastDownloadSetChanges(isoTime);
                        break;
                    case "lastForcePush":
                        conflictObject.setLastForcePush(isoTime);
                        break;
                    case "lastForcePull":
                        conflictObject.setLastForcePull(isoTime);
                        break;
                }
                break;
            }
        }
        openChordsConflictCheck.setConflictObects(openChordsConflictObjects);
    }

    private void updateConflictFile() {
        ArrayList<OpenChordsConflictObject> openChordsConflictObjects = openChordsConflictCheck.getConflictObjects();
        for (int i = 0; i < openChordsConflictObjects.size(); i++) {
            OpenChordsConflictObject conflictObject = openChordsConflictObjects.get(i);
            if (conflictObject.getUuid() != null && conflictObject.getUuid().equalsIgnoreCase(openChordsFolderUuid)) {
                conflictObject.setItems(conflictItemRecords);
                break;
            }
        }
        openChordsConflictCheck.setConflictObects(openChordsConflictObjects);
        String json = gson.toJson(openChordsConflictCheck);
        mainActivityInterface.getStorageAccess().writeFileFromString("Settings", "", conflictCheckFile, json, false);
    }

    private void checkForConflictObject() {
        boolean found = false;
        for (int i = 0; i < openChordsConflictObjects.size(); i++) {
            OpenChordsConflictObject conflictObject = openChordsConflictObjects.get(i);
            if (conflictObject.getUuid() != null && conflictObject.getUuid().equalsIgnoreCase(openChordsFolderUuid)) {
                found = true;
                break;
            }
        }
        if (!found) {
            OpenChordsConflictObject openChordsConflictObject = new OpenChordsConflictObject();
            openChordsConflictObject.setUuid(openChordsFolderUuid);
            openChordsConflictObjects.add(openChordsConflictObject);
            openChordsConflictCheck.setConflictObects(openChordsConflictObjects);
            updateConflictFile();
        }
    }

    public String getLastModified(String which) {
        String returnVal = c.getString(R.string.is_not_set);
        for (int i = 0; i < openChordsConflictObjects.size(); i++) {
            OpenChordsConflictObject conflictObject = openChordsConflictObjects.get(i);
            if (conflictObject.getUuid() != null && conflictObject.getUuid().equalsIgnoreCase(openChordsFolderUuid)) {
                switch (which) {
                    case "lastQuery":
                        returnVal = conflictObject.getLastQuery();
                        break;
                    case "lastUploadNewSongs":
                        returnVal = conflictObject.getLastUploadNewSongs();
                        break;
                    case "lastUploadNewSets":
                        returnVal = conflictObject.getLastUploadNewSets();
                        break;
                    case "lastUploadSongChanges":
                        returnVal = conflictObject.getLastUploadSongChanges();
                        break;
                    case "lastUploadSetChanges":
                        returnVal = conflictObject.getLastUploadSetChanges();
                        break;
                    case "lastDownloadNewSongs":
                        returnVal = conflictObject.getLastDownloadNewSongs();
                        break;
                    case "lastDownloadNewSets":
                        returnVal = conflictObject.getLastDownloadNewSets();
                        break;
                    case "lastDownloadSongChanges":
                        returnVal = conflictObject.getLastDownloadSongChanges();
                        break;
                    case "lastDownloadSetChanges":
                        returnVal = conflictObject.getLastDownloadSetChanges();
                        break;
                    case "lastForcePush":
                        returnVal = conflictObject.getLastForcePush();
                        break;
                    case "lastForcePull":
                        returnVal = conflictObject.getLastForcePull();
                        break;
                }
            }
        }
        if (returnVal == null) {
            returnVal = c.getString(R.string.is_not_set);
        }
        return returnVal;
    }


    // Deal with the local folder uuid records
    public ArrayList<String> getValidFolders() {
        ArrayList<String> validFolders = new ArrayList<>();
        ArrayList<String> allFolders = mainActivityInterface.getSQLiteHelper().getFolders();
        for (int i = 0; i < allFolders.size(); i++) {
            String folder = allFolders.get(i);
            if (!folder.contains("/")) {
                validFolders.add(folder);
            }
        }
        return validFolders;
    }

    private void loadAndCheckOpenSongFolderObject() {
        // This checks our json file/object for our record of folders and uuids
        // If the object doesn't exist, a new one is created
        // If the object is out of date (i.e. has different folders), update it
        // This is called when initialising the class and when we open the OpenChordsFragment
        Uri openSongFolderUri = mainActivityInterface.getStorageAccess().getUriForItem("Settings", "", songFolderUUIDsFile);
        ArrayList<String> validFolders = getValidFolders();

        if (!mainActivityInterface.getStorageAccess().uriExists(openSongFolderUri)) {
            // Create a new one
            openSongFolderObject = new OpenSongFolderObject();
            openSongFolderObject.setOwnerID(openChordsUserUuid);
            OpenSongFolderRecordObject openSongFolderRecordObject;
            // Go through each folder in our system and create a UUID
            openSongFolderRecordObjects = new ArrayList<>();
            for (int i = 0; i < validFolders.size(); i++) {
                // Create a new record
                String folder = validFolders.get(i);
                openSongFolderRecordObject = new OpenSongFolderRecordObject();
                openSongFolderRecordObject.setFolderName(folder);
                openSongFolderRecordObject.setFolderUuid(newUuid());
                openSongFolderRecordObject.setFolderOwnerUuid(newUuid());
                // Add the record to the list
                openSongFolderRecordObjects.add(openSongFolderRecordObject);
            }
            // Add the records to our folderObject
            openSongFolderObject.setOpenSongFolderRecordObjects(openSongFolderRecordObjects);
            // Now save the new json file
            saveOpenSongFolderObject();
        } else {
            // Load the existing information
            openSongFolderObject = gson.fromJson(
                    mainActivityInterface.getStorageAccess().readTextFileToString(
                            mainActivityInterface.getStorageAccess().getInputStream(openSongFolderUri)),
                    OpenSongFolderObject.class);
            openSongFolderRecordObjects = openSongFolderObject.getOpenSongFolderRecordObjects();

            // Now check if the entries are valid (i.e. the folder exists)
            boolean changes = false;
            // Check for references to folders that are no longer valid
            if (openSongFolderRecordObjects != null) {
                for (int i = 0; i < openSongFolderRecordObjects.size(); i++) {
                    OpenSongFolderRecordObject openSongFolderRecordObject = openSongFolderRecordObjects.get(i);
                    if (!validFolders.contains(openSongFolderRecordObject.getFolderName())) {
                        // This folder is no longer valid, so remove it
                        openSongFolderRecordObjects.remove(openSongFolderRecordObjects.get(i));
                        changes = true;
                    }
                }
            }

            // Now check that we have a record of all existing folders
            if (openSongFolderRecordObjects != null) {
                for (int i = 0; i < validFolders.size(); i++) {
                    String folder = validFolders.get(i);
                    boolean found = false;
                    for (int j = 0; j < openSongFolderRecordObjects.size(); j++) {
                        OpenSongFolderRecordObject openSongFolderRecordObject = openSongFolderRecordObjects.get(j);
                        if (openSongFolderRecordObject.getFolderName() != null && openSongFolderRecordObject.getFolderName().equals(folder)) {
                            found = true;
                            break;
                        }
                    }
                    if (!found) {
                        // We don't have a record of this folder, so add it
                        openSongFolderRecordObjects.add(createNewFolderRecordObject(folder,
                                newUuid()));
                        changes = true;
                    }
                }
            }
            if (changes) {
                saveOpenSongFolderObject();
            }
        }
    }

    public void updateFolderObjectUUID(int index, String newUUID) {
        openSongFolderRecordObjects.get(index).setFolderUuid(newUUID);
        openSongFolderRecordObjects.get(index).setFolderOwnerUuid(openChordsUserUuid);
        saveOpenSongFolderObject();
    }

    public ArrayList<OpenSongFolderRecordObject> getOpenSongFolderRecordObjects() {
        return openSongFolderRecordObjects;
    }

    private void saveOpenSongFolderObject() {
        openSongFolderObject.setOpenSongFolderRecordObjects(openSongFolderRecordObjects);
        mainActivityInterface.getStorageAccess().writeFileFromString("Settings", "",
                songFolderUUIDsFile, gson.toJson(openSongFolderObject), false);
    }

    public String getOpenSongFolderUuidFromName(@Nullable String folderName) {
        if (folderName != null) {
            for (int i = 0; i < openSongFolderRecordObjects.size(); i++) {
                OpenSongFolderRecordObject openSongFolderRecordObject = openSongFolderRecordObjects.get(i);
                if (openSongFolderRecordObject.getFolderName() != null &&
                        openSongFolderRecordObject.getFolderName().equals(folderName)) {
                    return openSongFolderRecordObject.getFolderUuid();
                }
            }
        }
        return null;
    }

    public @Nullable String getOpenSongFolderNameFromUUID(@Nullable String folderUuid) {
        if (folderUuid != null) {
            for (int i = 0; i < openSongFolderRecordObjects.size(); i++) {
                OpenSongFolderRecordObject openSongFolderRecordObject = openSongFolderRecordObjects.get(i);
                if (openSongFolderRecordObject.getFolderUuid() != null &&
                        openSongFolderRecordObject.getFolderUuid().equalsIgnoreCase(folderUuid)) {
                    return openSongFolderRecordObject.getFolderName();
                }
            }
        }
        return null;
    }

    public void changeOpenSongFolderUUID(String oldUuid, String newUuid) {
        // This will be called if we receive a link for an OpenChords folder
        // This is needed as we already have this folder, but with our own uuid
        // We need to update our local uuid to match the OpenChords folder
        for (int i = 0; i < openSongFolderRecordObjects.size(); i++) {
            OpenSongFolderRecordObject openSongFolderRecordObject = openSongFolderRecordObjects.get(i);
            if (openSongFolderRecordObject.getFolderUuid() != null && openSongFolderRecordObject.getFolderUuid().equalsIgnoreCase(oldUuid)) {
                openSongFolderRecordObject.setFolderUuid(newUuid);
                openSongFolderRecordObject.setFolderOwnerUuid(String.valueOf(newUuid));
                break;
            }
        }
        // Now save the json file
        saveOpenSongFolderObject();
    }

    private OpenSongFolderRecordObject createNewFolderRecordObject(String folderName,
                                                                   String folderUuid) {
        OpenSongFolderRecordObject openSongFolderRecordObject = new OpenSongFolderRecordObject();
        openSongFolderRecordObject.setFolderName(folderName);
        openSongFolderRecordObject.setFolderUuid(folderUuid);
        openSongFolderRecordObject.setFolderOwnerUuid(folderUuid);
        return openSongFolderRecordObject;
    }

    private void checkCreateLocalFolder() {
        // If we don't have a folder, create it
        String folderName = getOpenSongFolderNameFromUUID(openChordsFolderUuid);
        if (folderName == null && !openChordsFolderName.equalsIgnoreCase("MAIN") &&
                !openChordsFolderName.equalsIgnoreCase(mainActivityInterface.getMainfoldername())) {
            mainActivityInterface.getStorageAccess().createFolder("Songs", "", openChordsFolderName, false);
            localFolderName = openChordsFolderName;
            openSongFolderRecordObjects.add(createNewFolderRecordObject(openChordsFolderName, openChordsFolderUuid));
            saveOpenSongFolderObject();
        }
    }

    public void updateLocalSongsUuid() {
        if (!localSongNeedsServerUUID.isEmpty()) {
            for (int i = 0; i < localSongNeedsServerUUID.size(); i++) {
                OpenChordsCompareObject openChordsCompareObject = localSongNeedsServerUUID.get(i);
                // Get the existing local song
                Song localSong = mainActivityInterface.getSQLiteHelper().getSpecificSong(getLocalFolderName(), openChordsCompareObject.getTitle());
                if (localSong != null) {
                    localSong.setUuid(openChordsCompareObject.getUuid());
                    mainActivityInterface.getSaveSong().setResetLastModified(false);
                    mainActivityInterface.getSQLiteHelper().updateSong(localSong);
                    mainActivityInterface.getSaveSong().updateSong(localSong, false);
                    mainActivityInterface.getSaveSong().setResetLastModified(true);
                }
            }
        }
    }

    public void updateLocalSetsUuid() {
        if (!localSetListNeedsServerUUID.isEmpty()) {
            for (int i = 0; i < localSetListNeedsServerUUID.size(); i++) {
                OpenChordsCompareObject openChordsCompareObject = localSetListNeedsServerUUID.get(i);
                // Get the existing local song
                String setName = getOpenSongSetCategoryStart() + openChordsCompareObject.getTitle();
                Uri uri = mainActivityInterface.getStorageAccess().getUriForItem("Sets", "", setName);
                if (mainActivityInterface.getStorageAccess().uriExists(uri)) {
                    String xml = mainActivityInterface.getStorageAccess().readTextFileToString(
                            mainActivityInterface.getStorageAccess().getInputStream(uri));
                    String substring = null;
                    if (xml.contains("<uuid>") && xml.contains("</uuid>")) {
                        int startpos = xml.indexOf("<uuid>") + 6;
                        int endpos = xml.indexOf("</uuid>");
                        if (endpos > startpos) {
                            substring = xml.substring(startpos, endpos);
                        }
                    }
                    if (substring != null && openChordsCompareObject.getUuid() != null) {
                        xml = xml.replace(substring, openChordsCompareObject.getUuid());
                        mainActivityInterface.getStorageAccess().writeFileFromString("Sets", "", setName, xml, false);
                    }

                }
            }
        }
    }

    public boolean getIsOwner() {
        return isOwner;
    }
    public boolean getIsReadOnly() {
        return isReadOnly;
    }
    public void changeReadOnly(boolean isReadOnly) {
        OpenChordsFolderPermissionsObject permissionsObject = new OpenChordsFolderPermissionsObject();
        permissionsObject.setReadonly(isReadOnly);
        permissionsObject.setUserID(openChordsUserUuid);
        Call<ResponseBody> call = retrofitInterface.postOpenChordsFolderReadOnly(openChordsFolderUuid,permissionsObject);
        call.enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(@NonNull Call<ResponseBody> call, @NonNull Response<ResponseBody> response) {
                receivedResponse();
                // this method is called when we get response from our api.
                try (ResponseBody responseBody = response.body()) {
                    if (responseBody!=null) {
                        openChordsFragment.changeButtonsEnable(false);
                        updateProgress(c.getString(R.string.wait) + "\n");

                        // Because we have changed something, we need to query again and compare content
                        delayedQueryServer(delayForQuery);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                // We received a response (even though it was a failure!)
                receivedResponse();

                // Alert the user to the error
                mainActivityInterface.getShowToast().doIt(c.getString(R.string.sync_server_noresponse_error));

                // Allow the user interaction again
                if (openChordsFragment!=null) {
                    openChordsFragment.changeButtonsEnable(true);
                    openChordsFragment.updateFolderMessage();
                }
            }
        });
    }
    public boolean getFolderExists() {
        return serverFolder != null;
    }

    public boolean getFolderIsDifferentUuid() {
        return folderIsDifferentUuid;
    }

    public ArrayList<OpenChordsCompareObject> getLocalSongsCompareObjects() {
        return localSongsCompareObjects;
    }

    public ArrayList<OpenChordsCompareObject> getServerSongsCompareObjects() {
        return serverSongsCompareObjects;
    }

    public long getLastModifiedLong(OpenChordsCompareObject openChordsCompareObject) {
        if (openChordsCompareObject!=null) {
            return getLastModifiedLong(openChordsCompareObject.getLastModified());
        } else {
            return 0;
        }
    }
    public long getLastModifiedLong(String lastModifiedString) {
        // Returns the time in milliseconds (UTC), or 0 if we have no usable date
        if (lastModifiedString == null || lastModifiedString.trim().isEmpty()) {
            return 0;
        }
        String s = lastModifiedString.trim();
        try {
            // e.g. 2025-01-14T07:17:02Z or 2025-01-14T07:17:02.123+01:00
            return OffsetDateTime.parse(s).toInstant().toEpochMilli();
        } catch (Exception ignored) {
            // Try the next format
        }
        try {
            // No timezone given, so assume UTC (also copes with a space instead of the T)
            return java.time.LocalDateTime.parse(s.replace(' ', 'T')).toInstant(ZoneOffset.UTC).toEpochMilli();
        } catch (Exception ignored) {
            // Try the next format
        }
        if (s.matches("\\d{10}")) {
            return Long.parseLong(s) * 1000;    // Epoch seconds
        } else if (s.matches("\\d{13}")) {
            return Long.parseLong(s);           // Epoch milliseconds
        }
        Log.w(TAG, "Couldn't read the date: " + s);
        return 0;
    }

    public void doTestingFileWriteCheck(OpenChordsFolderObject testObject, String filename) {
        // TODO Check if we're testing
        // If so, uncomment
        //String uploadObjectString = MainActivity.gson.toJson(testObject);
        //mainActivityInterface.getStorageAccess().writeFileFromString("Settings","",filename,uploadObjectString,false);
    }

    public void doTestingFolderDownload() {
        // TODO Check if we're testing
        // If so, uncomment
        //String folderJson = MainActivity.gson.toJson(openSongFolderObject);
        //mainActivityInterface.getStorageAccess().writeFileFromString("Settings","","testingFolderObject.json",folderJson,false);
    }

    // So we don't get stuck in a loop and keep querying the server, we use the logic below
    // Once we start the query process, we keep a boolean flag record.
    // This is only reset once we finish the response action (or a failure/error happens)
    // or if we wait 10s without a response from the server
    public void delayedQueryServer(long delayTime) {
        // Query the server again after a fixed delay
        removeCallbacks();
        Log.d(TAG,"Running delayedQueryRunnable()");
        delayedQueryHandler.postDelayed(delayedQueryRunnable, delayTime);
        // Set the timeout safety check to 5s beyond our initial delay
        delayedQueryHandler.postDelayed(resetIfNoResponseRunnable,delayTime+5000);
    }
    public void removeCallbacks() {
        delayedQueryHandler.removeCallbacks(delayedQueryRunnable);
        delayedQueryHandler.removeCallbacks(resetIfNoResponseRunnable);
    }

    public void receivedResponse() {
        removeCallbacks();
    }

    private String replaceHeadingPrefix(String heading, String[] aliases, String shortCode) {
        String[] sorted = aliases.clone();
        java.util.Arrays.sort(sorted, (a, b) -> Integer.compare(b.length(), a.length()));
        for (String alias : sorted) {
            if (alias != null && heading.regionMatches(true, 0, alias, 0, alias.length())) {
                return shortCode + heading.substring(alias.length());
            }
        }
        return heading;
    }
}