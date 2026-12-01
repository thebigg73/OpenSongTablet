package com.garethevans.church.opensongtablet.openchords;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.BottomSheetCommon;
import com.garethevans.church.opensongtablet.customviews.MyMaterialTextView;
import com.garethevans.church.opensongtablet.databinding.BottomSheetOpenchordsFolderChangeBinding;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;

import java.util.Locale;
import java.util.UUID;

public class OpenChordsFolderNameChangeBottomSheet extends BottomSheetCommon {

    @SuppressWarnings({"unused","FieldCanBeLocal"})
    private final String TAG = "OpenChordsolderNameChangeBS";
    private MainActivityInterface mainActivityInterface;
    private BottomSheetOpenchordsFolderChangeBinding myView;
    private final OpenChordsFragment openChordsFragment;
    private final String localName;
    private String currentLocal="", currentRemote="";
    // Set once the user picks an option.  If they close the sheet without choosing, we unlock the screen
    private boolean choiceMade = false;

    OpenChordsFolderNameChangeBottomSheet(OpenChordsFragment openChordsFragment, String localName) {
        this.openChordsFragment = openChordsFragment;
        this.localName = localName;
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mainActivityInterface = (MainActivityInterface) context;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        myView = BottomSheetOpenchordsFolderChangeBinding.inflate(inflater, null, false);

        // Initialise the 'close' floatingactionbutton
        myView.dialogHeading.setClose(this);

        prepareStrings();
        setupViews();
        setupListeners();

        return myView.getRoot();
    }

    private void prepareStrings() {
        if (getContext()!=null) {
            currentLocal = getString(R.string.sync_local_folder_name) + ": " + localName;
            currentRemote = getString(R.string.sync_remote_folder_name) + ": " + mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderName();
        }
    }

    private void setupViews() {
        String remoteName = mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderName();
        if (remoteName == null) {
            remoteName = "";
        }
        // If we have a local folder that matches the remote folder, we can switch
        // This also applies if the remote folder name is MAIN
        if (remoteName.equals(mainActivityInterface.getMainfoldername()) ||
                remoteName.equals("MAIN") ||
                mainActivityInterface.getOpenChordsAPI().getValidFolders().contains(remoteName)) {
            myView.switchLocalFolderLayout.setVisibility(View.VISIBLE);
            myView.newLocalFolderLayout.setVisibility(View.GONE);
        } else {
            myView.switchLocalFolderLayout.setVisibility(View.GONE);
            myView.newLocalFolderLayout.setVisibility(View.VISIBLE);
        }

        // Set the names of the local and remote folders
        myView.localName.setText(currentLocal);
        myView.remoteName.setText(currentRemote);

        // Let the user see the changes
        updateView(myView.updateRemoteFolder,mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderName(),localName);
        updateView(myView.newLocalFolder,null,mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderName());
        updateView(myView.newRemoteFolder,localName,null);
        updateView(myView.switchLocalFolder,localName,mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderName());
    }

    private void updateView(MyMaterialTextView view, String from, String to) {
        String newHint;
        String baseHint = view.getHint() == null ? "" : view.getHint().toString();
        if (to == null) {
            newHint = baseHint + " (" + from + ")";
        } else if (from == null) {
            newHint = baseHint + " (" + to + ")";
        } else {
            newHint = baseHint + " (" + from + " -> " + to + ")";
        }
        view.setHint(newHint);
    }

    private void setupListeners() {
        myView.updateRemoteFolder.setOnClickListener(view -> {
            // Change the name of the remote folder
            mainActivityInterface.getOpenChordsAPI().setOpenChordsFolderName(localName);
            mainActivityInterface.getOpenChordsAPI().setLocalFolderName(localName);
            // Let the fragment know to keep these values
            openChordsFragment.setKeepLocalFolderName(localName);
            // Update the title with no further query
            updateTitleAndQuery(localName);
        });
        myView.newRemoteFolder.setOnClickListener(view -> {
            // We want to create a new remote folder.
            // This means we need to create a new UUID for this local folder
            // Change the OpenChords foldername/uuid to the local values
            // We then run the query again
            String newUuid = newUuid();
            mainActivityInterface.getOpenChordsAPI().changeOpenSongFolderUUID(
                    mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderUuid(),
                    newUuid);
            mainActivityInterface.getOpenChordsAPI().setOpenChordsFolderUuid(newUuid);
            mainActivityInterface.getOpenChordsAPI().setOpenChordsFolderName(localName);
            // Now update the title and run the query again
            updateTitleAndQuery(localName);
        });
        myView.newLocalFolder.setOnClickListener(view -> {
            // We need to create a new UUID for this local folder and then run the query again
            // Stick to using the OpenChords foldername/uuid
            String newUuid = newUuid();
            mainActivityInterface.getOpenChordsAPI().changeOpenSongFolderUUID(
                    mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderUuid(),
                    newUuid);
            updateTitleAndQuery(mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderName());
        });
        myView.switchLocalFolder.setOnClickListener(view -> {
            // We need to change the existing local folder uuid to a new random UUID
            String newUuid = newUuid();
            mainActivityInterface.getOpenChordsAPI().changeOpenSongFolderUUID(
                    mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderUuid(),
                    newUuid);
            // We then need to switch the local folder uuid to match the OpenChords uuid
            String oldUuid = mainActivityInterface.getOpenChordsAPI().getOpenSongFolderUuidFromName(
                    mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderName());
            mainActivityInterface.getOpenChordsAPI().changeOpenSongFolderUUID(
                    oldUuid,
                    mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderUuid());
            // Now update the title and run the query again
            updateTitleAndQuery(mainActivityInterface.getOpenChordsAPI().getOpenChordsFolderName());
        });
    }

    private void updateTitleAndQuery(String newTitle) {
        choiceMade = true;
        // Pretend this has come from the server and update the title (so a query isn't run)
        openChordsFragment.justUpdateTitle(newTitle);
        // Now query the server
        mainActivityInterface.getOpenChordsAPI().delayedQueryServer(0);
        dismissAllowingStateLoss();
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        if (!choiceMade) {
            // The user closed this without choosing, so don't leave the screen locked
            openChordsFragment.changeButtonsEnable(true);
        }
    }

    // New ids use the same (upper case) format as the OpenChords server
    private String newUuid() {
        return UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
    }

}