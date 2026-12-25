package com.gathin.tvhome.mibox;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One search for everything on the box LaunchOS knows: apps, its own settings, and what LaunchOS TV answers. */
public final class VisionSearchActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private EditText words;
    private LinearLayout list;
    private int asked;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Vision.BLACK);
        int side = Vision.px(this, 120);
        root.setPadding(side, Vision.px(this, 27), side, 0);
        words = new EditText(this);
        words.setHint("Appli, réglage, film, chaîne");
        words.setHintTextColor(Vision.IVORY_3);
        words.setTextColor(Vision.IVORY);
        words.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, Vision.HEADING);
        words.setTypeface(UiFonts.regular(this));
        words.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        words.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        words.setBackground(Edge.glass(this, 18, 0xFF14171D));
        words.setForeground(Edge.onFocus(this, 18));
        int pad = Vision.px(this, 16);
        words.setPadding(Vision.px(this, 14), pad, Vision.px(this, 14), pad);   // the text starts where the results' icons do
        root.addView(words, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView s = new ScrollView(this);
        s.setFocusable(false);
        s.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, pad, 0, Vision.px(this, 27));
        s.addView(list);
        root.addView(s);
        setContentView(root);
        words.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence t, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence t, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                main.removeCallbacks(search);
                main.postDelayed(search, 300);
            }
        });
        words.requestFocus();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        main.removeCallbacksAndMessages(null);
        work.shutdownNow();
    }

    private final Runnable search = this::search;

    private void search() {
        String q = words.getText().toString().trim();
        int id = ++asked;
        if (q.length() < 2) {
            list.removeAllViews();
            return;
        }
        work.execute(() -> {
            List<HomeApps.App> apps = new ArrayList<>();
            for (HomeApps.App a : VisionHome.installed(this)) if (matches(a.name, q)) apps.add(a);
            List<TvLink.Item> tv = TvLink.search(this, q);
            main.post(() -> {
                if (id == asked && !isDestroyed()) show(q, apps, tv);
            });
        });
    }

    private void show(String q, List<HomeApps.App> apps, List<TvLink.Item> tv) {
        list.removeAllViews();
        for (HomeApps.App a : apps) {
            list.addView(new Row(this, R.drawable.mibox_sym_grid_view, a.name, null, "Appli").click(() -> {
                VisionHome.opened(this, a.id);
                open(new Intent(Intent.ACTION_MAIN).setComponent(ComponentName.unflattenFromString(a.id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }));
        }
        for (int f = 0; f < VisionSettingsActivity.FAMILIES.length; f++) {
            int family = f;
            if (matches(VisionSettingsActivity.FAMILIES[f], q)) setting(VisionSettingsActivity.FAMILIES[f], null, family, null);
            for (Option o : options(f)) if (matches(o.label, q)) setting(o.label, VisionSettingsActivity.FAMILIES[f], family, o.key);
        }
        for (TvLink.Item i : tv) {
            list.addView(new Row(this, R.drawable.mibox_ic_play, i.title, i.subtitle, "live".equals(i.kind) ? "Chaîne" : "series".equals(i.kind) ? "Série" : "Film")
                    .click(() -> TvLink.open(this, i.kind, i.id)));
        }
        if (list.getChildCount() == 0) {
            TextView none = Vision.text(this, "Rien trouvé pour « " + q + " ».", Vision.BODY, Vision.IVORY_2, false);
            none.setPadding(Vision.px(this, 14), Vision.px(this, 10), 0, 0);
            list.addView(none);
        }
    }

    private void setting(String name, String of, int family, String key) {
        list.addView(new Row(this, R.drawable.mibox_ic_tune, name, of, "Réglage")
                .click(() -> open(new Intent(this, VisionSettingsActivity.class).putExtra(VisionSettingsActivity.FAMILY, family).putExtra(VisionSettingsActivity.OPTION, key))));
    }

    /** The settings each family shows, for the search. */
    static List<Option> options(int family) {
        List<Option> out = new ArrayList<>();
        Option[][] of = {Vision.LOOK, Vision.SCENES, Vision.SOUND, Vision.SLEEP, Vision.START, {}, {}, Vision.PERF, {}, {}};
        out.addAll(java.util.Arrays.asList(of[family]));
        if (family == VisionSettingsActivity.HOME) out.addAll(java.util.Arrays.asList(Vision.MOTIONS));
        if (family == VisionSettingsActivity.SOUND) out.addAll(java.util.Arrays.asList(Vision.NIGHTS));
        return out;
    }

    /** Every word typed is found in the name, whatever the accents and capitals. */
    static boolean matches(String name, String typed) {
        String n = plain(name);
        for (String w : plain(typed).split("\\s+")) if (!n.contains(w)) return false;
        return true;
    }

    private static String plain(String s) {
        return Normalizer.normalize(s.replace('\u2019', '\''), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.mibox_screen_unavailable, Toast.LENGTH_LONG).show();
        }
    }
}
