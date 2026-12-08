# Objects of a session, version 1

What a session holds: points, notes, tracks, lines, areas. This page says which kinds exist, which fields each one carries, how every value is written, and what private and shared mean. The file these objects are saved in is described in [`session-file.md`](session-file.md); this page is about what is inside the `fields` of its events.

A test (`ObjectsFormatDocTest`) reads this page and the code: a kind, field, visibility, colour or symbol that exists in the code without a table row here fails the build.

## How an object is built

An object is not stored as such. It is what remains once every event about it has been applied (D-05):

- `object.create` gives the first fields, among them `kind` and `visibility`;
- `object.update` gives new values for some fields; an empty value removes the field;
- `object.delete` removes the object for good.

For each field the value of the most recent event wins (the event with the highest stamp), whoever wrote it. Every value is text. A field or a kind a reader does not know is kept and passed on untouched, so a module or a newer version can add its own.

## Kinds

The `kind` field says what the object is. It is set at creation and never changes.

| Kind | What it is | Fields it uses |
| --- | --- | --- |
| `poi` | A point of interest (F-03). | `lat`, `lon`, `name`, `note`, `symbol`, `glyph`, `photo` |
| `note` | A text that is not a marked point. Declared; no screen writes it yet. | `note`, `name`; `lat` and `lon` if it is tied to a place |
| `track` | The path a device has travelled, recorded as it moves (F-02). | `name`, `path.<n>` |
| `measure` | A distance measured on the map. Declared; today a measure lives on the screen only and nothing is written, so its fields are not defined yet. | none yet |
| `line` | A line drawn by hand: a route, a boundary (F-20). | `name`, `colour`, `note`, `path.<n>` |
| `area` | An area drawn by hand: a zone (F-20). A line whose last point joins the first. | `name`, `colour`, `note`, `path.<n>` |

Every kind also carries `kind` and `visibility`.

## Fields

| Field | Meaning | How the value is written |
| --- | --- | --- |
| `kind` | What the object is. | One of the kinds above, or a kind owned by a module. |
| `visibility` | Whether the object may leave the device. | `private` or `shared`, see below. Absent or unknown reads as `private`. |
| `name` | The one line of text shown with the object (the "one line of text" of F-03, the name of F-20). | Free text, UTF-8. One line by convention; the format does not forbid a line break. |
| `note` | A longer free text. | Free text, UTF-8. |
| `lat` | Latitude of a point. | WGS84 decimal degrees as text, `.` as the decimal mark, south negative: `49.6116`. |
| `lon` | Longitude of a point. | WGS84 decimal degrees as text, `.` as the decimal mark, west negative: `6.1319`. |
| `symbol` | The symbol of a point. | An id of the symbols table below. Absent or unknown: a plain point. |
| `glyph` | What a `custom` symbol draws. | An emoji, or 1 to 3 letters. Only read when `symbol` is `custom`. |
| `colour` | The colour of a line or an area. | A name of the colours table below. Absent or unknown: the default. |
| `photo` | The photo of a point. | The SHA-256 of the JPEG file: 64 hex digits, lowercase. See "Photo". |
| `path.<n>` | The points of a track, a line or an area, in chunks numbered `path.0`, `path.1`… | `lat,lon` pairs separated by one space. See "Points of a track, a line, an area". |

## Symbols

A point without `symbol` is a plain point. The ids below are the whole set of version 1 (D-14).

| Symbol | What it marks |
| --- | --- |
| `point` | A plain point. Same as no symbol. |
| `danger` | A danger. |
| `rally` | A rallying point. |
| `resource` | A resource. |
| `vehicle` | A vehicle. |
| `person` | A person. |
| `water` | Water. |
| `medical` | Medical help. |
| `observation` | An observation post. |
| `custom` | The user's own symbol: the `glyph` field holds what to draw. |

NATO ground units are named `nato.<affiliation>.<function>`. Each carries its MIL-STD-2525C code, the one TAK tools read (D-15).

| Symbol | 2525C code | What it marks |
| --- | --- | --- |
| `nato.friend.unit` | `SFGPU----------` | Friend, unit |
| `nato.friend.infantry` | `SFGPUCI--------` | Friend, infantry |
| `nato.friend.armour` | `SFGPUCA--------` | Friend, armour |
| `nato.friend.medical` | `SFGPUSM--------` | Friend, medical |
| `nato.hostile.unit` | `SHGPU----------` | Hostile, unit |
| `nato.hostile.infantry` | `SHGPUCI--------` | Hostile, infantry |
| `nato.hostile.armour` | `SHGPUCA--------` | Hostile, armour |
| `nato.hostile.medical` | `SHGPUSM--------` | Hostile, medical |
| `nato.neutral.unit` | `SNGPU----------` | Neutral, unit |
| `nato.neutral.infantry` | `SNGPUCI--------` | Neutral, infantry |
| `nato.neutral.armour` | `SNGPUCA--------` | Neutral, armour |
| `nato.neutral.medical` | `SNGPUSM--------` | Neutral, medical |
| `nato.unknown.unit` | `SUGPU----------` | Unknown, unit |
| `nato.unknown.infantry` | `SUGPUCI--------` | Unknown, infantry |
| `nato.unknown.armour` | `SUGPUCA--------` | Unknown, armour |
| `nato.unknown.medical` | `SUGPUSM--------` | Unknown, medical |

## Colours

A short list of names, not free RGB: each platform draws a name in the shade that reads well on its map, and an export to another tool turns a name into that tool's own colour.

| Colour | Note |
| --- | --- |
| `red` | The default: what an object without `colour`, or with a name the reader does not know, is drawn in. |
| `orange` | |
| `yellow` | |
| `green` | |
| `blue` | |
| `purple` | |
| `black` | |
| `white` | |

An unknown value is not an error and is not rewritten: it stays in the journal, so a newer version that knows it shows it.

## Points of a track, a line, an area

The points are kept in fields named `path.0`, `path.1`, `path.2`… Each one is a chunk of the line:

```
"path.0": "49.6116,6.1319 49.6117,6.132"
```

- A pair is `latitude,longitude` in WGS84 decimal degrees, rounded to a millionth of a degree (about 0.1 m). Pairs are separated by one space.
- The line is every chunk read in the order of its number. The numbers need not follow each other without gaps; the next chunk takes the highest number plus one.
- A pair that cannot be read is skipped, the rest of the line is kept.
- **A track only grows:** recording adds a new `path.<n>` in an `object.update` now and then, and never writes an old chunk again. A long track costs many small events instead of one event rewritten again and again.
- **A line or an area can be corrected:** writing a `path.<n>` again replaces that chunk (the most recent value wins, as for every field), and writing it empty removes it.
- **An area is closed by its kind**, not by its points: the first point is not written a second time at the end, the reader joins the last point to the first. An area needs three points to enclose anything.

Limit of version 1: if two devices each add the chunk with the same number to the same object without having seen each other, only the more recent of the two chunks is shown. Both events stay in the journal.

## Photo

The journal never holds an image. A point's `photo` field holds the SHA-256 of the JPEG file, as 64 lowercase hex digits; the file itself is kept beside the session under the name `<sha-256>.jpg`.

- A device refuses to write a value that is not 64 lowercase hex digits. The value becomes a file name, so nothing else may pass.
- A malformed value received from elsewhere reads as "no photo".
- One photo per point. An empty value removes it.
- The reference follows the rule of its object: the `photo` of a private point never leaves the device, and neither may its file.

Not defined in version 1: in which folder the files are kept, and how a file reaches another device.

## Private and shared

| Visibility | Meaning |
| --- | --- |
| `private` | The object never leaves the device: no event about it is sent or exported, whatever the channel (F-17). The default (D-06). |
| `shared` | Every event about the object may be sent to the members of the session and written in an export. |

How the rule is applied (`Session.shareableEvents()`, which `SessionFile.export` and every transport go through):

- The visibility looked at is the **current** one of the object, not the one it had when each event was written.
- If it is `shared`, every event of the object is sendable, from its creation on.
- If it is `private`, none is.
- Events that concern no object (the session's name, events of a module without an object) are always sendable.
- A full backup (`SessionFile.backup`) holds everything, private objects included. It is for oneself only.

What has been sent cannot be taken back: the other devices keep it.

### What each transition sends

"Sendable" is what `shareableEvents()` contains about the object right after the transition. One test per row, in `SharingTransitionsTest`.

| # | Transition | Sendable events of the object afterwards | What the other side ends up with |
| --- | --- | --- | --- |
| 1 | Created private | None | Nothing. |
| 2 | Created shared | Its creation | The object. |
| 3 | Private → shared | The whole history: creation, every edit made while private, the change of visibility | The object as it is now, and all it has been. What was written while private leaves too. |
| 4 | Shared → private | None, not even the change of visibility | It keeps the object as it last received it, still marked shared, and is not told. |
| 5 | Edit while private | None | Nothing. |
| 6 | Edit while shared | The whole history, the edit included | The edit. |
| 7 | Delete while shared | The whole history and the deletion | The object is removed there too. |
| 8 | Delete while private (never shared) | None | Nothing. It never had the object. |
| 9 | Delete after shared → private | None | It keeps the object for ever. See open question 1. |
| 10 | Shared → private, then another device writes `visibility: shared` later | The whole history, edits made while private included | Everything. See open question 2. |

### Open questions

These rows are tested as they behave today. They are written here because the behaviour may not be the one wanted; nothing has been decided.

1. **A deletion after shared → private is never sent (rows 4 and 9).** Once an object is private again, nothing about it leaves, so the others neither learn that it was withdrawn nor that it was deleted: their copy stays, marked shared, and they go on relaying it.
2. **Anyone can make a shared object shared again (row 10).** Visibility is merged like any field: the most recent value wins, whoever wrote it. A device that still holds the object as shared and writes its visibility again, after the owner made it private, turns it back to shared on the owner's device, and what the owner wrote in between becomes sendable.

## Changes

- **Version 1:** first version of this page. Kinds `line` and `area`, fields `colour` and `photo` added; the rest was described in `session-file.md` until then.
