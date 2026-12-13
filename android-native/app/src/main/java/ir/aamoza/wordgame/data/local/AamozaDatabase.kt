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

        private const val DB_NAME = "aamoza_native_v1.db"

        fun getInstance(context: Context): AamozaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AamozaDatabase::class.java,
                    DB_NAME,
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }

        /**
         * Last-resort storage self-heal: closes the corrupted database, deletes
         * its files and reopens fresh, so a broken local store can never wedge
         * game startup. Progress is lost in that scenario; playability is kept.
         */
        fun resetInstance(context: Context): AamozaDatabase {
            synchronized(this) {
                try {
                    instance?.close()
                } catch (ignored: Exception) {
                }
                val parent = context.getDatabasePath(DB_NAME).parentFile
                if (parent != null) {
                    listOf(DB_NAME, "$DB_NAME-wal", "$DB_NAME-shm", "$DB_NAME-journal").forEach { name ->
                        java.io.File(parent, name).delete()
                    }
                }
                instance = null
                return getInstance(context)
            }
        }
    }
}
