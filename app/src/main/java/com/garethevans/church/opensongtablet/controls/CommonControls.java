package com.garethevans.church.opensongtablet.controls;

import android.content.Context;
import android.util.Log;

import com.garethevans.church.opensongtablet.R;

import java.util.ArrayList;

public class CommonControls {

    // Holds the references for the common controls (page gestures, hot zones, pedals)
    // Page buttons are dealt with separately as they can't choose short/long press independently

    @SuppressWarnings({"unused","FieldCanBeLocal"})
    private final String TAG = "CommonControls";
    private final ArrayList<String> gestures, gestureDescriptions;

    public CommonControls(Context c) {
        gestures = new ArrayList<>();
        gestureDescriptions = new ArrayList<>();
        setGestures(c);
    }

    private void setGestures(Context c) {
        // Set the gesture names for storing in preferences
        // (used to be int for position, but was a pain in adding/removing options)

        // Set up the dropdown options
        String startstop = " (" + c.getString(R.string.start) + " / " + c.getString(R.string.stop) + ")";
        String showhide = " (" + c.getString(R.string.show) + " / " + c.getString(R.string.hide) + ")";
        String onoff = " (" + c.getString(R.string.on)+" / "+c.getString(R.string.off) + ")";
        String settings = " " + c.getString(R.string.settings);
        String autoscroll = c.getString(R.string.autoscroll);
        String metronome = c.getString(R.string.metronome);
        String pad = c.getString(R.string.pad);
        String divider = "---";

        // Set actions
        addString("",divider+" "+c.getString(R.string.set_lists)+" "+divider);
        addString("set",c.getString(R.string.set_current) + showhide);
        addString("inlineset",c.getString(R.string.set_inline) + showhide);
        addString("inlinesetsettings",c.getString(R.string.set_inline)+ settings);
        addString("addtoset",c.getString(R.string.add_song_to_set));
        addString("addtosetvariation",c.getString(R.string.variation_make));
        addString("exportset",c.getString(R.string.export_current_set));

        addString("","");

        // Song actions
        addString("",divider+" "+c.getString(R.string.song_actions)+" "+divider);
        addString("songmenu",c.getString(R.string.show_songs) + showhide);
        addString("scrolldown",c.getString(R.string.scroll_down));
        addString("scrollup",c.getString(R.string.scroll_up));
        addString("next",c.getString(R.string.next));
        addString("prev",c.getString(R.string.previous));
        addString("randomsong",c.getString(R.string.random_song));

        addString("","");

        // Song features
        addString("",divider+" "+c.getString(R.string.song_features)+" "+divider);
        addString("pad",pad+startstop);
        addString("padsettings",c.getString(R.string.pad)+settings);
        addString("metronome",metronome+startstop);
        addString("metronomesettings",c.getString(R.string.metronome)+settings);
        addString("drummer",c.getString(R.string.drummer)+startstop);
        addString("drummer_player",c.getString(R.string.drummer_player));
        addString("drummer_fill",c.getString(R.string.drummer_fill));
        addString("drummer_transition",c.getString(R.string.drummer_transition));
        addString("drummer_settings",c.getString(R.string.drummer_settings));
        addString("autoscroll",autoscroll+startstop);
        addString("autoscrollsettings",c.getString(R.string.autoscroll)+settings);
        addString("inc_autoscroll_speed",c.getString(R.string.inc_autoscroll_speed));
        addString("dec_autoscroll_speed",c.getString(R.string.dec_autoscroll_speed));
        addString("toggle_autoscroll_pause",c.getString(R.string.autoscroll_pause));
        addString("pad_autoscroll",pad + " & " + autoscroll+startstop);
        addString("pad_metronome",pad + " & " + metronome+startstop);
        addString("autoscroll_metronome",autoscroll + " & " + metronome+startstop);
        addString("pad_autoscroll_metronome",pad + " & " + autoscroll + " & " + metronome+startstop);
        addString("editsong",c.getString(R.string.edit));
        addString("share_song",c.getString(R.string.export)+" "+c.getString(R.string.song));
        addString("importoptions",c.getString(R.string.import_main));
        addString("importonline",c.getString(R.string.import_basic)+" "+c.getString(R.string.online_services));
        addString("refreshsong",c.getString(R.string.refresh_song));
        addString("link",c.getString(R.string.link));
        addString("stickynotes",c.getString(R.string.song_notes)+showhide);
        addString("stickynotessettings",c.getString(R.string.song_notes_edit));
        addString("highlight",c.getString(R.string.highlight)+showhide);
        addString("highlightedit",c.getString(R.string.highlight_info));
        addString("abc",c.getString(R.string.music_score));
        addString("abcedit",c.getString(R.string.music_score_info));

        addString("","");

        // Chords
        addString("",divider+" "+c.getString(R.string.chord_settings)+" "+divider);
        addString("transpose",c.getString(R.string.transpose));
        addString("transposesettings",c.getString(R.string.chord_settings));
        addString("chordfingerings",c.getString(R.string.chord_fingering)+showhide);
        addString("customchords",c.getString(R.string.custom_chords));
        addString("chordsettings",c.getString(R.string.chord_settings));

        addString("","");

        // Display
        addString("",divider+" "+c.getString(R.string.display)+" "+divider);
        addString("profiles",c.getString(R.string.profile));
        addString("showchords",c.getString(R.string.show_chords));
        addString("showcapo",c.getString(R.string.show_capo));
        addString("showlyrics",c.getString(R.string.show_lyrics));
        addString("curlybrackets",c.getString(R.string.curly_brackets_hide)+showhide);
        addString("curlybracketsdevice",c.getString(R.string.curly_brackets_hide)+" - "+c.getString(R.string.device)+" "+showhide);
        addString("filtersection",c.getString(R.string.filter_section) + " - "+ c.getString(R.string.on) +" / " + c.getString(R.string.off));
        addString("filtershow",c.getString(R.string.filter_section) + " - " + c.getString(R.string.show) + " / " + c.getString(R.string.hide));
        addString("theme",c.getString(R.string.theme_choose));
        addString("togglescale",c.getString(R.string.scale_auto));
        addString("autoscalesettings",c.getString(R.string.scaling_info));
        addString("pdfpage",c.getString(R.string.select_page));
        addString("invertpdf",c.getString(R.string.invert_PDF));
        addString("fonts",c.getString(R.string.font_choose));

        addString("","");

        // Controls
        addString("",divider+" "+c.getString(R.string.controls)+" "+divider);
        addString("gestures",c.getString(R.string.custom_gestures));
        addString("pedals",c.getString(R.string.pedal)+settings);

        addString("","");

        // Nearby
        addString("",divider+" "+c.getString(R.string.nearby_devices)+" "+divider);
        addString("nearby",c.getString(R.string.connections_advertise)+"/"+c.getString(R.string.connections_discover));
        addString("nearbysettings",c.getString(R.string.connections_connect)+settings);
        addString("nearbymessage1",c.getString(R.string.nearby_message)+" "+1);
        addString("nearbymessage2",c.getString(R.string.nearby_message)+" "+2);
        addString("nearbymessage3",c.getString(R.string.nearby_message)+" "+3);
        addString("nearbymessage4",c.getString(R.string.nearby_message)+" "+4);
        addString("nearbymessage5",c.getString(R.string.nearby_message)+" "+5);
        addString("nearbymessage6",c.getString(R.string.nearby_message)+" "+6);
        addString("nearbymessage7",c.getString(R.string.nearby_message)+" "+7);
        addString("nearbymessage8",c.getString(R.string.nearby_message)+" "+8);

        addString("","");

        // MIDI
        addString("",divider+" "+c.getString(R.string.midi)+" "+divider);
        addString("midi",c.getString(R.string.midi_send));
        addString("midiboard",c.getString(R.string.midi_board));
        addString("midisettings",c.getString(R.string.midi)+settings);
        addString("midisend",c.getString(R.string.midi_auto)+onoff);
        addString("beatbuddy",c.getString(R.string.beat_buddy)+settings);
        addString("beatbuddycontroller",c.getString(R.string.beat_buddy_control));
        addString("beatbuddystart",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.start));
        addString("beatbuddystop",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.stop));
        addString("beatbuddypause",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.pause));
        addString("beatbuddyaccent",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.accent));
        addString("beatbuddyfill",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.fill));
        addString("beatbuddytrans1",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.transition)+" 1");
        addString("beatbuddytrans2",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.transition)+" 2");
        addString("beatbuddytrans3",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.transition)+" 3");
        addString("beatbuddytransnext",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.transition)+" "+c.getString(R.string.next));
        addString("beatbuddytransprev",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.transition)+" "+c.getString(R.string.previous));
        addString("beatbuddytransexit",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.transition)+" "+c.getString(R.string.exit));
        addString("beatbuddyxtrans1",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.exclusive)+" "+c.getString(R.string.transition)+" 1");
        addString("beatbuddyxtrans2",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.exclusive)+" "+c.getString(R.string.transition)+" 2");
        addString("beatbuddyxtrans3",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.exclusive)+" "+c.getString(R.string.transition)+" 3");
        addString("beatbuddyxtransnext",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.exclusive)+" "+c.getString(R.string.transition)+" "+c.getString(R.string.next));
        addString("beatbuddyxtransprev",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.exclusive)+" "+c.getString(R.string.transition)+" "+c.getString(R.string.previous));
        addString("beatbuddyxtransexit",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.exclusive)+" "+c.getString(R.string.transition)+" "+c.getString(R.string.exit));
        addString("beatbuddyhalf",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.half_time));
        addString("beatbuddyhalfexit",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.half_time)+" "+c.getString(R.string.exit));
        addString("beatbuddydouble",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.double_time));
        addString("beatbuddydoubleexit",c.getString(R.string.beat_buddy)+" "+c.getString(R.string.double_time)+" "+c.getString(R.string.exit));
        addString("beatbuddyvolup",c.getString(R.string.beat_buddy)+ " " + c.getString(R.string.volume) + " +");
        addString("beatbuddyvoldown",c.getString(R.string.beat_buddy)+ " " + c.getString(R.string.volume) + " -");
        addString("beatbuddyvolhpup",c.getString(R.string.beat_buddy)+ " " + c.getString(R.string.volume_headphone) + " +");
        addString("beatbuddyvolhpdown",c.getString(R.string.beat_buddy)+ " " + c.getString(R.string.volume_headphone) + " -");
        addString("midiaction1",c.getString(R.string.midi_action)+" "+1);
        addString("midiaction2",c.getString(R.string.midi_action)+" "+2);
        addString("midiaction3",c.getString(R.string.midi_action)+" "+3);
        addString("midiaction4",c.getString(R.string.midi_action)+" "+4);
        addString("midiaction5",c.getString(R.string.midi_action)+" "+5);
        addString("midiaction6",c.getString(R.string.midi_action)+" "+6);
        addString("midiaction7",c.getString(R.string.midi_action)+" "+7);
        addString("midiaction8",c.getString(R.string.midi_action)+" "+8);
        addString("sysexstart",c.getString(R.string.midi_sysex)+" "+c.getString(R.string.start));
        addString("sysexstop", c.getString(R.string.midi_sysex)+" "+c.getString(R.string.stop));
        addString("midiclock",c.getString(R.string.midi_clock)+startstop);
        addString("midiclockburst", c.getString(R.string.midi_clock_short_burst)+onoff);

        addString("","");

        // Utilities
        addString("",divider+" "+c.getString(R.string.utilities)+" "+divider);
        addString("soundlevel",c.getString(R.string.sound_level_meter));
        addString("tuner",c.getString(R.string.tuner));
        addString("chorddetection",c.getString(R.string.chord_detection));
        addString("bible",c.getString(R.string.bible_verse));
        addString("audiorecorder",c.getString(R.string.audio_recorder));
        addString("audioplayer",c.getString(R.string.audio_player));
        addString("audioplayerpopup",c.getString(R.string.audio_player) + " (" + c.getString(R.string.popup) + ")");
        addString("multitrack",c.getString(R.string.multitrack_player));
        addString("webservermessages",c.getString(R.string.webserver_messages));

        addString("","");

        // Presentation controls (second screen)
        addString("",divider+" "+c.getString(R.string.connected_display)+" "+divider);
        addString("showlogo",c.getString(R.string.show_logo));
        addString("blankscreen", c.getString(R.string.blank_screen));
        addString("blackscreen", c.getString(R.string.black_screen));

        addString("","");

        // Exit
        addString("exit",c.getString(R.string.exit) + " " + c.getString(R.string.app_name));
    }

    private void addString(String gesture,String description) {
        gestures.add(gesture);
        gestureDescriptions.add(description);
    }

    public ArrayList<String> getGestures() {
        return gestures;
    }

    public ArrayList<String> getGestureDescriptions() {
        return gestureDescriptions;
    }

    public String getDescriptionFromCode(String code) {
        if (gestures!=null && gestureDescriptions!=null && !code.isEmpty() && gestures.contains(code)) {
            return gestureDescriptions.get(gestures.indexOf(code));
        } else {
            return "";
        }
    }

    public String getCodeFromDescription(String description) {
        Log.d(TAG,"getCodeFromDescription("+description+"):"+getGestures().get(gestureDescriptions.indexOf(description)));
        if (gestures!=null && gestureDescriptions!=null && !description.isEmpty() && gestureDescriptions.contains(description)) {
            return gestures.get(gestureDescriptions.indexOf(description));
        } else {
            return "";
        }
    }
}
