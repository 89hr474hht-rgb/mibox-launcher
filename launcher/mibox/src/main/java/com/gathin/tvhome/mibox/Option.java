package com.gathin.tvhome.mibox;

/**
 * One LaunchOS Vision setting: its key, what the settings page calls it, and the values it can take, the first name
 * for the first value. Everything is kept as text, so the settings page, "back to the original value" and the export
 * all treat every setting the same way. LaunchOS is in French whatever the device's language (mibox_french), so the
 * names sit here beside the values they name.
 */
final class Option {
    static final String ON = "1", OFF = "0";

    final String key, label, hint, def;
    final String[] values, names;

    private Option(String key, String label, String hint, String def, String[] values, String[] names) {
        this.key = key;
        this.label = label;
        this.hint = hint;
        this.def = def;
        this.values = values;
        this.names = names;
    }

    static Option toggle(String key, String label, String hint, boolean on) {
        return new Option(key, label, hint, on ? ON : OFF, new String[]{ON, OFF}, new String[]{"Activé", "Désactivé"});
    }

    /** {@code pairs}: value, name, value, name... */
    static Option choice(String key, String label, String hint, String def, String... pairs) {
        String[] v = new String[pairs.length / 2], n = new String[v.length];
        for (int i = 0; i < v.length; i++) {
            v[i] = pairs[2 * i];
            n[i] = pairs[2 * i + 1];
        }
        return new Option(key, label, hint, def, v, n);
    }

    boolean isToggle() {
        return values.length == 2 && ON.equals(values[0]) && OFF.equals(values[1]);
    }

    int indexOf(String value) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(value)) return i;
        return -1;
    }

    /** The stored text when it is still a value of this setting, else the original value. */
    String valid(String stored) {
        return stored != null && indexOf(stored) >= 0 ? stored : def;
    }

    String nameOf(String value) {
        int i = indexOf(value);
        return names[i < 0 ? Math.max(0, indexOf(def)) : i];
    }
}
