# OSTIE protocol, version 1

**Status:** written 08/12/2026 for phase 1 (plan, stream e). A specification and its test vectors: no transport code exists yet and nothing is sent anywhere. An independent review is required before the first group release (D-20).

This page says, byte by byte, what an OSTIE device sends to its group and how the bytes are protected. Any implementation that follows it and passes the test vectors interoperates with OSTIE (D-17). It fills in the details of two accepted decisions: the crypto envelope (D-32 as amended by D-39, [ADR 0003](../adr/0003-crypto-envelope.md)) and the message encoding (D-33, [ADR 0004](../adr/0004-message-encoding.md)).

Files beside this page:

| File | What it is |
| --- | --- |
| [`ostie.proto`](ostie.proto) | The messages, as a Protocol Buffers schema. It is the reference for their fields. |
| `ostie.desc` | The same schema compiled (a descriptor set), so tests can decode messages without generated code. |
| [`vectors.json`](vectors.json) | Test vectors: fixed keys and nonces, and the exact bytes expected. |
| [`../../tools/protocol/make_vectors.py`](../../tools/protocol/make_vectors.py) | The script that makes `vectors.json` and `ostie.desc`. |

Notation: `‖` joins bytes end to end. Bytes are written in hexadecimal. Sizes are in bytes.

## 1. In short

```
envelope = header (2) ‖ nonce (12) ‖ ciphertext ‖ tag (16)
header   = version (1) ‖ class (1)
body     = author key id (8) ‖ message ‖ signature (64)        the body is what is encrypted
signed   = header ‖ group tag (16) ‖ author key id ‖ message   what the signature covers; the tag is not sent
```

- The message is a Protocol Buffers `Message` (section 6).
- The author's device signs with Ed25519; then the whole body is sealed with AES-256-GCM under the group's message key, with the header as associated data. Sign, then seal: the signature and the author are inside the encrypted part.
- Fixed cost: **102 bytes** around every message (2 + 12 + 8 + 64 + 16).
- Every key of a group comes from one 32-byte secret carried by the invitation.

## 2. What is protected, and what is not

### 2.1 What a listener learns

Someone who receives the radio or network traffic and does not hold the group secret learns:

- that data passes, when, how often and how many bytes each time;
- the two header bytes: this is OSTIE, version 1, sealed;
- the public group tag, on the channels that use it (section 3.3): the same tag on two packets means the same group, without saying which people;
- whatever the channel itself reveals (a radio's node id, an IP address). That is outside this protocol.

A listener does **not** learn the content of a message, its type, or who wrote it: the author's key id and signature are encrypted. A listener cannot change a message, or make one, without being detected.

Messages are not padded, because the radio budget is too small for it. Their length therefore hints at their type: a position is 119 to 128 bytes, an SOS 139. A listener who knows this page can guess "a position every ten seconds, then something else". This is part of "size and timing", which D-20 accepts.

### 2.2 What a member, and a removed member, can do

Everyone who holds the group secret can read everything sealed with it and can seal new messages. A member cannot write in another member's name: each message is signed by its author's device key, and that private key never leaves the device.

A member who was removed keeps the secret they had. They can still read:

- everything sealed with that secret that they recorded or record later, including traffic from members who have not yet switched to the new secret;
- any export file sealed with that secret's export key.

They cannot read anything sealed with the new secret (section 9).

### 2.3 What is not protected

- **Traffic analysis.** Who transmits, when, from where (a radio can be located) and how much. A switch that stops every transmission is a separate requirement (F-13).
- **A compromised phone.** Whoever controls an unlocked phone, or malware on it, has the group secret and the device's signing key. They read everything and write as that member, until the group changes its secret and drops that device key.
- **The invitation.** Whoever photographs the QR code or gets the link is a member in every respect.
- **The past.** There is no forward secrecy: someone who recorded the traffic and gets the secret later reads everything sealed with it. Only a new secret limits this (section 9).
- **Honest members' mistakes and dishonest members.** A member can lie about its position or its clock. The protocol only guarantees who wrote a message and that it was not changed.
- **Availability.** Jamming, or flooding a channel with garbage, is not prevented. Garbage is rejected cheaply (section 4.5).

## 3. Keys

Only standard primitives are used, each through a maintained library (D-20): AES-256-GCM, Ed25519 (RFC 8032), HKDF-SHA256 (RFC 5869), PBKDF2-HMAC-SHA256 (RFC 8018), SHA-256. Google Tink on Android and CryptoKit on iOS, through their raw primitives, not Tink's key-set format (ADR 0003).

### 3.1 The invitation

An invitation is the Protocol Buffers message `Invitation` of `ostie.proto`:

| Field | Content |
| --- | --- |
| `version` (1) | The protocol version the keys are derived for: `1`. A device that does not know the version refuses the invitation and says the app must be updated. |
| `secret` (2) | The invitation secret: exactly 32 bytes from the system's secure random generator. |
| `name` (3) | The group's name, to show before joining. Optional. |
| 4 to 15 | Reserved for group settings carried in the invitation (channels, grid layer). Nothing is defined yet. |

How these bytes become a QR code or a link is not part of this page. The secret travels only this way (D-20): it is never sent in a message.

### 3.2 Keys derived from the secret

Three values are derived with HKDF-SHA256. Input key material: the 32-byte secret. Salt: none (empty). Info: the label, in ASCII, without a final zero.

| Value | Label (`info`) | Size | Used for |
| --- | --- | --- | --- |
| Message key | `OSTIE v1 message key` | 32 | AES-256-GCM key of every sealed message (section 4) |
| Export key | `OSTIE v1 export key` | 32 | AES-256-GCM key of a group's exported session file (section 10) |
| Group tag | `OSTIE v1 group tag` | 16 | Public label of the group (section 3.3) |

*Why no salt:* RFC 5869 (section 3.1) needs a salt to make up for input that is not uniformly random; the secret already is 32 uniformly random bytes, and a salt would be one more thing to carry in the QR code. *Why these labels:* distinct labels give independent keys, so no key serves two purposes; the version in the label means a later version derives other keys from the same secret.

### 3.3 The public group tag

The group tag is not a key and is not secret. It is never inside the envelope; it is part of what every message's signature covers (section 4.3), so both sides must derive it. A channel that must sort traffic by group without being able to read it (a relay server) carries the tag beside the envelope; the LoRa channels do not carry it, to save 16 bytes. Knowing the tag gives nothing about the secret or the other keys.

A device in several groups finds the right key by the tag when the channel gives one, and otherwise by trying each of its message keys: a wrong key fails at once on the tag check of AES-GCM.

### 3.4 Device keys and key ids

Each device makes one Ed25519 key pair and keeps the private key (D-04). Its **key id** is the first 8 bytes of the SHA-256 of its 32-byte public key. In the journal, the author id of a device is its key id in 16 lowercase hexadecimal digits.

Each device holds the **roster** of its group: the public keys of the member devices, found by key id.

*Why a key id and not the full key in every message:* 24 bytes saved in each packet, out of 172. A receiver needs the roster in any case, to know whether a key belongs to the group. The key id is only a way to find the key: security rests on the signature check against the full key of the roster, so a collision between key ids gains nothing. If two roster keys ever share an id, a receiver tries both.

How public keys reach the roster (a member's first announcement) belongs to the group feature and is not defined in version 1 (section 15).

## 4. The envelope

The envelope is the same on every channel; a transport only wraps it (D-28). It is applied on top of whatever the channel does itself (D-20).

### 4.1 Header

| Offset | Size | Field | Values |
| --- | --- | --- | --- |
| 0 | 1 | Version | `01` |
| 1 | 1 | Class | `01` sealed message · `02` clear signed message (section 5) |

The classes `03` and `04` exist only in export files (section 10) and never start an envelope.

*Why two plain bytes:* a receiver must know the version before it can open anything, and the class says how to read the rest. The header says nothing about the content: the type of the message is inside the encrypted part.

### 4.2 Sealed message (class `01`)

| Offset | Size | Field |
| --- | --- | --- |
| 0 | 2 | Header `01 01` |
| 2 | 12 | Nonce: 12 random bytes, new for every message |
| 14 | n + 72 | Ciphertext of the body (same length as the body) |
| n + 86 | 16 | AES-GCM tag |

- Key: the message key. Associated data (AAD): the two header bytes, exactly as sent.
- `nonce ‖ ciphertext ‖ tag` is what Tink's raw AES-GCM and CryptoKit's `SealedBox.combined` produce and accept as one block. In the core it is `Sealer.seal(body, header)` (`core/crypto/Crypto.kt`).
- The nonce comes from the system's secure random generator. A sender never chooses it otherwise and never reuses one. A group changes its secret before 2³² messages have been sealed with one key (NIST SP 800-38D, section 8.3); at OSTIE's rate that is centuries.

*Why the header is the AAD:* the header is not encrypted, so it must at least be authenticated: changing a header byte makes the message fail to open. Data sealed for one class cannot be passed off as another.

### 4.3 Body and signature

| Offset in body | Size | Field |
| --- | --- | --- |
| 0 | 8 | Author: key id of the device that signs |
| 8 | n | Message: the encoded `Message` (section 6) |
| 8 + n | 64 | Ed25519 signature |

The signature is made with the author's private key over `header ‖ group tag ‖ author ‖ message`: the 2 header bytes, the 16 bytes of the group tag (section 3.3), the 8 bytes of the key id, then the n bytes of the message. The header, the author and the message are exactly the bytes that are sent; the group tag is not sent, each side takes its own. The first three parts have a fixed size, so the four cannot be confused.

*Why the group tag is signed (D-39):* without it, the signature would say "this device wrote this message" but not "for this group". Someone who is in two groups with the same person could open that person's message in one group and seal it again, signature untouched, with the key of the other; a clear message could simply be copied. This is the known weakness of plain sign-then-encrypt (D. Davis, "Defective Sign & Encrypt in S/MIME, PKCS#7, MOSS, PEM, PGP, and XML", USENIX 2001; An, Dodis, Rabin, "On the Security of Joint Signature and Encryption", Eurocrypt 2002). With the tag signed, such a message fails the signature check in any other group (vectors `resealed_from_other_group`, `clear_copied_from_other_group`), and it costs no byte on the air. The tag changes with the secret, so a signature is also tied to the secret it was made under (section 9).

A receiver checks the signature over the bytes it received. It never decodes a message and encodes it again before checking: two encoders may write the same message differently.

### 4.4 Sending

1. Encode the `Message`.
2. `signed = header ‖ group tag ‖ author ‖ message`; `signature = Ed25519-sign(device private key, signed)`.
3. `body = author ‖ message ‖ signature`.
4. Draw a 12-byte random nonce; `envelope = header ‖ nonce ‖ AES-256-GCM(message key, nonce, body, aad = header)`.

### 4.5 Receiving

In this order. Each failure drops the bytes silently; the name in brackets is the one used in the test vectors.

1. Fewer than 2 bytes: drop [`length`].
2. Version byte not `01`: ignore [`version`] (section 11).
3. Class `01`: fewer than 102 bytes, drop [`length`]. Open with the message key and the header as AAD; if it does not open, drop [`aead`].
   Class `02`: section 5. Any other class: ignore [`class`].
4. Split the body: first 8 bytes the author, last 64 the signature, the rest the message.
5. Find the author's public key in the roster. Not there: drop [`unknown_author`].
6. Check the signature over `header ‖ group tag ‖ author ‖ message`, with the tag of the group whose key opened the envelope (in clear mode: the group of the channel). Wrong: drop [`signature`].
7. Decode the message and apply it (sections 6 and 8).

Steps 3 and 6 are both needed. The seal proves the sender holds the group secret; the signature proves which member wrote the message, and that it was written for this group.

### 4.6 Worked example

Vector `position` of `vectors.json`: Alice (key id `24f6ed6acbfe1009`) reports 49.6116° N, 6.1319° E at 10:00:00 UTC on 08/12/2026, altitude 2500 m, heading 359°, accuracy 12 m.

```
message   0a170d2021921d1558a7a7031d20d5176b20882728e702300c                  25 bytes
header    0101
group tag 931dc0193d0dbe402977b4fd1fb01882                                    signed, not sent
signed    0101 931dc0193d0dbe402977b4fd1fb01882 24f6ed6acbfe1009 0a17...300c  51 bytes
signature 38f483251d22b451c8863cd89171089dca77c580cb4609f8e66ff3501eac4a8c
          18bd3b9bc800ff3e82cbf303be9235707897c4845b2db4326619ddc134be380b    64 bytes
nonce     ce416c4ca86cb9ef0042f192
envelope  0101 ce416c4ca86cb9ef0042f192 aa044ebc...(97 bytes)... d5ecfe9d202b091baea6c46e1f3a2a
          = 2 + 12 + 97 + 16 = 127 bytes
```

## 5. Clear mode for amateur radio bands (class `02`)

Encryption is not allowed on amateur radio bands (D-20). When the user puts a channel on such a frequency, messages on that channel are sent signed but not encrypted:

```
envelope = header (01 02) ‖ author key id (8) ‖ message ‖ signature (64)
signed   = header ‖ group tag ‖ author key id ‖ message      (the same rule as section 4.3, with the header 01 02)
```

That is the body of section 4.3 with the header in front and no AES-GCM layer: 74 bytes around the message.

Rules:

- Clear mode is never automatic. It is a setting of one channel, chosen by the user, and the app shows a visible warning as long as it is on (D-20).
- A receiver accepts class `02` only on a channel that the user has put in clear mode. Anywhere else it is dropped: a clear message must not be able to slip in through an encrypted channel.
- A receiver drops an envelope shorter than 74 bytes [`length`], then applies steps 4 to 7 of section 4.5. The signature is kept: a clear message still cannot be forged or changed.
- Everyone who listens reads the content and the author's key id. The app shows received clear messages as such.
- Because the signature covers the header, the body of a sealed message cannot be sent again in clear by someone else, and the reverse: the check fails (vector `sealed_body_sent_in_clear`).
- Because the signature covers the group tag, a clear message heard on the air and sent again to another group fails there (vector `clear_copied_from_other_group`). The tag itself is still not sent: a clear channel belongs to one group, and its devices know their tag.

Identifying the station (call sign) as radio rules require is the operator's and the transport's matter, outside this page.

## 6. Messages

The message inside an envelope is always one `Message` of [`ostie.proto`](ostie.proto) (proto3), holding exactly one body:

| Body | Field | Use | Journal equivalent |
| --- | --- | --- | --- |
| `Position` | 1 | Where the author is: coordinates, time, and optionally altitude, heading, accuracy | `position.report` |
| `Point` | 2 | A shared point of interest, created or updated: coordinates, symbol, name, note | `object.create` / `object.update`, `kind` = `poi` |
| `Text` | 3 | A text message to the group | a module's type, named with the chat feature (F-08) |
| `Alert` | 4 | SOS, or its cancellation, with the position | `sos.alert` / `sos.cancel` |
| `Event` | 5 | Any journal event, as in [the session file](../formats/session-file.md) | itself |

The schema file is the reference for the fields; these rules apply to all of them:

- **Coordinates** are WGS84, as signed integers in units of 10⁻⁷ degree (about 1 cm), 4 bytes each. Converting to the journal's text: the decimal number, without trailing zeros. A typed message therefore keeps 7 decimals; a point written with more in its author's journal differs from the copy of the others by less than a centimetre.
- **Ids** are the 16 bytes of the UUID, in the order of its text form. The text form in the journal is the lowercase one with dashes.
- **Stamps** are the hybrid logical clock of the journal: `stamp_ms` (milliseconds since 1970) and `stamp_counter`. The third part of a journal stamp, the author, is the key id of the device that signed the envelope; only the generic `Event` can name another author, when a member passes on an event written by someone else.
- **Time of a position** is in whole seconds (`time_s`), which is enough and saves two bytes.
- **The session id is not sent**: the key that opens the envelope identifies the group (ADR 0004). A receiver files what it receives in the session of that group.
- **Nothing private is ever put in a message** (D-06, F-17): a `Point` is by definition shared, and an `Event` of a private object is never encoded.
- **What is not understood is kept**: a body or a field this version does not know is kept as bytes and passed on unchanged (D-07). Proto3 does this by design.
- **Map order**: the entries of `Event.fields` may be written in any order. Vectors write them sorted by key.

## 7. Sizes

The smallest packet OSTIE may get is 172 bytes (MeshCore, D-28, to be confirmed on real hardware); the budget of `CONTRIBUTING.md` for a position is 200 bytes. The envelope takes 102 bytes, which leaves 70 for the encoded message on the smallest packet.

Measured on the test vectors (`envelope_size` in `vectors.json`; the Tink test fails if a live message goes over 172):

| Vector | What | Message | Sealed | Left of 172 | Left of 200 |
| --- | --- | ---: | ---: | ---: | ---: |
| `position` | Position with altitude, heading, accuracy | 25 | **127** | 45 | 73 |
| `position_minimal` | Position, coordinates and time only | 17 | 119 | 53 | 81 |
| `point_create` | New point: ids, coordinates, symbol, name "Spring" | 65 | **167** | 5 | 33 |
| `point_update` | Point renamed "Aid post", new symbol | 61 | 163 | 9 | 37 |
| `text` | Text of 23 characters | 52 | **154** | 18 | 46 |
| `alert_sos` | SOS with position | 37 | **139** | 33 | 61 |
| `alert_cancel` | SOS cancelled | 29 | 131 | 41 | 69 |
| `event_delete` | Generic event: an object deleted | 60 | 162 | 10 | 38 |
| `event_note` | Generic event: a note with 60 characters of text | 210 | 312 | over | over |

What this means:

- **Position**: at most 128 bytes sealed, whatever the place (the altitude takes one more byte above 8191 m). It fits both limits with room to spare.
- **SOS**: 139 bytes, or 141 when the clock counter is not zero. It fits.
- **Text**: the envelope and the event id leave **41 bytes of text** on a 172-byte packet and 69 on a 200-byte one (UTF-8 bytes: an accented letter takes 2, most emoji 4).
- **New point**: the two ids take 36 bytes, so a point with coordinates and a symbol leaves **11 bytes for its name** on a 172-byte packet and 39 on a 200-byte one. It fits, but only just.
- **Longer text, notes, tracks, generic events with fields** do not fit a LoRa packet. They travel on the wider channels (local Wi-Fi or mesh, mobile network) and by file. Splitting a message over several radio packets is not part of version 1.
- In **clear mode** every size above is 28 bytes smaller.

The transport's own wrapping (Meshtastic or MeshCore headers) is not counted here: 172 is what is left for OSTIE.

## 8. Replay and duplicates

There are no sequence numbers (ADR 0003). An envelope received twice, or sent again later by a listener, must change nothing:

- **Events** (`Point`, `Text`, `Alert`, `Event`) carry the id of their journal event. An id already in the journal has no effect (D-05). Merging by stamp makes the order of arrival irrelevant.
- **Positions** carry no id. For each author a receiver keeps the highest `time_s` it has accepted and drops any position whose `time_s` is not strictly higher.
- An **SOS cancel** ends the SOS of the same author that has a lower stamp. Replaying an old SOS after its cancel changes nothing: its id is known.

A listener can delay a message, but cannot change its stamp: an old position shows as old.

## 9. A member leaves: new secret

**Rule:** when a member is removed, leaves, or a phone is lost, the group gets a new invitation secret (D-20). All keys and the group tag change with it (section 3.2).

- The new secret reaches the remaining members only as a new invitation (section 3.1). It is never sent in a message sealed with the old key: the removed member could read it.
- A device that has the new secret seals only with the new message key, removes the departed device's public key from its roster, and ignores what still arrives sealed with the old key.
- A device that has not yet received the new invitation is cut off from those who have, until it gets it.
- What was sealed with the old secret stays readable by whoever held it (section 2.2).
- The group tag changes too, so a message signed under the old secret does not pass the signature check under the new one, even sealed again by a member who holds both.

There is no other mechanism in version 1: no automatic re-keying, no key agreement.

## 10. Encrypted export of a session file

A session file ([`formats/session-file.md`](../formats/session-file.md)) leaves the app encrypted (D-20): with the group's export key, or with a passphrase when there is no group (solo mode). The encrypted file keeps the `.ostie` extension. A plain version-1 file starts with `{`; an encrypted one starts with `OSTIE`.

| Offset | Size | Field |
| --- | --- | --- |
| 0 | 5 | Magic: `4f 53 54 49 45` ("OSTIE") |
| 5 | 1 | Version: `01` |
| 6 | 1 | Class: `03` sealed with a group's export key · `04` sealed with a passphrase |
| 7 | 16 | *Class `04` only.* Salt: 16 random bytes, new for every file |
| 23 | 4 | *Class `04` only.* PBKDF2 rounds, unsigned, big-endian |
| 7 or 27 | 12 | Nonce: 12 random bytes |
| … | n | Ciphertext of the whole plain session file |
| … | 16 | AES-GCM tag |

- Cipher: AES-256-GCM. AAD: every byte before the nonce (7 bytes for class `03`, 27 for class `04`).
- Class `03` key: the export key of section 3.2.
- Class `04` key: PBKDF2-HMAC-SHA256(passphrase, salt, rounds), 32 bytes. The passphrase is taken as the UTF-8 bytes of its NFC-normalised text. Writers use **600,000 rounds** (ADR 0003; the number is to be timed on the floor device before it is frozen). Readers use the number written in the file.
- The file is sealed in one piece. A missing or changed byte anywhere makes it fail to open; a reader then shows nothing of it.
- The plain text inside is a session file as already specified, with its own version line. The export rules of that format still apply: nothing private is in a file meant for others.
- The file is not signed: opening it proves it was made by someone who holds the key or the passphrase, not which member.

*Why 16 bytes of salt:* the size recommended by NIST SP 800-132 (at least 128 bits), enough for the salt never to repeat. *Why the rounds are in the file:* the number can be raised later without a new format version, and old files stay readable. *Why one piece:* a day of a group is a few megabytes; cutting the file in sealed chunks would add rules (order, truncation) for no need.

A passphrase file can be attacked by guessing passphrases on a computer, at the cost of 600,000 hash rounds per guess. Its real protection is the strength of the passphrase; the app should say so when it asks for one.

## 11. Versions

- The first byte of every envelope and the sixth byte of every encrypted file is the protocol version. This page is version `01`.
- **A device ignores an envelope whose version it does not know**: no error, no reply, no attempt to open. It cannot verify such bytes, so it does not keep them or pass them on as OSTIE data; a channel that relays packets without reading them (a LoRa mesh) still carries them. An encrypted file of an unknown version is refused with a message saying the app must be updated.
- An unknown class is ignored in the same way.
- **Version 1 changes without a new number** only by adding to `ostie.proto`: new fields, new bodies, new enum values. Older devices keep and relay what they do not know (section 6).
- **A new version number** is needed for any change to the envelope layout, the signed bytes, the AAD, the key derivation, or the meaning or type of an existing field. A new version must keep reading version 1 (CONTRIBUTING, section 6).
- The labels of section 3.2 contain the version: a version 2 derives different keys from the same secret, so data of one version can never be opened as the other.

## 12. Test vectors

`vectors.json` is made by `tools/protocol/make_vectors.py` with the Python `cryptography` and `protobuf` packages, versions pinned in `tools/protocol/requirements.txt`. `ostie.proto` is compiled by the `protoc` that comes inside the `grpcio-tools` package.

```
python3 -m venv /tmp/vectors && /tmp/vectors/bin/pip install -r tools/protocol/requirements.txt
/tmp/vectors/bin/python tools/protocol/make_vectors.py            # writes vectors.json and ostie.desc
/tmp/vectors/bin/python tools/protocol/make_vectors.py --check    # writes nothing; fails if they would change
```

Every input is fixed, so the script always writes the same bytes; CI runs `--check`. Before anything else the script checks each primitive against a published vector, so that a wrong library call cannot produce plausible OSTIE vectors: RFC 8032 section 7.1 test 1 (Ed25519), RFC 5869 appendix A.1 (HKDF-SHA256), test case 16 of McGrew and Viega's GCM specification (AES-256-GCM with associated data), RFC 7914 section 11 (PBKDF2-HMAC-SHA256).

What the file holds:

| Key | Content |
| --- | --- |
| `invitation` | The fields and the encoded bytes of an invitation |
| `keys` | The secret, and the three derived values with their labels |
| `devices` | Three device keys (seed, public key, key id). Alice and Bob are on the roster; Mallory is not |
| `messages` | For each message: fields, encoded bytes, header, nonce, signed bytes, signature, body, envelope. `lora` says whether it must fit 172 bytes |
| `clear` | Two messages in clear mode |
| `negative` | Envelopes that must fail, each with the failure expected (`expect`, the names of section 4.5) |
| `exports`, `export_negative` | Encrypted session files, by group key and by passphrase, and files that must fail to open |
| `sizes` | The limits, the fixed costs and the room left for text |

The negative vectors: one bit changed in the nonce, in the ciphertext, in the tag; another group's key; another AAD; a truncated envelope; one too short; an unknown version and class; a valid envelope whose inner signature is wrong; a message changed by a member and sealed again; a correct signature by a key that is not on the roster; one device's signature under another's key id; a message validly signed for another group and sealed again with this group's key; and the same kinds in clear mode. `other_group` holds that second group and the two envelopes as they are valid there.

The vectors are checked by a second, unrelated implementation: `core/src/jvmTest/.../ProtocolVectorsTest.kt` opens every vector with Google Tink (`AesGcmJce`, `Ed25519Sign`, `Ed25519Verify`, `Hkdf`), PBKDF2 from the JDK, and decodes the messages with `protobuf-java` from `ostie.desc`. Both libraries are test-only dependencies. A real sender uses random nonces; the fixed nonces exist only in the vectors.

## 13. Choices made on this page

Where the two ADRs left a detail open, the simplest sound option was taken. The reason is given in the section named.

| Detail | Choice | Section |
| --- | --- | --- |
| Header | 2 plain bytes: version, class | 4.1 |
| "Message class" of the ADR | The class of envelope (sealed, clear, export), not the type of message, which stays encrypted | 4.1 |
| AAD | The header bytes as sent; for a file, every byte before the nonce | 4.2, 10 |
| Author inside the body | An 8-byte key id (start of the SHA-256 of the public key), not the 32-byte key | 3.4 |
| HKDF | No salt; labels `OSTIE v1 message key`, `OSTIE v1 export key`, `OSTIE v1 group tag`; sizes 32, 32, 16 | 3.2 |
| Group tag | 16 bytes, carried beside the envelope by the channels that need it, never inside | 3.3 |
| Signed bytes | `header ‖ group tag ‖ author ‖ message`: the signature names the group (D-39, amending ADR 0003) | 4.3 |
| Clear mode | Defined, not just reserved: the same body, signed, without the AES-GCM layer | 5 |
| Coordinates and time | Fixed 4-byte integers at 10⁻⁷ degree; position time in seconds | 6 |
| Point symbol | A number (enum) on the radio, not the journal's text | `ostie.proto` |
| Encrypted file | Magic, version, class, then for a passphrase a 16-byte salt and the rounds; one sealed piece | 10 |

## 14. Open concerns

These are not changed here because the ADRs are accepted. They are for the maintainers and for the independent review. (A first concern, that the signature did not name the group, was accepted and fixed on 08/12/2026 as D-39: see section 4.3.)

1. **PBKDF2 is the weak point of a passphrase export**, as ADR 0003 says itself. 600,000 rounds of HMAC-SHA256 is the current OWASP figure, but the function is not memory-hard: an attacker with graphics cards tests many passphrases per second. The file gives them all they need to try offline. Argon2id (RFC 9106) would be the stronger choice if a maintained implementation on both platforms is ever accepted.
2. **One long-lived secret, shown as a QR code.** No forward secrecy and no protection once the secret leaks (section 2.3). This follows from D-20 (group key in the invitation) and is accepted there; it is listed so the review sees it stated.
3. **A member's clock is trusted.** A member (or a stolen phone) can send a position or an event stamped far in the future; it then hides that author's real positions and wins every merge on the fields it touches. D-20 does not cover dishonest members; a bound on how far ahead a stamp may be would be a journal rule, not an envelope rule.
4. **Ed25519 libraries differ on unusual signatures** (Chalkias, Garillot, Nikolaenko, "Taming the many EdDSAs", 2020): a few malformed signatures are accepted by some libraries and refused by others. Honest signatures are never affected and the roster only holds members' keys, so the risk is two phones disagreeing on a message forged by a member. The vectors do not cover these cases; the review should check Tink and CryptoKit against that paper's vectors.
5. **The 172-byte figure is not confirmed** (D-28). If the real MeshCore payload is smaller, a new point is the first message to stop fitting (167 bytes with a 6-letter name).

## 15. Not defined in version 1

- How a device's public key enters the roster (the first announcement of a member), and who may add one. Until then "on the roster" means "accepted by the group feature of phase 3".
- How the new invitation reaches the remaining members after a removal.
- The QR code or link that carries an invitation, and the group settings in it (fields 4 to 15 are reserved).
- Read receipts for text messages (F-08), splitting a large message over several radio packets, acknowledgements and retries: transport matters (phase 3).
- The walkie-talkie transport itself (F-14); only its clear envelope is defined here.

## 16. Where each decision is fulfilled

### D-20, Privacy and security by design

| Claim of D-20 | Fulfilled in |
| --- | --- |
| Every message is end-to-end encrypted with the group key using AES-256-GCM (encryption plus tamper detection) | 4.2; key in 3.2; vectors `nonce_bit_flipped`, `ciphertext_bit_flipped`, `tag_bit_flipped`, `wrong_key`, `truncated` |
| … and signed by the sender's device key (Ed25519) | 4.3, 3.4; vectors `wrong_signature`, `author_id_forged`, `author_not_in_group`, `resealed_from_other_group` |
| An interceptor sees that data passes, its size and timing, but not its content or author | 2.1; the author and signature are inside the sealed body (4.3); the type is inside too (4.1) |
| Applied on every channel, on top of whatever the channel already does | 4 (one envelope for all transports), 7 (it fits the smallest packet) |
| At rest: sessions in the app's private storage, protected by the phone | Not a protocol matter: nothing on this page writes outside an export |
| Exported `.ostie` files are encrypted (group key, or a passphrase in solo mode) | 10; vectors `exports`, `export_negative` |
| Private by default: private objects never leave the device | 6 ("Nothing private is ever put in a message"); 10 (export rules kept) |
| The group key travels only in the invitation QR code or link | 3.1; 9 (the new secret is never sent in a message) |
| Removing a member rotates the key | 9; what the removed member keeps: 2.2 |
| No custom crypto: standard primitives through maintained libraries (Tink, CryptoKit) | 3 (list of primitives), 4.2 (layout both libraries produce), 12 (checked with Tink) |
| Independent review before the first group release | Status line at the top; 14 lists what to look at first |
| Limit: traffic analysis is not hidden | 2.1, 2.3 |
| Limit: no encryption on amateur radio bands; the talkie transport can send in clear, with a visible warning | 5 |

### D-32, Crypto envelope (ADR 0003), as amended by D-39

| Claim | Fulfilled in |
| --- | --- |
| Ed25519 signature inside AES-256-GCM: sign, then seal | 1, 4.3, 4.4 |
| `nonce (12) ‖ ciphertext ‖ tag (16)`; body = author key id, message, signature; `aad` = version, class | 4.1 to 4.3 |
| D-39: the signature names the group: it covers `aad ‖ group tag ‖ author ‖ message` (ADR 0003 first said `aad ‖ author ‖ message`) | 4.3; vectors `resealed_from_other_group`, `clear_copied_from_other_group`; test `F11_aMessageSignedForAnotherGroupIsRefusedHere` |
| Random 96-bit nonce; 2³² messages per key | 4.2 |
| HKDF-SHA256 sub-keys from the invitation secret, distinct labels: message key, export key, public group tag | 3.2, 3.3 |
| PBKDF2-HMAC-SHA256, 600,000 rounds, random salt, for a solo passphrase | 10 |
| No sequence numbers; events idempotent by id; an older position is dropped | 8 |
| Tink and CryptoKit through their raw primitives | 3, 4.2 |
| Spec with a size table and a vector for the position message | 7, 4.6 |
| Vectors made in Python, checked in CI by Tink: decryption, signature bytes, derived keys | 12; `ProtocolVectorsTest`; the CI step "Protocol test vectors match their script" |
| Negative vectors: flipped bit, wrong key, wrong `aad`, truncated | 12 |
| Tink is a test-only dependency of `core` in phase 1 | 12; `CONTRIBUTING.md`, section 3 |

### D-33, Radio messages are Protocol Buffers (ADR 0004)

| Claim | Fulfilled in |
| --- | --- |
| proto3, one `ostie.proto` under `docs/protocol/`, versioned with the spec | `ostie.proto`; 11 |
| Typed messages for what travels live (position, point, text, alert), coordinates as integers | 6; `ostie.proto` |
| A generic event mirroring the journal's event: ids as 16 raw bytes, fields as a map | 6; `Event` in `ostie.proto`; vectors `event_delete`, `event_note` |
| The session id is not sent | 6 |
| An older app keeps and relays what it does not understand | 6, 11 |
| Vectors include the encoded bytes of each message type, decoded back in the CI test | 12 |
| Size table against 172 and 200 bytes; a message over the limit fails the test | 7; test `F10_everyLiveMessageFitsTheSmallestRadioPacket` |
