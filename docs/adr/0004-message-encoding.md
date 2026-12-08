# ADR 0004 — Encoding of radio messages

**Status:** accepted by Hugo · 08/12/2026 · would refine D-15

## Context

D-15 says "a compact binary format for radio messages" without naming one. The protocol spec of phase 1 needs it: the test vectors are bytes, and a position must fit a LoRa packet once the 92 bytes of ADR 0003 are taken. The journal on disk stays JSON lines (`formats/session-file.md`); this is only about what is sealed and sent.

What the encoding must do: stay small; let an older app keep and relay what it does not understand (D-07); be readable by Kotlin common code and by Swift with maintained libraries.

## Options

| | Option | For | Against |
| --- | --- | --- | --- |
| A | **Protocol Buffers (proto3)** | The `.proto` file *is* the format documentation. Unknown fields are kept by design. Maintained everywhere: Wire and kotlinx.serialization for Kotlin Multiplatform, Apple's swift-protobuf, Python for the vectors. Already the language of Meshtastic, a planned dependency. | Needs a schema change for each new typed field (wanted: it forces a format decision). |
| B | CBOR (RFC 8949) | Self-describing, no schema step. | A few bytes larger per field; the multiplatform Kotlin implementation is still marked experimental; no reference Swift library. |
| C | The JSON of the session file, compressed | Nothing new. | Does not fit: an event with three UUIDs is over 200 bytes before encryption. |
| D | Our own byte layout | Smallest. | Home-made format code, against D-12; every change is a compatibility risk. |

## Pick: A

- One `ostie.proto` under `docs/protocol/`, versioned with the spec.
- A few typed messages for what travels live (position, point, text, alert), with coordinates as integers; and a generic event message mirroring the journal's event (ids as 16 raw bytes, fields as a map) so anything else still gets through on a wider channel.
- The session id is not sent: the key identifies the group.
- Which Kotlin library decodes it in the app is chosen with the transports (phase 3); the spec and vectors do not depend on that choice.

## How it is verified

- The vectors of ADR 0003 include the encoded bytes of each message type, produced with the Python `protobuf` package and decoded back in the CI test.
- A size table in the spec: each live message, encoded and sealed, against the 172-byte and 200-byte limits. A message over the limit fails the test.
