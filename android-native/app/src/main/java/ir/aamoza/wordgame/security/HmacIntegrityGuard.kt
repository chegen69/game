package ir.aamoza.wordgame.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

interface HmacKeyProvider {
    fun getOrCreateHmacKey(): SecretKey
}

/**
 * Hardware/TEE-backed AndroidKeyStore HMAC-SHA256 key provider.
 * No static secret salt is embedded in APK source or bytecode.
 */
class AndroidKeystoreHmacProvider(
    private val alias: String = "aamoza_ledger_hmac_v1",
) : HmacKeyProvider {

    override fun getOrCreateHmacKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
            "AndroidKeyStore",
        )
        keyGenerator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setKeySize(256)
                .build()
        )
        return keyGenerator.generateKey()
    }
}

/**
 * Cryptographic HMAC-SHA256 integrity signer for Room player snapshots,
 * coin ledger entries, and trusted clock anchors.
 */
class HmacIntegrityGuard(private val keyProvider: HmacKeyProvider) {

    fun signCanonical(payload: String): String {
        val key = keyProvider.getOrCreateHmacKey()
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(key)
        val digest = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyCanonical(payload: String, signatureHex: String): Boolean {
        if (signatureHex.isBlank()) return false
        val expected = signCanonical(payload)
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            signatureHex.toByteArray(Charsets.UTF_8),
        )
    }

    fun buildPlayerLedgerPayload(
        playerName: String,
        coins: Int,
        unlockedLevel: Int,
        totalWordsFound: Int,
        totalBonusFound: Int,
        weeklyDay: Int,
        lastWeeklyClaimDate: String,
        adsClaimedDate: String = "",
        adsClaimedCount: Int = 0,
    ): String {
        return listOf(
            "v2",
            playerName,
            coins.toString(),
            unlockedLevel.toString(),
            totalWordsFound.toString(),
            totalBonusFound.toString(),
            weeklyDay.toString(),
            lastWeeklyClaimDate,
            adsClaimedDate,
            adsClaimedCount.toString(),
        ).joinToString("|")
    }

    fun buildLevelStarPayload(levelId: Int, stars: Int): String =
        "star|v1|$levelId|$stars"

    fun buildDailyCompletionPayload(dateKey: String, completedAtMs: Long): String =
        "daily|v1|$dateKey|$completedAtMs"

    fun buildActivePuzzlePayload(
        puzzleKey: String,
        levelId: Int,
        isDaily: Boolean,
        dailyDateKey: String,
        foundAnswersJson: String,
        foundBonusJson: String,
        revealedLettersJson: String,
        hintsUsed: Int,
        comboStreak: Int,
        bestCombo: Int,
    ): String {
        return listOf(
            "puzzle",
            "v1",
            puzzleKey,
            levelId.toString(),
            isDaily.toString(),
            dailyDateKey,
            foundAnswersJson,
            foundBonusJson,
            revealedLettersJson,
            hintsUsed.toString(),
            comboStreak.toString(),
            bestCombo.toString(),
        ).joinToString("|")
    }
}
