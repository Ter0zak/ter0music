#!/usr/bin/env bash
# Run the worktree's zer0play desktop build in its own profile, alongside the
# installed app. Everything the app reads or writes on Linux goes under this
# folder: OCTO_PROFILE_DIR moves the settings, cache and backups, lock
# included, so this run never hands over to the installed one, and the XDG
# folders keep downloads, state and desktop helpers out of the real home.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
profile="${ZER0PLAY_DEV_PROFILE:-$HOME/.local/share/zer0play-dev-profile}"

mkdir -p "$profile/config" "$profile/cache" "$profile/xdg/config" "$profile/xdg/cache" "$profile/xdg/data" "$profile/xdg/state"

export OCTO_PROFILE_DIR="$profile"
export XDG_CONFIG_HOME="$profile/xdg/config"
export XDG_CACHE_HOME="$profile/xdg/cache"
export XDG_DATA_HOME="$profile/xdg/data"
export XDG_STATE_HOME="$profile/xdg/state"

if [ -x /usr/lib/jvm/java-25-openjdk/bin/java ]; then
    export JAVA_HOME=/usr/lib/jvm/java-25-openjdk
elif [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/java" ]; then
    echo "run-dev: JDK 25 not found at /usr/lib/jvm/java-25-openjdk and JAVA_HOME is not set" >&2
    exit 1
fi

# Fewer glibc memory pools, so the JVM's heap does not fragment over a long
# listening session.
export MALLOC_ARENA_MAX=2

echo "zer0play dev profile: $profile" >&2
echo "Use your real Navidrome server in this profile; leave scrobbling off to avoid test scrobbles." >&2

cd "$root"
exec ./gradlew --no-daemon :desktop:run "$@"
