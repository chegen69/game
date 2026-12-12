package ir.aamoza.wordgame.domain.engine

import android.content.Context
import ir.aamoza.wordgame.domain.model.ChapterDefinition
import ir.aamoza.wordgame.domain.model.DailyProverb
import ir.aamoza.wordgame.domain.model.GameEconomyConstants
import ir.aamoza.wordgame.domain.model.LevelDefinition
import ir.aamoza.wordgame.domain.model.LexiconEntry
import ir.aamoza.wordgame.domain.model.WordCategory
import ir.aamoza.wordgame.domain.model.WordMeaningInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class LexiconJsonRoot(
    val version: Int,
    val count: Int,
    val words: List<LexiconJsonItem>,
)

@Serializable
private data class LexiconJsonItem(
    val w: String,
    val n: String,
    val l: Int,
    val t: Int,
    val c: WordCategory,
)

@Serializable
private data class MeaningsJsonRoot(
    val version: Int,
    val meanings: Map<String, String>,
    val proverbs: List<ProverbJsonItem>,
)

@Serializable
private data class ProverbJsonItem(
    val text: String,
    val meaning: String,
    val source: String,
)

@Serializable
private data class LevelsJsonRoot(
    val version: Int,
    val totalLevels: Int,
    val chapters: List<ChapterJsonItem>,
    val levels: List<LevelJsonItem>,
)

@Serializable
private data class ChapterJsonItem(
    val id: Int,
    val title: String,
    val subtitle: String,
    val category: WordCategory,
    val startLevel: Int,
    val endLevel: Int,
    val accentColor: String,
)

@Serializable
private data class LevelJsonItem(
    val id: Int,
    val c: Int,
    val l: List<String>,
    val a: List<String>,
    val d: String,
    val s: Int,
    val r: Int,
    val cat: WordCategory,
    val src: String,
)

/**
 * Loads all 5,000 verified levels, the curated Persian lexicon, and Persian meanings asynchronously
 * on Dispatchers.IO so the UI thread never stalls at startup.
 */
class LevelRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val initMutex = Mutex()

    @Volatile
    private var loaded = false

    private var chapters: List<ChapterDefinition> = emptyList()
    private var levelsById: Array<LevelDefinition?> = emptyArray()
    private var lexiconByNorm: Map<String, LexiconEntry> = emptyMap()
    private var wordMeanings: Map<String, String> = emptyMap()
    private var proverbs: List<DailyProverb> = emptyList()

    suspend fun ensureLoaded() {
        if (loaded) return
        initMutex.withLock {
            if (loaded) return
            withContext(Dispatchers.IO) {
                loadLexicon()
                loadMeanings()
                loadLevels()
                loaded = true
            }
        }
    }

    private fun loadLexicon() {
        val raw = context.assets.open("lexicon.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = json.decodeFromString<LexiconJsonRoot>(raw)
        val map = HashMap<String, LexiconEntry>(root.words.size * 2)
        for (item in root.words) {
            map[item.n] = LexiconEntry(
                word = item.w,
                normalized = item.n,
                length = item.l,
                tier = item.t,
                category = item.c,
            )
        }
        lexiconByNorm = map
    }

    private fun loadMeanings() {
        val raw = context.assets.open("meanings.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = json.decodeFromString<MeaningsJsonRoot>(raw)
        wordMeanings = root.meanings
        proverbs = root.proverbs.map { DailyProverb(it.text, it.meaning, it.source) }
    }

    private fun loadLevels() {
        val raw = context.assets.open("levels_5000.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = json.decodeFromString<LevelsJsonRoot>(raw)
        chapters = root.chapters.map { ch ->
            ChapterDefinition(
                id = ch.id,
                title = ch.title,
                subtitle = ch.subtitle,
                category = ch.category,
                startLevel = ch.startLevel,
                endLevel = ch.endLevel,
                accentHex = ch.accentColor.removePrefix("#").toLongOrNull(16)?.or(0xFF000000L) ?: 0xFF0FA3B1L,
            )
        }
        val arr = arrayOfNulls<LevelDefinition>(root.levels.size + 1)
        for (item in root.levels) {
            if (item.id in 1..root.levels.size) {
                arr[item.id] = LevelDefinition(
                    id = item.id,
                    chapterId = item.c,
                    letters = item.l,
                    answers = item.a,
                    difficulty = item.d,
                    difficultyScore = item.s,
                    rewardCoins = item.r,
                    category = item.cat,
                    source = item.src,
                )
            }
        }
        levelsById = arr
    }

    fun getChapters(): List<ChapterDefinition> = chapters

    fun getChapterForLevel(levelId: Int): ChapterDefinition {
        return chapters.firstOrNull { levelId in it.startLevel..it.endLevel }
            ?: chapters.last()
    }

    fun getLevel(levelId: Int): LevelDefinition {
        val clamped = levelId.coerceIn(1, (levelsById.size - 1).coerceAtLeast(1))
        return levelsById.getOrNull(clamped)
            ?: error("Level $levelId not loaded yet")
    }

    fun getLexiconMap(): Map<String, LexiconEntry> = lexiconByNorm

    fun getDailyChallengeLevel(dateKey: String): LevelDefinition {
        val hash = fnv1a32(dateKey) and 0x7FFFFFFF
        val index = 500 + (hash % 1500)
        val base = getLevel(index)
        return base.copy(
            id = 9000 + (hash % 999),
            rewardCoins = GameEconomyConstants.DAILY_CHALLENGE_COINS,
        )
    }

    fun getDailyProverb(dateKey: String): DailyProverb {
        if (proverbs.isEmpty()) {
            return DailyProverb(
                text = "نابرده رنج گنج میسر نمی‌شود",
                meaning = "دستیابی به موفقیت نیازمند تلاش و پشتکار است.",
                source = "حافظ شیرازی",
            )
        }
        val hash = fnv1a32(dateKey) and 0x7FFFFFFF
        val idx = hash % proverbs.size
        return proverbs[idx]
    }

    fun getWordMeaning(word: String, fallbackCategory: WordCategory? = null): WordMeaningInfo {
        val norm = PersianText.normalizePersian(word)
        val cat = lexiconByNorm[norm]?.category ?: fallbackCategory ?: WordCategory.GENERAL
        val categoryLabel = when (cat) {
            WordCategory.GENERAL -> "واژگان عمومی"
            WordCategory.NATURE -> "طبیعت و فصل‌ها"
            WordCategory.CITIES -> "جغرافیا و ایران"
            WordCategory.HISTORY -> "تاریخ و ادب"
            WordCategory.FOOD -> "خوراک و میوه"
        }
        val fallbackDesc = when (cat) {
            WordCategory.GENERAL -> "واژه‌ای اصیل از گنجینه لغات روزمره زبان فارسی"
            WordCategory.NATURE -> "واژه‌ای برگرفته از طبیعت، گیاهان، جانوران و پدیده‌های آسمان"
            WordCategory.CITIES -> "نام یا واژه‌ای مرتبط با شهرها، کوه‌ها و دیارهای ایران‌زمین"
            WordCategory.HISTORY -> "واژه‌ای از فرهنگ، ادب، هنر و تاریخ کهن ایران"
            WordCategory.FOOD -> "واژه‌ای از دنیای میوه‌ها، ادویه‌ها و خوراک‌های ایرانی"
        }
        return WordMeaningInfo(
            word = word,
            meaning = wordMeanings[norm] ?: fallbackDesc,
            categoryLabel = categoryLabel,
        )
    }

    private fun fnv1a32(input: String): Int {
        var hash = 0x811c9dc5.toInt()
        for (ch in input) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        return hash
    }
}
