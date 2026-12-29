package com.garethevans.church.opensongtablet.pdf.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reconstructs an OpenSong chart from positioned glyphs/words.
 * Chord placement uses x coordinates rather than character-column counts,
 * so proportional fonts and differing chord/lyric indents stay aligned.
 */
public class ChordChartParser {

    private static final Pattern CHORD_TOKEN = Pattern.compile(
            "^[A-GH](?:#|b|♯|♭)?"
                    + "(?:maj|min|m|M|sus|add|dim|aug)?"
                    + "[0-9]{0,2}"
                    + "(?:(?:sus|add|maj|dim|aug|no)[0-9]{0,2})?"
                    + "(?:/[A-GH](?:#|b|♯|♭)?)?$");
    private static final Pattern REPEAT_TOKEN = Pattern.compile("^\\(?\\d+[xX]\\)?$");
    private static final Pattern BAR_TOKEN = Pattern.compile("^[|:]+$");
    private static final Pattern SECTION_HEADING = Pattern.compile(
            "^(VERS|VERSE|STROPHE|COUPLET|CHORUS|REFRAIN|KEHRVERS|BRIDGE|BRUCKE|BRÜCKE|"
                    + "INSTRUMENTAL|INSTR|INTRO|SCHLUSS|ENDING|OUTRO|CODA|TAG|"
                    + "PRE[- ]?CHORUS|PRECHORUS|INTERLUDE|ZWISCHENSPIEL|VAMP|TURNAROUND)"
                    + "(?:\\s+(\\d+))?$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern KEY_LINE = Pattern.compile(
            "(?i).*\\b(?:Key|Tonart)\\b.*");
    private static final Pattern CCLI_SONG = Pattern.compile(
            "(?i)CCLI\\s*(?:Song|Lied|Nr\\.?|No\\.?)?\\s*#?\\s*(\\d{4,})");
    private static final Pattern CCLI_LICENSE = Pattern.compile(
            "(?i)CCLI\\s*Licen[cs]e");
    private static final Pattern COPYRIGHT_LINE = Pattern.compile(
            ".*[©\\u00A9].*|.*\\(c\\)\\s*\\d{4}.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern PAGE_HEADER = Pattern.compile(
            "^.+\\s+-\\s+\\d+$");

    public ChordChartSong parse(List<PositionedText> items) {
        ChordChartSong song = new ChordChartSong();
        if (items == null || items.isEmpty()) {
            return song;
        }

        List<PositionedText> glyphs = normalizeItems(items);
        if (countVisibleChars(glyphs) < 20) {
            return song;
        }

        List<ChartLine> lines = reconstructLines(glyphs);
        if (lines.isEmpty()) {
            return song;
        }

        classifyAndCollectMetadata(lines, song);
        song.lyrics = buildOpenSongLyrics(lines);
        song.usable = song.hasLyrics() && looksLikeChart(lines);
        return song;
    }

    /**
     * Align chords to a lyric string using x coordinates.
     * Exposed for unit tests.
     */
    public String alignChordLine(String lyric, float[] lyricCharX, List<PositionedText> chords) {
        if (lyric == null) {
            lyric = "";
        }
        if (lyricCharX == null || lyricCharX.length != lyric.length()) {
            lyricCharX = evenlySpaced(lyric);
        }
        char[] chordChars = new char[Math.max(lyric.length(), 1)];
        for (int i = 0; i < chordChars.length; i++) {
            chordChars[i] = ' ';
        }

        List<PositionedText> ordered = new ArrayList<>(chords);
        Collections.sort(ordered, new Comparator<PositionedText>() {
            @Override
            public int compare(PositionedText a, PositionedText b) {
                return Float.compare(a.x, b.x);
            }
        });

        int occupiedUntil = 0;
        for (PositionedText chord : ordered) {
            String token = chord.text == null ? "" : chord.text.trim();
            if (token.isEmpty()) {
                continue;
            }
            int index = lyric.isEmpty() ? occupiedUntil : nearestLyricIndex(lyric, lyricCharX, chord.x);
            if (index < occupiedUntil) {
                index = occupiedUntil;
            }
            int needed = index + token.length();
            if (needed > chordChars.length) {
                char[] grown = new char[needed];
                for (int i = 0; i < grown.length; i++) {
                    grown[i] = i < chordChars.length ? chordChars[i] : ' ';
                }
                chordChars = grown;
            }
            for (int i = 0; i < token.length(); i++) {
                chordChars[index + i] = token.charAt(i);
            }
            occupiedUntil = index + token.length() + 1;
        }
        return new String(chordChars).replaceAll("\\s+$", "");
    }

    private List<PositionedText> normalizeItems(List<PositionedText> items) {
        List<PositionedText> glyphs = new ArrayList<>();
        for (PositionedText item : items) {
            if (item == null || item.text == null || item.text.isEmpty()) {
                continue;
            }
            if (item.text.length() == 1) {
                glyphs.add(item);
            } else {
                // Split words into approximate glyph boxes so alignment can land
                // on the syllable under the chord, not only the word start.
                float charWidth = item.width > 0f ? item.width / item.text.length() : Math.max(item.fontSize * 0.5f, 1f);
                for (int i = 0; i < item.text.length(); i++) {
                    glyphs.add(new PositionedText(
                            String.valueOf(item.text.charAt(i)),
                            item.x + i * charWidth,
                            item.y,
                            charWidth,
                            item.height,
                            item.fontSize,
                            item.page));
                }
            }
        }
        return glyphs;
    }

    private int countVisibleChars(List<PositionedText> glyphs) {
        int count = 0;
        for (PositionedText glyph : glyphs) {
            if (!glyph.isBlank()) {
                count++;
            }
        }
        return count;
    }

    private List<ChartLine> reconstructLines(List<PositionedText> glyphs) {
        List<ChartLine> lines = new ArrayList<>();
        int maxPage = 0;
        for (PositionedText glyph : glyphs) {
            maxPage = Math.max(maxPage, glyph.page);
        }
        for (int page = 0; page <= maxPage; page++) {
            List<PositionedText> pageGlyphs = new ArrayList<>();
            for (PositionedText glyph : glyphs) {
                if (glyph.page == page) {
                    pageGlyphs.add(glyph);
                }
            }
            lines.addAll(reconstructPageLines(pageGlyphs, page));
        }
        return lines;
    }

    private List<ChartLine> reconstructPageLines(List<PositionedText> pageGlyphs, int page) {
        List<ChartLine> lines = new ArrayList<>();
        if (pageGlyphs.isEmpty()) {
            return lines;
        }
        Collections.sort(pageGlyphs, new Comparator<PositionedText>() {
            @Override
            public int compare(PositionedText a, PositionedText b) {
                int byY = Float.compare(a.y, b.y);
                return byY != 0 ? byY : Float.compare(a.x, b.x);
            }
        });

        float medianHeight = medianHeight(pageGlyphs);
        float tolerance = Math.max(medianHeight * 0.45f, 2.2f);

        List<List<PositionedText>> clusters = new ArrayList<>();
        List<Float> clusterY = new ArrayList<>();
        for (PositionedText glyph : pageGlyphs) {
            int best = -1;
            float bestDist = Float.MAX_VALUE;
            for (int i = 0; i < clusters.size(); i++) {
                float dist = Math.abs(glyph.y - clusterY.get(i));
                if (dist <= tolerance && dist < bestDist) {
                    best = i;
                    bestDist = dist;
                }
            }
            if (best < 0) {
                List<PositionedText> cluster = new ArrayList<>();
                cluster.add(glyph);
                clusters.add(cluster);
                clusterY.add(glyph.y);
            } else {
                clusters.get(best).add(glyph);
                clusterY.set(best, averageY(clusters.get(best)));
            }
        }

        attachSuperscripts(clusters, clusterY, medianHeight);

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < clusters.size(); i++) {
            if (!clusters.get(i).isEmpty()) {
                order.add(i);
            }
        }
        Collections.sort(order, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                return Float.compare(clusterY.get(a), clusterY.get(b));
            }
        });

        for (int index : order) {
            ChartLine line = buildLine(clusters.get(index), page, clusterY.get(index));
            if (line != null && !line.text.trim().isEmpty()) {
                lines.add(line);
            }
        }
        mergeSplitSuperscriptChordLines(lines);
        return lines;
    }

    private void attachSuperscripts(List<List<PositionedText>> clusters, List<Float> clusterY, float medianHeight) {
        for (int i = 0; i < clusters.size(); i++) {
            List<PositionedText> cluster = clusters.get(i);
            if (cluster.isEmpty() || !isSuperscriptCluster(cluster, medianHeight)) {
                continue;
            }
            int target = -1;
            float best = Float.MAX_VALUE;
            for (int j = 0; j < clusters.size(); j++) {
                if (i == j || clusters.get(j).isEmpty() || isSuperscriptCluster(clusters.get(j), medianHeight)) {
                    continue;
                }
                float dy = clusterY.get(j) - clusterY.get(i);
                if (dy >= -0.5f && dy < medianHeight * 0.7f && dy < best && horizontallyTouches(cluster, clusters.get(j))) {
                    best = dy;
                    target = j;
                }
            }
            if (target >= 0) {
                clusters.get(target).addAll(cluster);
                cluster.clear();
            }
        }
    }

    private boolean isSuperscriptCluster(List<PositionedText> cluster, float medianHeight) {
        if (cluster.isEmpty()) {
            return false;
        }
        for (PositionedText glyph : cluster) {
            if (glyph.isBlank()) {
                continue;
            }
            if (!glyph.text.matches("[0-9#b♯♭]+")) {
                return false;
            }
            if (glyph.fontSize > medianHeight * 0.85f && glyph.height > medianHeight * 0.85f) {
                return false;
            }
        }
        return true;
    }

    private boolean horizontallyTouches(List<PositionedText> small, List<PositionedText> line) {
        for (PositionedText s : small) {
            for (PositionedText g : line) {
                if (g.isBlank()) {
                    continue;
                }
                float gap = s.x - g.right();
                if (gap >= -1.5f && gap <= Math.max(g.width, 4f) + 3f) {
                    return true;
                }
            }
        }
        return false;
    }

    private void mergeSplitSuperscriptChordLines(List<ChartLine> lines) {
        for (int i = 0; i < lines.size() - 1; i++) {
            ChartLine first = lines.get(i);
            ChartLine second = lines.get(i + 1);
            if (first.page != second.page) {
                continue;
            }
            if (isOnlyChordExtensions(first) && looksLikeChordLineText(second.text)) {
                ChartLine merged = mergeLines(first, second);
                lines.set(i, merged);
                lines.remove(i + 1);
                i--;
            } else if (looksLikeChordLineText(first.text) && isOnlyChordExtensions(second)
                    && Math.abs(second.y - first.y) < Math.max(first.height, 8f)) {
                ChartLine merged = mergeLines(first, second);
                lines.set(i, merged);
                lines.remove(i + 1);
                i--;
            }
        }
    }

    private boolean isOnlyChordExtensions(ChartLine line) {
        String[] tokens = line.text.trim().split("\\s+");
        if (tokens.length == 0) {
            return false;
        }
        for (String token : tokens) {
            if (!token.matches("[0-9]+")) {
                return false;
            }
        }
        return true;
    }

    private ChartLine mergeLines(ChartLine a, ChartLine b) {
        List<PositionedText> glyphs = new ArrayList<>();
        glyphs.addAll(a.glyphs);
        glyphs.addAll(b.glyphs);
        return buildLine(glyphs, a.page, Math.max(a.y, b.y));
    }

    private ChartLine buildLine(List<PositionedText> glyphs, int page, float y) {
        if (glyphs == null || glyphs.isEmpty()) {
            return null;
        }
        Collections.sort(glyphs, new Comparator<PositionedText>() {
            @Override
            public int compare(PositionedText a, PositionedText b) {
                return Float.compare(a.x, b.x);
            }
        });

        float avgWidth = averageWidth(glyphs);
        float spaceGap = Math.max(avgWidth * 0.38f, 1.1f);

        StringBuilder text = new StringBuilder();
        List<Float> charX = new ArrayList<>();
        List<PositionedText> tokens = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        float tokenX = 0f;
        float tokenRight = 0f;
        float tokenY = y;
        float tokenH = 0f;
        float tokenSize = 0f;
        boolean inToken = false;
        PositionedText previous = null;

        for (PositionedText glyph : glyphs) {
            if (glyph.text.isEmpty()) {
                continue;
            }
            boolean space = glyph.isBlank();
            if (previous != null && !space) {
                float gap = glyph.x - previous.right();
                boolean previousSpace = previous.isBlank();
                if (!previousSpace && gap > spaceGap) {
                    if (inToken) {
                        tokens.add(new PositionedText(token.toString(), tokenX, tokenY, Math.max(tokenRight - tokenX, 0.5f), tokenH, tokenSize, page));
                        token.setLength(0);
                        inToken = false;
                    }
                    text.append(' ');
                    charX.add(previous.right());
                }
            }
            if (space) {
                if (inToken) {
                    tokens.add(new PositionedText(token.toString(), tokenX, tokenY, Math.max(tokenRight - tokenX, 0.5f), tokenH, tokenSize, page));
                    token.setLength(0);
                    inToken = false;
                }
                if (text.length() == 0 || text.charAt(text.length() - 1) != ' ') {
                    text.append(' ');
                    charX.add(glyph.x);
                }
            } else {
                if (!inToken) {
                    tokenX = glyph.x;
                    tokenY = glyph.y;
                    tokenH = glyph.height;
                    tokenSize = glyph.fontSize;
                    inToken = true;
                }
                token.append(glyph.text);
                tokenRight = glyph.right();
                tokenH = Math.max(tokenH, glyph.height);
                text.append(glyph.text);
                charX.add(glyph.x);
            }
            previous = glyph;
        }
        if (inToken) {
            tokens.add(new PositionedText(token.toString(), tokenX, tokenY, Math.max(tokenRight - tokenX, 0.5f), tokenH, tokenSize, page));
        }

        ChartLine line = new ChartLine();
        line.page = page;
        line.y = y;
        line.height = averageHeight(glyphs);
        line.text = collapseSpaces(text.toString());
        line.charX = toCharXArray(line.text, text.toString(), charX);
        line.glyphs = glyphs;
        line.tokens = mergeChordExtensions(tokens);
        line.text = rebuildTextFromTokens(line.tokens, line.text);
        line.charX = rebuildCharX(line);
        return line;
    }

    private List<PositionedText> mergeChordExtensions(List<PositionedText> tokens) {
        List<PositionedText> merged = new ArrayList<>();
        for (int i = 0; i < tokens.size(); i++) {
            PositionedText current = tokens.get(i);
            if (i + 1 < tokens.size()) {
                PositionedText next = tokens.get(i + 1);
                if (looksLikeChordToken(current.text) && next.text.matches("[0-9]+")
                        && next.x - current.right() <= Math.max(current.width * 0.6f, 6f)) {
                    merged.add(new PositionedText(current.text + next.text, current.x, current.y,
                            next.right() - current.x, Math.max(current.height, next.height), current.fontSize, current.page));
                    i++;
                    continue;
                }
            }
            merged.add(current);
        }
        return merged;
    }

    private String rebuildTextFromTokens(List<PositionedText> tokens, String fallback) {
        if (tokens == null || tokens.isEmpty()) {
            return fallback;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(tokens.get(i).text);
        }
        return sb.toString();
    }

    private float[] rebuildCharX(ChartLine line) {
        // Keep original glyph x positions when the visible text still matches.
        if (line.charX != null && line.charX.length == line.text.length()) {
            return line.charX;
        }
        float[] xs = new float[line.text.length()];
        int tokenIndex = 0;
        int offset = 0;
        for (PositionedText token : line.tokens) {
            if (tokenIndex > 0) {
                if (offset < xs.length) {
                    xs[offset] = token.x - 1f;
                }
                offset++;
            }
            float charWidth = token.text.isEmpty() ? 1f : token.width / token.text.length();
            for (int i = 0; i < token.text.length() && offset < xs.length; i++) {
                xs[offset++] = token.x + i * charWidth;
            }
            tokenIndex++;
        }
        return xs;
    }

    private float[] toCharXArray(String collapsed, String raw, List<Float> rawX) {
        if (collapsed.equals(raw) && rawX.size() == collapsed.length()) {
            float[] xs = new float[rawX.size()];
            for (int i = 0; i < rawX.size(); i++) {
                xs[i] = rawX.get(i);
            }
            return xs;
        }
        // Fallback: map collapsed characters back onto raw positions.
        float[] xs = new float[collapsed.length()];
        int r = 0;
        for (int i = 0; i < collapsed.length(); i++) {
            while (r < raw.length() && raw.charAt(r) == ' ' && collapsed.charAt(i) != ' ') {
                r++;
            }
            xs[i] = r < rawX.size() ? rawX.get(r) : (i == 0 ? 0f : xs[i - 1] + 1f);
            r++;
        }
        return xs;
    }

    private String collapseSpaces(String text) {
        return text.replaceAll("[ \\t]+", " ").trim();
    }

    private void classifyAndCollectMetadata(List<ChartLine> lines, ChordChartSong song) {
        String firstPageTitle = null;
        for (int i = 0; i < lines.size(); i++) {
            ChartLine line = lines.get(i);
            String text = line.text.trim();
            line.kind = classify(line, i, lines, firstPageTitle, song);
            if (line.kind == LineKind.TITLE && firstPageTitle == null) {
                firstPageTitle = text;
                song.title = text;
            } else if (line.kind == LineKind.AUTHOR) {
                song.author = joinAuthor(song.author, text);
            } else if (line.kind == LineKind.KEYINFO) {
                parseKeyInfo(text, song);
            } else if (line.kind == LineKind.COPYRIGHT) {
                if (song.copyright.isEmpty()) {
                    song.copyright = text.replace("©", "").replace("\u00A9", "").trim();
                }
            } else if (line.kind == LineKind.CCLI) {
                Matcher matcher = CCLI_SONG.matcher(text);
                if (matcher.find() && song.ccli.isEmpty()) {
                    song.ccli = matcher.group(1);
                }
            }
        }
    }

    private LineKind classify(ChartLine line, int index, List<ChartLine> lines, String title, ChordChartSong song) {
        String text = line.text.trim();
        String upper = text.toUpperCase(Locale.ROOT);

        if (line.page > 0 && (PAGE_HEADER.matcher(text).matches()
                || (title != null && text.startsWith(title) && text.length() <= title.length() + 6))) {
            return LineKind.HEADER;
        }
        if (CCLI_LICENSE.matcher(text).find() || upper.contains("SONGSELECT")
                || upper.contains("WWW.CCLI.COM") || upper.contains("TERMS OF USE")) {
            return LineKind.FOOTER;
        }
        if (CCLI_SONG.matcher(text).find() && upper.contains("CCLI")) {
            return LineKind.CCLI;
        }
        if (COPYRIGHT_LINE.matcher(text).matches() || text.startsWith("©") || text.startsWith("\u00A9")) {
            return LineKind.COPYRIGHT;
        }
        if (KEY_LINE.matcher(text).matches() && (upper.contains("TEMPO") || upper.contains("TIME") || upper.contains("TAKT"))) {
            return LineKind.KEYINFO;
        }
        if (SECTION_HEADING.matcher(text).matches()) {
            return LineKind.SECTION;
        }
        if (looksLikeChordLine(line)) {
            return LineKind.CHORD;
        }
        if (line.page == 0 && song.title.isEmpty() && index < 3 && !looksLikeChordLine(line)) {
            return LineKind.TITLE;
        }
        if (line.page == 0 && !song.title.isEmpty() && song.author.isEmpty()
                && index < 6 && (text.contains("|") || looksLikeAuthorLine(text))) {
            return LineKind.AUTHOR;
        }
        if (line.page == 0 && index < 6 && looksLikeTranslatorLine(text)) {
            return LineKind.AUTHOR;
        }
        return LineKind.LYRIC;
    }

    private boolean looksLikeAuthorLine(String text) {
        return text.contains("|") && !looksLikeChordLineText(text) && text.length() < 80;
    }

    private boolean looksLikeTranslatorLine(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return lower.startsWith("deutsch:") || lower.startsWith("deutch:")
                || lower.startsWith("translation:") || lower.startsWith("übersetzung:")
                || lower.startsWith("ubersetzung:");
    }

    private boolean looksLikeChordLine(ChartLine line) {
        return looksLikeChordLineText(line.text) || tokensLookLikeChords(line.tokens);
    }

    private boolean looksLikeChordLineText(String text) {
        String[] tokens = text.trim().split("\\s+");
        if (tokens.length == 0 || (tokens.length == 1 && tokens[0].isEmpty())) {
            return false;
        }
        int chords = 0;
        int other = 0;
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            if (looksLikeChordToken(token) || BAR_TOKEN.matcher(token).matches() || REPEAT_TOKEN.matcher(token).matches()) {
                if (looksLikeChordToken(token)) {
                    chords++;
                }
            } else {
                other++;
            }
        }
        return chords > 0 && other == 0;
    }

    private boolean tokensLookLikeChords(List<PositionedText> tokens) {
        if (tokens == null || tokens.isEmpty()) {
            return false;
        }
        int chords = 0;
        int other = 0;
        for (PositionedText token : tokens) {
            String text = token.text.trim();
            if (looksLikeChordToken(text)) {
                chords++;
            } else if (!BAR_TOKEN.matcher(text).matches() && !REPEAT_TOKEN.matcher(text).matches()) {
                other++;
            }
        }
        return chords > 0 && other == 0;
    }

    static boolean looksLikeChordToken(String token) {
        if (token == null) {
            return false;
        }
        String trimmed = token.trim();
        if (trimmed.equalsIgnoreCase("N.C.") || trimmed.equalsIgnoreCase("NC")) {
            return true;
        }
        return CHORD_TOKEN.matcher(trimmed).matches();
    }

    private void parseKeyInfo(String text, ChordChartSong song) {
        Matcher key = Pattern.compile("(?i)(?:Key|Tonart)\\s*[-:]\\s*([A-GH](?:#|b|♯|♭)?m?)").matcher(text);
        if (key.find()) {
            song.key = key.group(1);
        }
        Matcher tempo = Pattern.compile("(?i)Tempo\\s*[-:]\\s*(\\d+)").matcher(text);
        if (tempo.find()) {
            song.tempo = tempo.group(1);
        }
        Matcher time = Pattern.compile("(?i)(?:Time|Takt)\\s*[-:]\\s*(\\d+\\s*/\\s*\\d+)").matcher(text);
        if (time.find()) {
            song.timeSig = time.group(1).replace(" ", "");
        }
    }

    private String joinAuthor(String existing, String addition) {
        String cleaned = addition.replaceFirst("(?i)^(deutsch|deutch|translation|übersetzung|ubersetzung)\\s*:\\s*", "").trim();
        cleaned = cleaned.replace(" | ", ", ").replace("|", ", ");
        if (existing == null || existing.isEmpty()) {
            return cleaned;
        }
        if (cleaned.isEmpty()) {
            return existing;
        }
        return existing + " / " + cleaned;
    }

    private String buildOpenSongLyrics(List<ChartLine> lines) {
        StringBuilder out = new StringBuilder();
        boolean wroteSection = false;
        for (int i = 0; i < lines.size(); i++) {
            ChartLine line = lines.get(i);
            if (line.kind == LineKind.TITLE || line.kind == LineKind.AUTHOR || line.kind == LineKind.KEYINFO
                    || line.kind == LineKind.COPYRIGHT || line.kind == LineKind.CCLI
                    || line.kind == LineKind.FOOTER || line.kind == LineKind.HEADER) {
                continue;
            }
            if (line.kind == LineKind.SECTION) {
                if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                    out.append('\n');
                }
                out.append(toOpenSongTag(line.text)).append('\n');
                wroteSection = true;
                continue;
            }
            if (line.kind == LineKind.CHORD) {
                ChartLine lyric = nextLyricLine(lines, i);
                if (lyric != null) {
                    if (!wroteSection) {
                        out.append("[V1]\n");
                        wroteSection = true;
                    }
                    String lyricText = lyric.text;
                    String chordLine = alignChordLine(lyricText, lyric.charX, chordTokens(line));
                    out.append('.').append(chordLine).append('\n');
                    out.append(' ').append(lyricText).append('\n');
                    lyric.consumed = true;
                } else {
                    if (!wroteSection) {
                        out.append("[V1]\n");
                        wroteSection = true;
                    }
                    out.append('.').append(line.text).append('\n');
                }
                continue;
            }
            if (line.kind == LineKind.LYRIC && !line.consumed) {
                if (!wroteSection) {
                    out.append("[V1]\n");
                    wroteSection = true;
                }
                out.append(' ').append(line.text).append('\n');
            }
        }
        return out.toString().trim() + (out.length() > 0 ? "\n" : "");
    }

    private ChartLine nextLyricLine(List<ChartLine> lines, int chordIndex) {
        for (int i = chordIndex + 1; i < lines.size(); i++) {
            ChartLine candidate = lines.get(i);
            if (candidate.kind == LineKind.HEADER || candidate.kind == LineKind.FOOTER) {
                continue;
            }
            if (candidate.kind == LineKind.LYRIC && !candidate.consumed) {
                return candidate;
            }
            return null;
        }
        return null;
    }

    private List<PositionedText> chordTokens(ChartLine line) {
        List<PositionedText> chords = new ArrayList<>();
        for (PositionedText token : line.tokens) {
            String text = token.text.trim();
            if (looksLikeChordToken(text) || BAR_TOKEN.matcher(text).matches() || REPEAT_TOKEN.matcher(text).matches()) {
                chords.add(token);
            }
        }
        if (chords.isEmpty()) {
            chords.addAll(line.tokens);
        }
        return chords;
    }

    String toOpenSongTag(String heading) {
        Matcher matcher = SECTION_HEADING.matcher(heading.trim());
        if (!matcher.matches()) {
            return "[" + heading.trim() + "]";
        }
        String name = matcher.group(1).toUpperCase(Locale.ROOT).replace("Ü", "U");
        String number = matcher.group(2);
        String code;
        if (name.startsWith("VERS") || name.startsWith("STRO") || name.startsWith("COUP")) {
            code = "V";
        } else if (name.startsWith("CHOR") || name.startsWith("REF") || name.startsWith("KEHR")) {
            code = "C";
        } else if (name.startsWith("BRID") || name.startsWith("BRUC")) {
            code = "B";
        } else if (name.startsWith("PRE")) {
            code = "P";
        } else if (name.startsWith("INST") || name.startsWith("ZWIS") || name.startsWith("INTER")) {
            code = "I";
        } else if (name.startsWith("INTRO")) {
            code = "I";
        } else if (name.startsWith("SCHLUSS") || name.startsWith("END") || name.startsWith("OUTRO")
                || name.startsWith("CODA") || name.startsWith("TAG")) {
            code = "T";
        } else {
            code = name.substring(0, 1);
        }
        return number == null ? "[" + code + "]" : "[" + code + number + "]";
    }

    private boolean looksLikeChart(List<ChartLine> lines) {
        int chords = 0;
        int lyrics = 0;
        int sections = 0;
        for (ChartLine line : lines) {
            if (line.kind == LineKind.CHORD) {
                chords++;
            } else if (line.kind == LineKind.LYRIC) {
                lyrics++;
            } else if (line.kind == LineKind.SECTION) {
                sections++;
            }
        }
        return lyrics > 0 && (chords > 0 || sections > 0);
    }

    private int nearestLyricIndex(String lyric, float[] lyricCharX, float chordX) {
        int firstContent = 0;
        while (firstContent < lyric.length() && lyric.charAt(firstContent) == ' ') {
            firstContent++;
        }
        if (firstContent >= lyric.length()) {
            return 0;
        }
        if (chordX <= lyricCharX[firstContent]) {
            return firstContent;
        }

        int best = firstContent;
        float bestDist = Math.abs(lyricCharX[firstContent] - chordX);
        for (int i = firstContent; i < lyric.length(); i++) {
            if (lyric.charAt(i) == ' ') {
                continue;
            }
            float dist = Math.abs(lyricCharX[i] - chordX);
            // Prefer the start of a syllable/word when distances are close.
            boolean wordStart = i == 0 || lyric.charAt(i - 1) == ' ' || lyric.charAt(i - 1) == '-';
            boolean bestWordStart = best == 0 || lyric.charAt(best - 1) == ' ' || lyric.charAt(best - 1) == '-';
            if (dist + 0.01f < bestDist || (Math.abs(dist - bestDist) <= 0.4f && wordStart && !bestWordStart)) {
                best = i;
                bestDist = dist;
            }
        }
        return best;
    }

    private float[] evenlySpaced(String lyric) {
        float[] xs = new float[lyric.length()];
        for (int i = 0; i < lyric.length(); i++) {
            xs[i] = i;
        }
        return xs;
    }

    private float medianHeight(List<PositionedText> glyphs) {
        List<Float> heights = new ArrayList<>();
        for (PositionedText glyph : glyphs) {
            if (!glyph.isBlank()) {
                heights.add(Math.max(glyph.height, glyph.fontSize));
            }
        }
        if (heights.isEmpty()) {
            return 10f;
        }
        Collections.sort(heights);
        return heights.get(heights.size() / 2);
    }

    private float averageY(List<PositionedText> glyphs) {
        float sum = 0f;
        int count = 0;
        for (PositionedText glyph : glyphs) {
            if (!glyph.isBlank()) {
                sum += glyph.y;
                count++;
            }
        }
        return count == 0 ? 0f : sum / count;
    }

    private float averageWidth(List<PositionedText> glyphs) {
        float sum = 0f;
        int count = 0;
        for (PositionedText glyph : glyphs) {
            if (!glyph.isBlank() && glyph.width > 0f) {
                sum += glyph.width;
                count++;
            }
        }
        return count == 0 ? 4f : sum / count;
    }

    private float averageHeight(List<PositionedText> glyphs) {
        float sum = 0f;
        int count = 0;
        for (PositionedText glyph : glyphs) {
            if (!glyph.isBlank()) {
                sum += Math.max(glyph.height, 1f);
                count++;
            }
        }
        return count == 0 ? 10f : sum / count;
    }

    private enum LineKind {
        TITLE, AUTHOR, KEYINFO, COPYRIGHT, CCLI, FOOTER, HEADER, SECTION, CHORD, LYRIC
    }

    private static class ChartLine {
        int page;
        float y;
        float height;
        String text = "";
        float[] charX = new float[0];
        List<PositionedText> glyphs = new ArrayList<>();
        List<PositionedText> tokens = new ArrayList<>();
        LineKind kind = LineKind.LYRIC;
        boolean consumed;
    }
}
