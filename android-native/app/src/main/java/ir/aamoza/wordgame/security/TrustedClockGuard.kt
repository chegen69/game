package ir.aamoza.wordgame.security

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ClockAnchor(
    val anchorWallMs: Long,
    val anchorElapsedMs: Long,
    val highestTrustedWallMs: Long,
    val bootCount: Int,
    val signature: String,
)

data class ClockCheckResult(
    val trustedWallMs: Long,
    val trustedUtcDateKey: String,
    val clockTamperingDetected: Boolean,
    val updatedAnchor: ClockAnchor,
)

/**
 * Protects daily challenges and 7-day login rewards from device clock manipulation
 * (setting date forward/backward) by anchoring wall time to monotonic SystemClock.elapsedRealtime()
 * and Android OS BOOT_COUNT signed via AndroidKeyStore HMAC.
 */
class TrustedClockGuard(
    private val integrityGuard: HmacIntegrityGuard,
    private val wallProvider: () -> Long,
    private val elapsedProvider: () -> Long,
    private val bootCountProvider: () -> Int = { -1 },
) {
    companion object {
        // Allow up to 15 minutes natural NTP/timezone drift, flag larger jumps
        private const val BACKWARD_TOLERANCE_MS = 15L * 60L * 1000L
        private const val FORWARD_DRIFT_TOLERANCE_MS = 2L * 60L * 60L * 1000L
        private const val MS_PER_DAY = 24L * 60L * 60L * 1000L
    }

    fun evaluateTrustedTime(storedAnchor: ClockAnchor?): ClockCheckResult {
        val nowWall = wallProvider()
        val nowElapsed = elapsedProvider()
        val currentBoot = bootCountProvider()

        if (storedAnchor == null || !verifyAnchor(storedAnchor)) {
            val fresh = signAnchor(
                anchorWallMs = nowWall,
                anchorElapsedMs = nowElapsed,
                highestTrustedWallMs = nowWall,
                bootCount = currentBoot,
            )
            return ClockCheckResult(
                trustedWallMs = nowWall,
                trustedUtcDateKey = formatUtcDate(nowWall),
                clockTamperingDetected = storedAnchor != null,
                updatedAnchor = fresh,
            )
        }

        val rebooted = when {
            nowElapsed < storedAnchor.anchorElapsedMs -> true
            currentBoot >= 0 && storedAnchor.bootCount >= 0 && currentBoot != storedAnchor.bootCount -> true
            else -> false
        }

        val elapsedDelta = if (!rebooted) {
            // Normal same-boot monotonic progression
            nowElapsed - storedAnchor.anchorElapsedMs
        } else {
            // Device rebooted: trust forward wall progress within sane bounds (max 365 days)
            (nowWall - storedAnchor.anchorWallMs).coerceIn(0L, MS_PER_DAY * 365L)
        }

        val expectedWallByMonotonic = storedAnchor.anchorWallMs + elapsedDelta
        val wallBackwardJump = nowWall < storedAnchor.highestTrustedWallMs - BACKWARD_TOLERANCE_MS
        val wallForwardJump = !rebooted && (nowWall - expectedWallByMonotonic) > FORWARD_DRIFT_TOLERANCE_MS

        val tampering = wallBackwardJump || wallForwardJump
        val trustedWall = when {
            wallBackwardJump -> maxOf(storedAnchor.highestTrustedWallMs, expectedWallByMonotonic)
            wallForwardJump -> expectedWallByMonotonic
            else -> maxOf(nowWall, storedAnchor.highestTrustedWallMs)
        }

        val nextHighest = maxOf(storedAnchor.highestTrustedWallMs, trustedWall)
        val updated = signAnchor(
            anchorWallMs = trustedWall,
            anchorElapsedMs = nowElapsed,
            highestTrustedWallMs = nextHighest,
            bootCount = currentBoot,
        )

        return ClockCheckResult(
            trustedWallMs = trustedWall,
            trustedUtcDateKey = formatUtcDate(trustedWall),
            clockTamperingDetected = tampering,
            updatedAnchor = updated,
        )
    }

    private fun verifyAnchor(anchor: ClockAnchor): Boolean {
        val payload = canonical(anchor.anchorWallMs, anchor.anchorElapsedMs, anchor.highestTrustedWallMs, anchor.bootCount)
        return integrityGuard.verifyCanonical(payload, anchor.signature)
    }

    private fun signAnchor(
        anchorWallMs: Long,
        anchorElapsedMs: Long,
        highestTrustedWallMs: Long,
        bootCount: Int,
    ): ClockAnchor {
        val sig = integrityGuard.signCanonical(
            canonical(anchorWallMs, anchorElapsedMs, highestTrustedWallMs, bootCount)
        )
        return ClockAnchor(anchorWallMs, anchorElapsedMs, highestTrustedWallMs, bootCount, sig)
    }

    private fun canonical(w: Long, e: Long, h: Long, boot: Int): String = "clk|v2|$w|$e|$h|$boot"

    private fun formatUtcDate(epochMs: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(epochMs))
    }
}
