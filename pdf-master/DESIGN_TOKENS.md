# Design tokens

The values in `ui/theme/Theme.kt` and `ui/theme/Glass.kt`. Screens use names, never raw colours.
A percentage after a colour is its opacity.

## Roles

| Role | Light | Dark | Use |
|---|---|---|---|
| Primary | `#1349B0` | `#93BEFF` | Links, selection |
| On primary | `#FFFFFF` | `#06245A` | Text on main buttons |
| Selected area | `#DDE8FF` | `#1E427F` | Selected tool or tab |
| Information | `#0A6DB0` | `#7CC8FF` | Hints |
| Background | `#F6F8FC` | `#0C1424` | Behind the glows, solid mode |
| Solid surface | `#FFFFFF` | `#142036` | Cards in solid mode |
| Text | `#0F1A2E` | `#E8EEF8` | Titles and body |
| Text, secondary | `#4C5B74` | `#B0BDD3` | Descriptions, metadata |
| Outline | `#74829B` | `#8795AF` | Fields |
| Line | `#DBE2EE` | `#2A3A58` | Separators, solid borders |
| Error | `#B42318` | `#FFB4A9` | Failed, destructive |
| Success | `#067647` | `#5FD9A0` | Finished jobs |
| Warning | `#93500A` | `#FFC978` | Needs attention |
| Favorite | `#C77700` | `#FFC24D` | Star |
| Desk | `#CDD7E6` 65 % | `#0A1224` 45 % | Shade behind pages |
| Main button | `#2A6AEA` → `#1244A8` | `#B4D2FF` → `#7FB1FA` | The one next step |
| Open PDF card | `#1F5FE0` → `#0B2B6B` | `#1C4FB8` → `#10264F` | Home only |

## Glass

Body from top to bottom; edge at the lit corner.

| Token | Light body | Light edge | Dark body | Dark edge |
|---|---|---|---|---|
| `card` | `#FFFFFF` 90 % → `#FFFFFF` 72 % | `#FFFFFF` | `#9DB4E0` 18 % → `#8AA3D4` 10 % | `#D6E4FF` 32 % |
| `float` | `#FFFFFF` 98 % → `#F5F8FE` 95 % | `#FFFFFF` | `#253453` 97 % → `#192540` 97 % | `#DCE8FF` 40 % |
| `blurred` | `#FFFFFF` 82 % → `#F6F9FF` 74 % | `#FFFFFF` | `#243352` 84 % → `#172239` 84 % | `#DCE8FF` 40 % |
| `inset` | `#E3EAF6` 62 % → `#E9EFF9` 55 % | `#C9D5E8` 50 % | `#9DB4E0` 12 % → `#9DB4E0` 18 % | `#9DB4E0` 12 % |
| `sheet` | `#FFFFFF` 86 % | | `#172239` 90 % | |
| `base` → `baseEnd` | `#F7F9FD` → `#E9EEF7` | | `#0D1526` → `#080E1B` | |

Shadow: cards 9 dp soft, 3 dp down; floating parts 18 dp soft, 8 dp down. Live blur: 22 dp with 1.5 times the colour strength.

## Tool families

Ink stands on the pale tile of headings. The vivid tiles are in [ICON_SYSTEM.md](ICON_SYSTEM.md).

| Family | Light | Dark |
|---|---|---|
| Create & Convert | `#1857C4` on `#E3EDFF` | `#93BEFF` on `#1A3157` |
| Edit & Organize | `#B04A08` on `#FFEDDD` | `#FFB878` on `#46301C` |
| PDF Management | `#0A6F78` on `#DCF3F4` | `#74D4DC` on `#143C44` |
| Security & Protection | `#2A6E3C` on `#E1F4E5` | `#8ADB9C` on `#1B3D2A` |
| Document Enhancement | `#6638C9` on `#EFE8FF` | `#C3ACFF` on `#322A57` |
| Advanced | `#AB2E6B` on `#FDE7F1` | `#FFA3CB` on `#4A2439` |

## Type

Manrope (SIL Open Font License), one variable file. All sizes follow the font size of the phone.

| Use | Size / line | Weight |
|---|---|---|
| Display | 34 / 42 | 800 |
| Greeting, titles of main screens | 26–30 / 33–38 | 800 |
| Screen title | 20–22 / 27–29 | 700 |
| Section, card title | 14–16 / 20–23 | 700 |
| Body | 14–16 / 21–24 | 500 |
| Description | 12 / 17 | 500 |
| Button | 14 / 20 | 700 |
| Caption | 11–12 / 15–16 | 600 |

Captions on buttons, tabs and tool bars shrink a little before they would be cut off. File names use up to two or three lines and end with “…”.

## Space

4, 8, 12, 16, 24, 32 dp. Touch target 48 dp. Forms up to 640 dp, content up to 1200 dp wide.

## Shape

| Token | Corner | Use |
|---|---|---|
| `GlassShape.chip` | 14 dp | Chips, fields |
| `GlassShape.card` | 22 dp | Cards |
| `GlassShape.panel` | 28 dp | Floating panels, tool bars of editors |
| `GlassShape.capsule` | round ends | Buttons, search, navigation, page counter |
| `GlassShape.circle` | circle | Back, settings |
