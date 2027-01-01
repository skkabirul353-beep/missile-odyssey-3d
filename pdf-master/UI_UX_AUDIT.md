# UI/UX audit

State of the app before the redesign (commit `7d52954`), based on reading every screen and on emulator screenshots for phone, dark theme and tablet.

## What works and stays

- 20 working tools on a clean base: Compose screens, one view model per area, a job queue on WorkManager, and two PDF engines behind `core/engine`. None of this needs to change for a new look.
- Undo, drafts that survive a stopped app, validated outputs, password handling, and originals that are never changed.
- Visible labels next to icons, 48 dp touch targets, and headings marked for screen readers.

## Problems, by how much they hurt

| # | Area | Finding | Effect | Answer |
|---|---|---|---|---|
| 1 | Previews | On phones every tool limits its preview to 42 % of the height, 420 dp at most | Pages are too small to judge a watermark or a sheet | The preview takes all space the settings don’t need; settings are short tabs that fold away; zoom in every preview |
| 2 | Discovery | Home shows 12 of 20 tools; the rest need the Tools screen | Tools are overlooked | All tools on Home in six collapsible families, with jump chips and search |
| 3 | Discovery | Rotate, delete, extract, duplicate and blank pages are hidden inside the page organizer | People search for “rotate” and don’t find it | Each gets its own entry and a screen set up for that one task |
| 4 | Icons | Generic Material icons; several tools share similar ones | No identity, slow to recognise | Own icon family with one icon per tool |
| 5 | Viewer | Two fixed bars; zoom modes hidden in a menu | The page loses about a fifth of the screen | Bars float over the page and hide while reading |
| 6 | Annotate | One long scrolling row with 14 tools and a full title bar | Tools are cut off; small canvas | Compact dock with the common tools, a grid for the rest, a style strip only when needed, side rails on tablets |
| 7 | Organizer | Tiles are 104 dp wide | Pages can’t be told apart | Two to four columns to choose from |
| 8 | Tool screens | All PDF tools look alike: a preview and a long list of settings | No guidance | A layout per task: cut points for splitting, preset cards for compressing, drag handles for cropping |
| 9 | Results | Small preview, no comparison | Quality after compression can’t be checked | Large preview, before and after slider |
| 10 | Files | Only a list | Hard to recognise documents | Grid and list |
| 11 | Settings | No default paper or unit | The same choice again and again | Default PDF settings |
| 12 | Tablet | Phone layout stretched; empty cells on Home | Wasted space | Rail, two panes, more columns |
| 13 | Options | Watermark without font choice; properties mixed with the metadata editor | Confusing, limited | Font choice; separate read-only properties |

## Missing functions found during the audit

Crop, grayscale and repair didn’t exist in the engine and had to be built and tested before they could appear in the app. “Blank PDF” was already possible in the engine but had no screen.

## Architecture

No change of architecture is needed. Two changes reach below the screens:

1. New job types (crop, grayscale, repair) next to the existing ones in `core/domain` and `core/engine`. Existing ones are untouched.
2. `material-icons-extended` is removed because the app has its own icons. This also makes the APK smaller.
