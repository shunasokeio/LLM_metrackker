package research.llmtiming.android.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import research.llmtiming.android.study.StudyDao
import research.llmtiming.android.study.StudyEventEntity

@Database(
    entities = [EventEntity::class, StudyEventEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
    abstract fun studyDao(): StudyDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "llm_timing.db"
            ).fallbackToDestructiveMigration().build()
    }
}
