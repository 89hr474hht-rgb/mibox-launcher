package com.gathin.launchos.tv;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;

import java.util.Locale;

/**
 * The sheet that lists a stream's audio tracks or its subtitles, for channels, films and episodes. The language
 * chosen is remembered (Options) and asked for first by every later stream; so is "no subtitles".
 */
final class TrackSheet {
    private TrackSheet() {
    }

    /** closed: told when the sheet goes, or at once when there was nothing to choose. */
    static void show(Activity a, Player player, int type, Runnable closed) {
        boolean text = type == C.TRACK_TYPE_TEXT;
        Dialog d = GroupOptions.dialog(a, R.layout.dialog_group);
        ((TextView) d.findViewById(R.id.dialog_title)).setText(text ? R.string.osd_subs : R.string.osd_audio);
        d.findViewById(R.id.dialog_sub).setVisibility(View.GONE);
        LinearLayout body = d.findViewById(R.id.dialog_body);
        TrackSelectionParameters params = player.getTrackSelectionParameters();
        View focus = null;
        int count = 0;
        if (text) {
            boolean off = params.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT);
            TextView none = GroupOptions.action(a, body, off ? R.drawable.ic_check : R.drawable.ic_subtitles,
                    a.getString(R.string.osd_subs_off), () -> {
                        player.setTrackSelectionParameters(params.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build());
                        Options.setSubtitles(a, Options.SUBTITLES_OFF);
                        d.dismiss();
                    });
            if (off) focus = none;
        }
        for (Tracks.Group g : player.getCurrentTracks().getGroups()) {
            if (g.getType() != type) continue;
            for (int i = 0; i < g.length; i++) {
                if (!g.isTrackSupported(i)) continue;
                count++;
                int index = i;
                Format f = g.getTrackFormat(i);
                boolean selected = g.isTrackSelected(i) && !params.disabledTrackTypes.contains(type);
                TextView t = GroupOptions.action(a, body, selected ? R.drawable.ic_check
                        : text ? R.drawable.ic_subtitles : R.drawable.ic_audio, label(a, f, count), () -> {
                    String language = language(f);
                    TrackSelectionParameters.Builder b = params.buildUpon().setTrackTypeDisabled(type, false)
                            .setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), index));
                    if (text) {
                        b.setPreferredTextLanguage(language);
                        Options.setSubtitles(a, language);
                    } else {
                        b.setPreferredAudioLanguage(language);
                        Options.setAudioLanguage(a, language);
                    }
                    player.setTrackSelectionParameters(b.build());
                    d.dismiss();
                });
                if (selected) focus = t;
            }
        }
        if (count == 0) {
            // Nothing to choose: say so, without a menu.
            Notice.show(a, a.getString(text ? R.string.osd_no_subs : R.string.osd_no_audio), false);
            closed.run();
            return;
        }
        d.setOnDismissListener(x -> closed.run());
        d.show();
        if (focus == null && body.getChildCount() > 0) focus = body.getChildAt(0);
        if (focus != null) focus.requestFocus();
    }

    /** The track's language, or null when the stream does not say: nothing to remember then. */
    private static String language(Format f) {
        return f.language == null || f.language.isEmpty() || f.language.equals("und") ? null : f.language;
    }

    /** "Français · 5.1", from the track's label or language. */
    private static String label(Activity a, Format f, int n) {
        String name = f.label;
        if (name == null || name.isEmpty()) name = language(f) == null ? a.getString(R.string.osd_track, n) : name(f.language);
        if (f.channelCount >= 6) return a.getString(R.string.osd_track_surround, name);
        if (f.channelCount == 2) return a.getString(R.string.osd_track_stereo, name);
        return name;
    }

    /** A language's name in French, with a capital; its code when Java does not know it. */
    static String name(String code) {
        String l = new Locale(code).getDisplayLanguage(Locale.FRANCE);
        return l.isEmpty() ? code : Character.toUpperCase(l.charAt(0)) + l.substring(1);
    }
}
