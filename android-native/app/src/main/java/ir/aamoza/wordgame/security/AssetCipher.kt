package ir.aamoza.wordgame.security

import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM decryptor for protected game assets (levels, lexicon, meanings).
 *
 * File format: MAGIC("AAMZ1") | IV(12) | ciphertext||tag
 * - Fresh random IV per encryption (produced by scripts/encrypt_assets.py)
 * - GCM tag is verified during doFinal: any byte flipped in the bundle
 *   (corrupted or swapped file) fails decryption instead of yielding garbage.
 * - Key is recombined from XOR-blinded shares (see [AssetKeyParts]) and zeroed
 *   after use; it is never stored as one obvious literal.
 */
object AssetCipher {

    private val MAGIC = byteArrayOf(
        'A'.code.toByte(),
        'A'.code.toByte(),
        'M'.code.toByte(),
        'Z'.code.toByte(),
        '1'.code.toByte(),
    )
    private const val MAGIC_SIZE = 5
    private const val IV_SIZE = 12
    private const val GCM_TAG_BITS = 128

    class AssetIntegrityException(message: String) : IllegalStateException(message)

    fun decrypt(blob: ByteArray): ByteArray {
        if (blob.size <= MAGIC_SIZE + IV_SIZE) {
            throw AssetIntegrityException("فایل بازی آسیب دیده است.")
        }
        var offset = 0
        val magic = Arrays.copyOfRange(blob, offset, MAGIC_SIZE)
        offset += MAGIC_SIZE
        if (!Arrays.equals(magic, MAGIC)) {
            throw AssetIntegrityException("قالب فایل بازی نامعتبر است.")
        }
        val iv = Arrays.copyOfRange(blob, offset, offset + IV_SIZE)
        offset += IV_SIZE
        val ciphertext = Arrays.copyOfRange(blob, offset, blob.size)

        val key = AssetKeyParts.assembleKey()
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv),
            )
            return cipher.doFinal(ciphertext)
        } catch (err: Exception) {
            throw AssetIntegrityException("اعتبارسنجی فایل مراحل ناموفق بود.")
        } finally {
            Arrays.fill(key, 0)
        }
    }
}
