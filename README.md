# ter0music

A personal Navidrome desktop player for Linux (KDE Plasma), based on
[Octo Player](https://github.com/winters27/octo-player) (GPL-3.0) and
reshaped to look like Spotify / Sonor: OLED black with Catppuccin pink, a
full-width player strip, local playlist folders, stats, AudioMuse-AI,
Discord status and more. What changed in each version: [CHANGELOG.md](CHANGELOG.md).
What differs from Octo, file by file: [FORK.md](FORK.md). Octo's own README:
[OCTO-README.md](OCTO-README.md).

## Install (from a GitHub release)

1. Download `ter0music-<version>-linux-x64.tar.gz` from the
   [Releases](../../releases) page.
2. Unpack it and run the installer (no sudo; everything goes in your home):

   ```sh
   tar xzf ter0music-*-linux-x64.tar.gz
   cd ter0music-*-linux-x64
   ./install.sh
   ```

3. Start **ter0music** from the app menu. To update, do the same with a
   newer release (quit ter0music first).

The installer puts the app in `~/.local/opt/ter0music`, a launcher in
`~/.local/bin/ter0music`, and the menu entry in
`~/.local/share/applications/ter0music.desktop`. Settings live in
`~/.config/ter0music` (playlist folders, order, backups/).

## Build from source

Needs JDK 25, a Rust toolchain (cargo) and git.

```sh
git clone https://github.com/Ter0zak/ter0music.git
cd ter0music
JAVA_HOME=/usr/lib/jvm/java-25-openjdk ./gradlew --no-daemon :desktop:createDistributable
packaging/install.sh
```

The app lands in `desktop/build/compose/binaries/main/app/ter0music/`.

## Server side

- **Navidrome** (0.61+ for playlist pictures; full features with an admin
  account: scans, picture uploads).
- **AudioMuse-AI** (optional): install its Navidrome plugin and set the
  plugin's address and API token in Navidrome; the song menu then offers
  Sonic mix and song paths.
- **Discord** (optional): the build carries ter0music's Discord application
  id (`octo.discordAppId` in `gradle.properties`). Turn it on in Settings ›
  System › Discord.

## License

GPL-3.0, as Octo Player. "Octo" and its logo belong to their owner; this
build carries neither.
