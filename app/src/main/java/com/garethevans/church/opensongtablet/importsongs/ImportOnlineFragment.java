package com.garethevans.church.opensongtablet.importsongs;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.ExposedDropDownArrayAdapter;
import com.garethevans.church.opensongtablet.databinding.SettingsImportOnlineBinding;
import com.garethevans.church.opensongtablet.drummer.DrumCalculations;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.garethevans.church.opensongtablet.interfaces.SongProvider;
import com.garethevans.church.opensongtablet.preferences.AreYouSureBottomSheet;
import com.garethevans.church.opensongtablet.screensetup.ThemeKeeper;
import com.garethevans.church.opensongtablet.songprocessing.Song;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.UUID;

public class ImportOnlineFragment extends Fragment {

    private MainActivityInterface mainActivityInterface;
    private SettingsImportOnlineBinding myView;
    private ClipboardManager clipboardManager;
    private ClipboardManager.OnPrimaryClipChangedListener clipboardManagerListener;
    private final String TAG = "ImportOnline";
    private String clipboardText = "";
    private ActivityResultLauncher<Intent> activityResultLauncher;
    private final String[] sources = new String[]{"UltimateGuitar", "Chordie", "SongSelect",
            "WorshipTogether", "UkuTabs", "HolyChords", "La Boîte à chansons", "eChords",
            "GuitarTabs","Google", "DuckDuckGo"};
    private final String[] address = new String[]{"https://www.ultimate-guitar.com/search.php?type=300&search_type=title&value=",
            "https://www.chordie.com/results.php?q=", "https://songselect.ccli.com/search/results?search=",
            "https://www.worshiptogether.com/search-results/#?cludoquery=", "https://ukutabs.com/?s=",
            "https://holychords.pro/search?name=", "https://www.boiteachansons.net/recherche/",
            "https://www.e-chords.com/search-all/","https://www.guitartabs.cc/search.php?tabtype=any&song=",
            "https://www.google.com/search?q=", "https://duckduckgo.com/?va=n&t=hv&q="};
    private String webSearchFull, webAddressFinal, source, webString, userAgentDefault, userAgentDesktop,
            import_basic_string="", online_string="", website_song_online_string="", unknown_string="",
            text_extract_check_string="", text_extract_website_string="", mainfoldername_string="",
            success_string="", error_string="", overwrite_string="", song_name_already_taken_string="",
            not_connected_string="";
    private Song newSong;
    private UltimateGuitar ultimateGuitar;
    private Chordie chordie;
    private SongSelect songSelect;
    private WorshipTogether worshipTogether;
    private UkuTabs ukuTabs;
    private HolyChords holyChords;
    private Boiteachansons boiteachansons;
    private EChords eChords;
    private GuitarTabs guitarTabs;
    private Chordinator chordinator;
    private WebView webView;
    private String webAddress;
    private String songSelectAutoDownload;
    private Uri downloadUri;
    private String downloadFilename;
    private boolean webViewDesktop, inlineSearch;
    private final String[] validFiles = new String[] {"text/plain","image/*","text/xml","application/xml","application/pdf","application/octet-stream","application/vnd.openxmlformats-officedocument.wordprocessingml.document"};
    private PreviewPopUp previewPopUp = null;

    // For the new inline search feature
    private SongMatchAdapter adapter;

    // Remember the mode before WebView creation
    private int currentMode;

    @Override
    public void onResume() {
        super.onResume();
        mainActivityInterface.updateToolbar(import_basic_string + " " + online_string);
        mainActivityInterface.updateToolbarHelp(webAddress);
        currentMode = AppCompatDelegate.getDefaultNightMode();
        AppCompatDelegate.setDefaultNightMode(currentMode);
        Log.d(TAG,"onResume() currentMode:"+currentMode);
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mainActivityInterface = (MainActivityInterface) context;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        myView = SettingsImportOnlineBinding.inflate(inflater, container, false);

        // Tint the progressBar as the secondary color
        mainActivityInterface.getMyThemeColors().tintProgressBar(myView.progressBar);

        prepareStrings();

        webAddress = website_song_online_string;

        // Setup launcher
        setupLauncher();

        // Setup helper
        setupHelpers();

        // Setup views
        setupViews();

        // Listeners
        setupListeners();

        return myView.getRoot();
    }

    private void prepareStrings() {
        if (getContext()!=null) {
            import_basic_string = getString(R.string.import_basic);
            online_string = getString(R.string.online);
            website_song_online_string = getString(R.string.website_song_online);
            text_extract_check_string = getString(R.string.text_extract_check);
            text_extract_website_string = getString(R.string.text_extract_website);
            mainfoldername_string = getString(R.string.mainfoldername);
            success_string = getString(R.string.success);
            error_string = getString(R.string.error);
            overwrite_string = getString(R.string.overwrite);
            song_name_already_taken_string = getString(R.string.song_name_already_taken);
            unknown_string = getString(R.string.unknown);
            not_connected_string = getString(R.string.requires_internet);
        }
    }

    private void setupHelpers() {
        if (getContext() != null) {
            ultimateGuitar = new UltimateGuitar(getContext());
            guitarTabs = new GuitarTabs(getContext());
        }
        newSong = new Song();
        worshipTogether = new WorshipTogether();
        chordie = new Chordie();
        songSelect = new SongSelect(mainActivityInterface);
        ukuTabs = new UkuTabs();
        holyChords = new HolyChords();
        boiteachansons = new Boiteachansons();
        eChords = new EChords();
        chordinator = new Chordinator();
        guitarTabs = new GuitarTabs(getContext());
    }

    private void setupViews() {
        webView = myView.webView;
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            WebSettingsCompat.setForceDark(webView.getSettings(), WebSettingsCompat.FORCE_DARK_ON);
        }
        myView.searchLayout.setVisibility(View.VISIBLE);
        myView.webLayout.setVisibility(View.GONE);
        myView.saveLayout.setVisibility(View.GONE);
        myView.grabText.setVisibility(View.GONE);
        webViewDesktop = mainActivityInterface.getPreferences().getMyPreferenceBoolean("webViewDesktop",false);
        myView.webViewDesktop.setChecked(webViewDesktop);
        inlineSearch = mainActivityInterface.getPreferences().getMyPreferenceBoolean("inlineSearch",true);
        myView.inlineSearch.setChecked(inlineSearch);

        showInlineSearch();
        showRequestDesktopSite();

        if (getContext()!=null) {
            ExposedDropDownArrayAdapter exposedDropDownArrayAdapter = new ExposedDropDownArrayAdapter(getContext(),
                    myView.onlineSource, R.layout.view_exposed_dropdown_item, sources);
            myView.onlineSource.setAdapter(exposedDropDownArrayAdapter);
        }

        if (mainActivityInterface.getCheckInternet().getSearchPhrase() != null) {
            myView.searchPhrase.setText(mainActivityInterface.getCheckInternet().getSearchPhrase());
        }
        // If Google, provide instructions
        myView.onlineSource.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {}

            @Override
            public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {}

            @Override
            public void afterTextChanged(Editable editable) {
                clearSearchResults();
                myView.googleInfo.setVisibility(
                        myView.onlineSource.getText().toString().equals("Google") ||
                                myView.onlineSource.getText().toString().equals("DuckDuckGo")
                                ? View.VISIBLE:View.GONE);
                myView.webViewDesktop.setVisibility(
                                myView.onlineSource.getText().toString().equals("UltimateGuitar")
                                ? View.VISIBLE:View.GONE);
                myView.songSelectInfo2.setVisibility(
                        myView.onlineSource.getText().toString().equals("SongSelect") ? View.VISIBLE:View.GONE);
                myView.importDownload.setVisibility(
                        myView.onlineSource.getText().toString().equals("SongSelect") ? View.VISIBLE:View.GONE);
                mainActivityInterface.getCheckInternet().setSearchSite(myView.onlineSource.getText().toString());
                showInlineSearch();
                showRequestDesktopSite();

            }
        });

        if (mainActivityInterface.getCheckInternet().getSearchSite() != null) {
            myView.onlineSource.setText(mainActivityInterface.getCheckInternet().getSearchSite());
        }

        adapter = new SongMatchAdapter(songMatch -> {
            showInlineProgress(true);
            // 1. User clicked a song match! Get the correct provider using your factory
            SongProvider provider = SongProviderFactory.getProvider(songMatch.getProviderName(), requireContext());

            // 2. Prepare a fresh target Song object
            newSong = new Song();

            newSong.setFiletype("XML");
            newSong.setTitle(songMatch.getTitle());
            newSong.setFilename(songMatch.getTitle());
            newSong.setAuthor(songMatch.getArtist());

            // TODO: Trigger your song import/scraping logic using the URL
            // e.g., fetchSongContent(url);
            // 3. Trigger the asynchronous fetch and parse using the BaseSongProvider contract
            provider.fetchAndParseSong(songMatch.getUrl(), newSong, mainActivityInterface, processedSong -> {

                // Runs on main thread when complete!
                // processedSong is now ready to be added to your library or displayed.

                int actualPDFTextColor = mainActivityInterface.getMyThemeColors().getPdfTextColor();
                int actualPDFBackgroundColor = mainActivityInterface.getMyThemeColors().getPdfBackgroundColor();
                float defFontSize = mainActivityInterface.getProcessSong().getDefFontSize();
                mainActivityInterface.getProcessSong().setDefFontSize(14f);
                ArrayList<View> views = mainActivityInterface.getProcessSong().setSongInLayout(newSong,true,false);
                mainActivityInterface.getProcessSong().setDefFontSize(defFontSize);
                mainActivityInterface.getMyThemeColors().setPDFTextColor(actualPDFTextColor);
                mainActivityInterface.getMyThemeColors().setPDFBackgroundColor(actualPDFBackgroundColor);
                if (myView!=null) {
                    previewPopUp = new PreviewPopUp(getContext(), views, this);
                    previewPopUp.floatPreview(myView.getRoot());
                }
                // Now we have the views
                showInlineProgress(false);
            });
        });

        myView.inlineSearchResults.setLayoutManager(new LinearLayoutManager(requireContext()));
        myView.inlineSearchResults.setAdapter(adapter);

        showInlineSearch();
        showRequestDesktopSite();

        setupWebView();
    }

    private void changeUserAgent() {
        if (myView==null || webView == null) return;

        boolean isUG = false;
        if (myView.onlineSource.getText()!=null) {
            // Check preference and source
            isUG = myView.onlineSource.getText().toString().equals("UltimateGuitar");
        }

        if (webViewDesktop && isUG) {
            webView.getSettings().setUserAgentString(userAgentDesktop);
            // Force the viewport to act like a desktop
            webView.getSettings().setUseWideViewPort(true);
            webView.getSettings().setLoadWithOverviewMode(true);
        } else {
            webView.getSettings().setUserAgentString(userAgentDefault);
            // Revert to mobile scaling
            webView.getSettings().setUseWideViewPort(false);
            webView.getSettings().setLoadWithOverviewMode(false);
        }
        webView.reload();
    }

    private void changeLayouts(boolean search, boolean web, boolean save) {
        if (search) {
            myView.searchLayout.post(() -> {
                if (myView!=null) {
                    myView.searchLayout.setVisibility(View.VISIBLE);
                }
            });
        } else {
            myView.searchLayout.post(() -> {
                if (myView!=null) {
                    myView.searchLayout.setVisibility(View.GONE);
                }
            });
        }
        if (web) {
            myView.webLayout.post(() -> {
                if (myView!=null) {
                    myView.webLayout.setVisibility(View.VISIBLE);
                }
            });
            myView.grabText.post(() -> {
                if (myView!=null) {
                    myView.grabText.setVisibility(View.VISIBLE);
                }
            });
        } else {
            myView.webLayout.post(() -> {
                if (myView!=null) {
                    myView.webLayout.setVisibility(View.GONE);
                }
            });
        }
        if (save) {
            myView.saveLayout.post(() -> {
                if (myView!=null) {
                    myView.saveLayout.setVisibility(View.VISIBLE);
                }
            });
            myView.saveButton.post(() -> {
                if (myView!=null) {
                    myView.saveButton.setVisibility(View.VISIBLE);
                }
            });
        } else {
            myView.saveLayout.post(() -> {
                if (myView!=null) {
                    myView.saveLayout.setVisibility(View.GONE);
                }
            });
        }

    }

    private void setupListeners() {
        myView.searchButton.setOnClickListener(v -> checkConnection());
        myView.closeSearch.setOnClickListener(v -> changeLayouts(true, false, false));
        myView.backButton.setOnClickListener(v -> goBackBrowser());
        myView.grabText.setOnClickListener(v -> extractContent());
        myView.saveButton.setOnClickListener(v -> processContent());
        myView.webViewDesktop.setOnCheckedChangeListener((compoundButton, isChecked) -> {
            webViewDesktop = isChecked;
            mainActivityInterface.getPreferences().setMyPreferenceBoolean("webViewDesktop", isChecked);

            forceUserAgentRefresh();
            showInlineSearch();
            showRequestDesktopSite();

        });
        myView.inlineSearch.setOnCheckedChangeListener((compoundButton, isChecked) -> {
            inlineSearch = isChecked;
            mainActivityInterface.getPreferences().setMyPreferenceBoolean("inlineSearch", isChecked);

            showInlineSearch();
            showRequestDesktopSite();
        });
        myView.importDownload.setOnClickListener(v -> selectFile());

    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        if (getContext() != null) {
            if (webView == null) {
                webView = new WebView(getContext());
                myView.webViewHolder.addView(webView);
            }

            // For logging
            webView.setWebChromeClient(new WebChromeClient() {
                @Override
                public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                    android.util.Log.d("WebView", consoleMessage.message());
                    return true;
                }
            });

            webView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, String url) {
                    return false;
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    String url = null;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        url = request.getUrl().toString();
                    }

                    // If we are in desktop mode and UG tries to push us to the mobile site, force it back
                    if (webViewDesktop && url!=null && url.contains("m.ultimate-guitar.com")) {
                        String desktopUrl = url.replace("m.ultimate-guitar.com", "www.ultimate-guitar.com");
                        view.loadUrl(desktopUrl);
                        return true;
                    }
                    return false;
                }

                @Override
                public void onPageStarted(WebView view, String url, Bitmap favicon) {
                    super.onPageStarted(view, url, favicon);
                    webView.post(() -> {
                        webAddressFinal = webView.getUrl();
                        if (webViewDesktop && webAddressFinal!=null &&
                                webAddressFinal.contains("ultimate-guitar") &&
                                !webView.getSettings().getUserAgentString().equals(userAgentDesktop)) {
                            webView.getSettings().setUserAgentString(userAgentDesktop);
                            webView.reload();
                        }
                        Log.d(TAG,"userAgent:"+webView.getSettings().getUserAgentString());
                        Log.d(TAG,"webAddressFinal:"+webAddressFinal);
                    });
                }

                @Override
                public void onPageFinished(WebView view, String url) {
                    super.onPageFinished(view, url);
                    // Restore your manually set night mode
                    if (mainActivityInterface.getMyThemeColors().getThemeName().equals("dark")||
                    mainActivityInterface.getMyThemeColors().getThemeName().equals("custom1")) {
                        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                    } else {
                        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                    }
                    try {
                        ((AppCompatActivity) requireActivity()).getDelegate().applyDayNight();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }

                    showInlineProgress(false);

                    // Run a check for the desired content
                    extractContent();
                }

                @Override
                public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                    super.onReceivedError(view, request, error);
                    Log.d(TAG, "error:"+error);
                }

                @Override
                public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                    Log.d("WebView", "crash");
                    destroyWebView();
                    setupWebView();
                    return true; // The app continues executing.
                }
            });

            // Force the "Wide Viewport" so it doesn't wrap lyric lines
            webView.getSettings().setUseWideViewPort(true);
            webView.getSettings().setLoadWithOverviewMode(true);

            // This spoofs a desktop browser required for UG if we have set that option
            userAgentDefault = myView.webView.getSettings().getUserAgentString();
            //userAgentDesktop = "Mozilla/5.0 (X11; Ubuntu; Linux x86_64; rv:123.0) Gecko/20100101 Firefox/123.0";
            userAgentDesktop = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36";

            // Set the desktop string IMMEDIATELY if the preference is on
            if (webViewDesktop) {
                webView.getSettings().setUserAgentString(userAgentDesktop);
            }
            changeUserAgent();

            webView.getSettings().getJavaScriptEnabled();
            webView.getSettings().setJavaScriptEnabled(true);
            webView.getSettings().setDomStorageEnabled(true);
            webView.getSettings().setAllowFileAccess(true);
            webView.getSettings().setSupportZoom(true);
            webView.getSettings().setBuiltInZoomControls(true);
            webView.getSettings().setDisplayZoomControls(false);
            webView.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
            webView.setScrollbarFadingEnabled(false);
            webView.addJavascriptInterface(new MyJSInterface(getContext(), this), "HTMLOUT");
            webView.setDownloadListener((url, userAgent, contentDisposition, mimetype, contentLength) -> {
                // Show the progressBar
                showDownloadProgress(true);
                changeLayouts(false, false, false);

                // FORCE THE UA HERE, before the post/load
                changeUserAgent();

                String filename = URLUtil.guessFileName(url, contentDisposition, mimetype);
                if (url != null) {
                    if (url.startsWith("blob")) {
                        webView.loadUrl(MyJSInterface.getBase64StringFromBlobUrl(url));
                    } else {
                        MyJSInterface.setDownload(url,filename);
                    }
                }
            });

            // Try to fix the app theme and the user agent again
            webView.postDelayed(() -> {
                Log.d(TAG,"Try to retheme");
                mainActivityInterface.getMyThemeColors().getDefaultColors();
                ThemeKeeper.save(getContext(),mainActivityInterface.getMyThemeColors().getAppCompatDelegate());
                forceUserAgentRefresh();
            },1000);
        }
    }

    private void forceUserAgentRefresh() {
        // Wipe the "Mobile" memory
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            CookieManager.getInstance().removeAllCookies(null);
        }
        if (myView!=null) {
            myView.webView.clearCache(true);
        }
        changeUserAgent(); // Ensure this calls loadUrl() or reload()
    }

    private void goBackBrowser() {
        try {
            webView.post(() -> webView.goBack());
        } catch (Exception e) {
            // Error going back in the web view
            e.printStackTrace();
        }
    }

    private void checkConnection() {
        mainActivityInterface.getWindowFlags().hideKeyboard();
        // Check we have an internet connection
        mainActivityInterface.getCheckInternet().checkConnection(getContext(), this, R.id.importOnlineFragment, mainActivityInterface);
    }


    public void isConnected(boolean connected) {

        Log.d(TAG, "isConnected:" + connected);
        if (connected) {
            showInlineProgress(true);
            String selectedProviderName = null;
            String searchString = null;
            SongProvider provider = null;
            source = "";
            if (myView != null && myView.onlineSource.getText()!=null && getContext() != null) {
                source = myView.onlineSource.getText().toString();
            }

            if (myView != null && myView.onlineSource.getText() != null && getContext() != null) {
                selectedProviderName = myView.onlineSource.getText().toString().trim();
                if (!selectedProviderName.equals("Google") && !selectedProviderName.equals("DuckDuckGo")) {
                    provider = SongProviderFactory.getProvider(selectedProviderName, getContext());
                }
            }
            if (myView != null && myView.searchPhrase.getText() != null) {
                searchString = myView.searchPhrase.getText().toString();
            }

            // Is inline searching allowed?
            boolean inlineSearchingAllowed = inlineSearch && showInlineSearch();
            boolean searchStringValid = searchString!=null && !searchString.trim().isEmpty();
            boolean providerValid = provider!=null;

            if (inlineSearchingAllowed && searchStringValid && providerValid) {
                Log.d(TAG, "Selected Provider: [" + selectedProviderName + "] Search: [" + searchString + "]");
                provider.searchSongs(searchString, results -> {
                    // This callback executes on the main thread automatically via Handler
                    adapter.setSongMatches(results);
                    showInlineProgress(false);
                });
            } else if ((searchStringValid && providerValid) ||
                    (selectedProviderName!=null && (selectedProviderName.equals("Google") || selectedProviderName.equals("DuckDuckGo")))) {
                Log.d(TAG,"extractUsingWebView()");
                extractUsingWebView();

            } else {
                Log.e(TAG, "Issue with provider: " + selectedProviderName + " and/or searchString:"+searchString);
                showInlineProgress(false);
            }
        }
    }

    private void extractUsingWebView() {
        // This listener is to grab text saved to the clipboard manager
        if (getContext() != null) {
            if (myView.onlineSource.getText()!=null && myView.onlineSource.getText().toString().equals("Google")) {
                clipboardManager = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
                clipboardManagerListener = () -> {
                    if (clipboardManager!=null) {
                        ClipData clipData = clipboardManager.getPrimaryClip();
                        if (clipData != null) {
                            ClipData.Item item = clipData.getItemAt(0);
                            if (item != null) {
                                CharSequence charSequence = item.getText();
                                if (charSequence != null) {
                                    clipboardText = charSequence.toString();
                                    if (!clipboardText.isEmpty()) {
                                        clipboardText = mainActivityInterface.getConvertTextSong().convertText(clipboardText);
                                        // Remove this listener otherwise it keeps going!
                                        clipboardManager.removePrimaryClipChangedListener(clipboardManagerListener);
                                        processContent();
                                    }
                                }
                            }
                        }
                    }
                };
                if (clipboardManager != null) {
                    clipboardManager.addPrimaryClipChangedListener(clipboardManagerListener);
                }
            }
        }
        // Get the search string and build the web address
        String webAddress = "";
        String extra = "";
        mainActivityInterface.getCheckInternet().
                setSearchPhrase(myView.searchPhrase.getText().toString());

        if (myView.onlineSource.getText() != null) {
            mainActivityInterface.getCheckInternet().
                    setSearchSite(myView.onlineSource.getText().toString());
            source = myView.onlineSource.getText().toString();
            switch (source) {
                case "Google":
                case "DuckDuckGo":
                    extra = " chords lyrics";
                    break;
            }
            for (int x = 0; x < sources.length; x++) {
                if (sources[x].equals(source)) {
                    webAddress = address[x];
                }
            }
        }
        if (mainActivityInterface.getCheckInternet().getSearchPhrase() != null &&
                !mainActivityInterface.getCheckInternet().getSearchPhrase().isEmpty() &&
                !webAddress.isEmpty()) {
            changeLayouts(false, true, false);
            myView.grabText.setVisibility(View.VISIBLE);
            if (getActivity()!=null && myView.grabText.getVisibility()==View.VISIBLE) {
                myView.grabText.post(() -> mainActivityInterface.getShowCase().singleShowCase(getActivity(), myView.grabText, null, text_extract_check_string, false, "onlineTextSearch"));
            }
            webSearchFull = webAddress + mainActivityInterface.getCheckInternet().getSearchPhrase() + extra;
            String justaddress = webAddress;
            webView.post(() -> {
                if (source.equals("La Boîte à chansons")) {
                    try {
                        String postData = "inpRecherche=" + URLEncoder.encode(mainActivityInterface.getCheckInternet().getSearchPhrase(), "UTF-8");
                        webView.postUrl(justaddress,postData.getBytes());
                    } catch (Exception e) {
                        e.printStackTrace();
                        webView.loadUrl(webSearchFull);
                    }

                } else {
                    if (source.equals("SongSelect")) {
                        changeLayouts(true, false, false);
                        mainActivityInterface.openDocument(webSearchFull);
                    } else {
                        webView.loadUrl(webSearchFull);
                    }
                }
            });
        }
    }

    private boolean showInlineSearch() {
        boolean showInlineSearch = false;
        if (getContext()!=null && myView!=null && myView.onlineSource.getText()!=null) {
            String webSource = myView.onlineSource.getText().toString();
            showInlineSearch = webSource.equals("UltimateGuitar") || webSource.equals("Chordie") ||
                    webSource.equals("UkuTabs") || webSource.equals("GuitarTabs");
        }
        if (getContext()!=null && myView!=null) {
            myView.inlineSearch.setVisibility(showInlineSearch ? View.VISIBLE : View.GONE);
        }
        return showInlineSearch;
    }
    private void showRequestDesktopSite() {
        if (getContext()!=null && myView!=null && myView.onlineSource.getText()!=null) {
            myView.webViewDesktop.setVisibility((!myView.inlineSearch.getChecked() ||
                    myView.inlineSearch.getVisibility() == View.GONE) ? View.VISIBLE:View.GONE);
        }
    }
    private void clearSearchResults() {
        if (getContext()!=null && myView!=null && adapter!=null) {
            adapter.setSongMatches(new ArrayList<>());
        }
    }

    // TODO extract what we need from below
    public void isConnectedOld(boolean connected) {
        // Received back from the MainActivity after being told if we have a valid internet connection or not
        if (connected) {
            // This listener is to grab text saved to the clipboard manager
            if (getContext() != null) {
                if (myView.onlineSource.getText()!=null && myView.onlineSource.getText().toString().equals("Google")) {
                    clipboardManager = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
                    clipboardManagerListener = () -> {
                        if (clipboardManager!=null) {
                            ClipData clipData = clipboardManager.getPrimaryClip();
                            if (clipData != null) {
                                ClipData.Item item = clipData.getItemAt(0);
                                if (item != null) {
                                    CharSequence charSequence = item.getText();
                                    if (charSequence != null) {
                                        clipboardText = charSequence.toString();
                                        if (!clipboardText.isEmpty()) {
                                            clipboardText = mainActivityInterface.getConvertTextSong().convertText(clipboardText);
                                            // Remove this listener otherwise it keeps going!
                                            clipboardManager.removePrimaryClipChangedListener(clipboardManagerListener);
                                            processContent();
                                        }
                                    }
                                }
                            }
                        }
                    };
                    if (clipboardManager != null) {
                        clipboardManager.addPrimaryClipChangedListener(clipboardManagerListener);
                    }
                }
            }
            // Get the search string and build the web address
            String webAddress = "";
            String extra = "";
            mainActivityInterface.getCheckInternet().
                        setSearchPhrase(myView.searchPhrase.getText().toString());

            if (myView.onlineSource.getText() != null) {
                mainActivityInterface.getCheckInternet().
                            setSearchSite(myView.onlineSource.getText().toString());
                source = myView.onlineSource.getText().toString();
                switch (source) {
                    case "Chordie":
                        extra = "&np=0&ps=10&wf=2221&s=RPD&wf=2221&wm=wrd&type=&sp=1&sy=1&cat=&ul=&np=0";
                        break;
                    case "UltimateGuitar":
                        //String newUA = "Mozilla/5.0 (X11; Linux i686; rv:64.0) Gecko/20100101 Firefox/64.0";
                        break;
                    case "Google":
                    case "DuckDuckGo":
                        extra = " chords lyrics";
                        break;
                }
                for (int x = 0; x < sources.length; x++) {
                    if (sources[x].equals(source)) {
                        webAddress = address[x];
                    }
                }
            }
            if (mainActivityInterface.getCheckInternet().getSearchPhrase() != null &&
                    !mainActivityInterface.getCheckInternet().getSearchPhrase().isEmpty() &&
                    !webAddress.isEmpty()) {
                changeLayouts(false, true, false);
                myView.grabText.setVisibility(View.VISIBLE);
                if (getActivity()!=null && myView.grabText.getVisibility()==View.VISIBLE) {
                    myView.grabText.post(() -> mainActivityInterface.getShowCase().singleShowCase(getActivity(), myView.grabText, null, text_extract_check_string, false, "onlineTextSearch"));
                }
                webSearchFull = webAddress + mainActivityInterface.getCheckInternet().getSearchPhrase() + extra;
                String justaddress = webAddress;
                webView.post(() -> {
                    if (source.equals("La Boîte à chansons")) {
                        try {
                            String postData = "inpRecherche=" + URLEncoder.encode(mainActivityInterface.getCheckInternet().getSearchPhrase(), "UTF-8");
                            webView.postUrl(justaddress,postData.getBytes());
                        } catch (Exception e) {
                            e.printStackTrace();
                            webView.loadUrl(webSearchFull);
                        }

                    } else {
                        if (source.equals("SongSelect")) {
                            changeLayouts(true, false, false);
                            mainActivityInterface.openDocument(webSearchFull);
                        } else {
                            webView.loadUrl(webSearchFull);
                        }
                    }
                });
            }
        } else {
            mainActivityInterface.getShowToast().doIt(not_connected_string);
        }
    }

    private void extractContent() {
        try {
            showDownloadProgress(true);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Run the rest in a new thread
        mainActivityInterface.getThreadPoolExecutor().execute(() -> {
            webString = "";

            webView.post(() -> {
                // After creation, reapply the app's mode - two attempts
                try {
                    AppCompatDelegate.setDefaultNightMode(currentMode);
                    ((AppCompatActivity) requireActivity()).getDelegate().applyDayNight();
                } catch (Exception e) {
                    e.printStackTrace();
                }
                mainActivityInterface.getMyThemeColors().getDefaultColors();
                try {
                    String script;
                    if (source.equals("SongSelect")) {
                        MyJSInterface.resetFlattenedWebString();
                        // IV - SongSelect viewers use shadow DOM content, allow time to fully populate and then extract
                        if (webView.getOriginalUrl()!=null && (webView.getOriginalUrl().endsWith("/viewchordsheet") || webView.getOriginalUrl().endsWith("/viewlyrics")) &&
                                !webView.getOriginalUrl().contains("returnUrl")) {
                            script = MyJSInterface.flattenShadowRoot();
                            String finalScript = script;
                            Log.d(TAG,"using shadow root for:"+webView.getOriginalUrl());
                            mainActivityInterface.getMainHandler().postDelayed(() -> webView.evaluateJavascript(finalScript, webContent), 5000);
                        } else {
                            script = "javascript:document.getElementsByTagName('html')[0].innerHTML;";
                            webView.evaluateJavascript(script, webContent);
                        }
                    } else {
                        script = "javascript:document.getElementsByTagName('html')[0].innerHTML;";
                        webView.evaluateJavascript(script, webContent);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }


            });
        });
    }

    private final ValueCallback<String> webContent = new ValueCallback<String>() {
        @Override
        public void onReceiveValue(String value) {
            JsonReader reader = new JsonReader(new StringReader(value));
            reader.setLenient(true);

            try {
                if (reader.peek() == JsonToken.STRING) {
                    webString = reader.nextString();
                }
                reader.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
            webString = webString.replace("\r","\n");
            webString = webString.replace("</div></div>","</div>\n</div>");

            showSaveButton();
        }
    };


    private void showSaveButton() {
        boolean show = false;
        songSelectAutoDownload = "";
        downloadFilename = "";
        if (webString==null) {
            webString = "";
        }

        switch (source) {
            case "UltimateGuitar":
                if ((webString.contains("<div class=\"ugm-b-tab--content js-tab-content\">") ||
                        webString.contains("<div class=\"js-tab-content-wrapper\">") ||
                        webString.contains("<pre class=\"extra\">") ||
                        (webString.contains("<div class=\"js-page js-global-wrapper ug-page") ||
                                (webString.contains("<pre class=\"tK8GG")) &&
                                (webString.contains("<span class=\"y68er") ||
                                        webString.contains("<span class=\"fsG7q")))) &&
                        (webView.getUrl()!=null && !webView.getUrl().contains("search.php?"))) {
                    show = true;
                }
                break;
            case "WorshipTogether":
                if ((webString.contains("<div class=\"chord-pro-line\">") && webString.contains("<div class=\"chord-pro-lyric\">")) ||
                        webString.contains("<div class=\"chordProContainer\"")) {
                    show = true;
                }
                break;
            case "Chordie":
                if (webString.contains("<textarea id=\"chordproContent\"")) {
                    show = true;
                }
                break;
            case "SongSelect":
                // Get the flattened content
                webString = MyJSInterface.getFlattenedWebString();

                String[] lines = webString.split("\n");
                for (String line:lines) {
                    Log.d(TAG,"line:"+line);
                }

                if (webString.contains("class=\"music-sheet\"")) {
                    newSong = songSelect.processContentLyricsText(newSong, webString);
                    //show = false;
                } else if (webString.contains("<span class=\"cproTitleLine\">")) {
                    newSong = songSelect.processContentChordPro(getContext(), newSong, webString);
                    //show = false;
                } else {
                    // IV - Set a song name for possible use with SongSelect web page download buttons
                    newSong.setFilename(songSelect.getTitle(webString));
                }
                // We don't want to show the download button as the user must select the Download option from the website
                break;
            case "UkuTabs":
                if (webString.contains("class=\"ukutabschord\"") ||
                webString.contains("id=\"autoscrollerbox\"")) {
                    show = true;
                }
                break;
            case "HolyChords":
                if (webString.contains("<pre id=\"music_text\"")) {
                    show = true;
                }
                break;
            case "La Boîte à chansons":
                if (webString.contains("<div class=\"dEntetePartition\">")) {
                    show = true;
                }
                break;
            case "eChords":
                if (webString.contains("<div class=\"fixed-chord-container\">") || webString.contains("<song-chord")) {
                    show = true;
                }
                break;
            case "GuitarTabs":
                if (webString.contains("<div class=\"highlight_crd\">")) {
                    show = true;
                }
                break;
            case "Google":
            case "DuckDuckGo":
                if (webView.getUrl()!=null && (!webView.getUrl().contains("google") || (!webView.getUrl().contains("duckduckgo"))) &&
                        !webView.getUrl().contains("songselect")) {
                    if (myView!=null && chordinator!=null) {
                        chordinator.setTitle(myView.searchPhrase.getText().toString());
                        chordinator.setArtist(unknown_string);
                        chordinator.processHTML(this, mainActivityInterface, webString);
                    }
                }
                // show is processed on a separate thread and doSave called later
                break;
        }
        doShowSaveButton(show);
        showDownloadProgress(false);
    }

    public void doShowSaveButton(boolean show) {
        if (show && myView!=null) {
            myView.saveButton.post(() -> {
                if (getContext() != null) {
                    myView.grabText.hide();
                    myView.saveButton.show();
                    mainActivityInterface.getCustomAnimation().pulse(getContext(), myView.saveButton);
                    mainActivityInterface.getShowCase().singleShowCase(getActivity(), myView.saveButton,
                            null, text_extract_website_string, false, "textWebsite");
                }
            });

        } else if (myView!=null) {
            myView.saveButton.post(() -> {
                if (myView!=null) {
                    myView.saveButton.hide();
                    myView.saveButton.clearAnimation();
                    if (!source.equals("SongSelect")) {
                        myView.grabText.show();
                    } else {
                        myView.grabText.hide();
                    }
                }
            });
        }
    }
    private void processContent() {
        // TODO remove after testing
        //mainActivityInterface.getStorageAccess().writeFileFromString("Settings","","webString.txt",webString,false);
        if (mainActivityInterface.getMyThemeColors().getThemeName().equals("dark")||
                mainActivityInterface.getMyThemeColors().getThemeName().equals("custom1")) {
            Log.d(TAG,"setting to dark mode");
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            Log.d(TAG,"setting to light mode");
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }
        try {
            ((AppCompatActivity) requireActivity()).getDelegate().applyDayNight();
        } catch (Exception e) {
            e.printStackTrace();
        }

        showDownloadProgress(true);
        switch (source) {
            case "Google":
            case "DuckDuckGo":
                if (chordinator.getTitle()!=null && !chordinator.getTitle().isEmpty()) {
                    newSong.setTitle(chordinator.getTitle());
                } else {
                    newSong.setTitle(myView.searchPhrase.getText().toString());
                }
                if (chordinator.getArtist()!=null && !chordinator.getArtist().isEmpty()) {
                    newSong.setAuthor(chordinator.getArtist());
                }
                if (clipboardText!=null) {
                    newSong.setLyrics(clipboardText);
                }
                break;
            case "UltimateGuitar":
                if (inlineSearch) {
                    newSong = ultimateGuitar.processContent(mainActivityInterface, newSong, webString);
                } else {
                    newSong = ultimateGuitar.extractSongFromWebview(newSong,webString);
                }
                break;
            case "WorshipTogether":
                newSong = worshipTogether.processContent(mainActivityInterface,newSong,webString);
                break;
            case "Chordie":
                newSong = chordie.processContent(mainActivityInterface,newSong,webString);
                break;
            case "SongSelect":
                // IV - Setup for download.  Download code will handle save of any XML extract and the downloaded file
                if (!mainActivityInterface.getCheckInternet().getSearchPhrase().startsWith("?")) {
                    if (webString.contains("id=\"lyricsDownloadButton\"")) {
                        songSelectAutoDownload = "lyricsDownloadButton";
                    } else if (webString.contains("id=\"chordSheetDownloadButton\"")) {
                        songSelectAutoDownload = "chordSheetDownloadButton";
                    }
                }
                break;
            case "UkuTabs":
                newSong = ukuTabs.processContent(mainActivityInterface, newSong, webString);
                break;
            case "HolyChords":
                newSong = holyChords.processContent(mainActivityInterface,newSong,webString);
                break;
            case "La Boîte à chansons":
                newSong = boiteachansons.processContent(mainActivityInterface,newSong,webString);
                break;
            case "eChords":
                newSong = eChords.processContent(mainActivityInterface,newSong,webString);
                break;
            case "GuitarTabs":
                newSong = guitarTabs.processContent(mainActivityInterface,newSong,webString);
                break;
        }

        // Trim whitespace
        newSong.setTitle(newSong.getTitle().trim());
        newSong.setAuthor(newSong.getAuthor().trim());
        newSong.setUuid(String.valueOf(UUID.randomUUID()));
        newSong.setCopyright(newSong.getCopyright().trim());
        newSong.setFilename(newSong.getFilename().trim());
        newSong.setKey(newSong.getKey().trim());
        newSong.setKeyOriginal(newSong.getKeyOriginal().trim());
        newSong.setCapo(newSong.getCapo().trim());
        // Use the text conversion to fix
        newSong.setLyrics(mainActivityInterface.getConvertTextSong().convertText(newSong.getLyrics().trim()));
        newSong.setTheme(newSong.getTheme().trim());
        newSong.setAlttheme(newSong.getAlttheme().trim());
        newSong.setAka(newSong.getAka().trim());
        newSong.setTimesig(DrumCalculations.getFixedTimeSignatureString(newSong.getTimesig(),false));
        newSong.setTempo(DrumCalculations.getFixedTempoString(newSong.getTempo(),false));
        newSong.setCcli(newSong.getCcli().trim());

        if (songSelectAutoDownload.isEmpty()) {
            setupSaveLayout();
        } else {
            try {
                // Click the SongSelect download button
                webView.loadUrl("javascript:document.getElementById('" + songSelectAutoDownload + "').click()");
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    // Called from Chordinator via MainActivity
    public void setClipboardText(String textFromChordinator) {
        clipboardText = textFromChordinator;
    }

    public void finishedDownload(Uri uri,String filename) {
        // This is called from MainActivity after a SongSelect file is downloaded
        downloadUri = uri;
        downloadFilename = filename;
        setupSaveLayout();
    }

    public void setupSaveLayout() {
        if (myView!=null) {
            showDownloadProgress(false);

            // Set up the save layout
            myView.saveFilename.post(() -> myView.saveFilename.setText(newSong.getFilename()));
            // Get the folders available
            ArrayList<String> availableFolders = mainActivityInterface.getStorageAccess().getSongFolders(
                    mainActivityInterface.getStorageAccess().listSongs(false), true, null);
            if (getContext() != null) {
                ExposedDropDownArrayAdapter exposedDropDownArrayAdapter = new ExposedDropDownArrayAdapter(getContext(),
                        myView.folderChoice, R.layout.view_exposed_dropdown_item, availableFolders);
                myView.folderChoice.setAdapter(exposedDropDownArrayAdapter);
            }
            String folder = mainActivityInterface.getPreferences().getMyPreferenceString("songFolder", mainfoldername_string);
            if (folder.isEmpty() || folder.contains("../")) {
                // Don't allow saving to blank or Variations folders
                folder = mainfoldername_string;
            }
            myView.folderChoice.setText(folder);
            changeLayouts(false, false, true);
            myView.preview.setText(newSong.getLyrics());
            myView.saveSong.setOnClickListener(v -> saveTheSong());
        }
    }

    // This is the save function for downloaded PDF files
    private void copyPDF(Uri inputUri, String filename) {
        // Prepare the output file
        String folder = mainActivityInterface.getPreferences().getMyPreferenceString("songFolder",mainfoldername_string);
        if (folder.isEmpty()) {
            folder = mainfoldername_string;
        }
        if (myView.folderChoice.getText()!=null) {
            folder = myView.folderChoice.getText().toString();
        }
        if (!myView.saveFilename.getText().toString().isEmpty()) {
            filename = myView.saveFilename.getText().toString();
        }

        // Set the folder
        newSong.setFolder(folder);

        // Update the song pdf values
        if (!filename.toLowerCase().endsWith(".pdf")) {
            filename = filename + ".pdf";
        }

        newSong.setTitle(filename);
        newSong.setFilename(filename);
        newSong.setFiletype("PDF");

        try {
            newSong.setTitle(filename);
            newSong.setFilename(filename);
            newSong.setFiletype("PDF");
            newSong.setLyrics("");
            Uri outputUri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",folder,filename);
            mainActivityInterface.getStorageAccess().updateFileActivityLog(TAG+" CopyPDF Songs/"+folder+"/"+filename+"  deleteOld=false");
            mainActivityInterface.getStorageAccess().lollipopCreateFileForOutputStream(false, outputUri,null,"Songs",folder,filename);
            OutputStream outputStream = mainActivityInterface.getStorageAccess().getOutputStream(outputUri);
            InputStream inputStream = mainActivityInterface.getStorageAccess().getInputStream(inputUri);
            mainActivityInterface.getStorageAccess().updateFileActivityLog(TAG + " copyPDF copyFile from " + inputUri + " to Songs/" + folder + "/" + filename);
            mainActivityInterface.getStorageAccess().copyFile(inputStream, outputStream);

            // Send an instruction to update the song menu (no need for full reindex)
            mainActivityInterface.updateSongMenu(newSong);
            // Update the main and nonopensong databases
            mainActivityInterface.getSQLiteHelper().createSong(folder,filename);
            mainActivityInterface.getSQLiteHelper().updateSong(newSong);
            mainActivityInterface.getNonOpenSongSQLiteHelper().createSong(folder, filename);
            mainActivityInterface.getNonOpenSongSQLiteHelper().updateSong(newSong);

            // Add a record to the CCLI log if we are automatically logging activity
            if (mainActivityInterface.getPreferences().getMyPreferenceBoolean(
                    "ccliAutomaticLogging",false)) {
                mainActivityInterface.getCCLILog().addEntry(newSong,"1");
            }

        } catch (Exception e) {
            e.printStackTrace();
            mainActivityInterface.getShowToast().doIt(error_string);
        }
    }

    private void saveTheSong() {
        // Update the newSong values from what the user chose
        String getName = newSong.getTitle();
        String getFolder = mainfoldername_string;
        if (myView.saveFilename.getText()!=null) {
            getName = myView.saveFilename.getText().toString();
        }
        if (myView.folderChoice.getText()!=null) {
            getFolder = myView.folderChoice.getText().toString();
        }
        newSong.setTitle(getName.trim());
        newSong.setFilename(getName.trim());
        newSong.setFolder(getFolder.trim());
        newSong.setSongid(mainActivityInterface.getCommonSQL().getAnySongId(getFolder.trim(),getName.trim()));

        // Check if this song already exists
        boolean exists = mainActivityInterface.getStorageAccess().uriExists(
                mainActivityInterface.getStorageAccess().getUriForItem("Songs",getFolder,getName));

        if (!exists) {
            // We can proceed with saving
            continueSaving();
        } else {
            // Alert the user with the bottom sheet are you sure
            String message = overwrite_string+"\n\n"+song_name_already_taken_string;
            AreYouSureBottomSheet areYouSureBottomSheet = new AreYouSureBottomSheet(
                    "onlineSongOverwrite",message,null,"importOnlineFragment",this,newSong);
            areYouSureBottomSheet.show(mainActivityInterface.getMyFragmentManager(),"AreYouSure");
        }
    }

    public void continueSaving() {
        // Keep a note of the extracted content (if any)
        String oldfilename = newSong.getFilename();
        String oldfolder = newSong.getFolder();
        String oldtitle = newSong.getTitle();
        String oldfiletype = newSong.getFiletype();
        String oldlyrics = newSong.getLyrics();

        Log.d(TAG,"oldfilename:"+oldfilename);
        Log.d(TAG,"oldfolder:"+oldfolder);
        Log.d(TAG,"oldtitle:"+oldtitle);
        Log.d(TAG,"oldfiletype:"+oldfiletype);
        Log.d(TAG,"oldlyrics:"+oldlyrics);

        // Put any SongSelect downloaded PDF files into the folder as well
        if (source!=null && source.equals("SongSelect") && downloadFilename.toLowerCase().endsWith(".pdf")) {
            copyPDF(downloadUri, downloadFilename);
            // Put to originally extracted info (if any) back
            newSong.setFilename(oldfilename);
            newSong.setFolder(oldfolder);
            newSong.setTitle(oldtitle);
            newSong.setFiletype(oldfiletype);
            newSong.setLyrics(oldlyrics);
        }

        if (source!=null && source.equals("SongSelect") && downloadFilename.toLowerCase().endsWith(".txt")) {
            // This may have been a chordpro file, don't copy but process it
            InputStream inputStream = mainActivityInterface.getStorageAccess().getInputStream(downloadUri);
            String content = mainActivityInterface.getStorageAccess().readTextFileToString(inputStream);
            if (content.contains("{") && content.contains(":")) {
                newSong = mainActivityInterface.getConvertChoPro().convertChoProToOpenSong(newSong, content);
            } else {
                newSong.setLyrics(mainActivityInterface.getConvertTextSong().convertText(content));
            }
            newSong.setFilename(oldfilename);
            newSong.setFolder(oldfolder);
            newSong.setTitle(oldtitle);
        }

        // Update the main song to match
        // This stops the old song getting wiped
        mainActivityInterface.getSong().setFilename(newSong.getFilename());
        mainActivityInterface.getSong().setFolder(newSong.getFolder());
        mainActivityInterface.getSong().setTitle(newSong.getTitle());

        // Clear the current index song in set too (so this song gets loaded)
        mainActivityInterface.getCurrentSet().setIndexSongInSet(-1);
        mainActivityInterface.getCurrentSet().setPrevIndexSongInSet(-1);

        // If the song lyrics aren't empty, save the OpenSong formatted song
        if (!newSong.getLyrics().isEmpty()) {
            if (mainActivityInterface.getSaveSong().doSave(newSong)) {
                // Update the songid file (used later)
                mainActivityInterface.getStorageAccess().writeSongIDFile(
                        mainActivityInterface.getStorageAccess().getSongIDsFromFile());

                // Set the current song to this
                mainActivityInterface.getPreferences().setMyPreferenceString("songFolder", newSong.getFolder());
                mainActivityInterface.getPreferences().setMyPreferenceString("songFilename", newSong.getFilename());

                // Send an instruction to update the song menu (no need for full reindex)
                mainActivityInterface.updateSongMenu(newSong);
            } else {
                mainActivityInterface.getShowToast().doIt(error_string);
                return;
            }
        }

        // Set our current song
        mainActivityInterface.getPreferences().setMyPreferenceString("songFolder", newSong.getFolder());
        mainActivityInterface.getPreferences().setMyPreferenceString("songFilename", newSong.getFilename());

        // Send an instruction to update the song menu (no need for full reindex)
        mainActivityInterface.updateSongMenu(newSong);

        // Let the user know and show the song
        mainActivityInterface.navHome();
        mainActivityInterface.getShowToast().doIt(success_string);
    }

    private void selectFile() {
    // mainActivityInterface.getPreferences().getFinalInt("REQUEST_FILE_CHOOSER"),validFiles
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, validFiles);
        intent.addFlags(mainActivityInterface.getStorageAccess().getAddReadUriFlags());
        activityResultLauncher.launch(intent);
    }

    private void setupLauncher() {
        // Initialise the launchers
        activityResultLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == Activity.RESULT_OK) {
                try {
                    Intent data = result.getData();
                    if (data != null) {
                        mainActivityInterface.setImportUri(data.getData());
                        String filename;
                        if (data.getDataString() != null) {
                            filename = mainActivityInterface.getStorageAccess().
                                    getActualFilename(data.getDataString());
                            mainActivityInterface.setImportFilename(filename);
                        }
                        mainActivityInterface.openFragmentBasedOnFileImport();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        });
    }

    private void showDownloadProgress(final boolean waiting) {
        if (myView!=null) {
            webView.post(() -> {
                if (myView != null) {
                    webView.setEnabled(!waiting);
                }
            });
            final int visibility;
            if (waiting) {
                visibility = View.VISIBLE;
            } else {
                visibility = View.GONE;
            }
            myView.progressBar.post(() -> {
                if (myView!=null) {
                    myView.progressBar.setVisibility(visibility);
                }
            });
            myView.saveButton.post(() -> {
                if (myView!=null) {
                    myView.saveButton.setEnabled(!waiting);
                }
            });
            myView.backButton.post(() -> {
                if (myView!=null) {
                    myView.backButton.setEnabled(!waiting);
                }
            });
            myView.closeSearch.post(() -> {
                if (myView!=null) {
                    myView.closeSearch.setEnabled(!waiting);
                }
            });
        }
    }

    private void showInlineProgress(boolean visible) {
        if (myView!=null) {
            myView.inlineSearchProgressBar.post(() -> {
                if (myView!=null) {
                    myView.inlineSearchProgressBar.setVisibility(visible ? View.VISIBLE:View.GONE);
                }
            });
        }
    }
    public void destroyWebView() {
        try {
            // Make sure you remove the WebView from its parent view before doing anything.
            myView.webViewHolder.removeAllViews();
        } catch (Exception e) {
            e.printStackTrace();
        }

        try {
            if (webView!=null) {
                webView.clearHistory();

                // NOTE: clears RAM cache, if you pass true, it will also clear the disk cache.
                // Probably not a great idea to pass true if you have other WebViews still alive.
                webView.clearCache(true);

                // Loading a blank page is optional, but will ensure that the WebView isn't doing anything when you destroy it.
                webView.loadUrl("about:blank");

                webView.onPause();
                webView.removeAllViews();
                webView.destroyDrawingCache();

                // NOTE: This pauses JavaScript execution for ALL WebViews,
                // do not use if you have other WebViews still alive.
                // If you create another WebView after calling this,
                // make sure to call mWebView.resumeTimers().
                webView.pauseTimers();

                // NOTE: This can occasionally cause a segfault below API 17 (4.2)
                webView.destroy();
            }
        } catch (Exception e) {
                e.printStackTrace();
        }
        // Null out the reference so that you don't end up re-using it.
        webView = null;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        myView = null;
        if (previewPopUp!=null) {
            previewPopUp.destroyPopup();
        }
        try {
            if (clipboardManager!=null && clipboardManagerListener!=null) {
                clipboardManager.removePrimaryClipChangedListener(clipboardManagerListener);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
