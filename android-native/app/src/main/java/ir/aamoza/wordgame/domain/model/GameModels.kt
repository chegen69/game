package ir.aamoza.wordgame.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class WordCategory {
    @SerialName("general") GENERAL,
    @SerialName("nature") NATURE,
    @SerialName("cities") CITIES,
    @SerialName("history") HISTORY,
    @SerialName("food") FOOD,
}

data class LexiconEntry(
    val word: String,
    val normalized: String,
    val length: Int,
    val tier: Int,
    val category: WordCategory,
)

data class ChapterDefinition(
    val id: Int,
    val title: String,
    val subtitle: String,
    val category: WordCategory,
    val startLevel: Int,
    val endLevel: Int,
    val accentHex: Long,
)

data class LevelDefinition(
    val id: Int,
    val chapterId: Int,
    val letters: List<String>,
    val answers: List<String>,
    val difficulty: String,
    val difficultyScore: Int,
    val rewardCoins: Int,
    val category: WordCategory,
    val source: String,
)

data class DailyProverb(
    val text: String,
    val meaning: String,
    val source: String,
)

data class WordMeaningInfo(
    val word: String,
    val meaning: String,
    val categoryLabel: String,
)

enum class HintType(val cost: Int) {
    LETTER(25),
    SHUFFLE(30),
    WORD(60),
}

enum class StorePackId(
    val sku: String,
    val title: String,
    val subtitle: String,
    val coins: Int,
    val priceLabel: String,
    val popular: Boolean = false,
) {
    PACK_SMALL(
        sku = "pack_small",
        title = "بسته کوچک",
        subtitle = "شروع سریع و باز کردن راهنماها",
        coins = 250,
        priceLabel = "۱۹,۰۰۰ تومان",
    ),
    PACK_MEDIUM(
        sku = "pack_medium",
        title = "بسته متوسط",
        subtitle = "پرفروش‌ترین بسته ماجراجویان",
        coins = 750,
        priceLabel = "۳۹,۰۰۰ تومان",
        popular = true,
    ),
    PACK_LARGE(
        sku = "pack_large",
        title = "بسته بزرگ",
        subtitle = "گنجینه ویژه مراحل استادانه",
        coins = 2000,
        priceLabel = "۶۹,۰۰۰ تومان",
    ),
}

enum class StoreMarket {
    BAZAAR,
    MYKET,
    PREVIEW,
}

data class AudioSettings(
    val musicEnabled: Boolean = true,
    val musicVolume: Float = 0.38f,
    val sfxEnabled: Boolean = true,
    val sfxVolume: Float = 0.70f,
    val hapticsEnabled: Boolean = true,
)

data class PlayerSnapshot(
    val playerName: String = "ماجراجو",
    val coins: Int = 120,
    val unlockedLevel: Int = 1,
    val levelStars: Map<Int, Int> = emptyMap(),
    val totalWordsFound: Int = 0,
    val totalBonusFound: Int = 0,
    val dailyChallengesCompleted: Set<String> = emptySet(),
    val weeklyDay: Int = 0,
    val lastWeeklyClaimDate: String = "",
    val adsRemainingToday: Int = 10,
)

data class ActivePuzzleProgress(
    val levelId: Int,
    val isDaily: Boolean,
    val dailyDateKey: String,
    val foundAnswers: List<String> = emptyList(),
    val foundBonusWords: List<String> = emptyList(),
    val revealedLetters: Map<Int, Set<Int>> = emptyMap(),
    val hintsUsed: Int = 0,
    val comboStreak: Int = 0,
    val bestCombo: Int = 0,
)

object GameEconomyConstants {
    const val TOTAL_LEVELS = 5000
    const val INITIAL_COINS = 120
    const val REPLAY_LEVEL_COINS = 10
    const val LEVEL_CLEAR_COINS = 10
    const val DAILY_CHALLENGE_COINS = 65
    const val BONUS_WORD_COINS = 3
    const val MAX_BONUS_WORDS_PER_LEVEL = 15
    const val DEFAULT_REWARDED_AD_COINS = 15
    const val DEFAULT_DAILY_AD_LIMIT = 10
    val WEEKLY_REWARDS = listOf(30, 45, 60, 80, 100, 130, 250)
}
