package com.garethevans.church.opensongtablet.links;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.fragment.app.Fragment;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.BottomSheetCommon;
import com.garethevans.church.opensongtablet.databinding.BottomSheetLinksBinding;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;

public class LinksBottomSheet extends BottomSheetCommon {

    private static final String TAG = "LinkBottomSheet";
    private BottomSheetLinksBinding myView;
    private MainActivityInterface mainActivityInterface;
    private MediaPlayer mediaPlayer;
    private ActivityResultLauncher<Intent> activityResultLauncher;
    private final String fragName;
    private final Fragment callingFragment;
    private String link_youtube_string="", link_search_youtube_string="", youtube_string="",
            music_string="", link_audio_string="", link_search_document_string="", link_web_string="",
            link_search_web_string="", link_file_string="", success_string="", error_string="",
            nothing_selected_string="", link_error_string="";
    private final String PKG_YOUTUBE = "com.google.android.youtube";
    private final String PKG_YOUTUBE_MUSIC = "com.google.android.apps.youtube.music";

    public LinksBottomSheet() {
        // Default constructor required to avoid re-instantiation failures
        // Just close the bottom sheet
        fragName = "";
        callingFragment = null;
        try {
            dismiss();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    LinksBottomSheet(String fragName, Fragment callingFragment) {
        this.fragName = fragName;
        this.callingFragment = callingFragment;
    }
    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mainActivityInterface = (MainActivityInterface) context;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        myView = BottomSheetLinksBinding.inflate(inflater, container, false);

        myView.dialogHeading.setClose(this);

        mainActivityInterface.registerFragment(this,"LinksBottomSheet");

        prepareStrings();

        myView.nestedScrollView.setFabToAnimate(myView.openLink);
        return myView.getRoot();
    }

    private void prepareStrings() {
        if (getContext()!=null) {
            link_youtube_string = getString(R.string.link_youtube);
            link_search_youtube_string = getString(R.string.link_search_youtube);
            youtube_string = getString(R.string.youtube);
            music_string = getString(R.string.music);
            link_audio_string = getString(R.string.link_audio);
            link_search_document_string = getString(R.string.link_search_document);
            link_web_string = getString(R.string.link_web);
            link_search_web_string = getString(R.string.link_search_web);
            link_file_string = getString(R.string.link_file);
            success_string = getString(R.string.success);
            error_string = getString(R.string.error);
            nothing_selected_string = getString(R.string.nothing_selected);
            link_error_string = getString(R.string.link_error);
        }
    }
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Decide on the type of link and set the appropriate values
        setupViews();

        // Initialise the launcher
        activityResultLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            Log.d(TAG,"resultCode()="+result.getResultCode());
            if (result.getResultCode() == Activity.RESULT_OK) {
                try {
                    Intent data = result.getData();
                    if (data != null) {
                        Uri contentUri = data.getData();

                        // If this is a localised (i.e. inside OpenSong folder), we don't need to take the permissions
                        // There is a limit of 128-512 permissions allowed (depending on Android version).
                        String localisedUri = mainActivityInterface.getStorageAccess().fixUriToLocal(contentUri);
                        if (!localisedUri.contains("../OpenSong/") && getActivity()!=null) {
                            ContentResolver resolver = getActivity().getContentResolver();
                            if (resolver!=null && contentUri!=null) {
                                resolver.takePersistableUriPermission(contentUri, mainActivityInterface.getStorageAccess().getTakePersistentWriteUriFlags());
                            }
                        }
                        myView.linkLocation.setText(mainActivityInterface.getStorageAccess().fixUriToLocal(contentUri));
                    }
                } catch (Exception e) {
                    badLink();
                    e.printStackTrace();
                }
            }
        });
    }

    private void setupViews() {
        Log.d(TAG,mainActivityInterface.getWhattodo());
        switch (mainActivityInterface.getWhattodo()) {

            //music.youtube.com/watch?v=
            case "linkAudio":
                myView.dialogHeading.setText(link_audio_string);
                myView.linkLocation.setText(mainActivityInterface.getSong().getLinkaudio());
                if (getContext()!=null) {
                    myView.openLink.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.play));
                }
                myView.padLink.setVisibility(View.VISIBLE);
                myView.padLink.setOnClickListener(view -> setLinkAsPad());
                myView.padLink.setVisibility(View.VISIBLE);
                myView.openLink.setOnClickListener(view -> previewAudio(true));
                myView.searchLink.setHint(link_search_document_string);
                myView.searchLink.setOnClickListener(view -> searchFile("audio/*"));
                break;
            case "linkOnline":
                myView.dialogHeading.setText(link_web_string);
                myView.linkLocation.setText(mainActivityInterface.getSong().getLinkweb());
                if (getContext()!=null) {
                    myView.openLink.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.web));
                }
                myView.openLink.setOnClickListener(view -> openDocument());
                myView.searchLink.setHint(link_search_web_string);
                myView.searchLink.setOnClickListener(view -> openBrowser("https://www.google.com/search?q="));
                break;
            case "linkOther":
                myView.dialogHeading.setText(link_file_string);
                myView.linkLocation.setText(mainActivityInterface.getSong().getLinkother());
                if (getContext()!=null) {
                    myView.openLink.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.xml));
                }
                myView.openLink.setOnClickListener(view -> openDocument());
                myView.searchLink.setHint(link_search_document_string);
                myView.searchLink.setOnClickListener(view -> searchFile("*/*"));
                break;
            case "linkYouTube":
            default:
                myView.dialogHeading.setText(link_youtube_string);
                myView.linkLocation.setText(mainActivityInterface.getSong().getLinkyoutube());
                if (myView.linkLocation.getText().toString().contains("music.youtube.com")) {
                    myView.youTubeOrMusic.setSliderPos(1);
                } else {
                    myView.youTubeOrMusic.setSliderPos(0);
                }
                if (getContext()!=null) {
                    myView.openLink.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.youtube));
                }
                myView.openLink.setOnClickListener(view -> openDocument());
                myView.searchLink.setHint(link_search_youtube_string);
                myView.searchLink.setOnClickListener(view -> {
                    String query = Uri.encode((mainActivityInterface.getSong().getTitle() + " " +
                            mainActivityInterface.getSong().getAuthor()).trim());
                    if (myView.youTubeOrMusic.getValue() == 0) {
                        openYouTubeUrl("https://www.youtube.com/results?search_query=" + query, PKG_YOUTUBE);
                    } else {
                        openYouTubeUrl("https://music.youtube.com/search?q=" + query, PKG_YOUTUBE_MUSIC);
                    }
                });
                myView.youTubeOrMusic.setVisibility(View.VISIBLE);
                myView.youTubeOrMusic.setTextRight(youtube_string + " " + music_string);
                break;

        }
        myView.resetLink.setOnClickListener(view -> resetLink());
        myView.dialogHeading.setClose(this);
        myView.saveLink.setOnClickListener(view -> updateSong());
    }

    private void openBrowser(String baseUrl) {
        String query = Uri.encode((mainActivityInterface.getSong().getTitle() + " " +
                mainActivityInterface.getSong().getAuthor()).trim());
        String address = baseUrl + query;

        if (!address.trim().startsWith("http://") && !address.trim().startsWith("https://")) {
            address = "https://" + address.trim();
            myView.linkLocation.setText(address);
        }
        mainActivityInterface.openDocument(address);
    }

    private void searchFile(String mimeType) {
        // Try to open at the default OpenSong location
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        if (mimeType.equals("audio/*")) {
            // 1. Broaden the filter to ensure the picker always opens across all OEM devices
            intent.setType("*/*");

            // 2. Explicitly supply the accepted audio MIME types so the picker still highlights/filters audio
            String[] mimeTypes = {
                    "audio/mpeg",    // .mp3, .m4a
                    "audio/wav",     // .wav
                    "audio/aac",     // .aac
                    "audio/ogg",     // .ogg, .opus
                    "audio/mp4",     // .mp4 audio
                    "application/ogg"
            };
            intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        } else {
        intent.setType(mimeType);
        }
        intent.addFlags(mainActivityInterface.getStorageAccess().getAddPersistentWriteUriFlags());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                    mainActivityInterface.getStorageAccess().getUriForItem("Media","",""));
        }
        activityResultLauncher.launch(intent);
    }

    private void openDocument() {
        String link = getLinkText().trim();
        Log.d(TAG, "getLinkText(): " + link);

        if (link.isEmpty()) {
            myView.linkLocation.requestFocus();
            return;
        }

        if (!link.contains("http")) {
            Uri uri = mainActivityInterface.getStorageAccess().fixLocalisedUri(link);
            mainActivityInterface.openDocument(uri.toString());
        } else if (link.contains("music.youtube.com")) {
            openYouTubeUrl(link, PKG_YOUTUBE_MUSIC);
        } else if (link.contains("youtube.com") || link.contains("youtu.be")) {
            openYouTubeUrl(link, PKG_YOUTUBE);
        } else {
            mainActivityInterface.openDocument(link);
        }
    }

    private void openYouTubeUrl(String url, String targetPackage) {
        if (getContext() != null) {
            setShareRecipientEnabled(true);
            try {
                Intent appIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                appIntent.setPackage(targetPackage);
                appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(appIntent);
                return;
            } catch (android.content.ActivityNotFoundException e) {
                Log.d(TAG, "App not installed (" + targetPackage + "), falling back to web: " + url);
            } catch (Exception e) {
                Log.e(TAG, "Error opening app intent, falling back to web", e);
            }
        }
        // Fallback to web version if the app isn't installed or couldn't handle the link
        mainActivityInterface.openDocument(url);
    }

    private void resetLink() {
        myView.linkLocation.setText("");
        updateSong();
    }

    private String getLinkText() {
        return myView.linkLocation.getText().toString();
    }

    private void updateSong() {
        switch (mainActivityInterface.getWhattodo()) {
            case "linkAudio":
                mainActivityInterface.getSong().setLinkaudio(getLinkText());
                break;
            case "linkOnline":
                mainActivityInterface.getSong().setLinkweb(getLinkText());
                break;
            case "linkOther":
                mainActivityInterface.getSong().setLinkother(getLinkText());
                break;
            case "linkYouTube":
            default:
                mainActivityInterface.getSong().setLinkyoutube(getLinkText());
                break;

        }
        if (mainActivityInterface.getSaveSong().updateSong(mainActivityInterface.getSong(),false)) {
            mainActivityInterface.getShowToast().doItBottomSheet(success_string,myView.getRoot());
            Log.d(TAG,"Success");
        } else {
            mainActivityInterface.getShowToast().doItBottomSheet(error_string,myView.getRoot());
        }
        if (callingFragment!=null) {
            mainActivityInterface.updateFragment(fragName, callingFragment, null);
        }
    }

    // Called from MainActivity if we receive a YouTube link
    public void applySharedLink(@NonNull String url) {
        if (myView == null) {
            return;
        }
        myView.linkLocation.setText(url);
        if (myView.youTubeOrMusic != null) {
            if (url.contains("music.youtube.com")) {
                myView.youTubeOrMusic.setSliderPos(1);
            } else if (url.contains("youtube.com") || url.contains("youtu.be")) {
                myView.youTubeOrMusic.setSliderPos(0);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        setShareRecipientEnabled(false);
        mainActivityInterface.registerFragment(null,"LinksBottomSheet");
        activityResultLauncher.unregister();
        myView = null;
    }

    private void previewAudio(boolean doPlay) {
        // For audio files, we will attempt playback here using a mediaplayer
        // If we don't want to play, it is because we're checking the file works
        mediaPlayer = new MediaPlayer();
        if (!getLinkText().isEmpty()) {
            Uri uri = mainActivityInterface.getStorageAccess().fixLocalisedUri(getLinkText());
            if (mainActivityInterface.getStorageAccess().uriExists(uri) && getContext()!=null) {
                try {
                    mediaPlayer.setDataSource(getContext(), uri);
                    mediaPlayer.prepareAsync();
                    mediaPlayer.setOnPreparedListener(mediaPlayer -> startAudio(doPlay));
                } catch (Exception e) {
                    e.printStackTrace();
                    badLink();
                }
            } else {
                badLink();
            }
        } else {
            noLink();
        }
    }

    private void startAudio(boolean doPlay) {
        Log.d(TAG,"startAudio("+doPlay+")");
        if (doPlay) {
            try {
                mediaPlayer.start();
                if (getContext()!=null) {
                    myView.openLink.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.stop));
                }
            } catch (Exception e) {
                e.printStackTrace();
                badLink();
            }
            myView.openLink.setOnClickListener(view -> {
                try {
                    mediaPlayer.stop();
                    if (getContext() != null) {
                        myView.openLink.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.play));
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        } else {
            // Getting this far means the audio works!
            // This was to save as as the pad link file
            doSetLinkAsPad();
        }

    }

    private void setShareRecipientEnabled(boolean enable) {
        if (getContext() == null) return;
        android.content.ComponentName alias = new android.content.ComponentName(
                getContext().getPackageName(),
                getContext().getPackageName() + ".YouTubeShareAlias"
        );
        int newState = enable
                ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED;

        getContext().getPackageManager().setComponentEnabledSetting(
                alias,
                newState,
                android.content.pm.PackageManager.DONT_KILL_APP
        );
    }

    private void noLink () {
        // Empty - so put the cursor there to alert the user
        mainActivityInterface.getShowToast().doIt(nothing_selected_string);
        myView.linkLocation.requestFocus();
    }

    private void badLink() {
        // Link threw an error (likely invalid)
        mainActivityInterface.getShowToast().doIt(link_error_string);
        myView.linkLocation.requestFocus();
    }

    private void setLinkAsPad() {
        if (!getLinkText().isEmpty()) {
            // Check it works (without playing) and then deal with it there
            previewAudio(false);
        } else {
            noLink();
        }
    }

    private void doSetLinkAsPad() {
        // Passed all the tests, so set it to the song
        // We want to save as the audio link (which is handled in updateSong)
        // But first we also save the info to the pad link
        mainActivityInterface.getSong().setPadfile("link");

        // Now update the song as normal with the link location and save it
        updateSong();
    }

    @Override
    public void onDetach() {
        super.onDetach();
        if (mediaPlayer!=null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}
