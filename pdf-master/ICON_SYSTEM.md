# Icon system

Code: `ui/icons/Icons.kt` (drawings), `IconBadge` in `ui/components/Cards.kt` (container).

## Drawing

138 vector icons drawn for this app. No icon library, no emoji, no bitmaps.

* Grid of 24 units, outline of 1.7 units with round ends and joins.
* A 20 % fill of the same colour for the object the icon is about.
* A document is always the page with the folded corner, as in the logo.
* Every tool has its own icon. A new tool needs a new drawing, not a variation in colour.
* Icons that point in the reading direction are mirrored for right-to-left languages.

## Container

Tools stand in a tile: white icon on a gradient of the family’s colour, a lit edge, and corners of about a third of the size.

| Size | Use |
|---|---|
| 40 dp | Rows in the settings, quick actions |
| 44–48 dp | Tool cards and rows |
| 72–88 dp | Start of a tool |

The family headings use a pale tile with a coloured icon, so that they don’t look like a tool. Icons in tool bars have no tile; the
selected one gets a round or soft-cornered mark.

## Colours

Each of the six families has its own colour in every theme. “Create & Convert” takes the accent of the theme; a family that would look
the same moves on. Graphite Luxe uses calmer colours. Values: [THEME_PALETTE_SPECIFICATION.md](THEME_PALETTE_SPECIFICATION.md).

## Names

Every tool icon has its name next to it. An icon alone is allowed only for well-known actions (back, search, share, undo) and always has a
spoken name. Decorative icons are hidden from screen readers.

## Logo

A sky-blue sheet behind a folded front sheet that carries a ribbon “M”: `ic_mark` (in the app), `ic_launcher_foreground`,
`ic_launcher_background`, `ic_launcher_mono` (themed icons), `ic_splash`.
