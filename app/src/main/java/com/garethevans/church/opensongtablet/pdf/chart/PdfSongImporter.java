package com.garethevans.church.opensongtablet.pdf.chart;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;

import java.io.InputStream;
import java.util.List;

/**
 * Tries to import a digitally generated chord-chart PDF from its text layer.
 * Returns null when the PDF has no usable text layer so OCR can run instead.
 */
public class PdfSongImporter {

    private static final String TAG = "PdfSongImporter";

    public ChordChartSong tryImport(Context context, Uri uri) {
        if (context == null || uri == null) {
            return null;
        }
        InputStream inputStream = null;
        try {
            MainActivityInterface mainActivityInterface = (MainActivityInterface) context;
            inputStream = mainActivityInterface.getStorageAccess().getInputStream(uri);
            if (inputStream == null) {
                return null;
            }
            PdfTextLayerExtractor extractor = new PdfTextLayerExtractor();
            List<PositionedText> glyphs = extractor.extract(context, inputStream);
            if (!extractor.hasUsableTextLayer(glyphs)) {
                Log.d(TAG, "No usable PDF text layer, falling back to OCR");
                return null;
            }
            ChordChartSong song = new ChordChartParser().parse(glyphs);
            if (song != null && song.usable) {
                return song;
            }
            Log.d(TAG, "Text layer present but chart parse was not usable, falling back to OCR");
            return null;
        } catch (Exception e) {
            Log.d(TAG, "PDF text-layer import failed, falling back to OCR", e);
            return null;
        } finally {
            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (Exception ignored) {
                }
            }
        }
    }
}
