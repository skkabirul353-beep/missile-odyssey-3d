# Glass design system

Values: [DESIGN_TOKENS.md](DESIGN_TOKENS.md). Icons: [ICON_SYSTEM.md](ICON_SYSTEM.md).
Code: `ui/theme/Glass.kt` (material), `ui/theme/Theme.kt` (colours, type), `ui/components/` (parts).

## Idea

A sheet of paper under clear glass. Documents are the brightest thing on the screen. Everything that serves them is glass: you see a
soft light through it, its edge catches light at the top left, and it throws a soft shadow. Blue marks the next step and nothing else.
The look is inspired by modern glass interfaces. It uses no pictures, icons or code of another company.

## Layers

| Layer | What | Made of |
|---|---|---|
| 1 Backdrop | The light behind everything | Three or four soft glows on a near-white or midnight-navy ground. Stays still while screens move |
| 2 Desk | Where document pages lie | A shade over the backdrop |
| 3 Cards | Tools, files, settings, results | `glass(CARD)` |
| 4 Floating | Navigation, tool bars, page counter, menus | `glass(FLOAT)`, denser, deeper shadow |
| 5 Pressed in | Chips, tabs, fields, steppers | `glass(INSET)`, no shadow |
| 6 Sheets and dialogs | Settings below a preview, file actions, questions | Nearly opaque glass with a lit upper edge |

## Rules

1. **Document pages are never blurred, tinted or covered by glass that has to be looked through.** Floating bars over a page are 95 % dense.
2. Live blur exists once: below the bottom navigation, over lists. Editors, viewers and previews have none.
3. Never put a card on a card. What lies inside a card is pressed in.
4. Text stands on glass only where `GlassContrastTest` covers the pair.
5. One blue main action per screen. Everything else is glass.
6. A selected option changes its fill and its text colour, not only one of them.
7. Ready-made parts first: `Panel`, `GlassDialog`, `GlassMenu`, `GlassSheet`, `GlassTabs`, `Capsule`, `ChoiceChip`, `PrimaryButton`.

## Adapting to the device

| Level | When | Look |
|---|---|---|
| Full | Android 12 and newer, enough memory, battery saver off | Translucent surfaces, live blur below the navigation |
| Simple | Android 8 to 11, devices marked as low on memory, battery saver on | The same surfaces; the navigation is denser and does not blur |
| Solid | “Reduce transparency” in the settings | Opaque surfaces, plain borders, no backdrop |

Shadows are drawn from Android 9 on. Below that, edges alone separate the layers.

## Light and dark

Light: white glass on cool, pale ground with a hint of blue, violet and peach; navy text. Dark: blue-gray glass on midnight navy, never
pure black; main buttons turn to light blue with navy text. Icons keep the same vivid tiles in both, so tools are found again.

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
| Finished job | The check springs in while a ring opens once |

Progress is always real progress. All of this stands still when “Remove animations” is on in Android.

## Accessibility

* Measured in `GlassContrastTest` against the least favourable ground: text 7:1, secondary text and links 4.5:1, white icons on their tiles 3:1.
* Touch targets are at least 48 dp, every control has a name, and text can grow to 150 %. `ScreensTest` checks this on every tool screen.
* Favorites, selection and errors are never shown by colour alone.

## Ads

One labelled banner inside the scrolling Home list. A full-screen ad can appear only after the user closes a finished result, at the
earliest after four jobs and with at least five minutes between two of them. Never in viewers, editors, tools, pickers, on a result or
while a job runs.
