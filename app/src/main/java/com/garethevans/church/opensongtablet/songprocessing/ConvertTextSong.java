package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.LocaleList;

import androidx.annotation.NonNull;

import com.garethevans.church.opensongtablet.R;

import java.util.Locale;

public class ConvertTextSong {

    private final Context c;

    // This class is called when indexing text songs (ending in .txt or files that aren't xml, onsong or chordpro
    public ConvertTextSong(Context c) {
        this.c = c;
    }

    public String convertText(String oldtext) {
        StringBuilder newtext = new StringBuilder();

        try {
            // Split the whole thing into lines
            String[] lines = oldtext.split("\n");
            for (String l : lines) {

                // Fix lines that have tags [ ]
                l = fixTags(l);

                // Fix chord lines
                l = fixChordLines(l);

                // Fix tab lines
                l = fixTabLines(l);

                // If lines are just empty spaces, clear them
                if (!l.isEmpty() && l.trim().isEmpty()) {
                    l = "";
                }

                // Add the lines back
                newtext.append(l).append("\n");
            }
        } catch (Exception | OutOfMemoryError e) {
            e.printStackTrace();
        }
        String compiledtext = newtext.toString();

        // Remove any blank headings if they are redundant
        compiledtext = fixBlankHeadings(compiledtext);

        // Replace double line spaces with blank sections
        compiledtext = addInAutoSections(compiledtext);

        return compiledtext;
    }

    private String fixTags(String l) {
        // Look for potential headings but get rid of rogue spaces before and after
        if (l.contains("[") && l.contains("]") && l.length() < 15) {
            l = l.trim();
        }

        // Add closing tags if missing
        if (l.startsWith("[") && !l.contains("]")) {
            l = l+"]";
        }

        boolean alreadyheading = l.startsWith("[");
        if (!alreadyheading && l.trim().length() < 15) {
            boolean containsTag = false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                LocaleList list = Resources.getSystem().getConfiguration().getLocales();
                for (int i = 0; i < list.size(); i++) {
                    containsTag |= stringContainsTag(list.get(i), l);
                }
            } else {
                //noinspection
                Resources system = Resources.getSystem();
                Locale locale;
                if (system == null) {
                    locale = Locale.getDefault();
                } else {
                    locale = system.getConfiguration().locale;
                }
                containsTag = stringContainsTag(locale, l);
            }
            if (containsTag) {
                // Remove any colons and white space
                l = l.replace(":", "");
                l = l.trim();
                // Add the tag braces
                l = "[" + l + "]";
                //Remove any double braces
                l = l.replace("[[", "[");
                l = l.replace("]]", "]");
                l = l.replace("[(","[");
                l = l.replace(")]","]");
                // IV - Fix chordpro tags converted from comments
                l = l.replace("[;","[");
            }
        }

        return l;
    }

    private boolean stringContainsTag(Locale locale, String line) {
        Resources res = getLocalizedResources(locale);
        return SectionHeadingAliases.containsAny(line, SectionHeadingAliases.verse(c)) ||
                SectionHeadingAliases.containsAny(line, SectionHeadingAliases.chorus(c)) ||
                SectionHeadingAliases.containsAny(line, SectionHeadingAliases.bridge(c)) ||
                line.contains(res.getString(R.string.ending)) ||
                line.contains(res.getString(R.string.instrumental)) || line.contains(res.getString(R.string.interlude)) ||
                line.contains(res.getString(R.string.intro)) ||
                SectionHeadingAliases.containsAny(line, SectionHeadingAliases.prechorus(c)) ||
                line.contains(res.getString(R.string.refrain)) ||
                SectionHeadingAliases.containsAny(line, SectionHeadingAliases.tag(c)) ||
                line.contains(res.getString(R.string.reprise)) ||
                line.contains("Vers") || line.contains("Vorspiel") || line.contains("Zwischenteil") ||
                line.contains("Markierung") || line.contains("Chorus");
    }

    @NonNull
    private Resources getLocalizedResources(Locale desiredLocale) {
        Configuration conf = c.getResources().getConfiguration();
        conf = new Configuration(conf);
        conf.setLocale(desiredLocale);
        Context localizedContext = c.createConfigurationContext(conf);
        return localizedContext.getResources();
    }

    private String fixChordLines(String l) {
        if (l.startsWith(".")) return l; // Already handled by the anchor logic in the OCR or already a chord line

        // Look for chord lines
        if (!l.trim().startsWith(".") && !l.trim().startsWith("[") && !l.trim().startsWith(";") && !l.trim().startsWith("-")) {
            // Do this by splitting the line into sections split by space
            String[] possiblechordline = l.split(" ");
            // Go through each split bit and get the length of the non empty ones.  We'll then average the lengths
            int numnonempties = 0;
            int totalsize = 0;
            for (String ch : possiblechordline) {
                if (!ch.trim().isEmpty()) {
                    numnonempties += 1;
                    totalsize += ch.trim().length();
                }
            }
            // Get the average length of the bits
            if (numnonempties > 0 && totalsize > 0) {
                float avlength = (float) totalsize / (float) numnonempties;
                float percentageused = ((float)totalsize/(float)l.length())*100;

                // To try and identify chords, experience shows that the average length is
                // less than 2.4 or that the percentage used is less than 25%
                // Or if it contains some 7th chord endings or #

                // I will up the average length to 2.8 and percentage used to 28%
                // This will help catch quick change chords
                boolean containsSomeChords = l.contains("m7") || l.contains("maj7") || l.contains("#");
                if (avlength <= 2.8 || percentageused < 28 || containsSomeChords) {
                    // Likely a chord line, so add a "."
                    l = "." + l;
                } else {
                    // Likely a lyric line, so add a " "
                    if (!l.startsWith(" ")) {
                        l = " " + l;
                    }
                }
            }
        }
        return l;
    }

    private String fixTabLines(String l) {
        // Look for tab lines
        if (l.contains("|") && l.contains("-")) {
            // Does line start with string tuning?
            String b = l.trim().replaceFirst(";","");
            boolean isstring = (b.startsWith("A") || b.startsWith("B") || b.startsWith("D") ||
                    b.startsWith("E") || b.startsWith("e") || b.startsWith("G") || b.startsWith("C"));

            boolean isdrum = b.startsWith("Bd") || b.startsWith("BD") || b.startsWith("Sn") || b.startsWith("SN") ||
                    b.startsWith("CC") || b.startsWith("HH") || b.startsWith("Rd") || b.startsWith("T1") ||
                    b.startsWith("T2") || b.startsWith("T3") || b.startsWith("FT") || b.startsWith("Hf") ||
                    b.startsWith("FH");

            if (l.startsWith(";")) {
                l = l.replaceFirst(";","");
            }

            // Check we have a tab start of | after the string tuning and before -
            if ((isstring || isdrum) && l.indexOf("-")<4 && l.indexOf("|")>l.indexOf("-")) {
                if (l.indexOf("-")<4) {
                    l = l.replaceFirst("-", "|-");
                } else if (l.indexOf(" ")<4) {
                    l = l.replaceFirst(" ", "|");
                }
            }

            if (l.trim().indexOf("|") < 4 || isstring || isdrum) {
                String gstring = l.substring(0, l.indexOf("|")).trim();
                String tab = l.substring(l.indexOf("|")).trim();
                // make sure string is two characters long
                if (gstring.length() < 2) {
                    gstring = gstring + " ";
                }
                // add a comment tag
                if (!gstring.startsWith(";")) {
                    gstring = ";" + gstring;
                }

                l = gstring + tab;
            }
        }
        return l;
    }

    private String fixBlankHeadings(String compiledtext) {
        try {
            compiledtext = compiledtext.replace("[]\n[", "[");
            compiledtext = compiledtext.replace("[]\n\n[", "[");
            compiledtext = compiledtext.replace("[]\n \n[", "[");

            // If there isn't any tags declared, set up a verse tag
            if (!compiledtext.contains("[")) {
                compiledtext = "[" + c.getString(R.string.verse) + "]" + "\n" + compiledtext;
            }

            // Remove blank space lines after a tag
            compiledtext = compiledtext.replace("]\n\n","]\n");
            compiledtext = compiledtext.replace("\n\n\n","\n\n");

            // Add spaces to blank sections so they are seen as valid sections
            compiledtext = compiledtext.replace("[]","[ ]");

            return compiledtext;
        } catch (Exception | OutOfMemoryError e) {
            e.printStackTrace();
            return "";
        }
    }

    private String addInAutoSections(String compiledtext) {
        // Replace multiple line breaks with blank section
        compiledtext = compiledtext.replace("\n\n\n","\n\n\n[ ]\n");
        compiledtext = compiledtext.replace("\n \n \n","\n\n\n[ ]\n");
        compiledtext = compiledtext.replace("\n\n","\n\n[ ]\n");
        compiledtext = compiledtext.replace("\n \n","\n\n[ ]\n");

        // Replace multiple blank sections
        compiledtext = compiledtext.replace("[ ]\n[ ]\n[ ]\n[ ]\n[ ]\n","[ ]\n");
        compiledtext = compiledtext.replace("[ ]\n[ ]\n[ ]\n[ ]\n","[ ]\n");
        compiledtext = compiledtext.replace("[ ]\n[ ]\n[ ]\n","[ ]\n");
        compiledtext = compiledtext.replace("[ ]\n[ ]\n","[ ]\n");

        // Now replace blank sections that aren't needed (followed by section already)
        compiledtext = compiledtext.replace("\n\n\n[ ]\n[","\n\n\n[");
        compiledtext = compiledtext.replace("\n\n[ ]\n[","\n\n[");

        // Replace multiple blank sections (do again as we might have changed this above)
        compiledtext = compiledtext.replace("[ ]\n[ ]\n[ ]\n[ ]\n[ ]\n","[ ]\n");
        compiledtext = compiledtext.replace("[ ]\n[ ]\n[ ]\n[ ]\n","[ ]\n");
        compiledtext = compiledtext.replace("[ ]\n[ ]\n[ ]\n","[ ]\n");
        compiledtext = compiledtext.replace("[ ]\n[ ]\n","[ ]\n");

        return compiledtext;
    }
}