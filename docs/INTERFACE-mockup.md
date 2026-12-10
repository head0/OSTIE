# The interface mock-up

*10/12/2026. The mock-up D-62 asks for, redone after D-67: [`mockup/index.html`](mockup/index.html). Hugo validated it on 10/12/2026, from the page and screenshots; it is coded block by block (D-74; `PLAN-phase2.md`). Decisions: D-70 to D-74, D-76. What the app does today: [`INTERFACE-today.md`](INTERFACE-today.md). No earlier mock-up existed in the repository: D-64 was a list of choices, which this page starts from.*

## Opening it

Open `docs/mockup/index.html` in a browser: one file, no network. On a PC it shows a phone frame with five choices above it: phone (Android Galaxy S7 or iPhone), orientation, theme (day, night, red night), style (*Instrument* or *Plain*, Hugo asked to see both) and language. On a phone it fills the screen and follows the phone's orientation; theme and language are in **Menu › Settings**, the style in **Menu**. Under the frame: the keyboard keys that stand for the direction pad and the volume keys, and the table of every text in French and English.

The map is a drawing made by the page: no real place, no tile server. Readouts (position, altitude, distances, profile) are computed from that drawing. Screenshots: [`mockup/shots/`](mockup/shots/).

## The screens

| Screen | Opened by | What it holds |
| --- | --- | --- |
| Map | Always there | Crosshair; position of the crosshair with altitude, distance and bearing from me (touch: formats); one line per running activity (guiding, track, download); status pills; left: zoom in, zoom out, My position; right: Menu, Search, Map, Actions |
| Action wheel | Actions button, long press on the map, Volume + long | Point · Go there · Measure · Line · Keep the map · Area · Track · Copy position. Everything acts at the crosshair. On a point, *Point* becomes *Open* that point |
| Drop a point | Wheel › Point | Name, symbols (everyday, NATO, letters), **Drop here** |
| Guiding | Wheel › Go there, a point's sheet | Straight line or along the paths (F-28), bearing, distance, climb, **Stop** |
| Measure | Wheel › Measure | Length, bearing, profile, climb, line of sight, rings; **Add a point here**, undo, keep as a line |
| New line, new area | Wheel › Line, Area | Same gestures as the measure, plus name, colour and surface |
| Track | Wheel › Track | Starts at once, named by its date; its line on the map opens **Stop and save** |
| Keep this area | Wheel › Keep the map, Map panel, a source | A frame on the map, the source, the detail in words and metres per point, tiles and weight, **Download**; the download runs behind the map |
| Search | Search button | Text or large digits; places by kind around the crosshair (F-29); my points; coordinates |
| Map panel | Map button, Volume − long | The view (Map, Photo, Lines over photo, See-through photo, in steps of 10 %), grid, relief, contours, compass ring |
| My maps | Menu, Map panel | On the phone (update, show first, delete), ready-made regions, my own maps (open a map file, sources, add a source) |
| Missions | Menu | Prepare: name, route (one of my lines), points, whether the map of the area is on the phone, length, climb and walking time, **Start**. Follow: the track starts, guiding from leg to leg, what is left, estimated arrival, **End the mission** (D-76) |
| My points, tracks and drawings | Menu | Three lists with distance and bearing from the crosshair and an eye per line; a sheet per object |
| Import, export | Menu | Pick what comes in from a GPX, KML or GeoJSON file; export everything |
| Settings | Menu | Theme, position format, language, what is shown on the map (pills, readouts), volume keys and over the lock screen (Android only), angles in degrees or mils, about, and at the very bottom the accent colour |
| Screen lock | Menu | Black screen with time, own position, battery; hold to come back |
| First start | Menu › Replay the first start | No map: *My maps* opens on the regions |

## Ideas taken, and from where

Ideas and patterns only; no name, icon, text or look was copied. TacSync was read on its site and guides on 10/12/2026, not tried.

| Idea | From | What OSTIE does differently |
| --- | --- | --- |
| A ring of actions on a long press, acting under the crosshair | TacSync | Also opened by a button and a volume key, driven by the direction pad; eight fixed actions, no second page |
| Panels on the side in landscape, the map still visible | TacSync, D-64 | The map area shrinks, so the crosshair stays in the middle of what is seen |
| Readouts at the crosshair; status pills | TacSync | Readouts stay in the top-left panel, off the map centre; pills are chosen in a plain list, no drag |
| Save the area on screen in one action, size shown first | TacSync | No account; the detail is chosen in words; any source of the user |
| Add points one by one with profile and climb; keep a measure as a line | TacSync | Points are added at the crosshair by one large button: no tap on a small target, no drag |
| List of objects by kind with an eye to hide them | TacSync | Distance and bearing from the crosshair on every line |
| Screen lock against touches in a pocket | TacSync, OsmAnd | Hold to come back |
| Zoom buttons, My position with three states | OsmAnd, Organic Maps (from memory) | Pinch is never required |
| Red night theme | TacSync, night-vision practice | Symbols keep their colours |

OsmAnd's pages on map buttons and quick actions were read; Organic Maps and Locus Map are quoted from memory.

## What changes compared with D-62 and D-64

- **Kept from D-64:** My position and Search as map buttons (3); one line to drop a point, the sheet when the crosshair is on a point (4); one chosen view for the maps, see-through in steps of 10 % (5, 6); the narrow Map panel beside the map (6); Volume + short drops a point, Volume − short changes the view and long opens the panel (7); tracks shown by choice (8); gloves and direction pad: targets of 48 dp or more, no slider, no drag (9). Also its proposals: one line per running activity, a track named by its date, lists without a search field, the sheets, three kinds of lines (action, yes / no, opening ›), the chosen line inverted.
- **Changed (D-71):** the menu in two groups gives way to the action wheel and a short menu; Volume + long opens the wheel.
- **Changed (D-72):** no expert mode; the four views and one's own maps are for everyone.
- **New:** zoom buttons; places by kind and the route along paths (F-28, F-29); lines and areas, import and export, screen lock, compass ring and pills (drawn, not planned: D-72); two styles and a red night theme to choose from; iPhone safe areas (D-70).
- **After Hugo's first look (10/12/2026):** *Instrument* keeps its shapes and colours and takes the plain font; the map under the wheel is darker. *Plain* stays in the mock-up for comparison.
- **Added at Hugo's request (D-76):** missions; readouts for the field (slope, back bearing, mils, sunrise, moon); the accent colour.
- **Still open:** the eight actions of the wheel; the long press on volume keys on the Galaxy S7 (D-64); the SOS gesture is out of scope (D-67).

## Limits of the mock-up

Checked in a desktop browser at phone sizes (640 × 360, 844 × 390, both orientations, three themes, two styles), not on a phone. The route along paths is a drawn bend, not a computed route. In a mission, the next leg is chosen by hand; reaching a point does not move on by itself. Walking time is 4 km/h plus one hour per 600 m of climb. Sun and moon values are fixed texts. Downloads, files and the clipboard are simulated. The direction pad moves through the buttons in reading order, not by position on screen.
