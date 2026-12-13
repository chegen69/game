package ir.aamoza.wordgame

import ir.aamoza.wordgame.security.AssetCipher
import ir.aamoza.wordgame.security.AssetKeyParts
import ir.aamoza.wordgame.security.SealedInt
import ir.aamoza.wordgame.security.TamperDetectedError
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Verifies the AES-256-GCM asset protection pipeline end-to-end on the JVM:
 * encrypt with the same format used by scripts/encrypt_assets.py, decrypt with
 * the production [AssetCipher] + real [AssetKeyParts], and prove corruption /
 * tampering / key mismatch is always rejected instead of yielding garbage.
 */
class AssetCipherTest {

    private val magic = byteArrayOf(0x41, 0x41, 0x4D, 0x5A, 0x31) // "AAMZ1"

    /** Mirrors scripts/encrypt_assets.py: gzip payload, MAGIC header authenticated as AAD. */
    private fun encryptForTest(plain: ByteArray, key: ByteArray, iv: ByteArray?): ByteArray {
        val actualIv = iv ?: ByteArray(12).also { SecureRandom().nextBytes(it) }
        val gzipped = ByteArrayOutputStream().use { out ->
            java.util.zip.GZIPOutputStream(out).use { it.write(plain) }
            out.toByteArray()
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, actualIv))
        cipher.updateAAD(magic)
        return magic + actualIv + cipher.doFinal(gzipped)
    }

    @Test
    fun decryptRoundTripWithRealKeyParts() {
        val payload = "مرحله نمونه: ستاره‌ها و کلمات فارسی".toByteArray(Charsets.UTF_8)
        val blob = encryptForTest(payload, AssetKeyParts.assembleKey(), null)
        val decrypted = AssetCipher.decrypt(blob)
        assertArrayEquals(payload, decrypted)
    }

    @Test
    fun decryptRejectsFlippedCiphertextByte() {
        val payload = ByteArray(2048) { (it % 251).toByte() }
        val blob = encryptForTest(payload, AssetKeyParts.assembleKey(), null).copyOf()
        blob[blob.size / 2] = (blob[blob.size / 2].toInt() xor 0x41).toByte()
        try {
            AssetCipher.decrypt(blob)
            fail("Corrupted ciphertext must not decrypt")
        } catch (err: AssetCipher.AssetIntegrityException) {
            assertTrue(err.message!!.isNotBlank())
        }
    }

    @Test
    fun decryptRejectsSwappedKeyMaterial() {
        val payload = "secret levels".toByteArray(Charsets.UTF_8)
        val wrongKey = ByteArray(32) { (it + 1).toByte() }
        val blob = encryptForTest(payload, wrongKey, null)
        try {
            AssetCipher.decrypt(blob)
            fail("Foreign key material must not decrypt the bundle")
        } catch (err: AssetCipher.AssetIntegrityException) {
        }
    }

    @Test
    fun decryptRejectsBadMagicHeader() {
        val payload = "x".toByteArray(Charsets.UTF_8)
        val blob = encryptForTest(payload, AssetKeyParts.assembleKey(), null).copyOf()
        blob[3] = 0x00
        try {
            AssetCipher.decrypt(blob)
            fail("Bad magic header must be rejected")
        } catch (err: AssetCipher.AssetIntegrityException) {
        }
    }

    @Test
    fun decryptRejectsTruncatedBlob() {
        try {
            AssetCipher.decrypt(ByteArray(10))
            fail("Truncated blob must be rejected")
        } catch (err: AssetCipher.AssetIntegrityException) {
        }
    }

    @Test
    fun sealedIntClampsNegativeWritesAndDetectsReflectionTamper() {
        val s = SealedInt(50)
        s.set(-999)
        assertEquals(0, s.get())
        s.set(4321)
        assertEquals(4321, s.get())

        // Simulate a GameGuardian-style raw field edit: sealed value no longer matches
        // its mirror/checksum -> get() must fail loudly, never hand out the forged value.
        val maskField = SealedInt::class.java.getDeclaredField("encoded").apply { isAccessible = true }
        val sealed = SealedInt(77)
        val original = maskField.get(sealed) as Int
        maskField.set(sealed, original xor 0x1111)
        try {
            sealed.get()
            fail("Forged memory state must be detected")
        } catch (err: TamperDetectedError) {
        }
    }
}
