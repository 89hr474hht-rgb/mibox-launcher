package com.gathin.tvhome.mibox;

import android.app.Activity;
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

/**
 * The gallery of animated wallpapers: the theme under the remote fills the screen, alive, with its colours, its extra
 * motion and its pace on a line of buttons above. OK on a theme keeps it. Everything is drawn by the box.
 */
public final class ScenesActivity extends Activity {
    private static final String[] SHORT = {"Couleurs", "Animation", "Mouvement", "Lumière", "Rotation"};
    private static final Option[] TOOLS = {Vision.PALETTE, Vision.EFFECT, Vision.SPEED, Vision.LIGHT, Vision.TURN};

    private SceneView scene;
    private TextView name, line;
    private LinearLayout tools, cards;
    private HorizontalScrollView scroll;
    private String shown;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Vision.BLACK);
        root.setClipChildren(false);
        scene = Vision.sceneView(this);
        root.addView(scene);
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
                show(shown);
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
        scene.setListener(new SceneView.Listener() {
            @Override
            public void ready() {
                pictures();
            }

            @Override
            public void failed() {
                SafetyNet.sceneDrawn(ScenesActivity.this);
                line.setText("Cette box n’arrive pas à dessiner ce fond.");
            }
        });
    }

    private View card(int i) {
        String key = Vision.SCENE.values[i];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setFocusable(true);
        box.setClickable(true);
        box.setTag(key);
        box.setContentDescription(Vision.SCENE.names[i]);
        FrameLayout tile = new FrameLayout(this);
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
        show(shown);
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
        SceneView.Look l = look(key);
        scene.setAlpha(l == null ? 0f : 1f);
        if (l == null) {
            scene.pause();
        } else {
            SafetyNet.sceneStarting(this);
            scene.show(l);
            scene.resume();
            scene.removeCallbacks(drawn);
            scene.postDelayed(drawn, 1500);
        }
    }

    private final Runnable drawn = () -> SafetyNet.sceneDrawn(this);

    private void pictures() {
        SceneView.Look[] all = new SceneView.Look[Scenes.ALL.length];
        for (int i = 0; i < all.length; i++) {
            Scenes.Scene s = Scenes.ALL[i];
            all[i] = new SceneView.Look(s.key, s.colors, 0, 0, 1f, 1);
        }
        scene.pictures(all, 256, 144, (i, b) -> ((ImageView) ((ViewGroup) ((ViewGroup) cards.getChildAt(i + 1)).getChildAt(0)).getChildAt(0)).setImageBitmap(b));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (shown != null) show(shown);
    }

    @Override
    protected void onPause() {
        super.onPause();
        scene.removeCallbacks(drawn);
        SafetyNet.sceneDrawn(this);
        scene.pause();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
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
