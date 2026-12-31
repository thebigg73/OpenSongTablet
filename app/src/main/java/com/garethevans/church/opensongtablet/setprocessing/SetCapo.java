package com.garethevans.church.opensongtablet.setprocessing;

/**
 * A saved set stores only the preferred key. Capo stays on the song.
 * An empty set-item capo must not replace a capo that was loaded from the song.
 */
public final class SetCapo {

    private SetCapo() {
    }

    public static String normalize(String capo) {
        if (capo == null) {
            return "";
        }
        return capo.replaceAll("\\D", "").trim();
    }

    public static boolean isPresent(String capo) {
        String normalized = normalize(capo);
        return !normalized.isEmpty() && !"0".equals(normalized);
    }

    /**
     * Prefer the capo already on the song. Use the stored song capo only when
     * the song itself has none.
     */
    public static String capoForDisplay(String songCapo, String storedCapo) {
        if (isPresent(songCapo)) {
            return normalize(songCapo);
        }
        if (isPresent(storedCapo)) {
            return normalize(storedCapo);
        }
        return "";
    }

    public static boolean cacheKeepsCapo(String cacheXml, String originalCapo) {
        if (!isPresent(originalCapo)) {
            return true;
        }
        return normalize(originalCapo).equals(storedCapo(cacheXml));
    }

    public static String storedCapo(String xml) {
        if (xml == null) {
            return "";
        }
        int start = xml.indexOf("<capo");
        if (start < 0) {
            return "";
        }
        int textStart = xml.indexOf('>', start);
        int end = xml.indexOf("</capo>", textStart);
        if (textStart < 0 || end < 0) {
            return "";
        }
        return normalize(xml.substring(textStart + 1, end));
    }
}
