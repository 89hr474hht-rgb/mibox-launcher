package com.gathin.tvhome.mibox;

import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;

/** Where the sound goes: the Bluetooth speaker when there is one, as Android sends media to it first, else the TV. */
final class AudioOut {
    final boolean bluetooth;
    final String name;

    private AudioOut(boolean bluetooth, String name) {
        this.bluetooth = bluetooth;
        this.name = name;
    }

    static AudioOut read(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        boolean usb = false;
        if (am != null) {
            for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                if (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) {
                    CharSequence n = d.getProductName();
                    return new AudioOut(true, n == null || n.toString().trim().isEmpty() ? "Enceinte Bluetooth" : n.toString().trim());
                }
                if (d.getType() == AudioDeviceInfo.TYPE_USB_DEVICE || d.getType() == AudioDeviceInfo.TYPE_USB_HEADSET) usb = true;
            }
        }
        return new AudioOut(false, usb ? "Sortie USB" : "Téléviseur");
    }

    int icon() {
        return bluetooth ? R.drawable.mibox_ic_bt_speaker : R.drawable.mibox_tile_screen;
    }
}
