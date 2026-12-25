package com.gathin.launchos.design;

/**
 * What an icon does when the remote reaches it: one short gesture that suits what it shows, then rest. Both apps use
 * these and no others. Positions only, worked out from the time: no timer, no picture, nothing left running.
 */
public enum IconMotion {
    /** A gear turns a little, and back. */
    TURN,
    /** Something done again goes round once. */
    SPIN,
    /** A heart beats twice. */
    BEAT,
    /** A bell, a remote, a clock or a moon swings and settles. */
    SWING,
    /** An arrow, a film or a play sign moves the way it points, and back. */
    NUDGE,
    /** Something that arrives: a download, an update, a box. */
    DROP,
    /** A magnifying glass looks around. */
    LOOK,
    /** A speaker, a network or a screen gives off a pulse. */
    PULSE,
    /** Everything else: a small hop. */
    POP;

    public static final long LENGTH_MS = 520;

    /** The gesture for an icon, from the name of its picture. */
    public static IconMotion of(String name) {
        name = name.substring(name.indexOf('_') + 1);   // without the prefix: the home's ends in "box"
        if (has(name, "gear", "settings")) return TURN;
        if (has(name, "refresh", "restart", "replay")) return SPIN;
        if (has(name, "play", "next", "start", "movie", "series", "forward", "pause", "tune", "shuffle", "chevron")) return NUDGE;
        if (has(name, "heart", "star")) return BEAT;
        if (has(name, "remote", "timer", "bedtime", "schedule", "clock", "sleep", "event", "history", "night", "moon", "bell", "hourglass")) return SWING;
        if (has(name, "update", "download", "storage", "package", "delete", "trash", "shop", "box")) return DROP;
        if (has(name, "search", "eye")) return LOOK;
        if (has(name, "speaker", "bluetooth", "wifi", "lan", "router", "live", "tv", "screen", "music", "volume", "public")) return PULSE;
        return POP;
    }

    private static boolean has(String name, String... words) {
        for (String w : words) if (name.contains(w)) return true;
        return false;
    }

    /**
     * Where the icon is at t, from 0 to 1: across and down as shares of its size, its scale, and its angle in degrees.
     * Every gesture starts and ends at rest, so that no picture has to look the same another way round.
     */
    public void pose(float t, float[] out) {
        float x = 0, y = 0, scale = 1, turn = 0, fade = 1 - t, hop = (float) Math.sin(Math.PI * t);
        switch (this) {
            case TURN:
                turn = 55 * (float) Math.sin(Math.PI * Math.sqrt(t));
                break;
            case SPIN:
                turn = 360 * (1 - fade * fade * fade);
                break;
            case BEAT:
                scale = 1 + 0.2f * Math.abs((float) Math.sin(2 * Math.PI * t)) * (1 - 0.45f * t);
                break;
            case SWING:
                turn = 17 * (float) Math.sin(3 * Math.PI * t) * fade;
                break;
            case NUDGE:
                x = 0.17f * (float) Math.sin(2 * Math.PI * Math.sqrt(t)) * fade * 1.6f;
                break;
            case DROP:
                y = -0.2f * Math.abs((float) Math.sin(2 * Math.PI * t)) * fade;
                break;
            case LOOK:
                x = 0.1f * (float) Math.sin(2 * Math.PI * t);
                y = -0.1f * hop;
                turn = -12 * hop;
                break;
            case PULSE:
                scale = 1 + 0.18f * (float) Math.sin(2 * Math.PI * t) * fade * 1.3f;
                break;
            default:
                scale = 1 + 0.16f * hop;
                y = -0.08f * hop;
        }
        out[0] = x;
        out[1] = y;
        out[2] = scale;
        out[3] = turn;
    }
}
