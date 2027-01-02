# Liquid glass design system

Colours: [THEME_PALETTE_SPECIFICATION.md](THEME_PALETTE_SPECIFICATION.md). Themes: [THEME_ARCHITECTURE.md](THEME_ARCHITECTURE.md).
Icons: [ICON_SYSTEM.md](ICON_SYSTEM.md). Code: `ui/theme/Glass.kt` (material), `ui/components/` (parts).

## Idea

Clear, light glass above a soft coloured light. Documents are the brightest thing on the screen. What serves them is glass: the light
behind it shines through, its edge catches light at the top left, and it throws a faint shadow. The accent of the theme marks what is
chosen and the next step, and nothing else. The look is inspired by modern glass interfaces. It uses no pictures, icons or code of
another company.

## What changed from the first glass design

| | Before | Now |
|---|---|---|
| Cards, light | White 90 → 72 % | White sheen 82 % in the lit corner, then 60 → 42 % |
| Cards, dark | 18 → 10 % | 16 % sheen, then 11 → 8 % |
| Navigation, light and dark | 82 and 84 % | about 62 and 63 %, with live blur |
| Sheets with settings | 86 and 90 % | 71 and 74 % |
| Shadows | Up to 18 dp, navy | Fainter and in the tint of the theme |
| Chosen chips, tabs, tools | Solid blue | Clear glass in the accent with a fine accent edge |
| Background | One pale gray-blue | Three-step gradient with four soft lights per theme |
| Bars over document pages | 95 to 97 % | 87 to 97 %. They stay dense on purpose, because a page below must not disturb the captions |

## Variants

| Name in the concept | In code | Use |
|---|---|---|
| Light and dark glass | `glass(shape, CARD)` | Cards, panels, search. Light or dark comes from the theme |
| Floating glass | `glass(shape, FLOAT)` | Navigation, tool bars, page counter, menus: denser, higher |
| Pressed glass | `glass(shape, INSET)` | Chips, fields, rails inside of a card. No shadow |
| Colour-tinted glass | `glass(shape, TINT)` | Chosen parts: accent over clear glass, accent edge, accent text |
| Premium highlight glass | `glass(shape, HIGHLIGHT)`, `brandFill` | The main button |

Blur is set per kind of part: navigation 22 dp; dialogs and sheets 36 px by Android itself; cards, bars over pages and everything in
viewers and editors none.

## Parts

| Concept | Code |
|---|---|
| GlassSurface, GlassCard | `Modifier.glass`, `Panel`, `SettingsCard`, `ToolCard` |
| GlassNavigationBar | `BottomNavigationBar`, `SideRail` |
| GlassToolbar | `AppTopBar`, `Capsule`, `ExportBar` |
| GlassBottomSheet, GlassDialog, menu | `GlassSheet`, `GlassDialog`, `GlassMenu` |
| AmbientGradientBackground | `Modifier.backdrop()` |
| ThemePreviewCard, ThemeStudioScreen | `ui/settings/ThemeStudio.kt` |

## Rules

1. **Document pages are never blurred, tinted or covered by glass that has to be looked through.**
2. Live blur exists once: below the bottom navigation, over lists. Editors, viewers and previews have none.
3. Never put a card on a card. What lies inside a card is pressed in.
4. Screens never name a colour. They use `MaterialTheme.colorScheme` and `MaterialTheme.extra`.
5. One highlighted action per screen.
6. A chosen option changes its fill, its edge and its text colour.
7. Ready-made parts first.

## Adapting to the device

| Level | When | Look |
|---|---|---|
| Full | Android 12 and newer, enough memory, battery saver off | Translucent surfaces, live blur below the navigation; dialogs and sheets 82 to 86 % where the phone blurs behind windows, else 98 % |
| Simple | Android 8 to 11, devices marked as low on memory, battery saver on | The same surfaces; the navigation is denser and does not blur |
| Solid | “Reduce transparency” in the settings | Opaque surfaces, plain borders, no backdrop |

Shadows are drawn from Android 9 on. Below that, edges alone separate the layers.

## Layouts

| Width | Navigation | Home | Editors and tools |
|---|---|---|---|
| under 340 dp, or large text | Floating bar | 2 columns | Preview above a sheet with tabs |
| up to 599 dp | Floating bar | 3 columns | Preview above a sheet with tabs |
| from 600 dp | Floating rail | Last document beside the quick actions; as many cards as fit | From 700 dp settings stand beside the preview; the annotation editor has a tool panel left and a style panel right |

Lists end above the floating bar, and a control that gets the keyboard focus is scrolled above it. Forms are at most 640 dp wide.

## Motion

| Moment | Motion |
|---|---|
| Press | The part shrinks to 96.5 % on a spring |
| Selection in navigation and tabs | The mark slides to the new place on a spring; the icon grows by 8 % |
| New screen | Fade with a growth from 97 %, 200–240 ms; back is faster |
| Categories, settings | Open and close in place; the arrow turns |
| Viewer bars | Slide out while reading |
| New theme | The old look fades out over the new one in 340 ms; nothing moves |
| Finished job | The check springs in while a ring opens once |

Progress is always real progress. All of this stands still when “Remove animations” is on in Android.

## Accessibility

See [ACCESSIBILITY_THEME_REPORT.md](ACCESSIBILITY_THEME_REPORT.md).

## Ads

One labelled banner inside the scrolling Home list. A full-screen ad can appear only after the user closes a finished result, at the
earliest after four jobs and with at least five minutes between two of them. Never in viewers, editors, tools, pickers, on a result or
while a job runs.
