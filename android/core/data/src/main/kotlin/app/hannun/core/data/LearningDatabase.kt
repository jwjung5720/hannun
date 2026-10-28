package app.hannun.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.sync.Mutex

@Database(
    entities = [
        ProgressEntity::class, SessionEntity::class, EventEntity::class,
        ChallengeSessionEntity::class, ChallengeAttemptEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class LearningDatabase : RoomDatabase() {
    internal val writeMutex = Mutex()

    abstract fun learningDao(): LearningDao

    abstract fun challengeDao(): ChallengeDao

    companion object {
        val MIGRATION_3_4: Migration =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    dropCustomIndices(db)
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS challenge_session (session_id TEXT NOT NULL PRIMARY KEY, " +
                            "catalog_version TEXT NOT NULL, " +
                            "lesson_id TEXT NOT NULL, activity_ids TEXT NOT NULL, cursor INTEGER NOT NULL, started_at INTEGER NOT NULL)",
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS challenge_attempt (attempt_id TEXT NOT NULL PRIMARY KEY, session_id TEXT NOT NULL, " +
                            "activity_id TEXT NOT NULL, choice_id TEXT, correct INTEGER, answered_at INTEGER NOT NULL, " +
                            "FOREIGN KEY(session_id) REFERENCES challenge_session(session_id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                    )
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS ux_challenge_response ON challenge_attempt(session_id, activity_id)")
                }
            }
        val MIGRATION_1_2: Migration =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    dropCustomIndices(db)
                    db.execSQL("ALTER TABLE session ADD COLUMN undoable_event_id TEXT")
                }
            }
        val MIGRATION_2_3: Migration =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    dropCustomIndices(db)
                    db.execSQL("ALTER TABLE rating_event ADD COLUMN saved_order INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("UPDATE rating_event SET saved_order = rowid")
                }
            }

        fun open(
            context: Context,
            name: String? = "learning.db",
        ): LearningDatabase {
            val builder =
                if (name == null) {
                    Room.inMemoryDatabaseBuilder(context.applicationContext, LearningDatabase::class.java)
                } else {
                    Room.databaseBuilder(context.applicationContext, LearningDatabase::class.java, name)
                }
            return builder
                .openHelperFactory(PreservingOpenHelperFactory())
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) = createIndices(db)

                        override fun onOpen(db: SupportSQLiteDatabase) = createIndices(db)
                    },
                ).build()
        }

        private fun createIndices(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS ux_rating_active ON rating_event(session_id, card_id) WHERE undone_at IS NULL")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS ux_session_open ON session((1)) WHERE status IN ('ACTIVE', 'RESULT_PENDING')")
        }

        // Room validates only declared indices. Callback indices are restored after validation onOpen.
        private fun dropCustomIndices(db: SupportSQLiteDatabase) {
            db.execSQL("DROP INDEX IF EXISTS ux_rating_active")
            db.execSQL("DROP INDEX IF EXISTS ux_session_open")
        }
    }
}
