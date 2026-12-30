package com.garethevans.church.opensongtablet.filemanagement;

/**
 * Detects PDF and image files from their first bytes.
 * OpenSong songs often have no file extension, so the name alone is not enough.
 */
public final class SongContentType {

    public static final String PDF = "PDF";
    public static final String IMG = "IMG";

    private SongContentType() {}

    public static String fromHeader(byte[] header, int length) {
        if (header == null || length <= 0) {
            return null;
        }
        int n = Math.min(length, header.length);
        if (startsWith(header, n, new byte[] {'%', 'P', 'D', 'F'})) {
            return PDF;
        }
        if (n >= 8 && (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G') {
            return IMG;
        }
        if (n >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            return IMG;
        }
        if (startsWith(header, n, new byte[] {'G', 'I', 'F', '8'})) {
            return IMG;
        }
        if (n >= 12 && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
            return IMG;
        }
        if (n >= 2 && header[0] == 'B' && header[1] == 'M') {
            return IMG;
        }
        return null;
    }

    public static boolean isBinarySongType(String filetype) {
        return PDF.equals(filetype) || IMG.equals(filetype);
    }

    public static boolean looksLikeXml(String content) {
        if (content == null) {
            return false;
        }
        String trimmed = content.trim();
        return trimmed.startsWith("<") && trimmed.contains("<song");
    }

    private static boolean startsWith(byte[] header, int length, byte[] prefix) {
        if (length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (header[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
