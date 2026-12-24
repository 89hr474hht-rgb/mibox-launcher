package com.gathin.launchos.tv;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/**
 * Knows when the app leaves the screen, whichever of its screens was open: the parental code is asked for again from
 * then on. Counted here rather than in the main screen, which Android may have closed behind the others.
 */
public final class App extends Application implements Application.ActivityLifecycleCallbacks {
    private int started;
    /** The screen in front, null when the app is behind another one or closed. Main thread. */
    @android.annotation.SuppressLint("StaticFieldLeak") // dropped as soon as the screen is paused
    private static Activity front;

    static Activity front() {
        return front;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
        Library.keepOnDisk(this);
    }

    @Override
    public void onActivityStarted(Activity a) {
        started++;
    }

    @Override
    public void onActivityStopped(Activity a) {
        // A screen rebuilt in place (a new configuration) is not the app leaving.
        if (--started <= 0 && !a.isChangingConfigurations()) {
            started = 0;
            Parental.lock();
        }
    }

    @Override
    public void onActivityCreated(Activity a, Bundle state) {
    }

    @Override
    public void onActivityResumed(Activity a) {
        front = a;
    }

    @Override
    public void onActivityPaused(Activity a) {
        if (front == a) front = null;
    }

    @Override
    public void onActivitySaveInstanceState(Activity a, Bundle state) {
    }

    @Override
    public void onActivityDestroyed(Activity a) {
    }
}
