package ir.aamoza.wordgame.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_profile")
data class PlayerEntity(
    @PrimaryKey val id: Int = 1,
    val playerName: String = "ماجراجو",
    val coins: Int = 120,
    val unlockedLevel: Int = 1,
    val totalWordsFound: Int = 0,
    val totalBonusFound: Int = 0,
    val weeklyDay: Int = 0,
    val lastWeeklyClaimDate: String = "",
    val adsClaimedDate: String = "",
    val adsClaimedCount: Int = 0,
    val integrityMac: String = "",
    val updatedAtMs: Long = 0L,
)

@Entity(tableName = "level_stars")
data class LevelStarEntity(
    @PrimaryKey val levelId: Int,
    val stars: Int,
    val integrityMac: String = "",
    val updatedAtMs: Long,
)

@Entity(tableName = "daily_completions")
data class DailyCompletionEntity(
    @PrimaryKey val dateKey: String,
    val completedAtMs: Long,
    val integrityMac: String = "",
)

/**
 * Persists mid-level state keyed by puzzleKey ("level:<id>" or "daily:<date>") so killing the app,
 * receiving a phone call, or switching between normal & daily levels never discards found progress.
 */
@Entity(tableName = "active_puzzle_state")
data class ActivePuzzleEntity(
    @PrimaryKey val puzzleKey: String,
    val levelId: Int,
    val isDaily: Boolean,
    val dailyDateKey: String,
    val foundAnswersJson: String,
    val foundBonusJson: String,
    val revealedLettersJson: String,
    val hintsUsed: Int,
    val comboStreak: Int,
    val bestCombo: Int,
    val integrityMac: String = "",
    val updatedAtMs: Long,
)

@Entity(tableName = "used_nonces")
data class UsedNonceEntity(
    @PrimaryKey val nonce: String,
    val scope: String, // "level" | "ad" | "purchase"
    val createdAtMs: Long,
)

@Entity(tableName = "coin_transactions")
data class CoinTransactionEntity(
    @PrimaryKey(autoGenerate = true) val txId: Long = 0,
    val delta: Int,
    val balanceAfter: Int,
    val reason: String,
    val referenceId: String,
    val createdAtMs: Long,
    val signatureMac: String,
)
