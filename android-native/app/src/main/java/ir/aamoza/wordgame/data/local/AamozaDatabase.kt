package ir.aamoza.wordgame.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlayerEntity::class,
        LevelStarEntity::class,
        DailyCompletionEntity::class,
        ActivePuzzleEntity::class,
        UsedNonceEntity::class,
        CoinTransactionEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AamozaDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao

    companion object {
        @Volatile
        private var instance: AamozaDatabase? = null

        fun getInstance(context: Context): AamozaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AamozaDatabase::class.java,
                    "aamoza_native_v1.db",
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
