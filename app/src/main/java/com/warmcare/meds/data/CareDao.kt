package com.warmcare.meds.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CareDao {
    @Query("SELECT * FROM care_config WHERE id = 1")
    fun observeConfig(): Flow<CareConfigEntity?>

    @Query("SELECT * FROM care_config WHERE id = 1")
    suspend fun getConfigOnce(): CareConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: CareConfigEntity)

    @Query("SELECT * FROM daily_care_records ORDER BY dateKey ASC")
    fun observeAllRecords(): Flow<List<DailyCareEntity>>

    @Query("SELECT * FROM daily_care_records ORDER BY dateKey ASC")
    suspend fun getAllRecordsOnce(): List<DailyCareEntity>

    @Query("SELECT * FROM daily_care_records WHERE dateKey = :dateKey")
    suspend fun getRecordByDate(dateKey: String): DailyCareEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: DailyCareEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<DailyCareEntity>)

    @Query("DELETE FROM daily_care_records")
    suspend fun clearAllRecords()

    @Query("SELECT * FROM backup_snapshots ORDER BY timestamp DESC LIMIT 25")
    fun observeSnapshots(): Flow<List<BackupSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: BackupSnapshotEntity): Long

    @Query("DELETE FROM backup_snapshots WHERE id NOT IN (SELECT id FROM backup_snapshots ORDER BY timestamp DESC LIMIT 25)")
    suspend fun pruneSnapshots()
}
