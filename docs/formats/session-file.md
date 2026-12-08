# Session file (`.ostie`), version 1

A session file holds the event journal of one session (D-05). It is used to save one's own sessions and to pass a session on without a network (F-18). Any implementation that reads and writes this format interoperates with OSTIE (D-17).

## Layout

UTF-8 text, one JSON object per line ([JSON Lines](https://jsonlines.org/)). Blank lines are ignored.

**Line 1, the header:**

```json
{"format":"ostie-session","version":"1","session":"<session id>"}
```

**Every following line, one event:**

```json
{"id":"<event id>","session":"<session id>","stamp":"<millis>.<counter>.<author>","type":"object.create","object":"<object id>","fields":{"kind":"poi","visibility":"private","name":"Spring"}}
```

| Key | Content |
| --- | --- |
| `id` | Unique event id (a UUID). Receiving the same id twice has no effect. |
| `session` | Id of the session the event belongs to. Events of another session are ignored. |
| `stamp` | Hybrid logical clock: milliseconds since 1970, a counter, and the author's device id, separated by dots. Events are ordered by milliseconds, then counter, then author. The author id never contains a dot. |
| `type` | `object.create`, `object.update`, `object.delete`, `session.meta`, or a type owned by a module (for instance `sos.alert`). Unknown types are kept and relayed. |
| `object` | Id of the object concerned, or `null` for session-level events. |
| `fields` | Text → text map. In an update, an empty value clears the field. |

What goes in `fields` is described in [`objects.md`](objects.md): the kinds of objects (`poi`, `track`, `line`, `area`…), every field name and how its value is written, the symbols and colours, how a track or a line keeps its points in `path.<n>` chunks, and what private and shared mean.

## Rules

- **Merging:** each field keeps the value with the highest stamp; a deletion is final. Two things only the object's creator decides: for `visibility`, only the values the creator wrote count (D-36), and an `object.delete` only counts when the creator wrote it (D-42); see [`objects.md`](objects.md). The order of the lines does not matter.
- **Export:** a file meant for someone else contains only the events of shared objects and session-level events. A private object never appears in it (F-17), with one exception: for an object that was shared and has been taken back, the one event that says so, which holds nothing but `visibility: private` (D-35). What each change of visibility sends is in [`objects.md`](objects.md).
- **Compatibility:** readers ignore keys they do not know, so a newer version can add keys without breaking older ones. Any other change makes a new version number, and older versions must stay readable (CONTRIBUTING, section 6).
- **Encryption:** version 1 is plain text. Encrypted export (D-20) will be a new version.
- **Encrypted export (added 08/12/2026):** the encrypted form is specified in [`docs/protocol/README.md`](../protocol/README.md), section 10. It wraps a plain session file as described on this page, unchanged, and starts with the bytes `OSTIE` instead of `{`. No code writes or reads it yet.
