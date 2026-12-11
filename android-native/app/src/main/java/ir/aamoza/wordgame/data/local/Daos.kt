package ir.aamoza.wordgame.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getPlayerOnce(): PlayerEntity?

    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observePlayer(): Flow<PlayerEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerEntity)

    @Query("SELECT * FROM level_stars")
    suspend fun getAllLevelStarsOnce(): List<LevelStarEntity>

    @Query("SELECT * FROM level_stars WHERE levelId = :levelId")
    suspend fun getLevelStar(levelId: Int): LevelStarEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLevelStar(star: LevelStarEntity)

    @Query("SELECT dateKey FROM daily_completions")
    suspend fun getCompletedDailyDatesOnce(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM daily_completions WHERE dateKey = :dateKey)")
    suspend fun isDailyCompleted(dateKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDailyCompletion(entity: DailyCompletionEntity)

    @Query("SELECT * FROM active_puzzle_state WHERE puzzleKey = :puzzleKey")
    suspend fun getActivePuzzle(puzzleKey: String): ActivePuzzleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveActivePuzzle(entity: ActivePuzzleEntity)

    @Query("DELETE FROM active_puzzle_state WHERE puzzleKey = :puzzleKey")
    suspend fun clearActivePuzzle(puzzleKey: String)

    @Query("SELECT EXISTS(SELECT 1 FROM used_nonces WHERE nonce = :nonce)")
    suspend fun isNonceUsed(nonce: String): Boolean

    @Query("SELECT COUNT(*) FROM used_nonces WHERE scope = :scope AND nonce LIKE :prefix")
    suspend fun countNoncesByPrefix(scope: String, prefix: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertNonce(entity: UsedNonceEntity)

    @Insert
    suspend fun insertTransaction(tx: CoinTransactionEntity)
}
