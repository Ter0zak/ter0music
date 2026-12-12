# ter0music changelog

The version shows in Settings > About. The middle number goes up for new
features, the last one for fixes.

## 0.2.1
- **Custom order is locked:** dragging arranges playlists only while the sort
  is Custom, so another sort never changes it. "Make this the custom order"
  starts it from the order shown.
- **Sort either way:** click the sort in use again to turn it around (A to Z /
  Z to A, newest / oldest first...); the direction shows beside it. "Reverse"
  is always in the menu too.
- **Player bar:** "Artist · Album" under the title, each its own link.
- **Sound and Settings** moved to the top right, in the title bar.
- **Quality badge** in the player bar, after Tidal's: the song's format
  ("FLAC 24/96") in the accent when the sound card runs at the song's own rate,
  or "FLAC 16/44.1 → 48" when another app holds the card at another rate.
  It reads the card's real rate; hover for the details.

## 0.2.0
- **Custom playlist order:** drag playlists in the sidebar (several at once with
  Ctrl or Shift), with a line showing where they land. "Custom" joins the sort menu.
- **Play counts go up as you listen:** the Plays column, the Info panel and
  sorting by plays update the moment a play counts, as Navidrome does.
- **Songs play at their own sample rate:** 44.1, 48, 96 kHz… instead of
  everything converted to 48 kHz. A short gap only when the rate changes.
  Needs PipeWire's allowed rates (set up 2026-12-12).
- **Maximize respects the Plasma panel:** the title bar's maximize button asks
  KWin, like Meta+Shift+Up, instead of covering the panel.
- Version numbers are ter0music's own (this file).

## 0.1.0
- Rebranded from Octo Player: name, icon, About credit, own settings folder,
  no self-updates.
- Native KDE tray: right-click menu (song, Play/Pause, Next, Previous, Open,
  Mini player, Restart, Quit), no white border, left click shows or hides,
  middle click plays or pauses, the wheel changes the volume.
- Close to tray on by default.
- Playlist sort button: name, recently updated, recently created, most songs.
- Live (internet) radio hidden; crash reports go to ter0music's own repository.
