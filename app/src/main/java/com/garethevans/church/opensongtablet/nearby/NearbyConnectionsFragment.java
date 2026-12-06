package com.garethevans.church.opensongtablet.nearby;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.fragment.app.Fragment;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.MyMaterialButton;
import com.garethevans.church.opensongtablet.databinding.SettingsNearbyconnectionsBinding;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.garethevans.church.opensongtablet.preferences.TextInputBottomSheet;
import com.google.android.gms.nearby.connection.Strategy;
import com.google.android.material.bottomsheet.BottomSheetBehavior;

import java.util.ArrayList;

// Because the options are now user preferences
// The app will display a message to the user reminding them of their chosen preferences
// This is done through the 'Are you sure prompt' the first time advertise/discover is called

// User preferences are stored in the NearbyConnections class
// They can be spotted below as getNearbyConnections.getNearby...() or ...setNearby(...)
// Other temp values are just the other get...() or set...() methods in the class
public class NearbyConnectionsFragment extends Fragment {

    private SettingsNearbyconnectionsBinding myView;
    private MainActivityInterface mainActivityInterface;
    @SuppressWarnings({"unused","FieldCanBeLocal"})
    private final String TAG = "NearbyConnectionsFrag";
    private ColorStateList onColor, offColor;
    private BottomSheetBehavior<View> bottomSheetBehavior;
    private boolean advancedShown;
    private String connections_connect_string="", website_nearby_string="", mode_presenter_string="",
            connections_device_name_string="", edit_string="", connections_off_string="",
            connections_actashost_info_string="", connections_actasclient_info_string="",
            connections_advanced_string="", connections_connected_devices_info_string="",
            connections_advertise_info_string="", connections_discover_info_string="",
            connections_discover_string="", connections_advertise_string="",
            connections_advertising_string="", connections_searching_string="",
            nearby_message_string="";
    private String webAddress;
    private int editMessageNum = -1;

    @Override
    public void onResume() {
        super.onResume();
        mainActivityInterface.updateToolbar(connections_connect_string);
        mainActivityInterface.updateToolbarHelp(webAddress);
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mainActivityInterface = (MainActivityInterface) context;
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setConnectionsOpen(true);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        myView = SettingsNearbyconnectionsBinding.inflate(inflater, container, false);

        prepareStrings();

        webAddress = website_nearby_string;

        if (getContext()!=null) {
            //onColor = ColorStateList.valueOf(mainActivityInterface.getPalette().secondaryVariant);
            onColor = new ColorStateList(
                    new int[][]{new int[0]},
                    new int[]{mainActivityInterface.getPalette().secondaryVariant}
            );
            //offColor = ColorStateList.valueOf(mainActivityInterface.getPalette().secondary);
            offColor = new ColorStateList(
                    new int[][]{new int[0]},
                    new int[]{mainActivityInterface.getPalette().secondary}
            );
        }

        // Set the helpers
        setHelpers();

        // Update the views
        updateViews();

        // Stop discovery when this page opens
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().stopDiscovery();

        // Set up the bottom sheet
        bottomSheetBar();

        // Set the listeners
        setListeners();

        // Run showcase
        showcase1();

        return myView.getRoot();
    }

    private void prepareStrings() {
        if (getContext()!=null) {
            connections_connect_string = getString(R.string.connections_connect);
            website_nearby_string = getString(R.string.website_nearby);
            mode_presenter_string = getString(R.string.mode_presenter);
            connections_device_name_string = getString(R.string.connections_device_name);
            edit_string = getString(R.string.edit);
            connections_off_string = getString(R.string.connections_off);
            connections_actashost_info_string = getString(R.string.connections_actashost_info);
            connections_actasclient_info_string = getString(R.string.connections_actasclient_info);
            connections_advanced_string = getString(R.string.connections_advanced);
            connections_connected_devices_info_string = getString(R.string.connections_connected_devices_info);
            connections_advertise_info_string = getString(R.string.connections_advertise_info);
            connections_discover_info_string = getString(R.string.connections_discover_info);
            connections_discover_string = getString(R.string.connections_discover);
            connections_advertise_string = getString(R.string.connections_advertise);
            connections_advertising_string = getString(R.string.connections_advertising);
            connections_searching_string = getString(R.string.connections_searching);
            nearby_message_string = getString(R.string.nearby_message);

            Drawable drawable = AppCompatResources.getDrawable(getContext(),R.drawable.bottomsheetbutton);
            if (drawable!=null) {
                DrawableCompat.setTint(drawable,mainActivityInterface.getPalette().primaryVariant);
            }
            myView.bottomSheet.bottomSheetTab.setBackground(drawable);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                //myView.bottomSheet.bottomSheet.setBackgroundTintList(ColorStateList.valueOf(mainActivityInterface.getPalette().secondary));
                myView.bottomSheet.bottomSheet.setBackgroundTintList(new ColorStateList(
                        new int[][]{new int[0]},
                        new int[]{mainActivityInterface.getPalette().secondary}
                ));
            }

            Drawable drawableBs = AppCompatResources.getDrawable(getContext(), R.drawable.rounded_dialog);
            if (drawableBs!=null) {
                DrawableCompat.setTint(drawableBs,mainActivityInterface.getPalette().primaryVariant);
            }
            myView.bottomSheet.scrollView.setBackground(drawableBs);
        }
    }
    private void setHelpers() {
        mainActivityInterface.registerFragment(this, "NearbyConnectionsFragment");
    }

    public void updateViews() {
        // Set the device name
        myView.deviceButton.setHint(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getUserNickname());

        // Set the chosen strategy
        updateStrategyButtons();

        // Change the advertise/discover button colors
        myView.advertiseButton.setBackgroundTintList(offColor);
        myView.discoverButton.setBackgroundTintList(offColor);

        // Set the default values for off/host/client
        updateOffHostClient(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getIsHost(),
                mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getUsingNearby());

        // IV - Display relevant options to process nearby Song Section changes and autoscroll
        if (mainActivityInterface.getMode().equals(mode_presenter_string)) {
            // This will work in Stage and Perfomance Mode
            // As will sections (if using pdf pages)
            myView.bottomSheet.receiveAutoscroll.setEnabled(false);
        }

        // Set the host/client switches based on user preferences
        myView.nearbyStartOnBoot.setChecked(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getNearbyStartOnBoot());
        myView.bottomSheet.nearbyHostMenuOnly.setChecked(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getNearbyHostMenuOnly());
        myView.bottomSheet.hostPassthrough.setChecked(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getNearbyHostPassthrough());
        myView.bottomSheet.nearbyFileSharing.setChecked(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getNearbyFileSharing());
        myView.bottomSheet.receiveHostFiles.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyReceiveHostFiles());
        myView.bottomSheet.keepHostFiles.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyKeepHostFiles());
        myView.bottomSheet.receiveAutoscroll.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyReceiveHostAutoscroll());
        myView.bottomSheet.receiveMetronome.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyReceiveHostMetronome());
        myView.bottomSheet.receiveHostSections.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyReceiveHostSongSections());
        myView.bottomSheet.receiveScroll.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyReceiveHostScroll());
        myView.bottomSheet.matchToPDFSong.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyMatchToPDFSong());

        myView.bottomSheet.nearbyMessage1.setText(nearby_message_string+" 1");
        myView.bottomSheet.nearbyMessage2.setText(nearby_message_string+" 2");
        myView.bottomSheet.nearbyMessage3.setText(nearby_message_string+" 3");
        myView.bottomSheet.nearbyMessage4.setText(nearby_message_string+" 4");
        myView.bottomSheet.nearbyMessage5.setText(nearby_message_string+" 5");
        myView.bottomSheet.nearbyMessage6.setText(nearby_message_string+" 6");
        myView.bottomSheet.nearbyMessage7.setText(nearby_message_string+" 7");
        myView.bottomSheet.nearbyMessage8.setText(nearby_message_string+" 8");

        myView.bottomSheet.nearbyMessage1.setHint(mainActivityInterface.getNearbyActions().getNearbyMessages().getNearbyMessage(1));
        myView.bottomSheet.nearbyMessage2.setHint(mainActivityInterface.getNearbyActions().getNearbyMessages().getNearbyMessage(2));
        myView.bottomSheet.nearbyMessage3.setHint(mainActivityInterface.getNearbyActions().getNearbyMessages().getNearbyMessage(3));
        myView.bottomSheet.nearbyMessage4.setHint(mainActivityInterface.getNearbyActions().getNearbyMessages().getNearbyMessage(4));
        myView.bottomSheet.nearbyMessage5.setHint(mainActivityInterface.getNearbyActions().getNearbyMessages().getNearbyMessage(5));
        myView.bottomSheet.nearbyMessage6.setHint(mainActivityInterface.getNearbyActions().getNearbyMessages().getNearbyMessage(6));
        myView.bottomSheet.nearbyMessage7.setHint(mainActivityInterface.getNearbyActions().getNearbyMessages().getNearbyMessage(7));
        myView.bottomSheet.nearbyMessage8.setHint(mainActivityInterface.getNearbyActions().getNearbyMessages().getNearbyMessage(8));

        myView.bottomSheet.nearbyMessageSticky.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyMessageSticky());
        // Show any connection log
        updateConnectionsLog();
    }

    private boolean pendingAdvertiseAfterPermission = false;
    private boolean pendingDiscoverAfterPermission = false;

    private final androidx.activity.result.ActivityResultLauncher<String[]> nearbyPermissionLauncher =
            registerForActivityResult(
                    new androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        if (mainActivityInterface.getAppPermissions().hasNearbyPermissions()) {
                            if (pendingAdvertiseAfterPermission) {
                                pendingAdvertiseAfterPermission = false;
                                doAdvertiseAction();
                            } else if (pendingDiscoverAfterPermission) {
                                pendingDiscoverAfterPermission = false;
                                doDiscoverAction();
                            }
                        } else {
                            pendingAdvertiseAfterPermission = false;
                            pendingDiscoverAfterPermission = false;
                            mainActivityInterface.getShowToast().doIt(getString(R.string.permissions_refused));
                        }
                    });

    private void updateStrategyButtons() {
        myView.bottomSheet.clusterMode.setBackgroundTintList(offColor);
        myView.bottomSheet.starMode.setBackgroundTintList(offColor);
        myView.bottomSheet.singleMode.setBackgroundTintList(offColor);
        switch(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getNearbyStrategyType()) {
            case "star":
                myView.bottomSheet.starMode.setBackgroundTintList(onColor);
                break;
            case "single":
                myView.bottomSheet.singleMode.setBackgroundTintList(onColor);
                break;
            case "cluster":
            default:
                myView.bottomSheet.clusterMode.setBackgroundTintList(onColor);
                break;
        }
    }

    private void showcase1() {
        if (getActivity()!=null) {
            ArrayList<View> targets = new ArrayList<>();
            targets.add(myView.deviceButton);
            targets.add(myView.off);
            targets.add(myView.host);
            targets.add(myView.client);
            targets.add(myView.bottomSheet.bottomSheetTab);
            ArrayList<String> infos = new ArrayList<>();
            infos.add(connections_device_name_string + "\n" + edit_string);
            infos.add(connections_off_string);
            infos.add(connections_actashost_info_string);
            infos.add(connections_actasclient_info_string);
            infos.add(connections_advanced_string);
            ArrayList<Boolean> rects = new ArrayList<>();
            rects.add(true);
            rects.add(true);
            rects.add(true);
            rects.add(true);
            rects.add(true);
            mainActivityInterface.getShowCase().sequenceShowCase(getActivity(),
                    targets, null, infos, rects, "connectionsShowCase");
        }
    }
    private void showcase2() {
        if (getActivity()!=null) {
            ArrayList<View> targets = new ArrayList<>();
            targets.add(myView.connectedTo);
            targets.add(myView.advertiseButton);
            targets.add(myView.discoverButton);
            ArrayList<String> infos = new ArrayList<>();
            infos.add(connections_connected_devices_info_string);
            infos.add(connections_advertise_info_string);
            infos.add(connections_discover_info_string);
            ArrayList<Boolean> rects = new ArrayList<>();
            rects.add(true);
            rects.add(true);
            rects.add(true);
            mainActivityInterface.getShowCase().sequenceShowCase(getActivity(),
                    targets, null, infos, rects, "connectionsShowCase2");
        }
    }

    private void bottomSheetBar() {
        bottomSheetBehavior = BottomSheetBehavior.from(myView.bottomSheet.bottomSheet);
        bottomSheetBehavior.setHideable(false);
        myView.bottomSheet.bottomSheetTab.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                myView.bottomSheet.bottomSheetTab.post(() -> bottomSheetBehavior.setPeekHeight(myView.bottomSheet.bottomSheetTab.getMeasuredHeight()));
                myView.bottomSheet.bottomSheetTab.getViewTreeObserver().removeOnGlobalLayoutListener(this);
            }
        });
        //bottomSheetBehavior.setGestureInsetBottomIgnored(true);

        myView.bottomSheet.bottomSheetTab.setOnClickListener(v -> {
            advancedShown = !advancedShown;
            if (advancedShown) {
                try {
                    bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            } else {
                try {
                    bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        });

        bottomSheetBehavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View bottomSheet, int newState) {
                switch (newState) {
                    case BottomSheetBehavior.STATE_COLLAPSED:
                    case BottomSheetBehavior.STATE_HIDDEN:
                    case BottomSheetBehavior.STATE_HALF_EXPANDED:
                        myView.dimBackground.setVisibility(View.GONE);
                        advancedShown = false;
                        break;
                    case BottomSheetBehavior.STATE_EXPANDED:
                    case BottomSheetBehavior.STATE_DRAGGING:
                    case BottomSheetBehavior.STATE_SETTLING:
                        break;
                }
            }

            @Override
            public void onSlide(@NonNull View bottomSheet, float slideOffset) {
                myView.dimBackground.setVisibility(View.VISIBLE);
            }
        });
        bottomSheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
        bottomSheetBehavior.setSkipCollapsed(true);
    }

    private void updateOffHostClient(boolean isHost, boolean isClient) {
        // Turn all off
        myView.off.setBackgroundTintList(offColor);
        myView.host.setBackgroundTintList(offColor);
        myView.client.setBackgroundTintList(offColor);
        myView.bottomSheet.hostOptions.setVisibility(View.GONE);
        myView.bottomSheet.clientOptions.setVisibility(View.GONE);
        myView.connectedToLayout.setVisibility(View.GONE);
        myView.connectInitiateButtons.setVisibility(View.GONE);
        myView.temporaryAdvertise.setChecked(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getNearbyTemporaryAdvertise());
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().clearTimer();
        myView.advertiseButton.setBackgroundTintList(offColor);
        myView.discoverButton.setBackgroundTintList(offColor);

        if (isHost) {
            myView.host.setBackgroundTintList(onColor);
            myView.off.setBackgroundTintList(offColor);
            myView.client.setBackgroundTintList(offColor);
            myView.bottomSheet.hostOptions.setVisibility(View.VISIBLE);
            myView.connectedTo.setHint(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getConnectedDevicesAsString());
            myView.connectedToLayout.setVisibility(View.VISIBLE);
            myView.connectInitiateButtons.setVisibility(View.VISIBLE);
            myView.temporaryAdvertise.setVisibility(View.VISIBLE);
            if (mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getIsAdvertising()) {
                myView.advertiseButton.setBackgroundTintList(onColor);
            }
            showcase2();

        } else if (isClient) {
            myView.client.setBackgroundTintList(onColor);
            myView.off.setBackgroundTintList(offColor);
            myView.host.setBackgroundTintList(offColor);
            myView.bottomSheet.clientOptions.setVisibility(View.VISIBLE);
            myView.connectedTo.setHint(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getConnectedDevicesAsString());
            myView.connectedToLayout.setVisibility(View.VISIBLE);
            myView.connectInitiateButtons.setVisibility(View.VISIBLE);
            myView.temporaryAdvertise.setVisibility(View.GONE);
            showcase2();

        } else {
            myView.off.setBackgroundTintList(onColor);
            myView.host.setBackgroundTintList(offColor);
            myView.client.setBackgroundTintList(offColor);
            myView.temporaryAdvertise.setVisibility(View.GONE);
        }

    }

    @Override
    public void onDetach() {
        super.onDetach();
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setConnectionsOpen(false);
    }

    public void updateConnectionsLog() {
        if (mainActivityInterface.getNearbyActions().getNearbyLogs().getConnectionLog() == null) {
            mainActivityInterface.getNearbyActions().getNearbyLogs().setConnectionLog("");
        }
        myView.bottomSheet.connectionsLog.setHint(mainActivityInterface.getNearbyActions().getNearbyLogs().getConnectionLog());
        myView.connectedTo.setHint(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getConnectedDevicesAsString());
    }

    public void setListeners() {
        // The deviceId
        myView.deviceButton.setOnClickListener(v -> textInputDialog());

        // The nearby strategy mode
        myView.bottomSheet.clusterMode.setOnClickListener(v -> {
            mainActivityInterface.getPreferences().setMyPreferenceString("nearbyStrategy", "cluster");
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setNearbyStrategy(Strategy.P2P_CLUSTER);
            updateStrategyButtons();
            myView.off.performClick();
        });
        myView.bottomSheet.starMode.setOnClickListener(v -> {
            mainActivityInterface.getPreferences().setMyPreferenceString("nearbyStrategy", "star");
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setNearbyStrategy(Strategy.P2P_STAR);
            updateStrategyButtons();
            myView.off.performClick();
        });
        myView.bottomSheet.singleMode.setOnClickListener(v -> {
            mainActivityInterface.getPreferences().setMyPreferenceString("nearbyStrategy", "single");
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setNearbyStrategy(Strategy.P2P_POINT_TO_POINT);
            updateStrategyButtons();
            myView.off.performClick();
        });

        myView.temporaryAdvertise.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setNearbyTemporaryAdvertise(isChecked));
        myView.nearbyStartOnBoot.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setNearbyStartOnBoot(isChecked));

        // The client/host options
        myView.bottomSheet.keepHostFiles.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().setNearbyKeepHostFiles(isChecked));
        myView.bottomSheet.hostPassthrough.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setNearbyHostPassthrough(isChecked));
        myView.bottomSheet.receiveHostFiles.setOnCheckedChangeListener((buttonView, isChecked) -> {
            mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().setNearbyReceiveHostFiles(isChecked);
            // IV - When off turn keep off - user must make an active choice to 'keep' as it may overwrite local songs
            if (!isChecked) {
                myView.bottomSheet.keepHostFiles.setChecked(false);
                mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().setNearbyKeepHostFiles(false);
            }
        });
        myView.bottomSheet.nearbyHostMenuOnly.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setNearbyHostMenuOnly(isChecked));
        myView.bottomSheet.receiveAutoscroll.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().setNearbyReceiveHostAutoscroll(isChecked));
        myView.bottomSheet.receiveMetronome.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().setNearbyReceiveHostMetronome(isChecked));
        myView.bottomSheet.receiveHostSections.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().setNearbyReceiveHostSongSections(isChecked));
        myView.bottomSheet.receiveScroll.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().setNearbyReceiveHostScroll(isChecked));
        myView.bottomSheet.matchToPDFSong.setOnCheckedChangeListener((buttonView, isChecked) -> mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().setNearbyMatchToPDFSong(isChecked));

        // Changing the nearby connection
        myView.off.setOnClickListener(v -> {
            updateOffHostClient(false, false);
            // This also resets our preferred connection to client (not host)
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setIsHost(false);
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setUsingNearby(false);
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().stopDiscovery();
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().stopAdvertising();
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().turnOffNearby();
            myView.connectedToLayout.setVisibility(View.GONE);
            resetClientOptions();
            enableConnectionButtons();
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().clearEndpoints();
            myView.connectInitiateButtons.setVisibility(View.GONE);
        });
        myView.host.setOnClickListener(v -> {
            updateOffHostClient(true, false);
            // This also sets our preferred connection method to host
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setIsHost(true);
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setUsingNearby(true);
            myView.connectInitiateButtons.setVisibility(View.VISIBLE);
            myView.connectedTo.setHint(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getConnectedDevicesAsString());
            myView.connectedToLayout.setVisibility(View.VISIBLE);
            resetClientOptions();
        });
        myView.client.setOnClickListener(v -> {
            updateOffHostClient(false, true);
            // This also sets our preferred connection method to client
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setIsHost(false);
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setUsingNearby(true);
            myView.connectInitiateButtons.setVisibility(View.VISIBLE);
            myView.connectedTo.setHint(mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getConnectedDevicesAsString());
            myView.connectedToLayout.setVisibility(View.VISIBLE);
        });

        // Nearby sync
        myView.bottomSheet.nearbyFileSharing.setOnCheckedChangeListener((compoundButton, b) -> mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setNearbyFileSharing(b));

        // The advertise/discover buttons
        myView.advertiseButton.setOnClickListener(view -> doAdvertiseAction());
        myView.discoverButton.setOnClickListener(view -> doDiscoverAction());

        // Close the bottom sheet
        myView.dimBackground.setOnClickListener(v -> myView.bottomSheet.bottomSheetTab.performClick());

        // Clear the log
        myView.bottomSheet.connectionsLog.setOnClickListener(v -> {
            mainActivityInterface.getNearbyActions().getNearbyLogs().setConnectionLog("");
            updateConnectionsLog();
        });

        // The nearby messages
        myView.bottomSheet.nearbyMessageSticky.setOnCheckedChangeListener((compoundButton, b) ->
                mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().setNearbyMessageSticky(b));
        myView.bottomSheet.nearbyMessage1.setOnClickListener(view -> editMessage(1));
        myView.bottomSheet.nearbyMessage2.setOnClickListener(view -> editMessage(2));
        myView.bottomSheet.nearbyMessage3.setOnClickListener(view -> editMessage(3));
        myView.bottomSheet.nearbyMessage4.setOnClickListener(view -> editMessage(4));
        myView.bottomSheet.nearbyMessage5.setOnClickListener(view -> editMessage(5));
        myView.bottomSheet.nearbyMessage6.setOnClickListener(view -> editMessage(6));
        myView.bottomSheet.nearbyMessage7.setOnClickListener(view -> editMessage(7));
        myView.bottomSheet.nearbyMessage8.setOnClickListener(view -> editMessage(8));
    }

    private void editMessage(int editMessageNum) {
        this.editMessageNum = editMessageNum;
        TextInputBottomSheet textInputBottomSheet = new TextInputBottomSheet(this,
                "NearbyMessages",nearby_message_string + " " + editMessageNum,
                nearby_message_string+" " + editMessageNum,null,null,null,true);
        textInputBottomSheet.show(mainActivityInterface.getMyFragmentManager(),"TextInputBottomSheet");
    }
    public void updateMessage(String message) {
        // Received from the TextInputBottomSheet via the MainActivity
        if (message!=null && editMessageNum!=-1) {
            // Update the preference
            mainActivityInterface.getNearbyActions().getNearbyMessages().setNearbyMessage(editMessageNum,message);

            switch (editMessageNum) {
                case 1:
                    myView.bottomSheet.nearbyMessage1.setHint(message);
                    break;
                case 2:
                    myView.bottomSheet.nearbyMessage2.setHint(message);
                    break;
                case 3:
                    myView.bottomSheet.nearbyMessage3.setHint(message);
                    break;
                case 4:
                    myView.bottomSheet.nearbyMessage4.setHint(message);
                    break;
                case 5:
                    myView.bottomSheet.nearbyMessage5.setHint(message);
                    break;
                case 6:
                    myView.bottomSheet.nearbyMessage6.setHint(message);
                    break;
                case 7:
                    myView.bottomSheet.nearbyMessage7.setHint(message);
                    break;
                case 8:
                    myView.bottomSheet.nearbyMessage8.setHint(message);
                    break;
            }

            // Reset the edit message number
            editMessageNum = -1;
        }
    }

    private void doAdvertiseAction() {
        if (!mainActivityInterface.getAppPermissions().hasNearbyPermissions()) {
            pendingAdvertiseAfterPermission = true;
            pendingDiscoverAfterPermission = false;
            nearbyPermissionLauncher.launch(mainActivityInterface.getAppPermissions().getNearbyPermissions());
            return;
        }

        // Stop advertising/discovering if we were already doing that
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().stopAdvertising();
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().stopDiscovery();

        // If we are temporarily advertising, initialise the countdown
        if (mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getNearbyTemporaryAdvertise()) {
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().initialiseCountdown();
        }

        // Disable the other button
        myView.discoverButton.setEnabled(false);
        myView.advertiseButton.setBackgroundTintList(onColor);

        // After a short delay, advertise
        mainActivityInterface.getMainHandler().postDelayed(() -> {
            try {
                mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().startAdvertising();
                myView.advertiseButton.setOnClickListener(view -> enableConnectionButtons());
                if (mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getNearbyTemporaryAdvertise()) {
                    mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setTimer(true, myView.advertiseButton);
                }
            } catch (Exception e) {
                e.printStackTrace();
                mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().clearTimer();
            }
        },200);
    }
    private void doDiscoverAction() {
        if (!mainActivityInterface.getAppPermissions().hasNearbyPermissions()) {
            pendingDiscoverAfterPermission = true;
            pendingAdvertiseAfterPermission = false;
            nearbyPermissionLauncher.launch(mainActivityInterface.getAppPermissions().getNearbyPermissions());
            return;
        }

        // Stop advertising/discovering if we were already doing that
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().stopAdvertising();
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().stopDiscovery();

        // Initialise the countdown
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().initialiseCountdown();

        // Disable the other button
        myView.advertiseButton.setEnabled(false);
        myView.discoverButton.setBackgroundTintList(onColor);

        // After a short delay, discover
        mainActivityInterface.getMainHandler().postDelayed(() -> {
            try {
                mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().startDiscovery();
                myView.discoverButton.setOnClickListener(view -> enableConnectionButtons());
                mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setTimer(false, myView.discoverButton);
            } catch (Exception e) {
                e.printStackTrace();
                mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().clearTimer();
            }
        }, 200);
    }
    private void resetClientOptions() {
        // IV - Reset the client options when leaving client mode
        // GE - These are now a preference
        // Clear the keepHostFiles option as it can be destructive
        mainActivityInterface.getPreferences().setMyPreferenceBoolean("keepHostFiles",false);
        myView.bottomSheet.keepHostFiles.setChecked(false);
        myView.bottomSheet.receiveHostFiles.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyReceiveHostFiles());
        myView.bottomSheet.receiveHostSections.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyReceiveHostSongSections());
        myView.bottomSheet.receiveAutoscroll.setChecked(mainActivityInterface.getNearbyActions().getNearbyReceivePayloads().getNearbyReceiveHostAutoscroll());
    }
    private void textInputDialog() {
        if (getActivity()!=null) {
            TextInputBottomSheet dialogFragment = new TextInputBottomSheet(this,
                    "NearbyConnectionsFragment", connections_device_name_string, connections_device_name_string, null,
                    "deviceId", mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getDeviceId(), true);
            dialogFragment.show(getActivity().getSupportFragmentManager(), "textInputFragment");
        }
    }

    // Called from MainActivity after TextInputDialogFragment save
    public void updateValue(String which, String value) {
        if (which.equals("deviceId")) {
            myView.deviceButton.post(() -> myView.deviceButton.setHint(value));
            mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().setDeviceId(value);
        }
    }

    public void enableConnectionButtons() {
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().clearTimer();
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().initialiseCountdown();
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().stopAdvertising();
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().stopDiscovery();
        myView.discoverButton.post(() -> {
            myView.discoverButton.setEnabled(true);
            myView.discoverButton.setBackgroundTintList(offColor);
            myView.discoverButton.setText(connections_discover_string);
            myView.discoverButton.setOnClickListener(view -> doDiscoverAction());
        });
        myView.advertiseButton.post(() -> {
            myView.advertiseButton.setEnabled(true);
            myView.advertiseButton.setBackgroundTintList(offColor);
            myView.advertiseButton.setText(connections_advertise_string);
            myView.advertiseButton.setOnClickListener(view -> doAdvertiseAction());
        });
    }


    public void updateCountdownText(boolean advertise, MyMaterialButton materialButton) {
        String text;
        if (advertise) {
            text = connections_advertising_string + "\n" + mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getCountdown();
        } else {
            text = connections_searching_string + "\n" + mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().getCountdown();
        }
        materialButton.post(() -> materialButton.setText(text));
        mainActivityInterface.getNearbyActions().getNearbyConnectionManagement().doCountdown();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mainActivityInterface.registerFragment(null, "NearbyConnectionsFragment");
    }
}
