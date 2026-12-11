package ir.aamoza.wordgame.security

import kotlin.random.Random

class TamperDetectedError(message: String) : IllegalStateException(message)

/**
 * Memory-obfuscated integer (rotating XOR mask + offset + mirrored value + parity checksum)
 * to resist memory scanners / pointer freezing on rooted devices.
 */
class SealedInt(initialValue: Int) {
    private var mask: Int = 0
    private var salt: Int = 0
    private var encoded: Int = 0
    private var mirror: Int = 0
    private var checksum: Long = 0L

    init {
        set(initialValue)
    }

    private fun computeChecksum(valClean: Int): Long {
        val raw = (valClean.toLong() * 2654435761L) xor mask.toLong() xor salt.toLong()
        return raw and 0xFFFFFFFFL
    }

    @Synchronized
    fun get(): Int {
        val a = (encoded xor mask) - salt
        val b = ((mirror xor (mask ushr 1)) - (salt * 2)) shr 1
        if (a != b || computeChecksum(a) != checksum) {
            throw TamperDetectedError("Memory integrity mismatch detected")
        }
        return a
    }

    @Synchronized
    fun set(nextValue: Int) {
        val clean = nextValue.coerceAtLeast(0)
        mask = (Random.nextInt(1, 0x3fffffff) xor 0x5a3c9f1b) or 1
        salt = Random.nextInt(131, 10104)
        encoded = (clean + salt) xor mask
        mirror = ((clean shl 1) + (salt * 2)) xor (mask ushr 1)
        checksum = computeChecksum(clean)
    }
}
