#!/usr/bin/env python3
"""Writes the test vectors of the OSTIE protocol, version 1 (docs/protocol/README.md).

    python tools/protocol/make_vectors.py           writes docs/protocol/vectors.json and ostie.desc
    python tools/protocol/make_vectors.py --check   writes nothing; exits 1 if either file would change

Every input is fixed (secret, device keys, nonces), so the output is the same on every run.
The vectors are checked by a second, unrelated implementation: the Tink test of `core`
(ProtocolVectorsTest). Nothing here is used by the app.
"""

import argparse
import hashlib
import json
import struct
import sys
import tempfile
import uuid
from pathlib import Path

from cryptography.exceptions import InvalidSignature, InvalidTag
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey, Ed25519PublicKey
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.kdf.hkdf import HKDF
from cryptography.hazmat.primitives.kdf.pbkdf2 import PBKDF2HMAC
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat
from google.protobuf import descriptor_pb2, descriptor_pool, message_factory
from google.protobuf.descriptor import FieldDescriptor
from grpc_tools import protoc

ROOT = Path(__file__).resolve().parents[2]
PROTOCOL_DIR = ROOT / "docs" / "protocol"

# --- Constants of the protocol (README.md, sections 3 to 5 and 10) ---

VERSION = 0x01
CLASS_SEALED = 0x01
CLASS_CLEAR = 0x02
CLASS_EXPORT_GROUP = 0x03
CLASS_EXPORT_PASSPHRASE = 0x04

LABEL_MESSAGE_KEY = b"OSTIE v1 message key"
LABEL_EXPORT_KEY = b"OSTIE v1 export key"
LABEL_GROUP_TAG = b"OSTIE v1 group tag"

NONCE_SIZE = 12
TAG_SIZE = 16
KEY_ID_SIZE = 8
SIGNATURE_SIZE = 64
MIN_CLEAR = 2 + KEY_ID_SIZE + SIGNATURE_SIZE
MIN_SEALED = MIN_CLEAR + NONCE_SIZE + TAG_SIZE

EXPORT_MAGIC = b"OSTIE"
PBKDF2_ROUNDS = 600_000
PBKDF2_SALT_SIZE = 16

LIMIT_LORA = 172
LIMIT_BUDGET = 200


def h(data: bytes) -> str:
    return data.hex()


# --- Primitives, each one call into the `cryptography` package ---


def hkdf(secret: bytes, label: bytes, size: int, salt: bytes | None = None) -> bytes:
    return HKDF(algorithm=hashes.SHA256(), length=size, salt=salt, info=label).derive(secret)


def pbkdf2(passphrase: bytes, salt: bytes, rounds: int, size: int = 32) -> bytes:
    return PBKDF2HMAC(algorithm=hashes.SHA256(), length=size, salt=salt, iterations=rounds).derive(passphrase)


def public_key(seed: bytes) -> bytes:
    return Ed25519PrivateKey.from_private_bytes(seed).public_key().public_bytes(Encoding.Raw, PublicFormat.Raw)


def sign(seed: bytes, data: bytes) -> bytes:
    return Ed25519PrivateKey.from_private_bytes(seed).sign(data)


def key_id(public: bytes) -> bytes:
    return hashlib.sha256(public).digest()[:KEY_ID_SIZE]


def check_primitives() -> None:
    """Published vectors first: a wrong library call must not produce plausible OSTIE vectors."""

    def same(name: str, got: bytes, expected_hex: str) -> None:
        if got.hex() != expected_hex:
            sys.exit(f"primitive check failed: {name}\n  got      {got.hex()}\n  expected {expected_hex}")

    # RFC 8032, section 7.1, test 1 (empty message).
    seed = bytes.fromhex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")
    same("Ed25519 public key", public_key(seed), "d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a")
    same(
        "Ed25519 signature",
        sign(seed, b""),
        "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155"
        "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b",
    )

    # RFC 5869, appendix A.1, test case 1.
    same(
        "HKDF-SHA256",
        hkdf(bytes([0x0B] * 22), bytes(range(0xF0, 0xFA)), 42, salt=bytes(range(0x00, 0x0D))),
        "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865",
    )

    # McGrew and Viega, "The Galois/Counter Mode of Operation (GCM)", appendix B, test case 16:
    # AES-256, 96-bit IV, additional authenticated data.
    key = bytes.fromhex("feffe9928665731c6d6a8f9467308308feffe9928665731c6d6a8f9467308308")
    iv = bytes.fromhex("cafebabefacedbaddecaf888")
    plaintext = bytes.fromhex(
        "d9313225f88406e5a55909c5aff5269a86a7a9531534f7da2e4c303d8a318a72"
        "1c3c0c95956809532fcf0e2449a6b525b16aedf5aa0de657ba637b39"
    )
    aad = bytes.fromhex("feedfacedeadbeeffeedfacedeadbeefabaddad2")
    same(
        "AES-256-GCM",
        AESGCM(key).encrypt(iv, plaintext, aad),
        "522dc1f099567d07f47f37a32a84427d643a8cdcbfe5c0c97598a2bd2555d1aa"
        "8cb08e48590dbb3da7b08b1056828838c5f61e6393ba7a0abcc9f662"
        "76fc6ece0f4e1768cddf8853bb2d551b",
    )

    # RFC 7914, section 11: PBKDF2-HMAC-SHA-256, P = "passwd", S = "salt", c = 1, dkLen = 64.
    same(
        "PBKDF2-HMAC-SHA256",
        pbkdf2(b"passwd", b"salt", 1, 64),
        "55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc"
        "49ca9cccf179b645991664b39d77ef317c71b845b1e30bd509112041d3a19783",
    )


# --- Messages: ostie.proto compiled to a descriptor set, no generated code ---


def compile_proto() -> bytes:
    """The descriptor set of ostie.proto, made by the protoc that ships in grpcio-tools."""
    with tempfile.TemporaryDirectory() as tmp:
        out = Path(tmp) / "ostie.desc"
        status = protoc.main(["protoc", f"-I{PROTOCOL_DIR}", f"--descriptor_set_out={out}", "ostie.proto"])
        if status != 0:
            sys.exit("protoc failed on ostie.proto")
        return out.read_bytes()


def message_classes(descriptor_set: bytes) -> dict:
    files = descriptor_pb2.FileDescriptorSet.FromString(descriptor_set)
    pool = descriptor_pool.DescriptorPool()
    for file in files.file:
        pool.Add(file)
    names = ["Message", "Invitation"]
    return {name: message_factory.GetMessageClass(pool.FindMessageTypeByName(f"ostie.v1.{name}")) for name in names}


def plain(message) -> dict:
    """A message as plain JSON for the vectors: bytes in hex, enums by name, absent fields left out."""
    out = {}
    for field, value in message.ListFields():
        if field.message_type is not None and field.message_type.GetOptions().map_entry:
            out[field.name] = {key: value[key] for key in sorted(value)}
        elif field.type == FieldDescriptor.TYPE_MESSAGE:
            out[field.name] = plain(value)
        elif field.type == FieldDescriptor.TYPE_BYTES:
            out[field.name] = value.hex()
        elif field.type == FieldDescriptor.TYPE_ENUM:
            out[field.name] = field.enum_type.values_by_number[value].name
        else:
            out[field.name] = value
    return out


def encode(message) -> bytes:
    # Deterministic: map entries sorted by key, so the vectors do not depend on dictionary order.
    return message.SerializeToString(deterministic=True)


def uuid_bytes(text: str) -> bytes:
    return uuid.UUID(text).bytes


# --- The envelope (README.md, section 4) ---


def header(message_class: int, version: int = VERSION) -> bytes:
    return bytes([version, message_class])


def make_body(head: bytes, group_tag: bytes, seed: bytes, message: bytes) -> tuple[bytes, bytes, bytes]:
    """(signed bytes, signature, body) for a message written by the device `seed` for the group `group_tag`."""
    author = key_id(public_key(seed))
    # The group tag is signed but not sent: a message cannot be moved to another group (D-39).
    signed = head + group_tag + author + message
    signature = sign(seed, signed)
    return signed, signature, author + message + signature


def seal(key: bytes, head: bytes, nonce: bytes, body: bytes) -> bytes:
    return head + nonce + AESGCM(key).encrypt(nonce, body, head)


def fixed_nonce(name: str) -> bytes:
    # A real sender draws 12 random bytes. Here each vector gets its own fixed nonce, never reused.
    return hashlib.sha256(b"OSTIE vector nonce: " + name.encode()).digest()[:NONCE_SIZE]


def open_envelope(
    envelope: bytes, message_key: bytes, group_tag: bytes, roster: dict[bytes, bytes]
) -> tuple[str, bytes | None]:
    """What a receiver does, in the order of README.md section 4.5: ("ok", message) or (failure, None)."""
    if len(envelope) < 2:
        return "length", None
    head, rest = envelope[:2], envelope[2:]
    if head[0] != VERSION:
        return "version", None
    if head[1] == CLASS_SEALED:
        if len(envelope) < MIN_SEALED:
            return "length", None
        try:
            body = AESGCM(message_key).decrypt(rest[:NONCE_SIZE], rest[NONCE_SIZE:], head)
        except InvalidTag:
            return "aead", None
    elif head[1] == CLASS_CLEAR:
        if len(envelope) < MIN_CLEAR:
            return "length", None
        body = rest
    else:
        return "class", None
    author, message, signature = body[:KEY_ID_SIZE], body[KEY_ID_SIZE:-SIGNATURE_SIZE], body[-SIGNATURE_SIZE:]
    if author not in roster:
        return "unknown_author", None
    try:
        Ed25519PublicKey.from_public_bytes(roster[author]).verify(signature, head + group_tag + author + message)
    except InvalidSignature:
        return "signature", None
    return "ok", message


# --- Encrypted export of a session file (README.md, section 10) ---


def export_header(message_class: int, salt: bytes = b"", rounds: int = 0) -> bytes:
    head = EXPORT_MAGIC + bytes([VERSION, message_class])
    if message_class == CLASS_EXPORT_PASSPHRASE:
        head += salt + struct.pack(">I", rounds)
    return head


def open_export(file: bytes, export_key: bytes, passphrase: bytes | None) -> tuple[str, bytes | None]:
    fixed = len(EXPORT_MAGIC) + 2
    if len(file) < fixed or file[: len(EXPORT_MAGIC)] != EXPORT_MAGIC:
        return "format", None
    if file[5] != VERSION:
        return "version", None
    if file[6] == CLASS_EXPORT_GROUP:
        head, key = file[:fixed], export_key
    elif file[6] == CLASS_EXPORT_PASSPHRASE:
        head = file[: fixed + PBKDF2_SALT_SIZE + 4]
        if len(head) < fixed + PBKDF2_SALT_SIZE + 4 or passphrase is None:
            return "length", None
        key = pbkdf2(passphrase, head[fixed : fixed + PBKDF2_SALT_SIZE], struct.unpack(">I", head[-4:])[0])
    else:
        return "class", None
    rest = file[len(head) :]
    if len(rest) < NONCE_SIZE + TAG_SIZE:
        return "length", None
    try:
        return "ok", AESGCM(key).decrypt(rest[:NONCE_SIZE], rest[NONCE_SIZE:], head)
    except InvalidTag:
        return "aead", None


# --- The fixed inputs ---

SECRET = bytes(range(0x00, 0x20))
OTHER_SECRET = bytes(range(0xE0, 0x100))
GROUP_NAME = "Team Alpha"

# Ed25519 private keys (seeds). Alice and Bob are members; Mallory holds the group key
# in some vectors but her device key is not on the roster.
SEEDS = {
    "alice": bytes(range(0x20, 0x40)),
    "bob": bytes(range(0x40, 0x60)),
    "mallory": bytes(range(0x60, 0x80)),
}
MEMBERS = ["alice", "bob"]

# 08/12/2026 10:00:00 UTC.
T0_S = 1796724000
T0_MS = T0_S * 1000

# Luxembourg, place Guillaume II.
LAT_E7 = 496_116_000
LON_E7 = 61_319_000

SESSION_FILE = (
    '{"format":"ostie-session","version":"1","session":"7d9f1c1e-55a0-4b8e-9d51-0c2f3c1a4e10"}\n'
    '{"id":"3b241101-e2bb-4255-8caf-4136c566a962","session":"7d9f1c1e-55a0-4b8e-9d51-0c2f3c1a4e10",'
    '"stamp":"1796724000000.0.c0ffee","type":"object.create","object":"9a7b330a-a736-4f2a-8f0e-4c2f5d3b7e61",'
    '"fields":{"kind":"poi","visibility":"shared","name":"Spring","lat":"49.6116","lon":"6.1319"}}\n'
)


def build_messages(Message) -> list[dict]:
    """Each vector: name, author, the message, whether it must fit a LoRa packet."""

    def position() -> object:
        m = Message()
        p = m.position
        p.lat_e7, p.lon_e7, p.time_s = LAT_E7, LON_E7, T0_S
        p.altitude_m, p.heading_deg, p.accuracy_m = 2500, 359, 12
        return m

    def position_minimal() -> object:
        m = Message()
        m.position.lat_e7, m.position.lon_e7, m.position.time_s = -338_568_000, 1_512_153_000, T0_S + 10
        return m

    def point_create() -> object:
        m = Message()
        p = m.point
        p.event_id = uuid_bytes("3b241101-e2bb-4255-8caf-4136c566a962")
        p.object_id = uuid_bytes("9a7b330a-a736-4f2a-8f0e-4c2f5d3b7e61")
        p.stamp_ms = T0_MS + 1500
        p.lat_e7, p.lon_e7 = LAT_E7, LON_E7
        p.symbol = p.WATER
        p.name = "Spring"
        return m

    def point_update() -> object:
        m = Message()
        p = m.point
        p.event_id = uuid_bytes("c7a1d6f2-0b1e-4a57-9a3c-5e2f8d4b6a90")
        p.object_id = uuid_bytes("9a7b330a-a736-4f2a-8f0e-4c2f5d3b7e61")
        p.stamp_ms, p.stamp_counter = T0_MS + 60_000, 1
        p.op = p.UPDATE
        p.symbol = p.NATO_FRIEND_MEDICAL
        p.name = "Aid post"
        return m

    def text() -> object:
        m = Message()
        m.text.event_id = uuid_bytes("5f0c2a7e-8d3b-4c19-b6a4-1e9d7f3a2c58")
        m.text.stamp_ms = T0_MS + 90_000
        m.text.text = "At the bridge in 10 min"
        return m

    def alert_sos() -> object:
        m = Message()
        a = m.alert
        a.event_id = uuid_bytes("e4b8c2d6-1f3a-4e7b-8c9d-0a1b2c3d4e5f")
        a.stamp_ms = T0_MS + 120_000
        a.lat_e7, a.lon_e7 = LAT_E7, LON_E7
        return m

    def alert_cancel() -> object:
        m = Message()
        a = m.alert
        a.event_id = uuid_bytes("0d9e8f7a-6b5c-4d3e-a2f1-b0c9d8e7f6a5")
        a.stamp_ms = T0_MS + 300_000
        a.kind = a.CANCEL
        return m

    def event_delete() -> object:
        m = Message()
        e = m.event
        e.id = uuid_bytes("a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d")
        e.stamp_ms = T0_MS + 600_000
        e.type = "object.delete"
        e.object_id = uuid_bytes("9a7b330a-a736-4f2a-8f0e-4c2f5d3b7e61")
        return m

    def event_note() -> object:
        m = Message()
        e = m.event
        e.id = uuid_bytes("f6e5d4c3-b2a1-4f0e-9d8c-7b6a5f4e3d2c")
        e.stamp_ms, e.stamp_counter = T0_MS + 900_000, 2
        # Relayed by Alice for Bob: the author of the event is not the signer of the envelope.
        e.author = key_id(public_key(SEEDS["bob"]))
        e.type = "object.create"
        e.object_id = uuid_bytes("2c3d4e5f-6a7b-4c8d-9e0f-1a2b3c4d5e6f")
        e.fields["kind"] = "note"
        e.fields["visibility"] = "shared"
        e.fields["lat"] = "49.6116"
        e.fields["lon"] = "6.1319"
        e.fields["note"] = "Ford passable on foot, not by car. Water knee-deep on 08/12."
        return m

    return [
        {"name": "position", "author": "alice", "message": position(), "lora": True},
        {"name": "position_minimal", "author": "bob", "message": position_minimal(), "lora": True},
        {"name": "point_create", "author": "alice", "message": point_create(), "lora": True},
        {"name": "point_update", "author": "bob", "message": point_update(), "lora": True},
        {"name": "text", "author": "bob", "message": text(), "lora": True},
        {"name": "alert_sos", "author": "alice", "message": alert_sos(), "lora": True},
        {"name": "alert_cancel", "author": "alice", "message": alert_cancel(), "lora": True},
        {"name": "event_delete", "author": "alice", "message": event_delete(), "lora": True},
        # A generic event with free text: over the LoRa limit on purpose, for the wider channels.
        {"name": "event_note", "author": "alice", "message": event_note(), "lora": False},
    ]


def room_for_text(Message, fill, limit: int) -> int:
    """How many bytes of text still fit in a sealed envelope of `limit` bytes."""
    size = 0
    while True:
        m = Message()
        fill(m, "x" * (size + 1))
        if MIN_SEALED + len(encode(m)) > limit:
            return size
        size += 1


def build() -> tuple[bytes, bytes]:
    """(vectors.json, ostie.desc) as bytes."""
    check_primitives()
    descriptor_set = compile_proto()
    classes = message_classes(descriptor_set)
    Message, Invitation = classes["Message"], classes["Invitation"]

    message_key = hkdf(SECRET, LABEL_MESSAGE_KEY, 32)
    export_key = hkdf(SECRET, LABEL_EXPORT_KEY, 32)
    group_tag = hkdf(SECRET, LABEL_GROUP_TAG, 16)
    other_message_key = hkdf(OTHER_SECRET, LABEL_MESSAGE_KEY, 32)
    other_group_tag = hkdf(OTHER_SECRET, LABEL_GROUP_TAG, 16)

    invitation = Invitation(version=VERSION, secret=SECRET, name=GROUP_NAME)

    devices = {
        name: {
            "seed": h(seed),
            "public_key": h(public_key(seed)),
            "key_id": h(key_id(public_key(seed))),
            "in_group": name in MEMBERS,
        }
        for name, seed in SEEDS.items()
    }
    roster = {key_id(public_key(SEEDS[name])): public_key(SEEDS[name]) for name in MEMBERS}

    # Positive vectors: sealed messages.
    sealed_head = header(CLASS_SEALED)
    messages = []
    by_name = {}
    for item in build_messages(Message):
        encoded = encode(item["message"])
        nonce = fixed_nonce(item["name"])
        signed, signature, body = make_body(sealed_head, group_tag, SEEDS[item["author"]], encoded)
        envelope = seal(message_key, sealed_head, nonce, body)
        assert open_envelope(envelope, message_key, group_tag, roster) == ("ok", encoded)
        assert len(envelope) == MIN_SEALED + len(encoded)
        by_name[item["name"]] = {"encoded": encoded, "body": body, "envelope": envelope}
        messages.append(
            {
                "name": item["name"],
                "author": item["author"],
                "lora": item["lora"],
                "fields": plain(item["message"]),
                "protobuf": h(encoded),
                "header": h(sealed_head),
                "nonce": h(nonce),
                "signed": h(signed),
                "signature": h(signature),
                "body": h(body),
                "envelope": h(envelope),
                "protobuf_size": len(encoded),
                "envelope_size": len(envelope),
            }
        )

    # Positive vectors: the clear mode (amateur radio bands), same body without the AES-GCM layer.
    clear_head = header(CLASS_CLEAR)
    clear = []
    for name, author in [("position", "alice"), ("text", "bob")]:
        encoded = by_name[name]["encoded"]
        signed, signature, body = make_body(clear_head, group_tag, SEEDS[author], encoded)
        envelope = clear_head + body
        assert open_envelope(envelope, message_key, group_tag, roster) == ("ok", encoded)
        by_name["clear_" + name] = {"encoded": encoded, "body": body, "envelope": envelope}
        clear.append(
            {
                "name": "clear_" + name,
                "author": author,
                "protobuf": h(encoded),
                "header": h(clear_head),
                "signed": h(signed),
                "signature": h(signature),
                "envelope": h(envelope),
                "envelope_size": len(envelope),
            }
        )

    # Negative vectors. Each one is given to a receiver that holds this group's message key
    # and roster (Alice, Bob), and must fail in the way named by `expect`.
    good = by_name["position"]["envelope"]
    encoded = by_name["position"]["encoded"]

    def flipped(data: bytes, index: int, bit: int = 0x01) -> bytes:
        index %= len(data)
        return data[:index] + bytes([data[index] ^ bit]) + data[index + 1 :]

    def sealed_by(seed_name: str, key: bytes = message_key, head: bytes = sealed_head, claim: str | None = None):
        nonce = fixed_nonce(f"negative {seed_name} {h(key[:2])} {h(head)} {claim}")
        signed, signature, body = make_body(head, group_tag, SEEDS[seed_name], encoded)
        if claim:
            body = key_id(public_key(SEEDS[claim])) + body[KEY_ID_SIZE:]
        return seal(key, head, nonce, body)

    _, signature, body = make_body(sealed_head, group_tag, SEEDS["alice"], encoded)
    bad_signature_body = body[:-SIGNATURE_SIZE] + flipped(signature, 0)
    altered_message_body = flipped(body, KEY_ID_SIZE + 3)
    clear_good = by_name["clear_position"]["envelope"]
    _, _, mallory_clear_body = make_body(clear_head, group_tag, SEEDS["mallory"], encoded)

    # The same message written by Alice for another group, of which she is also a member.
    # Someone who is in both groups holds both keys and tries to move it here (D-39).
    _, _, other_body = make_body(sealed_head, other_group_tag, SEEDS["alice"], encoded)
    other_sealed = seal(other_message_key, sealed_head, fixed_nonce("other group sealed"), other_body)
    _, _, other_clear_body = make_body(clear_head, other_group_tag, SEEDS["alice"], encoded)
    other_clear = clear_head + other_clear_body
    for envelope in (other_sealed, other_clear):
        assert open_envelope(envelope, other_message_key, other_group_tag, roster) == ("ok", encoded)

    negative_inputs = [
        ("nonce_bit_flipped", flipped(good, 2), "aead", "One bit changed in the nonce."),
        ("ciphertext_bit_flipped", flipped(good, 2 + NONCE_SIZE + 5), "aead", "One bit changed in the ciphertext."),
        ("tag_bit_flipped", flipped(good, -1, 0x80), "aead", "One bit changed in the tag."),
        ("wrong_key", sealed_by("alice", key=other_message_key), "aead", "Sealed with another group's message key."),
        (
            "wrong_aad",
            header(CLASS_SEALED) + sealed_by("alice", head=header(CLASS_EXPORT_GROUP))[2:],
            "aead",
            "Signed and sealed under the header 01 03, then sent with the header 01 01.",
        ),
        ("truncated", good[:-1], "aead", "The last byte is missing."),
        ("too_short", good[: MIN_SEALED - 1], "length", "Shorter than the smallest possible sealed envelope."),
        ("empty", b"", "length", "No bytes at all."),
        ("unknown_version", flipped(good, 0, 0x03), "version", "Version byte 02: ignored without trying to open."),
        ("unknown_class", flipped(good, 1, 0x7E), "class", "Class byte 7f: ignored without trying to open."),
        (
            "wrong_signature",
            seal(message_key, sealed_head, fixed_nonce("negative wrong_signature"), bad_signature_body),
            "signature",
            "A valid envelope (the group key opens it) whose inner signature has one bit changed.",
        ),
        (
            "message_altered_before_sealing",
            seal(message_key, sealed_head, fixed_nonce("negative altered"), altered_message_body),
            "signature",
            "A member changed one bit of Alice's message and sealed it again with the group key.",
        ),
        (
            "author_not_in_group",
            sealed_by("mallory"),
            "unknown_author",
            "Sealed with the group key and correctly signed, by a device key that is not on the roster.",
        ),
        (
            "author_id_forged",
            sealed_by("mallory", claim="alice"),
            "signature",
            "Signed by Mallory's key but carrying Alice's key id.",
        ),
        ("clear_message_altered", flipped(clear_good, 2 + KEY_ID_SIZE + 3), "signature", "Clear mode, one bit changed."),
        (
            "clear_author_not_in_group",
            clear_head + mallory_clear_body,
            "unknown_author",
            "Clear mode, correctly signed by a device key that is not on the roster.",
        ),
        (
            "sealed_body_sent_in_clear",
            clear_head + by_name["position"]["body"],
            "signature",
            "The opened body of a sealed message, sent again in clear: the signature covers the header.",
        ),
        (
            "resealed_from_other_group",
            seal(message_key, sealed_head, fixed_nonce("negative resealed"), other_body),
            "signature",
            "Signed by Alice and sealed for another group, then sealed again with this group's key, signature untouched.",
        ),
        (
            "clear_copied_from_other_group",
            other_clear,
            "signature",
            "Clear mode: signed by Alice for another group and sent, unchanged, to this one.",
        ),
        ("clear_too_short", clear_good[: MIN_CLEAR - 1], "length", "Clear mode, shorter than the smallest envelope."),
    ]
    negative = []
    for name, envelope, expect, note in negative_inputs:
        got, _ = open_envelope(envelope, message_key, group_tag, roster)
        assert got == expect, f"{name}: expected {expect}, got {got}"
        negative.append({"name": name, "expect": expect, "note": note, "envelope": h(envelope)})

    # Encrypted exports.
    session_file = SESSION_FILE.encode()
    exports = []

    def export(name: str, key: bytes, head: bytes, extra: dict) -> bytes:
        nonce = fixed_nonce("export " + name)
        file = head + nonce + AESGCM(key).encrypt(nonce, session_file, head)
        exports.append({"name": name, **extra, "key": h(key), "header": h(head), "nonce": h(nonce), "file": h(file)})
        return file

    group_file = export("group", export_key, export_header(CLASS_EXPORT_GROUP), {"mode": "group"})
    assert open_export(group_file, export_key, None) == ("ok", session_file)

    passphrases = [("passphrase", "correct horse battery staple"), ("passphrase_accents", "Éclair sur la crête 42")]
    passphrase_files = {}
    for name, passphrase in passphrases:
        salt = hashlib.sha256(b"OSTIE vector salt: " + name.encode()).digest()[:PBKDF2_SALT_SIZE]
        key = pbkdf2(passphrase.encode(), salt, PBKDF2_ROUNDS)
        extra = {
            "mode": "passphrase",
            "passphrase": passphrase,
            "passphrase_utf8": h(passphrase.encode()),
            "salt": h(salt),
            "rounds": PBKDF2_ROUNDS,
        }
        file = export(name, key, export_header(CLASS_EXPORT_PASSPHRASE, salt, PBKDF2_ROUNDS), extra)
        assert open_export(file, export_key, passphrase.encode()) == ("ok", session_file)
        passphrase_files[name] = file

    good_file = passphrase_files["passphrase"]
    export_negative_inputs = [
        ("export_wrong_passphrase", good_file, "Correct horse battery staple", "aead", "First letter in capitals."),
        ("export_salt_bit_flipped", flipped(good_file, 7), "correct horse battery staple", "aead", "Salt changed."),
        (
            "export_ciphertext_bit_flipped",
            flipped(good_file, 60),
            "correct horse battery staple",
            "aead",
            "One bit changed in the ciphertext.",
        ),
        ("export_truncated", good_file[:-1], "correct horse battery staple", "aead", "The last byte is missing."),
        (
            "export_group_file_wrong_key",
            export_header(CLASS_EXPORT_GROUP)
            + fixed_nonce("export other")
            + AESGCM(hkdf(OTHER_SECRET, LABEL_EXPORT_KEY, 32)).encrypt(
                fixed_nonce("export other"), session_file, export_header(CLASS_EXPORT_GROUP)
            ),
            None,
            "aead",
            "A group export of another group.",
        ),
        (
            "export_sealed_with_message_key",
            export_header(CLASS_EXPORT_GROUP)
            + fixed_nonce("export message key")
            + AESGCM(message_key).encrypt(fixed_nonce("export message key"), session_file, export_header(CLASS_EXPORT_GROUP)),
            None,
            "aead",
            "Sealed with the message key instead of the export key: the two keys are distinct.",
        ),
    ]
    export_negative = []
    for name, file, passphrase, expect, note in export_negative_inputs:
        got, _ = open_export(file, export_key, passphrase.encode() if passphrase else None)
        assert got == expect, f"{name}: expected {expect}, got {got}"
        entry = {"name": name, "expect": expect, "note": note, "file": h(file)}
        if passphrase:
            entry["passphrase"] = passphrase
        export_negative.append(entry)

    # Sizes (README.md, section 7).
    def text_fill(m, text):
        m.text.event_id, m.text.stamp_ms, m.text.text = bytes(16), T0_MS, text

    def point_name_fill(m, text):
        p = m.point
        p.event_id, p.object_id, p.stamp_ms = bytes(16), bytes(16), T0_MS
        p.lat_e7, p.lon_e7, p.symbol, p.name = LAT_E7, LON_E7, p.WATER, text

    sizes = {
        "limit_lora": LIMIT_LORA,
        "limit_budget": LIMIT_BUDGET,
        "envelope_overhead_sealed": MIN_SEALED,
        "envelope_overhead_clear": MIN_CLEAR,
        "text_room": {
            "text": {str(limit): room_for_text(Message, text_fill, limit) for limit in (LIMIT_LORA, LIMIT_BUDGET)},
            "point_create_name": {
                str(limit): room_for_text(Message, point_name_fill, limit) for limit in (LIMIT_LORA, LIMIT_BUDGET)
            },
        },
    }
    for item in messages:
        assert not item["lora"] or item["envelope_size"] <= LIMIT_LORA, item["name"]

    vectors = {
        "format": "ostie-protocol-vectors",
        "protocol_version": VERSION,
        "made_by": "tools/protocol/make_vectors.py",
        "invitation": {
            "fields": plain(invitation),
            "protobuf": h(encode(invitation)),
        },
        "keys": {
            "secret": h(SECRET),
            "hkdf_salt": "",
            "message_key": {"label": LABEL_MESSAGE_KEY.decode(), "size": 32, "value": h(message_key)},
            "export_key": {"label": LABEL_EXPORT_KEY.decode(), "size": 32, "value": h(export_key)},
            "group_tag": {"label": LABEL_GROUP_TAG.decode(), "size": 16, "value": h(group_tag)},
        },
        "devices": devices,
        "messages": messages,
        "clear": clear,
        "negative": negative,
        "other_group": {
            "note": "A second group with the same roster. Its two envelopes are valid there and must fail here.",
            "secret": h(OTHER_SECRET),
            "message_key": h(other_message_key),
            "group_tag": h(other_group_tag),
            "sealed_envelope": h(other_sealed),
            "clear_envelope": h(other_clear),
        },
        "session_file": SESSION_FILE,
        "exports": exports,
        "export_negative": export_negative,
        "sizes": sizes,
    }
    return (json.dumps(vectors, indent=2) + "\n").encode(), descriptor_set


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="write nothing; exit 1 if a file would change")
    args = parser.parse_args()

    vectors, descriptor_set = build()
    outputs = {PROTOCOL_DIR / "vectors.json": vectors, PROTOCOL_DIR / "ostie.desc": descriptor_set}
    if args.check:
        stale = [path for path, data in outputs.items() if not path.exists() or path.read_bytes() != data]
        for path in stale:
            print(f"differs from what the script makes: {path.relative_to(ROOT)}", file=sys.stderr)
        if not stale:
            print("vectors.json and ostie.desc match the script")
        return 1 if stale else 0
    for path, data in outputs.items():
        path.write_bytes(data)
        print(f"wrote {path.relative_to(ROOT)} ({len(data)} bytes)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
