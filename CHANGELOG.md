# ter0music changelog

The version shows in Settings > About. The middle number goes up for new
features, the last one for fixes.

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
