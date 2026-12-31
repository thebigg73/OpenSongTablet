package com.garethevans.church.opensongtablet.pdf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.util.SparseArray;
import android.util.SparseIntArray;

import androidx.annotation.RequiresApi;

import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.garethevans.church.opensongtablet.pdf.chart.ChordChartParser;
import com.garethevans.church.opensongtablet.pdf.chart.ChordChartSong;
import com.garethevans.church.opensongtablet.pdf.chart.PdfSongImporter;
import com.garethevans.church.opensongtablet.pdf.chart.PositionedText;
import com.google.android.gms.tasks.Task;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class OCR {

    private ArrayList<String> pdfPages;
    private int pageCount;
    private String filename = null;
    private final Context context;
    private final MainActivityInterface mainActivityInterface;
    private final String TAG = "OCR", blockSplitStart = "__BLOCKSTART_", blockSplitEnd = "_BLOCKEND_",
            blockSplitStartFinal = "_BLOCKSTARTFINAL__", blockSplitEndFinal = "_BLOCKENDFINAL__";
    private int pageHeightRunning = 0, maxTop = 0, totalLineHeight = 0, totalLineCount = 0;
    private ChordChartSong extractedSong;
    private boolean alreadyFormatted;
    private final List<PositionedText> ocrGlyphs = Collections.synchronizedList(new ArrayList<PositionedText>());

    public OCR(Context c) {
        context = c;
        mainActivityInterface = (MainActivityInterface) c;
    }
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public void getTextFromPDF(String folder, String filename, boolean useCropped) {
        // Prefer the PDF text layer when the file is digitally generated (SongSelect).
        // Fall back to OCR for scans and image-only PDFs.

        this.filename = filename;
        extractedSong = null;
        alreadyFormatted = false;
        ocrGlyphs.clear();

        mainActivityInterface.getThreadPoolExecutor().execute(() -> {
            Uri uri = mainActivityInterface.getStorageAccess().getUriForItem("Songs", folder, filename);
            ChordChartSong song = new PdfSongImporter().tryImport(context, uri);
            if (song != null && song.usable) {
                extractedSong = song;
                alreadyFormatted = true;
                pdfPages = new ArrayList<>();
                pdfPages.add(song.lyrics);
                mainActivityInterface.getMainHandler().post(this::runCompleteTask);
            } else {
                mainActivityInterface.getMainHandler().post(() -> extractPdfWithOcr(folder, filename, useCropped));
            }
        });
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void extractPdfWithOcr(String folder, String filename, boolean useCropped) {
        // This uses most bits of the ProcessSong methods used to display the pdf as an image
        // However we will iterate through each page and send the bitmap off for ocr recognition
        // It also processes images (png, jpg, gif) and camera intents using the same logic with 1 page

        this.filename = filename;

        pdfPages = new ArrayList<>();

        // Get the pdf uri
        Uri uri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",folder,filename);

        // Get the parcel file descriptor
        ParcelFileDescriptor parcelFileDescriptor = mainActivityInterface.getProcessSong().getPDFParcelFileDescriptor(uri);

        // Get the pdf renderer
        PdfRenderer pdfRenderer = mainActivityInterface.getProcessSong().getPDFRenderer(parcelFileDescriptor);

        // Get the page count
        pageCount = mainActivityInterface.getProcessSong().getPDFPageCount(pdfRenderer);

        if (parcelFileDescriptor!=null && pdfRenderer!=null && pageCount>0) {
            // Good to continue!

            PdfRenderer.Page currentPage;
            Bitmap bmp;

            for (int i=0; i<pageCount; i++) {
                // Get the currentPDF page
                currentPage = mainActivityInterface.getProcessSong().getPDFPage(pdfRenderer,i);

                // Get the currentPDF size
                ArrayList<Integer> pdfSize = mainActivityInterface.getProcessSong().getPDFPageSize(currentPage, useCropped);

                // Get a scaled Bitmap size
                ArrayList<Integer> bmpSize = mainActivityInterface.getProcessSong().getBitmapScaledSize(pdfSize,1200,1600,"Y");

                // Get a scaled bitmap for these sizes
                bmp = mainActivityInterface.getProcessSong().createBitmapFromPage(bmpSize,currentPage,false, useCropped);

                // Send this page off for processing.  The onSuccessListener knows when it is done
                extractTextFromBitmap(bmp, i);

                currentPage.close();
            }
            try {
                pdfRenderer.close();
                parcelFileDescriptor.close();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public void getTextFromImageFile(String folder, String filename) {
        extractedSong = null;
        alreadyFormatted = false;
        ocrGlyphs.clear();
        Uri uri = mainActivityInterface.getStorageAccess().getUriForItem("Songs",folder,filename);
        Bitmap bitmap = mainActivityInterface.getProcessSong().getBitmapFromUri(uri,0,0);
        getTextFromImage(bitmap);
    }

    public void getTextFromImage(Bitmap bmp) {
        // Just a plain jpg, png or gif converted to a bitmap
        // Pretending it is from a 1 page pdf
        extractedSong = null;
        alreadyFormatted = false;
        ocrGlyphs.clear();
        pdfPages = new ArrayList<>();
        pageCount = 1;
        if (bmp!=null) {
            extractTextFromBitmap(bmp, 0);
        }
    }

    public void getTextFromCamera(Uri uri) {
        // The camera saves to Backgrounds/camera_capture.png (_cache) received in the call
        // Pretending it is from a 1 page pdf
        extractedSong = null;
        alreadyFormatted = false;
        ocrGlyphs.clear();
        pdfPages = new ArrayList<>();
        pageCount = 1;
        Bitmap bmp = mainActivityInterface.getProcessSong().getBitmapFromUri(uri,0,0);
        if (bmp!=null) {
            extractTextFromBitmap(bmp, 0);
        }
    }

    private void extractTextFromBitmap(Bitmap bmp, int page) {
        int pageHeightToAdd = (page) * bmp.getHeight();
        maxTop = pageHeightToAdd; // 0 for first page
        final int currpage = page;
        InputImage image = InputImage.fromBitmap(bmp, 0);
        TextRecognizer textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        Task<Text> task = textRecognizer.process(image);
        task.addOnSuccessListener(text -> {
            collectOcrElements(text, page, pageHeightToAdd);

            // Use an array where the index is the top position
            SparseArray<String> stringSparseArray = new SparseArray<>();

            for (Text.TextBlock block : text.getTextBlocks()) {
                for (Text.Line line : block.getLines()) {
                    String lineText = line.getText();
                    Rect lineFrame = line.getBoundingBox();
                    int top = pageHeightToAdd;
                    int left = 0;
                    int right = 0;
                    if (lineFrame != null) {
                        int currentTop = lineFrame.top + pageHeightToAdd;
                        left = lineFrame.left;
                        right = lineFrame.right;

                        // 1. Determine if THIS block is a chord or lyric before merging
                        boolean currentIsChord = mainActivityInterface.getConvertTextSong().convertText(lineText).startsWith(".");

                        int targetKey = currentTop;
                        int fudge = 10;

                        for (int i = 0; i < stringSparseArray.size(); i++) {
                            int existingTop = stringSparseArray.keyAt(i);
                            if (Math.abs(existingTop - currentTop) < fudge) {

                                // 2. CHECK: Only merge if the existing line is the same type
                                // We use the first character of the existing line to check ('.' for chords, ' ' for lyrics)
                                String existingText = stringSparseArray.get(existingTop);
                                boolean existingIsChord = existingText.contains(blockSplitEndFinal + ".");

                                if (currentIsChord == existingIsChord) {
                                    targetKey = existingTop;
                                    break;
                                }
                            }
                        }
                        top = targetKey;
                    }

                    String currLine = stringSparseArray.get(top, "");
                    String newLine = (currLine+blockSplitStart+left+blockSplitStartFinal+blockSplitEnd+right+blockSplitEndFinal+lineText);
                    Log.d(TAG,"top:"+top+"  newLine:"+newLine);
                    stringSparseArray.put(top,newLine);
                    maxTop = Math.max(maxTop,top);
                }
            }

            // Now we have the lines in the correct order (by top position)
            // Try to merge lines that have similar tops (within fudge)
            int lastTop = 0;
            // Work out the fudge factor based on average line height
            int fudge = 10;
            if (totalLineCount!=0) {
                float avHeight = (float)totalLineHeight/(float)totalLineCount;
                fudge = Math.round((0.5f*avHeight));
            }


            SparseArray<String> tidiedLines = new SparseArray<>();
            for (int x=0; x<maxTop+1; x++) {
                if (stringSparseArray.get(x,null)!=null) {
                    if (x<lastTop+fudge) {
                        // Merge to lastTop
                        String prevVal = tidiedLines.get(lastTop,"");
                        tidiedLines.put(lastTop,(prevVal+" "+stringSparseArray.get(x)).trim());
                    } else {
                        // New line
                        tidiedLines.put(x,stringSparseArray.get(x));
                        lastTop = x;
                    }
                }
            }

            StringBuilder textFromLinesArray = new StringBuilder();
            int minHPos = 1000;

            for (int x=0; x<maxTop+1; x++) {
                StringBuilder thisLine = new StringBuilder();
                try {
                    if (tidiedLines.get(x, null) != null) {
                        // This line has each section with the left position inside
                        // We need to do this to add them back in the correct order
                        String[] blocks = tidiedLines.get(x).split(blockSplitStart);
                        SparseArray<String> horizontalArray = new SparseArray<>();
                        SparseIntArray horizontalEndPosArray = new SparseIntArray();
                        int maxHPos = 0;
                        for (String block : blocks) {
                            // Get the horizontal pos
                            if (block.contains(blockSplitEnd)) {
                                String startHPos_String = block.substring(0, block.indexOf(blockSplitStartFinal)).replace(blockSplitStart, "").replace(blockSplitStartFinal, "").replaceAll("\\D", "");
                                String endHPos_String = block.substring(block.indexOf(blockSplitEnd), block.indexOf(blockSplitEndFinal)).replace(blockSplitEnd, "").replace(blockSplitEndFinal, "").replaceAll("\\D", "");
                                int hposStart = 0;
                                int hposEnd = 0;
                                if (!startHPos_String.isEmpty()) {
                                    hposStart = Integer.parseInt(startHPos_String);
                                    if (hposStart > -1 && hposStart < minHPos) {
                                        minHPos = hposStart;
                                    }
                                }
                                if (!endHPos_String.isEmpty()) {
                                    hposEnd = Integer.parseInt(endHPos_String);
                                }

                                String blockText = block.substring(block.indexOf(blockSplitEndFinal) + blockSplitEndFinal.length());

                                horizontalArray.put(hposStart, blockText);
                                horizontalEndPosArray.put(hposStart, hposEnd);
                                maxHPos = Math.max(hposStart, maxHPos);

                            }
                        }

                        int lastHPosEnd = 0;

                        for (int z = 0; z < maxHPos + 1; z++) {
                            if (horizontalArray.get(z, null) != null) {
                                String textBlock = horizontalArray.get(z);
                                int endPos = horizontalEndPosArray.get(z);

                                if (z < minHPos) {
                                    minHPos = z;
                                }

                                int numChars = textBlock.length();

                                float spacePerChar;
                                if (endPos != 0) {
                                    spacePerChar = (endPos - z) / (float) numChars;
                                    // How far away from the last position are we starting?
                                    // This tries to guess extra spaces needed
                                    if (z > lastHPosEnd && lastHPosEnd >= minHPos) {
                                        float extraSpace = z - lastHPosEnd;
                                        int numberOfSpaces = Math.round(extraSpace / spacePerChar);
                                        StringBuilder stringBuilder = new StringBuilder();
                                        for (int y = 0; y < numberOfSpaces; y++) {
                                            stringBuilder.append(" ");
                                        }
                                        textBlock = stringBuilder + textBlock;
                                    }
                                }

                                lastHPosEnd = endPos;

                                thisLine.append(textBlock).append(" ");
                            }
                        }
                        Log.d(TAG, "thisLine:" + thisLine);
                        textFromLinesArray.append(thisLine).append("\n");
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            try {
                pdfPages.add(currpage, textFromLinesArray.toString());
            } catch (Exception e) {
                e.printStackTrace();
            }
            pageHeightRunning = maxTop;
            if (pdfPages.size()==pageCount) {
                // We're done
                maybeReplaceOcrPagesWithAlignedChart();
                runCompleteTask();
            }
        });
        task.addOnFailureListener(e -> {
            pdfPages.add(currpage,"");
            Log.d(TAG,"Error on page "+currpage);
            if (pdfPages.size()==pageCount) {
                // We're done
                maybeReplaceOcrPagesWithAlignedChart();
                runCompleteTask();
            }
        });
    }

    private void collectOcrElements(Text text, int page, int pageHeightToAdd) {
        for (Text.TextBlock block : text.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                List<Text.Element> elements = line.getElements();
                if (elements == null || elements.isEmpty()) {
                    Rect box = line.getBoundingBox();
                    if (box != null) {
                        ocrGlyphs.add(new PositionedText(line.getText(), box.left, box.top + pageHeightToAdd,
                                box.width(), box.height(), box.height(), page));
                    }
                    continue;
                }
                for (Text.Element element : elements) {
                    Rect box = element.getBoundingBox();
                    if (box == null) {
                        continue;
                    }
                    ocrGlyphs.add(new PositionedText(element.getText(), box.left, box.top + pageHeightToAdd,
                            box.width(), box.height(), box.height(), page));
                }
            }
        }
    }

    private void maybeReplaceOcrPagesWithAlignedChart() {
        if (ocrGlyphs.isEmpty()) {
            return;
        }
        try {
            ChordChartSong song = new ChordChartParser().parse(new ArrayList<>(ocrGlyphs));
            if (song != null && song.usable) {
                extractedSong = song;
                alreadyFormatted = true;
                pdfPages = new ArrayList<>();
                pdfPages.add(song.lyrics);
            }
        } catch (Exception e) {
            Log.d(TAG, "OCR box alignment failed, keeping original OCR text", e);
        }
    }

    private void runCompleteTask() {
        // Get a filename
        if (filename==null) {
            // Send the song filename as it currently exists - camera pics set this separately
            filename = mainActivityInterface.getSong().getFilename();
        }
        // Send the array of pages to the Bottom sheet for the user to decide what to do
        PDFExtractBottomSheet pdfExtractBottomSheet = new PDFExtractBottomSheet(pdfPages,filename, extractedSong, alreadyFormatted);
        pdfExtractBottomSheet.show(mainActivityInterface.getMyFragmentManager(),"PDFExtractBottomSheet");
        filename = null;
        extractedSong = null;
        alreadyFormatted = false;
    }
}
