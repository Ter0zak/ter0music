# AGENTS.md

Working notes for coding agents on this repository. They add to the user's
global instructions; where the two disagree, the user's win.

## Building and running

- The desktop app builds with JDK 25 (`/usr/lib/jvm/java-25-openjdk`; set
  `JAVA_HOME` if yours lives elsewhere).
- `scripts/run-dev.sh` runs this worktree's desktop build in a profile of its
  own (`OCTO_PROFILE_DIR`, lock included), safely beside the installed stable
  app. Sign in against the real server there; keep scrobbling off in that
  profile so test listening does not scrobble.

## Testing efficiently

- A full `./gradlew --no-daemon :desktop:test` takes about 25 minutes. Never
  start it in the foreground. It is a last check, not a first one.
- Run the fast checks first, scoped to what you touched:
  - Source-scanning tests catch most style regressions in seconds:
    `SizesTest`, `ColorLiteralsTest`, `CrispIconSourceTest`,
    `FetchHandoffTest`, `NotInLibraryMarkTest`.
  - Scene tests for the surfaces you changed: `PlayerRhythmTest` (the full
    player's cover must not move between a song and a station), `TitleRowTest`
    (the title row's geometry), `A11yTest` (every click a 24 dp target or
    room around it), plus the unit tests of the code you touched.
  - One invocation, for example:
    `./gradlew --no-daemon :desktop:test --tests "app.winters.octo.desktop.search.SearchTest" --tests "*PlayerRhythmTest"`.
- Known baseline failures, pre-existing on this fork, are listed in
  FOLLOW-UPS.md. When a suite run fails, diff its failure list against that
  before investigating anything.
- Shared components have many consumers. Before changing `RatingStars`,
  `PlayButton`, `IconAction` or the bottom bar, list every call site and run
  the measurement tests above in the first pass.
- Scene tests save pictures of what they render when asked:
  `OCTO_SHOTS=1 ./gradlew :desktop:test --tests '*PlayerRhythmTest*'` writes
  `build/shots` (or `OCTO_SHOTS_DIR`). Look at what you changed at its real
  rendered size before calling it done.

## Working habits

- Do not write a new file and `chmod` it in the same batch of parallel tool
  calls; sequence them.
- Prefer one consolidated `rg` pass over repeated broad greps when locating
  symbols and paths.

## Running Desktop Tests on Linux
- Always wrap Gradle `:desktop:test` runs with `xvfb-run -a` (e.g., `xvfb-run -a ./gradlew --no-daemon :desktop:test`) so Compose Desktop UI test windows render on an off-screen virtual display instead of popping up over the user's KDE Wayland desktop.
- If a test still tries to connect to Wayland, unset `WAYLAND_DISPLAY` for the command (`env -u WAYLAND_DISPLAY xvfb-run -a ./gradlew --no-daemon :desktop:test`).

## Desktop UI Tests & Release Automation

- Always wrap `:desktop:test` runs with `xvfb-run -a` on Linux (prepend `env -u WAYLAND_DISPLAY` if a test still opens a window) so Compose Desktop windows do not steal focus.

- Run targeted test classes first; do not run all 342 `:desktop:test` classes unless explicitly requested for a release.

- When asked to ship/merge: commit on the worktree branch, fast-forward merge into `main`, update `work` (`git branch -f work main`), push `origin main`, and remove the temporary worktree.

- When explicitly asked to release: verify `main` is clean, follow the repo version/release-notes conventions, create and push the release tag so GitHub Actions builds and publishes it. Never force-push or rewrite history.
  - Desktop releases use `ter0-v<version>` tags (`.github/workflows/desktop-installers.yml`).
  - Android releases bump `versionCode` and `versionName` in `app/build.gradle.kts` and push an annotated `v<version>` tag (e.g. `v1.0.1`), which triggers `.github/workflows/android-release.yml` to build, verify, and publish the signed APK (`zer0play-android-<version>.apk`) to `Ter0zak/zer0play-releases` for Obtainium.
