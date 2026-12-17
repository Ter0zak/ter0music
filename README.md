# zer0play

A desktop music player for **Navidrome**, made for Linux (KDE Plasma,
Wayland or X11). It looks like Spotify or Sonor (OLED black, Catppuccin
pink) and is built on [Octo Player](https://github.com/winters27/octo-player)
(GPL-3.0), keeping Octo's audio engine.

**Newest version:** see the [latest release](../../releases/latest). See [CHANGELOG.md](CHANGELOG.md) for what each version
changed, and [FORK.md](FORK.md) for every change to Octo's own files.

![Home](docs/screenshots/home.jpg)

<table>
<tr>
<td><img src="docs/screenshots/artist.jpg" alt="Artist page"></td>
<td><img src="docs/screenshots/search.jpg" alt="Search"></td>
</tr>
<tr>
<td><img src="docs/screenshots/stats.jpg" alt="Stats"></td>
<td><img src="docs/screenshots/album.jpg" alt="Album page"></td>
</tr>
<tr>
<td><img src="docs/screenshots/queue.jpg" alt="Queue panel"></td>
<td><img src="docs/screenshots/info.jpg" alt="Info panel"></td>
</tr>
<tr>
<td><img src="docs/screenshots/mixes.jpg" alt="Mixes page"></td>
<td><img src="docs/screenshots/playlist.jpg" alt="Playlist page"></td>
</tr>
</table>

<sub>The screenshots come from the app's own picture tests, so the covers
are made-up test art.</sub>

## What it does

- **Spotify / Sonor layout**: a full-width player strip (with the album on
  its own line and an always-visible volume), the search box in the title
  bar, a Home page with a greeting and quick tiles, and headers tinted with
  the cover's colour.
- **Home**: new releases from artists you love (by full release date), most
  played, recently added, favorites and more. Shelves can be reordered and
  hidden, and cards come in three sizes.
- **Search**: results appear as you type. An artist's name gets Spotify's
  layout (top result, their songs, similar artists, their albums). Latin
  letters also find Korean and Japanese names ("jeon somi" finds 전소미).
  Composer-only credits stay out.
- **Artist pages**: Popular (mixed, yours, or Last.fm's), releases sorted by
  date, "Fans also like" (artists you don't have are dimmed), and About with
  links.
- **Playlists**: custom order, folders kept by the app (with backups),
  uploaded covers, and live lists saved to Navidrome as smart playlists.
- **Stats, as reviews**: the last 7 days, any month, any year or all time,
  each with its top artist, album and song and a bar per day or month,
  from Navidrome and this computer, Last.fm or ListenBrainz.
- **Lyrics**: synced word by word, with a romanized line under Korean,
  Japanese (kanji included) and Chinese (pinyin) lyrics.
- **AudioMuse-AI** (through its Navidrome plugin): Your mixes on Home (a
  Daily Mix, Discover Mix, Rediscover Mix and artist mixes), Sonic Mix, song paths between
  two songs, and "Sounds like" in the Info panel.
- **Downloads**: keep songs, albums and playlists on the computer; they
  play without a connection (the Downloaded page lists them).
- **Ratings and favorites**: click the stars in any song list; a pink heart
  for liked songs.
- **Discord status**, MPRIS media controls (KDE's media widget), a tray
  icon, a quality badge (hi-res / CD / lossy), ReplayGain, gapless playback,
  crossfade and an equalizer.
- Navidrome handles scrobbling. Normal playback keeps the silence in
  the recordings and adds no pauses or overlap.

## Finding songs

Press **Ctrl+F** to search your library. In Settings the same shortcut
searches settings. On an artist page, use **Search these songs** beside
**All songs** to narrow that list. Click a column heading to sort, click
it again to reverse, or click **#** to return to album order.

## Playing from an artist page

**Play** queues the full Popular ranking, including songs behind **Show all**.
Switch between Mixed, Yours and Last.fm to change the order. If Popular is
empty, Play uses the artist's albums. Shuffle still uses the full catalog.

With AudioMuse enabled, open **⋯** beside the artist's radio button.
The AudioMuse heading names the first eligible song from Popular or the
artist's albums. Choose **Sonic Mix** or **Start a path here**. To finish
a path, open another artist's menu or right-click a song and choose
**Path to here**.

## Browsing albums and playlists

Click **Playlists** in the sidebar to open the grid. Use the arrow beside
it to fold or expand the list. Right-click a year or custom folder and
choose **Pin to the top**. Drag pins above or below one another in the
sidebar, or to the left or right of another pin in the grid. Nested
folders stay within their parent. Favorites stays first.

Home and the grid follow the sidebar sort. Click a folder to browse its
contents, then use Back to return. Opening a folder in the grid leaves
the sidebar's expanded folders alone.

On album and playlist cards, click the title or artwork to browse.
Hover over the artwork and click the round Play button to start playback.
Small sidebar covers still play directly.

## Your mixes and listening history

Click the cover to browse a mix, or use the play button on hover to start listening. Right-click a track and choose **Why this song?** to see how it got in.

### Mixes
- **Daily, Discover, and Rediscover Mixes:** Home picks starting tracks daily using Navidrome plays, recent listens, and profile favorites. Discover looks for songs with at most two plays outside recent listening; Rediscover picks tracks not heard in over 30 days.
- **Artist Mixes:** Sums Navidrome plays across each artist, keeps three leading artists visible, and rotates through up to 36 artists daily.
- **AudioMuse & Filtering:** Fetches AudioMuse matches when a mix opens. Hearts add 10% and star ratings adjust score by ±6%. Mixes filter out instrumental genres and instrumental version titles.
- **Save & Customize:** Any mix can be filtered, shuffled, refreshed, or saved as a regular Navidrome playlist.

### Listening History
- **Read-Only Integrations:** In **Settings → Plays and sync**, enter a public Last.fm username/API key or ListenBrainz username (both read-only; Navidrome handles scrobbling).
- **Reviews & Timeframes:** Stats cover the last 7 days, calendar months, calendar years, and all time, matching MusicBrainz IDs first.
- **Mix History Source:** **Settings → Home → Your mixes** lets you choose a history source independently (Automatic tries Last.fm, then ListenBrainz, then Navidrome). Recent listening covers 14 days without double-counting overlapping sources.

### TheAudioDB Artist Photos
- **14-Day Disk Cache:** Artist photos are on by default. MusicBrainz IDs are looked up on TheAudioDB, rotated daily, and cached locally for 14 days so artist artwork appears immediately on launch. Turn off **Artist photos** to use library covers only.

### Cross-Device Folders & Pins Sync
- **Portable JSON:** Use **Settings → Across your devices → Folders and order → Export / Import folders & pins** (`zer0play-layout-v1`) to share playlist folders and pinned items between Desktop and zer0play for Android.

## Install

Linux x64 only (tested on CachyOS with KDE Plasma 6). No sudo needed.

1. Download `ter0music-<version>-linux-x64.tar.gz` from the
   [latest release](../../releases/latest).
2. Unpack it and run the installer:

   ```sh
   tar xzf ter0music-*-linux-x64.tar.gz
   cd ter0music-*-linux-x64
   ./install.sh
   ```

3. Start **ter0music** from the app menu (if the icon doesn't show at
   first, log out and back in, or run `kbuildsycoca6`).

## Update

From **1.2.4**, each installed copy checks public GitHub releases at
startup and every six hours. No GitHub account or GitHub CLI is needed.
When signed in to Navidrome, choose **Update → Update and restart** in
the title bar if a newer version is available. You can also use
**Settings → About → Updates → Check now**.

The app downloads the Linux archive, checks its SHA-256 checksum and
unpacks it before closing. It then installs the update, reopens and
briefly shows the new version. When upgrading from 1.2.4 or earlier,
you may need to reopen the app from the menu once. Check the version
in **Settings → About**. The update log is normally at
`~/.cache/ter0music-update.log`.

**Using 1.2.3 or earlier without an Update button?** Quit ter0music
from the tray and repeat the install steps with version 1.2.4 or later
on that computer. This one-time manual update keeps your settings.

## Uninstall

Quit ter0music from the tray first. Closing the window can leave it
running. On the computer you want to uninstall it from, run these
commands as the user who installed it. No sudo is needed.

```sh
rm -f ~/.local/bin/ter0music
rm -f ~/.local/share/applications/ter0music.desktop
rm -f ~/.local/share/icons/hicolor/scalable/apps/ter0music.svg
rm -rf ~/.local/opt/ter0music
```

This removes the app, launcher, menu entry and icon. It keeps your
settings and daily playlist folder backups (normally in
`~/.config/ter0music`), cache and offline downloads. Your Navidrome
library and other computers are unaffected.

If the menu entry lingers in KDE Plasma 6, run `kbuildsycoca6` or log
out and back in.

## Build from source

You need JDK 25, a Rust toolchain (cargo) and git.

```sh
git clone https://github.com/Ter0zak/ter0music.git
cd ter0music
JAVA_HOME=/usr/lib/jvm/java-25-openjdk ./gradlew --no-daemon :desktop:createDistributable
packaging/install.sh
```

The built app lands in `desktop/build/compose/binaries/main/app/ter0music/`.

## Server side

- **Navidrome** 0.61 or newer. An admin account unlocks scans and playlist
  cover uploads.
- **AudioMuse-AI** (optional): install its Navidrome plugin, and set the
  plugin's API URL and **API token** in Navidrome › Plugins.
- **Discord** (optional): the build carries ter0music's Discord
  application. Turn it on in Settings › System › Discord.

## What's different from Octo

- **Octo server features** (Made for you, mixes, charts, stations,
  Discovery radio) need Octo's own server next to Navidrome. They're hidden
  by default: Settings › Home › Octo server extras.
- **Updates come from this repo**, not Octo's: the title bar's Update
  button installs the newest release here (Octo's own updater is off).
- ter0music carries neither Octo's name nor its logo.

## Android

The zer0play Android app lives in `app/` and builds with JDK 25 and Android
SDK API 37. Use `./gradlew :app:assembleDebug` for a side-by-side debug build.
Signed releases are distributed through Obtainium from the private
`Ter0zak/zer0play-releases` repository.

To publish a signed Android release, set `OCTO_ANDROID_KEYSTORE` to the
existing release keystore path and provide `OCTO_ANDROID_KEYSTORE_PASSWORD`,
`OCTO_ANDROID_KEY_ALIAS` and `OCTO_ANDROID_KEY_PASSWORD` securely in the
environment. Run `scripts/publish-test-build.sh "Release notes"` with Android
SDK Build Tools 37.0.0 and authenticated GitHub CLI access to the private
release repository. Increase `versionCode` in `app/build.gradle.kts` for each release.
The script verifies the APK against the public signing certificate from 0.1.14
before uploading. Desktop `ter0-v*` tags only release desktop installers.

## License

GPL-3.0, as Octo Player. "Octo" and its logo belong to their owner.
