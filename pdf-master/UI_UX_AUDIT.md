# UI/UX audit

Two audits: the first before the redesign of 1 January 2027, the second before the glass design of 2 January 2027.

# Audit 2: before the glass design

State: commit `2e6b42b`. All 34 tools work, every screen had been reviewed in four sizes. Nothing in the processing had to change.

| # | Area | Finding | Answer |
|---|---|---|---|
| 1 | Material | Flat white cards on flat gray. Correct, but without depth or character | One glass material with backdrop, edge light and soft shadow, used by all parts |
| 2 | Hierarchy | Cards, bars and chips looked equally important | Six layers, from backdrop to sheets; chips are pressed in, bars float |
| 3 | Navigation | Full-width bar, cut off by a line | Floating bar that frosts the list below it; a floating rail on tablets |
| 4 | Home | Quick actions looked like tools; greeting small | One large “Open PDF”, three actions beside it, large greeting, settings within reach |
| 5 | Icons | Pale tiles; families hard to tell apart in the dark | Vivid tiles with white icons, the same in both themes |
| 6 | Viewer, annotation editor | Solid bars at the edges | Floating bars and panels; the page keeps its room |
| 7 | Merge | Recent documents only through the file picker | They are offered in the merge screen |
| 8 | Motion | Changes of selection jumped | Sliding marks, press and success feedback |
| 9 | Accessibility | Glass can make text harder to read | Contrast test for every pair, “Reduce transparency”, automatic fallback |
| 10 | Performance | Blur is expensive on simple phones | Live blur in one place only, three levels by device |

**Plan.** Material and tokens first, then the shared parts, so that every screen gets the look from one place; then Home, navigation, viewer
and editors by hand; then review in all sizes and both themes. View models, jobs, engines and the database stay as they are. New is one
setting (“Reduce transparency”).

**Risks looked at:** text on glass, blur over large pages, floating bars covering the end of a list, and keyboard focus behind the bar.

# Audit 1: before the redesign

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
