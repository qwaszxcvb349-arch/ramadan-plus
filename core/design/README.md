# The design system

One module, pure Compose, no data. Screens call it; it never calls a repository, a player or a saved
setting.

Everything here was read out of the Quran screens the owner already approved on the device, so this
module adds no new look. It gives the repeated parts one home: the palette, the type scale, the
spacing, the ornaments, and the Water Glass player bar.

## What is in it

| File | What it holds |
| --- | --- |
| `Palette.kt` | Every colour as a plain ARGB integer, so a JVM test can assert it and measure contrast. |
| `Color.kt` | The same colours as `Color`, for drawing. |
| `Scale.kt` | The spacing and size numbers, as plain integers. |
| `Space.kt` | The same numbers as `Dp`, plus the names a screen should use (`Space.screen`, `Space.card`). |
| `TypeScale.kt` | The type scale as numbers: slot, size, line height, weight. |
| `Type.kt` | `RamadanTypography`, built from that scale. |
| `ArabicText.kt` | Arabic-Indic digits, the ayah-end marker, the basmala's ornate brackets. |
| `Ornaments.kt` | `Medallion`: one ring, one glyph inside. |
| `Components.kt` | `RamadanCard`, `ScreenHeading`, `SectionHeading`, `HairlineRule`. |
| `PlayerBarMath.kt` | The bar's arithmetic and labels: time, bidi isolation, seek fractions, speed. |
| `PlayerBar.kt` | `WaterGlassPlayerBar`, and the glyphs it draws. |
| `Theme.kt` | `RamadanPlusTheme`, `CreamScheme`, `NightScheme`. |

## The rules it keeps

- **One medallion circle.** `Medallion` draws its own ring, so its text must be digits only
  (`ArabicText.digits(255)`). The ayah marker (`ArabicText.ayahMarker(255)`) is the other case: the
  font frames the digits, so the marker carries exactly one `U+06DD` and no ring of our own. Adding
  both is what drew a double circle on the printed page.
- **The bar is left to right on purpose.** Its numbers and transport controls are placed
  explicitly, and each time is bidi-isolated, because an RTL paragraph reorders them.
- **Numbers before `Dp`.** Spacing, sizes and the type scale are plain values first, `Dp` and
  `TextStyle` second. That is what makes them testable without an emulator.
- **No letter spacing on Arabic.** Every step of the type scale is `letterSpacing = 0.sp`; the
  Material defaults are cut for Latin and push Arabic's joined letters apart.
- **The colours are the approved ones.** If a colour needs to change, change it in `Palette.kt` and
  the palette test together, so the change is visible in review.

## How a screen uses it

```kotlin
RamadanPlusTheme {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.screen)) {
        ScreenHeading(title = "القرآن الكريم", subtitle = "اختر الوضع أولًا")
        RamadanCard(modifier = Modifier.clickable { open() }) {
            SectionHeading("متابعة القراءة")
            Text("البقرة · آية ٢٥٥", style = MaterialTheme.typography.bodyMedium)
        }
        HairlineRule()
        Medallion(text = ArabicText.digits(3), size = Sizes.medallion)
    }
}
```

The player bar takes numbers and callbacks only:

```kotlin
WaterGlassPlayerBar(
    title = "البقرة · آية ٥",
    positionMs = positionMs,
    durationMs = durationMs,
    isPlaying = isPlaying,
    loading = loading,
    repeatCount = repeatCount,
    speed = speed,
    onSeek = ::seek,
    onPlayPause = ::toggle,
    onStop = ::stop,
    onPrevious = ::previous,
    onNext = ::next,
    onCycleRepeat = ::cycleRepeat,
    onCycleSpeed = ::cycleSpeed,
)
```

Its default test tags are the ones the on-device checks already use (`playback_bar`,
`playback_position`, `playback_play_pause`, `playback_stop`, and so on), so a screen moving onto it
keeps those checks working. `tagPrefix` moves them out of the way for a second bar on one screen.

## What is not here

- No icon set: the transport glyphs are drawn, so they keep the bar's cream and gold at any size.
- No Arabic typeface. Which face, under which licence, shipped how, is a decision with a licence
  attached; the Quran's own faces stay in the Quran module beside their licence files.
- No screens and no data.
