package com.gathin.tvhome.mibox;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaDrm;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Two pages: the box's live figures with their last minute, and everything it says about itself. Nothing is read
 * while the page is not on screen, and nothing leaves the box.
 */
public final class MonitorActivity extends Activity {
    static final String PAGE = "page";
    private static final long EVERY_MS = 1000;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Vitals vitals = new Vitals();
    private HandlerThread thread;
    private Handler work;
    private Gauges gauges;
    private Tabs tabs;
    private TextView note;
    private ScrollView facts;
    private LinearLayout left, right;
    private int page = -1, frames;
    private boolean up;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundResource(R.drawable.mibox_page);
        int side = Vision.px(this, 48), top = Vision.px(this, 27);
        tabs = new Tabs(this);
        String[] names = {"Performances", "Système"};
        for (int i = 0; i < names.length; i++) {
            int p = i;
            tabs.add(names[i], i, Vision.HEADING).setOnFocusChangeListener((v, on) -> {
                if (on) page(p);
            });
        }
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.setMargins(side, top, 0, 0);
        root.addView(tabs, tp);
        note = Vision.text(this, "", Vision.LABEL, Vision.IVORY_3, false);
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END);
        np.setMargins(0, top + Vision.px(this, 12), side, 0);
        root.addView(note, np);

        gauges = new Gauges(this, vitals);
        FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        gp.setMargins(side, top + Vision.px(this, 60), side, top);
        root.addView(gauges, gp);

        facts = new ScrollView(this);
        facts.setFocusable(false);
        facts.setVerticalScrollBarEnabled(false);
        facts.setVerticalFadingEdgeEnabled(true);
        facts.setFadingEdgeLength(Vision.px(this, 36));
        LinearLayout two = new LinearLayout(this);
        two.setPadding(side, 0, side, top);
        left = column();
        right = column();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(Vision.px(this, 16));
        two.addView(left, lp);
        two.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        facts.addView(two);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        fp.topMargin = top + Vision.px(this, 60);
        root.addView(facts, fp);
        setContentView(root);
        tabs.getChildAt(getIntent().getIntExtra(PAGE, 0) == 1 ? 1 : 0).requestFocus();
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private void page(int p) {
        if (page == p) return;
        page = p;
        tabs.choose(tabs.getChildAt(p));
        note.setText(p == 0 ? "Lu sur la box, chaque seconde, seulement ici" : "Haut et Bas pour tout voir");
        gauges.setVisibility(p == 0 ? View.VISIBLE : View.GONE);
        facts.setVisibility(p == 1 ? View.VISIBLE : View.GONE);
        listen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        up = true;
        thread = new HandlerThread("monitor", android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        work = new Handler(thread.getLooper());
        work.post(tick);
        if (left.getChildCount() == 0) {
            work.post(() -> {
                Map<String, Map<String, String>> all = Facts.read(this);
                main.post(() -> show(all));
            });
        }
        listen();
    }

    @Override
    protected void onPause() {
        super.onPause();
        up = false;
        work.removeCallbacksAndMessages(null);
        thread.quitSafely();
        Choreographer.getInstance().removeFrameCallback(count);
    }

    // ---- live ----

    private final Runnable tick = this::tick;
    private long ticked;

    private void tick() {
        long now = SystemClock.uptimeMillis();
        synchronized (vitals) {
            vitals.read(this);
            vitals.frames.add(ticked == 0 ? Float.NaN : Math.min(60, frames * 1000f / Math.max(1, now - ticked)));
        }
        frames = 0;
        ticked = now;
        main.post(gauges::invalidate);
        work.postDelayed(tick, EVERY_MS);
    }

    /** Counts the pictures Android lets this page show: a busy box shows fewer than sixty. */
    private final Choreographer.FrameCallback count = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long t) {
            frames++;
            if (up && page == 0) Choreographer.getInstance().postFrameCallback(this);
        }
    };

    private void listen() {
        Choreographer.getInstance().removeFrameCallback(count);
        ticked = 0;
        if (up && page == 0) Choreographer.getInstance().postFrameCallback(count);
    }

    // ---- facts ----

    private void show(Map<String, Map<String, String>> all) {
        if (isDestroyed() || left.getChildCount() > 0) return;
        int l = 0, r = 0;
        for (Map.Entry<String, Map<String, String>> s : all.entrySet()) {
            // Each section goes under the shorter column.
            boolean first = l <= r;
            if (first) l += s.getValue().size() + 2;
            else r += s.getValue().size() + 2;
            (first ? left : right).addView(section(s.getKey(), s.getValue()));
        }
    }

    private View section(String name, Map<String, String> lines) {
        LinearLayout box = column();
        int pad = Vision.px(this, 18);
        box.setPadding(pad, Vision.px(this, 14), pad, Vision.px(this, 14));
        box.setBackground(Edge.glass(this, 18, 0xFF14171D));
        TextView t = Vision.text(this, name, Vision.BODY, Vision.IVORY, true);
        t.setPadding(0, 0, 0, Vision.px(this, 6));
        box.addView(t);
        for (Map.Entry<String, String> x : lines.entrySet()) {
            LinearLayout line = new LinearLayout(this);
            line.setPadding(0, Vision.px(this, 5), 0, Vision.px(this, 5));
            TextView k = Vision.text(this, x.getKey(), Vision.SMALL, Vision.IVORY_3, false);
            line.addView(k, new LinearLayout.LayoutParams(Vision.px(this, 142), ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView v = Vision.wrap(Vision.text(this, x.getValue(), Vision.SMALL, Vision.IVORY, false), 3);
            line.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            box.addView(line);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Vision.px(this, 14);
        box.setLayoutParams(p);
        return box;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && page == 1) facts.smoothScrollBy(0, Vision.px(this, code == KeyEvent.KEYCODE_DPAD_UP ? -150 : 150));
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** Six cards drawn at once, once a second. */
    @SuppressLint("ViewConstructor")
    private static final class Gauges extends View {
        /** The two curves of the network card; the other cards have one, in the first colour. */
        private static final int FIRST = 0xFF3987E5, SECOND = 0xFFD95926, CARD = 0xFF14171D, GRID = 0x14FFFFFF;
        private final Vitals v;
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float d = Vision.dp(getContext());

        Gauges(Context c, Vitals v) {
            super(c);
            this.v = v;
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(2 * d);
            line.setStrokeJoin(Paint.Join.ROUND);
            line.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(Canvas c) {
            float gap = 16 * d, w = (getWidth() - 2 * gap) / 3, h = (getHeight() - gap) / 2;
            synchronized (v) {
                card(c, 0, 0, w, h, "Processeur", percent(v.cpu.last()),
                        v.cores + " cœurs" + (Float.isNaN(v.gigahertz) ? "" : " à " + String.format(Locale.FRANCE, "%.1f GHz", v.gigahertz)));
                cores(c, w, h);
                curve(c, 0, 0, w, h, v.cpu, 100, FIRST, true);

                float x = w + gap;
                card(c, x, 0, w, h, "Mémoire", percent(v.memory.last()), Health.size(v.memoryUsed) + " utilisés sur " + Health.size(v.memoryTotal));
                curve(c, x, 0, w, h, v.memory, 100, FIRST, true);

                x = 2 * (w + gap);
                float most = Vitals.ceiling(Math.max(v.down.max(), v.up.max()), 100_000);
                card(c, x, 0, w, h, "Réseau", Vitals.rate(v.down.last()), null);
                float at = key(c, x + 18 * d, 88 * d, FIRST, "Reçu");
                key(c, at + 14 * d, 88 * d, SECOND, "Envoyé, " + Vitals.rate(v.up.last()));
                note(c, x + w - 18 * d, 28 * d, "échelle " + Vitals.rate(most), Paint.Align.RIGHT);
                curve(c, x, 0, w, h, v.down, most, FIRST, true);
                curve(c, x, 0, w, h, v.up, most, SECOND, false);

                float y = h + gap;
                card(c, 0, y, w, h, "Fluidité", Float.isNaN(v.frames.last()) ? "…" : Math.round(v.frames.last()) + " images/s", "Affichées par cette page, 60 au mieux");
                curve(c, 0, y, w, h, v.frames, 60, FIRST, true);

                x = w + gap;
                float full = v.storageTotal == 0 ? 0 : (float) v.storageUsed / v.storageTotal;
                card(c, x, y, w, h, "Stockage", percent(v.storageTotal == 0 ? Float.NaN : full * 100), Health.size(v.storageUsed) + " utilisés sur " + Health.size(v.storageTotal));
                float bl = x + 18 * d, br = x + w - 18 * d, by = y + h - 44 * d, r = 5 * d;
                fill.setColor(0x1FFFFFFF);
                c.drawRoundRect(bl, by, br, by + 10 * d, r, r, fill);
                fill.setColor(FIRST);
                c.drawRoundRect(bl, by, bl + Math.max(10 * d, (br - bl) * full), by + 10 * d, r, r, fill);

                x = 2 * (w + gap);
                card(c, x, y, w, h, "Cette box", null, null);
                long up = SystemClock.elapsedRealtime() / 60_000;
                String[][] lines = {{"Température", Health.heat(getContext())},
                        {"Allumée depuis", up >= 1440 ? up / 1440 + " j " + up % 1440 / 60 + " h" : up >= 60 ? up / 60 + " h " + up % 60 + " min" : up + " min"},
                        {"LaunchOS, mémoire", Health.size(v.ownMemory)},
                        {"LaunchOS, processeur", Float.isNaN(v.own) ? "…" : String.format(Locale.FRANCE, "%.1f\u202F%%", v.own)}};
                for (int i = 0; i < lines.length; i++) {
                    float ty = y + (64 + i * 32) * d;
                    note(c, x + 18 * d, ty, lines[i][0], Paint.Align.LEFT);
                    ink(Vision.SMALL, Vision.IVORY, false, Paint.Align.RIGHT);
                    c.drawText(lines[i][1], x + w - 18 * d, ty, text);
                }
            }
        }

        private static String percent(float x) {
            return Float.isNaN(x) ? "…" : Math.round(x) + "\u202F%";
        }

        private void ink(float size, int color, boolean strong, Paint.Align to) {
            text.setTypeface(strong ? UiFonts.semibold(getContext()) : UiFonts.regular(getContext()));
            text.setTextSize(size * d);
            text.setColor(color);
            text.setTextAlign(to);
        }

        private void note(Canvas c, float x, float y, String s, Paint.Align to) {
            ink(Vision.LABEL, Vision.IVORY_3, false, to);
            c.drawText(s, x, y, text);
        }

        private float key(Canvas c, float x, float y, int color, String s) {
            fill.setColor(color);
            c.drawRoundRect(x, y - 6 * d, x + 12 * d, y - 3 * d, 1.5f * d, 1.5f * d, fill);
            note(c, x + 18 * d, y, s, Paint.Align.LEFT);
            return x + 18 * d + text.measureText(s);
        }

        private void card(Canvas c, float x, float y, float w, float h, String name, String value, String more) {
            fill.setColor(CARD);
            c.drawRoundRect(x, y, x + w, y + h, 18 * d, 18 * d, fill);
            ink(Vision.SMALL, Vision.IVORY_2, false, Paint.Align.LEFT);
            c.drawText(name, x + 18 * d, y + 28 * d, text);
            if (value != null) {
                ink(Vision.TITLE, Vision.IVORY, true, Paint.Align.LEFT);
                c.drawText(value, x + 18 * d, y + 64 * d, text);
            }
            if (more != null) note(c, x + 18 * d, y + 88 * d, more, Paint.Align.LEFT);
        }

        /** Each core's load, as four small bars at the card's top right. */
        private void cores(Canvas c, float w, float h) {
            float bar = 6 * d, high = 40 * d, x = w - 18 * d - v.cores * (bar + 4 * d) + 4 * d, foot = 64 * d;
            for (int i = 0; i < v.cores; i++, x += bar + 4 * d) {
                fill.setColor(0x1FFFFFFF);
                c.drawRoundRect(x, foot - high, x + bar, foot, 3 * d, 3 * d, fill);
                if (Float.isNaN(v.core[i])) continue;
                fill.setColor(FIRST);
                c.drawRoundRect(x, foot - Math.max(bar, high * v.core[i] / 100), x + bar, foot, 3 * d, 3 * d, fill);
            }
        }

        private void curve(Canvas c, float x, float y, float w, float h, Vitals.Track t, float most, int color, boolean ground) {
            float l = x + 18 * d, r = x + w - 22 * d, top = y + 102 * d, foot = y + h - 18 * d, step = (r - l) / (Vitals.SPAN - 1);
            if (ground) {
                fill.setColor(GRID);
                for (int i = 0; i < 3; i++) c.drawRect(l, top + (foot - top) * i / 2 - d / 2, r, top + (foot - top) * i / 2 + d / 2, fill);
            }
            path.rewind();
            float from = -1, end = 0;
            for (int i = 0; i < Vitals.SPAN; i++) {
                if (Float.isNaN(t.v[i])) continue;
                float px = l + i * step, py = foot - (foot - top) * Math.min(1, t.v[i] / most);
                if (from < 0) path.moveTo(from = px, py);
                else path.lineTo(px, py);
                end = py;
            }
            if (from < 0) return;
            line.setColor(color);
            c.drawPath(path, line);
            if (ground) {
                path.lineTo(r, foot);
                path.lineTo(from, foot);
                path.close();
                fill.setColor(color & 0xFFFFFF | 0x24000000);
                c.drawPath(path, fill);
            }
            fill.setColor(CARD);
            c.drawCircle(r, end, 6 * d, fill);
            fill.setColor(color);
            c.drawCircle(r, end, 4 * d, fill);
        }
    }

    /** Everything an ordinary app may know about the box, by section. Reads files and services: off the main thread. */
    private static final class Facts {
        private static final UUID WIDEVINE = new UUID(0xEDEF8BA979D64ACEL, 0xA3C827DCD51D21EDL);

        static Map<String, Map<String, String>> read(Context c) {
            Map<String, Map<String, String>> all = new LinkedHashMap<>();
            Map<String, String> s = in(all, "Appareil");
            s.put("Modèle", Build.MODEL);
            s.put("Fabricant", Build.MANUFACTURER);
            s.put("Nom interne", Build.DEVICE);
            s.put("Puce", Build.HARDWARE + ", carte " + Build.BOARD);
            s.put("Processeur", Runtime.getRuntime().availableProcessors() + " cœurs, " + Build.SUPPORTED_ABIS[0]);
            long khz = Vitals.number("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq");
            if (khz > 0) s.put("Vitesse maximale", String.format(Locale.FRANCE, "%.1f GHz", khz / 1e6));
            android.app.ActivityManager am = c.getSystemService(android.app.ActivityManager.class);
            if (am != null) s.put("Graphismes", "OpenGL ES " + am.getDeviceConfigurationInfo().getGlEsVersion());

            s = in(all, "Android");
            s.put("Version", Build.VERSION.RELEASE + ", niveau " + Build.VERSION.SDK_INT);
            s.put("Correctif", Health.month(Build.VERSION.SECURITY_PATCH));
            s.put("Logiciel", Build.DISPLAY);
            s.put("Noyau Linux", first(System.getProperty("os.version"), "-"));
            s.put("Services Google", version(c, "com.google.android.gms"));
            s.put("Play Store", version(c, "com.android.vending"));
            PackageInfo web = android.webkit.WebView.getCurrentWebViewPackage();
            s.put("WebView", web == null ? "Absent" : web.versionName);

            s = in(all, "Écran");
            Display d = c.getSystemService(android.hardware.display.DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
            Display.Mode now = d.getMode();
            s.put("Image envoyée", mode(now));
            android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
            s.put("Interface", m.widthPixels + " × " + m.heightPixels + ", " + m.densityDpi + " ppp");
            int best = 0;
            for (Display.Mode x : d.getSupportedModes()) best = Math.max(best, x.getPhysicalHeight());
            s.put("Au mieux", best >= 2160 ? "4K" : best + " lignes");
            s.put("HDR de la télé", hdr(d));

            s = in(all, "Vidéo");
            String[][] codecs = {{"H.264", "video/avc"}, {"HEVC", "video/hevc"}, {"VP9", "video/x-vnd.on2.vp9"}, {"AV1", "video/av01"}, {"Dolby Vision", "video/dolby-vision"}};
            MediaCodecInfo[] list = new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos();
            for (String[] k : codecs) s.put(k[0], decoder(list, k[1]));
            s.put("Protection Widevine", widevine());

            s = in(all, "Son");
            AudioManager a = c.getSystemService(AudioManager.class);
            s.put("Sortie", AudioOut.read(c).name);
            if (a != null) {
                s.put("Volume", a.getStreamVolume(AudioManager.STREAM_MUSIC) + " sur " + a.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                s.put("Formats de la télé", encodings(a));
            }

            s = in(all, "Réseau");
            NetworkStatus n = NetworkStatus.read(c);
            s.put("Connexion", !n.online ? "Hors ligne" : n.ethernet ? "Câble" : "Wi-Fi");
            s.put("Internet", n.internet ? "Disponible" : "Absent");
            ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
            NetworkCapabilities caps = cm == null ? null : cm.getNetworkCapabilities(cm.getActiveNetwork());
            if (caps != null) {
                s.put("Débit du lien", Math.round(caps.getLinkDownstreamBandwidthKbps() / 1000f) + " Mbit/s, estimé");
                if (!n.ethernet && Build.VERSION.SDK_INT >= 29 && caps.getSignalStrength() < 0) s.put("Signal", signal(caps.getSignalStrength()));
            }
            if (n.address != null) s.put("Adresse locale", n.address);
            s.put("DNS privé", n.privateDns ? n.privateDnsHost == null ? "Automatique" : n.privateDnsHost : "Coupé");

            s = in(all, "Mémoire et stockage");
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            if (am != null) am.getMemoryInfo(mi);
            s.put("Mémoire", Health.size(mi.totalMem) + ", " + Health.size(mi.availMem) + " libres");
            s.put("Seuil d’alerte", Health.size(mi.threshold) + (mi.lowMemory ? ", dépassé" : ""));
            android.os.StatFs f = new android.os.StatFs(android.os.Environment.getDataDirectory().getPath());
            s.put("Stockage", Health.size(f.getTotalBytes()) + ", " + Health.size(f.getAvailableBytes()) + " libres");
            List<Map.Entry<Long, String>> apps = Health.heaviest(c);
            s.put("Applis télé", String.valueOf(apps.size()));
            for (int i = 0; i < Math.min(5, apps.size()); i++) s.put(apps.get(i).getValue(), Health.size(apps.get(i).getKey()));

            s = in(all, "LaunchOS");
            s.put("Accueil", BuildConfig.MIBOX_VERSION);
            s.put("LaunchOS TV", version(c, "com.gathin.launchos.tv"));
            s.put("Service", RemoteKeysService.on() ? "Actif" : "Coupé");
            s.put("Écran de veille", DreamSettings.active(c) ? "Celui de LaunchOS" : "Celui d’Android");
            Map<String, String> h = Health.read(c);
            for (String k : new String[]{"Redémarrée", "Température", "Plantages"}) if (h.containsKey(k)) s.put(k, h.get(k));
            return all;
        }

        private static Map<String, String> in(Map<String, Map<String, String>> all, String name) {
            Map<String, String> s = new LinkedHashMap<>();
            all.put(name, s);
            return s;
        }

        private static String version(Context c, String pkg) {
            try {
                return first(c.getPackageManager().getPackageInfo(pkg, 0).versionName, " ");
            } catch (PackageManager.NameNotFoundException e) {
                return "Absent";
            }
        }

        /** What comes before a sign: the rest of a version is only for who made it. */
        private static String first(String s, String until) {
            return s == null ? "Inconnu" : s.split(until, 2)[0];
        }

        private static String mode(Display.Mode m) {
            return m.getPhysicalWidth() + " × " + m.getPhysicalHeight() + " à " + Math.round(m.getRefreshRate()) + " Hz";
        }

        private static String hdr(Display d) {
            List<String> out = new ArrayList<>();
            Display.HdrCapabilities h = d.getHdrCapabilities();
            if (h != null) {
                for (int t : h.getSupportedHdrTypes()) {
                    out.add(t == Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION ? "Dolby Vision" : t == Display.HdrCapabilities.HDR_TYPE_HDR10 ? "HDR10"
                            : t == Display.HdrCapabilities.HDR_TYPE_HLG ? "HLG" : "HDR10+");
                }
            }
            return out.isEmpty() ? "Aucun annoncé" : String.join(", ", out);
        }

        /** The largest picture a decoder of the chip takes; software ones are for want of better. */
        private static String decoder(MediaCodecInfo[] list, String type) {
            int best = 0;
            boolean chip = false;
            for (MediaCodecInfo i : list) {
                if (i.isEncoder()) continue;
                for (String t : i.getSupportedTypes()) {
                    if (!t.equalsIgnoreCase(type)) continue;
                    boolean hard = Build.VERSION.SDK_INT >= 29 ? i.isHardwareAccelerated() : !i.getName().startsWith("OMX.google.");
                    MediaCodecInfo.VideoCapabilities v = i.getCapabilitiesForType(t).getVideoCapabilities();
                    int h = v == null ? 0 : v.getSupportedHeights().getUpper();
                    if (hard && !chip) best = 0;
                    if (hard || !chip) best = Math.max(best, h);
                    chip |= hard;
                }
            }
            return best == 0 ? "Non pris en charge" : (chip ? "Par la puce" : "Par logiciel") + (best >= 2160 ? ", jusqu’en 4K" : ", jusqu’à " + best + " lignes");
        }

        @SuppressWarnings("deprecation")
        private static String widevine() {
            MediaDrm drm = null;
            try {
                drm = new MediaDrm(WIDEVINE);
                String level = drm.getPropertyString("securityLevel");
                return level + ("L1".equals(level) ? ", films en HD et 4K" : ", qualité limitée");
            } catch (Exception e) {
                return "Non lisible";
            } finally {
                if (drm != null) {
                    if (Build.VERSION.SDK_INT >= 28) drm.close();
                    else drm.release();
                }
            }
        }

        private static String encodings(AudioManager a) {
            List<String> out = new ArrayList<>();
            for (AudioDeviceInfo i : a.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                if (i.getType() != AudioDeviceInfo.TYPE_HDMI && i.getType() != AudioDeviceInfo.TYPE_HDMI_ARC) continue;
                for (int e : i.getEncodings()) {
                    String n = e == AudioFormat.ENCODING_AC3 ? "Dolby Digital" : e == AudioFormat.ENCODING_E_AC3 ? "Dolby Digital+"
                            : e == AudioFormat.ENCODING_E_AC3_JOC ? "Dolby Atmos" : e == AudioFormat.ENCODING_DTS ? "DTS" : e == AudioFormat.ENCODING_DTS_HD ? "DTS-HD"
                            : e == AudioFormat.ENCODING_DOLBY_TRUEHD ? "TrueHD" : e == AudioFormat.ENCODING_PCM_16BIT ? "PCM" : null;
                    if (n != null && !out.contains(n)) out.add(n);
                }
            }
            return out.isEmpty() ? "Non annoncés" : String.join(", ", out);
        }

        private static String signal(int dbm) {
            return (dbm >= -55 ? "Excellent" : dbm >= -67 ? "Bon" : dbm >= -75 ? "Moyen" : "Faible") + ", " + dbm + " dBm";
        }
    }
}
