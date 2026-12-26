package com.gathin.tvhome.mibox;

/**
 * What the one-time cleaning of the first Mi Box S switches off: the packages the owner chose for this box when it was
 * set up, and nothing else. Disabled for the user, never uninstalled; mibox/lists/oneday-nettoyage.txt is the same list,
 * for tools/restore.sh. Plain Java, tested on the JVM.
 */
final class Care {
    static final class Group {
        final String name, hint;
        /** Off until the owner turns it on. */
        final boolean asked;
        final String[] packages;

        Group(String name, String hint, boolean asked, String... packages) {
            this.name = name;
            this.hint = hint;
            this.asked = asked;
            this.packages = packages;
        }
    }

    static final String STOCK_HOME = "com.google.android.tvlauncher", UPDATER = "com.xiaomi.mitv.updateservice", PATCHWALL = "com.mitv.tvhome.atv";

    /** In the order they are done: Xiaomi's updater goes before PatchWall, which it would put back within minutes. */
    static final Group[] GROUPS = {
            new Group("Télémétrie et publicité", "Statistiques de Xiaomi, suivi publicitaire Alphonso, rapports envoyés à Google.", false,
                    "com.miui.tv.analytics", "tv.alphonso.alphonso_eula", "com.google.android.feedback", "com.google.android.tv.bugreportsender"),
            new Group("Services Xiaomi", "Les mises à jour qui réinstallent PatchWall, PatchWall lui-même et ses rangées de promotions.", false,
                    UPDATER, "com.mitv.download.service", PATCHWALL, "com.mitv.tvhome.michannel", "com.xm.webcontent",
                    "android.autoinstalls.config.xioami.mibox3"),
            new Group("Accueil et veille de Google", "L’ancien accueil n’est coupé que si LaunchOS est bien l’accueil de la box.", false,
                    "com.google.android.tvrecommendations", STOCK_HOME, "com.google.android.backdrop"),
            new Group("Applis préinstallées", "Mi Cast, lecteur vidéo de Xiaomi, Play Jeux, Play Films, impression, appareil photo, TalkBack.", false,
                    "com.mitv.milinkservice", "com.mitv.videoplayer", "com.google.android.play.games", "com.google.android.videos",
                    "com.android.printspooler", "com.android.camera2", "com.google.android.marvin.talkback"),
            new Group("Assistant vocal", "La recherche vocale de Google.", false, "com.google.android.katniss", "com.google.android.speech.pumpkin"),
            new Group("Netflix", "Son bouton ouvre alors l’appli choisie. À activer pour le couper de nouveau.", true,
                    "com.netflix.ninja"),
    };

    private Care() {
    }

    static String disable(String pkg) {
        return "pm disable-user --user 0 " + pkg;
    }

    /** Android's own words for "done"; anything else is a failure. */
    static boolean disabled(String said) {
        return said.contains("new state: disabled");
    }

    /** Built whole beforehand rather than bit by bit while the family watches: the best thing to do for a slow processor. */
    static String build(String pkg) {
        return "cmd package compile -m speed -f " + pkg;
    }
}
