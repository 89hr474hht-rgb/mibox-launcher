package com.gathin.tvhome.mibox;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;
import android.os.SystemClock;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The health book: what the box says about itself without any special right. A name and a value a line. */
final class Health {
    private Health() {
    }

    static Map<String, String> read(Context c) {
        Map<String, String> out = new LinkedHashMap<>();
        ActivityManager am = c.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        if (am != null) am.getMemoryInfo(m);
        out.put("Mémoire libre", size(m.availMem) + " sur " + size(m.totalMem));
        out.put("Mémoire tendue", m.lowMemory ? "Oui, Android ferme des applis" : "Non");
        StatFs s = new StatFs(Environment.getDataDirectory().getPath());
        out.put("Stockage libre", size(s.getAvailableBytes()) + " sur " + size(s.getTotalBytes()));
        out.put("Température", heat(c));
        out.put("Redémarrée", new SimpleDateFormat("d MMMM 'à' HH:mm", Locale.FRANCE)
                .format(new Date(System.currentTimeMillis() - SystemClock.elapsedRealtime())));
        out.put("Plantages", String.valueOf(SafetyNet.recent(Vision.prefs(c).getString("crashes", ""), System.currentTimeMillis()).size())
                + " en 5 min");
        out.put("Android", Build.VERSION.RELEASE + ", correctif de " + month(Build.VERSION.SECURITY_PATCH));
        out.put("LaunchOS", BuildConfig.MIBOX_VERSION);
        int n = 0;
        for (Map.Entry<Long, String> a : heaviest(c)) {
            if (n++ == 3) break;
            out.put("Grosse appli " + n, a.getValue() + ", " + size(a.getKey()));
        }
        return out;
    }

    private static List<Map.Entry<Long, String>> heaviest(Context c) {
        PackageManager pm = c.getPackageManager();
        List<Map.Entry<Long, String>> l = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER), 0)) {
            ApplicationInfo a = r.activityInfo.applicationInfo;
            if (seen.contains(a.packageName)) continue;
            seen.add(a.packageName);
            long n = new File(a.sourceDir).length();
            if (a.splitSourceDirs != null) for (String s : a.splitSourceDirs) n += new File(s).length();
            l.add(new java.util.AbstractMap.SimpleEntry<>(n, String.valueOf(a.loadLabel(pm))));
        }
        l.sort((x, y) -> Long.compare(y.getKey(), x.getKey()));
        return l;
    }

    private static String heat(Context c) {
        PowerManager pm = c.getSystemService(PowerManager.class);
        if (Build.VERSION.SDK_INT < 29 || pm == null) return "Non lisible";
        int t = pm.getCurrentThermalStatus();
        return t == PowerManager.THERMAL_STATUS_NONE ? "Rien à signaler" : t <= PowerManager.THERMAL_STATUS_MODERATE ? "Tiède" : "Trop chaude, la box ralentit";
    }

    /** "2022-12-01" as "décembre 2022"; anything else as it is. */
    static String month(String patch) {
        try {
            return java.time.LocalDate.parse(patch).format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE));
        } catch (java.time.format.DateTimeParseException e) {
            return patch;
        }
    }

    static String size(long bytes) {
        double mb = bytes / 1048576.0;
        return mb >= 1024 ? String.format(Locale.FRANCE, "%.1f Go", mb / 1024) : String.format(Locale.FRANCE, "%.0f Mo", mb);
    }
}
