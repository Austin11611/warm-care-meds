package com.warmcare.meds.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CareConfigEntity::class,
        DailyCareEntity::class,
        LabMetricEntity::class,
        BackupSnapshotEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class WarmCareDatabase : RoomDatabase() {
    abstract fun careDao(): CareDao

    companion object {
        @Volatile
        private var INSTANCE: WarmCareDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE daily_care_records ADD COLUMN etoposideSkipped INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE daily_care_records ADD COLUMN etoposideSkipReason TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS lab_metric_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        dateKey TEXT NOT NULL,
                        metricName TEXT NOT NULL,
                        value REAL,
                        notApplicable INTEGER NOT NULL DEFAULT 0,
                        unit TEXT NOT NULL DEFAULT '',
                        refLow REAL,
                        refHigh REAL,
                        flag TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_lab_metric_entries_dateKey_metricName ON lab_metric_entries (dateKey, metricName)"
                )

                // Backfill existing structured WBC / ANC / PLT / HGB values into lab_metric_entries
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO lab_metric_entries (dateKey, metricName, value, notApplicable, unit, refLow, refHigh, flag)
                    SELECT dateKey, '白细胞 (WBC)', wbc, 0, '×10⁹/L', 3.5, 9.5, ''
                    FROM daily_care_records WHERE wbc IS NOT NULL
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO lab_metric_entries (dateKey, metricName, value, notApplicable, unit, refLow, refHigh, flag)
                    SELECT dateKey, '中性粒细胞 (ANC)', anc, 0, '×10⁹/L', 1.8, 6.3, ''
                    FROM daily_care_records WHERE anc IS NOT NULL
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO lab_metric_entries (dateKey, metricName, value, notApplicable, unit, refLow, refHigh, flag)
                    SELECT dateKey, '血小板 (PLT)', plt, 0, '×10⁹/L', 125.0, 350.0, ''
                    FROM daily_care_records WHERE plt IS NOT NULL
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO lab_metric_entries (dateKey, metricName, value, notApplicable, unit, refLow, refHigh, flag)
                    SELECT dateKey, '血红蛋白 (HGB)', hgb, 0, 'g/L', 115.0, 150.0, ''
                    FROM daily_care_records WHERE hgb IS NOT NULL
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE lab_metric_entries ADD COLUMN refText TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE lab_metric_entries ADD COLUMN refFromReport INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    UPDATE lab_metric_entries
                    SET refText = refLow || '-' || refHigh
                    WHERE refLow IS NOT NULL AND refHigh IS NOT NULL AND refLow <= refHigh AND refText = ''
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE daily_care_records ADD COLUMN extraPatchesJson TEXT NOT NULL DEFAULT '[]'"
                )
            }
        }

        fun getInstance(context: Context): WarmCareDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WarmCareDatabase::class.java,
                    "warm_care_meds.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
