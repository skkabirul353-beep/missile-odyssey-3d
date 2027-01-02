# Theme architecture

## Starting point

Audit before the work, 2 January 2027 (commit `a923cb2`):

| Found | Consequence |
|---|---|
| All screens already take their colours from `MaterialTheme.colorScheme` and `MaterialTheme.extra` | A new source for these two changes the whole app. No screen had to be rebuilt |
| Colours were written down twice, for light and dark, with about 70 values each | With nine themes this would be over 1200 values that nobody can keep readable. They are now derived |
| Glass was dense; chosen parts were solid blue | New values and two new kinds of glass |
| The settings drew their small previews with fixed colours | They now show the real theme |
| The saved appearance was read after the first picture of the app | The start screen now waits for it, so no wrong theme flashes up |

Plan: theme model and storage → derivation with a contrast test → glass → Theme Studio → remaining parts → tests in all themes.

## Overview

```
Theme Studio ──► SettingsStore (DataStore) ──► Look ──► themeColors() ──► PdfMasterTheme ──► all screens
   draft              on this device         mode, theme,    derive        colorScheme, extra,
   only                                      custom, solid                 glass, backdrop
```

| Part of the concept | Code |
|---|---|
| ThemePreferences | `Look`, `ThemeMode`, `ColorTheme`, `CustomColors` in `data/Look.kt` |
| ThemeRepository | `SettingsStore.look`, `setLook`, `setTheme` in `data/Settings.kt` |
| ThemeManager | `themeColors()` in `ui/theme/Palette.kt` |
| Colour arithmetic | `ui/theme/Tone.kt` |
| PdfMasterTheme | `ui/theme/Theme.kt` |
| Glass, background | `ui/theme/Glass.kt` |
| Change of theme, blur behind dialogs | `ui/theme/Transition.kt` |

## Appearance and colour are separate

`ThemeMode` is System default, Light or Dark. `ColorTheme` is one of nine. Every combination works, and with System default the app
changes sides together with the phone.

## From a few colours to all tokens

A theme is a `Seed`: two accents, a glass tint, a clearness, and for light and dark three background colours and four lights. Everything
else is derived by `derive()`:

1. Glass from tint and clearness.
2. All **grounds** on which text can stand: the background, each light at full strength, the shade behind pages, every glass on top of
   them, and dense glass over a white and a black page.
3. If the best possible text would not be clear on one of them, the lights are turned down in small steps.
4. Text, second text, accents and the text on chosen parts start at the wanted lightness and move until they reach their contrast on
   the worst ground.
5. Six colours for the tool groups. The first takes the accent of the theme, the others keep their own colour and a distance of at
   least 18° on the colour wheel, so groups never look alike.

Lightness is measured as tone (CIE L*), hue and strength in OKLCH. No library was added.

## Storage

DataStore `settings`, on this device only: `theme`, `color_theme`, `custom_theme` (JSON), `solid_surfaces`. Unknown or damaged values
fall back to the default. People who already chose light or dark keep their choice.

## Adding a theme

Add a name to `ColorTheme` and a `Seed` to `Palette.kt`. Theme Studio, storage and contrast test pick it up by themselves.
