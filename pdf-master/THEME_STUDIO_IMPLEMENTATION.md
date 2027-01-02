# Theme Studio

Settings → Theme Studio. Code: `ui/settings/ThemeStudio.kt`.

## Screen

| Part | What it does |
|---|---|
| Preview | The real parts of the app in the chosen look: background, title, tool cards, icons, chosen and plain option, main button, navigation. On tablets also a sample of text. Stays in sight while the choices scroll |
| Appearance | System default, Light, Dark |
| Colour theme | Nine cards with the real background, glass and accents of each theme. The chosen one has a frame and a check |
| Your colors | Opens for Custom and scrolls into view |
| Apply | Changes the app and saves. Off while nothing is different; the line beside it says what is in use |

The preview is a picture for screen readers (“Preview of Ocean Blue, dark”). Nothing in it can be tapped, so it does not offer buttons
without a function.

Trying something out changes nothing in the app. Leaving without Apply drops it. Turning the phone or a restart by Android keeps it.

The cards for light and dark at the top of Settings stay as a quick way and keep the colour theme.

## Custom theme

| Setting | Choice |
|---|---|
| Main color, Second color, Background, Glass tint | Twelve colours or a mix of hue and strength |
| Gradient | Seven pairs: Aurora, Lagoon, Sunrise, Meadow, Berry, Twilight, Mist |
| Glass transparency | 0 to 100 % |
| Start over | Back to the defaults |

Safe limits: only hue and strength are taken from the user. Lightness is set by the theme: backgrounds have a tone of 92 to 98 in light
and 4 to 10 in dark. Transparency moves cards in light between 78 and 42 % and never makes a bar over a page clearer than 82 %. If a
choice would harm reading, lights and text adapt, see [THEME_ARCHITECTURE.md](THEME_ARCHITECTURE.md). Tested with 150 random and
extreme combinations.

## Change of theme

`Fade` keeps a picture of the old look and fades it out over the new one in 340 ms. The screen is laid out once and nothing moves.
Without animations, or if a device cannot take the picture, the new look is there at once.

## Tests

`everyThemeIsPreviewedAppliedAndRemembered`, `customThemeIsMixedAndRemembered`, `solidSurfacesAreRemembered` operate the real screen.
