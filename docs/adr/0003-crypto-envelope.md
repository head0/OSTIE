# ADR 0003 — Crypto envelope

**Status:** accepted by Hugo · 08/12/2026 · would refine D-20

## Context

D-20 stands: AES-256-GCM with the group key, Ed25519 signature by the sender's device, Google Tink on Android and CryptoKit on iOS behind the interfaces of `core/crypto`, no crypto of our own. What D-20 does not fix is the exact bytes. Two libraries on two platforms only interoperate if the layout is ours and each produces it natively. Phase 1 writes the spec and its test vectors; no transport code.

Checked on 08/12/2026: Tink 1.24.0 released 16/10/2026, needs no Google services; on Android below version 13 the system has no Ed25519, so a library is needed on the floor device.

## Decisions to take

### 1. Library

| | Option | For | Against |
| --- | --- | --- | --- |
| A | **Tink (Android) + CryptoKit (iOS)**, as D-20 | Both maintained by the platform owners; nothing new to trust | Two implementations: only shared test vectors prove they agree |
| B | `cryptography-kotlin`, one multiplatform library over the same system providers | One implementation in common code | One maintainer, version 0.6, last release eight months ago |
| C | libsodium bindings for Kotlin Multiplatform | Well-known library | Its AES-256-GCM needs hardware support; no current release of the bindings could be confirmed |

**Pick: A.** Tink is used through its raw primitives, not its key-set format, whose 5-byte prefix CryptoKit cannot produce.

### 2. Order of signing and sealing

D-20 says a listener must not learn the author. So: **sign, then seal.** The signature and the author's key reference are inside the encrypted part.

```
sealed  = nonce (12) ‖ AES-256-GCM(key, nonce, body, aad) ‖ tag (16)
body    = author (key id) ‖ message ‖ Ed25519 signature (64) over (aad ‖ author ‖ message)
aad     = protocol version ‖ message class
```

`nonce ‖ ciphertext ‖ tag` is what Tink's raw AES-GCM and CryptoKit's `SealedBox.combined` both emit. Fixed cost: 92 bytes plus the header, out of the 200-byte packet budget (`CONTRIBUTING.md`) and the 172 bytes MeshCore may leave (D-28). The spec carries a size table and a vector for the position message so the budget is a test, not a hope.

### 3. Nonce

Random 96 bits per message. With one group key, NIST's bound is 2³² messages: decades at OSTIE's rate. A counter would be stronger on paper but must survive reinstalls and restores on every device, and a repeated counter is catastrophic; a random nonce cannot be restored wrongly. Rotating the group key (already required when a member leaves, D-20) resets the count.

### 4. Keys derived from the invitation secret

The QR code carries one 32-byte secret. HKDF-SHA256 (in both libraries) derives from it, with distinct labels: the message key, the export key for `.ostie` files, and a public group tag for relays. One secret to carry, no key reused for two purposes.

### 5. Passphrase for a solo export

Neither library has Argon2. **PBKDF2-HMAC-SHA256**, 600,000 rounds, random salt, is in both operating systems with no dependency. Weaker than Argon2id against dedicated hardware; accepted because the alternative is a third crypto dependency on both platforms. To be timed on the Galaxy S7 before the number is frozen.

### 6. Replay

No sequence numbers: events are idempotent by id (D-05) and positions carry a stamp; a receiver drops a position older than the one it has for that author.

## How it is verified

- `docs/protocol/` holds the spec; `docs/protocol/vectors.json` holds fixed keys, nonces, messages and the exact bytes expected.
- Vectors are produced by a script on the Python `cryptography` package (51.0.1, 04/12/2026) and **checked in CI by a second, unrelated implementation**: a JVM test using Tink, the very library the app will ship. Decryption, signature bytes (Ed25519 is deterministic) and derived keys must all match.
- Negative vectors: one flipped bit anywhere, wrong key, wrong `aad`, truncated message: each must fail to open.
- An independent review before the first group release remains required (D-20).

## Consequence

Tink becomes a *test-only* dependency of `core` in phase 1 (a line in the dependency table of `CONTRIBUTING.md`). It enters the app with V0.2.

## Amendment 08/12/2026 (D-39): the signature names the group

The text above is kept as accepted. One formula of section 2 is replaced:

```
signature over (aad ‖ group tag ‖ author ‖ message)        was: (aad ‖ author ‖ message)
```

The group tag is the 16-byte public value derived from the invitation secret (section 4). It is signed but not sent: both sides derive it, so no byte changes on the air and the sizes stay the same. It applies to sealed and to clear messages.

**Why:** with the first formula the signature said which device wrote a message, but not for which group. Someone in two groups with the same person could open that person's message in one and seal it again, signature untouched, with the key of the other; a clear message could simply be copied. This is the known weakness of plain sign-then-encrypt (D. Davis, "Defective Sign & Encrypt in S/MIME, PKCS#7, MOSS, PEM, PGP, and XML", USENIX 2001; An, Dodis, Rabin, "On the Security of Joint Signature and Encryption", Eurocrypt 2002). Found while writing the protocol spec, where it was first listed as an open concern.

**How it is verified:** `docs/protocol/vectors.json` holds a second group and two negative vectors (`resealed_from_other_group`, `clear_copied_from_other_group`) that must fail on the signature; the Tink test checks them. Details: `docs/protocol/README.md`, section 4.3.
