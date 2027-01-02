# Redesign roadmap

## Color themes and lighter glass, 2 January 2027

| Phase | Content | State |
|---|---|---|
| 1 Audit and plan | [THEME_ARCHITECTURE.md](THEME_ARCHITECTURE.md), “Starting point” | Done |
| 2 Theme model | Themes, storage, derived tokens, contrast test | Done |
| 3 Glass | Clearer material, tinted and highlight glass, gradients | Done |
| 4 Theme Studio | Preview, Apply, custom theme | Done |
| 5 Everywhere | Navigation, dialogs, sheets, editors, settings | Done |
| 6 Sizes | Small phone, large text, tablet, landscape | Done |
| 7 Tests, corrections, build | [UI_TEST_REPORT.md](UI_TEST_REPORT.md) | Done on emulator and development machine |

## Glass design, 2 January 2027

| Phase | Content | State |
|---|---|---|
| 1 Audit and plan | [UI_UX_AUDIT.md](UI_UX_AUDIT.md), audit 2 | Done |
| 2 Design system | Material, backdrop, tokens, shared parts | Done |
| 3 Home and navigation | Greeting, quick actions, floating bar and rail, live blur | Done |
| 4 Viewer | Floating bars, search bar, glass side pane | Done |
| 5 Annotation editor | Floating tool bar and panels | Done |
| 6 Tool screens | Sheets, tabs, start screens, results, merge with recent documents | Done |
| 7 Themes | Light, dark, reduced transparency | Done |
| 8 Icons and motion | Vivid tiles, sliding marks, press and success feedback | Done |
| 9 Sizes | Small phone, large text, foldable, tablet, landscape | Done |
| 10 Tests, corrections, build | See [UI_TEST_REPORT.md](UI_TEST_REPORT.md) | Done on emulator and development machine |

Next: use on real phones (frame rate, blur, colours on a real display), then TalkBack.

## First redesign, 1 January 2027

After each phase the app is built, the affected screens are tested, and [UI_IMPLEMENTATION_STATUS.md](UI_IMPLEMENTATION_STATUS.md) and [UI_TEST_REPORT.md](UI_TEST_REPORT.md) are brought up to date.

| Phase | Content |
|---|---|
| 1 Design system and brand | Logo and launcher icon, own icon family, colour tokens for light and dark, type scale, shared components |
| 2 Home and discovery | Search with synonyms, quick actions, favorites, recent files, all tools in six families |
| 3 Navigation and files | New bar and rail, tool catalogue, file grid and list, default PDF settings |
| 4 Viewer | Floating bars, fit width, fit page, actual size, thumbnails, search, tablet side pane |
| 5 Annotation editor | Full canvas, compact dock, style strip, tablet rails |
| 6 Tool screens | One layout per task; crop, grayscale, repair, blank PDF, properties, custom layout; focused page tools |
| 7 Dark theme and tablets | Review of every screen in dark and on a tablet |
| 8 Motion and accessibility | Short transitions, reduced motion, labels, contrast, large text |
| 9 Testing and performance | All unit, engine and app tests; long documents |
| 10 Debug APK | Final build |

## Rules that hold in every phase

- A tool appears only when it works. No dummy buttons, progress or output.
- Existing functions and processing stay. Screens may change, tests move with them.
- No ads in editors, previews, pickers or while a job runs.
- Originals are never overwritten.
