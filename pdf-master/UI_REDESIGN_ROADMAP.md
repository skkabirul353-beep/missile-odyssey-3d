# Redesign roadmap

After each phase the app is built, the affected screens are tested, and [SCREEN_IMPLEMENTATION_STATUS.md](SCREEN_IMPLEMENTATION_STATUS.md) and [UI_TEST_REPORT.md](UI_TEST_REPORT.md) are brought up to date.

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
