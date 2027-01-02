# Icon system

Code: `ui/icons/Icons.kt` (drawings), `IconBadge` in `ui/components/Cards.kt` (container).

## Drawing

136 vector icons drawn for this app. No icon library, no emoji, no bitmaps.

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

| Family | Tile, from top to bottom |
|---|---|
| Create & Convert | `#3F83F8` → `#1746C2` |
| Edit & Organize | `#E8711A` → `#B8430A` |
| PDF Management | `#0E97A4` → `#09606D` |
| Security & Protection | `#1D9A57` → `#0C6437` |
| Document Enhancement | `#8A63F0` → `#5529C4` |
| Advanced | `#DF4A8F` → `#A01D60` |

## Names

Every tool icon has its name next to it. An icon alone is allowed only for well-known actions (back, search, share, undo) and always has a
spoken name. Decorative icons are hidden from screen readers.

## Logo

A sky-blue sheet behind a folded front sheet that carries a ribbon “M”: `ic_mark` (in the app), `ic_launcher_foreground`,
`ic_launcher_background`, `ic_launcher_mono` (themed icons), `ic_splash`.
