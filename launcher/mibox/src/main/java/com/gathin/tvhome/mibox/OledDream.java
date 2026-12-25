package com.gathin.tvhome.mibox;

import android.service.dreams.DreamService;

/**
 * LaunchOS's sleep screen, Android's screensaver once switched on in Settings → Écran de veille: AmbientView, the
 * home's own wallpaper by default. Silent, no network, and any key wakes the box back to where it was.
 */
public final class OledDream extends DreamService {
    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        setContentView(new AmbientView(this));
    }
}
