# Glass performance

**There are no frame rates.** The emulator here has no graphics chip and reports none, and no real phone was available. This report
lists how much work the design causes, and what was measured.

## Work per part

| Part | Cost |
|---|---|
| Background | Painted once per theme into a picture of 72 × 144 pixels (41 KB) and stretched. Not repainted while scrolling |
| Card | One gradient fill, one edge, one soft shadow. Brushes and shadow are prepared once per size |
| Live blur | Only below the bottom navigation, only on Android 12 and newer |
| Blur behind dialogs and sheets | Done by Android, only where the phone offers it. Not behind menus |
| Document pages | No blur, no tint, no extra layer |
| Change of theme | One picture of the screen for 340 ms |

## Measured

On the development machine, not on a phone:

| | Result |
|---|---|
| All colours of one theme | 0.6 ms, before tuning 1.2 ms |
| Built-in themes | Derived once, then kept. Theme Studio prepares them in the background |

`colorsAreReadyInTime` fails if the first number grows beyond 8 ms. A slow phone may need some ten times as long as this machine, which
would still fit into one frame while the transparency slider moves. That is an estimate.

The app tests ran on two emulators that draw with the processor only, which is slower than any current phone. Documents with 1000 pages
opened in viewer and organizer there; see [UI_TEST_REPORT.md](UI_TEST_REPORT.md).

## Less work on simple devices

Battery saver, little memory or Android 8 to 11: no live blur. “Reduce transparency”: no background picture, no transparency, no blur, no shadows.

## Open

Scrolling, start time and battery use on a low-end and a current phone.
