package com.garethevans.church.opensongtablet.openchords;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.BottomSheetCommon;
import com.garethevans.church.opensongtablet.databinding.BottomSheetOpenchordsForceBinding;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.garethevans.church.opensongtablet.preferences.AreYouSureBottomSheet;

import java.util.ArrayList;

public class OpenChordsForceBottomSheet extends BottomSheetCommon {

    private MainActivityInterface mainActivityInterface;
    private BottomSheetOpenchordsForceBinding myView;
    @SuppressWarnings({"unused", "FieldCanBeLocal"})
    private final String TAG = "OpenChordsBottomSheet";
    private final OpenChordsFragment openChordsFragment;
    private String force_push_warning_string = "", force_pull_warning_string = "",
            files_deleted_local_string = "", files_deleted_remote_string = "",
            song_string = "", set_list_string = "", files_replaced_local_string="",
            files_replaced_remote_string="",
            sync_force_uploaded_string="",
            sync_force_downloaded_string="", sync_sets_other_songs_title="";
    private final ArrayList<String> itemsAffected = new ArrayList<>();

    OpenChordsForceBottomSheet(OpenChordsFragment openChordsFragment) {
        this.openChordsFragment = openChordsFragment;
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mainActivityInterface = (MainActivityInterface) context;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        myView = BottomSheetOpenchordsForceBinding.inflate(inflater, null, false);

        myView.dialogHeading.setClose(this);

        prepareStrings();
        setupViews();
        setupListeners();

        return myView.getRoot();
    }

    private void prepareStrings() {
        if (getContext() != null) {
            force_push_warning_string = getString(R.string.sync_force_changes_warning_push);
            force_pull_warning_string = getString(R.string.sync_force_changes_warning_pull);
            files_deleted_local_string = getString(R.string.sync_items_deleted_local);
            files_deleted_remote_string = getString(R.string.sync_items_deleted_remote);
            song_string = getString(R.string.song);
            set_list_string = getString(R.string.set_list);
            files_replaced_local_string = getString(R.string.sync_newer_items_local_replaced);
            files_replaced_remote_string = getString(R.string.sync_newer_items_remote_replaced);
            sync_force_uploaded_string = getString(R.string.sync_last_force_uploaded);
            sync_force_downloaded_string = getString(R.string.sync_last_force_download);
            sync_sets_other_songs_title = getString(R.string.sync_sets_other_songs_title);
        }
    }

    private void setupViews() {
        String value = sync_force_uploaded_string + ": " + mainActivityInterface.getOpenChordsAPI().getLastModified("lastForcePush");
        myView.lastForcePushInfo.setText(value);
        value = sync_force_downloaded_string + ": " + mainActivityInterface.getOpenChordsAPI().getLastModified("lastForcePull");
        myView.lastForcePullInfo.setText(value);

        boolean isOwner = mainActivityInterface.getOpenChordsAPI().getIsOwner();
        boolean isReadOnly = mainActivityInterface.getOpenChordsAPI().getIsReadOnly();
        boolean folderExists = mainActivityInterface.getOpenChordsAPI().getFolderExists();

        // If we are the owner, we can upload fine.  If not, we can only upload if the folder isn't read only
        // If the folder isn't on the server yet, we can create it.  (This matches the main screen)
        boolean canUpload = isOwner || !isReadOnly || !folderExists;
        myView.forcePush.setVisibility(canUpload ? View.VISIBLE : View.GONE);
    }

    private void setupListeners() {
        myView.forcePush.setOnClickListener(view -> {
            itemsAffected.clear();

            // Add a note of any items that will be deleted in the remote folder
            // These are the ones that aren't in the local folder
            boolean needSpace = false;
            ArrayList<String> songs = mainActivityInterface.getOpenChordsAPI().getSongsNotOnLocalTitles();
            ArrayList<String> sets = mainActivityInterface.getOpenChordsAPI().getSetListsNotOnLocalTitles();
            if (!songs.isEmpty() || !sets.isEmpty()) {
                itemsAffected.add(files_deleted_remote_string + ":");
                updateFilesAffected(songs, sets);
                needSpace = true;
            }

            // Add a note of any newer items that will be replaced in the remote folder by older local items
            songs = mainActivityInterface.getOpenChordsAPI().getSongsOnLocalOlderTitles();
            sets = mainActivityInterface.getOpenChordsAPI().getSetListsOnLocalOlderTitles();
            if (!songs.isEmpty() || !sets.isEmpty()) {
                if (needSpace) {
                    itemsAffected.add("\n\n");
                }
                itemsAffected.add(files_replaced_remote_string + ":");
                updateFilesAffected(songs, sets);
                needSpace = true;
            }

            // Sets that use songs outside the shared folder will show those songs as missing in other apps
            java.util.LinkedHashMap<String, Integer> outsideSongs = mainActivityInterface.getOpenChordsAPI().
                    getSetListsUsingSongsOutsideFolder(false, false, true);
            if (!outsideSongs.isEmpty()) {
                if (needSpace) {
                    itemsAffected.add("\n\n");
                }
                itemsAffected.add(sync_sets_other_songs_title + ":");
                for (java.util.Map.Entry<String, Integer> entry : outsideSongs.entrySet()) {
                    itemsAffected.add(set_list_string + ": " + entry.getKey() + " (" + entry.getValue() + ")");
                }
            }

            // Dismiss this fragment and ask if the user is sure!
            showAreYouSure("openChordsForcePush", force_push_warning_string);
        });

        myView.forcePull.setOnClickListener(view -> {
            itemsAffected.clear();

            // Add a note of any items that will be deleted in the local folder
            // These are the ones that aren't in the remote folder
            boolean needSpace = false;
            ArrayList<String> songs = mainActivityInterface.getOpenChordsAPI().getSongsNotOnServerTitles();
            ArrayList<String> sets = mainActivityInterface.getOpenChordsAPI().getSetListsNotOnServerTitles();
            if (!songs.isEmpty() || !sets.isEmpty()) {
                itemsAffected.add(files_deleted_local_string + ":");
                updateFilesAffected(songs, sets);
                needSpace = true;
            }

            // Add a note of any newer items that will be replaced in the local folder by older server items
            songs = mainActivityInterface.getOpenChordsAPI().getSongsOnServerOlderTitles();
            sets = mainActivityInterface.getOpenChordsAPI().getSetListsOnServerOlderTitles();
            if (!songs.isEmpty() || !sets.isEmpty()) {
                if (needSpace) {
                    itemsAffected.add("\n\n");
                }
                itemsAffected.add(files_replaced_local_string + ":");
                updateFilesAffected(songs, sets);
            }

            // Dismiss this fragment and ask if the user is sure!
            showAreYouSure("openChordsForcePull", force_pull_warning_string);
        });
    }

    private void showAreYouSure(String which, String warning) {
        dismiss();
        AreYouSureBottomSheet areYouSureBottomSheet = new AreYouSureBottomSheet(
                which, warning, itemsAffected,
                "openChordsFragment", openChordsFragment, null);
        areYouSureBottomSheet.show(mainActivityInterface.getMyFragmentManager(), "areYouSure");
    }

    private void updateFilesAffected(ArrayList<String> songs, ArrayList<String> sets) {
        for (String song : songs) {
            itemsAffected.add(song_string + ": " + song);
        }
        for (String set : sets) {
            itemsAffected.add(set_list_string + ": " + set);
        }
    }

}