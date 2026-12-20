# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions use the app's
`versionName` (`y<YY>-v<N>`), with the matching `versionCode` in brackets.

The short store notes in `metadata/en-US/changelogs/<versionCode>.txt` are written from this
file when a version is released.

## [Unreleased]

## [y26-v2] (5) - 2026-12-19

### Added
- **Chromatic aberration** effect, in a new Effects section of the settings: every glyph gets a
  red fringe on its left and a cyan fringe on its right, with a strength slider (1–10 px).
  Every few seconds a short glitch burst briefly widens and flickers the fringes.

## [y26-v1] (4) - 2026-12-19

First release of the [thec0mmrade/code-rain-wallpaper](https://github.com/thec0mmrade/code-rain-wallpaper)
fork, on top of upstream `y24-v2`. Signed with the fork's own key, so a copy installed from
F-Droid (upstream's key) has to be uninstalled before installing this one.

### Added
- **Symbol sets**, chosen in a new Symbols section of the settings:
  - **Phyrexian**, written vertically. Each column spells real Phyrexian words (confirmed words
    from the MTG Wiki dictionary), opening with the `|` bar, separated by commas and closed
    with the `.` hook, like the official `|BePe,gDEEmeLQeB.` ("All will be one"). Uses the
    bundled PhyrexianHorizontal font by Phie (SIL OFL 1.1), rotated so each column joins
    into one continuous line, with long trails so the words can be read.
  - **Katakana**, half-width and mirrored like the film's code rain, plus digits.
  - **Runic** and **Ogham**, using Android's built-in fonts. Ogham is turned so its stem
    line runs down the column. Sets the device has no font for are hidden (Android 6+).
  - **Custom font**: import any TTF, OTF or TTC file, choose the characters to rain, and
    optionally rotate them 90°. Non-font files are rejected with a message. (Upstream
    Codeberg issue #1.)
- **Color schemes**: 25 popular terminal themes from iTerm2-Color-Schemes (Dracula,
  Solarized, Gruvbox, Nord, Catppuccin, Tokyo Night, …). Applying one sets the background and
  uses one of its 8 ANSI colors for the rain (default green): the normal shade for the trail
  and the bright shade for the head and glow.
- `CREDITS.md` listing fonts, the Phyrexian word source and the color scheme source.
- `tools/gen_schemes.py`, which regenerates `assets/schemes.json` from a pinned commit of
  iTerm2-Color-Schemes.

### Fixed
- Two render loops could run at once, so the rain fell about twice as fast as intended and
  used about twice the CPU. Each `::frame` reference created a new `Runnable`, so
  `removeCallbacks` never cancelled anything.
- The wallpaper now holds its intended 24 fps (it measured about 15 fps once the duplicate
  loop was removed). Frames are scheduled on a fixed clock instead of adding draw time and a
  10 ms sleep to every frame.
- Crash (`NullPointerException`) when Android reports the wallpaper visible before its
  surface is ready: `lockCanvas()` can return `null`, in the draw loop and in the surface
  callbacks. Likely the crash in upstream Codeberg issue #2.
- Color changes stopped reaching the wallpaper after the system wallpaper preview had been
  opened, because they were sent to the preview's destroyed engine. Every live engine now
  reloads its settings.

### Changed
- Editing a color by hand clears the color scheme highlight.
- Each wallpaper engine uses one coroutine scope, cancelled when the engine is destroyed,
  instead of starting a new scope on every settings reload.

## [y24-v2] (3) - 2024-08-13

### Changed
- Updated dependencies and shrunk the APK.

## [y24-v1] (2) - 2024-01-23

### Added
- Translations (Catalan, Spanish, Russian).

### Changed
- Improved the wallpaper settings UI.
- Lowered the minimum Android version from 8.0 (API 26) to 5.0 (API 21).

### Fixed
- Wallpaper not being updated when settings are changed.

## (1) - 2024-01-14

First release.

[Unreleased]: https://github.com/thec0mmrade/code-rain-wallpaper/compare/y26-v2...main
[y26-v2]: https://github.com/thec0mmrade/code-rain-wallpaper/compare/y26-v1...y26-v2
[y26-v1]: https://github.com/thec0mmrade/code-rain-wallpaper/compare/y24-v2...y26-v1
[y24-v2]: https://github.com/thec0mmrade/code-rain-wallpaper/compare/y24-v1...y24-v2
[y24-v1]: https://github.com/thec0mmrade/code-rain-wallpaper/releases/tag/y24-v1
