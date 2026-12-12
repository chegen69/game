package ir.aamoza.wordgame.security

import java.util.UUID

data class PlayerSession(
    val sessionId: String,
    val issuedAtWallMs: Long,
    val issuedAtElapsedMs: Long,
    val expiresAtElapsedMs: Long,
)

/**
 * Manages player play sessions with strict TTL expiration evaluated against
 * monotonic elapsedRealtime rather than mutable wall-clock time.
 */
class SessionManager(
    private val sessionTtlMs: Long = 24L * 60L * 60L * 1000L, // 24 hours
    private val elapsedProvider: () -> Long,
    private val wallProvider: () -> Long,
) {
    @Volatile
    private var activeSession: PlayerSession? = null

    @Synchronized
    fun getOrRenewSession(): PlayerSession {
        val nowElapsed = elapsedProvider()
        val current = activeSession
        if (current != null && nowElapsed < current.expiresAtElapsedMs) {
            return current
        }
        val fresh = PlayerSession(
            sessionId = UUID.randomUUID().toString(),
            issuedAtWallMs = wallProvider(),
            issuedAtElapsedMs = nowElapsed,
            expiresAtElapsedMs = nowElapsed + sessionTtlMs,
        )
        activeSession = fresh
        return fresh
    }

    @Synchronized
    fun isSessionValid(sessionId: String): Boolean {
        val current = activeSession ?: return false
        val nowElapsed = elapsedProvider()
        return current.sessionId == sessionId && nowElapsed < current.expiresAtElapsedMs
    }

    @Synchronized
    fun invalidate() {
        activeSession = null
    }
}
