package com.warmcare.meds.data

import com.warmcare.meds.domain.BackupJsonCodec
import com.warmcare.meds.domain.ParsedBackupPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CareRepository(private val dao: CareDao) {

    val configFlow: Flow<CareConfigEntity> = dao.observeConfig().map {
        it ?: CareConstants.defaultCalibratedConfig()
    }

    val recordsFlow: Flow<List<DailyCareEntity>> = dao.observeAllRecords()

    val snapshotsFlow: Flow<List<BackupSnapshotEntity>> = dao.observeSnapshots()

    suspend fun ensureInitialized() {
        val existingConfig = dao.getConfigOnce()
        if (existingConfig == null) {
            val defaultConfig = CareConstants.defaultCalibratedConfig()
            val defaultRecords = CareConstants.defaultCalibratedRecords()
            dao.upsertConfig(defaultConfig)
            dao.upsertRecords(defaultRecords)
            saveSnapshot("初始默认校准预设", defaultConfig, defaultRecords)
        }
    }

    suspend fun getConfigOnce(): CareConfigEntity {
        return dao.getConfigOnce() ?: CareConstants.defaultCalibratedConfig()
    }

    suspend fun getAllRecordsOnce(): List<DailyCareEntity> = dao.getAllRecordsOnce()

    suspend fun updateConfig(reason: String, transform: (CareConfigEntity) -> CareConfigEntity): CareConfigEntity {
        val current = getConfigOnce()
        val updated = transform(current).copy(id = 1, updatedAt = System.currentTimeMillis())
        dao.upsertConfig(updated)
        saveSnapshot(reason, updated, dao.getAllRecordsOnce())
        return updated
    }

    suspend fun updateDayRecord(
        dateKey: String,
        reason: String,
        transform: (DailyCareEntity) -> DailyCareEntity
    ): DailyCareEntity {
        val current = dao.getRecordByDate(dateKey) ?: DailyCareEntity(dateKey = dateKey)
        val updated = transform(current).copy(dateKey = dateKey)
        dao.upsertRecord(updated)
        val cfg = getConfigOnce().copy(updatedAt = System.currentTimeMillis())
        dao.upsertConfig(cfg)
        saveSnapshot(reason, cfg, dao.getAllRecordsOnce())
        return updated
    }

    suspend fun saveFullDayRecord(record: DailyCareEntity, reason: String) {
        dao.upsertRecord(record)
        val cfg = getConfigOnce().copy(updatedAt = System.currentTimeMillis())
        dao.upsertConfig(cfg)
        saveSnapshot(reason, cfg, dao.getAllRecordsOnce())
    }

    suspend fun importBackup(payload: ParsedBackupPayload, mergeMode: Boolean) {
        // First capture a safety snapshot of current data before modifying anything
        val currentCfg = getConfigOnce()
        val currentRecords = dao.getAllRecordsOnce()
        saveSnapshot("导入前自动安全备份", currentCfg, currentRecords)

        if (mergeMode) {
            val mergedRecords = BackupJsonCodec.mergeRecords(
                existing = currentRecords.associateBy { it.dateKey },
                incoming = payload.records
            )
            val mergedConfig = payload.config.copy(
                id = 1,
                remindersEnabled = currentCfg.remindersEnabled,
                etoposideReminderEnabled = currentCfg.etoposideReminderEnabled,
                fentanylReminderEnabled = currentCfg.fentanylReminderEnabled,
                followUpReminderEnabled = currentCfg.followUpReminderEnabled,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertConfig(mergedConfig)
            dao.upsertRecords(mergedRecords)
            saveSnapshot("智能合并导入 (${payload.sourceFormatLabel})", mergedConfig, mergedRecords)
        } else {
            val restoredConfig = payload.config.copy(
                id = 1,
                remindersEnabled = currentCfg.remindersEnabled,
                etoposideReminderEnabled = currentCfg.etoposideReminderEnabled,
                fentanylReminderEnabled = currentCfg.fentanylReminderEnabled,
                followUpReminderEnabled = currentCfg.followUpReminderEnabled,
                updatedAt = System.currentTimeMillis()
            )
            dao.clearAllRecords()
            dao.upsertConfig(restoredConfig)
            dao.upsertRecords(payload.records)
            saveSnapshot("完整覆盖导入 (${payload.sourceFormatLabel})", restoredConfig, payload.records)
        }
    }

    suspend fun restoreFromSnapshot(snapshot: BackupSnapshotEntity): Result<Unit> {
        val currentCfg = getConfigOnce()
        val parsed = BackupJsonCodec.parseFromRawText(snapshot.payloadJson, currentCfg)
        return parsed.map { payload ->
            saveSnapshot("时光机回退前留存", currentCfg, dao.getAllRecordsOnce())
            dao.clearAllRecords()
            dao.upsertConfig(payload.config.copy(id = 1, updatedAt = System.currentTimeMillis()))
            dao.upsertRecords(payload.records)
            saveSnapshot("回退至：${snapshot.reason}", payload.config, payload.records)
        }
    }

    suspend fun exportCurrentJson(): String {
        val cfg = getConfigOnce()
        val records = dao.getAllRecordsOnce()
        return BackupJsonCodec.exportToJson(cfg, records)
    }

    private suspend fun saveSnapshot(
        reason: String,
        config: CareConfigEntity,
        records: List<DailyCareEntity>
    ) {
        val json = BackupJsonCodec.exportToJson(config, records)
        dao.insertSnapshot(
            BackupSnapshotEntity(
                timestamp = System.currentTimeMillis(),
                reason = reason,
                payloadJson = json
            )
        )
        dao.pruneSnapshots()
    }
}
