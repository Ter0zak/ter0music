# Follow-up tasks

Work accepted during the 2026-12-16 review of the fullscreen stars and genre
search (`f64c32b6` and the review commit), kept here so each lands on its own
branch. Failure evidence below was re-verified that day unless noted.

## Baseline test failures (pre-existing before that feature work)

The fork's own styling keeps some of upstream's design-lint tests failing.
None were introduced by the feature branch; fixing them — or formally
exempting them — makes every full-suite run self-triaging, which is the
biggest available speed-up for future work.

1. **`A11yTest.everyClickIsATargetOf24OrHasRoomAroundIt`** — the bottom bar's
   rating stars are 14×14 targets crowded by the heart, on every page (70
   entries: 14 pages × 5 stars). Give the bar's star row the treatment the full player's stars
   got (24 dp hit boxes, the icon leading the box) or make room around them;
   check the bar's width budget first.
2. **`SizesTest`** — raw size literals remain in `ui/Shell.kt` (around lines
   1001–1006), `ui/Menus.kt` (761–778) and `system/MiniPlayer.kt` (500).
   Move them onto the design tokens.
3. **`ContrastTest.theFullPlayerReadsOverAYellowWash`** — the seek-time text
   (muted ink) reaches 4.17:1 where AA needs 4.5:1 over the worst-case
   yellow wash.
4. **`ColorLiteralsTest`** — fixed colors in `ter0/CardCover.kt` (47–68) and
   `ter0/Stats.kt` (345) are not on `desktop/color-literals.txt`; list each
   with its reason or tokenize it.
5. **`CrispIconSourceTest`** — icon sizes outside the tokens in
   `ter0/CardCover.kt` (49, 55, 68) and `ui/Menus.kt` (771).
6. **`TitleRowTest.theFullPlayersHeartSitsOnTheNamesCapitals`** — the heart
   sits ~1 px below the name's capitals band (`heartTop=591` vs
   `capTop=590`). The feature work did not change that geometry.
7. **`SignInLayoutTest`, `DesktopDeviceTest`, `DesktopCrashCollectorTest`,
   `MprisObjectTest`, `SettingsWindowsTest`** — reported failing on the base
   by the feature session; not re-verified in the review. Confirm each, then
   fix or file separately.

## Maintainability

8. **Tonal-surface check repeated** — `System.getProperty("ter0.upstreamLook") != "true"
   && !LocalOctoSurfaces.current.light` is written out in about five places
   (`Controls.kt`, `NowPlayingBar.kt`, `FullPlayer.kt` twice, inside
   `PlayButton`). Fold it into one helper in desktop-design so the
   definitions cannot drift apart.
9. **Liked-heart slot repeated** — the `heartLit` + `active` + tint ternary
   is copied about six times (`NowPlayingBar.kt` twice, `AlbumPage.kt`,
   `ArtistPage.kt`, `FullPlayer.kt` twice). One heart composable would fold
   them; keep `FetchHandoffTest`'s pinned source string in mind when
   touching `FullPlayer.kt`'s copy.
10. **Full player cover shifts between a library song and an outside song** —
    the star row (24 dp plus its step of air) appears for one and not the
    other, so the column moves on that transition. `PlayerRhythmTest` covers
    song↔station only. Reserve the row's room for outside songs too, or
    accept the shift knowingly.
11. **`scripts/run-dev.sh` JDK probe** — consider falling back to
    `command -v java` before erroring when JDK 25 is not at the hard-coded
    path and `JAVA_HOME` is unset.

## Process

12. **Baseline snapshot** — once 1–7 are fixed (or exempted in the tests
    themselves), a clean `:desktop:test` becomes a mechanical signal. Until
    then, treat FOLLOW-UPS.md as the snapshot to diff failure lists against.
