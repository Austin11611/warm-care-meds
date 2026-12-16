package com.warmcare.meds.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CareConfigEntity::class,
        DailyCareEntity::class,
        BackupSnapshotEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WarmCareDatabase : RoomDatabase() {
    abstract fun careDao(): CareDao

    companion object {
        @Volatile
        private var INSTANCE: WarmCareDatabase? = null

        fun getInstance(context: Context): WarmCareDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WarmCareDatabase::class.java,
                    "warm_care_meds.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
