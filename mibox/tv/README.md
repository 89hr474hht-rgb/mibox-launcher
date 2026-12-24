# LaunchOS TV

A player for an Xtream Codes account (live channels, films, series), for the owner's Mi Box. It is a separate
app from the launcher (`com.gathin.launchos.tv`): it needs the network and a video engine, which the launcher must
not carry. Plain Java, Media3 (ExoPlayer) for playback, AndroidX RecyclerView for the lists. No Play Store, no
Google services, no analytics.

## The account

- The owner types the server, user name and password in the app (Compte). They are kept on the box only, encrypted
  with a key held by the Android Keystore; backups are off. They are never in this repo, in an APK or on the Mac.
- Nothing in the app logs, and R8 strips `android.util.Log` from the release build: every Xtream address carries
  the user name and password.
- They are never shown again once saved (an empty field means unchanged), never sent to another host or down to http
  (`Account.merge`), and never put in an Intent: the players build each stream address when they start it.
- The Xtream protocol itself sends them in every request, often over plain http. That is the provider's design.

## The parental code

`Access` holds the one rule for what may be shown and played. Screens take their lists from it, never from `Library`;
`LivePlayer` and the screens about one title (`GuardedActivity`) ask it again at each start. While a code is set and
not given, what cannot be judged (a group not known yet) is guarded too. A group is for adults by its name, an item by
the panel's `is_adult` mark, a channel also by its own name. `AccessGuardTest` reads the sources to keep it so.

## The lists kept on the box

`CatalogueDb` keeps the last complete lists in a SQLite file, written in one transaction. They are shown at once on a
cold start, then refreshed behind; nothing is dropped before the new list is in. The account is never in it, and a
damaged file is thrown away and built again. The file goes with the account when it is removed.

## Reminders

`Reminders` sets one alarm per programme, two minutes before it starts, and sets them again after a reboot or an
upgrade. A reminder shows a card over LaunchOS TV when it is in front, a short message and a
notification otherwise; it never opens the app by itself.

## What the home launcher can read

`VisionProvider` (`com.gathin.launchos.tv.vision`) is read-only and refuses any caller not signed with the same key:

- `/resume`: id, kind (movie, episode), title, subtitle, position, duration, art (a JPEG of at most 60 KB, or null);
- `/search?q=`: id, kind (live, movie, series), title, subtitle; at most 20 rows.

No address and no user name are returned. While a parental code is set, what it guards is left out. A title is opened
with the action `com.gathin.launchos.tv.OPEN` and the extras `kind` and `id`, through the same rule as any other launch.

## Upgrading and going back

- Upgrading keeps everything. Preference files and keys are the same; what is new is added beside them: the
  `groups_adult` file (ids of groups known not to be for adults), and `cat` / `adult` fields in the history and the
  channels chosen by hand. Entries written before have no group: with a parental code set, films and series in
  Reprendre show once the lists are read.
- An older version reads these files as they are and ignores what was added.
- Android refuses to install an older version over a newer one (`versionCode`). To go back, publish the older code
  under a higher version. Uninstalling first also works, but erases the account, favourites, history and settings:
  backups are off, so nothing brings them back.

## Build

```bash
cd mibox/tv
JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home ./gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease
```

The release build is signed with the LaunchOS release key (`~/.mibox-launcher/keystore.properties`, or the
`MIBOX_KEYSTORE_*` variables in CI), so a later version installs over it. Version in `VERSION`.

## Test without a real account

```bash
python3 -I mibox/tv/mock/xtream_mock.py --port 8080
```

A fake Xtream server on 127.0.0.1 (account demo / demo), with test-pattern streams made by ffmpeg. The emulator
reaches it at `http://10.0.2.2:8080`. `--redirect`, `--episodes-as-list` and `--plain-epg` mimic panels that answer that way;
`--extra` adds content for adults and the TNT channels, `--big N` adds N films, `--epg-step MIN` makes the programmes that
short, `--faults FILE` makes the lists fail or the live streams end, freeze or be refused.

Updates: the same updater as LaunchOS, reading this repository's `tv-vX.Y.Z` releases (published by
`.github/workflows/release-tv.yml`; notes from `CHANGELOG.md`). Bump `VERSION` and the changelog, then push the tag.

Study and decisions: [mibox/docs/09-appli-tv-xtream.md](../docs/09-appli-tv-xtream.md). Tests: sections C decies,
C duodecies, C quaterdecies and C quindecies of [mibox/docs/02-plan-de-tests.md](../docs/02-plan-de-tests.md).
