package com.gathin.tvhome.mibox;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.Arrays;

/**
 * Makes the remote's app buttons (Netflix, YouTube and Prime Video on the 2nd gen remote, Netflix and Live on the Mi
 * Box S one) open the app chosen for each in LaunchOS's settings (RemoteRemap), from any screen. Google TV's home used to answer them; with it disabled, they reach no one. Every
 * other key, volume included, passes through untouched. It never reads what is on screen; it is only told when an app of
 * mibox_a11y_pause_packages comes up, to take LaunchOS's helpers away while it is in front (A11yPause), and when
 * Android's volume bar does, to put LaunchOS's over it (VolumeBar).
 * It also puts the box to sleep at the end of the sleep timer (SleepTimer), the one way an app can do that.
 * Switched on once: Settings, Accessibility, "LaunchOS remote buttons", or
 * {@code settings put secure enabled_accessibility_services com.gathin.tvhome/com.gathin.tvhome.mibox.RemoteKeysService}.
 */
public final class RemoteKeysService extends AccessibilityService {
    /** The running service, while Android has it bound; main thread only. */
    private static RemoteKeysService running;
    private static final String SYSTEM_UI = "com.android.systemui";
    private int downKey = -1;
    private VolumeBar volume;

    @Override
    protected void onServiceConnected() {
        running = this;
        if (volume == null) {
            volume = new VolumeBar(this);
            volume.start();
        }
        watchPausedApps();
    }

    /**
     * A11yPause, checked again whenever a LaunchOS screen comes up: a permission granted (or taken back) after the
     * service started then counts without restarting it.
     */
    static void refreshPause() {
        RemoteKeysService s = running;
        if (s != null) s.watchPausedApps();
    }

    /** A11yPause: window changes of the listed apps only (packageNames), and only while it can act on them. */
    private void watchPausedApps() {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        String[] apps = watchedApps(A11yPause.active(this) ? A11yPause.packages(this) : new String[0],
                Vision.on(this, Vision.BAR) && Vision.on(this, Vision.BAR_COVER));
        int events = watchedEvents(info.eventTypes, apps.length > 0);
        if (events == info.eventTypes && (apps.length == 0 || Arrays.equals(apps, info.packageNames))) return;
        info.eventTypes = events;
        info.packageNames = apps.length > 0 ? apps : null;
        setServiceInfo(info);
    }

    /** The apps whose windows are watched: those to step aside for, and Android's own interface for its volume bar. */
    static String[] watchedApps(String[] paused, boolean cover) {
        if (!cover) return paused;
        String[] all = Arrays.copyOf(paused, paused.length + 1);
        all[paused.length] = SYSTEM_UI;
        return all;
    }

    /** The event types with window changes added when {@code on}, taken away otherwise. */
    static int watchedEvents(int eventTypes, boolean on) {
        return on ? eventTypes | AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                : eventTypes & ~AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        if (running == this) running = null;
        stopVolume();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        if (running == this) running = null;
        stopVolume();
        super.onDestroy();
    }

    private void stopVolume() {
        if (volume != null) volume.stop();
        volume = null;
    }

    static boolean on() {
        return running != null;
    }

    /**
     * Puts the box to sleep, as its power button does; with HDMI-CEC the TV follows. False when the service is off.
     * Android's lock-screen action sends the device to sleep before it locks; a TV has no lock screen to show.
     */
    static boolean sleep() {
        RemoteKeysService s = running;
        if (s == null || android.os.Build.VERSION.SDK_INT < 28) return false;   // the action came with Android 9
        return s.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        // Only the app buttons of the remote this box ships with (RemoteRemap); every other key passes untouched.
        int key = event.getKeyCode();
        if (volume != null && event.getAction() == KeyEvent.ACTION_DOWN && (key == KeyEvent.KEYCODE_VOLUME_UP || key == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            volume.pressed(key == KeyEvent.KEYCODE_VOLUME_UP);   // only told: the key goes on to Android
        }
        int code = RemoteRemap.button(event);
        if (code < 0) return false;
        String target = RemoteRemap.target(this, code);
        // A press opens on release, once; the held repeats and the release are kept from the app in front too.
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() == 0) downKey = code;
            return true;
        }
        if (event.getAction() == KeyEvent.ACTION_UP) {
            boolean pressed = downKey == code && !event.isCanceled();
            downKey = -1;
            if (pressed && !RemoteRemap.NONE.equals(target)) open(target);
        }
        return true;
    }

    private void open(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) return;   // uninstalled or disabled since: the button does nothing
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i);
            if (i.getComponent() != null) VisionHome.opened(this, i.getComponent().flattenToShortString());
        } catch (ActivityNotFoundException | SecurityException ignored) {
            // Nothing to open.
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (event.getPackageName() != null && SYSTEM_UI.contentEquals(event.getPackageName())) {
            if (volume != null) volume.androidBar();
            return;
        }
        if (A11yPause.pausesFor(A11yPause.packages(this), event.getPackageName())) A11yPause.pause(this);
    }

    @Override
    public void onInterrupt() {
    }
}
