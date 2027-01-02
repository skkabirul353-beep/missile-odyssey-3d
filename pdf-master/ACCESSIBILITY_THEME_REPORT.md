# Accessibility of the themes

## Contrast

`GlassContrastTest` measures every theme, light and dark, on the **worst** ground it can meet: each background light at full strength,
each kind of glass on it, and dense glass over a pure white and a pure black page. Custom was measured with 150 random and extreme
choices, such as white, black and pure yellow, at all transparencies. All passed.

| Required at least | |
|---|---|
| Text | 7 : 1, on chips 4.5 : 1 |
| Second text, links, text on chosen parts and main buttons | 4.5 : 1 |
| White icons on their tiles | 3 : 1 |
| Chosen entry of the navigation | 3 : 1 in the worst case, see below |

Lowest values of the built-in themes; Custom with its defaults:

| Theme | text | second text | accent | chosen | float | navigation | navigation, chosen | main button | hero | icon |
|---|---|---|---|---|---|---|---|---|---|---|
| Arctic dark | 7.1 | 4.6 | 4.6 | 4.5 | 8.5 | 5.6 | 4.1 | 7.6 | 6.0 | 3.4 |
| Arctic light | 11.1 | 4.9 | 4.9 | 5.7 | 11.5 | 7.1 | 3.6 | 4.8 | 4.9 | 3.4 |
| Aurora dark | 7.0 | 4.5 | 4.5 | 4.5 | 8.4 | 5.8 | 4.3 | 7.7 | 6.0 | 3.4 |
| Aurora light | 8.3 | 4.8 | 4.8 | 5.9 | 12.1 | 7.7 | 4.4 | 4.8 | 4.9 | 3.4 |
| Classic dark | 7.1 | 4.6 | 4.6 | 4.6 | 8.7 | 5.9 | 4.4 | 7.7 | 6.0 | 3.4 |
| Classic light | 10.2 | 4.8 | 4.8 | 5.6 | 12.1 | 7.7 | 3.8 | 4.8 | 4.9 | 3.4 |
| Cosmic dark | 7.0 | 4.5 | 4.5 | 4.5 | 8.3 | 5.8 | 4.3 | 7.7 | 6.0 | 3.4 |
| Cosmic light | 8.6 | 4.8 | 4.9 | 5.8 | 12.1 | 7.7 | 4.3 | 4.8 | 4.9 | 3.4 |
| Custom dark | 7.0 | 4.6 | 4.6 | 4.5 | 8.4 | 5.7 | 4.2 | 7.7 | 6.0 | 3.4 |
| Custom light | 9.9 | 4.8 | 4.9 | 5.6 | 12.0 | 7.7 | 3.8 | 4.8 | 4.9 | 3.4 |
| Emerald dark | 7.1 | 4.6 | 4.6 | 4.5 | 8.6 | 5.8 | 4.2 | 7.6 | 6.0 | 3.4 |
| Emerald light | 10.6 | 4.8 | 5.0 | 5.7 | 12.1 | 7.7 | 3.8 | 4.8 | 4.9 | 3.4 |
| Graphite dark | 7.0 | 4.6 | 4.6 | 4.5 | 8.4 | 5.6 | 4.2 | 7.7 | 6.0 | 3.4 |
| Graphite light | 10.4 | 4.9 | 4.9 | 5.8 | 12.1 | 7.7 | 3.9 | 4.8 | 4.9 | 3.4 |
| Ocean dark | 7.1 | 4.6 | 4.6 | 4.5 | 8.6 | 5.7 | 4.2 | 7.6 | 6.0 | 3.4 |
| Ocean light | 9.7 | 4.9 | 4.9 | 5.5 | 12.2 | 7.7 | 3.8 | 4.8 | 4.9 | 3.4 |
| Sunset dark | 7.0 | 4.6 | 4.6 | 4.5 | 8.3 | 5.7 | 4.3 | 7.7 | 6.0 | 3.4 |
| Sunset light | 9.8 | 5.0 | 5.0 | 5.4 | 12.1 | 7.7 | 3.7 | 4.8 | 4.9 | 3.4 |

**Exception:** the chosen entry of the navigation is small text that can fall to 3.6 : 1 (custom: 3.1 : 1) when only black or only white content
lies below the blurred bar. On the background itself it is at least 5.9 : 1. The entry is also marked by its capsule and a filled icon.

## Other checks

| Topic | State |
|---|---|
| Selection | Never by colour alone: frame and check on theme cards, edge and fill on chips, capsule and filled icon in the navigation |
| Screen reader names | Theme cards are options with name and state; colours are read as “Main color: Teal”. Checked by test, not with TalkBack |
| Touch targets | At least 48 dp, colour dots too. Checked by `ScreensTest` |
| Text at 150 % | Main screens and most used tools checked |
| Keyboard focus | Controls below the floating bar are scrolled above it. The focus ring is the one of Material in the accent of the theme |
| Reduced motion | “Remove animations” in Android also removes the fade between themes |
| Reduced transparency | Own setting, works with every theme |
| Colour blindness | Groups of tools differ in hue only slightly for some people; their icons and names differ too |

## Not tested

TalkBack by hand, real phones in sunlight, switch access.
