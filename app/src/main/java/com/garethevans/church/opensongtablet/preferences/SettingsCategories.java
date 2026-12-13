package com.garethevans.church.opensongtablet.preferences;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.appdata.InformationBottomSheet;
import com.garethevans.church.opensongtablet.customviews.MyMaterialSimpleTextView;
import com.garethevans.church.opensongtablet.databinding.SettingsCategoriesBinding;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;

public class SettingsCategories extends Fragment {

    @SuppressWarnings({"unused","FieldCanBeLocal"})
    private final String TAG = "SettingsCategories";
    private SettingsCategoriesBinding myView;
    private MainActivityInterface mainActivityInterface;
    ActivityResultLauncher<String[]> nearbyConnectionsPermission;
    ActivityResultLauncher<String[]> webserverPermission;
    private String settings_string="", mode_presenter_string="", presenter_mode_string="",
            mode_stage_string="", stage_mode_string="", performance_mode_string="", hybrid_mode_string="",
            mode_hybrid_string="",
            play_services_error_string="", midi_description_string="", not_available_string="",
            location_string="", permissions_refused_string="", wait_string="", nearby_string="";

    @Override
    public void onResume() {
        super.onResume();
        mainActivityInterface.updateToolbar(settings_string);
    }

    @Override
    public void onAttach(@NonNull Context context) {
        mainActivityInterface = (MainActivityInterface) context;
        super.onAttach(context);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        myView = SettingsCategoriesBinding.inflate(inflater, container, false);

        return myView.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Set the background color
        myView.getRoot().setBackgroundColor(mainActivityInterface.getPalette().background);

        prepareStrings();

        // Hide the features not available to this device
        hideUnavailable();

        // Set the mode in the button
        setModeText();

        // Set up the permission launcher for Nearby
        setPermissions();

        // Set listeners
        setListeners();
    }

    private void prepareStrings() {
        if (getContext()!=null) {
            settings_string = getString(R.string.settings);
            mode_presenter_string = getString(R.string.mode_presenter);
            presenter_mode_string = getString(R.string.presenter_mode);
            mode_stage_string = getString(R.string.mode_stage);
            stage_mode_string = getString(R.string.stage_mode);
            performance_mode_string = getString(R.string.performance_mode);
            mode_hybrid_string = getString(R.string.mode_hybrid);
            hybrid_mode_string = getString(R.string.hybrid_mode);
            play_services_error_string = getString(R.string.play_services_error);
            midi_description_string = getString(R.string.midi_description);
            not_available_string = getString(R.string.not_available);
            location_string = getString(R.string.location);
            nearby_string = getString(R.string.nearby_devices);
            permissions_refused_string = getString(R.string.permissions_refused);
            wait_string = getString(R.string.index_songs_wait);
        }
    }
    private void hideUnavailable() {
        // If the user doesn't have Google API availability, they can't use the connect feature
        if (getContext()!=null) {
            setPlayEnabled(mainActivityInterface.getAlertChecks().getHasPlayServices());

            // If they don't have midi functionality, remove this
            setMidiEnabled(Build.VERSION.SDK_INT >= Build.VERSION_CODES.M);
        } else {
            setPlayEnabled(false);
            setMidiEnabled(false);
        }
    }

    private void setModeText() {
        String mode;
        String getMode = mainActivityInterface.getMode();

        if (getMode.equals(mode_presenter_string)) {
            mode = presenter_mode_string;
        } else if (getMode.equals(mode_stage_string)) {
            mode = stage_mode_string;
        } else if (getMode.equals(mode_hybrid_string)) {
            mode = hybrid_mode_string;
        } else {
            mode = performance_mode_string;
        }
        myView.modeButton.setHint(mode);
    }

    private void setPlayEnabled(boolean enabled) {
        myView.connectButton.setEnabled(enabled);
        myView.connectLine.setEnabled(enabled);
        if (!enabled) {
            myView.connectButton.setHint(play_services_error_string);
        }
    }

    private void setMidiEnabled(boolean enabled) {
        String message;
        if (enabled) {
            message = midi_description_string;
        } else {
            message = not_available_string;
        }
        myView.midiButton.setEnabled(enabled);
        myView.midiButton.setHint(message);
    }

    private void setPermissions() {
        nearbyConnectionsPermission = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(), isGranted -> {
                    mainActivityInterface.getAppPermissions().resetPermissionsLog();
                    boolean hasPlay = mainActivityInterface.getAppPermissions().hasGooglePlay();
                    boolean hasPerms = mainActivityInterface.getAppPermissions().hasNearbyPermissions();
                    boolean agePass = mainActivityInterface.getAppPermissions().ageVerificationPass();

                    if (hasPlay && hasPerms && agePass) {
                        mainActivityInterface.navigateToFragment(null, R.id.nearbyConnectionsFragment);
                    } else {
                        Log.w("NearbyPermissions", "Blocked opening Nearby: hasPlay=" + hasPlay
                                + ", hasPerms=" + hasPerms + ", agePass=" + agePass
                                + "\n" + mainActivityInterface.getAppPermissions().getPermissionsLog());
                        String permission_needed = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                                ? nearby_string : location_string;
                        InformationBottomSheet informationBottomSheet = new InformationBottomSheet(
                                permission_needed, permissions_refused_string, settings_string, "appPrefs");
                        informationBottomSheet.show(mainActivityInterface.getMyFragmentManager(), "InformationBottomSheet");
                    }
                });
        webserverPermission = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), isGranted -> {
            if (mainActivityInterface.getAppPermissions().hasWebServerPermission()) {
                mainActivityInterface.navigateToFragment(null, R.id.webServerFragment);
            }
        });
    }

    private void setListeners() {
        myView.storageButton.setOnClickListener(v -> mainActivityInterface.navigateToFragment(null, R.id.storage_graph));
        myView.displayButton.setOnClickListener(v -> mainActivityInterface.navigateToFragment(null, R.id.display_graph));
        myView.actionsButton.setOnClickListener(v -> {
            if (mainActivityInterface.getSongListBuildIndex().getIndexComplete()) {
                mainActivityInterface.navigateToFragment(null, R.id.actions_graph);
            } else {
                String progressText = "";
                if (mainActivityInterface.getSongMenuFragment()!=null) {
                    MyMaterialSimpleTextView progressView = mainActivityInterface.getSongMenuFragment().getProgressText();
                    if (progressView!=null && progressView.getText()!=null) {
                        progressText = " " + progressView.getText().toString();
                    }
                }
                mainActivityInterface.getShowToast().doIt(wait_string + progressText);
            }
        });
        myView.setActionsButton.setOnClickListener(v -> mainActivityInterface.navigateToFragment(null, R.id.set_graph));
        myView.gesturesButton.setOnClickListener(v -> mainActivityInterface.navigateToFragment(null, R.id.control_graph));
        myView.connectButton.setOnClickListener(v -> {
            mainActivityInterface.setWhattodo("nearby");
            mainActivityInterface.getAppPermissions().resetPermissionsLog();
            boolean hasPlay = mainActivityInterface.getAppPermissions().hasGooglePlay();
            boolean hasPerms = mainActivityInterface.getAppPermissions().hasNearbyPermissions();
            boolean agePass = mainActivityInterface.getAppPermissions().ageVerificationPass();
            mainActivityInterface.getStorageAccess().updateFileActivityLog(
                    mainActivityInterface.getAppPermissions().getPermissionsLog());

            if (hasPlay && hasPerms && agePass) {
                mainActivityInterface.navigateToFragment(null, R.id.nearbyConnectionsFragment);
                return;
            }

            String[] needed = mainActivityInterface.getAppPermissions().getNearbyPermissions();
            java.util.List<String> ungranted = new java.util.ArrayList<>();
            for (String perm : needed) {
                if (androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), perm)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    ungranted.add(perm);
                }
            }

            if (!ungranted.isEmpty()) {
                nearbyConnectionsPermission.launch(ungranted.toArray(new String[0]));
            } else {
                String permission_needed = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                        ? nearby_string : location_string;
                InformationBottomSheet informationBottomSheet = new InformationBottomSheet(
                        permission_needed, permissions_refused_string, settings_string, "appPrefs");
                informationBottomSheet.show(mainActivityInterface.getMyFragmentManager(), "InformationBottomSheet");
            }
        });
        myView.webServerButton.setOnClickListener(v -> {
            // Check for permissions once we get to the page
            mainActivityInterface.navigateToFragment(null, R.id.webServerFragment);
        });
        myView.modeButton.setOnClickListener(v -> mainActivityInterface.navigateToFragment(null, R.id.modeFragment));
        myView.midiButton.setOnClickListener(v -> {
            // This button is only available if we are running Marshmallow or later
            mainActivityInterface.navigateToFragment(null, R.id.midi_graph);
        });
        myView.profilesButton.setOnClickListener(v -> mainActivityInterface.navigateToFragment(null, R.id.profileFragment));
        myView.ccliButton.setOnClickListener(v -> mainActivityInterface.navigateToFragment(null, R.id.settingsCCLI));
        myView.utilitiesButton.setOnClickListener(v -> mainActivityInterface.navigateToFragment(null, R.id.utilities_graph));
        myView.aboutButton.setOnClickListener(v -> mainActivityInterface.navigateToFragment(null, R.id.about_graph));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        myView = null;
    }
}