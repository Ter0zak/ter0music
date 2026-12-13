# ter0music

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
  from Navidrome and this computer, or from your Last.fm profile (read
  only, with your own free API key).
- **Lyrics**: synced word by word, with a romanized line under Korean,
  Japanese (kanji included) and Chinese (pinyin) lyrics.
- **AudioMuse-AI** (through its Navidrome plugin): Your mixes on Home (a
  Daily mix and one per favourite artist), Sonic mix, song paths between
  two songs, and "Sounds like" in the Info panel.
- **Downloads**: keep songs, albums and playlists on the computer; they
  play without a connection (the Downloaded page lists them).
- **Ratings and favorites**: click the stars in any song list; a pink heart
  for liked songs.
- **Discord status**, MPRIS media controls (KDE's media widget), a tray
  icon, a quality badge (hi-res / CD / lossy), ReplayGain, gapless playback,
  crossfade and an equalizer.
- Scrobbling goes through Navidrome (and from there to Last.fm).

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

Each computer checks for updates independently. On each one, install
GitHub CLI (`gh`) and run `gh auth login` with an account that can read
this private repository. To check access, run
`gh release view --repo Ter0zak/ter0music --json tagName -q .tagName`.

Quit ter0music from the tray, start the installed copy from the app menu
and sign in to Navidrome. If a newer release is available, choose
**Update → Update and restart** in the title bar. The app checks at
startup and every six hours. For a manual update, quit the app and
repeat the install steps with the latest release.

## Uninstall

Quit ter0music from the tray first. Closing the window can leave it
running. On the computer you want to uninstall it from, run these
commands as the user who installed it. No sudo is needed.

```fish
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

- **Desktop only.** Octo's Android and iOS apps, F-Droid files and release
  workflows are not part of this repo (they're kept under the tag
  `ter0-archive-mobile`).
- **Octo server features** (Made for you, mixes, charts, stations,
  Discovery radio) need Octo's own server next to Navidrome. They're hidden
  by default: Settings › Home › Octo server extras.
- **Updates come from this repo**, not Octo's: the title bar's Update
  button installs the newest release here (Octo's own updater is off).
- ter0music carries neither Octo's name nor its logo.

## License

GPL-3.0, as Octo Player. "Octo" and its logo belong to their owner.
