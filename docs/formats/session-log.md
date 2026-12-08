# Session log, version 1

A readable, timestamped record of what happened in a session on one device (F-22): the edits made to its objects, written as before → after, and the packets sent and received. It is made for debriefing: open it in any text editor, search it with `grep`.

The log is **not** the session. The session is its event journal ([session file](session-file.md)); the log is only a text written while reading that journal. Clearing or rolling the log never touches the journal, the points or the notes, and a lost log loses no data.

**Private objects are logged too**, with their names, notes and positions. The log stays on the device and nothing sends it: it leaves only when the user exports it. **An exported log contains private data**: whoever receives the file reads everything the session held, shared or not. The app says so before exporting.

Code: `core/src/commonMain/kotlin/ostie/core/log/`.

## File

UTF-8 text, lines ended by a line feed (`\n`), the last one included. The first line is the header; every other line is one entry.

```
# ostie-session-log 1
```

The header is `# `, the format name `ostie-session-log`, a space, the version number.

## Entry line

```
<time> <class> <details>
```

Fields are separated by one space. A line never holds a line feed and is never longer than 600 characters (UTF-16 units): a longer one is cut and ends with `…`.

- `<time>`: when **this device wrote the line**, UTC, ISO 8601 with milliseconds, always 24 characters: `2026-12-08T10:01:00.000Z`.
- `<class>`: `EDIT`, `SENT`, `RECEIVED` or `LOG`.
- `<details>`: depends on the class, below.

Identifiers (author, object, channel, message type, field name) are written as one word: any space or control character in them is replaced by `_`, and an empty one is written `-`.

Lines are in the order the device wrote them, so times grow down the file. The one exception is the `LOG rolled` line (below), always second in the file.

### `EDIT`: a change of the journal

One line per event of the journal, written when the device first sees the event.

```
<time> EDIT <author> [stamped <time>] created <kind> <name> [<object id>]: <field>: <value>, …
<time> EDIT <author> [stamped <time>] changed <kind> <name> [<object id>] [(deleted)]: <change>, …
<time> EDIT <author> [stamped <time>] deleted <kind> <name> [<object id>] [(deleted)]
<time> EDIT <author> [stamped <time>] changed session: <change>, …
<time> EDIT <author> [stamped <time>] event <type> [[<object id>]]: <field>: <value>, …
```

- `<author>`: the identifier of who made the edit.
- `stamped <time>`: the time carried by the event's own stamp, shown only when it is one second or more away from the time of the line. That is the case of an event that arrives late (made by another member earlier, received now) or of a journal read from a file. The log tells what this device saw, in the order it saw it: a late event is logged when it arrives, not moved back to its place.
- `<kind>`: the object's kind (`poi`, `note`, `track`…), or `object` when the device does not know it yet.
- `<name>`: the object's name as a value (see below) after the edit, or `(unnamed)`. For a deletion, the name it had.
- `<object id>`: between square brackets, so that one object can be followed through its renamings: `grep '\[<id>\]'`.
- `(deleted)` after the brackets: the object had already been deleted when this event was seen. The event is in the journal but shows nothing on the map, since a deletion is final.
- `created`: every field of the new object but its kind, as `<field>: <value>`.
- `changed`: one `<change>` per field of the event, in the order of the field names:

| Change | Meaning |
| --- | --- |
| `name: "Camp" → "Base camp"` | The field went from the first value to the second. |
| `note: (none) → "Water"` | The field was empty and now has a value. |
| `note: "Water" → (none)` | The field was cleared. |
| `lat: "49.65" (unchanged)` | The event set the value the field already had. |
| `name: "Bivouac" not applied, newer "Base camp" kept` | A late event: the field already holds a value with a newer stamp, which stays (each field keeps its most recent value, D-05). |

- `changed session`: the session's own fields (its name).
- `event <type>`: an event of a type the core does not interpret (a module's own). Its fields are listed as they are, without before → after.

"Before" is what this device knew just before it saw the event.

**Values** are written between double quotes, with `\\` for a backslash, `\"` for a double quote, `\n`, `\r`, `\t` for line feed, carriage return and tab, and `\u` followed by four hexadecimal digits for any other control character. A value longer than 60 characters is summarised, not dumped: its first 40 characters, `…`, then its full length, as in `"49.61160,6.13190 49.61161,6.13191 49.611…" (679 chars)`. This is what keeps the `path.<n>` chunks of a track short. `(none)` without quotes is an empty or absent field.

### `SENT` and `RECEIVED`: a packet

```
<time> SENT <channel> <type> <size> B by <author>
<time> RECEIVED <channel> <type> <size> B by <author>
```

- `<channel>`: the identifier of the channel the packet went through, as the transport names it.
- `<type>`: the message type, as the protocol names it.
- `<size>`: the size on the channel, in bytes.
- `<author>`: who wrote the content (not the device that relayed it), or `unknown`.

### `LOG`: the log itself

These lines tell the reader that lines are missing.

```
<time> LOG rolled: <n> oldest lines dropped since <time>
<time> LOG fresh start: <n> earlier lines handed over to be saved
<time> LOG cleared: <n> lines removed
```

- `rolled`: the user chose to keep rolling and the oldest lines were dropped to stay within the cap. There is one such line at most, always the second of the file, rewritten at each drop: `<n>` is the total dropped, the time of the line is the latest drop, `since` is the first one.
- `fresh start`: the user chose to save the log and start again; the `<n>` earlier lines were handed over as text for saving. First entry of the new log.
- `cleared`: the user emptied the log. First entry of the new log.

`<n>` counts every line but the header.

## Size cap

The log has a cap in bytes (UTF-8 size of the whole text, header included). Default: 5 000 000 bytes. F-22 allows 5 MB for a full day; a simulated full day (24 h, one edit a minute, one position every ten seconds from each of four members: 36 001 lines) measures 3.6 MB, 100 bytes per line on average, so the default holds a day with room to spare.

The log never drops a line on its own:

1. **Warning.** When the size reaches 90 % of the cap, a warning is raised, once. It offers two choices.
2. **While no choice is made**, the warning stays up and every new line is kept: the log goes past its cap rather than lose a line. It grows until the user answers (at the rate above, about 0.15 MB an hour).
3. **Keep rolling.** From then on, when a new line does not fit, the oldest lines are dropped until it does, and the `LOG rolled` line counts them. The choice is remembered, with no further warning, until the log is cleared or started fresh.
4. **Save and start fresh.** The whole text is handed over to be saved to a file, then the log restarts with a `LOG fresh start` line. The warning will come again when the new log fills up.

Clearing the log (a `LOG cleared` line) also forgets the choice.

## Example

```
# ostie-session-log 1
2026-12-08T10:00:00.000Z EDIT hugo changed session: name: (none) → "Grünewald"
2026-12-08T10:00:01.500Z EDIT hugo created poi "Camp" [camp]: lat: "49.65", lon: "6.17", name: "Camp", visibility: "private"
2026-12-08T10:01:00.000Z EDIT hugo changed poi "Base \"camp\"" [camp]: name: "Camp" → "Base \"camp\"", note: (none) → "Water\nnearby"
2026-12-08T10:01:01.250Z SENT wifi position 86 B by hugo
2026-12-08T10:01:02.000Z RECEIVED lora_2 position 41 B by unknown
2026-12-08T10:02:00.000Z EDIT hugo created track (unnamed) [trail]: path.0: "49.61160,6.13190 49.61161,6.13191 49.611…" (679 chars), visibility: "shared"
2026-12-08T10:03:00.000Z EDIT margaux stamped 2026-12-08T10:00:30.000Z changed poi "Base \"camp\"" [camp]: name: "Bivouac" not applied, newer "Base \"camp\"" kept, symbol: (none) → "tent"
2026-12-08T10:04:00.000Z EDIT hugo changed poi "Base \"camp\"" [camp]: lat: "49.65" (unchanged), note: "Water\nnearby" → (none)
2026-12-08T10:05:00.000Z EDIT hugo event chat.message: text: "On our way"
2026-12-08T10:06:00.000Z EDIT hugo deleted poi "Base \"camp\"" [camp]
2026-12-08T10:07:00.000Z EDIT margaux changed poi "Base \"camp\"" [camp] (deleted): note: (none) → "Too late"
```

Real identifiers are longer (`hugo` and `camp` stand for 36-character ones). This example is the expected text of the test `SessionLogFormatTest`.

## Rules

- Readers skip lines whose class they do not know; new classes and new wordings of `<details>` may be added within version 1. A change of the header, of the time or of the order of the first two fields makes a new version number.
- The log is written in English, like the field names it shows; it is a record, not a screen of the app.
