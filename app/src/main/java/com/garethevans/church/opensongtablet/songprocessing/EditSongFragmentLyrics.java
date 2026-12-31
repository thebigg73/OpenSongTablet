package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.exifinterface.media.ExifInterface;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.bumptech.glide.signature.ObjectKey;
import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.abcnotation.ABCEditorBottomSheet;
import com.garethevans.church.opensongtablet.customviews.MyMaterialSimpleTextView;
import com.garethevans.church.opensongtablet.databinding.EditSongLyricsBinding;
import com.garethevans.church.opensongtablet.interfaces.EditSongFragmentInterface;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.ThreadPoolExecutor;

// This fragment purely deals with the lyrics/chords

public class EditSongFragmentLyrics extends Fragment {

    private MainActivityInterface mainActivityInterface;
    private EditSongFragmentInterface editSongFragmentInterface;
    private EditSongLyricsBinding myView;
    @SuppressWarnings({"unused","FieldCanBeLocal"})
    private final String TAG = "EditSongFragmentLyrics";
    private float editTextSize = 11;
    private int cursorPos=0;
    private boolean addUndoStep = true;
    private String success_string="";
    private Bitmap bmp = null;
    private String guitar_tab = "Guitar", inline_abc, replacements_made_string="", not_found_string="";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable runnable;
    private TextWatcher textWatcher;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mainActivityInterface = (MainActivityInterface) context;
        editSongFragmentInterface = (EditSongFragmentInterface) context;
    }

    @Override
    public void onResume() {
        super.onResume();

        ThreadPoolExecutor executor = mainActivityInterface.getThreadPoolExecutor();
        if (executor != null && !executor.isShutdown() && !executor.isTerminated()) {
            executor.execute(() -> {
                try {
                    prepareStrings();
                    setupValues();
                    setupPreview();

                    // The stuff that needs to be on the UI
                    mainActivityInterface.getMainHandler().post(() -> {
                        if (myView != null && isAdded()) {
                            // Add listeners
                            setupListeners();

                            myView.lyrics.clearFocus();
                        }
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                    mainActivityInterface.getStorageAccess().updateFileActivityLog(e.toString());
                }
            });
        } else {
            // Fallback: If the pool is somehow dead, execute safely on the main thread
            // or request a fresh executor from your mainActivityInterface
            Log.w(TAG, "ThreadPoolExecutor is shutdown or null during onResume()");
        }

        try {
            if (myView != null) {
                myView.lyrics.clearFocus();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        myView = EditSongLyricsBinding.inflate(inflater, container, false);
        return myView.getRoot();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (getActivity()!=null) {
            getActivity().getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    private void prepareStrings() {
        if (getContext()!=null) {
            success_string = getString(R.string.success);
            guitar_tab = getString(R.string.insert_guitar_tab);
            inline_abc = getString(R.string.abc_inline_text);
            replacements_made_string = getString(R.string.replacements_made);
            not_found_string = getString(R.string.not_found);
        }
    }
    private void setupValues() {
        if (mainActivityInterface.getTempSong()==null) {
            mainActivityInterface.setTempSong(mainActivityInterface.getSong());
        }
        boolean editAsChordPro = mainActivityInterface.getPreferences().getMyPreferenceBoolean("editAsChordPro",false);
        mainActivityInterface.getTempSong().setEditingAsChoPro(editAsChordPro);
        if (mainActivityInterface.getTempSong()!=null && !mainActivityInterface.getTempSong().getEditingAsChoPro()) {
            mainActivityInterface.getTranspose().checkChordFormat(mainActivityInterface.getTempSong());
        } else if (mainActivityInterface.getTempSong()!=null) {
            // Get the lyrics as choPro
            String choProLyrics = mainActivityInterface.getConvertChoPro().fromOpenSongToChordPro(mainActivityInterface.getTempSong().getLyrics());
            // Now detect the chord format from the lyrics
            mainActivityInterface.getTranspose().checkChordFormat(mainActivityInterface.getTempSong());
            // Now set the lyrics back as chordpro
            mainActivityInterface.getTempSong().setLyrics(choProLyrics);
        }

        if (mainActivityInterface.getSong().getFiletype()==null) {
            mainActivityInterface.getStorageAccess().isIMGorPDF(mainActivityInterface.getSong());
        }

        if (mainActivityInterface.getSong().getFiletype()==null) {
            mainActivityInterface.getSong().setFiletype(mainActivityInterface.getStorageAccess().tryToFixFileTypeFromNull(mainActivityInterface.getSong().getFilename()));
        }

        if (Build.VERSION.SDK_INT>=Build.VERSION_CODES.LOLLIPOP &&
                mainActivityInterface.getSong() != null &&
                mainActivityInterface.getSong().getFiletype() != null &&
                (mainActivityInterface.getSong().getFiletype().equals("PDF") ||
                mainActivityInterface.getSong().getFiletype().equals("IMG"))) {
            // Show the OCR button
            mainActivityInterface.getMainHandler().post(() -> {
               if (myView!=null) {
                   myView.ocr.setVisibility(View.VISIBLE);
                   myView.imageEdit.setVisibility(View.VISIBLE);
                   myView.findAndReplace.setVisibility(View.GONE);
               }

            });
        } else {
            mainActivityInterface.getMainHandler().post(() -> {
                if (myView != null) {
                    myView.ocr.setVisibility(View.GONE);
                    myView.imageEdit.setVisibility(View.GONE);
                    myView.findAndReplace.setVisibility(View.VISIBLE);
                }
            });
        }

        mainActivityInterface.getProcessSong().editBoxToMultiline(myView.lyrics);
        editTextSize = mainActivityInterface.getPreferences().getMyPreferenceFloat("editTextSize",14);
        mainActivityInterface.getMainHandler().post(() -> {
            if (myView!=null) {
                // Check for LTR/LTR
                checkForRtl();

                myView.lyrics.setTextSize(editTextSize);
                myView.lyrics.setText(mainActivityInterface.getTempSong().getLyrics());
                myView.lyrics.setMonoTypeface(mainActivityInterface.getMyFonts().getMonoFont());
            }
        });

        validUndoRedo(mainActivityInterface.getTempSong().getLyricsUndosPos());
    }

    private void checkForRtl() {
        boolean isRtl = mainActivityInterface.getFixLocale().displaySongAsRTL(getContext(),mainActivityInterface.getTempSong().getLyrics());
        if (isRtl) {
            myView.lyrics.forceStrictRtl();
        } else {
            myView.lyrics.forceStrictLtr();
        }
    }
    public void setupPreview() {
        // If we have a PDF or image, show a small preview window
        if (mainActivityInterface.getSong().getFiletype()==null) {
            mainActivityInterface.getSong().setFiletype(mainActivityInterface.getStorageAccess().tryToFixFileTypeFromNull(mainActivityInterface.getSong().getFilename()));
        }

        if (getContext()!=null && mainActivityInterface.getTempSong().getFiletype()!=null) {
            if (mainActivityInterface.getTempSong().getFiletype().equals("PDF")) {
                // Load in a preview if the version of Android is high enough
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    bmp = mainActivityInterface.getProcessSong().getBitmapFromPDF(
                            mainActivityInterface.getTempSong().getFolder(),
                            mainActivityInterface.getTempSong().getFilename(),
                            0, 200, 200, "N", true);
                    mainActivityInterface.getMainHandler().post(() -> {
                        if (myView!=null) {
                            myView.previewImage.setVisibility(View.VISIBLE);
                            Glide.with(getContext()).load(bmp).into(myView.previewImage);
                        }
                    });
                }


            } else if (mainActivityInterface.getTempSong().getFiletype().equals("IMG")) {
                Uri uri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",
                        mainActivityInterface.getSong().getFolder(), mainActivityInterface.getSong().getFilename());
                // Get the Exif rotation
                int rotation = 0;
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                    try {
                        InputStream inputStream = mainActivityInterface.getStorageAccess().getInputStream(uri);
                        if (inputStream!=null) {
                            ExifInterface ei = new ExifInterface(inputStream);
                            String attributeOrientation = ei.getAttribute(ExifInterface.TAG_ORIENTATION);
                            if (attributeOrientation != null && !attributeOrientation.isEmpty() &&
                                    !attributeOrientation.replaceAll("\\D", "").isEmpty()) {
                                int currentOrientation = Integer.parseInt(attributeOrientation.replaceAll("\\D", ""));
                                switch (currentOrientation) {
                                    case ExifInterface.ORIENTATION_ROTATE_90:
                                        rotation = 90;
                                        break;
                                    case ExifInterface.ORIENTATION_ROTATE_180:
                                        rotation = 180;
                                        break;
                                    case ExifInterface.ORIENTATION_ROTATE_270:
                                        rotation = 270;
                                        break;
                                }
                            }
                            inputStream.close();
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                int finalRotation = rotation;
                mainActivityInterface.getMainHandler().post(() -> {
                   if (myView!=null && getContext()!=null) {
                       myView.previewImage.setVisibility(View.VISIBLE);
                       myView.previewImage.setRotationX(0.5f);
                       myView.previewImage.setRotationY(0.5f);
                       Glide.with(getContext()).load(uri).signature(new ObjectKey(String.valueOf(System.currentTimeMillis()))).into(myView.previewImage);
                       // Rotate in opposite direction
                       myView.previewImage.setRotation(-finalRotation);
                   }
                });
            } else {
                mainActivityInterface.getMainHandler().post(() -> {
                   if (myView!=null) {
                       myView.previewImage.setVisibility(View.GONE);
                   }
                });
            }
        } else {
            mainActivityInterface.getMainHandler().post(() -> {
                if (myView!=null) {
                    myView.previewImage.setVisibility(View.GONE);
                }
            });
        }
    }

    private void setupListeners() {
        textWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence charSequence, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence charSequence, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable editable) {
                // Keep the song text current immediately. The delay below only groups undo steps.
                // Saving used to read tempSong before this runnable ran, so freshly typed spaces were dropped.
                if (mainActivityInterface != null && mainActivityInterface.getTempSong() != null) {
                    mainActivityInterface.getTempSong().setLyrics(editable.toString());
                }
                handler.removeCallbacks(runnable);
                runnable = ()-> {
                    if (mainActivityInterface != null && mainActivityInterface.getTempSong() != null) {
                        mainActivityInterface.getTempSong().setLyrics(editable.toString());
                    }
                    checkForRtl();
                    // If we are not undoing/redoing add the changes to the undo list
                    if (addUndoStep) {
                        int lyricsUndosPos = mainActivityInterface.getTempSong().getLyricsUndosPos() + 1;
                        mainActivityInterface.getTempSong().setLyricsUndos(lyricsUndosPos, editable.toString());
                        mainActivityInterface.getTempSong().setLyricsUndosPos(lyricsUndosPos);
                        mainActivityInterface.getTempSong().setLyricsUndoCursorPos(lyricsUndosPos, myView.lyrics.getSelectionStart());
                        // Enable/disable the undo and redo button
                        validUndoRedo(lyricsUndosPos);
                    } else {
                        // We were undoing/redoing, so we didn't do the above.  Now turn this off
                        addUndoStep = true;
                    }
                };
                // Only update 400ms after the user stops typing
                handler.postDelayed(runnable, 400);
            }
        };

        myView.lyrics.addTextChangedListener(textWatcher);

        myView.findAndReplace.setOnClickListener((button) -> {
            FindAndReplaceBottomSheet findAndReplaceBottomSheet = new FindAndReplaceBottomSheet(this);
            findAndReplaceBottomSheet.show(mainActivityInterface.getMyFragmentManager(),"FindAndReplaceBottomSheet");
        });

        myView.ocr.setOnClickListener(v -> {
            if (mainActivityInterface.getSong().getFiletype()==null) {
                mainActivityInterface.getSong().setFiletype(mainActivityInterface.getStorageAccess().tryToFixFileTypeFromNull(mainActivityInterface.getSong().getFilename()));
            }

            if (mainActivityInterface.getSong().getFiletype().equals("PDF") &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                mainActivityInterface.getOCR().getTextFromPDF(
                        mainActivityInterface.getSong().getFolder(), mainActivityInterface.getSong().getFilename(),false);
            } else if (mainActivityInterface.getSong().getFiletype().equals("IMG")) {
                mainActivityInterface.getOCR().getTextFromImageFile(
                        mainActivityInterface.getSong().getFolder(),
                        mainActivityInterface.getSong().getFilename());
            }
            mainActivityInterface.navHome();
        });
        myView.imageEdit.setOnClickListener(v -> {
            ImageAdjustBottomSheet imageAdjustBottomSheet = new ImageAdjustBottomSheet(this,mainActivityInterface.getTempSong());
            imageAdjustBottomSheet.show(mainActivityInterface.getMyFragmentManager(),"ImageAdjustBottomSheet");
        });

        myView.settingsButton.setOnClickListener(v -> {
            cursorPos = myView.lyrics.getSelectionStart();
            myView.lyrics.clearFocus();
            LyricsOptionsBottomSheet lyricsOptionsBottomSheet = new LyricsOptionsBottomSheet(this);
            lyricsOptionsBottomSheet.show(mainActivityInterface.getMyFragmentManager(),"LyricsBottomSheet");
        });

        myView.undoButton.setOnClickListener(v -> undoLyrics());
        myView.redoButton.setOnClickListener(v -> redoLyrics());

        // Scroll listener
        myView.lyricsScrollView.setExtendedFabToAnimate(editSongFragmentInterface.getSaveButton());
        myView.lyricsScrollView.setFabToAnimate(myView.undoButton);
        myView.lyricsScrollView.setFab2ToAnimate(myView.redoButton);
        myView.lyricsScrollView.setFab3ToAnimate(myView.settingsButton);

        // When the keyboard is opened or closed, we need to show the shortcut bar
        setupKeyboardListener(myView.getRoot());
    }

    public void setupKeyboardListener(View rootView) {
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
            // Check if the keyboard (IME) is visible
            boolean isKeyboardVisible = insets.isVisible(WindowInsetsCompat.Type.ime());

            // Get the height of the keyboard in pixels
            //int keyboardHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            if (isKeyboardVisible) {
                showQuickBar();
            } else {
                hideQuickBar();
            }

            // Return insets so the system can continue processing them
            return insets;
        });
    }

    private void showQuickBar() {
        if (mainActivityInterface!=null && editSongFragmentInterface!=null && myView!=null) {
            if (mainActivityInterface.getPreferences().getMyPreferenceBoolean("keyboardSmartRibbon", true)) {
                // Move the save button up
                myView.imeBarScrollView.setBackgroundColor(mainActivityInterface.getPalette().surface);
                myView.imeBarScrollView.setVisibility(View.VISIBLE);
                myView.imeBar.removeAllViews();
                editSongFragmentInterface.getSaveButton().setTranslationY((-mainActivityInterface.getDisplayDensity() * (48)));

                // Build the quick bar as OpenSong or ChordPro
                String[] strings;
                String[] chordsInKey = mainActivityInterface.getTranspose().getChordsInKey(mainActivityInterface.getTempSong().getKey());
                if (mainActivityInterface.getTempSong().getEditingAsChoPro()) {
                    // ChordPro options
                    strings = new String[]{"#[]", "#[V]", "#[P]", "#[C]", "#[B]", "#[T]", "{" + guitar_tab + "}", "{" + inline_abc + "}"};
                } else {
                    // OpenSong options
                    strings = new String[]{"[]", "[V]", "[P]", "[C]", "[B]", "[T]", "{" + guitar_tab + "}", "{" + inline_abc + "}"};
                }

                // Add the song sections and fixed chords
                ArrayList<String> bitsToAdd = new ArrayList<>(Arrays.asList(strings));
                for (String chord : chordsInKey) {
                    if (chord != null && !chord.trim().isEmpty()) {
                        bitsToAdd.add(mainActivityInterface.getTempSong().getEditingAsChoPro() ? "[" + chord + "]" : chord + "  ");
                    }
                }
                if (getContext() != null) {
                    for (String string : bitsToAdd) {
                        MyMaterialSimpleTextView textView = new MyMaterialSimpleTextView(getContext());
                        // 1. Force the TextView to be as wide as the text requires
                        textView.setMinWidth(0);
                        textView.setMinimumWidth(0);
                        textView.setSingleLine(true);
                        textView.setMinEms(2);
                        textView.setHorizontallyScrolling(true); // Crucial: tells the view its "viewport" is wider than its visible area

                        // 2. Explicitly set Wrap Content for the LayoutParams
                        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT, // This tells the LinearLayout "let the child decide its width"
                                LinearLayout.LayoutParams.MATCH_PARENT
                        );
                        buttonParams.setMargins(8, 0, 8, 0);
                        textView.setLayoutParams(buttonParams);
                        textView.setPadding(32, 8, 32, 8);

                        textView.setTextColor(mainActivityInterface.getPalette().textColor);
                        Drawable drawable = AppCompatResources.getDrawable(getContext(), R.drawable.rounded_box);
                        if (drawable != null) {
                            DrawableCompat.setTint(drawable, mainActivityInterface.getPalette().secondary);
                        }
                        textView.setBackground(drawable);
                        textView.setGravity(Gravity.CENTER);
                        textView.setText(string);
                        int moveCursorBy;
                        boolean addingChord;
                        if (string.equals("{" + guitar_tab + "}")) {
                            string = "\n;e |--------|\n" +
                                    ";B |--------|\n" +
                                    ";G |--------|\n" +
                                    ";D |--------|\n" +
                                    ";A |--------|\n" +
                                    ";E |--------|";
                            if (mainActivityInterface.getTempSong().getEditingAsChoPro()) {
                                string = "{sot}" + string.replace(";", "").replace(" ", "") + "\n{eot}";
                            }
                            moveCursorBy = string.length();
                            addingChord = false;
                        } else if (string.equals("{" + inline_abc + "}")) {
                            string = "abcEditor";
                            moveCursorBy = 0;
                            addingChord = false;
                        } else if (string.startsWith("#")) {
                            // ChordPro comment
                            moveCursorBy = 2;
                            addingChord = false;
                        } else if (mainActivityInterface.getTempSong().getEditingAsChoPro() && string.startsWith("[")) {
                            // ChordPro chord
                            moveCursorBy = string.length();
                            addingChord = true;
                        } else if (!mainActivityInterface.getTempSong().getEditingAsChoPro() && !string.startsWith("[")) {
                            // OpenSong chord
                            moveCursorBy = string.length();
                            addingChord = true;
                        } else {
                            // Standard OpenSong section heading
                            moveCursorBy = string.length() - 1;
                            addingChord = false;
                        }
                        String finalString = string;
                        textView.setOnClickListener(view -> {
                            cursorPos = myView.lyrics.getSelectionStart();
                            insertSection((addingChord ? "__CHORD__" : "") + finalString, moveCursorBy);
                        });
                        myView.imeBar.addView(textView);
                    }
                }
                myView.imeBar.invalidate();
            }
        }
    }

    private void hideQuickBar() {
        // Move the save button down
        myView.imeBarScrollView.setVisibility(View.GONE);
        myView.imeBar.removeAllViews();
        if (editSongFragmentInterface!=null && editSongFragmentInterface.getSaveButton()!=null) {
            editSongFragmentInterface.getSaveButton().setTranslationY(0);
        }
    }

    private void undoLyrics() {
        // If we can go back, undo the changes
        if (mainActivityInterface.getTempSong().getLyricsUndoCursorPos()!=null) {
            int lyricsUndosPos = mainActivityInterface.getTempSong().getLyricsUndosPos();
            if (lyricsUndosPos > 0) {
                lyricsUndosPos = lyricsUndosPos - 1;
                mainActivityInterface.getTempSong().setLyricsUndosPos(lyricsUndosPos);
                addUndoStep = false;
                myView.lyrics.setText(mainActivityInterface.getTempSong().getLyricsUndos().get(lyricsUndosPos));
                int cursorPos = mainActivityInterface.getTempSong().getLyricsUndoCursorPos().get(lyricsUndosPos, 0);
                if (cursorPos >= 0 && cursorPos < myView.lyrics.getText().length()) {
                    myView.lyrics.setSelection(cursorPos);
                }
            }
            validUndoRedo(lyricsUndosPos);
        }
    }
    private void redoLyrics() {
        // If we can go forward, redo the changes
        if (mainActivityInterface.getTempSong().getLyricsUndoCursorPos()!=null) {
            int lyricsUndosPos = mainActivityInterface.getTempSong().getLyricsUndosPos();
            if (lyricsUndosPos < mainActivityInterface.getTempSong().getLyricsUndos().size() - 1) {
                lyricsUndosPos = lyricsUndosPos + 1;
                addUndoStep = false;
                mainActivityInterface.getTempSong().setLyricsUndosPos(lyricsUndosPos);
                myView.lyrics.setText(mainActivityInterface.getTempSong().getLyricsUndos().get(lyricsUndosPos));
                int cursorPos = mainActivityInterface.getTempSong().getLyricsUndoCursorPos().get(lyricsUndosPos, 0);
                if (cursorPos >= 0 && cursorPos < myView.lyrics.getText().length()) {
                    myView.lyrics.setSelection(cursorPos);
                }
            }
            validUndoRedo(lyricsUndosPos);
        }
    }
    private void validUndoRedo(int currentPosition) {
        // Enable/disable the undo button
        mainActivityInterface.getMainHandler().post(() -> {
            if (myView!=null) {
                boolean undoValid = currentPosition>0;
                myView.undoButton.setEnabled(undoValid);

                if (undoValid) {
                    myView.undoButton.setVisibility(View.VISIBLE);
                } else {
                    myView.undoButton.setVisibility(View.INVISIBLE);
                }

                // Enable/disable the redo button
                boolean redoValid = currentPosition<mainActivityInterface.getTempSong().getLyricsUndos().size()-1;
                myView.redoButton.setEnabled(redoValid);
                if (redoValid) {
                    myView.redoButton.setVisibility(View.VISIBLE);
                } else {
                    myView.redoButton.setVisibility(View.INVISIBLE);
                }
            }
        });
    }

    // The stuff below is called from the LyricsOptionsBottomSheet
    public float getEditTextSize() {
        return editTextSize;
    }
    public void setEditTextSize(float editTextSize) {
        this.editTextSize = editTextSize;
        myView.lyrics.setTextSize(editTextSize);
    }
    public void insertSection(String bitToAdd, int moveCursorBy) {
        try {
            // This comes from the bottom sheet
            // Try to get the current text position
            String text = myView.lyrics.getText().toString();
            if (text.length() >= cursorPos && cursorPos != -1) {
                if (bitToAdd.startsWith("__CHORD__")) {
                    bitToAdd = bitToAdd.replace("__CHORD__", "");
                    text = text.substring(0, cursorPos) + bitToAdd + "  " + text.substring(cursorPos);
                } else if (bitToAdd.equals("abcEditor")) {
                    ABCEditorBottomSheet abcEditorBottomSheet = new ABCEditorBottomSheet(EditSongFragmentLyrics.this,mainActivityInterface.getTempSong(),"inline");
                    abcEditorBottomSheet.show(mainActivityInterface.getMyFragmentManager(),"AbcEditor");
                } else {
                    if (bitToAdd.startsWith("[") && bitToAdd.endsWith("]")) {
                        bitToAdd = "\n" + bitToAdd;
                        moveCursorBy ++;
                    }
                    text = text.substring(0, cursorPos) + bitToAdd + text.substring(cursorPos);
                }
                myView.lyrics.setText(text);
            }

            // Setting the position should open the keyboard
            myView.lyrics.requestFocus();
            // Also do this in 1 second time to allow for keyboard opening
            int newPos = cursorPos + moveCursorBy;
            myView.lyrics.setSelection(newPos);
            mainActivityInterface.getMainHandler().postDelayed(() -> {
                if (myView!=null) {
                    myView.lyrics.setSelection(newPos);
                }
            }, 1000);

            mainActivityInterface.getWindowFlags().showKeyboard();
            //manualScrollTo();
        } catch (Exception e) {
            e.printStackTrace();
            mainActivityInterface.getStorageAccess().updateFileActivityLog(TAG+": \n"+e);
        }
    }

    public void transpose(String direction) {
        // If nothing is selected, we select the entire song
        int selectedStart = myView.lyrics.getSelectionStart();
        int selectedEnd = myView.lyrics.getSelectionEnd();
        String selectedText;
        String key = null;
        if (selectedStart >= 0 && selectedEnd > selectedStart) {
            selectedText = myView.lyrics.getText().toString().substring(selectedStart,selectedEnd);
        } else {
            selectedText = myView.lyrics.getText().toString();
        }
        if (selectedText.equals(myView.lyrics.getText().toString())) {
            // We are transposing everything, so we'll pass the key to update
            key = mainActivityInterface.getTempSong().getKey();
        }

        // Get a temp variable as we might need to tweak first
        // This keeps the original as we will replace that later
        String processedSelectedText = selectedText;

        // If we are editing as choPro, we need to convert to OpenSong first
        if (mainActivityInterface.getTempSong().getEditingAsChoPro()) {
            processedSelectedText = mainActivityInterface.getConvertChoPro().fromChordProToOpenSong(processedSelectedText);
        }

        // Transpose the OpenSong lyrics using a temp song that only has the important stuff
        Song transposeSong = new Song();
        transposeSong.setLyrics(processedSelectedText);
        transposeSong.setDetectedChordFormat(mainActivityInterface.getTempSong().getDetectedChordFormat());
        transposeSong.setDesiredChordFormat(mainActivityInterface.getTempSong().getDesiredChordFormat());
        transposeSong.setKey(key);
        transposeSong = mainActivityInterface.getTranspose().doTranspose(transposeSong,
                direction,1,1,1);

        processedSelectedText = transposeSong.getLyrics();

        // If we were using ChoPro, convert back
        if (mainActivityInterface.getTempSong().getEditingAsChoPro()) {
            processedSelectedText =  mainActivityInterface.getConvertChoPro().fromOpenSongToChordPro(
                    processedSelectedText);
        }

        // Now get the non selected text
        String textBeforeSelection = "", textAfterSelection = "";
        if (selectedStart>=0 && selectedEnd>selectedStart) {
            textBeforeSelection = myView.lyrics.getText().toString().substring(0,selectedStart);
        }
        if (selectedStart >= 0 && selectedEnd > selectedStart) {
            textAfterSelection = myView.lyrics.getText().toString().substring(selectedEnd,myView.lyrics.getText().length());
            selectedEnd = selectedStart + processedSelectedText.length();
        }

        String newText = textBeforeSelection + processedSelectedText + textAfterSelection;
        myView.lyrics.setText(newText);
        mainActivityInterface.getTempSong().setLyrics(newText);
        if (key!=null) {
            mainActivityInterface.getTempSong().setKey(transposeSong.getKey());
        }

        // Highlight the new text
        if (selectedStart>=0) {
            myView.lyrics.setSelection(selectedStart,selectedEnd);
        }

        addUndoStep = true;
    }

    public void copyChords() {
        // Break the song into sections for copying, not quite the same as used in ProcessSong
        String allLyrics = myView.lyrics.getText().toString();

        // If we are editing as choPro, we need to convert to OpenSong first
        if (mainActivityInterface.getTempSong().getEditingAsChoPro()) {
            allLyrics = mainActivityInterface.getConvertChoPro().fromChordProToOpenSong(allLyrics);
        }

        String splitIdentifier = "___SPLITHERE___";

        // Add the splitIdentifier to section headers
        allLyrics = allLyrics.replace(" \n[",splitIdentifier+"[");
        allLyrics = allLyrics.replace("\n[",splitIdentifier+"[");

        // Replace all double line breaks with split identifier
        allLyrics = allLyrics.replace("\n \n",splitIdentifier);
        allLyrics = allLyrics.replace("\n\n",splitIdentifier);

        // Now split the lyrics into sections
        String[] sections = allLyrics.split(splitIdentifier);

        if (sections.length>0) {
            // Now send to another bottom sheet for user choice
            LyricsChordCopyBottomSheet lyricsChordCopyBottomSheet = new LyricsChordCopyBottomSheet(this, sections);
            lyricsChordCopyBottomSheet.show(mainActivityInterface.getMyFragmentManager(), "LyricsChordCopyBottomSheet");
        }
    }

    public void doCopyChords(String oldText, String newText) {
        String textToAdjust = myView.lyrics.getText().toString();
        // If we are editing as choPro, we need to get as OpenSong format
        if (mainActivityInterface.getTempSong().getEditingAsChoPro()) {
            textToAdjust = mainActivityInterface.getConvertChoPro().fromChordProToOpenSong(textToAdjust);
        }

        // Do the changes
        textToAdjust = textToAdjust.replace(oldText.trim(),newText.trim());

        // If we are editing as choPro, we need to convert back
        if (mainActivityInterface.getTempSong().getEditingAsChoPro()) {
            textToAdjust = mainActivityInterface.getConvertChoPro().fromOpenSongToChordPro(textToAdjust);
        }

        myView.lyrics.setText(textToAdjust);
    }

    public void convertToOpenSong() {
        // Get the lyrics converted
        String lyrics = mainActivityInterface.getConvertChoPro().fromChordProToOpenSong(mainActivityInterface.getTempSong().getLyrics());
        // Set them into the edit box - don't include an undo/redo step, so pretend we're carrying this out
        addUndoStep = false;
        myView.lyrics.setText(lyrics);
    }
    public void convertToChoPro() {
        // Get the lyrics converted
        String lyrics = mainActivityInterface.getConvertChoPro().fromOpenSongToChordPro(mainActivityInterface.getTempSong().getLyrics());
        // Set them into the edit box - don't include an undo/redo step, so pretend we're carrying this out
        addUndoStep = false;
        myView.lyrics.setText(lyrics);
    }

    public void autoFix() {
        String fixedlyrics;
        if (mainActivityInterface.getTempSong().getEditingAsChoPro()) {
            fixedlyrics = mainActivityInterface.getConvertChoPro().fromChordProToOpenSong(mainActivityInterface.getTempSong().getLyrics());
        } else {
            fixedlyrics = mainActivityInterface.getTempSong().getLyrics();
        }

        // Use the text conversion to fix
        fixedlyrics = mainActivityInterface.getConvertTextSong().convertText(fixedlyrics);

        // Put back (includes undo step)
        if (mainActivityInterface.getTempSong().getEditingAsChoPro()) {
            fixedlyrics = mainActivityInterface.getConvertChoPro().fromOpenSongToChordPro(fixedlyrics);
        }
        myView.lyrics.setText(fixedlyrics);
        mainActivityInterface.getShowToast().doIt(success_string);
    }

    public void insertInlineAbc(String abc) {
        // Need to convert to inline abc
        abc = ";#:" + abc.replace("\n","\\n");
        // Insert a new line and then the text
        if (cursorPos<0 || cursorPos>myView.lyrics.getText().length()) {
            cursorPos = 0;
        }

        String before = myView.lyrics.getText().toString().substring(0,cursorPos);
        String after = myView.lyrics.getText().toString().substring(cursorPos);
        String newText = before + "\n" + abc + "\n" + after;
        myView.lyrics.setText(newText);
    }

    public void findNext(String what, boolean matchCase) {
        if (myView!=null) {
            int index =myView.lyrics.findNext(what, matchCase, true);
            if (index == -1) {
                mainActivityInterface.getShowToast().doIt(not_found_string);
            }
        }
    }

    public void replaceText(String what, String with, boolean matchCase) {
        if (myView!=null) {
            boolean replaced = myView.lyrics.replaceCurrent(what, with, matchCase);
            if (!replaced) {
                mainActivityInterface.getShowToast().doIt(not_found_string);
            }
        }
    }

    public void replaceAll(String what, String with, boolean matchCase) {
        if (myView!=null) {
            int count = myView.lyrics.replaceAll(what, with, matchCase);
            mainActivityInterface.getShowToast().doIt(count + " " + replacements_made_string);
        }
    }

    public String getSelectedText() {
        if (myView!=null) {
            int start = myView.lyrics.getSelectionStart();
            int end = myView.lyrics.getSelectionEnd();
            Log.d(TAG,"start:"+start+"  end:"+end);
            if (end > start && start > -1) {
                return myView.lyrics.getText().toString().substring(start, end);
            }
        }
        return "";
    }
    public void commitPendingLyrics() {
        if (handler != null && runnable != null) {
            handler.removeCallbacks(runnable);
        }
        if (myView != null && myView.lyrics != null && myView.lyrics.getText() != null
                && mainActivityInterface != null && mainActivityInterface.getTempSong() != null) {
            mainActivityInterface.getTempSong().setLyrics(myView.lyrics.getText().toString());
        }
    }

    @Override
    public void onDetach() {
        super.onDetach();
        myView = null;
        mainActivityInterface = null;
        editSongFragmentInterface = null;
        textWatcher = null;
    }
}
