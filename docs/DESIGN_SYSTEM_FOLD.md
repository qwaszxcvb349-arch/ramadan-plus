# What the two written specs add to the approved look

Two written design systems arrived on 14 December (Claude and ChatGPT). Neither is a picture of the
app and neither replaces the direction Ahmed approved at 14:19. This file records what is taken from
them, what is refused on purpose, and the order the work happens in, so a later run does not have to
re-read 40 KB to know what was decided.

## Taken

### Theming: presets plus a free accent, lightness owned by the app
- The user picks a **preset** (the surfaces: paper, sunk, hairline, hero, ink, ink-soft, night) and
  an **accent hue**. The accent is free; the lightness and chroma that make it readable are not.
- Every derived colour is computed from the accent in **OKLCH with lightness pinned per role**, so a
  hue can never make text unreadable. The same rule gives day and night from one hue.
- The accent is validated **at pick time** against the current paper: 4.5:1 for body text, 3:1 for
  large text and icons. A failing colour is refused with a one-line reason, never silently corrected
  and never accepted and left unreadable. On a preset change a now-failing accent is named and the
  nearest passing shade is offered; the user's choice is never dropped without a word.
- Stored per half: the religious side and the messaging side each keep their own preset and accent.
- The messaging half may ship WhatsApp's own dark-green night.
- **Contrast floors, as tests, over every preset and every swatch**: 4.5:1 body text, 7:1 for Quran
  text and the hero prayer name and time, 3:1 icons and fills.
- **A guard against raw hex in UI code.** Today there are 103 literal `Color(0xFF...)` values outside
  the two theme files. The guard test fails on new ones outside a short allowlist, and the count is
  reported as it drops.

### Fixed by identity, not user-changeable
Layout, type scale, radii, one dark hero per screen, and Quran and du'a text always in ink.

### Type
- UI and numerals: **IBM Plex Sans Arabic** (OFL 1.1), with `Locale.forLanguageTag("ar-EG-u-nu-arab")`
  so every device shows Eastern digits, and a check that its digits are tabular before the countdown
  relies on them.
- Prayer names, du'a and hadith: **Amiri** (OFL 1.1). Already shipped at `assets/fonts/`, licence
  beside it, applied to the home line, the timetable and the adhan settings.
- Quran text in the reader: the reader keeps **KFGQPC Uthmanic Hafs**, not Amiri Quran, because the
  page imitates the printed book and that is the print face. Its licence is settled and recorded in
  `docs/DECISIONS.md`: it was read from the font file's own name table (IDs 0 and 13), it grants
  free use, copying and distribution provided the font is not sold, modified or altered, and the app
  ships the bytes unmodified with the licence text beside them
  (`core/quran/src/main/assets/fonts/UthmanicHafs-LICENSE.txt`). The one reading that is mine and not
  the licence's words - that unmodified redistribution inside a free app is not "reproduction" - is
  already flagged for Ahmed. Amiri Quran is therefore not needed, and Amiri (already shipped) covers
  du'a, hadith and prayer names.
- Letter-spacing 0 everywhere (tracking breaks Arabic joining). Line height 1.9-2.0 for text with
  tashkeel, 1.6 body, 1.15-1.2 numerals. System font scale honoured but capped: 1.3x body, 1.15x the
  hero time, 1.15x tab labels.

### Real defects named in both specs
| Defect | Status |
| --- | --- |
| «القرآن» header over the points card | fixed 8d6c28d: the four daily numbers are one 2x2 grid under one «اليوم» title |
| 191dp hero card | replaced by the 24-hour rule plus the large next-prayer line (8d6c28d); the card survives only for a phone with no coordinates |
| clipped du'a footnote | to judge from the next home frame, then fix with a tail spacer that clears the bar |
| duplicate heart icon (assistant tab and adhkar row) | fixed 85f4b89: assistant is a robot face, the heart belongs to dhikr |
| tiny «تغيير» city control | fixed 85f4b89: a 48dp bordered control that says «تغيير المدينة» |

## Refused on purpose
- The rounded 192dp hero card and the 60/74dp prayer rows: they belong to the other direction. The
  approved direction is the flat 24-hour rail, and the two are not merged into a third look.
- Seven tabs at 11sp: the bar is the approved five icon slots with the active dot.

## Order
1. The door frames and the approved home redesign land first (device proof, in flight).
2. Palette data, store and the contrast tests. Defaults identical to today, so a fresh install looks
   exactly like the approved screens.
3. The picker with a live contrast readout, in حسابي, one section per half.
4. Convert the screens that carry the religious identity to theme roles (home, worship, du'a,
   adhkar, the bar), then the messaging skins, reporting the literal-colour count as it falls.
