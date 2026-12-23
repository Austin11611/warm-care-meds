package com.warmcare.meds.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.warmcare.meds.data.BackupSnapshotEntity
import com.warmcare.meds.data.CareConfigEntity
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.CareRepository
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.data.ExtraFentanylPatch
import com.warmcare.meds.data.LabMetricEntity
import com.warmcare.meds.data.WarmCareDatabase
import com.warmcare.meds.domain.BackupJsonCodec
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.CycleProgressStats
import com.warmcare.meds.domain.CycleSchedule
import com.warmcare.meds.domain.LabReportParser
import com.warmcare.meds.domain.LabReportRecognizer
import com.warmcare.meds.domain.ParsedBackupPayload
import com.warmcare.meds.domain.ParsedLabMetricDraft
import com.warmcare.meds.notifications.CareReminderScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class CareUiState(
    val config: CareConfigEntity = CareConstants.defaultCalibratedConfig(),
    val recordsByDate: Map<String, DailyCareEntity> = emptyMap(),
    val recordsList: List<DailyCareEntity> = emptyList(),
    val labMetrics: List<LabMetricEntity> = emptyList(),
    val allMetricNames: List<String> = CareConstants.CORE_BLOOD_METRICS,
    val snapshots: List<BackupSnapshotEntity> = emptyList(),
    val schedule: CycleSchedule = CareScheduleEngine.getCycleSchedule(CareConstants.defaultCalibratedConfig()),
    val stats: CycleProgressStats = CycleProgressStats(0, 0, 0, 40, 0, 0, 0, 0),
    val today: LocalDate = LocalDate.now(),
    val isReady: Boolean = false
)

data class ScannedSourceSummary(
    val label: String,
    val addedCount: Int,
    val dedupCount: Int,
    val detectedDate: String?
)

data class LabScanSession(
    val isScanning: Boolean = false,
    val scanningCurrentIndex: Int = 0,
    val scanningTotalCount: Int = 0,
    val scannedSources: List<ScannedSourceSummary> = emptyList(),
    val targetDateKey: String = CareScheduleEngine.formatDateKey(LocalDate.now()),
    val dateLockedByUserOrFirst: Boolean = false,
    val alternateDetectedDate: String? = null,
    val rawText: String = "",
    val drafts: List<ParsedLabMetricDraft> = emptyList(),
    val statusNote: String? = null,
    val errorMessage: String? = null
)

class CareViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CareRepository(
        WarmCareDatabase.getInstance(application).careDao()
    )

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage = _toastMessage.asSharedFlow()

    private val _pendingImport = MutableStateFlow<ParsedBackupPayload?>(null)
    val pendingImport: StateFlow<ParsedBackupPayload?> = _pendingImport.asStateFlow()

    private val _editingDateKey = MutableStateFlow<String?>(null)
    val editingDateKey: StateFlow<String?> = _editingDateKey.asStateFlow()

    private val _labScanSession = MutableStateFlow<LabScanSession?>(null)
    val labScanSession: StateFlow<LabScanSession?> = _labScanSession.asStateFlow()

    val uiState: StateFlow<CareUiState> = combine(
        repository.configFlow,
        repository.recordsFlow,
        repository.labMetricsFlow,
        repository.snapshotsFlow
    ) { config, records, labMetrics, snapshots ->
        val map = records.associateBy { it.dateKey }
        val sch = CareScheduleEngine.getCycleSchedule(config, map)
        val stats = CareScheduleEngine.computeProgressStats(config, map)

        val discovered = LinkedHashSet<String>()
        CareConstants.CORE_BLOOD_METRICS.forEach { discovered.add(it) }
        labMetrics.forEach { if (it.metricName.isNotBlank()) discovered.add(it.metricName) }

        CareUiState(
            config = config,
            recordsByDate = map,
            recordsList = records,
            labMetrics = labMetrics,
            allMetricNames = discovered.toList(),
            snapshots = snapshots,
            schedule = sch,
            stats = stats,
            today = LocalDate.now(),
            isReady = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CareUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            rescheduleNotifications()
        }
    }

    private fun currentTimeHM(): String = CareScheduleEngine.formatTimeHM(LocalTime.now())

    private fun rescheduleNotifications() {
        viewModelScope.launch {
            val cfg = repository.getConfigOnce()
            val recs = repository.getAllRecordsOnce()
            CareReminderScheduler.rescheduleAll(getApplication(), cfg, recs)
        }
    }

    fun openDayEditor(dateKey: String) {
        _editingDateKey.value = dateKey
    }

    fun closeDayEditor() {
        _editingDateKey.value = null
    }

    // =========================================================================
    // Lab Report OCR Scan & Dynamic Metrics
    // =========================================================================

    fun openLabScanSheet(initialDateKey: String = CareScheduleEngine.formatDateKey(LocalDate.now())) {
        _labScanSession.value = LabScanSession(
            isScanning = false,
            targetDateKey = initialDateKey
        )
    }

    fun closeLabScanSheet() {
        _labScanSession.value = null
    }

    fun clearLabScanQueue() {
        val current = _labScanSession.value ?: return
        _labScanSession.value = LabScanSession(
            targetDateKey = current.targetDateKey
        )
    }

    /**
     * 连续追加识别一张或多张医院化验单截图（支持同一次抽血的多张滚动/分页截图），
     * 自动继承首张识别到的采样日期、自动追加指标并对滚动重叠行智能去重！
     */
    fun appendLabReportImages(
        uris: List<Uri>,
        fallbackDateKey: String = CareScheduleEngine.formatDateKey(LocalDate.now())
    ) {
        if (uris.isEmpty()) return
        val existing = _labScanSession.value ?: LabScanSession(targetDateKey = fallbackDateKey)
        if (existing.isScanning) return

        _labScanSession.value = existing.copy(
            isScanning = true,
            scanningCurrentIndex = 1,
            scanningTotalCount = uris.size,
            errorMessage = null,
            statusNote = "正在连续识别第 1 / ${uris.size} 张截图..."
        )

        viewModelScope.launch {
            var workingDrafts = existing.drafts
            var workingSources = existing.scannedSources
            var workingDate = existing.targetDateKey
            var dateLocked = existing.dateLockedByUserOrFirst
            var altDate = existing.alternateDetectedDate
            val rawParts = mutableListOf<String>()
            if (existing.rawText.isNotBlank()) rawParts.add(existing.rawText)

            var batchAdded = 0
            var batchDedup = 0
            var failCount = 0

            uris.forEachIndexed { idx, uri ->
                val imgNumber = workingSources.size + 1
                val sourceTag = "图$imgNumber"
                _labScanSession.value = _labScanSession.value?.copy(
                    isScanning = true,
                    scanningCurrentIndex = idx + 1,
                    scanningTotalCount = uris.size,
                    drafts = workingDrafts,
                    scannedSources = workingSources,
                    targetDateKey = workingDate,
                    statusNote = "正在连续识别第 ${idx + 1} / ${uris.size} 张截图（已累计 ${workingDrafts.size} 项指标）..."
                )

                val result = LabReportRecognizer.recognizeFromUri(getApplication(), uri)
                result.onSuccess { report ->
                    if (report.detectedDate != null) {
                        if (!dateLocked) {
                            workingDate = report.detectedDate
                            dateLocked = true
                        } else if (report.detectedDate != workingDate) {
                            altDate = report.detectedDate
                        }
                    }
                    val mergedRes = LabReportParser.mergeDrafts(
                        existing = workingDrafts,
                        incoming = report.metrics,
                        sourceTag = sourceTag
                    )
                    workingDrafts = mergedRes.merged
                    batchAdded += mergedRes.addedCount
                    batchDedup += mergedRes.deduplicatedCount
                    workingSources = workingSources + ScannedSourceSummary(
                        label = sourceTag,
                        addedCount = mergedRes.addedCount,
                        dedupCount = mergedRes.deduplicatedCount,
                        detectedDate = report.detectedDate
                    )
                    if (report.rawText.isNotBlank()) {
                        rawParts.add("── $sourceTag ──\n${report.rawText}")
                    }
                }.onFailure {
                    failCount++
                }
            }

            val summaryMsg = buildString {
                append("本批处理 ${uris.size} 张截图：新增 $batchAdded 项指标")
                if (batchDedup > 0) append("，自动合并去重 $batchDedup 条重叠行")
                if (failCount > 0) append("（$failCount 张未能读取）")
            }

            _labScanSession.value = LabScanSession(
                isScanning = false,
                scanningCurrentIndex = 0,
                scanningTotalCount = 0,
                scannedSources = workingSources,
                targetDateKey = workingDate,
                dateLockedByUserOrFirst = dateLocked,
                alternateDetectedDate = altDate,
                rawText = rawParts.joinToString("\n\n"),
                drafts = workingDrafts,
                statusNote = summaryMsg,
                errorMessage = if (workingDrafts.isEmpty()) "图片已识字，但未自动匹配到标准指标行，可继续补选清晰截图或在下方手动添加" else null
            )
        }
    }

    fun appendLabRawText(rawText: String, replaceAll: Boolean = false) {
        val current = _labScanSession.value ?: return
        val report = LabReportParser.parseFromRawText(rawText)
        val baseDrafts = if (replaceAll) emptyList() else current.drafts
        val mergedRes = LabReportParser.mergeDrafts(baseDrafts, report.metrics, "文本")
        val nextDate = if (!current.dateLockedByUserOrFirst && report.detectedDate != null) {
            report.detectedDate
        } else {
            current.targetDateKey
        }
        _labScanSession.value = current.copy(
            rawText = rawText,
            targetDateKey = nextDate,
            dateLockedByUserOrFirst = current.dateLockedByUserOrFirst || report.detectedDate != null,
            drafts = mergedRes.merged,
            statusNote = "文本解析新增 ${mergedRes.addedCount} 项" + if (mergedRes.deduplicatedCount > 0) "，去重 ${mergedRes.deduplicatedCount} 项" else "",
            errorMessage = if (mergedRes.merged.isEmpty()) "未能从文字中解析到指标，请按「指标名 数值 单位」格式每行一条" else null
        )
    }

    fun updateLabScanDate(dateKey: String) {
        val current = _labScanSession.value ?: return
        _labScanSession.value = current.copy(
            targetDateKey = dateKey,
            dateLockedByUserOrFirst = true,
            alternateDetectedDate = if (current.alternateDetectedDate == dateKey) null else current.alternateDetectedDate
        )
    }

    fun updateLabDrafts(newDrafts: List<ParsedLabMetricDraft>) {
        val current = _labScanSession.value ?: return
        _labScanSession.value = current.copy(drafts = newDrafts, errorMessage = null)
    }

    fun saveLabScanDrafts(continueNext: Boolean = false) {
        val session = _labScanSession.value ?: return
        val valid = session.drafts.filter { it.metricName.isNotBlank() && (it.notApplicable || it.value != null) }
        if (valid.isEmpty()) {
            viewModelScope.launch { _toastMessage.emit("请至少保留或填写 1 项指标后再保存") }
            return
        }
        viewModelScope.launch {
            repository.saveLabReportMetrics(
                dateKey = session.targetDateKey,
                drafts = valid,
                bloodTime = currentTimeHM(),
                replaceExistingForDate = false
            )
            if (continueNext) {
                _labScanSession.value = LabScanSession(
                    targetDateKey = CareScheduleEngine.formatDateKey(LocalDate.now()),
                    statusNote = "已保存 ${session.targetDateKey} 共 ${valid.size} 项指标，请继续选择下一份化验单截图"
                )
                _toastMessage.emit("已保存 ${session.targetDateKey}（${valid.size} 项），可继续录入下一份")
            } else {
                _labScanSession.value = null
                _toastMessage.emit("已保存 ${session.targetDateKey} 共 ${valid.size} 项抽血指标并更新曲线")
            }
        }
    }

    fun toggleLabMetricNotApplicable(dateKey: String, metricName: String) {
        viewModelScope.launch {
            val unit = LabReportParser.defaultUnitFor(metricName)
            repository.toggleLabMetricNotApplicable(dateKey, metricName, unit)
            _toastMessage.emit("已更新 $dateKey 「$metricName」状态")
        }
    }

    // =========================================================================
    // Etoposide Dosing + Missed-Dose Delay Shifting
    // =========================================================================

    fun toggleTodayCapsule(index: Int) {
        val todayKey = CareScheduleEngine.formatDateKey(LocalDate.now())
        val nowHM = currentTimeHM()
        viewModelScope.launch {
            repository.updateDayRecord(todayKey, "打卡今日依托泊苷第${index + 1}粒") { rec ->
                val flags = rec.capsules.toMutableList()
                val times = rec.capsuleTimes.toMutableList()
                val next = !flags[index]
                flags[index] = next
                times[index] = if (next) nowHM else ""
                val anyOn = flags.any { it }
                rec.withCapsules(flags, times).copy(
                    etoposideSkipped = if (anyOn) false else rec.etoposideSkipped,
                    etoposideSkipReason = if (anyOn) "" else rec.etoposideSkipReason
                )
            }
            rescheduleNotifications()
        }
    }

    fun toggleAllTodayCapsules() {
        val todayKey = CareScheduleEngine.formatDateKey(LocalDate.now())
        val nowHM = currentTimeHM()
        viewModelScope.launch {
            val updated = repository.updateDayRecord(todayKey, "一键切换今日4粒依托泊苷") { rec ->
                if (rec.capsuleCount == 4) {
                    rec.withCapsules(listOf(false, false, false, false), listOf("", "", "", ""))
                } else {
                    val times = rec.capsuleTimes.map { it.ifBlank { nowHM } }
                    rec.withCapsules(listOf(true, true, true, true), times).copy(
                        etoposideSkipped = false,
                        etoposideSkipReason = ""
                    )
                }
            }
            rescheduleNotifications()
            if (updated.capsuleCount == 4) {
                _toastMessage.emit("今晚 4 粒依托泊苷已全部打卡并自动留存快照")
            } else {
                _toastMessage.emit("已撤销今日 4 粒依托泊苷打卡")
            }
        }
    }

    fun markTodayEtoposideSkipped(reason: String) {
        val todayKey = CareScheduleEngine.formatDateKey(LocalDate.now())
        viewModelScope.launch {
            repository.updateDayRecord(todayKey, "标记今日未按时服用依托泊苷（疗程顺延）") { rec ->
                rec.withCapsules(listOf(false, false, false, false), listOf("", "", "", "")).copy(
                    etoposideSkipped = true,
                    etoposideSkipReason = reason.trim()
                )
            }
            rescheduleNotifications()
            _toastMessage.emit("已记录今日未按时服用，后续服药日、休息期及复查日期已自动顺延 +1 天")
        }
    }

    fun resumeTodayEtoposide() {
        val todayKey = CareScheduleEngine.formatDateKey(LocalDate.now())
        viewModelScope.launch {
            repository.updateDayRecord(todayKey, "恢复今日依托泊苷服药计划") { rec ->
                rec.copy(etoposideSkipped = false, etoposideSkipReason = "")
            }
            rescheduleNotifications()
            _toastMessage.emit("已恢复今日为服药日，疗程已自动重新排期")
        }
    }

    fun postponeUnrecordedPastMedDaysToToday(pastDates: List<LocalDate>, reason: String = "病情波动暂缓服药") {
        if (pastDates.isEmpty()) return
        val keys = pastDates.map { CareScheduleEngine.formatDateKey(it) }
        viewModelScope.launch {
            repository.markDatesSkipped(keys, reason)
            rescheduleNotifications()
            _toastMessage.emit("已将前 ${keys.size} 天记为未按时服用，整体疗程已顺延至今日继续")
        }
    }

    // =========================================================================
    // Fentanyl, Blood Quick Toggle, Day Detail Save
    // =========================================================================

    fun toggleTodayPatch(index: Int) {
        val today = LocalDate.now()
        val todayKey = CareScheduleEngine.formatDateKey(today)
        val nowHM = currentTimeHM()
        val recommended = CareScheduleEngine.getFentanylStatusForDate(
            today,
            uiState.value.recordsByDate
        ).recommendedNextSite

        viewModelScope.launch {
            repository.updateDayRecord(todayKey, "打卡今日芬太尼第${index + 1}片") { rec ->
                val flags = rec.patches.toMutableList()
                val times = rec.patchTimes.toMutableList()
                val next = !flags[index]
                flags[index] = next
                times[index] = if (next) nowHM else ""
                val nextSite = if (flags.any { it } && rec.patchSite.isBlank()) recommended else rec.patchSite
                rec.withPatches(flags, times, nextSite)
            }
            rescheduleNotifications()
        }
    }

    fun checkAllTodayPatches(preferredSite: String? = null) {
        val today = LocalDate.now()
        val todayKey = CareScheduleEngine.formatDateKey(today)
        val nowHM = currentTimeHM()
        val recommended = CareScheduleEngine.getFentanylStatusForDate(
            today,
            uiState.value.recordsByDate
        ).recommendedNextSite

        viewModelScope.launch {
            repository.updateDayRecord(todayKey, "一键打卡今日芬太尼2片") { rec ->
                val times = rec.patchTimes.map { it.ifBlank { nowHM } }
                val site = preferredSite?.takeIf { it.isNotBlank() }
                    ?: rec.patchSite.ifBlank { recommended }
                rec.withPatches(listOf(true, true), times, site)
            }
            rescheduleNotifications()
            _toastMessage.emit("今日 2 片芬太尼已记录 ($nowHM)，72 小时后自动提醒换贴")
        }
    }

    fun updateTodayPatchSite(site: String) {
        val todayKey = CareScheduleEngine.formatDateKey(LocalDate.now())
        viewModelScope.launch {
            repository.updateDayRecord(todayKey, "更新今日芬太尼贴敷部位") { rec ->
                rec.copy(patchSite = site)
            }
        }
    }

    fun addExtraPatch(dateKey: String, patch: ExtraFentanylPatch) {
        viewModelScope.launch {
            repository.updateDayRecord(
                dateKey,
                "临时追加芬太尼 ${CareScheduleEngine.formatMetric(patch.doseMg)}mg ($dateKey)"
            ) { rec ->
                rec.withExtraPatches(rec.extraPatches + patch)
            }
            _toastMessage.emit(
                "已记录临时追加 ${CareScheduleEngine.formatMetric(patch.doseMg)}mg（${patch.time}），不影响常规 72h 换贴周期"
            )
        }
    }

    fun toggleExtraPatchRemoved(dateKey: String, patchId: String) {
        val stamp = "${CareScheduleEngine.formatDateKey(LocalDate.now())} ${currentTimeHM()}"
        viewModelScope.launch {
            var nowRemoved = false
            repository.updateDayRecord(dateKey, "更新临时芬太尼贴揭除状态") { rec ->
                val updated = rec.extraPatches.map { p ->
                    if (p.id == patchId) {
                        nowRemoved = !p.removed
                        p.copy(removed = nowRemoved, removedAt = if (nowRemoved) stamp else "")
                    } else p
                }
                rec.withExtraPatches(updated)
            }
            _toastMessage.emit(if (nowRemoved) "已标记该临时贴为「已揭除」" else "已恢复为「贴敷中」")
        }
    }

    fun removeExtraPatch(dateKey: String, patchId: String) {
        viewModelScope.launch {
            repository.updateDayRecord(dateKey, "删除一条临时追加芬太尼记录") { rec ->
                rec.withExtraPatches(rec.extraPatches.filterNot { it.id == patchId })
            }
            _toastMessage.emit("已删除该条临时追加记录")
        }
    }

    fun toggleTodayBloodTest() {
        val todayKey = CareScheduleEngine.formatDateKey(LocalDate.now())
        val nowHM = currentTimeHM()
        viewModelScope.launch {
            val updated = repository.updateDayRecord(todayKey, "切换今日血液检查打卡") { rec ->
                val next = !rec.bloodTest
                rec.copy(
                    bloodTest = next,
                    bloodTime = if (next) rec.bloodTime.ifBlank { nowHM } else ""
                )
            }
            _toastMessage.emit(
                if (updated.bloodTest) "今日血常规检查已打卡" else "已取消今日血检打卡"
            )
        }
    }

    fun saveDayRecord(record: DailyCareEntity, dayLabMetrics: List<LabMetricEntity>? = null) {
        viewModelScope.launch {
            repository.saveFullDayRecord(record, dayLabMetrics, "保存 ${record.dateKey} 详细记录")
            rescheduleNotifications()
            _editingDateKey.value = null
            _toastMessage.emit("${record.dateKey} 记录已保存并自动更新疗程与快照")
        }
    }

    // =========================================================================
    // Cycle Config, Follow-Up, Reminders & Backup
    // =========================================================================

    fun updateCycle1Start(dateKey: String) {
        if (CareScheduleEngine.parseDateOrNull(dateKey) == null) return
        viewModelScope.launch {
            repository.updateConfig("调整第一疗程起始日为 $dateKey") { cfg ->
                cfg.copy(cycle1Start = dateKey, cycle2StartCustom = "")
            }
            rescheduleNotifications()
            _toastMessage.emit("第一疗程已设从 $dateKey 开始，第二疗程自动顺推")
        }
    }

    fun updateCycle2Start(dateKey: String) {
        if (CareScheduleEngine.parseDateOrNull(dateKey) == null) return
        viewModelScope.launch {
            repository.updateConfig("调整第二疗程起始日为 $dateKey") { cfg ->
                cfg.copy(cycle2StartCustom = dateKey)
            }
            rescheduleNotifications()
            _toastMessage.emit("第二疗程已调整为 $dateKey 开始")
        }
    }

    fun shiftCycle1ToToday() {
        val todayKey = CareScheduleEngine.formatDateKey(LocalDate.now())
        updateCycle1Start(todayKey)
    }

    fun updateEtoposideReminderTime(timeHM: String) {
        if (CareScheduleEngine.parseTimeOrNull(timeHM) == null) return
        viewModelScope.launch {
            repository.updateConfig("修改依托泊苷提醒时间为 $timeHM") { cfg ->
                cfg.copy(etoposideReminderTime = timeHM)
            }
            rescheduleNotifications()
            _toastMessage.emit("依托泊苷每日服药时间已调整为 $timeHM")
        }
    }

    fun updateCustomFollowUpTarget(dateKey: String) {
        viewModelScope.launch {
            repository.updateConfig(if (dateKey.isBlank()) "恢复自动推算复查日期" else "自定义复查日期为 $dateKey") { cfg ->
                cfg.copy(followUpTargetCustom = dateKey)
            }
            rescheduleNotifications()
            _toastMessage.emit(
                if (dateKey.isBlank()) "已恢复按两疗程结束后次日自动计算复查" else "医院复查日期已设为 $dateKey"
            )
        }
    }

    fun toggleFollowUpCompleted() {
        val todayKey = CareScheduleEngine.formatDateKey(LocalDate.now())
        viewModelScope.launch {
            val updated = repository.updateConfig("更新两疗程后医院复诊状态") { cfg ->
                val next = !cfg.followUpCompleted
                cfg.copy(
                    followUpCompleted = next,
                    followUpDate = if (next) todayKey else ""
                )
            }
            rescheduleNotifications()
            _toastMessage.emit(
                if (updated.followUpCompleted) "已登记完成两疗程后医院复诊" else "已撤销复诊完成状态"
            )
        }
    }

    fun toggleChecklistItem(item: String) {
        viewModelScope.launch {
            repository.updateConfig("更新复查行前清单") { cfg ->
                val current = cfg.followUpChecklistCsv
                    .split("|")
                    .filter { it.isNotBlank() }
                    .toMutableSet()
                if (!current.add(item)) current.remove(item)
                cfg.copy(followUpChecklistCsv = current.joinToString("|"))
            }
        }
    }

    fun updateReminderSettings(
        master: Boolean? = null,
        etoposide: Boolean? = null,
        fentanyl: Boolean? = null,
        followUp: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updateConfig("调整本地通知提醒开关") { cfg ->
                cfg.copy(
                    remindersEnabled = master ?: cfg.remindersEnabled,
                    etoposideReminderEnabled = etoposide ?: cfg.etoposideReminderEnabled,
                    fentanylReminderEnabled = fentanyl ?: cfg.fentanylReminderEnabled,
                    followUpReminderEnabled = followUp ?: cfg.followUpReminderEnabled
                )
            }
            rescheduleNotifications()
        }
    }

    fun parseIncomingBackupText(rawText: String) {
        val parsed = BackupJsonCodec.parseFromRawText(rawText, uiState.value.config)
        parsed.onSuccess { payload ->
            _pendingImport.value = payload
        }.onFailure { err ->
            viewModelScope.launch {
                _toastMessage.emit("未识别到有效备份：${err.message ?: "请确认文件或文本完整"}")
            }
        }
    }

    fun dismissPendingImport() {
        _pendingImport.value = null
    }

    fun confirmImport(mergeMode: Boolean) {
        val payload = _pendingImport.value ?: return
        viewModelScope.launch {
            repository.importBackup(payload, mergeMode)
            rescheduleNotifications()
            _pendingImport.value = null
            val modeText = if (mergeMode) "智能合并" else "完整恢复"
            _toastMessage.emit("已${modeText} ${payload.records.size} 天历史记录（旧数据安全保留在时光机中）")
        }
    }

    fun restoreSnapshot(snapshot: BackupSnapshotEntity) {
        viewModelScope.launch {
            val res = repository.restoreFromSnapshot(snapshot)
            res.onSuccess {
                rescheduleNotifications()
                _toastMessage.emit("已成功回退到「${snapshot.reason}」")
            }.onFailure {
                _toastMessage.emit("快照回退失败：数据格式异常")
            }
        }
    }

    suspend fun exportBackupJson(): String = repository.exportCurrentJson()
}
