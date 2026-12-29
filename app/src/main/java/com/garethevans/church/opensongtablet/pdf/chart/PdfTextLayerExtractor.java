package com.garethevans.church.opensongtablet.pdf.chart;

import android.content.Context;
import android.util.Log;

import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.PDPage;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import com.tom_roush.pdfbox.text.TextPosition;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Extracts a PDF text layer with glyph coordinates using PdfBox-Android.
 */
public class PdfTextLayerExtractor {

    private static final String TAG = "PdfTextLayerExtractor";
    private static boolean initialised;

    public static synchronized void init(Context context) {
        if (!initialised && context != null) {
            PDFBoxResourceLoader.init(context.getApplicationContext());
            initialised = true;
        }
    }

    public List<PositionedText> extract(Context context, InputStream inputStream) throws IOException {
        init(context);
        List<PositionedText> glyphs = new ArrayList<>();
        PDDocument document = null;
        try {
            document = PDDocument.load(inputStream);
            GlyphStripper stripper = new GlyphStripper(glyphs);
            stripper.setSortByPosition(true);
            stripper.getText(document);
        } finally {
            if (document != null) {
                try {
                    document.close();
                } catch (IOException e) {
                    Log.d(TAG, "Unable to close PDF", e);
                }
            }
        }
        return glyphs;
    }

    public boolean hasUsableTextLayer(List<PositionedText> glyphs) {
        if (glyphs == null) {
            return false;
        }
        int visible = 0;
        for (PositionedText glyph : glyphs) {
            if (glyph != null && !glyph.isBlank()) {
                visible++;
                if (visible >= 20) {
                    return true;
                }
            }
        }
        return false;
    }

    private static class GlyphStripper extends PDFTextStripper {
        private final List<PositionedText> glyphs;
        private int pageIndex;

        GlyphStripper(List<PositionedText> glyphs) throws IOException {
            super();
            this.glyphs = glyphs;
        }

        @Override
        protected void startPage(PDPage page) throws IOException {
            pageIndex = Math.max(getCurrentPageNo() - 1, 0);
            super.startPage(page);
        }

        @Override
        protected void writeString(String text, List<TextPosition> textPositions) {
            if (textPositions == null) {
                return;
            }
            for (TextPosition position : textPositions) {
                String unicode = position.getUnicode();
                if (unicode == null || unicode.isEmpty()) {
                    continue;
                }
                float x = position.getXDirAdj();
                float y = position.getYDirAdj();
                float width = position.getWidthDirAdj();
                float height = position.getHeightDir();
                float fontSize = position.getFontSizeInPt();
                if (unicode.length() == 1) {
                    glyphs.add(new PositionedText(unicode, x, y, width, height, fontSize, pageIndex));
                } else {
                    float charWidth = width / unicode.length();
                    for (int i = 0; i < unicode.length(); i++) {
                        glyphs.add(new PositionedText(String.valueOf(unicode.charAt(i)),
                                x + i * charWidth, y, charWidth, height, fontSize, pageIndex));
                    }
                }
            }
        }
    }
}
