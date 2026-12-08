package ostie.core.crypto

import com.google.crypto.tink.subtle.AesGcmJce
import com.google.crypto.tink.subtle.Ed25519Sign
import com.google.crypto.tink.subtle.Ed25519Verify
import com.google.crypto.tink.subtle.Hkdf
import com.google.protobuf.ByteString
import com.google.protobuf.DescriptorProtos.FileDescriptorSet
import com.google.protobuf.Descriptors.Descriptor
import com.google.protobuf.Descriptors.EnumValueDescriptor
import com.google.protobuf.Descriptors.FieldDescriptor
import com.google.protobuf.Descriptors.FileDescriptor
import com.google.protobuf.DynamicMessage
import com.google.protobuf.Message
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/*
 * The protocol test vectors (docs/protocol/vectors.json) are made by a Python script on the
 * `cryptography` package. This test opens them with Google Tink, the library the Android app
 * will ship: two unrelated implementations must agree on every byte (D-32, ADR 0003).
 *
 * The envelope is built here on the three interfaces of Crypto.kt, which also shows that
 * they are enough to express it.
 */

private class TinkSealer(
    key: ByteArray,
) : Sealer {
    private val aead = AesGcmJce(key)

    override fun seal(
        plaintext: ByteArray,
        context: ByteArray,
    ): ByteArray = aead.encrypt(plaintext, context)

    override fun open(
        sealed: ByteArray,
        context: ByteArray,
    ): ByteArray? =
        try {
            aead.decrypt(sealed, context)
        } catch (_: GeneralSecurityException) {
            null
        }
}

private class TinkSigner(
    seed: ByteArray,
) : Signer {
    private val signer = Ed25519Sign(seed)
    override val publicKey: ByteArray = Ed25519Sign.KeyPair.newKeyPairFromSeed(seed).publicKey

    override fun sign(message: ByteArray): ByteArray = signer.sign(message)
}

private object TinkVerifier : SignatureVerifier {
    override fun verify(
        publicKey: ByteArray,
        message: ByteArray,
        signature: ByteArray,
    ): Boolean =
        try {
            Ed25519Verify(publicKey).verify(signature, message)
            true
        } catch (_: GeneralSecurityException) {
            false
        }
}

private const val VERSION = 1
private const val CLASS_SEALED = 1
private const val CLASS_CLEAR = 2
private const val CLASS_EXPORT_GROUP = 3
private const val CLASS_EXPORT_PASSPHRASE = 4
private const val NONCE_SIZE = 12
private const val TAG_SIZE = 16
private const val KEY_ID_SIZE = 8
private const val SIGNATURE_SIZE = 64
private const val MIN_CLEAR = 2 + KEY_ID_SIZE + SIGNATURE_SIZE
private const val MIN_SEALED = MIN_CLEAR + NONCE_SIZE + TAG_SIZE
private const val SALT_SIZE = 16
private const val LIMIT_LORA = 172
private const val LIMIT_BUDGET = 200
private val EXPORT_MAGIC = "OSTIE".toByteArray()

private fun String.unhex(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()

private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }

private fun keyId(publicKey: ByteArray): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(publicKey).copyOf(KEY_ID_SIZE)

/** The result of opening an envelope: the message, or the name of the failure as the vectors spell it. */
private data class Opened(
    val outcome: String,
    val message: ByteArray? = null,
)

/** What a receiver does with received bytes, in the order of the spec (README, section 4.5). */
private fun openEnvelope(
    envelope: ByteArray,
    sealer: Sealer,
    groupTag: ByteArray,
    roster: Map<String, ByteArray>,
): Opened {
    if (envelope.size < 2) return Opened("length")
    val header = envelope.copyOf(2)
    if (header[0].toInt() != VERSION) return Opened("version")
    val body =
        when (header[1].toInt()) {
            CLASS_SEALED -> {
                if (envelope.size < MIN_SEALED) return Opened("length")
                sealer.open(envelope.copyOfRange(2, envelope.size), header) ?: return Opened("aead")
            }
            CLASS_CLEAR -> {
                if (envelope.size < MIN_CLEAR) return Opened("length")
                envelope.copyOfRange(2, envelope.size)
            }
            else -> return Opened("class")
        }
    val author = body.copyOf(KEY_ID_SIZE)
    val message = body.copyOfRange(KEY_ID_SIZE, body.size - SIGNATURE_SIZE)
    val signature = body.copyOfRange(body.size - SIGNATURE_SIZE, body.size)
    val publicKey = roster[author.hex()] ?: return Opened("unknown_author")
    // The signature names the group through its tag, which is never sent (D-39).
    if (!TinkVerifier.verify(publicKey, header + groupTag + author + message, signature)) return Opened("signature")
    return Opened("ok", message)
}

private fun pbkdf2(
    passphrase: String,
    salt: ByteArray,
    rounds: Int,
): ByteArray =
    SecretKeyFactory
        .getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(PBEKeySpec(passphrase.toCharArray(), salt, rounds, 256))
        .encoded

/** Opens an encrypted session file (README, section 10). */
private fun openExport(
    file: ByteArray,
    exportKey: ByteArray,
    passphrase: String?,
): Opened {
    val fixed = EXPORT_MAGIC.size + 2
    if (file.size < fixed || !file.copyOf(EXPORT_MAGIC.size).contentEquals(EXPORT_MAGIC)) return Opened("format")
    if (file[5].toInt() != VERSION) return Opened("version")
    val headerSize =
        when (file[6].toInt()) {
            CLASS_EXPORT_GROUP -> fixed
            CLASS_EXPORT_PASSPHRASE -> fixed + SALT_SIZE + 4
            else -> return Opened("class")
        }
    if (file.size < headerSize + NONCE_SIZE + TAG_SIZE) return Opened("length")
    val header = file.copyOf(headerSize)
    val key =
        if (headerSize == fixed) {
            exportKey
        } else {
            val rounds = ByteBuffer.wrap(header, fixed + SALT_SIZE, 4).int
            pbkdf2(passphrase ?: return Opened("length"), header.copyOfRange(fixed, fixed + SALT_SIZE), rounds)
        }
    val plaintext = TinkSealer(key).open(file.copyOfRange(headerSize, file.size), header) ?: return Opened("aead")
    return Opened("ok", plaintext)
}

/** A decoded message as the vectors write it: bytes in hex, enums by name, absent fields left out. */
private fun plain(message: Message): JsonObject =
    JsonObject(message.allFields.entries.associate { (field, value) -> field.name to plain(field, value) })

private fun plain(
    field: FieldDescriptor,
    value: Any,
): JsonElement =
    when {
        field.isMapField ->
            JsonObject(
                (value as List<*>).associate { entry ->
                    val fields = (entry as Message).allFields.values.toList()
                    fields[0] as String to JsonPrimitive(fields[1] as String)
                },
            )
        value is Message -> plain(value)
        value is ByteString -> JsonPrimitive(value.toByteArray().hex())
        value is EnumValueDescriptor -> JsonPrimitive(value.name)
        value is String -> JsonPrimitive(value)
        // Java has no unsigned types: a `fixed32` or `uint32` comes back as a signed Int.
        value is Int && field.type in setOf(FieldDescriptor.Type.FIXED32, FieldDescriptor.Type.UINT32) ->
            JsonPrimitive(value.toLong() and 0xFFFFFFFFL)
        value is Number -> JsonPrimitive(value)
        else -> error("Unexpected value in field ${field.name}: $value")
    }

class ProtocolVectorsTest {
    private val dir = File(System.getProperty("ostie.protocolDir"))
    private val vectors = Json.parseToJsonElement(File(dir, "vectors.json").readText()).jsonObject

    // The messages are decoded from the descriptor set committed beside ostie.proto: no generated code.
    private val proto: FileDescriptor =
        FileDescriptor.buildFrom(FileDescriptorSet.parseFrom(File(dir, "ostie.desc").readBytes()).getFile(0), arrayOf())
    private val messageType: Descriptor = proto.findMessageTypeByName("Message")

    private val keys = vectors.getValue("keys").jsonObject
    private val secret = keys.text("secret").unhex()
    private val messageKey = derived("message_key")
    private val exportKey = derived("export_key")
    private val groupTag = derived("group_tag")
    private val devices = vectors.getValue("devices").jsonObject.mapValues { it.value.jsonObject }
    private val roster: Map<String, ByteArray> =
        devices.values
            .filter { it.getValue("in_group").jsonPrimitive.boolean }
            .associate { it.text("key_id") to it.text("public_key").unhex() }
    private val sealer = TinkSealer(messageKey)

    private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

    private fun list(name: String): List<JsonObject> = vectors.getValue(name).jsonArray.map { it.jsonObject }

    private fun derived(name: String): ByteArray =
        keys
            .getValue(name)
            .jsonObject
            .text("value")
            .unhex()

    @Test
    fun F11_keysDerivedFromTheInvitationSecretMatchTheVectors() {
        assertEquals("", keys.text("hkdf_salt"))
        for (name in listOf("message_key", "export_key", "group_tag")) {
            val key = keys.getValue(name).jsonObject
            val size = key.getValue("size").jsonPrimitive.int
            val made = Hkdf.computeHkdf("HMACSHA256", secret, ByteArray(0), key.text("label").toByteArray(), size)
            assertEquals(key.text("value"), made.hex(), name)
        }
    }

    @Test
    fun F11_invitationCarriesVersionSecretAndName() {
        val invitation = vectors.getValue("invitation").jsonObject
        val decoded =
            DynamicMessage.parseFrom(
                proto.findMessageTypeByName("Invitation"),
                invitation.text("protobuf").unhex(),
            )
        assertEquals(invitation.getValue("fields"), plain(decoded))
        assertEquals(keys.text("secret"), plain(decoded).text("secret"))
        assertEquals(VERSION, plain(decoded).getValue("version").jsonPrimitive.int)
    }

    @Test
    fun F11_deviceKeysAndKeyIdsMatchTheVectors() {
        for ((name, device) in devices) {
            val signer = TinkSigner(device.text("seed").unhex())
            assertEquals(device.text("public_key"), signer.publicKey.hex(), name)
            assertEquals(device.text("key_id"), keyId(signer.publicKey).hex(), name)
        }
    }

    @Test
    fun F11_everySealedMessageOpensToTheExpectedMessageAndSignature() {
        val messages = list("messages")
        assertTrue(messages.size >= 5)
        for (vector in messages) {
            val name = vector.text("name")
            val signer = TinkSigner(devices.getValue(vector.text("author")).text("seed").unhex())
            val encoded = vector.text("protobuf").unhex()
            val header = vector.text("header").unhex()
            val envelope = vector.text("envelope").unhex()

            val opened = openEnvelope(envelope, sealer, groupTag, roster)
            assertEquals("ok", opened.outcome, name)
            assertContentEquals(encoded, opened.message, name)
            assertEquals(vector.getValue("fields"), plain(DynamicMessage.parseFrom(messageType, encoded)), name)

            // Ed25519 is deterministic: Tink must produce the very signature of the vector.
            val signed = header + groupTag + keyId(signer.publicKey) + encoded
            assertEquals(vector.text("signed"), signed.hex(), name)
            assertEquals(vector.text("signature"), signer.sign(signed).hex(), name)

            // The layout is what Tink emits on its own: nonce, ciphertext, tag.
            assertEquals(vector.text("nonce"), envelope.copyOfRange(2, 2 + NONCE_SIZE).hex(), name)
            val body = keyId(signer.publicKey) + encoded + signer.sign(signed)
            assertEquals(vector.text("body"), body.hex(), name)
            val sealedByTink = header + sealer.seal(body, header)
            assertEquals(envelope.size, sealedByTink.size, name)
            assertContentEquals(encoded, openEnvelope(sealedByTink, sealer, groupTag, roster).message, name)
        }
    }

    @Test
    fun F11_everyClearMessageKeepsAValidSignature() {
        val clear = list("clear")
        assertTrue(clear.isNotEmpty())
        for (vector in clear) {
            val name = vector.text("name")
            val signer = TinkSigner(devices.getValue(vector.text("author")).text("seed").unhex())
            val encoded = vector.text("protobuf").unhex()
            val envelope = vector.text("envelope").unhex()
            assertEquals(CLASS_CLEAR, envelope[1].toInt(), name)

            val opened = openEnvelope(envelope, sealer, groupTag, roster)
            assertEquals("ok", opened.outcome, name)
            assertContentEquals(encoded, opened.message, name)
            assertEquals(vector.text("signature"), signer.sign(vector.text("signed").unhex()).hex(), name)
            // In clear, the message is readable as it stands.
            assertTrue(envelope.hex().contains(vector.text("protobuf")), name)
        }
    }

    @Test
    fun F11_everyNegativeVectorFailsInTheExpectedWay() {
        val negative = list("negative")
        val expected = setOf("length", "version", "class", "aead", "unknown_author", "signature")
        assertEquals(expected, negative.map { it.text("expect") }.toSet(), "every kind of failure has a vector")
        for (vector in negative) {
            val opened = openEnvelope(vector.text("envelope").unhex(), sealer, groupTag, roster)
            assertEquals(vector.text("expect"), opened.outcome, vector.text("name"))
        }
    }

    @Test
    fun F11_aMessageSignedForAnotherGroupIsRefusedHere() {
        // Someone in two groups holds both keys; the author's device is on both rosters (D-39).
        val other = vectors.getValue("other_group").jsonObject
        val otherSecret = other.text("secret").unhex()
        val otherKey =
            Hkdf.computeHkdf(
                "HMACSHA256",
                otherSecret,
                ByteArray(0),
                "OSTIE v1 message key".toByteArray(),
                32,
            )
        val otherTag = Hkdf.computeHkdf("HMACSHA256", otherSecret, ByteArray(0), "OSTIE v1 group tag".toByteArray(), 16)
        assertEquals(other.text("message_key"), otherKey.hex())
        assertEquals(other.text("group_tag"), otherTag.hex())
        val otherSealer = TinkSealer(otherKey)

        // Sealed: valid in the other group; its body sealed again with this group's key fails on the signature.
        val original = other.text("sealed_envelope").unhex()
        assertEquals("ok", openEnvelope(original, otherSealer, otherTag, roster).outcome)
        val header = original.copyOf(2)
        val body = otherSealer.open(original.copyOfRange(2, original.size), header)!!
        val resealed = header + sealer.seal(body, header)
        assertEquals("signature", openEnvelope(resealed, sealer, groupTag, roster).outcome)
        val vector = list("negative").single { it.text("name") == "resealed_from_other_group" }
        assertContentEquals(
            body,
            sealer.open(vector.text("envelope").unhex().let { it.copyOfRange(2, it.size) }, header),
        )

        // Clear: valid in the other group, refused here, byte for byte the same envelope.
        val clear = other.text("clear_envelope").unhex()
        assertEquals("ok", openEnvelope(clear, otherSealer, otherTag, roster).outcome)
        assertEquals("signature", openEnvelope(clear, sealer, groupTag, roster).outcome)
        val clearVector = list("negative").single { it.text("name") == "clear_copied_from_other_group" }
        assertEquals(other.text("clear_envelope"), clearVector.text("envelope"))
    }

    @Test
    fun F10_everyLiveMessageFitsTheSmallestRadioPacket() {
        val sizes = vectors.getValue("sizes").jsonObject
        assertEquals(LIMIT_LORA, sizes.getValue("limit_lora").jsonPrimitive.int)
        assertEquals(LIMIT_BUDGET, sizes.getValue("limit_budget").jsonPrimitive.int)
        assertEquals(MIN_SEALED, sizes.getValue("envelope_overhead_sealed").jsonPrimitive.int)
        val live = list("messages").filter { it.getValue("lora").jsonPrimitive.boolean }
        val liveBodies =
            live
                .map {
                    it
                        .getValue("fields")
                        .jsonObject.keys
                        .single()
                }.toSet()
        assertEquals(setOf("position", "point", "text", "alert", "event"), liveBodies)
        for (vector in live) {
            val size = vector.text("envelope").unhex().size
            assertEquals(vector.getValue("envelope_size").jsonPrimitive.int, size, vector.text("name"))
            assertTrue(size <= LIMIT_LORA, "${vector.text("name")}: $size bytes, over $LIMIT_LORA")
        }
        // Vectors not meant for LoRa are the ones that honestly do not fit: they go on wider channels.
        for (vector in list("messages") - live.toSet()) {
            val size = vector.text("envelope").unhex().size
            assertTrue(size > LIMIT_LORA, "${vector.text("name")}: $size bytes fits, mark it as live")
        }
    }

    @Test
    fun F11_encryptedExportsOpenWithTheGroupKeyOrThePassphrase() {
        val sessionFile = vectors.text("session_file").toByteArray()
        val exports = list("exports")
        assertEquals(setOf("group", "passphrase"), exports.map { it.text("mode") }.toSet())
        for (vector in exports) {
            val name = vector.text("name")
            val passphrase = vector["passphrase"]?.jsonPrimitive?.content
            if (passphrase != null) {
                assertEquals(vector.text("passphrase_utf8"), passphrase.toByteArray().hex(), name)
                val rounds = vector.getValue("rounds").jsonPrimitive.int
                assertEquals(vector.text("key"), pbkdf2(passphrase, vector.text("salt").unhex(), rounds).hex(), name)
            } else {
                assertEquals(vector.text("key"), exportKey.hex(), name)
            }
            val opened = openExport(vector.text("file").unhex(), exportKey, passphrase)
            assertEquals("ok", opened.outcome, name)
            assertContentEquals(sessionFile, opened.message, name)
        }
    }

    @Test
    fun F11_alteredExportsAndWrongPassphrasesFail() {
        val negative = list("export_negative")
        assertTrue(negative.isNotEmpty())
        for (vector in negative) {
            val opened =
                openExport(vector.text("file").unhex(), exportKey, vector["passphrase"]?.jsonPrimitive?.content)
            assertEquals(vector.text("expect"), opened.outcome, vector.text("name"))
        }
    }
}
