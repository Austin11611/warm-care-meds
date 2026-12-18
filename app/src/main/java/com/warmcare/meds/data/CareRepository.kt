package com.warmcare.meds.data

import com.warmcare.meds.domain.BackupJsonCodec
import com.warmcare.meds.domain.ParsedBackupPayload
import com.warmcare.meds.domain.ParsedLabMetricDraft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CareRepository(private val dao: CareDao) {

    val configFlow: Flow<CareConfigEntity> = dao.observeConfig().map {
        it ?: CareConstants.defaultCalibratedConfig()
    }

    val recordsFlow: Flow<List<DailyCareEntity>> = dao.observeAllRecords()

    val labMetricsFlow: Flow<List<LabMetricEntity>> = dao.observeAllLabMetrics()

    val snapshotsFlow: Flow<List<BackupSnapshotEntity>> = dao.observeSnapshots()

    suspend fun ensureInitialized() {
        val existingConfig = dao.getConfigOnce()
        if (existingConfig == null) {
            val defaultConfig = CareConstants.defaultCalibratedConfig()
            val defaultRecords = CareConstants.defaultCalibratedRecords()
            dao.upsertConfig(defaultConfig)
            dao.upsertRecords(defaultRecords)
            saveSnapshot("初始默认校准预设", defaultConfig, defaultRecords, emptyList())
        }
    }

    suspend fun getConfigOnce(): CareConfigEntity {
        return dao.getConfigOnce() ?: CareConstants.defaultCalibratedConfig()
    }

    suspend fun getAllRecordsOnce(): List<DailyCareEntity> = dao.getAllRecordsOnce()

    suspend fun getAllLabMetricsOnce(): List<LabMetricEntity> = dao.getAllLabMetricsOnce()

    suspend fun updateConfig(reason: String, transform: (CareConfigEntity) -> CareConfigEntity): CareConfigEntity {
        val current = getConfigOnce()
        val updated = transform(current).copy(id = 1, updatedAt = System.currentTimeMillis())
        dao.upsertConfig(updated)
        saveSnapshot(reason, updated, dao.getAllRecordsOnce(), dao.getAllLabMetricsOnce())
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
        saveSnapshot(reason, cfg, dao.getAllRecordsOnce(), dao.getAllLabMetricsOnce())
        return updated
    }

    suspend fun markDatesSkipped(dateKeys: List<String>, skipReason: String) {
        if (dateKeys.isEmpty()) return
        dateKeys.forEach { dk ->
            val current = dao.getRecordByDate(dk) ?: DailyCareEntity(dateKey = dk)
            if (current.capsuleCount == 0) {
                dao.upsertRecord(
                    current.copy(
                        etoposideSkipped = true,
                        etoposideSkipReason = skipReason.ifBlank { current.etoposideSkipReason }
                    )
                )
            }
        }
        val cfg = getConfigOnce().copy(updatedAt = System.currentTimeMillis())
        dao.upsertConfig(cfg)
        saveSnapshot("标记未按时服用并顺延疗程 (${dateKeys.size}天)", cfg, dao.getAllRecordsOnce(), dao.getAllLabMetricsOnce())
    }

    suspend fun saveFullDayRecord(
        record: DailyCareEntity,
        dayLabMetrics: List<LabMetricEntity>? = null,
        reason: String
    ) {
        dao.upsertRecord(record)
        if (dayLabMetrics != null) {
            dao.deleteLabMetricsByDate(record.dateKey)
            if (dayLabMetrics.isNotEmpty()) {
                dao.upsertLabMetrics(dayLabMetrics.map { it.copy(id = 0L, dateKey = record.dateKey) })
            }
        } else {
            // Sync the 4 core structured fields into lab_metric_entries as well
            syncCoreMetricsToLabTable(record)
        }
        val cfg = getConfigOnce().copy(updatedAt = System.currentTimeMillis())
        dao.upsertConfig(cfg)
        saveSnapshot(reason, cfg, dao.getAllRecordsOnce(), dao.getAllLabMetricsOnce())
    }

    /**
     * 保存一次识别/编辑好的医院化验单指标到指定日期，同步更新当日血检状态与核心血常规字段。
     */
    suspend fun saveLabReportMetrics(
        dateKey: String,
        drafts: List<ParsedLabMetricDraft>,
        bloodTime: String,
        replaceExistingForDate: Boolean = false
    ) {
        if (replaceExistingForDate) {
            dao.deleteLabMetricsByDate(dateKey)
        }
        val entities = drafts
            .filter { it.metricName.isNotBlank() && (it.notApplicable || it.value != null) }
            .map { d ->
                val cleanRefText = d.refText.trim().ifBlank {
                    when {
                        d.refLow != null && d.refHigh != null && d.refLow <= d.refHigh ->
                            "${d.refLow.toDisplayStr()}-${d.refHigh.toDisplayStr()}"
                        d.refHigh != null -> "<${d.refHigh.toDisplayStr()}"
                        d.refLow != null -> ">${d.refLow.toDisplayStr()}"
                        else -> ""
                    }
                }
                LabMetricEntity(
                    dateKey = dateKey,
                    metricName = d.metricName.trim(),
                    value = if (d.notApplicable) null else d.value,
                    notApplicable = d.notApplicable,
                    unit = d.unit.trim(),
                    refLow = d.refLow,
                    refHigh = d.refHigh,
                    refText = cleanRefText,
                    refFromReport = d.refFromReport,
                    flag = if (d.notApplicable) "" else d.flag
                )
            }
        if (entities.isNotEmpty()) {
            dao.upsertLabMetrics(entities)
        }

        // Sync core 4 metrics back onto DailyCareEntity and mark bloodTest = true
        val existingRec = dao.getRecordByDate(dateKey) ?: DailyCareEntity(dateKey = dateKey)
        val byName = entities.associateBy { it.metricName }
        val updatedRec = existingRec.copy(
            bloodTest = true,
            bloodTime = existingRec.bloodTime.ifBlank { bloodTime },
            wbc = byName[CareConstants.METRIC_WBC]?.takeIf { !it.notApplicable }?.value ?: existingRec.wbc,
            anc = byName[CareConstants.METRIC_ANC]?.takeIf { !it.notApplicable }?.value ?: existingRec.anc,
            plt = byName[CareConstants.METRIC_PLT]?.takeIf { !it.notApplicable }?.value ?: existingRec.plt,
            hgb = byName[CareConstants.METRIC_HGB]?.takeIf { !it.notApplicable }?.value ?: existingRec.hgb
        )
        dao.upsertRecord(updatedRec)

        val cfg = getConfigOnce().copy(updatedAt = System.currentTimeMillis())
        dao.upsertConfig(cfg)
        saveSnapshot("录入 $dateKey 化验单 (${entities.size}项指标)", cfg, dao.getAllRecordsOnce(), dao.getAllLabMetricsOnce())
    }

    suspend fun toggleLabMetricNotApplicable(dateKey: String, metricName: String, unit: String = "") {
        val currentList = dao.getLabMetricsByDate(dateKey)
        val existing = currentList.firstOrNull { it.metricName == metricName }
        if (existing != null && existing.notApplicable) {
            dao.deleteLabMetric(dateKey, metricName)
        } else {
            dao.upsertLabMetric(
                LabMetricEntity(
                    dateKey = dateKey,
                    metricName = metricName,
                    value = null,
                    notApplicable = true,
                    unit = existing?.unit?.ifBlank { unit } ?: unit,
                    refLow = existing?.refLow,
                    refHigh = existing?.refHigh,
                    flag = ""
                )
            )
        }
        val cfg = getConfigOnce().copy(updatedAt = System.currentTimeMillis())
        dao.upsertConfig(cfg)
        saveSnapshot("更新 $dateKey $metricName 不适用状态", cfg, dao.getAllRecordsOnce(), dao.getAllLabMetricsOnce())
    }

    private suspend fun syncCoreMetricsToLabTable(record: DailyCareEntity) {
        val existing = dao.getLabMetricsByDate(record.dateKey).associateBy { it.metricName }
        val toUpsert = mutableListOf<LabMetricEntity>()
        fun addIfPresent(name: String, v: Double?, unit: String, lo: Double, hi: Double) {
            if (v != null) {
                val old = existing[name]
                val flag = when {
                    v < lo -> "L"
                    v > hi -> "H"
                    else -> ""
                }
                toUpsert.add(
                    LabMetricEntity(
                        id = old?.id ?: 0L,
                        dateKey = record.dateKey,
                        metricName = name,
                        value = v,
                        notApplicable = false,
                        unit = old?.unit?.ifBlank { unit } ?: unit,
                        refLow = old?.refLow ?: lo,
                        refHigh = old?.refHigh ?: hi,
                        flag = flag
                    )
                )
            }
        }
        addIfPresent(CareConstants.METRIC_WBC, record.wbc, "×10⁹/L", 3.5, 9.5)
        addIfPresent(CareConstants.METRIC_ANC, record.anc, "×10⁹/L", 1.8, 6.3)
        addIfPresent(CareConstants.METRIC_PLT, record.plt, "×10⁹/L", 125.0, 350.0)
        addIfPresent(CareConstants.METRIC_HGB, record.hgb, "g/L", 115.0, 150.0)
        if (toUpsert.isNotEmpty()) {
            dao.upsertLabMetrics(toUpsert)
        }
    }

    suspend fun importBackup(payload: ParsedBackupPayload, mergeMode: Boolean) {
        val currentCfg = getConfigOnce()
        val currentRecords = dao.getAllRecordsOnce()
        val currentLabs = dao.getAllLabMetricsOnce()
        saveSnapshot("导入前自动安全备份", currentCfg, currentRecords, currentLabs)

        if (mergeMode) {
            val mergedRecords = BackupJsonCodec.mergeRecords(
                existing = currentRecords.associateBy { it.dateKey },
                incoming = payload.records
            )
            val mergedLabs = BackupJsonCodec.mergeLabMetrics(currentLabs, payload.labMetrics)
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
            if (mergedLabs.isNotEmpty()) dao.upsertLabMetrics(mergedLabs)
            saveSnapshot("智能合并导入 (${payload.sourceFormatLabel})", mergedConfig, mergedRecords, mergedLabs)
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
            dao.clearAllLabMetrics()
            dao.upsertConfig(restoredConfig)
            dao.upsertRecords(payload.records)
            if (payload.labMetrics.isNotEmpty()) dao.upsertLabMetrics(payload.labMetrics)
            saveSnapshot("完整覆盖导入 (${payload.sourceFormatLabel})", restoredConfig, payload.records, payload.labMetrics)
        }
    }

    suspend fun restoreFromSnapshot(snapshot: BackupSnapshotEntity): Result<Unit> {
        val currentCfg = getConfigOnce()
        val parsed = BackupJsonCodec.parseFromRawText(snapshot.payloadJson, currentCfg)
        return parsed.map { payload ->
            saveSnapshot("时光机回退前留存", currentCfg, dao.getAllRecordsOnce(), dao.getAllLabMetricsOnce())
            dao.clearAllRecords()
            dao.clearAllLabMetrics()
            dao.upsertConfig(payload.config.copy(id = 1, updatedAt = System.currentTimeMillis()))
            dao.upsertRecords(payload.records)
            if (payload.labMetrics.isNotEmpty()) dao.upsertLabMetrics(payload.labMetrics)
            saveSnapshot("回退至：${snapshot.reason}", payload.config, payload.records, payload.labMetrics)
        }
    }

    suspend fun exportCurrentJson(): String {
        val cfg = getConfigOnce()
        val records = dao.getAllRecordsOnce()
        val labs = dao.getAllLabMetricsOnce()
        return BackupJsonCodec.exportToJson(cfg, records, labs)
    }

    private fun Double.toDisplayStr(): String {
        return if (this % 1.0 == 0.0) this.toInt().toString()
        else String.format("%.3f", this).trimEnd('0').trimEnd('.')
    }

    private suspend fun saveSnapshot(
        reason: String,
        config: CareConfigEntity,
        records: List<DailyCareEntity>,
        labMetrics: List<LabMetricEntity>
    ) {
        val json = BackupJsonCodec.exportToJson(config, records, labMetrics)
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
