package ostie.core.crypto

/*
 * Cryptography seen from the core (D-20). Only interfaces: each platform implements them
 * with a maintained library (Google Tink on Android, CryptoKit on iOS). No custom crypto.
 */

/**
 * Authenticated encryption with one symmetric key: AES-256-GCM (D-20).
 *
 * The key is the group key for messages, or a key derived from a passphrase for a solo
 * export. Sealed data hides the content and detects any change.
 */
interface Sealer {
    /**
     * Encrypts and authenticates `plaintext`. `context` (for instance the format and version
     * of what is sealed) is authenticated but not encrypted: data sealed for one purpose
     * cannot be passed off as another.
     */
    fun seal(
        plaintext: ByteArray,
        context: ByteArray,
    ): ByteArray

    /** The plaintext, or `null` if the data was altered, the context differs or the key is wrong. */
    fun open(
        sealed: ByteArray,
        context: ByteArray,
    ): ByteArray?
}

/** Signs with this device's private key: Ed25519 (D-20). The private key never leaves the device. */
interface Signer {
    /** Public key of this device, shared with the group. */
    val publicKey: ByteArray

    fun sign(message: ByteArray): ByteArray
}

/** Checks a signature made by any device, from its public key. */
interface SignatureVerifier {
    fun verify(
        publicKey: ByteArray,
        message: ByteArray,
        signature: ByteArray,
    ): Boolean
}
