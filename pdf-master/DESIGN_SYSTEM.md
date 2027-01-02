# Design system

Code: `ui/theme/Theme.kt` (tokens), `ui/icons/Icons.kt` (icons), `ui/components/` (components).

## Idea

Paper on a desk. Documents are the brightest thing on the screen, controls step back, and one blue leads to the next step. A page with a folded corner runs through the logo, the icons and the empty states.

## Logo

A sky-blue sheet behind a folded front sheet that carries a ribbon “M”. Files: `ic_mark` (in the app), `ic_launcher_foreground`, `ic_launcher_background`, `ic_launcher_mono` (themed icons), `ic_splash`.

## Colours

| Role | Light | Dark | Use |
|---|---|---|---|
| Primary | `#1349B0` | `#93BEFF` | Main action, selection |
| Secondary | `#0A6DB0` | `#7CC8FF` | Information |
| Background | `#F6F8FC` | `#0C1424` | Screens |
| Surface | `#FFFFFF` | `#142036` | Cards |
| Surface variant | `#E6ECF5` | `#263450` | Fields, chips |
| Text | `#0F1A2E` | `#E8EEF8` | Titles and body |
| Text, secondary | `#4C5B74` | `#B0BDD3` | Descriptions, metadata |
| Border | `#DBE2EE` | `#2A3A58` | Card edges |
| Success | `#067647` | `#5FD9A0` | Finished jobs |
| Warning | `#93500A` | `#FFC978` | Needs attention |
| Error | `#B42318` | `#FFB4A9` | Failed, destructive |
| Canvas | `#DFE5EF` | `#070D19` | Desk behind pages |

Each tool family has an accent as a pair of icon colour and container:

| Family | Light | Dark |
|---|---|---|
| Create & Convert | `#1857C4` on `#E3EDFF` | `#93BEFF` on `#1A3157` |
| Edit & Organize | `#B04A08` on `#FFEDDD` | `#FFB878` on `#46301C` |
| PDF Management | `#0A6F78` on `#DCF3F4` | `#74D4DC` on `#143C44` |
| Security & Protection | `#2A6E3C` on `#E1F4E5` | `#8ADB9C` on `#1B3D2A` |
| Document Enhancement | `#6638C9` on `#EFE8FF` | `#C3ACFF` on `#322A57` |
| Advanced | `#AB2E6B` on `#FDE7F1` | `#FFA3CB` on `#4A2439` |

Calculated contrast: every accent on its container is at least 4.8:1, secondary text at least 6.1:1, and white on the brighter end of the quick-action gradient 5.6:1. The favorite star (3.5:1) is a graphic, not text, and its state is also spoken.

## Type

Manrope (SIL Open Font License), one variable file. Display 34, screen title 22, section 17, card title 15, body 16 and 14, description 12, button 14, metadata 11 sp. All sizes follow the system font size. Captions on buttons, tabs and tool bars shrink a little before they would be cut off; file names use two lines and end with “…”.

## Icons

135 icons drawn for this app on a 24-unit grid: 1.7-unit outlines with round ends, and a 20 % fill of the same colour for the object the icon is about. A document is always the page with the folded corner. Every tool has its own icon. Icons stand in a rounded container in the family’s accent and always have a visible name next to them; icon-only buttons have a spoken label.

## Space and shape

Spacing 4, 8, 12, 16, 24, 32 dp. Corners 12 (fields, menus), 16 (cards), 22 (large cards), 28 dp (dialogs). Touch targets at least 48 dp. Forms and results are at most 640 dp wide and centered.

## Layout

| Width | Navigation | Home | Tools |
|---|---|---|---|
| under 360 dp | Bottom bar | 2 columns | Preview above tabs |
| 360–599 dp | Bottom bar | 3 columns | Preview above tabs |
| from 600 dp | Rail | as many 136 dp cards as fit | Preview beside settings |

## Motion

150–250 ms fades and short slides; cards shrink slightly while pressed; sections expand. Nothing moves when “Remove animations” is on.

## Ads

One labelled banner inside the scrolling Home list. A full-screen ad can appear only after the user closes a finished result, at the earliest after four jobs and with at least five minutes between two of them. Never in viewers, editors, tools, pickers, on a result or while a job runs.
