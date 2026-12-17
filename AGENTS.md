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

## Testing (opt-in)

- **Local `:desktop:test` and other test suites are opt-in**: do not run them
  by default unless explicitly asked. Rely on quick compile checks (such as
  `./gradlew --no-daemon :desktop:compileKotlin` or `:app:compileDebugKotlin`)
  or manual testing instead.
- Whenever local `:desktop:test` runs **are** explicitly requested on Linux:
  - Always wrap Gradle `:desktop:test` runs with `xvfb-run -a` (e.g.,
    `xvfb-run -a ./gradlew --no-daemon :desktop:test --tests ...`) so Compose
    Desktop UI test windows render on an off-screen virtual display instead of
    popping up over the user's KDE Wayland desktop.
  - Prepend `env -u WAYLAND_DISPLAY` if a test still tries to connect to Wayland
    (`env -u WAYLAND_DISPLAY xvfb-run -a ./gradlew --no-daemon :desktop:test --tests ...`).
  - Run scoped/targeted test classes first rather than the full 342-class suite
    (a full `:desktop:test` run takes ~25 minutes; never start it in the
    foreground).
  - Source-scanning tests catch most style regressions in seconds:
    `SizesTest`, `ColorLiteralsTest`, `CrispIconSourceTest`,
    `FetchHandoffTest`, `NotInLibraryMarkTest`.
  - Scene tests cover key surfaces: `PlayerRhythmTest` (full player cover
    stability), `TitleRowTest` (title row geometry), `A11yTest` (24 dp click
    targets). Scene tests save screenshots when asked with `OCTO_SHOTS=1`
    (writes `build/shots` or `OCTO_SHOTS_DIR`).
  - Known baseline failures, pre-existing on this fork, are listed in
    `FOLLOW-UPS.md`. Diff failure lists against that before investigating.
- Shared components have many consumers. Before changing `RatingStars`,
  `PlayButton`, `IconAction`, or the bottom bar, list every call site carefully.

## Working habits

- Do not write a new file and `chmod` it in the same batch of parallel tool
  calls; sequence them.
- Prefer one consolidated `rg` pass over repeated broad greps when locating
  symbols and paths.

## Shipping & Release Automation

- When asked to ship/merge: commit on the worktree branch, fast-forward merge
  into `main`, update `work` (`git branch -f work main`), push `origin main`,
  and remove the temporary worktree.
- When explicitly asked to release: verify `main` is clean, follow the repo
  version/release-notes conventions, create and push the release tag so GitHub
  Actions builds and publishes it. Never force-push or rewrite history.
  - **Desktop (`ter0-v<version>`)**: `.github/workflows/desktop-installers.yml`
    is **Linux-only** (`ubuntu-24.04`) and skips the full `:desktop:test` suite
    by default so tagging goes straight to compiling and packaging (DEB, RPM,
    Flatpak, AppImage, pacman, portable zip, and the Linux installer tarball
    `ter0music-<version>-linux-x64.tar.gz`) before publishing to
    `Ter0zak/zer0play`. The manual full Linux test suite lives in
    `.github/workflows/desktop-tests.yml` (`workflow_dispatch` only).
  - **Android (`v<version>`)**: bump `versionCode` and `versionName` in
    `app/build.gradle.kts` and push an annotated `v<version>` tag (e.g.
    `v1.0.1`). `.github/workflows/android-release.yml` builds and verifies the
    signed APK (`zer0play-android-<version>.apk`) in `Ter0zak/zer0play` and
    publishes it to `Ter0zak/zer0play-releases` for Obtainium. Running
    `android-release.yml` via `workflow_dispatch` is a dry-run build/verify
    check only and does not publish a release.
