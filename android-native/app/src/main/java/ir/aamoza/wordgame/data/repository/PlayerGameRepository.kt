package ir.aamoza.wordgame.data.repository

import androidx.room.withTransaction
import ir.aamoza.wordgame.domain.engine.LevelRepository
import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.model.ActivePuzzleProgress
import ir.aamoza.wordgame.domain.model.GameEconomyConstants
import ir.aamoza.wordgame.domain.model.HintType
import ir.aamoza.wordgame.domain.model.PlayerSnapshot
import ir.aamoza.wordgame.data.local.AamozaDatabase
import ir.aamoza.wordgame.data.local.ActivePuzzleEntity
import ir.aamoza.wordgame.data.local.AudioPreferencesStore
import ir.aamoza.wordgame.data.local.CoinTransactionEntity
import ir.aamoza.wordgame.data.local.DailyCompletionEntity
import ir.aamoza.wordgame.data.local.LevelStarEntity
import ir.aamoza.wordgame.data.local.PlayerEntity
import ir.aamoza.wordgame.data.local.UsedNonceEntity
import ir.aamoza.wordgame.security.HmacIntegrityGuard
import ir.aamoza.wordgame.security.SealedInt
import ir.aamoza.wordgame.security.SessionManager
import ir.aamoza.wordgame.security.TrustedClockGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

sealed class HintExecutionResult {
    data class Shuffled(val snapshot: PlayerSnapshot) : HintExecutionResult()
    data class LetterRevealed(
        val answerIndex: Int,
        val letterIndex: Int,
        val letter: String,
        val snapshot: PlayerSnapshot,
    ) : HintExecutionResult()

    data class WordRevealed(
        val answerIndex: Int,
        val word: String,
        val snapshot: PlayerSnapshot,
    ) : HintExecutionResult()
}

data class LevelCompletionResult(
    val earnedCoins: Int,
    val stars: Int,
    val snapshot: PlayerSnapshot,
)

data class WeeklyRewardResult(
    val awardedCoins: Int,
    val dayNumber: Int,
    val snapshot: PlayerSnapshot,
)

class PlayerGameRepository(
    private val appContext: android.content.Context,
    db: AamozaDatabase,
    private val prefsStore: AudioPreferencesStore,
    private val levelRepository: LevelRepository,
    private val integrityGuard: HmacIntegrityGuard,
    private val clockGuard: TrustedClockGuard,
    private val sessionManager: SessionManager,
) {
    private var db: AamozaDatabase = db
    private var dao = db.playerDao()
    private val txMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private val sealedCoins = SealedInt(GameEconomyConstants.INITIAL_COINS)
    private val sealedUnlocked = SealedInt(1)

    suspend fun getTrustedDateKey(): String = withContext(Dispatchers.IO) {
        val anchor = prefsStore.getClockAnchor()
        val check = clockGuard.evaluateTrustedTime(anchor)
        prefsStore.saveClockAnchor(check.updatedAnchor)
        check.trustedUtcDateKey
    }

    suspend fun initializeOrLoadSnapshot(): PlayerSnapshot = txMutex.withLock {
        try {
            loadOrCreatePlayerInternal()
        } catch (first: Exception) {
            // Storage self-heal: a corrupted local database must never wedge the game.
            // Rebuild it once and retry; a second failure surfaces to the error screen.
            db = AamozaDatabase.resetInstance(appContext)
            dao = db.playerDao()
            loadOrCreatePlayerInternal()
        }
    }

    private suspend fun loadOrCreatePlayerInternal(): PlayerSnapshot = withContext(Dispatchers.IO) {
        sessionManager.getOrRenewSession()
        val today = getTrustedDateKey()
        var player = dao.getPlayerOnce()
        if (player == null) {
            player = createSignedDefaultPlayer()
            dao.upsertPlayer(player)
            recordTransaction(
                delta = player.coins,
                balanceAfter = player.coins,
                reason = "initial_balance",
                referenceId = "init",
                nowMs = System.currentTimeMillis(),
            )
        } else {
            // Recoverable integrity check: tampered/restored data is brought back to a
            // safe state instead of crashing or wiping the player's database.
            player = recoverPlayerIfTampered(player)
        }
        sealedCoins.set(player.coins)
        sealedUnlocked.set(player.unlockedLevel)
        toSnapshot(player, today)
    }

    suspend fun updatePlayerName(rawName: String): PlayerSnapshot = txMutex.withLock {
        withContext(Dispatchers.IO) {
            val cleaned = rawName.trim().replace(Regex("[<>/\"'`]"), "").take(24)
            require(cleaned.length >= 2) { "نام باید حداقل ۲ حرف باشد." }

            val today = getTrustedDateKey()
            val player = requireVerifiedPlayer()
            val updated = signPlayer(player.copy(playerName = cleaned, updatedAtMs = System.currentTimeMillis()))
            dao.upsertPlayer(updated)
            toSnapshot(updated, today)
        }
    }

    private fun buildPuzzleKey(levelId: Int, isDaily: Boolean, dailyDateKey: String): String =
        if (isDaily) "daily:$dailyDateKey" else "level:$levelId"

    suspend fun loadSavedPuzzleState(levelId: Int, isDaily: Boolean, dailyDateKey: String): ActivePuzzleProgress? =
        withContext(Dispatchers.IO) {
            val key = buildPuzzleKey(levelId, isDaily, dailyDateKey)
            val saved = dao.getActivePuzzle(key) ?: return@withContext null
            if (saved.levelId != levelId || saved.isDaily != isDaily) return@withContext null
            if (isDaily && saved.dailyDateKey != dailyDateKey) return@withContext null

            val payload = integrityGuard.buildActivePuzzlePayload(
                puzzleKey = saved.puzzleKey,
                levelId = saved.levelId,
                isDaily = saved.isDaily,
                dailyDateKey = saved.dailyDateKey,
                foundAnswersJson = saved.foundAnswersJson,
                foundBonusJson = saved.foundBonusJson,
                revealedLettersJson = saved.revealedLettersJson,
                hintsUsed = saved.hintsUsed,
                comboStreak = saved.comboStreak,
                bestCombo = saved.bestCombo,
            )
            if (!integrityGuard.verifyCanonical(payload, saved.integrityMac)) {
                dao.clearActivePuzzle(key)
                return@withContext null
            }

            val answers = runCatching { json.decodeFromString<List<String>>(saved.foundAnswersJson) }.getOrDefault(emptyList())
            val bonus = runCatching { json.decodeFromString<List<String>>(saved.foundBonusJson) }.getOrDefault(emptyList())
            val revealedRaw = runCatching { json.decodeFromString<Map<Int, List<Int>>>(saved.revealedLettersJson) }
                .getOrDefault(emptyMap())
            val revealed = revealedRaw.mapValues { (_, list) -> list.toSet() }

            ActivePuzzleProgress(
                levelId = saved.levelId,
                isDaily = saved.isDaily,
                dailyDateKey = saved.dailyDateKey,
                foundAnswers = answers,
                foundBonusWords = bonus,
                revealedLetters = revealed,
                hintsUsed = saved.hintsUsed.coerceAtLeast(0),
                comboStreak = saved.comboStreak.coerceAtLeast(0),
                bestCombo = saved.bestCombo.coerceAtLeast(0),
            )
        }

    suspend fun saveActivePuzzleState(progress: ActivePuzzleProgress) = withContext(Dispatchers.IO) {
        val key = buildPuzzleKey(progress.levelId, progress.isDaily, progress.dailyDateKey)
        val revealedSerializable = progress.revealedLetters.mapValues { (_, set) -> set.toList() }
        val answersJson = json.encodeToString(progress.foundAnswers)
        val bonusJson = json.encodeToString(progress.foundBonusWords)
        val revealedJson = json.encodeToString(revealedSerializable)
        val mac = integrityGuard.signCanonical(
            integrityGuard.buildActivePuzzlePayload(
                puzzleKey = key,
                levelId = progress.levelId,
                isDaily = progress.isDaily,
                dailyDateKey = progress.dailyDateKey,
                foundAnswersJson = answersJson,
                foundBonusJson = bonusJson,
                revealedLettersJson = revealedJson,
                hintsUsed = progress.hintsUsed,
                comboStreak = progress.comboStreak,
                bestCombo = progress.bestCombo,
            )
        )
        dao.saveActivePuzzle(
            ActivePuzzleEntity(
                puzzleKey = key,
                levelId = progress.levelId,
                isDaily = progress.isDaily,
                dailyDateKey = progress.dailyDateKey,
                foundAnswersJson = answersJson,
                foundBonusJson = bonusJson,
                revealedLettersJson = revealedJson,
                hintsUsed = progress.hintsUsed,
                comboStreak = progress.comboStreak,
                bestCombo = progress.bestCombo,
                integrityMac = mac,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun clearActivePuzzleState(levelId: Int, isDaily: Boolean, dailyDateKey: String) =
        withContext(Dispatchers.IO) {
            dao.clearActivePuzzle(buildPuzzleKey(levelId, isDaily, dailyDateKey))
        }

    suspend fun grantBonusWord(
        levelId: Int,
        word: String,
        isDaily: Boolean,
        dailyDateKey: String,
        @Suppress("UNUSED_PARAMETER") currentBonusCountInLevel: Int = 0,
    ): Pair<Int, PlayerSnapshot> = txMutex.withLock {
        withContext(Dispatchers.IO) {
            val today = getTrustedDateKey()
            val level = levelRepository.getLevel(levelId)
            val norm = PersianText.normalizePersian(word)
            val lexicon = levelRepository.getLexiconMap()

            val isRequired = level.answers.any { PersianText.normalizePersian(it) == norm }
            require(!isRequired && lexicon.containsKey(norm) && PersianText.canFormWord(norm, level.letters)) {
                "کلمه اضافی معتبر نیست."
            }

            val player = requireVerifiedPlayer()
            val bonusPrefix = "bonus:$levelId:$isDaily:$dailyDateKey:"
            val dbBonusCount = dao.countNoncesByPrefix("bonus", "$bonusPrefix%")
            if (dbBonusCount >= GameEconomyConstants.MAX_BONUS_WORDS_PER_LEVEL) {
                return@withContext 0 to toSnapshot(player, today)
            }

            val bonusNonce = "$bonusPrefix$norm"
            if (dao.isNonceUsed(bonusNonce)) {
                return@withContext 0 to toSnapshot(player, today)
            }

            val reward = GameEconomyConstants.BONUS_WORD_COINS
            val now = System.currentTimeMillis()
            val updated = db.withTransaction {
                dao.insertNonce(UsedNonceEntity(bonusNonce, "bonus", now))
                val nextCoins = Math.addExact(sealedCoins.get(), reward)
                val next = signPlayer(
                    player.copy(
                        coins = nextCoins,
                        totalBonusFound = Math.addExact(player.totalBonusFound, 1),
                        updatedAtMs = now,
                    )
                )
                dao.upsertPlayer(next)
                recordTransaction(reward, nextCoins, "bonus_word", bonusNonce, now)
                next
            }
            sealedCoins.set(updated.coins)
            reward to toSnapshot(updated, today)
        }
    }

    suspend fun useHint(
        hintType: HintType,
        levelId: Int,
        foundAnswers: List<String>,
        revealedIndices: Map<Int, Set<Int>>,
        isDaily: Boolean,
        dailyDateKey: String,
    ): HintExecutionResult = txMutex.withLock {
        withContext(Dispatchers.IO) {
            val today = getTrustedDateKey()
            val player = requireVerifiedPlayer()
            val currentCoins = sealedCoins.get()
            require(currentCoins >= hintType.cost) { "سکه کافی ندارید." }

            val level = levelRepository.getLevel(levelId)
            val foundSet = foundAnswers.map { PersianText.normalizePersian(it) }.toSet()

            if (hintType == HintType.SHUFFLE) {
                val now = System.currentTimeMillis()
                val nextCoins = currentCoins - hintType.cost
                val updated = db.withTransaction {
                    val next = signPlayer(player.copy(coins = nextCoins, updatedAtMs = now))
                    dao.upsertPlayer(next)
                    recordTransaction(-hintType.cost, nextCoins, "hint_shuffle", level.id.toString(), now)
                    next
                }
                sealedCoins.set(updated.coins)
                return@withContext HintExecutionResult.Shuffled(toSnapshot(updated, today))
            }

            val unsolved = level.answers.mapIndexedNotNull { idx, ans ->
                if (!foundSet.contains(PersianText.normalizePersian(ans))) idx to ans else null
            }
            require(unsolved.isNotEmpty()) { "همه کلمات پیدا شده‌اند." }

            if (hintType == HintType.WORD) {
                val (targetIdx, targetWord) = unsolved.first()
                val now = System.currentTimeMillis()
                val nextCoins = currentCoins - hintType.cost
                val updated = db.withTransaction {
                    val next = signPlayer(player.copy(coins = nextCoins, updatedAtMs = now))
                    dao.upsertPlayer(next)
                    recordTransaction(-hintType.cost, nextCoins, "hint_word", "${level.id}:$targetIdx", now)
                    next
                }
                sealedCoins.set(updated.coins)
                return@withContext HintExecutionResult.WordRevealed(
                    answerIndex = targetIdx,
                    word = targetWord,
                    snapshot = toSnapshot(updated, today),
                )
            }

            for ((ansIdx, ansWord) in unsolved) {
                val letters = PersianText.splitPersianLetters(ansWord)
                val alreadyRevealed = revealedIndices[ansIdx].orEmpty()
                val pos = letters.indices.firstOrNull { !alreadyRevealed.contains(it) }
                if (pos != null) {
                    val now = System.currentTimeMillis()
                    val nextCoins = currentCoins - hintType.cost
                    val updated = db.withTransaction {
                        val next = signPlayer(player.copy(coins = nextCoins, updatedAtMs = now))
                        dao.upsertPlayer(next)
                        recordTransaction(-hintType.cost, nextCoins, "hint_letter", "${level.id}:$ansIdx:$pos", now)
                        next
                    }
                    sealedCoins.set(updated.coins)
                    return@withContext HintExecutionResult.LetterRevealed(
                        answerIndex = ansIdx,
                        letterIndex = pos,
                        letter = letters[pos],
                        snapshot = toSnapshot(updated, today),
                    )
                }
            }

            throw IllegalStateException("حرف پنهانی برای نمایش باقی نمانده است.")
        }
    }

    suspend fun completeLevel(
        levelId: Int,
        foundAnswers: List<String>,
        hintsUsed: Int,
        isDaily: Boolean,
        dailyDateKey: String,
        completionNonce: String = UUID.randomUUID().toString(),
    ): LevelCompletionResult = txMutex.withLock {
        withContext(Dispatchers.IO) {
            val today = getTrustedDateKey()
            val player = requireVerifiedPlayer()

            if (!isDaily) {
                require(levelId <= sealedUnlocked.get()) { "امکان ثبت مرحله قفل‌شده وجود ندارد." }
            }

            val nonceKey = "lvl:${if (isDaily) "d:$dailyDateKey" else levelId}:$completionNonce"
            require(!dao.isNonceUsed(nonceKey)) { "درخواست تکراری شناسایی شد." }

            val level = levelRepository.getLevel(levelId)
            val submittedNorm = foundAnswers.map { PersianText.normalizePersian(it) }.toSet()
            val allMatched = level.answers.all { submittedNorm.contains(PersianText.normalizePersian(it)) }
            require(allMatched) { "تمام واژه‌های مرحله هنوز پیدا نشده‌اند." }

            val stars = when {
                hintsUsed <= 0 -> 3
                hintsUsed == 1 -> 2
                else -> 1
            }

            val now = System.currentTimeMillis()
            var earnedCoins = 0

            val updatedPlayer = db.withTransaction {
                dao.insertNonce(UsedNonceEntity(nonceKey, "level", now))

                var nextUnlocked = player.unlockedLevel
                if (isDaily) {
                    val dailyFirstNonce = "daily_first:$dailyDateKey"
                    val alreadyDone = dao.isDailyCompleted(dailyDateKey) || dao.isNonceUsed(dailyFirstNonce)
                    if (!alreadyDone) {
                        dao.insertNonce(UsedNonceEntity(dailyFirstNonce, "daily_first", now))
                        val dailyMac = integrityGuard.signCanonical(
                            integrityGuard.buildDailyCompletionPayload(dailyDateKey, now)
                        )
                        dao.insertDailyCompletion(DailyCompletionEntity(dailyDateKey, now, dailyMac))
                        earnedCoins = level.rewardCoins
                    } else {
                        earnedCoins = GameEconomyConstants.REPLAY_LEVEL_COINS
                    }
                } else {
                    val firstClearNonce = "first_clear:$levelId"
                    val existingStar = dao.getLevelStar(levelId)
                    val prev = existingStar?.stars ?: 0
                    val isFirstClear = prev == 0 && !dao.isNonceUsed(firstClearNonce)
                    if (isFirstClear) {
                        dao.insertNonce(UsedNonceEntity(firstClearNonce, "first_clear", now))
                    }
                    val bestStar = maxOf(prev, stars).coerceIn(1, 3)
                    val starMac = integrityGuard.signCanonical(integrityGuard.buildLevelStarPayload(levelId, bestStar))
                    dao.upsertLevelStar(LevelStarEntity(levelId, bestStar, starMac, now))
                    if (levelId == player.unlockedLevel && player.unlockedLevel < GameEconomyConstants.TOTAL_LEVELS) {
                        nextUnlocked = player.unlockedLevel + 1
                    }
                    earnedCoins = if (isFirstClear) level.rewardCoins else GameEconomyConstants.REPLAY_LEVEL_COINS
                }

                val nextCoins = Math.addExact(sealedCoins.get(), earnedCoins)
                val next = signPlayer(
                    player.copy(
                        coins = nextCoins,
                        unlockedLevel = nextUnlocked,
                        totalWordsFound = Math.addExact(player.totalWordsFound, level.answers.size),
                        updatedAtMs = now,
                    )
                )
                dao.upsertPlayer(next)
                dao.clearActivePuzzle(buildPuzzleKey(levelId, isDaily, dailyDateKey))
                recordTransaction(
                    delta = earnedCoins,
                    balanceAfter = nextCoins,
                    reason = if (isDaily) "daily_complete" else "level_complete",
                    referenceId = if (isDaily) dailyDateKey else levelId.toString(),
                    nowMs = now,
                )
                next
            }

            sealedCoins.set(updatedPlayer.coins)
            sealedUnlocked.set(updatedPlayer.unlockedLevel)

            LevelCompletionResult(
                earnedCoins = earnedCoins,
                stars = stars,
                snapshot = toSnapshot(updatedPlayer, today),
            )
        }
    }

    suspend fun claimWeeklyReward(): WeeklyRewardResult = txMutex.withLock {
        withContext(Dispatchers.IO) {
            val anchor = prefsStore.getClockAnchor()
            val clockCheck = clockGuard.evaluateTrustedTime(anchor)
            prefsStore.saveClockAnchor(clockCheck.updatedAnchor)
            val today = clockCheck.trustedUtcDateKey

            val player = requireVerifiedPlayer()
            require(player.lastWeeklyClaimDate != today) {
                "پاداش امروز قبلاً دریافت شده است."
            }

            val dayIdx = player.weeklyDay % 7
            val reward = GameEconomyConstants.WEEKLY_REWARDS[dayIdx]
            val nextDay = dayIdx + 1
            val now = System.currentTimeMillis()

            val updated = db.withTransaction {
                val nextCoins = Math.addExact(sealedCoins.get(), reward)
                val next = signPlayer(
                    player.copy(
                        coins = nextCoins,
                        weeklyDay = nextDay,
                        lastWeeklyClaimDate = today,
                        updatedAtMs = now,
                    )
                )
                dao.upsertPlayer(next)
                recordTransaction(reward, nextCoins, "weekly_reward", "$today:$nextDay", now)
                next
            }
            sealedCoins.set(updated.coins)
            WeeklyRewardResult(reward, nextDay, toSnapshot(updated, today))
        }
    }

    suspend fun creditVerifiedCoins(
        amount: Int,
        reason: String,
        uniqueNonce: String,
        scope: String,
        incrementAdCountForDate: String? = null,
        maxDailyAds: Int = GameEconomyConstants.DEFAULT_DAILY_AD_LIMIT,
    ): PlayerSnapshot = txMutex.withLock {
        withContext(Dispatchers.IO) {
            require(amount in 1..10_000) { "مقدار سکه نامعتبر است." }
            val today = getTrustedDateKey()
            val player = requireVerifiedPlayer()

            require(!dao.isNonceUsed(uniqueNonce)) {
                "این جایزه یا رسید قبلاً ثبت شده است."
            }

            var nextAdsDate = player.adsClaimedDate
            var nextAdsCount = player.adsClaimedCount
            if (incrementAdCountForDate != null) {
                val countToday = if (player.adsClaimedDate == today) player.adsClaimedCount else 0
                require(countToday < maxDailyAds) {
                    "سقف دریافت سکه تبلیغ امروز پر شده است."
                }
                nextAdsDate = today
                nextAdsCount = countToday + 1
            }

            val now = System.currentTimeMillis()
            val updated = db.withTransaction {
                dao.insertNonce(UsedNonceEntity(uniqueNonce, scope, now))
                val nextCoins = Math.addExact(sealedCoins.get(), amount)
                val next = signPlayer(
                    player.copy(
                        coins = nextCoins,
                        adsClaimedDate = nextAdsDate,
                        adsClaimedCount = nextAdsCount,
                        updatedAtMs = now,
                    )
                )
                dao.upsertPlayer(next)
                recordTransaction(amount, nextCoins, reason, uniqueNonce, now)
                next
            }
            sealedCoins.set(updated.coins)
            toSnapshot(updated, today)
        }
    }

    suspend fun getRemainingAdsToday(dailyLimit: Int = GameEconomyConstants.DEFAULT_DAILY_AD_LIMIT): Int =
        withContext(Dispatchers.IO) {
            val today = getTrustedDateKey()
            val player = requireVerifiedPlayer()
            val used = if (player.adsClaimedDate == today) player.adsClaimedCount else 0
            (dailyLimit - used).coerceAtLeast(0)
        }

    private suspend fun requireVerifiedPlayer(): PlayerEntity {
        val player = dao.getPlayerOnce() ?: createSignedDefaultPlayer().also { dao.upsertPlayer(it) }
        return recoverPlayerIfTampered(player)
    }

    /**
     * Recoverable integrity gate. On any discrepancy (HMAC mismatch from local DB
     * editing or a cross-device backup restore, or impossible values) the player is
     * moved back to a SAFE state instead of throwing:
     *  - plausible level progress is kept, so a healthy user recovering a backup
     *    does not lose their whole save;
     *  - the coin balance is reset to [GameEconomyConstants.INITIAL_COINS], so a
     *    forger gains nothing from editing coins in the database;
     *  - the state is re-signed and a `tamper_recovery` ledger entry is recorded.
     * The game keeps running; nothing is wiped and no legitimate user is locked out.
     */
    private suspend fun recoverPlayerIfTampered(player: PlayerEntity): PlayerEntity {
        val payload = integrityGuard.buildPlayerLedgerPayload(
            playerName = player.playerName,
            coins = player.coins,
            unlockedLevel = player.unlockedLevel,
            totalWordsFound = player.totalWordsFound,
            totalBonusFound = player.totalBonusFound,
            weeklyDay = player.weeklyDay,
            lastWeeklyClaimDate = player.lastWeeklyClaimDate,
            adsClaimedDate = player.adsClaimedDate,
            adsClaimedCount = player.adsClaimedCount,
        )
        val macValid = integrityGuard.verifyCanonical(payload, player.integrityMac)
        val valuesPlausible = player.coins >= 0 && player.unlockedLevel in 1..GameEconomyConstants.TOTAL_LEVELS
        if (macValid && valuesPlausible) return player

        val now = System.currentTimeMillis()
        val safeCoins = GameEconomyConstants.INITIAL_COINS
        val safeLevel = if (valuesPlausible) player.unlockedLevel else 1
        val delta = safeCoins - player.coins
        val recovered = signPlayer(
            player.copy(
                coins = safeCoins,
                unlockedLevel = safeLevel,
                updatedAtMs = now,
            )
        )
        db.withTransaction {
            dao.upsertPlayer(recovered)
            recordTransaction(delta, safeCoins, "tamper_recovery", "integrity_$now", now)
        }
        sealedCoins.set(safeCoins)
        return recovered
    }

    private fun signPlayer(player: PlayerEntity): PlayerEntity {
        val payload = integrityGuard.buildPlayerLedgerPayload(
            playerName = player.playerName,
            coins = player.coins,
            unlockedLevel = player.unlockedLevel,
            totalWordsFound = player.totalWordsFound,
            totalBonusFound = player.totalBonusFound,
            weeklyDay = player.weeklyDay,
            lastWeeklyClaimDate = player.lastWeeklyClaimDate,
            adsClaimedDate = player.adsClaimedDate,
            adsClaimedCount = player.adsClaimedCount,
        )
        return player.copy(integrityMac = integrityGuard.signCanonical(payload))
    }

    private fun createSignedDefaultPlayer(): PlayerEntity {
        return signPlayer(
            PlayerEntity(
                id = 1,
                playerName = "ماجراجو",
                coins = GameEconomyConstants.INITIAL_COINS,
                unlockedLevel = 1,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    private suspend fun recordTransaction(
        delta: Int,
        balanceAfter: Int,
        reason: String,
        referenceId: String,
        nowMs: Long,
    ) {
        val payload = "tx|v1|$delta|$balanceAfter|$reason|$referenceId|$nowMs"
        dao.insertTransaction(
            CoinTransactionEntity(
                delta = delta,
                balanceAfter = balanceAfter,
                reason = reason,
                referenceId = referenceId,
                createdAtMs = nowMs,
                signatureMac = integrityGuard.signCanonical(payload),
            )
        )
    }

    private suspend fun toSnapshot(player: PlayerEntity, today: String): PlayerSnapshot {
        val stars = dao.getAllLevelStarsOnce().associate { it.levelId to it.stars }
        val dailyDone = dao.getCompletedDailyDatesOnce().toSet()
        val adsUsedToday = if (player.adsClaimedDate == today) player.adsClaimedCount else 0
        return PlayerSnapshot(
            playerName = player.playerName,
            coins = player.coins,
            unlockedLevel = player.unlockedLevel,
            levelStars = stars,
            totalWordsFound = player.totalWordsFound,
            totalBonusFound = player.totalBonusFound,
            dailyChallengesCompleted = dailyDone,
            weeklyDay = player.weeklyDay,
            lastWeeklyClaimDate = player.lastWeeklyClaimDate,
            adsRemainingToday = (GameEconomyConstants.DEFAULT_DAILY_AD_LIMIT - adsUsedToday).coerceAtLeast(0),
        )
    }
}
