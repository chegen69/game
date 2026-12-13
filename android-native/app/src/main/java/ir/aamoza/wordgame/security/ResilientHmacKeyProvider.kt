package ir.aamoza.wordgame.security

import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Wraps the hardware-backed [primary] provider with a software fallback so a
 * misbehaving AndroidKeyStore (device/TEE quirks, rare OEM failures) can never
 * wedge game startup. The fallback secret is persisted once per install, so
 * signatures stay stable across runs; if even persistence fails, a fresh
 * in-memory secret is used and the integrity layer recovers to a safe state.
 */
class ResilientHmacKeyProvider(
    private val primary: HmacKeyProvider,
    private val fallbackSecretProvider: () -> ByteArray,
) : HmacKeyProvider {

    @Volatile
    private var cachedFallback: SecretKey? = null

    override fun getOrCreateHmacKey(): SecretKey {
        return try {
            primary.getOrCreateHmacKey()
        } catch (err: Exception) {
            // AndroidKeyStore unavailable/unhealthy — degrade to the software key.
            cachedFallback ?: SecretKeySpec(fallbackSecretProvider(), "HmacSHA256").also { cachedFallback = it }
        }
    }
}
