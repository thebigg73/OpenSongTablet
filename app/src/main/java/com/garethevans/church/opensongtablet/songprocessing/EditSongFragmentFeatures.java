package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.abcnotation.ABCEditorBottomSheet;
import com.garethevans.church.opensongtablet.abcnotation.ScoreToAbcExtractor;
import com.garethevans.church.opensongtablet.customviews.ExposedDropDown;
import com.garethevans.church.opensongtablet.customviews.ExposedDropDownArrayAdapter;
import com.garethevans.church.opensongtablet.databinding.EditSongFeaturesBinding;
import com.garethevans.church.opensongtablet.drummer.DrumCalculations;
import com.garethevans.church.opensongtablet.drummer.DrummerFiles;
import com.garethevans.church.opensongtablet.interfaces.EditSongFragmentInterface;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.garethevans.church.opensongtablet.metronome.MetronomeTapTempo;

import java.io.InputStream;
import java.util.ArrayList;

public class EditSongFragmentFeatures extends Fragment {

    private EditSongFeaturesBinding myView;
    private MainActivityInterface mainActivityInterface;
    private EditSongFragmentInterface editSongFragmentInterface;
    private String whichLink = "audio";
    private String pad_auto_string="";
    private String drummer_none_for_timesig_string="";
    private String drummer_need_timesig_string="";
    private String drummer_missing_string="";
    private String drummer_missing_display="";
    private String link_audio_string="";
    private String off_string="";
    private String tempo_string="";
    private String bpm_string="";
    private String link_youtube_string="";
    private String link_web_string="";
    private String link_file_string="";
    private String custom_string="";
    private String link_string="";
    private String online_search_string="";
    private String use_default_string = "";
    private String drum_kit_acoustic = "";
    private String drum_kit_percussion = "";
    @SuppressWarnings({"unused","FieldCanBeLocal"})
    private final String TAG = "EditSongFeatures";
    private String[] key_choice_string={};
    private ArrayList<String> instruments = new ArrayList<>();

    private MetronomeTapTempo metronomeTapTempo;

    private ActivityResultLauncher<String[]> filePickerLauncher;
    private ScoreToAbcExtractor scoreExtractor;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mainActivityInterface = (MainActivityInterface) context;
        editSongFragmentInterface = (EditSongFragmentInterface) context;
    }

    @Override
    public void onResume() {
        super.onResume();
        mainActivityInterface.getThreadPoolExecutor().execute(() -> {
            prepareStrings();

            // Set up the values
            setupValues();

            // Set up the listeners
            setupListeners();

        });
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Initialize file picker activity launcher
        filePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        processSelectedScoreUri(uri);
                    }
                }
        );
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        myView = EditSongFeaturesBinding.inflate(inflater, container, false);

        return myView.getRoot();
    }

    private void prepareStrings() {
        if (getContext()!=null) {
            key_choice_string = getResources().getStringArray(R.array.key_choice);
            // Fix the default keys to the user preferred chord format B>H, #>is, b>es, etc.
            key_choice_string = mainActivityInterface.getTranspose().fixTempKeys(key_choice_string);

            pad_auto_string = getString(R.string.pad_auto);
            link_audio_string = getString(R.string.link_audio);
            off_string = getString(R.string.off);
            tempo_string = getString(R.string.tempo);
            bpm_string = getString(R.string.bpm);
            link_youtube_string = getString(R.string.link_youtube);
            link_web_string = getString(R.string.link_web);
            link_file_string = getString(R.string.link_file);
            custom_string = getString(R.string.custom);
            link_string = getString(R.string.link);
            String search_string = getString(R.string.search);
            String online_string = getString(R.string.online);
            online_search_string = search_string +" ("+ online_string +")";
            use_default_string = getString(R.string.use_default);
            drum_kit_acoustic = getString(R.string.drum_kit_acoustic);
            drum_kit_percussion = getString(R.string.drum_kit_percussion);
            drummer_none_for_timesig_string = getString(R.string.drummer_none_for_timesig);
            drummer_need_timesig_string = getString(R.string.drummer_need_timesig);
            drummer_missing_string = getString(R.string.drummer_missing);
            instruments = mainActivityInterface.getChordDisplayProcessing().getSongInstruments();
        }
    }
    private void setupValues() {
        if (mainActivityInterface.getTempSong()==null) {
            mainActivityInterface.setTempSong(mainActivityInterface.getSong());
        }

        // Initialize background score extractor
        if (getContext() != null) {
            scoreExtractor = new ScoreToAbcExtractor(getContext());
        }

        // The key
        mainActivityInterface.getTranspose().checkOriginalKeySet(mainActivityInterface.getTempSong());
        if (getContext()!=null && myView!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                if (getContext()!=null && mainActivityInterface!=null && myView!=null) {
                    ExposedDropDownArrayAdapter keyArrayAdapter1 = new ExposedDropDownArrayAdapter(getContext(),
                            myView.key, R.layout.view_exposed_dropdown_item, key_choice_string);
                    myView.key.setAdapter(keyArrayAdapter1);
                    myView.key.setText(mainActivityInterface.getTranspose().getFixedKey(mainActivityInterface.getTempSong().getKey()));
                    ExposedDropDownArrayAdapter keyArrayAdapter2 = new ExposedDropDownArrayAdapter(getContext(),
                            myView.originalkey, R.layout.view_exposed_dropdown_item, key_choice_string);
                    myView.originalkey.setAdapter(keyArrayAdapter2);
                    myView.originalkey.setText(mainActivityInterface.getTranspose().getFixedKey(mainActivityInterface.getTempSong().getKeyOriginal()));

                    // The capo
                    setupCapo();
                }
            });
        }
        mainActivityInterface.getMainHandler().post(() -> {
            if (myView!=null) {
                myView.searchOnline.setText(online_search_string);
            }
        });

        // Check for ABC overrides
        int sliderPos = 0;
        if (mainActivityInterface.getProcessSong().getHasAbcOffOverride(mainActivityInterface.getTempSong())) {
            sliderPos = 2;
        } else if (mainActivityInterface.getProcessSong().getHasAbcOnOverride(mainActivityInterface.getTempSong())) {
            sliderPos = 1;
        }
        final int sliderPosFinal = sliderPos;
        mainActivityInterface.getMainHandler().post(() -> {
            if (myView!=null) {
                myView.overrideAbcSlider.setSliderPos(sliderPosFinal);
            }
        });

        // Check for preview overrides
        int previewSliderPos = 0;
        String previewOverride = mainActivityInterface.getTempSong().getPreviewoverride();
        if (previewOverride != null && previewOverride.equals("force_off")) {
            previewSliderPos = 2;
        } else if (previewOverride != null && previewOverride.equals("force_on")) {
            previewSliderPos = 1;
        }
        final int previewSliderPosFinal = previewSliderPos;
        mainActivityInterface.getMainHandler().post(() -> {
            if (myView!=null) {
                myView.overridePreviewSlider.setSliderPos(previewSliderPosFinal);
            }
        });

        // The pad file
        ArrayList<String> padfiles = new ArrayList<>();
        padfiles.add(pad_auto_string);
        padfiles.add(link_audio_string);
        padfiles.add(off_string);
        if (getContext()!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                if (myView!=null && getContext()!=null) {
                    ExposedDropDownArrayAdapter padArrayAdapter = new ExposedDropDownArrayAdapter(getContext(),
                            myView.pad, R.layout.view_exposed_dropdown_item, padfiles);
                    myView.pad.setAdapter(padArrayAdapter);
                    myView.pad.setText(niceTextFromPref(mainActivityInterface.getTempSong().getPadfile()));
                }
            });
        }
        if (mainActivityInterface.getTempSong().getPadfile() == null ||
                mainActivityInterface.getTempSong().getPadfile().isEmpty()) {
            mainActivityInterface.getTempSong().setPadfile("auto");
        }

        // The loop
        if (mainActivityInterface.getTempSong().getPadloop()!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                if (myView != null) {
                    myView.loop.setChecked(mainActivityInterface.getTempSong().getPadloop().equals("true"));
                }
            });
        } else {
            mainActivityInterface.getMainHandler().post(() -> {
                if (myView!=null) {
                    myView.loop.setChecked(false);
                }
            });
        }

        // The tempo
        ArrayList<String> tempos = new ArrayList<>();
        tempos.add("");
        for (int x = 40; x < 300; x++) {
            tempos.add(String.valueOf(x));
        }
        if (getContext()!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                if (myView!=null && getContext()!=null) {
                    ExposedDropDownArrayAdapter tempoArrayAdapter = new ExposedDropDownArrayAdapter(getContext(),
                            myView.tempo, R.layout.view_exposed_dropdown_item, tempos);
                    myView.tempo.setAdapter(tempoArrayAdapter);
                    myView.tempo.setHint(tempo_string + " (" + bpm_string + ")");
                    myView.tempo.setText(mainActivityInterface.getTempSong().getTempo());
                    // Initialise the tap tempo helper class
                    if (metronomeTapTempo == null) {
                        metronomeTapTempo = new MetronomeTapTempo(getContext(), null);
                    }
                    metronomeTapTempo.initialiseTapTempo(mainActivityInterface.getTempSong(),
                            myView.tapTempo, myView.timesig, null, null, myView.tempo, null,
                            false);
                }
            });
        }

        // The timesig
        ArrayList<String> timesigs = new ArrayList<>();
        for (int divisions = 1; divisions <= 16; divisions++) {
            if (divisions == 1 || divisions == 2 || divisions == 4 || divisions == 8 || divisions == 16) {
                for (int beats = 1; beats <= 16; beats++) {
                    timesigs.add(beats + "/" + divisions);
                }
            }
        }
        if (getContext()!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                if (getContext() != null) {
                    ExposedDropDownArrayAdapter timesigArrayAdapter = new ExposedDropDownArrayAdapter(getContext(),
                            myView.timesig, R.layout.view_exposed_dropdown_item, timesigs);
                    myView.timesig.setAdapter(timesigArrayAdapter);
                    //mainActivityInterface.getDrumViewModel().prepareSongValues(mainActivityInterface.getTempSong());
                    myView.timesig.setText(DrumCalculations.getFixedTimeSignatureString(mainActivityInterface.getTempSong().getTimesig(), false));
                }
            });
        }

        // The drummer kit
        // The links
        ArrayList<String> drumKits = new ArrayList<>();
        drumKits.add("");
        drumKits.add(drum_kit_acoustic);
        drumKits.add(drum_kit_percussion);

        if (getContext()!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                if (myView!=null && getContext()!=null) {
                    ExposedDropDownArrayAdapter drumKitArrayAdapter = new ExposedDropDownArrayAdapter(getContext(),
                            myView.drummerKit, R.layout.view_exposed_dropdown_item, drumKits);
                    myView.drummerKit.setAdapter(drumKitArrayAdapter);
                    myView.drummerKit.setText(mainActivityInterface.getDrumViewModel().getDrummer().getDrummerStyleFromXML(
                            mainActivityInterface.getTempSong().getDrummerKit()));
                }
            });
        }

        // The drummer
        updateDrummerAdapter();

        // The preferred instrument for the song
        if (getContext()!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                if (myView!=null && getContext()!=null) {
                    // Add the default text temporarily
                    instruments.add(0, use_default_string);
                    ExposedDropDownArrayAdapter instrumentsAdapter = new ExposedDropDownArrayAdapter(getContext(), myView.preferredInstrument, R.layout.view_exposed_dropdown_item, instruments);
                    myView.preferredInstrument.setAdapter(instrumentsAdapter);
                    String chosen = mainActivityInterface.getChordDisplayProcessing().getSongInstrumentNice(mainActivityInterface.getTempSong().getPreferredInstrument());
                    myView.preferredInstrument.setText(chosen);
                    // Now take the default out of the arraylist
                    instruments.remove(0);
                }
            });
        }

        // Duration and delay
        if (mainActivityInterface.getTempSong().getAutoscrolllength()==null ||
                mainActivityInterface.getTempSong().getAutoscrolllength().isEmpty()) {
            mainActivityInterface.getTempSong().setAutoscrolllength("0");
        }
        String aslength = mainActivityInterface.getSong().getAutoscrolllength();
        int[] timeVals;
        if (aslength!=null) {
           aslength = aslength.replaceAll("\\D","");
           if (!aslength.isEmpty()) {
               timeVals = mainActivityInterface.getTimeTools().getMinsSecsFromSecs(Integer.parseInt(aslength));
           } else {
               timeVals = new int[]{0, 0};
           }
        } else {
            timeVals = new int[]{0, 0};
        }

        mainActivityInterface.getMainHandler().post(() -> {
            if (myView!=null) {
                myView.durationMins.setInputType(InputType.TYPE_CLASS_NUMBER);
                myView.durationMins.setDigits("0123456789");
                myView.durationMins.setText(String.valueOf(timeVals[0]));
                myView.durationSecs.setInputType(InputType.TYPE_CLASS_NUMBER);
                myView.durationSecs.setDigits("0123456789");
                myView.durationSecs.setText(String.valueOf(timeVals[1]));
                myView.delay.setInputType(InputType.TYPE_CLASS_NUMBER);
                myView.delay.setDigits("0123456789");
                myView.delay.setText(mainActivityInterface.getTempSong().getAutoscrolldelay());

                // The midi, abc and customchords
                myView.midi.setText(mainActivityInterface.getTempSong().getMidi());
                mainActivityInterface.getProcessSong().editBoxToMultiline(myView.midi);
                myView.abc.setText(mainActivityInterface.getTempSong().getAbc());
                mainActivityInterface.getProcessSong().editBoxToMultiline(myView.abc);
                myView.customChords.setText(mainActivityInterface.getTempSong().getCustomchords());
                mainActivityInterface.getProcessSong().editBoxToMultiline(myView.customChords);
            }
        });
        checkLines();

        // The links
        ArrayList<String> linkOptions = new ArrayList<>();
        linkOptions.add(link_audio_string);
        linkOptions.add(link_youtube_string);
        linkOptions.add(link_web_string);
        linkOptions.add(link_file_string);
        if (getContext()!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                if (getContext()!=null) {
                    ExposedDropDownArrayAdapter linkArrayAdapter = new ExposedDropDownArrayAdapter(getContext(),
                            myView.linkType, R.layout.view_exposed_dropdown_item, linkOptions);
                    myView.linkType.setAdapter(linkArrayAdapter);
                    myView.linkType.setText(link_audio_string);
                }
            });
        }
        setLink();

        // Resize the bottom padding to the soft keyboard height or half the screen height for the soft keyboard (workaround)
        mainActivityInterface.getMainHandler().post(() -> mainActivityInterface.getWindowFlags().adjustViewPadding(mainActivityInterface,myView.resizeForKeyboardLayout));
    }

    private void setupCapo() {
        ArrayList<String> capos = new ArrayList<>();
        if (mainActivityInterface.getTempSong()!=null) {
            capos.add("");
            String songkey = "";
            String origkey = "";
            if (mainActivityInterface.getTempSong().getKey()!=null) {
                songkey = mainActivityInterface.getTempSong().getKey();
            }
            if (mainActivityInterface.getTempSong().getKeyOriginal()!=null) {
                origkey = mainActivityInterface.getTempSong().getKeyOriginal();
            }
            if ((songkey == null || songkey.isEmpty()) && origkey != null && !origkey.isEmpty()) {
                songkey = origkey;
                mainActivityInterface.getTempSong().setKey(origkey);
                String finalOrigkey = origkey;
                mainActivityInterface.getMainHandler().post(() -> myView.key.setText(finalOrigkey));

            }
            if ((origkey == null || origkey.isEmpty()) && songkey != null && !songkey.isEmpty()) {
                origkey = songkey;
                mainActivityInterface.getTempSong().setKeyOriginal(origkey);
                String finalSongkey = songkey;
                mainActivityInterface.getMainHandler().post(() -> myView.originalkey.setText(mainActivityInterface.getTranspose().getFixedKey(finalSongkey)));
            }

            for (int x = 1; x < 12; x++) {
                // If we have a ket set, work out the capo key
                String capokey = "";
                if (songkey != null && !songkey.isEmpty()) {
                    capokey = " (" + mainActivityInterface.getTranspose().transposeChordForCapo(x, "." + songkey) + ")";
                }
                capos.add(x + capokey.replace(".", ""));
            }

            if (getContext() != null) {
                mainActivityInterface.getMainHandler().post(() -> {
                    if (getContext() != null) {
                        ExposedDropDownArrayAdapter capoArrayAdapter = new ExposedDropDownArrayAdapter(getContext(),
                                myView.capo, R.layout.view_exposed_dropdown_item, capos);
                        myView.capo.setAdapter(capoArrayAdapter);
                    }
                });
            }

            String songcapo = mainActivityInterface.getTempSong().getCapo();
            if (songcapo == null) {
                songcapo = "";
            }

            if (songkey != null && !songkey.isEmpty() && !songcapo.isEmpty()) {
                songcapo = songcapo.replaceAll("\\D", "").trim();
                if (!songcapo.isEmpty()) {
                    songcapo += " (" + mainActivityInterface.getTranspose().transposeChordForCapo(Integer.parseInt(songcapo), "." + songkey) + ")";
                }
            }

            String finalSongcapo = songcapo;
            mainActivityInterface.getMainHandler().post(() -> myView.capo.setText(finalSongcapo.replace(".", "")));
        }
    }

    private void setLink() {
        String linkvalue;
        switch (whichLink) {
            case "youtube":
                linkvalue = mainActivityInterface.getTempSong().getLinkyoutube();
                break;
            case "web":
                linkvalue = mainActivityInterface.getTempSong().getLinkweb();
                break;
            case "other":
                linkvalue = mainActivityInterface.getTempSong().getLinkother();
                break;
            case "audio":
            default:
                linkvalue = mainActivityInterface.getTempSong().getLinkaudio();
                break;

        }
        mainActivityInterface.getMainHandler().post(() -> myView.linkValue.setText(linkvalue));
    }

    private void editLink(String value) {
        switch (whichLink) {
            case "youtube":
                mainActivityInterface.getTempSong().setLinkyoutube(value);
                break;
            case "web":
                mainActivityInterface.getTempSong().setLinkweb(value);
                break;
            case "other":
                mainActivityInterface.getTempSong().setLinkother(value);
                break;
            case "audio":
            default:
                mainActivityInterface.getTempSong().setLinkaudio(value);
                break;

        }
    }

    private void checkLines() {
        mainActivityInterface.getMainHandler().post(() -> {
            mainActivityInterface.getProcessSong().stretchEditBoxToLines(myView.midi, 2);
            mainActivityInterface.getProcessSong().stretchEditBoxToLines(myView.abc, 2);
        });
    }
    private void setupListeners() {
        mainActivityInterface.getMainHandler().post(() -> {
            // NEW: Wire up extract score button
            myView.btnExtractScore.setOnClickListener(v -> {
                String[] mimeTypes = {
                        "application/octet-stream",
                        "text/xml",
                        "application/xml",
                        "text/plain"
                };
                filePickerLauncher.launch(mimeTypes);
            });

            myView.searchOnline.setOnClickListener(view -> {
                GetBPMBottomSheet getBPMBottomSheet = new GetBPMBottomSheet(EditSongFragmentFeatures.this);
                getBPMBottomSheet.show(mainActivityInterface.getMyFragmentManager(), "GetBPMBottomSheet");
            });
            // The simple text only fields
            myView.key.addTextChangedListener(new MyTextWatcher("key"));
            myView.originalkey.addTextChangedListener(new MyTextWatcher("originalkey"));
            myView.capo.addTextChangedListener(new MyTextWatcher("capo"));
            myView.pad.addTextChangedListener(new MyTextWatcher("pad"));
            myView.loop.setOnCheckedChangeListener((compoundButton, b) -> {
                if (b) {
                    mainActivityInterface.getTempSong().setPadloop("true");
                } else {
                    mainActivityInterface.getTempSong().setPadloop("false");
                }
            });
            myView.tempo.addTextChangedListener(new MyTextWatcher("tempo"));
            myView.timesig.addTextChangedListener(new MyTextWatcher("timesig"));
            myView.drummer.addTextChangedListener(new MyTextWatcher("drummer"));
            myView.drummerKit.addTextChangedListener(new MyTextWatcher("drummerKit"));
            myView.durationMins.addTextChangedListener(new MyTextWatcher("durationMins"));
            myView.durationSecs.addTextChangedListener(new MyTextWatcher("durationSecs"));
            myView.delay.addTextChangedListener(new MyTextWatcher("delay"));
            myView.midi.addTextChangedListener(new MyTextWatcher("midi"));
            myView.abc.addTextChangedListener(new MyTextWatcher("abc"));
            myView.customChords.addTextChangedListener(new MyTextWatcher("customchords"));
            myView.linkType.addTextChangedListener(new MyTextWatcher("linktype"));
            myView.linkValue.addTextChangedListener(new MyTextWatcher("linkvalue"));

            //myView.tapTempo.setOnClickListener(button -> mainActivityInterface.getDrumViewModel().tapTempo());

            // The ABC override
            myView.overrideAbcSlider.addOnChangeListener((slider, value, fromUser) -> {
                // All options should clear existing override value
                mainActivityInterface.getProcessSong().removeAbcOverrides(mainActivityInterface.getTempSong(), true);
                // Get rid of any existing sticky_off values
                mainActivityInterface.getProcessSong().removeAbcOverrides(mainActivityInterface.getTempSong(),false);

                if (value==1) {
                    // Add the abc_on override
                    mainActivityInterface.getProcessSong().addAbcOverride(
                            mainActivityInterface.getTempSong(),true);

                } else if (value==2) {
                    // Add the abc_off override
                    mainActivityInterface.getProcessSong().addAbcOverride(
                            mainActivityInterface.getTempSong(), false);
                }
                myView.overrideAbcSlider.updateAlphas();
            });

            myView.onlineAbc.setOnClickListener(view -> {
                ABCEditorBottomSheet abcEditorBottomSheet = new ABCEditorBottomSheet(EditSongFragmentFeatures.this,mainActivityInterface.getTempSong(),"abc");
                abcEditorBottomSheet.show(mainActivityInterface.getMyFragmentManager(),"AbcEditor");
            });
            // The preview override
            myView.overridePreviewSlider.addOnChangeListener((slider, value, fromUser) -> {
                if (value==1) {
                    // Force preview ON
                    mainActivityInterface.getTempSong().setPreviewoverride("force_on");
                } else if (value==2) {
                    // Force preview OFF
                    mainActivityInterface.getTempSong().setPreviewoverride("force_off");
                } else {
                    // Use global setting (no override)
                    mainActivityInterface.getTempSong().setPreviewoverride("");
                }
                myView.overridePreviewSlider.updateAlphas();
            });

            myView.preferredInstrument.addTextChangedListener(new MyTextWatcher("preferredinstrument"));
            // Scroll listener
            myView.featuresScrollView.setExtendedFabToAnimate(editSongFragmentInterface.getSaveButton());

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                myView.featuresScrollView.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
                    if (scrollY != oldScrollY || scrollX != oldScrollX) {
                        dismissAllDropDowns();
                    }
                });
            }
        });
    }

    private void updateDrummerAdapter() {
        Uri drumFolder = mainActivityInterface.getStorageAccess().getUriForItem("Drummer","","");
        ArrayList<String> drumFiles = mainActivityInterface.getStorageAccess().listFilesAtUri(drumFolder);
        final ArrayList<String> drummerFileNames = new ArrayList<>();
        String timeSig = mainActivityInterface.getTempSong().getTimesig();
        boolean hasTimeSig = timeSig!=null && timeSig.contains("/");
        int matchingTracks = 0;
        if (hasTimeSig) {
            for (String drumFile : drumFiles) {
                if (DrummerFiles.matchesTimeSignature(drumFile, timeSig)) {
                    String name = mainActivityInterface.getDrumViewModel().getDrummer().getNiceNameFromFilename(drumFile);
                    drummerFileNames.add(name);
                    matchingTracks++;
                }
            }
        }

        drummerFileNames.add(0,"");
        final String hintEntry;
        if (!hasTimeSig) {
            hintEntry = drummer_need_timesig_string;
            drummerFileNames.add(hintEntry);
        } else if (matchingTracks==0) {
            hintEntry = drummer_none_for_timesig_string;
            drummerFileNames.add(hintEntry);
        } else {
            hintEntry = "";
        }

        String drummerFilename = mainActivityInterface.getTempSong().getDrummer();
        if (DrummerFiles.isUnassigned(drummerFilename)) {
            drummer_missing_display = "";
        } else {
            String niceName = mainActivityInterface.getDrumViewModel().getDrummer().getNiceNameFromFilename(drummerFilename);
            if (drummerFileNames.contains(niceName)) {
                drummer_missing_display = "";
            } else {
                // Keep the assignment. Showing it as missing stops a later save from wiping it.
                drummer_missing_display = niceName + " (" + drummer_missing_string + ")";
                drummerFileNames.add(drummer_missing_display);
            }
        }

        if (getContext()!=null) {
            myView.drummer.post(() -> {
                if (getContext()!=null) {
                    ExposedDropDownArrayAdapter drumArrayAdapter = new ExposedDropDownArrayAdapter(getContext(),
                            myView.drummer, R.layout.view_exposed_dropdown_item, drummerFileNames) {
                        @Override
                        public boolean areAllItemsEnabled() {
                            return hintEntry.isEmpty();
                        }

                        @Override
                        public boolean isEnabled(int position) {
                            String item = getItem(position);
                            return item==null || hintEntry.isEmpty() || !item.equals(hintEntry);
                        }
                    };
                    myView.drummer.setAdapter(drumArrayAdapter);
                    String assigned = mainActivityInterface.getTempSong().getDrummer();
                    if (DrummerFiles.isUnassigned(assigned)) {
                        myView.drummer.setText("");
                    } else if (!drummer_missing_display.isEmpty()) {
                        myView.drummer.setText(drummer_missing_display);
                    } else {
                        myView.drummer.setText(mainActivityInterface.getDrumViewModel().getDrummer().getNiceNameFromFilename(assigned));
                    }
                }
            });
        }
    }

    private String niceTextFromPref(String prefText) {
        switch (prefText) {
            case "auto":
                return pad_auto_string;
            case "link":
                return link_audio_string;
            case "custom":
                return custom_string;
            default:
                return "";
        }
    }

    private class MyTextWatcher implements TextWatcher {

        String what;

        MyTextWatcher(String what) {
            this.what = what;
        }
        @Override
        public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) { }

        @Override
        public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) { }

        @Override
        public void afterTextChanged(Editable editable) {
            switch (what) {
                case "key":
                    mainActivityInterface.getTempSong().setKey(mainActivityInterface.getTranspose().getOriginalFixedKey(editable.toString()));
                    setupCapo();
                    break;
                case "originalkey":
                    mainActivityInterface.getTempSong().setKeyOriginal(mainActivityInterface.getTranspose().getOriginalFixedKey(editable.toString()));
                    break;
                case "capo":
                    // Get rid of any new key text (e.g. convert '1 (D)' to '1')
                    String fixedcapo = editable.toString().replaceAll("\\D","").trim();
                    mainActivityInterface.getTempSong().setCapo(fixedcapo);
                    break;
                case "pad":
                    // We need to save the English short text in the preferences
                    mainActivityInterface.getTempSong().setPadfile(shortText(editable.toString()));
                    break;
                case "tempo":
                    mainActivityInterface.getTempSong().setTempo(editable.toString());
                    break;
                case "timesig":
                    mainActivityInterface.getTempSong().setTimesig(editable.toString());
                    // We need to reset the drummer and the adapter values
                    updateDrummerAdapter();
                    break;
                case "drummer":
                    if (editable!=null) {
                        String niceName = editable.toString();
                        if (niceName.equals(drummer_none_for_timesig_string)
                                || niceName.equals(drummer_need_timesig_string)
                                || (!drummer_missing_display.isEmpty() && niceName.equals(drummer_missing_display))) {
                            // Hints and a missing assignment are display-only and must not be saved.
                            break;
                        }
                        if (niceName.trim().isEmpty()) {
                            mainActivityInterface.getTempSong().setDrummer("");
                        } else {
                            String fileName = mainActivityInterface.getDrumViewModel().getDrummer().getFilenameFromNiceName(niceName);
                            mainActivityInterface.getTempSong().setDrummer(fileName);
                        }
                    }
                    break;
                case "drummerKit":
                    if (editable!=null) {
                        String xmlValue = mainActivityInterface.getDrumViewModel().getDrummer().getDrummerStyleForSongXML(editable.toString());
                        mainActivityInterface.getTempSong().setDrummerKit(xmlValue);
                    }
                    break;
                case "durationMins":
                case "durationSecs":
                    updateTime();
                    break;
                case "delay":
                    mainActivityInterface.getTempSong().setAutoscrolldelay(editable.toString());
                    break;
                case "midi":
                    mainActivityInterface.getTempSong().setMidi(editable.toString());
                    break;
                case "abc":
                    mainActivityInterface.getTempSong().setAbc(editable.toString());
                    break;
                case "customchords":
                    mainActivityInterface.getTempSong().setCustomChords(editable.toString());
                    break;
                case "linktype":
                    if (editable.toString().equals(link_audio_string)) {
                        whichLink = "audio";
                    } else if (editable.toString().equals(link_youtube_string)) {
                        whichLink = "youtube";
                    } else if (editable.toString().equals(link_web_string)) {
                        whichLink = "web";
                    } else if (editable.toString().equals(link_file_string)) {
                        whichLink = "other";
                    }
                    setLink();
                    break;
                case "linkvalue":
                    editLink(editable.toString());
                    break;
                case "preferredinstrument":
                    updatePreferredInstrument(editable.toString());
                    break;
            }
        }
    }

    private void updateTime() {
        // Because secs could be over 60, get the total, reformat and update
        String minsText;
        String secsText;
        if (myView.durationMins.getText()==null ||
        myView.durationMins.getText().toString().isEmpty()) {
            minsText = "0";
        } else {
            minsText = myView.durationMins.getText().toString();
        }
        if (myView.durationSecs.getText()==null ||
                myView.durationSecs.getText().toString().isEmpty()) {
            secsText = "0";
        } else {
            secsText = myView.durationSecs.getText().toString();
        }
        int mins = Integer.parseInt(minsText);
        int secs = Integer.parseInt(secsText);
        int total = mainActivityInterface.getTimeTools().totalSecs(mins,secs);
        mainActivityInterface.getTempSong().setAutoscrolllength(String.valueOf(total));
    }
    private String shortText(String niceText) {
        if (niceText.equals(off_string)) {
            return "off";
        } else if (niceText.equals(link_string) || niceText.equals(link_audio_string)) {
            return "link";
        } else if (niceText.equals(pad_auto_string)) {
            return "auto";
        } else {
            return "";
        }
    }


    // From the online search bottom sheet
    public void updateKey(String foundKey) {
        myView.key.setText(foundKey);
    }
    public void updateTempo(int tempo) {
        myView.tempo.setText(String.valueOf(tempo));
    }

    public void updateDuration(int mins, int secs) {
        myView.durationMins.setText(String.valueOf(mins));
        myView.durationSecs.setText(String.valueOf(secs));
    }

    private void updatePreferredInstrument(String option) {
        String preferredInstrument;
        if (option.equals(use_default_string)) {
            // Set to blank as it isn't required to be written into the xml
            preferredInstrument = "";
        } else {
            preferredInstrument = mainActivityInterface.getChordDisplayProcessing().getPrefFromInstrument(option);
        }
        mainActivityInterface.getTempSong().setPreferredInstrument(preferredInstrument);
    }

    public void updateAbc(String abc) {
        if (myView!=null) {
            myView.abc.post(() -> {
                if (myView!=null) {
                    myView.abc.setText(abc);
                }
            });
        }
    }

    private void processSelectedScoreUri(Uri uri) {
        if (getContext() == null) return;
        try {
            InputStream inputStream = getContext().getContentResolver().openInputStream(uri);
            String fileName = uri.getLastPathSegment();

            mainActivityInterface.getShowToast().doIt("Extracting ABC notation...");

            scoreExtractor.extractFromStream(inputStream, fileName, new ScoreToAbcExtractor.ExtractionCallback() {
                @Override
                public void onSuccess(String abcNotation) {
                    // Automatically update the edit box with the extracted ABC notation
                    myView.abc.setText(abcNotation);
                    mainActivityInterface.getShowToast().success();
                }

                @Override
                public void onError(String errorMessage) {
                    mainActivityInterface.getShowToast().doIt("Error: " + errorMessage);
                }
            });
        } catch (Exception e) {
            mainActivityInterface.getShowToast().doIt("Could not open file stream");
        }
    }

    private void dismissAllDropDowns() {
        if (myView == null) return;
        ExposedDropDown[] dropDowns = {
                myView.key,
                myView.originalkey,
                myView.capo,
                myView.pad,
                myView.tempo,
                myView.timesig,
                myView.drummer,
                myView.drummerKit,
                myView.preferredInstrument,
                myView.linkType
        };
        for (ExposedDropDown dropDown : dropDowns) {
            if (dropDown != null) {
                dropDown.dismissPopup();
            }
        }
    }

    @Override
    public void onDetach() {
        super.onDetach();
        myView = null;
        mainActivityInterface = null;
        editSongFragmentInterface = null;
    }
}
