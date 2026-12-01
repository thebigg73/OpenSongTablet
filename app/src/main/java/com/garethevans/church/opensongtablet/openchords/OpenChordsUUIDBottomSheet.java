package com.garethevans.church.opensongtablet.openchords;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.BottomSheetCommon;
import com.garethevans.church.opensongtablet.customviews.OpenChordsFolderUUIDLayout;
import com.garethevans.church.opensongtablet.databinding.BottomSheetOpenchordsAdvancedBinding;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;

public class OpenChordsUUIDBottomSheet extends BottomSheetCommon {

    @SuppressWarnings({"unused", "FieldCanBeLocal"})
    private final String TAG = "OpenChordsUUIDsBS";
    private final MainActivityInterface mainActivityInterface;
    private final String uuid_not_valid_string, user_string;
    private BottomSheetOpenchordsAdvancedBinding myView;

    public OpenChordsUUIDBottomSheet(Context c) {
        this.mainActivityInterface = (MainActivityInterface) c;
        uuid_not_valid_string = c.getString(R.string.uuid_not_valid);
        user_string = c.getString(R.string.user);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        myView = BottomSheetOpenchordsAdvancedBinding.inflate(inflater, container, false);

        myView.dialogHeading.setClose(this);

        setupViews();
        return myView.getRoot();
    }

    private void setupViews() {
        if (getContext() != null && myView != null) {
            myView.userUUID.setText(mainActivityInterface.getOpenChordsAPI().getOpenChordsUserUuid());
            myView.userUUID.setHint(user_string);

            OpenChordsFolderUUIDLayout.OnFolderActionListener listener = isLocked -> {
                // We only act when the user has finished editing (locked the field again)
                if (!isLocked) {
                    return;
                }

                if (myView.userUUID.checkUUIDValid()) {
                    String uuid = myView.userUUID.getText();
                    uuid = uuid == null ? "" : uuid.trim();
                    String currentUuid = mainActivityInterface.getOpenChordsAPI().getOpenChordsUserUuid();

                    if (!uuid.equalsIgnoreCase(currentUuid)) {
                        mainActivityInterface.getOpenChordsAPI().setOpenChordsUserUuid(uuid);
                        // We are now a different user as far as the server is concerned,
                        // so check again (ownership and permissions may have changed)
                        mainActivityInterface.getOpenChordsAPI().delayedQueryServer(500);
                    }
                } else {
                    // Not a valid uuid, so tell the user and put back the current USER uuid
                    // (this used to put back the folder uuid by mistake)
                    mainActivityInterface.getShowToast().doItBottomSheet(uuid_not_valid_string, myView.getRoot());
                    myView.userUUID.setFolderUUID(mainActivityInterface.getOpenChordsAPI().getOpenChordsUserUuid());
                }
            };
            myView.userUUID.setOnFolderActionListener(listener);
            myView.userUUID.initialise(getContext(), mainActivityInterface.getOpenChordsAPI().getOpenChordsUserUuid(), user_string);

            // Now set up the recycler view for the folder uuids
            OpenChordsFolderUUIDAdapter adapter = new OpenChordsFolderUUIDAdapter(getContext(), myView.getRoot());
            myView.folderUUIDs.setLayoutManager(new LinearLayoutManager(getContext()));
            myView.folderUUIDs.setAdapter(adapter);
        }
    }
}