package com.gathin.launchos.tv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;

/** A screen used with the remote: every key passes {@link KeyGuard} first, and one press opens one screen. */
abstract class RemoteActivity extends Activity {
    final KeyGuard guard = new KeyGuard();

    @Override
    protected void onResume() {
        super.onResume();
        guard.back();
    }

    @Override
    public final boolean dispatchKeyEvent(KeyEvent e) {
        if (guard.drop(e.getAction() == KeyEvent.ACTION_DOWN, e.getKeyCode(), e.getRepeatCount(), e.getEventTime(),
                SystemClock.uptimeMillis())) return true;
        return remote(e);
    }

    /** A key this screen may act on; the views get what is not used here. */
    boolean remote(KeyEvent e) {
        return super.dispatchKeyEvent(e);
    }

    /** Every startActivity ends here. */
    @Override
    public void startActivityForResult(Intent intent, int requestCode, Bundle options) {
        if (!guard.open(SystemClock.uptimeMillis())) return;
        try {
            super.startActivityForResult(intent, requestCode, options);
        } catch (RuntimeException e) {
            guard.openFailed();
            throw e;
        }
    }
}
