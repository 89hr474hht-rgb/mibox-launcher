package com.gathin.tvhome.mibox;

import android.os.Build;

/**
 * The light edition of LaunchOS Vision, for the first Mi Box S (codename oneday: a Mali-450, which only knows OpenGL ES 2
 * and draws in low precision). Nothing goes through OpenGL there: three still wallpapers ({@link Still}), an opening
 * without its strings, a clock alone on the sleep screen, and settings that only offer what this box does well. The same
 * APK serves both boxes; the second generation takes none of these paths.
 */
final class Light {
    /** Decided once, by the box itself. */
    static final boolean ON = BuildConfig.FORCE_LIGHT || is(Build.DEVICE);

    /** The wallpapers it keeps, all of them pictures in res/drawable-nodpi. */
    static final String[] SCENES = {"prisme", "aurore", "dunes"};

    private Light() {
    }

    static boolean is(String device) {
        return "oneday".equals(device);
    }
}
