package com.gathin.tvhome.mibox;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;

/**
 * The gallery of animated wallpapers: the theme under the remote fills the screen, with its colours, its extra motion
 * and its pace on a line of buttons above. OK on a theme keeps it. Everything is drawn by the box. While the remote moves
 * the screen only shows each theme's small picture, enlarged; the theme itself comes to life once the remote rests, so
 * that going through the gallery never waits for the graphics chip. The small pictures are made once and kept.
 */
public final class ScenesActivity extends Activity {
    private static final String[] SHORT = {"Couleurs", "Animation", "Mouvement", "Lumière", "Rotation"};
    private static final Option[] TOOLS = {Vision.PALETTE, Vision.EFFECT, Vision.SPEED, Vision.LIGHT, Vision.TURN};

    private SceneView scene;
    private TextView name, line;
    private LinearLayout tools, cards;
    private HorizontalScrollView scroll;
    private String shown;
    /** How long the remote rests before the theme moves, and before a missing small picture is made. */
    private static final long REST_MS = 260, IDLE_MS = 700;
    private static final int THUMB_W = 256, THUMB_H = 144;
    private final java.util.Map<String, Bitmap> pictures = new java.util.HashMap<>();
    private final java.util.concurrent.ExecutorService disk = java.util.concurrent.Executors.newSingleThreadExecutor();
    private ImageView still;
    private long touched;
    private boolean up, able;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Vision.BLACK);
        root.setClipChildren(false);
        scene = Vision.sceneView(this);
        root.addView(scene);
        still = new ImageView(this);
        still.setScaleType(ImageView.ScaleType.FIT_XY);
        still.setBackgroundColor(Vision.BLACK);
        root.addView(still, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View veil = new View(this);
        veil.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x4D000000, 0x00000000, 0x00000000, 0xE6000000}));
        root.addView(veil);

        int side = Vision.px(this, 48);
        LinearLayout low = new LinearLayout(this);
        low.setOrientation(LinearLayout.VERTICAL);
        low.setClipChildren(false);
        name = Vision.text(this, "", Vision.DISPLAY, Vision.IVORY, true);
        name.setPadding(side, 0, side, 0);
        line = Vision.text(this, "", Vision.BODY, Vision.IVORY_2, false);
        line.setPadding(side, Vision.px(this, 6), side, Vision.px(this, 16));
        low.addView(name);
        low.addView(line);
        tools = new LinearLayout(this);
        tools.setPadding(side, 0, side, Vision.px(this, 10));
        for (Option o : TOOLS) {
            TextView b = Vision.text(this, "", Vision.SMALL, Vision.IVORY, false);
            b.setPadding(Vision.px(this, 14), Vision.px(this, 9), Vision.px(this, 14), Vision.px(this, 9));
            android.graphics.drawable.StateListDrawable g = new android.graphics.drawable.StateListDrawable();
            g.setExitFadeDuration(120);
            g.addState(new int[]{android.R.attr.state_focused}, Edge.glass(this, 20, Vision.IVORY));
            g.addState(new int[0], Edge.glass(this, 20, 0xCC101216));
            b.setBackground(g);
            b.setTextColor(Row.ink(Vision.IVORY));
            b.setFocusable(true);
            b.setClickable(true);
            b.setTag(o);
            b.setOnClickListener(v -> step(o, 1));
            b.setOnLongClickListener(v -> {
                Vision.set(this, o, o.def);
                labels();
                live();
                return true;
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMarginEnd(Vision.px(this, 10));
            tools.addView(b, p);
        }
        low.addView(tools);
        scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.setClipChildren(false);
        cards = new LinearLayout(this);
        cards.setPadding(side, Vision.px(this, 10), side, Vision.px(this, 27));
        cards.setClipChildren(false);
        cards.setClipToPadding(false);
        scroll.addView(cards);
        low.addView(scroll);
        root.addView(low, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setContentView(root);

        String now = Vision.stored(this, Vision.SCENE);
        for (int i = 0; i < Vision.SCENE.values.length; i++) cards.addView(card(i));
        labels();
        marks();
        int at = Math.max(0, Vision.SCENE.indexOf(now));
        cards.getChildAt(at).requestFocus();
        scroll.post(() -> scroll.scrollTo(cards.getChildAt(at).getLeft() - Vision.px(this, 300), 0));
        scene.setListener(new SceneView.Listener() {
            @Override
            public void ready() {
                able = true;
                name.postDelayed(ScenesActivity.this::missing, IDLE_MS);
            }

            @Override
            public void changed(String key) {
                if (key.equals(shown)) reveal();
            }

            @Override
            public void failed() {
                SafetyNet.sceneDrawn(ScenesActivity.this);
                line.setText("Cette box n’arrive pas à dessiner ce fond.");
            }
        });
        load();
    }

    private View card(int i) {
        String key = Vision.SCENE.values[i];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClipChildren(false);   // the outline goes around the picture
        box.setFocusable(true);
        box.setClickable(true);
        box.setTag(key);
        box.setContentDescription(Vision.SCENE.names[i]);
        FrameLayout tile = new FrameLayout(this);
        tile.setClipChildren(false);
        ImageView img = new ImageView(this);
        img.setBackground(Edge.glass(this, 14, Vision.BLACK));
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setClipToOutline(true);
        tile.addView(img);
        View edge = new View(this);
        edge.setBackground(new Edge(this, 14, 4));
        edge.setVisibility(View.INVISIBLE);
        tile.addView(edge);
        box.addView(tile, new LinearLayout.LayoutParams(Vision.px(this, 128), Vision.px(this, 72)));
        TextView t = Vision.text(this, Vision.SCENE.names[i], Vision.LABEL, Vision.IVORY_2, false);
        t.setPadding(0, Vision.px(this, 8), 0, 0);
        box.addView(t);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMarginEnd(Vision.px(this, 14));
        box.setLayoutParams(p);
        box.setOnFocusChangeListener((v, f) -> {
            edge.setVisibility(f ? View.VISIBLE : View.INVISIBLE);
            Vision.lift(tile, f, 1.06f);
            if (!f) return;
            scroll.smoothScrollTo(v.getLeft() - Vision.px(this, 300), 0);
            show(key);
        });
        box.setOnClickListener(v -> {
            Vision.set(this, Vision.SCENE, key);
            marks();
            show(key);
        });
        return box;
    }

    private void marks() {
        String now = Vision.stored(this, Vision.SCENE);
        for (int i = 0; i < cards.getChildCount(); i++) {
            TextView t = (TextView) ((ViewGroup) cards.getChildAt(i)).getChildAt(1);
            boolean on = Vision.SCENE.values[i].equals(now);
            t.setText(on ? Vision.SCENE.names[i] + "  ·  choisi" : Vision.SCENE.names[i]);
            t.setTextColor(on ? Vision.accent(this) : Vision.IVORY_2);
        }
    }

    private void labels() {
        for (int i = 0; i < tools.getChildCount(); i++) {
            Option o = (Option) tools.getChildAt(i).getTag();
            ((TextView) tools.getChildAt(i)).setText(SHORT[i] + "\u00A0: " + o.nameOf(Vision.stored(this, o)));
        }
    }

    private void step(Option o, int by) {
        int n = o.values.length;
        Vision.set(this, o, o.values[((o.indexOf(Vision.stored(this, o)) + by) % n + n) % n]);
        labels();
        live();
    }

    private SceneView.Look look(String key) {
        return Vision.look(this, key, Vision.stored(this, Vision.PALETTE), Vision.stored(this, Vision.EFFECT), Vision.stored(this, Vision.SPEED),
                Vision.stored(this, Vision.LIGHT), 0);
    }

    private void show(String key) {
        shown = key;
        Scenes.Scene s = Scenes.find(key);
        boolean chosen = key.equals(Vision.stored(this, Vision.SCENE));
        name.setText(s == null ? "Noir pur" : s.name);
        line.setText((s == null ? "Aucun pixel allumé derrière l’accueil" : s.line) + (chosen ? "" : ". OK pour le choisir."));
        touched = android.os.SystemClock.uptimeMillis();
        // The enlarged small picture first; the scene, which may have to be built, once the remote rests.
        scene.pause();
        still.animate().cancel();
        still.setAlpha(1f);
        still.setImageBitmap(pictures.get(key));
        name.removeCallbacks(live);
        name.postDelayed(live, REST_MS);
    }

    private final Runnable live = this::live;

    private void live() {
        SceneView.Look l = up ? look(shown) : null;
        if (l == null) {
            scene.pause();
            return;
        }
        SafetyNet.sceneStarting(this);
        scene.show(l);
        scene.resume();
        scene.removeCallbacks(drawn);
        scene.postDelayed(drawn, 1500);
        if (shown.equals(scene.onScreen())) reveal();
    }

    private void reveal() {
        if (still.getAlpha() == 1f) still.animate().alpha(0f).setDuration(320).start();
    }

    private final Runnable drawn = () -> SafetyNet.sceneDrawn(this);

    // ---- the small pictures ----

    private void load() {
        File at = SceneView.folder(this);
        disk.execute(() -> {
            File[] old = getCacheDir().listFiles((d, n) -> n.startsWith("scenes-") && !n.equals(at.getName()));
            if (old != null) {
                for (File o : old) {
                    File[] in = o.listFiles();
                    if (in != null) for (File f : in) if (!f.delete()) break;
                    if (!o.delete()) break;
                }
            }
            for (Scenes.Scene s : Scenes.ALL) {
                Bitmap b = BitmapFactory.decodeFile(new File(at, s.key).getPath());
                if (b != null) name.post(() -> put(s.key, b));
            }
        });
    }

    private void put(String key, Bitmap b) {
        pictures.put(key, b);
        View card = cards.getChildAt(Vision.SCENE.indexOf(key));
        ((ImageView) ((ViewGroup) ((ViewGroup) card).getChildAt(0)).getChildAt(0)).setImageBitmap(b);
        if (key.equals(shown) && still.getAlpha() == 1f) still.setImageBitmap(b);
    }

    /** Makes the pictures still missing, one at a time and only while the remote rests. */
    private void missing() {
        if (!up || !able) return;
        Scenes.Scene next = null;
        for (Scenes.Scene s : Scenes.ALL) if (next == null && !pictures.containsKey(s.key)) next = s;
        if (next == null) return;
        if (android.os.SystemClock.uptimeMillis() - touched < IDLE_MS) {
            name.postDelayed(this::missing, IDLE_MS);
            return;
        }
        Scenes.Scene s = next;
        File at = SceneView.folder(this);
        scene.picture(new SceneView.Look(s.key, s.colors, 0, 0, 1f, 1), THUMB_W, THUMB_H, b -> {
            if (b == null) return;
            put(s.key, b);
            name.postDelayed(this::missing, 60);
            disk.execute(() -> {
                if (!at.isDirectory() && !at.mkdirs()) return;
                try (java.io.OutputStream out = new java.io.FileOutputStream(new File(at, s.key))) {
                    b.compress(Bitmap.CompressFormat.JPEG, 92, out);
                } catch (java.io.IOException e) {
                    Logs.failed("ScenesActivity.keep", e);
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        disk.shutdown();
    }

    @Override
    protected void onResume() {
        super.onResume();
        up = true;
        if (shown != null) show(shown);
        name.postDelayed(this::missing, IDLE_MS);
    }

    @Override
    protected void onPause() {
        super.onPause();
        up = false;
        name.removeCallbacks(live);
        scene.removeCallbacks(drawn);
        SafetyNet.sceneDrawn(this);
        scene.pause();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        touched = android.os.SystemClock.uptimeMillis();
        LinearLayout in = tools.hasFocus() ? tools : cards;
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int to = in.indexOfChild(in.getFocusedChild()) + (code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
            if (down && to >= 0 && to < in.getChildCount()) in.getChildAt(to).requestFocus();
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (down && code == KeyEvent.KEYCODE_DPAD_UP && in == cards) tools.getChildAt(0).requestFocus();
            // Down goes back to the theme that is on screen.
            if (down && code == KeyEvent.KEYCODE_DPAD_DOWN && in == tools) cards.getChildAt(Math.max(0, Vision.SCENE.indexOf(shown))).requestFocus();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
