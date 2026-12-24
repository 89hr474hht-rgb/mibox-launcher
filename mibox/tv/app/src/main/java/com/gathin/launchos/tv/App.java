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

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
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
    }

    @Override
    public void onActivityPaused(Activity a) {
    }

    @Override
    public void onActivitySaveInstanceState(Activity a, Bundle state) {
    }

    @Override
    public void onActivityDestroyed(Activity a) {
    }
}
