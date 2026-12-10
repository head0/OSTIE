# OSTIE for beginners

*[Version française](guide.fr.md). As of 2026-12-09: this guide describes what the app does today, not what is planned. Button names are the English ones; the app shows French names on a phone set to French.*

OSTIE is a map that works without a network. You download a region once; after that you can find your way, drop points, measure and record your track in airplane mode. Nothing leaves the phone.

## 1. Getting started

1. Install the app (the `.apk` file) and open it.
2. At first launch it offers regions. Pick one and download it, preferably over Wi-Fi: a region weighs 70 to 400 MB.
3. That is all. The map stays on the phone and never expires.

No network, or a map made elsewhere? Turn **Expert mode** on (see below), then on the **Maps** screen the line **Import a map file…** takes a map file (`.pmtiles`) from the phone: one received from someone, or made on a computer with the scripts of the OSTIE-Maps repository. A map imported this way comes without its place names, relief and contour lines for now.

### Several maps

Each map you download, open or cut is one more map on the phone: nothing is erased. **Maps** lists them under *On the phone*, the one drawn on top first. The map installed last goes on top.

Where two maps cover the same place, **one only is drawn**: the upper one hides the lower one over its whole rectangle, so that no road or name shows twice. Each map keeps its own hillshade and contour lines.

- **A · Put on top** on a map swaps which map you see where they overlap.
- **X · Delete** removes a map with its place names, relief and contour lines, after asking. The other maps stay. A ready-made region can be downloaded again.
- A region you download again replaces its own copy and nothing else. A map opened from a file, or cut from a map server, is one more map, named after its date.
- The search reads the place names of every map (a place that is in two maps is listed once). The altitude, the profile and the line of sight come from the upper map that covers the point and has relief.
- A map that was on your phone before this version stays, listed under its date.
- Each map shows what its files weigh on the phone, and the top of the screen shows the free space left.
- **A download that did not finish** (you left the screen, the Wi-Fi went away): the map is there, and its line says what is missing, for example *Missing: contours*, even without a network. With a connection, **Y · Get what is missing** downloads only those files, not the map again; it tells you how many MB first.
- **The screen goes off during a download** (phone in a pocket): Android carries on with the transfer; OSTIE waits and does nothing with the map until you wake the phone. Then it installs the map, shows it and says so. The names, relief and contour lines of a region come after its map: if the map arrived with the screen off, they are fetched once the screen is on again.
- **Update available:** when you open the screen with a connection, a region whose files changed in the catalogue says so. **Y · Update** downloads the region again (the size is on the button) and replaces its own copy. Nothing is ever downloaded unless you press it.
- A map that was on your phone before this version, or that you opened from a file or cut yourself, never says *missing* or *update available*: the app does not know where it came from. Download its region again once and it will.
- The world map is under all of them and is not in the list.

### Seeing two maps at once

Expert only: this is hidden until expert mode is on (see below), and with it off every map is drawn opaque and complete, whatever you chose. What you chose comes back when you turn expert mode on again, and is kept after a restart.

On **Maps**, a map on the phone has a **look**, shown under its name and on the **SELECT** key. **SELECT** changes it:

- **A map cut from a photo or tile server (image map):** opaque → 60 % → 30 % → *own* → opaque. A see-through image map lets the map under it show, so put it **above** the map it should be seen through (**A · Put on top**). The *own* step is a value you set yourself: with the map on that step, **left** and **right** change it by 10 % (10 to 90 %); it is the same value for every map.
- **A drawn map (a ready-made region):** complete → *lines only* → complete. Lines only drops the ground colours and the hillshade and keeps paths, roads, contour lines, rivers, buildings and place names, with a thin, soft pale edge so they stay readable on dark forest and on bright ground. Put it above a photo to read the photo with the map's lines on it.

Search, altitude, profile and line of sight do not change.

### A map from another server

OSTIE can also cut a map out of a map server you know, as long as it publishes its address in the usual form (with `{z}`, `{x}` and `{y}` in it).

This is for experts: the lines below are hidden until you turn expert mode on. **Menu** → **Expert mode** (the line says *off*) turns it on; the same line turns it off again. It is off at first and the choice is kept after a restart. Turning it off hides these lines and loses nothing: your sources are back when you turn it on, and maps already cut or opened from a file stay on the phone. Opening a map file from another app (**Open with OSTIE**) works in both modes.

1. **Maps** → **Add a map source…**: give it a name and paste its address. This is done once.
2. Put on screen the area you want, at the zoom you want to start from.
3. **Maps** → the line of your source (**Cut this view**) → **A · Cut**.
4. Choose the detail with the arrows (or ▲ ▼). The panel says what the map will show, from the view on screen (*From*) to the finest detail you ask for (*To*), and how many metres of ground one point of the image covers:

   | In the panel | What it shows |
   | --- | --- |
   | wide view | towns and main roads |
   | area | villages and roads |
   | terrain | tracks and buildings |
   | fine | houses and footpaths |
   | very fine | single trees and cars |

   It also says how many tiles and about how many MB. **A · Download**.

**A source from a file.** Mobile Atlas Creator and ATAK keep each map source in a small `.xml` file (a *customMapSource*: a name, zooms and an address). Send such a file to the phone (by mail, a messaging app or a USB cable), then tap it and choose **Open with OSTIE**, or use **Maps** → **Import a map file…**. In expert mode its line joins the sources of the Maps screen, with its zooms (*zooms 10 to 16*), and a cut then stays inside them. With expert mode off, OSTIE says so and adds nothing.

The smallest such file, to write by hand with the address of a server you may use:

```xml
<customMapSource>
  <name>My server</name>
  <minZoom>10</minZoom>
  <maxZoom>17</maxZoom>
  <url>https://tiles.example.org/{$z}/{$x}/{$y}.png</url>
</customMapSource>
```

- A source with the same name is replaced by the one in the file: sending a corrected file again is how a source is fixed.
- An address that starts with `http://` is asked over `https://`, as for every source; a server that only answers `http` gives no tiles.
- OSTIE refuses, says why and adds nothing when the file is not a map source of these tools, has no name or no address, has zooms missing, reversed or outside 0 to 22, numbers its tiles in another way (Bing-like `{$q}`, rows counted from the south, a projection other than EPSG:3857), declares a DOCTYPE, or is larger than 64 KB. Only the *customMapSource* kind is read: the WMS and multi-layer sources of Mobile Atlas Creator are not.

Good to know:

- The server sees which area you ask for. Whether its maps may be kept offline is between you and its provider: **check its terms of use**.
- Such a map is made of images: it is drawn as it is, but the search cannot find its place names, and it has no relief.
- If the network drops during the cut, the tiles that did not arrive are tried once more at the end. If some are still missing, the map is installed anyway and OSTIE says *Map installed with holes: N of its M tiles are missing*: those parts stay blank. Delete it and cut it again with a network.
- More than 20,000 tiles at once is refused: ask for less detail, or a smaller area.
- **X · Forget** removes a source from the list. Maps already cut from it stay.

### A map made on a computer (MBTiles)

Also for experts. Mobile Atlas Creator, QGIS and GDAL can save a map as one **MBTiles** file (`.mbtiles`). Send it to the phone (mail, messaging app or USB cable into `Download/`), then tap it and choose **Open with OSTIE**, or use **Maps** → **Import a map file…**. With expert mode on, OSTIE converts it on the phone into its own map file (*Converting … into a map… N %*; **BACK** cancels and leaves nothing) and installs it on top of the others, under the name written in the file. With expert mode off, OSTIE says so and adds nothing.

- In Mobile Atlas Creator: *Atlas format* → **MBTiles SQLite**. In QGIS: *Processing* → **Generate XYZ tiles (MBTiles)**, in PNG or JPEG.
- Only image maps are read (PNG, JPEG or WebP, one kind per file). A vector MBTiles (`pbf`) is refused: OSTIE's style cannot draw another schema.
- The phone needs free space for about twice the file during the conversion; if it lacks it, OSTIE says so and adds nothing.
- On the test emulator a 43 MB file took about 2 seconds.
- OSTIE refuses, says why and adds nothing when the file is not an MBTiles, has no tiles, mixes image kinds, has zooms outside 0 to 22 or bounds outside the world, holds more than 500,000 tiles, or is damaged or cut short.
- Like a cut map, it is made of images: no place names to search, no relief.

### Keep OSTIE usable over the lock screen

Also for experts: it only works while expert mode is on. **Menu** → **Over lock screen** (the line says *off*) turns it on; the same line turns it off again. It is off at first and the choice is kept after a restart.

When it is on, the screen still switches off as usual, and when you wake the phone you find OSTIE at once, without typing the password. **Whoever wakes the phone sees your map, your position and your points without the password.** The phone stays locked for everything else: pressing Home or opening another app asks for the password. Turn expert mode off and OSTIE goes back behind the lock screen at once; the choice comes back when you turn expert mode on again. Importing a map file opens the phone's file picker, which asks for the password first.

## 2. The screen

| Where | What |
| --- | --- |
| Centre | The **crosshair** (a small cross). Everything happens "where the crosshair is": you move the map under it, not the other way round. |
| Top left | The **position of the crosshair**, in MGRS. The second line ("92 99-6") is the short form, easy to say aloud. Under it, the **altitude** of the ground there ("alt. 524 m"). |
| Bottom right | Three **buttons**: **My position**, **Search** and **Menu**. Everything else is a line of the menu. While a gamepad is connected, the letter of the gamepad button that does the same is written before the name (**A · My position**); without a gamepad there is no letter anywhere. |
| Bottom left | The map credit (OpenStreetMap). |
| On the map | The **grid**: thin dark lines with numbers (see below). |

Move the map with one finger and zoom with two, as everywhere.

## 3. The basics

| I want to… | I do |
| --- | --- |
| See where I am | The **My position** button (**A** on a gamepad). The first time, accept the location request. A blue dot appears; outdoors, allow up to 30 seconds. |
| Drop a point | Put the crosshair on the place, then press **Volume +**. |
| Find a place | The **Search** button (**X** on a gamepad), then type a name, an address or coordinates. Touch a result: the map goes there. |
| Go somewhere | Put the crosshair on the destination, then **Menu** → **Go there** (**B** on a gamepad). An arrow, a bearing and a distance appear. The same line, now **Stop navigating**, ends it. |
| See the other map | **Volume −**, or **Menu** → **Next map on top**. The map on top goes under the others, so each map you have comes up in turn (with two maps they swap). A short message says which map is now on top; with one map it says there is nothing to swap. Pressed several times fast, the map drawn follows the last press, and the message names the map on top now. The order is kept after a restart, like **Put on top** in **Maps**. |
| Everything, these included | **Menu**: every action is a line there, in three groups (**Map**, **Points and measures**, **Settings**), one line each. A setting shows its state on the right, in bold when it is on (**Grid** *on*). Arrows to choose (left and right jump to the next group), confirm (**A**) to do it, close (**B**) or **Menu** to close. |

## The grid

The grid is the MGRS grid, the one the position at the top left is written in. What it shows depends on the zoom:

| View | Lines |
| --- | --- |
| Wide | Every 10 km. Very wide: every 100 km, marked with the letters of the squares. From farther still: no grid. |
| Medium | 1 km squares, numbered like the short position: in "92 99-6", the square is right of line **92** and above line **99**. |
| Close | The same, and each square cut in nine by thinner lines. They are numbered like a phone keypad upside down: 1 2 3 at the bottom, 7 8 9 at the top. The "-6" of the position says which one. |

To hide it, or show it again: **Menu** → **Grid** (the line says *on* or *off*). The app remembers your choice.

The **thick line** marks the junction of two UTM zones (the 6° E meridian passes through Luxembourg, near Useldange). On either side the grids lean opposite ways, the lines stop at the thick line and the numbers change: that is normal, as on a paper map. Each line is numbered at the top edge of the screen (vertical lines) or the left edge (horizontal ones); a horizontal line that stops at the thick line is numbered there. The panels at the top left (position, navigation, measure) never hide a number: a number that would fall under them is written just past them, to their right for a horizontal line and below them for a vertical one.

## 4. Searching

In the search you can type:

- **a place**: `marseille`, `gap`;
- **an address**: `31 route de peppange bettembourg`. If the house number is not known, the app offers the street;
- **coordinates**, in the form you have: `32U KV 92814 99399`, `92 99-6`, `49.6116, 6.1319`, `49°36'42"N 6°07'55"E`. Dot or comma both work;
- **the name of one of your points**: `Point 3`.

The **123** button switches to a digit pad with large keys; **ABC** brings the full keyboard back.

Each result shows its distance. If it is huge, you probably made a typing mistake.

Places and addresses come from a file downloaded with the region. If the search finds no name at all, download your region again (**Maps**).

## 5. Points and their symbols

**Volume +** drops a plain point, in one press (or **Menu** → **Drop a point**).

For a point with a symbol: **Menu** → **Symbol point…**, choose, then **A · Drop**.

| Symbols | For |
| --- | --- |
| Everyday | Danger, rally point, resource, vehicle, person, water, medical, observation. |
| NATO | Shape and colour say **who**: blue rectangle = friend, red diamond = hostile, green square = neutral, yellow quatrefoil = unknown. The drawing inside says **what**: empty = unit, X = infantry, oval = armour, upright cross = medical. |
| Custom | The pencil, last: type an emoji or 1 to 3 letters ("CP", "⛺"). |

Good to know:

- **Volume +** always drops a plain point: a symbol is always chosen on purpose, in the panel. The panel opens on the symbol chosen last, so ten points of the same kind are quick to drop.
- **Change or delete a point**: put the crosshair on it and open the same menu. The panel shows the point's name, with **A · Change** and **X · Delete**.
- **Saved at once:** a point dropped, changed or deleted is written to the phone right away. If OSTIE or the phone stops, it is there at the next start.

## 6. Measuring

**Menu** → **Measure**. The start is under the crosshair. Then move the map: a line follows, with the distance and the bearing. Rings around the start give the scale; the panel says how far apart they are ("Rings every 500 m").

When the map stops moving, the panel adds what the ground does along that straight line:

- the **profile**: the ground seen from the side, start on the left;
- **Up / down**: what there is to climb and descend going straight;
- **In sight** or **Hidden at 1.2 km**: can someone standing at the start see someone standing at the end, and if not, how far away the ground cuts the view. Trees and buildings are not counted.

To finish: **Menu** → **End measure**.

## 7. Recording my track

**Menu** → **Record my track**. Your way is drawn in blue and stays in the app after it is closed. To stop: same menu → **Stop the track**.

**Careful: the track is recorded only while OSTIE is on screen.** With the phone locked or in a pocket, nothing is recorded for now.

## 8. Giving my position to someone

Touch the position at the top left (or **Menu** → **Position formats**). You see the same position written three ways:

- **MGRS**: for someone with a military map or OSTIE;
- **latitude, longitude**: for emergency services, Google Maps and nearly everything else;
- **degrees, minutes, seconds**: for a hiking or marine GPS.

**A · Copy** puts it in the clipboard, ready to paste in a message. **X · Show** changes the format shown at the top left.

## 9. The bearing and the arrow

The bearing shown is **magnetic**: the figure a hand compass shows. For the arrow to be right, hold the phone **flat**, like a compass.

OSTIE does not compute routes: the arrow shows the straight line, the way is yours to choose.

## 10. With a gamepad

Everything can be done without touching the screen, except typing text.

| Button | Action |
| --- | --- |
| Volume + | Drop a point |
| Volume − | Next map on top |
| A | My position; in a panel: confirm |
| B | Go there / Stop navigating; in a panel: close |
| X | Search |
| Y | Maps |
| START | Menu (every action is in it) |
| SELECT | Position formats |
| Arrows | Move in a panel; in the menu, left and right change group |

## 11. It does not work

| Problem | What to do |
| --- | --- |
| No blue dot | You may be indoors: go out, wait 30 seconds. Check that the phone's location is switched on. |
| The map is blurry when I zoom in | You are outside the downloaded region: only the world map is left, with little detail. |
| "No connection" in Maps | Downloading a region needs a network, once. Everything else works without. |
| The search does not find my address | Not every house number is in the data, especially in France. Search for the street alone. |
| No altitude and no shaded relief | The relief is a file downloaded with the region. Download your region again (**Maps**), or press **Y · Get what is missing** if the map's line says the relief is missing. |
| No contour lines | They show from zoom 11, only for the regions that have them (Luxembourg for now), and come with a region downloaded since December 2026. Download your region again (**Maps**). |
| "This map file is damaged or incomplete: it was not installed" | The file was checked before being installed and does not hold together: a copy that stopped halfway, or a damaged file. Nothing was installed. Copy the file again from where it came from. |
| "Map … left out: OSTIE stopped while drawing it" | OSTIE closed while drawing that map, so at the next start it no longer draws it. Its file is kept. In **Maps** its line says *(left out)*: **Delete** removes it, **Put on top** tries it again (if OSTIE closes again, the next start leaves it out again). |
| The arrow jumps around | Keep the phone away from metal and magnets (magnetic case, car) and hold it flat. |
