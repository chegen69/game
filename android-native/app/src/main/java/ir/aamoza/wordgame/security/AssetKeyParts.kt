package ir.aamoza.wordgame.security

/**
 * GENERATED FILE — produced by scripts/encrypt_assets.py at build-preparation time.
 * Four XOR-blinded shares of the AES-256 asset key. No single share (or obvious
 * literal) reveals the key; shares recombine only inside AssetCipher at runtime.
 *
 * Honest limitation: the game must run fully offline, so the recombination logic
 * and shares necessarily live inside the APK. This raises the effort required to
 * extract level answers (zip the APK -> read JSON is no longer possible) but it
 * cannot make offline content cryptographically unreachable from the binary.
 */
internal object AssetKeyParts {
    private val s0 = intArrayOf(10,247,246,15,3,17,195,38,175,193,138,174,3,225,213,67,154,124,67,124,102,66,131,108,78,218,138,62,38,45,15,76)
    private val s1 = intArrayOf(55,142,71,166,80,85,170,182,207,214,222,239,198,116,31,103,216,25,50,132,192,67,228,146,143,97,130,0,182,5,127,254)
    private val s2 = intArrayOf(68,54,99,148,219,38,131,255,208,39,78,189,142,117,174,208,61,242,88,237,88,46,95,101,5,92,56,83,111,66,54,152)
    private val s3 = intArrayOf(102,200,63,220,111,190,198,134,176,194,90,48,232,148,23,203,114,226,164,96,145,209,115,241,86,60,28,193,251,90,102,73)

    /** Recombines the four blinded shares into the 32-byte AES key. */
    fun assembleKey(): ByteArray {
        val out = ByteArray(32)
        for (i in 0 until 32) {
            out[i] = ((s0[i] xor s1[i] xor s2[i] xor s3[i]) and 0xFF).toByte()
        }
        return out
    }
}
