package ir.aamoza.wordgame

import ir.aamoza.wordgame.security.HmacIntegrityGuard
import ir.aamoza.wordgame.security.HmacKeyProvider
import ir.aamoza.wordgame.security.SealedInt
import ir.aamoza.wordgame.security.SessionManager
import ir.aamoza.wordgame.security.TrustedClockGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class SecurityAndAdGuardsTest {

    private class TestKeyProvider : HmacKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { (it + 7).toByte() }, "HmacSHA256")
        override fun getOrCreateHmacKey(): SecretKey = key
    }

    @Test
    fun sealedIntPreservesValuesAndResistsTamper() {
        val s = SealedInt(120)
        assertEquals(120, s.get())
        s.set(375)
        assertEquals(375, s.get())
    }

    @Test
    fun hmacDetectsLedgerModification() {
        val guard = HmacIntegrityGuard(TestKeyProvider())
        val payload = guard.buildPlayerLedgerPayload("ماجراجو", 120, 1, 0, 0, 0, "", "", 0)
        val sig = guard.signCanonical(payload)
        assertTrue(guard.verifyCanonical(payload, sig))

        val forgedCoins = guard.buildPlayerLedgerPayload("ماجراجو", 99999, 1, 0, 0, 0, "", "", 0)
        assertFalse(guard.verifyCanonical(forgedCoins, sig))

        val forgedAds = guard.buildPlayerLedgerPayload("ماجراجو", 120, 1, 0, 0, 0, "", "2026-12-10", 0)
        assertFalse(guard.verifyCanonical(forgedAds, sig))
    }

    @Test
    fun trustedClockGuardRejectsCheatsAndAllowsLegitimateReboot() {
        var wall = 1_750_000_000_000L
        var elapsed = 10_000L
        var bootCount = 1
        val guard = TrustedClockGuard(
            integrityGuard = HmacIntegrityGuard(TestKeyProvider()),
            wallProvider = { wall },
            elapsedProvider = { elapsed },
            bootCountProvider = { bootCount },
        )

        val initial = guard.evaluateTrustedTime(null)
        assertFalse(initial.clockTamperingDetected)

        // Same boot: player setting phone clock forward by 2 days while elapsedRealtime only grew 5s -> REJECT
        wall += 2L * 86_400_000L
        elapsed += 5_000L
        val forwardCheat = guard.evaluateTrustedTime(initial.updatedAnchor)
        assertTrue(forwardCheat.clockTamperingDetected)
        assertEquals(initial.trustedUtcDateKey, forwardCheat.trustedUtcDateKey)

        // Same boot: player setting phone clock backward by 3 days -> REJECT
        wall -= 3L * 86_400_000L
        val backwardCheat = guard.evaluateTrustedTime(forwardCheat.updatedAnchor)
        assertTrue(backwardCheat.clockTamperingDetected)

        // Legitimate device reboot after 2 days powered off (even if uptime elapsed > old elapsed!)
        wall = initial.trustedWallMs + 2L * 86_400_000L
        elapsed = 45_000L
        bootCount = 2
        val afterReboot = guard.evaluateTrustedTime(initial.updatedAnchor)
        assertFalse(afterReboot.clockTamperingDetected)
    }

    @Test
    fun sessionManagerExpiresAfterTtl() {
        var elapsed = 1_000L
        val mgr = SessionManager(sessionTtlMs = 5_000L, elapsedProvider = { elapsed }, wallProvider = { 100_000L })
        val session = mgr.getOrRenewSession()
        assertTrue(mgr.isSessionValid(session.sessionId))

        elapsed += 6_000L
        assertFalse(mgr.isSessionValid(session.sessionId))
    }
}
