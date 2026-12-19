# Credits

## Fonts

- **nasin nanpa** (sitelen pona glyphs) by ETBCOR, https://github.com/ETBCOR/nasin-nanpa
  (MIT license). Bundled as `app/src/main/res/font/nasin_nanpa.otf`.
- **PhyrexianHorizontal** ("Horizontal Gibberish" v1.98) by Phie (Stas.tk), licensed under the
  SIL Open Font License 1.1. Bundled as `app/src/main/res/font/phyrexian_horizontal.ttf`,
  converted from the WOFF2 file served by The Argent Etchings
  (https://malhl.github.io/argent_etchings/). The license text ships in the app at
  `app/src/main/assets/licenses/PhyrexianHorizontal-OFL.txt`.
- Katakana, Runic and Ogham use the fonts that come with Android; nothing extra is bundled.

## Phyrexian words

The Phyrexian words in `PhyrexianWords.kt` are "confirmed words" from the MTG Wiki
(https://mtg.fandom.com/wiki/Phyrexian_(language)/Dictionary and `/Samples`), whose text is
available under CC BY-SA. The wiki sources them from Wizards of the Coast cards and materials.

Phyrexian and Magic: The Gathering are property of Wizards of the Coast. This is an unofficial
fan project, not approved or endorsed by Wizards of the Coast.

## Color schemes

The terminal color schemes in `app/src/main/assets/schemes.json` come from
iTerm2-Color-Schemes by Mark Badolato and contributors
(https://github.com/mbadolato/iTerm2-Color-Schemes), MIT license; the copyright of each scheme
belongs to its author. `tools/gen_schemes.py` regenerates the file from a pinned commit of
that repository.
