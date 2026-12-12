#!/usr/bin/env bash
# Installs ter0music for this user (no sudo):
#   the app        -> ~/.local/opt/ter0music
#   a launcher     -> ~/.local/bin/ter0music
#   the menu entry -> ~/.local/share/applications/ter0music.desktop
#   the icon       -> ~/.local/share/icons/hicolor/scalable/apps/ter0music.svg
# Run it from the unpacked release (the folder holding ter0music/ and this
# script), or from the repo after a build. Running it again updates in place.
# The first time, it copies settings from the development sandbox
# (~/Projects/ter0music-player/.sandbox/ter0music) when ~/.config/ter0music
# doesn't exist yet. Nothing is deleted.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if [ -d "$here/ter0music/bin" ]; then
    src="$here/ter0music"
elif [ -d "$here/../desktop/build/compose/binaries/main/app/ter0music/bin" ]; then
    src="$here/../desktop/build/compose/binaries/main/app/ter0music"
else
    echo "No built ter0music next to this script. Build it first (see README)." >&2
    exit 1
fi

if pgrep -x ter0music >/dev/null; then
    echo "ter0music is running: quit it from the tray first." >&2
    exit 1
fi

dest="$HOME/.local/opt/ter0music"
echo "Installing to $dest"
mkdir -p "$HOME/.local/opt"
rm -rf "$dest.new"
cp -a "$src" "$dest.new"
rm -rf "$dest.old"
[ -d "$dest" ] && mv "$dest" "$dest.old"
mv "$dest.new" "$dest"
rm -rf "$dest.old"

mkdir -p "$HOME/.local/bin"
# A small launcher: glibc keeps fewer memory pools (MALLOC_ARENA_MAX=2),
# which saves a good deal of RAM in a many-threaded Java app.
rm -f "$HOME/.local/bin/ter0music"
printf '#!/bin/sh\nexport MALLOC_ARENA_MAX=2\nexec "%s/bin/ter0music" "$@"\n' "$dest" > "$HOME/.local/bin/ter0music"
chmod +x "$HOME/.local/bin/ter0music"

icon_dir="$HOME/.local/share/icons/hicolor/scalable/apps"
mkdir -p "$icon_dir"
icon_src="$here/ter0music.svg"
[ -f "$icon_src" ] || icon_src="$here/../desktop/src/main/resources/ter0music-icon.svg"
[ -f "$icon_src" ] && cp "$icon_src" "$icon_dir/ter0music.svg"

apps="$HOME/.local/share/applications"
mkdir -p "$apps"
cat > "$apps/ter0music.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=ter0music
GenericName=Music Player
Comment=Navidrome player
Exec=env MALLOC_ARENA_MAX=2 $dest/bin/ter0music %U
Icon=ter0music
Terminal=false
Categories=AudioVideo;Audio;Player;
StartupWMClass=ter0music
DESKTOP
command -v update-desktop-database >/dev/null && update-desktop-database "$apps" >/dev/null 2>&1 || true

sandbox="$HOME/Projects/ter0music-player/.sandbox/ter0music"
for kind in config data cache; do
    case $kind in
        config) real="${XDG_CONFIG_HOME:-$HOME/.config}/ter0music" ;;
        data) real="${XDG_DATA_HOME:-$HOME/.local/share}/ter0music" ;;
        cache) real="${XDG_CACHE_HOME:-$HOME/.cache}/ter0music" ;;
    esac
    if [ -d "$sandbox/$kind/ter0music" ] && [ ! -e "$real" ]; then
        echo "Copying your $kind from the sandbox to $real"
        mkdir -p "$(dirname "$real")"
        cp -a "$sandbox/$kind/ter0music" "$real"
        rm -f "$real/instance.lock" "$real/instance.port"
    fi
done

echo "Done. Start ter0music from the app menu (or run: ter0music)."
