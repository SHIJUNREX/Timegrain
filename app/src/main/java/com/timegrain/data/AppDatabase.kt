package com.timegrain.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Category::class, Session::class, SleepRecord::class],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun sessionDao(): SessionDao
    abstract fun sleepDao(): SleepDao

    companion object {
        /** 1 → 2：记录增加暂停时长字段 */
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN pauseMillis INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 2 → 3：给高频查询字段加索引，数据量大了不卡 */
        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_startMillis ON sessions(startMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_categoryId ON sessions(categoryId)")
            }
        }

        /** 3 → 4：睡眠记录单独一张表，不碰学习记录 */
        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS sleep_records (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "bedMillis INTEGER NOT NULL, " +
                        "wakeMillis INTEGER NOT NULL, " +
                        "durationMillis INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_sleep_records_wakeMillis ON sleep_records(wakeMillis)"
                )
            }
        }

        /** 4 → 5：睡眠记录增加「躺床上没睡着」的时长，用来把入睡时间算准 */
        private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sleep_records ADD COLUMN restMillis INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 5 → 6：计时结束可以补记状态和备注 */
        private val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN energy INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sessions ADD COLUMN task TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 6 → 7：睡眠记录增加起床自评（0 = 没评） */
        private val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sleep_records ADD COLUMN quality INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "timegrain.db"
                ).addMigrations(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                    MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7
                )
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
