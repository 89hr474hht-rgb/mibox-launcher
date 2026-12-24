package com.gathin.launchos.tv;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;

/**
 * A screen about one film or series (its sheet, its player). Each time it comes on screen it checks that the parental
 * code is not needed for it; when it is, nothing of it shows until the code is given, and Back leaves the screen. So
 * a film for adults left open is guarded again once the app has left the screen.
 */
abstract class GuardedActivity extends Activity {
    private Dialog asking;

    /** What the screen shows or plays (the series, for an episode); null when it is closing for want of it. */
    abstract Item subject();

    /** The screen may show and play: called at each start, after the code when one was needed. */
    void allowed() {
    }

    @Override
    protected void onStart() {
        super.onStart();
        Item i = subject();
        if (i == null) return;
        if (!Access.of(this).guarded(i)) {
            allowed();
            return;
        }
        View content = findViewById(android.R.id.content);
        content.setVisibility(View.INVISIBLE);
        asking = Parental.unlockThen(this, () -> {
            asking = null;
            content.setVisibility(View.VISIBLE);
            allowed();
        }, this::finish);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (asking != null) asking.dismiss();   // asked again at the next start
        asking = null;
    }
}
