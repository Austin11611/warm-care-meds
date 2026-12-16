package com.warmcare.meds.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.warmcare.meds.data.BackupSnapshotEntity
import com.warmcare.meds.data.CareConfigEntity
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.CareRepository
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.data.WarmCareDatabase
import com.warmcare.meds.domain.BackupJsonCodec
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.CycleProgressStats
import com.warmcare.meds.domain.CycleSchedule
import com.warmcare.meds.domain.ParsedBackupPayload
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
    val snapshots: List<BackupSnapshotEntity> = emptyList(),
    val schedule: CycleSchedule = CareScheduleEngine.getCycleSchedule(CareConstants.defaultCalibratedConfig()),
    val stats: CycleProgressStats = CycleProgressStats(0, 0, 0, 40, 0, 0, 0),
    val today: LocalDate = LocalDate.now(),
    val isReady: Boolean = false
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

    val uiState: StateFlow<CareUiState> = combine(
        repository.configFlow,
        repository.recordsFlow,
        repository.snapshotsFlow
    ) { config, records, snapshots ->
        val map = records.associateBy { it.dateKey }
        val sch = CareScheduleEngine.getCycleSchedule(config)
        val stats = CareScheduleEngine.computeProgressStats(config, map)
        CareUiState(
            config = config,
            recordsByDate = map,
            recordsList = records,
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
                rec.withCapsules(flags, times)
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
                    rec.withCapsules(listOf(true, true, true, true), times)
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

    fun saveDayRecord(record: DailyCareEntity) {
        viewModelScope.launch {
            repository.saveFullDayRecord(record, "保存 ${record.dateKey} 详细记录")
            rescheduleNotifications()
            _editingDateKey.value = null
            _toastMessage.emit("${record.dateKey} 记录已保存并自动留存快照")
        }
    }

    fun updateCycle1Start(dateKey: String) {
        if (CareScheduleEngine.parseDateOrNull(dateKey) == null) return
        viewModelScope.launch {
            repository.updateConfig("调整第一疗程起始日为 $dateKey") { cfg ->
                cfg.copy(cycle1Start = dateKey, cycle2StartCustom = "")
            }
            rescheduleNotifications()
            _toastMessage.emit("第一疗程已设从 $dateKey 开始，第二疗程自动顺推 21 天")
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
