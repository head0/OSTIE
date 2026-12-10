# The interface today

*State of 09/12/2026, after blocks 1c and 1d. French version: [`INTERFACE-today.fr.md`](INTERFACE-today.fr.md). This page lists every screen and every action of the app as it is, with what each one does and how it is reached. It is the base for the interface rethink Hugo asked for (D-62): it describes, it proposes nothing. Labels are written as the app shows them in English; the French page has the French labels.*

## 1. The map screen

Always on screen. Everything is done "where the crosshair is": the map moves under it.

| Where | What | Touching it |
| --- | --- | --- |
| Centre | The crosshair | Nothing |
| Top left | Position panel: MGRS, short form, altitude of the ground | Opens **Position formats** |
| Top left, under it | Navigation panel (arrow, magnetic bearing, distance), only while navigating | Nothing |
| Top left, under it | Measure panel (distance, bearing, rings, profile, climb, line of sight), only while measuring | Nothing |
| Bottom right | Three buttons: **My position**, **Search**, **Menu** | Does the action |
| Bottom left | The map's credit | The map library's notice |
| On the map | The grid, the points, the track, the blue dot | One finger moves the map, two fingers zoom |

Messages appear for a few seconds at the bottom (*Point 3 · …*, *Map on top: …*, *Track started*).

## 2. The keys

| Key | Action | Inside a panel |
| --- | --- | --- |
| Volume + | Drop a point | Moves the selection up (left in the symbols) |
| Volume − | Next map on top | Moves the selection down (right in the symbols) |
| Gamepad A | My position | Confirm |
| Gamepad B | Go there / Stop navigating | Close |
| Gamepad X | Search | The panel's second action (Delete, Show, Forget) |
| Gamepad Y | Maps | In Maps: Update, Get what is missing |
| START | Menu | Closes the menu |
| SELECT | Position formats | In Maps: changes a map's look |
| Arrows | Nothing on the map | Move in the panel; in the menu, left and right change group |

The letters are written on the buttons only while a gamepad is connected.

## 3. The menu

Thirteen lines in three titled groups, twelve when expert mode is off. Every action of the app has its line here (D-44).

| Group | Line | What it does | Also reached by | Expert only |
| --- | --- | --- | --- | --- |
| Map | **My position** | Centres the map on the blue dot; asks for the location permission the first time | Map button, A | |
| Map | **Search** | Opens the search panel | Map button, X | |
| Map | **Maps** | Opens the maps screen | Y | |
| Map | **Next map on top** | Puts the top map under the others, so each map comes up in turn; a message names the new top map | Volume − | |
| Map | **Grid** *on / off* | Shows or hides the MGRS grid | | |
| Points and measures | **Drop a point** | Drops a plain point under the crosshair, named *Point N* | Volume + | |
| Points and measures | **Symbol point…** | Opens the symbols panel: a new point with a symbol, or, with the crosshair on a point, change or delete that point | | |
| Points and measures | **Go there** / **Stop navigating** | Starts a straight-line navigation to the crosshair (arrow, bearing, distance), or ends it | B | |
| Points and measures | **Measure** / **End measure** | Starts a measure from the crosshair: moving the map draws the line; or ends it | | |
| Points and measures | **Record my track** / **Stop the track** | Records the path in blue while OSTIE is on screen, or stops | | |
| Settings | **Position formats** | Opens the formats panel | Touching the position panel, SELECT | |
| Settings | **Expert mode** *on / off* | Shows or hides the expert parts (section 5) | | |
| Settings | **Over lock screen** *on / off* | OSTIE stays usable over the lock screen, without the password; a warning is shown | | Yes |

The menu closes with **Close**, B or START.

## 4. The panels

### Search

A text field and a list of results, each with its distance. It takes a place, an address, coordinates in any format, or the name of a point. **123** switches to a keypad of large digits, **ABC** comes back. Touching a result moves the map there and closes the panel.

### Maps

One screen, three parts.

| Part | Lines | Actions on the selected line |
| --- | --- | --- |
| *On the phone, the upper map first* | One line per installed map: name, weight, *On top*, what is missing, *Update available*; the free space on the phone at the top | **Put on top** (A) · **Delete** (X, asks first) · **Get what is missing** or **Update** (Y, weight shown) |
| *Ready-made regions* | One line per region of the catalogue, with its weight; needs a connection | **Download** (A) |
| Expert mode only | **Import a map file…**; one line per map source (**Cut this view**); **Add a map source…** | Import opens the phone's file picker · **Cut** (A) · **Forget** (X) |

Expert mode also adds, on an installed map, the button **Look: …** (SELECT):

- an image map (cut from a source): opaque → 60 % → 30 % → a custom value → opaque; on the custom value, left and right change it by 10 %;
- a drawn map (a ready-made region): complete → lines only → complete.

To see two maps at once, the see-through map or the lines-only map must be the one **on top**.

### Cut this view (expert)

Opened from a source's line. It says that the area is what the map shows now, then the detail in words and metres per point, **From:** the view on screen **To:** the finest level, changed with the arrows (since block 1e), with the number of tiles and the approximate weight. **Download** (A), **Back**. More than 20,000 tiles is refused.

### Add a map source (expert)

Two fields, a name and an address with `{z}`, `{x}` and `{y}`, and a reminder to check the provider's terms. **Add**, **Back**.

### Position formats

The crosshair's position written three ways: MGRS, latitude and longitude, degrees minutes seconds. **Copy** (A) puts the selected one in the clipboard; **Show** (X) makes it the format of the position panel.

### Symbols

A grid of symbols: eight everyday ones, the NATO ones (four affiliations by four functions), and a custom one (an emoji or one to three letters). **Drop** (A) for a new point. With the crosshair on a point, the panel shows its name, with **Change** (A) and **Delete** (X). The panel opens on the last symbol chosen.

### First start

With no map on the phone, the maps screen opens by itself on the ready-made regions.

## 5. What expert mode changes

Off at first. The switch is a line of the menu. When on:

1. the menu gains one line, **Over lock screen**;
2. the maps screen gains **Import a map file…**, the map sources with **Cut this view**, and **Add a map source…**;
3. each installed map gains its **Look** button, and the looks chosen are applied (when off, every map is drawn opaque and complete).

Nothing else changes: the map screen, the three buttons and the other panels are the same.

## 6. Facts worth knowing before redrawing

- Two lines of the group *Map* touch the order of the maps (**Maps**, **Next map on top**), and the look of a map is a third place, inside **Maps**.
- **Grid** is a setting but sits in *Map*; **Position formats** is an action (copy my position) but sits in *Settings*.
- Three lines change their name with the state (**Go there**, **Measure**, **Record my track**); three others show their state on the right (**Grid**, **Expert mode**, **Over lock screen**).
- The panel buttons carry their own actions (A, X, Y, SELECT), which change from panel to panel; the volume keys drop a point and swap the maps on the map, and move the selection inside a panel.
- Seeing a photo through a map takes four steps: expert mode on, **Maps**, the map's line, **Look**; and the right map must be on top.
- There is no screen for the points and the tracks: a point is changed or deleted with the crosshair on it; a track cannot be deleted or renamed.
- The detail of a cut is given as zoom numbers.
- In portrait the menu lines are 27 dp tall and the expert menu covers the top panels (backlog).
