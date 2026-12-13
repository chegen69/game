package ir.aamoza.wordgame

import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.model.WordCategory
import ir.aamoza.wordgame.security.AssetCipher
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Decrypts the REAL shipped asset bundles (.bin) through the production
 * AssetCipher and parses the JSON with the exact LevelRepository shapes.
 * Regression guard: the encryptor authenticates the MAGIC header as GCM AAD
 * and gzips the payload — a decryptor mismatch shipped once and broke content
 * loading on every device. These tests fail in CI if the two sides ever drift.
 */
class RealAssetsParseTest {

    @Serializable
    private data class LexiconJsonRoot(val version: Int, val count: Int, val words: List<LexiconJsonItem>)

    @Serializable
    private data class LexiconJsonItem(val w: String, val n: String, val l: Int, val t: Int, val c: WordCategory)

    @Serializable
    private data class MeaningsJsonRoot(val version: Int, val meanings: Map<String, String>, val proverbs: List<ProverbJsonItem>)

    @Serializable
    private data class ProverbJsonItem(val text: String, val meaning: String, val source: String)

    @Serializable
    private data class LevelsJsonRoot(val version: Int, val totalLevels: Int, val chapters: List<ChapterJsonItem>, val levels: List<LevelJsonItem>)

    @Serializable
    private data class ChapterJsonItem(
        val id: Int, val title: String, val subtitle: String, val category: WordCategory,
        val startLevel: Int, val endLevel: Int, val accentColor: String,
    )

    @Serializable
    private data class LevelJsonItem(
        val id: Int, val c: Int, val l: List<String>, val a: List<String>,
        val d: String, val s: Int, val r: Int, val cat: WordCategory, val src: String,
    )

    private val json = Json { ignoreUnknownKeys = true }

    private fun encryptedAsset(name: String): ByteArray {
        // unit-test working dir can be the module dir or the project root
        var dir = File(System.getProperty("user.dir"))
        repeat(4) {
            val f = File(dir, "app/src/main/assets/$name")
            if (f.exists()) return f.readBytes()
            val f2 = File(dir, "src/main/assets/$name")
            if (f2.exists()) return f2.readBytes()
            dir = dir.parentFile ?: return@repeat
        }
        throw AssertionError("asset not found from ${System.getProperty("user.dir")}: $name")
    }

    private fun decryptedJson(assetName: String): String =
        AssetCipher.decrypt(encryptedAsset("$assetName.bin")).toString(Charsets.UTF_8)

    @Test
    fun `real levels bundle decrypts and parses with production shapes`() {
        val raw = decryptedJson("levels_5000")
        assertTrue(raw.trimStart().startsWith("{"))
        val root = json.decodeFromString<LevelsJsonRoot>(raw)
        assertEquals(5000, root.totalLevels)
        assertEquals(5000, root.levels.size)
        val ids = root.levels.map { it.id }.sorted()
        assertEquals((1..5000).toList(), ids)
        root.chapters.forEach { ch -> assertTrue(ch.startLevel <= ch.endLevel) }
    }

    @Test
    fun `every level answer is formable per production PersianText rules`() {
        val root = json.decodeFromString<LevelsJsonRoot>(decryptedJson("levels_5000"))
        val bad = root.levels.mapNotNull { lvl ->
            val ok = lvl.a.all { ans -> PersianText.canFormWord(ans, lvl.l) }
            if (ok) null else lvl.id
        }
        assertTrue("levels with impossible answers: $bad", bad.isEmpty())
    }

    @Test
    fun `real lexicon and meanings bundles decrypt and parse`() {
        val lexRaw = decryptedJson("lexicon")
        assertTrue(lexRaw.trimStart().startsWith("{"))
        val lex = json.decodeFromString<LexiconJsonRoot>(lexRaw)
        assertTrue("lexicon must not be empty", lex.words.isNotEmpty())

        val meanRaw = decryptedJson("meanings")
        assertTrue(meanRaw.trimStart().startsWith("{"))
        val meanings = json.decodeFromString<MeaningsJsonRoot>(meanRaw)
        assertTrue(meanings.proverbs.isNotEmpty())
    }
}
