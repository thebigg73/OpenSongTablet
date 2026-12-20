package com.garethevans.church.opensongtablet.customviews;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.os.Build;
import android.util.AttributeSet;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RelativeLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.garethevans.church.opensongtablet.setmenu.SetItemInfo;

import java.util.List;

// All calls to the inline set notify commands come from the SetAdapter.class
// These are carried out after fixing the main set menu

public class InlineSetList extends RecyclerView {

    // The inline set pulls all its values from the currentSet object

    private int width = 0;
    private boolean showInline, showInlinePresenter, forceReload;
    @SuppressWarnings({"unused","FieldCanBeLocal"})
    private final String TAG = "InlineSetList";
    private String mode_presenter_string="";
    private InlineSetListAdapter inlineSetListAdapter;
    private MainActivityInterface mainActivityInterface;
    private final LinearLayoutManager llm;
    private float textSize = 12;
    private boolean useTitle = true, reloadSong = false, toggling = false, manualCue = false;
    private int lastManualCuePosition = -1;
    private final String highlightItem = "highlightItem", updateNumber = "updateNumber";
    private String no_set_string;
    private String divider_string;
    private String longPressAction = "scroll";
    public InlineSetList(@NonNull Context context) {
        super(context);
        llm = new LinearLayoutManager(context);
        setLayoutManager(llm);
        setItemAnimator(null);
    }

    public InlineSetList(@NonNull Context context, @Nullable @org.jetbrains.annotations.Nullable AttributeSet attrs) {
        super(context, attrs);
        llm = new LinearLayoutManager(context);
        setLayoutManager(llm);
        setItemAnimator(null);
    }

    // Get the user preferences and set up the adapter
    public void initialisePreferences(Context c, MainActivityInterface mainActivityInterface) {
        this.mainActivityInterface = mainActivityInterface;
        showInline = mainActivityInterface.getPreferences().getMyPreferenceBoolean("inlineSet", false);
        int screenWidth = mainActivityInterface.getDisplayMetrics()[0];
        width = (int) (mainActivityInterface.getPreferences().getMyPreferenceFloat("inlineSetWidth", 0.20f) * screenWidth);
        adjustTextSize();
        showInlinePresenter = mainActivityInterface.getPreferences().getMyPreferenceBoolean("inlineSetPresenter", true);
        inlineSetListAdapter = new InlineSetListAdapter();
        setAdapter(inlineSetListAdapter);
        longPressAction = mainActivityInterface.getPreferences().getMyPreferenceString("inlineSetLongPress","scroll");
        setVisibility(View.GONE);
        mode_presenter_string = c.getString(R.string.mode_presenter);
        no_set_string = c.getString(R.string.set_is_empty);
        useTitle = mainActivityInterface.getPreferences().getMyPreferenceBoolean("songMenuSortTitles",true);
        divider_string = c.getString(R.string.divider);
    }

    // Change the preference to use the inlineSet
    public void setInlineSet(boolean showInline) {
        this.showInline = showInline;
        if (mainActivityInterface!=null) {
            mainActivityInterface.getPreferences().setMyPreferenceBoolean("inlineSet", showInline);
            if (showInline && mainActivityInterface.getCurrentSet().getCurrentSetSize() <= 0) {
                mainActivityInterface.getShowToast().doIt(no_set_string);
            }
            mainActivityInterface.getMainHandler().postDelayed(() -> {
                toggling = true;
                reloadSong = false;
                forceReload = false;
                checkVisibility();
                mainActivityInterface.getMainHandler().post(() -> setVisibility(showInline ? View.VISIBLE : View.GONE));
            }, 1000);
        }
    }

    // Adjust the inline text size
    private void adjustTextSize() {
        // Base the text size on the width of the inline set
        // Minimum size is 12, Maximum is 20
        if (mainActivityInterface!=null) {

            if (mainActivityInterface.getMode().equals(mode_presenter_string)) {
                textSize = mainActivityInterface.getPreferences().getMyPreferenceFloat("inlineSetTextSizePresenter", 12f);
            } else {
                textSize = mainActivityInterface.getPreferences().getMyPreferenceFloat("inlineSetTextSize", 12f);
            }
        }
    }

    // Set if we are using titles or filenames
    public void setUseTitle(boolean useTitle) {
        this.useTitle = useTitle;
    }


    // Check the user preferences and mode for inline set display
    private boolean needInline() {
        if (getContext()!=null && mainActivityInterface!=null) {
            return (!mainActivityInterface.getMode().equals(mode_presenter_string) && showInline) ||
                    (mainActivityInterface.getMode().equals(mode_presenter_string) && showInlinePresenter);
        } else {
            return false;
        }
    }

    // If we rotate the device, the inline set needs redrawn to calculate the sixe
    public void orientationChanged(int orientation) {
        if (mainActivityInterface!=null) {
            int[] metrics = mainActivityInterface.getDisplayMetrics();
            int portraitWidth = Math.min(metrics[0], metrics[1]);
            int landscapeWidth = Math.max(metrics[0], metrics[1]);
            if (orientation == Configuration.ORIENTATION_PORTRAIT) {
                width = (int) (mainActivityInterface.getPreferences().getMyPreferenceFloat("inlineSetWidth", 0.2f) * portraitWidth);
            } else {
                width = (int) (mainActivityInterface.getPreferences().getMyPreferenceFloat("inlineSetWidth", 0.2f) * landscapeWidth);
            }
            checkVisibility();
        }
    }


    // Scroll to an item
    private void scrollToItem(int position) {
        if (mainActivityInterface!=null) {
            this.post(() -> {
                // 1. Get the first and last fully or partially visible item positions
                int firstVisible = llm.findFirstVisibleItemPosition();
                int lastVisible = llm.findLastVisibleItemPosition();

                boolean notVisible = position<firstVisible || position>lastVisible;

                if (position > -1 && notVisible &&
                        position < mainActivityInterface.getCurrentSet().getCurrentSetSize()) {
                    // Scroll to that item
                    llm.scrollToPositionWithOffset(position, 0);
                } else if (position == -1 &&
                        mainActivityInterface.getCurrentSet().getCurrentSetSize() > 0) {
                    // Scroll to the top
                    llm.scrollToPositionWithOffset(0, 0);
                }
            });
        }
    }

    // Get the inline set width (or 0 if no set required)
    public int getInlineSetWidth() {
        if (showInline && mainActivityInterface!=null && mainActivityInterface.getCurrentSet().getCurrentSetSize() > 0) {
            return width;
        } else {
            return 0;
        }
    }


    // From the page button (show or hide)
    public void toggleInlineSet() {
        // Change the current value and save
        toggling = true;
        setInlineSet(!showInline);
        if (mainActivityInterface!=null) {
            mainActivityInterface.getMainHandler().postDelayed(() -> {
                toggling = true;
                reloadSong = true;
                forceReload = true;
                checkVisibility();
            }, 500);
        }
    }

    // Check if the inline set is required (Visible) or not (Gone)
    public void checkVisibility() {
        // Check if a reload is required
        // Do this check after a delay (allow the view to be drawn)
        if (mainActivityInterface!=null) {
            mainActivityInterface.getMainHandler().postDelayed(() -> {
                checkReload();
                if (toggling) {
                    reloadSong = true;
                    toggling = false;
                }

                // Load the song if the song view is wider or narrower than it should be
                int screenWidth = mainActivityInterface.getDisplayMetrics()[0];
                int songWidth = mainActivityInterface.getSongWidth();

                boolean wrongSize = songWidth != 0 && screenWidth - songWidth - width != 0;

                if ((reloadSong && wrongSize) || forceReload) {
                    if (mainActivityInterface.getCurrentSet().getIndexSongInSet() == -1) {
                        // Load the song
                        mainActivityInterface.doSongLoad(mainActivityInterface.getSong().getFolder(),
                                mainActivityInterface.getSong().getFilename(), false);
                    } else {
                        // Load from the set
                        mainActivityInterface.loadSongFromSet(mainActivityInterface.getCurrentSet().getIndexSongInSet());
                    }
                    mainActivityInterface.getMainHandler().postDelayed(() -> forceReload = false, 1000);
                }
                reloadSong = false;
            }, 100);
        }
    }

    // Check if we are forcing reload, otherwise the same song won't load again
    public boolean getForceReload() {
        if (forceReload) {
            // Now we have checked, remove it
            forceReload = false;
            return true;
        } else {
            return false;
        }
    }
    public void setForceReload(boolean forceReload) {
        this.forceReload = forceReload;
    }

    // Will reload be required?
    public void checkReload() {
        reloadSong = false;
        if (mainActivityInterface!=null) {
            if (mainActivityInterface.getCurrentSet().getCurrentSetSize() > 0 && needInline()) {
                if (getVisibility() == View.GONE) {
                    // This will require a reload of the song to resize it
                    reloadSong = true;
                    mainActivityInterface.getMainHandler().post(() -> {
                        ViewGroup.LayoutParams lp = getLayoutParams();
                        lp.width = width;
                        setLayoutParams(lp);
                        setVisibility(View.VISIBLE);
                        setLayoutParams(lp);
                    });
                }
            } else if (mainActivityInterface.getCurrentSet().getCurrentSetSize() == 0) {
                if (getVisibility() == View.VISIBLE) {
                    // This will require a reload of the song to resize it
                    reloadSong = true;
                    mainActivityInterface.getMainHandler().post(() -> setVisibility(View.GONE));
                }
            }
        }
    }

    // Called when we need to clear/reset the inline set
    public void notifyToClearInlineSet(int from, int count) {
        if (mainActivityInterface!=null) {
            if (inlineSetListAdapter != null) {
                mainActivityInterface.getMainHandler().post(() -> inlineSetListAdapter.notifyItemRangeRemoved(from, count));
            }
            checkVisibility();
        }
    }

    // Called when the set has been parsed (might be empty)
    public void notifyToInsertAllInlineSet() {
        if (mainActivityInterface!=null) {
            if (inlineSetListAdapter != null && mainActivityInterface.getCurrentSet().getCurrentSetSize() > 0) {
                mainActivityInterface.getMainHandler().post(() -> inlineSetListAdapter.notifyItemRangeInserted(0, mainActivityInterface.getCurrentSet().getCurrentSetSize()));
            }
            checkVisibility();
        }
    }

    // Refresh the entire set
    public void notifyInlineSetUpdated() {
        if (mainActivityInterface!=null) {
            mainActivityInterface.getMainHandler().post(() -> inlineSetListAdapter.notifyItemRangeChanged(0, mainActivityInterface.getCurrentSet().getCurrentSetSize()));
        }
    }

    // Insert a value at the end of the set
    public void notifyInlineSetInserted() {
        if (mainActivityInterface!=null) {
            if (mainActivityInterface.getCurrentSet().getCurrentSetSize() > 0) {
                mainActivityInterface.getMainHandler().post(() -> inlineSetListAdapter.notifyItemInserted(mainActivityInterface.getCurrentSet().getCurrentSetSize() - 1));
            }
            checkVisibility();
        }
    }

    // Add an item at a specific location (restoring previously deleted)
    public void notifyInlineSetInserted(int position) {
        if (mainActivityInterface!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                // Notify this item
                inlineSetListAdapter.notifyItemInserted(position);
                // Update the items after this as they need renumbered
                inlineSetListAdapter.notifyItemRangeChanged(position, mainActivityInterface.getCurrentSet().getCurrentSetSize(), new String[]{updateNumber});
            });
            checkVisibility();
        }
    }
    @SuppressLint("NotifyDataSetChanged")
    public void notifyInlineSetCueItem() {
        if (mainActivityInterface!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                if (inlineSetListAdapter!=null) {
                    inlineSetListAdapter.notifyDataSetChanged();
                }
            });
            checkVisibility();
        }
    }

    // Remove an item at a specific location
    public void notifyInlineSetRemoved(int position) {
        if (mainActivityInterface!=null) {
            if (mainActivityInterface.getCurrentSet().getCurrentSetSize() > position) {
                mainActivityInterface.getMainHandler().post(() -> {
                    // Notify the item that was removed
                    inlineSetListAdapter.notifyItemRemoved(position);
                    // Update the items after this
                    inlineSetListAdapter.notifyItemRangeChanged(position, mainActivityInterface.getCurrentSet().getCurrentSetSize(), new String[]{updateNumber});
                });
            }
            checkVisibility();
        }
    }

    // Swap the position of an item
    public void notifyInlineSetMove(int from, int to) {
        if (mainActivityInterface!=null) {
            mainActivityInterface.getMainHandler().post(() -> {
                inlineSetListAdapter.notifyItemMoved(from, to);
                // Update the numbers
                inlineSetListAdapter.notifyItemChanged(from, updateNumber);
                inlineSetListAdapter.notifyItemChanged(to, updateNumber);
            });
            checkVisibility();
        }
    }

    // Change an item
    public void notifyInlineSetChanged(int position) {
        if (mainActivityInterface!=null) {
            mainActivityInterface.getMainHandler().post(() -> inlineSetListAdapter.notifyItemChanged(position, updateNumber));
        }
    }
    // Update a range of items
    public void notifyInlineSetRangeChanged(int from, int count) {
        if (inlineSetListAdapter!=null && mainActivityInterface!=null) {
            mainActivityInterface.getMainHandler().post(() -> inlineSetListAdapter.notifyItemRangeChanged(from,count));
        }
    }
    // Check the the highlighting of set item (index of song in set and the previously selected item)
    public void notifyInlineSetHighlight() {
        if (inlineSetListAdapter != null && mainActivityInterface != null) {
            mainActivityInterface.getMainHandler().post(() -> {
                int count = inlineSetListAdapter.getItemCount();
                if (count > 0) {
                    inlineSetListAdapter.notifyItemRangeChanged(0, count, highlightItem);
                }
                checkVisibility();
            });
        }
    }
    // Scroll to the item (called after loading)
    public void notifyInlineSetScrollToItem() {
        if (mainActivityInterface != null) {
            scrollToItem(mainActivityInterface.getCurrentSet().getIndexSongInSet());
        }
    }



    // The adapter class that draws the inline set
    private class InlineSetListAdapter extends RecyclerView.Adapter<InlineSetItemViewHolder> {

        @Override
        public int getItemCount() {
            if (mainActivityInterface!=null) {
                return mainActivityInterface.getCurrentSet().getCurrentSetSize();
            } else {
                return 0;
            }
        }

        @Override
        public void onBindViewHolder(@NonNull InlineSetItemViewHolder holder, int position, @NonNull List<Object> payloads) {
            position = holder.getAbsoluteAdapterPosition();
            if (mainActivityInterface!=null) {
                if (payloads.isEmpty()) {
                    super.onBindViewHolder(holder, position, payloads);
                } else {
                    // Compare each Object in the payloads to the PAYLOAD you provided to notifyItemChanged
                    for (Object payload : payloads) {
                        int textColor = mainActivityInterface.getMyThemeColors().getColorOnSurface();

                        if (payload.equals(updateNumber)) {
                            SetItemInfo si = mainActivityInterface.getCurrentSet().getSetItemInfo(position);
                            si.songitem = position + 1;

                            String textsn = si.songtitle;
                            String textfn = si.songfilename;

                            // If this is a variation, we can prettify the output (remove the reference to the original folder)
                            if (mainActivityInterface.getVariations().getIsNormalOrKeyVariation(si.songfolder, si.songfilename)) {
                                textfn = "*" + textfn.substring(textfn.lastIndexOf("_")).replace("_", "");
                                textsn = textfn;
                            }

                            textsn = (position + 1) + ". " + textsn;
                            textfn = (position + 1) + ". " + textfn;

                            if (si.songkey != null && !si.songkey.isEmpty()) {
                                textsn = textsn + " (" + si.songkey + ")";
                                textfn = textfn + " (" + si.songkey + ")";
                            }

                            String songCapo = si.songcapo;
                            if (songCapo !=null && !songCapo.isEmpty()) {
                                songCapo = songCapo.replaceAll("\\D", "");
                                String capoKey = "";
                                if (!songCapo.isEmpty()) {
                                    int capoInt = Integer.parseInt(songCapo);
                                    if (si.songkey != null && !si.songkey.isEmpty()) {
                                        capoKey = " (" + mainActivityInterface.getTranspose().numberToKey(
                                                mainActivityInterface.getTranspose().transposeNumber(
                                                        mainActivityInterface.getTranspose().keyToNumber(si.songkey), "-1", capoInt) + ")");
                                    }
                                    textsn = textsn + " [" + songCapo + capoKey + "]";
                                    textfn = textfn + " [" + songCapo + capoKey + "]";
                                }
                            }

                            if (si.songfolder.equals(mainActivityInterface.getSetActions().getDividerIdentifier()) ||
                                    si.songfolder.contains("**Divider") ||
                                    si.songfolder.contains("**"+divider_string)) {
                                textColor = mainActivityInterface.getMyThemeColors().getHintTextColor();
                                holder.vSongTitle.setText(textsn);
                                holder.vSongFilename.setText(textfn);
                                setColor(holder,mainActivityInterface.getMyThemeColors().getSetBackgroundColor());
                            } else {
                                holder.vSongTitle.setText(textsn);
                                holder.vSongFilename.setText(textfn);
                            }
                        }


                        if (payload.equals(highlightItem) || payload.equals(updateNumber)) {
                            // We want to update the highlight colour to on/off
                            String songfolder = mainActivityInterface.getCurrentSet().getSetItemInfo(position).songfolder;
                            if (position == mainActivityInterface.getCurrentSet().getIndexSongInSet()) {
                                setColor(holder, mainActivityInterface.getMyThemeColors().getSetActiveColor());
                            } else if (songfolder.equals(mainActivityInterface.getSetActions().getDividerIdentifier()) ||
                                songfolder.contains("**Divider") ||
                                songfolder.contains("**"+divider_string)) {
                                setColor(holder, mainActivityInterface.getMyThemeColors().getSetBackgroundColor());
                            } else {
                                setColor(holder, mainActivityInterface.getMyThemeColors().getSetInactiveColor());
                            }
                        }

                        holder.vSongFilename.setTextColor(textColor);
                        holder.vSongTitle.setTextColor(textColor);
                    }
                }
            }
        }

        private void setColor(InlineSetItemViewHolder holder, int cardColor) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                holder.cardView.setCardBackgroundColor(cardColor);
                holder.cardView.setCardBackgroundColor(new ColorStateList(
                        new int[][]{new int[0]},
                        new int[]{cardColor}
                ));
            } else {
                holder.cardView.setBackgroundColor(cardColor);
            }
        }

        @Override
        public void onBindViewHolder(@NonNull InlineSetItemViewHolder setitemViewHolder, int position) {
            if (mainActivityInterface != null) {
                position = setitemViewHolder.getAbsoluteAdapterPosition();
                int textColor = mainActivityInterface.getMyThemeColors().getColorOnSurface();

                SetItemInfo si = mainActivityInterface.getCurrentSet().getSetItemInfo(position);
                if (position == mainActivityInterface.getCurrentSet().getIndexSongInSet()) {
                    setColor(setitemViewHolder, mainActivityInterface.getMyThemeColors().getSetActiveColor());
                } else {
                    setColor(setitemViewHolder, mainActivityInterface.getMyThemeColors().getSetInactiveColor());
                }

                si.songitem = position + 1;

                String textsn = si.songtitle;
                String textfn = si.songfilename;

                // If this is a variation, we can prettify the output (remove the reference to the original folder)
                if (mainActivityInterface.getVariations().getIsNormalOrKeyVariation(si.songfolder, si.songfilename)) {
                    textfn = "*" + textfn.substring(textfn.lastIndexOf("_")).replace("_", "");
                    textsn = textfn;
                }

                textsn = (position + 1) + ". " + textsn;
                textfn = (position + 1) + ". " + textfn;

                if (si.songkey != null && !si.songkey.isEmpty()) {
                    textsn = textsn + " (" + si.songkey + ")";
                    textfn = textfn + " (" + si.songkey + ")";
                }

                String songCapo = si.songcapo;
                if (songCapo !=null && !songCapo.isEmpty()) {
                    songCapo = songCapo.replaceAll("\\D", "");
                    String capoKey = "";
                    if (!songCapo.isEmpty()) {
                        int capoInt = Integer.parseInt(songCapo);
                        if (si.songkey != null && !si.songkey.isEmpty()) {
                            capoKey = " (" + mainActivityInterface.getTranspose().numberToKey(
                                    mainActivityInterface.getTranspose().transposeNumber(
                                            mainActivityInterface.getTranspose().keyToNumber(si.songkey), "-1", capoInt) + ")");
                        }
                        textsn = textsn + " [" + songCapo + capoKey + "]";
                        textfn = textfn + " [" + songCapo + capoKey + "]";
                    }
                }

                setitemViewHolder.vSongTitle.setTextSize(textSize);
                setitemViewHolder.vSongFilename.setTextSize(textSize);
                setitemViewHolder.vSongTitle.setVisibility(useTitle ? View.VISIBLE : View.GONE);
                setitemViewHolder.vSongFilename.setVisibility(useTitle ? View.GONE : View.VISIBLE);

                if (si.songfolder.contains(mainActivityInterface.getSetActions().getDividerIdentifier()) ||
                        si.songfolder.contains("**Divider") ||
                        si.songfolder.contains("**"+divider_string)) {
                    textColor = mainActivityInterface.getMyThemeColors().getHintTextColor();
                    setitemViewHolder.vSongTitle.setText(textfn);
                    setitemViewHolder.vSongFilename.setText(textsn);
                    setColor(setitemViewHolder,mainActivityInterface.getMyThemeColors().getSetBackgroundColor());

                } else {
                    setitemViewHolder.vSongTitle.setText(textsn);
                    setitemViewHolder.vSongFilename.setText(textfn);

                    int finalPosition = position;
                    setitemViewHolder.cardView.setOnClickListener((view) -> {
                        if (mainActivityInterface != null) {
                            int clickedPosition = setitemViewHolder.getAbsoluteAdapterPosition();
                            if (clickedPosition != RecyclerView.NO_POSITION &&
                                    clickedPosition < mainActivityInterface.getCurrentSet().getCurrentSetSize()) {
                                mainActivityInterface.loadSongFromSet(clickedPosition);
                            }
                        }
                    });
                }
                setitemViewHolder.cardView.setOnLongClickListener(v1 -> {
                    if (mainActivityInterface != null) {
                        if (longPressAction.equals("scroll")) {
                            scrollToItem(mainActivityInterface.getCurrentSet().getIndexSongInSet());
                        } else if (longPressAction.equals("cue")) {
                            int pos = setitemViewHolder.getAbsoluteAdapterPosition();
                            int currentIndex = mainActivityInterface.getCurrentSet().getIndexSongInSet();
                            int size = mainActivityInterface.getCurrentSet().getCurrentSetSize();
                            if (pos == RecyclerView.NO_POSITION || currentIndex < 0 || pos >= size || pos == currentIndex) {
                                return true;
                            }
                            try {
                                int desiredSlot = (!manualCue || lastManualCuePosition <= currentIndex)
                                        ? currentIndex + 1
                                        : lastManualCuePosition + 1;
                                desiredSlot = Math.min(desiredSlot, size);

                                if (pos == desiredSlot - 1 && !manualCue) {
                                    return true;
                                }

                                int insertAtIndex = (pos < desiredSlot) ? desiredSlot - 1 : desiredSlot;
                                insertAtIndex = Math.max(0, Math.min(insertAtIndex, size - 1));

                                int effectiveCurrentIndex = (pos < currentIndex) ? currentIndex - 1 : currentIndex;

                                mainActivityInterface.getCurrentSet().movePosition(pos, insertAtIndex);
                                mainActivityInterface.getSetMenuFragment().notifyItemCueNext();

                                manualCue = true;
                                int landedIndex = Math.max(effectiveCurrentIndex + 1, insertAtIndex);
                                updateLastManualCuePosition(landedIndex);
                                scrollToItem(landedIndex);
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }
                    }
                    return true;
                });

                setitemViewHolder.vSongFilename.setTextColor(textColor);
                setitemViewHolder.vSongTitle.setTextColor(textColor);
            }
        }

        @NonNull
        @Override
        public InlineSetItemViewHolder onCreateViewHolder(ViewGroup viewGroup, int i) {
            View itemView = LayoutInflater.
                    from(viewGroup.getContext()).
                    inflate(R.layout.view_set_item, viewGroup, false);

            return new InlineSetItemViewHolder(itemView);
        }

    }

    private class InlineSetItemViewHolder extends RecyclerView.ViewHolder {

        final MyMaterialSimpleTextView vItem;
        final MyMaterialSimpleTextView vSongTitle;
        final MyMaterialSimpleTextView vSongFilename;
        final MyMaterialSimpleTextView vSongFolder;
        final RelativeLayout vCard;
        final CardView cardView;

        private InlineSetItemViewHolder(View v) {
            super(v);
            cardView = v.findViewById(R.id.card_view);
            vCard = v.findViewById(R.id.cardview_layout);
            vItem = v.findViewById(R.id.cardview_item);
            vItem.setVisibility(View.GONE);
            vSongTitle = v.findViewById(R.id.cardview_songtitle);
            vSongTitle.setTextSize(textSize);
            vSongFilename = v.findViewById(R.id.cardview_songfilename);
            vSongFilename.setTextSize(textSize);
            vSongFolder = v.findViewById(R.id.cardview_folder);
            vSongFolder.setVisibility(View.GONE);
        }
    }

    // After we load a song from the set, we reset the manualPrime tag to false
    // We also reset the lastManualPrimePosition back to the currentIndex + 1;
    // This is called after loading from set
    public void resetManualCue() {
        manualCue = false;
        if (mainActivityInterface != null) {
            int size = mainActivityInterface.getCurrentSet().getCurrentSetSize();
            int currentIndex = mainActivityInterface.getCurrentSet().getIndexSongInSet();
            lastManualCuePosition = (currentIndex >= 0 && size > 0)
                    ? Math.min(currentIndex + 1, size - 1)
                    : -1;
        } else {
            lastManualCuePosition = -1;
        }
    }

    private void updateLastManualCuePosition(int lastManualCuePosition) {
        this.lastManualCuePosition = lastManualCuePosition;
    }

}
