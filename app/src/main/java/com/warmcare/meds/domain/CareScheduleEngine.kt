package com.warmcare.meds.domain

import com.warmcare.meds.data.CareConfigEntity
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.data.ExtraFentanylPatch
import com.warmcare.meds.data.LabMetricEntity
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class CycleSchedule(
    val c1Start: LocalDate,
    val c1MedDates: List<LocalDate>,
    val c1SkippedDates: Set<LocalDate>,
    val c1MedEnd: LocalDate,
    val c1End: LocalDate,
    val c1DelayDays: Int,
    val c2Start: LocalDate,
    val c2MedDates: List<LocalDate>,
    val c2SkippedDates: Set<LocalDate>,
    val c2MedEnd: LocalDate,
    val c2End: LocalDate,
    val c2DelayDays: Int,
    val defaultFollowUpDue: LocalDate,
    val effectiveFollowUpDue: LocalDate,
    val isFollowUpCustom: Boolean
) {
    val totalDelayDays: Int get() = c1DelayDays + c2DelayDays
}

data class EtoposideDayRole(
    val inCycle: Boolean,
    val cycle: Int,
    val dayNum: Int,
    val isMedDay: Boolean,
    val isSkippedDay: Boolean = false,
    val skipReason: String = "",
    val medDayIndex: Int,
    val restDayIndex: Int,
    val label: String,
    val shortBadge: String
)

enum class FentanylStage {
    APPLIED_TODAY,
    WEARING,
    DUE_TODAY,
    OVERDUE,
    NONE
}

data class FentanylStatus(
    val stage: FentanylStage,
    val appliedCount: Int,
    val lastDate: LocalDate?,
    val lastTimeLabel: String,
    val lastSite: String,
    val nextChangeDate: LocalDate?,
    val nextChangeDateTime: LocalDateTime?,
    val remainingHours: Long?,
    val dayIndex: Int,
    val badgeText: String,
    val shortCalendarText: String,
    val recommendedNextSite: String
)

data class NaturalWeekBloodInfo(
    val monday: LocalDate,
    val sunday: LocalDate,
    val count: Int,
    val datesDone: List<LocalDate>
)

data class BloodAlert(
    val date: LocalDate,
    val metric: String,
    val valueText: String,
    val isUrgent: Boolean,
    val guidance: String
)

data class ActiveExtraPatch(
    val dateKey: String,
    val date: LocalDate,
    val patch: ExtraFentanylPatch,
    val expireDateTime: LocalDateTime?,
    val remainingHours: Long?
)

data class CycleProgressStats(
    val c1Taken: Int,
    val c2Taken: Int,
    val totalTaken: Int,
    val totalTarget: Int = 40,
    val percent: Int,
    val totalBloodCount: Int,
    val totalPatchChanges: Int,
    val totalExtraPatches: Int = 0,
    val totalDelayDays: Int = 0
)

private data class WalkedCycle(
    val medDates: List<LocalDate>,
    val skippedDates: Set<LocalDate>,
    val medEnd: LocalDate,
    val cycleEnd: LocalDate
)

object CareScheduleEngine {
    private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE
    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")
    private val WEEKDAY_CN = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun parseDateOrNull(str: String?): LocalDate? {
        if (str.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(str.trim(), DATE_FMT) }.getOrNull()
    }

    fun parseDateOrDefault(str: String?, fallback: LocalDate = LocalDate.now()): LocalDate {
        return parseDateOrNull(str) ?: fallback
    }

    fun parseTimeOrNull(str: String?): LocalTime? {
        if (str.isNullOrBlank()) return null
        val cleaned = str.trim()
        val match = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(cleaned) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return LocalTime.of(h, m)
    }

    fun formatDateKey(date: LocalDate): String = date.format(DATE_FMT)

    fun formatTimeHM(time: LocalTime): String = time.format(TIME_FMT)

    fun formatShortMD(date: LocalDate): String = "${date.monthValue}/${date.dayOfMonth}"

    fun weekdayCn(date: LocalDate): String = WEEKDAY_CN[date.dayOfWeek.value - 1]

    fun formatChineseMDW(date: LocalDate): String =
        "${date.monthValue}月${date.dayOfMonth}日 (${weekdayCn(date)})"

    fun getNaturalWeekMonday(date: LocalDate): LocalDate {
        val diff = date.dayOfWeek.value - DayOfWeek.MONDAY.value
        return date.minusDays(diff.toLong())
    }

    /**
     * 核心双疗程动态排期演算：
     * - 每个疗程需完成 5 个实际服药日 + 16 个休息日（正常共 21 天）。
     * - 若服药期中某日标记为「未按时服用（暂停）」或某未服药日之后 10 天内又恢复了服药，
     *   该日不计入 5 个服药日，后续剩余服药日、16 天休息期、第二疗程及最终复查日期全部自动后延。
     */
    fun getCycleSchedule(
        config: CareConfigEntity,
        recordsByDate: Map<String, DailyCareEntity> = emptyMap()
    ): CycleSchedule {
        val c1Start = parseDateOrNull(config.cycle1Start) ?: LocalDate.of(2026, 11, 25)
        val customC2Start = parseDateOrNull(config.cycle2StartCustom)

        val c1Walk = walkCycleMedDays(
            start = c1Start,
            recordsByDate = recordsByDate,
            boundaryExclusive = customC2Start
        )

        val c2Start = customC2Start ?: c1Walk.cycleEnd.plusDays(1)
        val c2Walk = walkCycleMedDays(
            start = c2Start,
            recordsByDate = recordsByDate,
            boundaryExclusive = null
        )

        val defaultFollowUpDue = c2Walk.cycleEnd.plusDays(1)
        val customFollowUp = parseDateOrNull(config.followUpTargetCustom)

        return CycleSchedule(
            c1Start = c1Start,
            c1MedDates = c1Walk.medDates,
            c1SkippedDates = c1Walk.skippedDates,
            c1MedEnd = c1Walk.medEnd,
            c1End = c1Walk.cycleEnd,
            c1DelayDays = c1Walk.skippedDates.size,
            c2Start = c2Start,
            c2MedDates = c2Walk.medDates,
            c2SkippedDates = c2Walk.skippedDates,
            c2MedEnd = c2Walk.medEnd,
            c2End = c2Walk.cycleEnd,
            c2DelayDays = c2Walk.skippedDates.size,
            defaultFollowUpDue = defaultFollowUpDue,
            effectiveFollowUpDue = customFollowUp ?: defaultFollowUpDue,
            isFollowUpCustom = customFollowUp != null
        )
    }

    private fun walkCycleMedDays(
        start: LocalDate,
        recordsByDate: Map<String, DailyCareEntity>,
        boundaryExclusive: LocalDate?
    ): WalkedCycle {
        val medDates = mutableListOf<LocalDate>()
        val skippedDates = LinkedHashSet<LocalDate>()
        var cursor = start
        var steps = 0

        while (medDates.size < 5 && steps < 90) {
            val rec = recordsByDate[formatDateKey(cursor)]
            val hasTaken = (rec?.capsuleCount ?: 0) > 0
            val explicitlySkipped = (rec?.etoposideSkipped == true) && !hasTaken

            val autoSkipped = if (!hasTaken && !explicitlySkipped) {
                hasNearbyLaterResumption(cursor, recordsByDate, boundaryExclusive)
            } else {
                false
            }

            if (explicitlySkipped || autoSkipped) {
                skippedDates.add(cursor)
            } else {
                medDates.add(cursor)
            }
            cursor = cursor.plusDays(1)
            steps++
        }

        // Safety fallback if somehow all 90 days were marked skipped
        while (medDates.size < 5) {
            medDates.add(cursor)
            cursor = cursor.plusDays(1)
        }

        val medEnd = medDates.last()
        val cycleEnd = medEnd.plusDays(16)
        return WalkedCycle(
            medDates = medDates,
            skippedDates = skippedDates,
            medEnd = medEnd,
            cycleEnd = cycleEnd
        )
    }

    private fun hasNearbyLaterResumption(
        date: LocalDate,
        recordsByDate: Map<String, DailyCareEntity>,
        boundaryExclusive: LocalDate?
    ): Boolean {
        for (offset in 1..10) {
            val candidate = date.plusDays(offset.toLong())
            if (boundaryExclusive != null && !candidate.isBefore(boundaryExclusive)) break
            val rec = recordsByDate[formatDateKey(candidate)]
            if (rec != null && rec.capsuleCount > 0) return true
        }
        return false
    }

    /**
     * 找出在今天之前、按计划应当服药但尚未记录服药也未标记暂停的日期，方便用户一键顺延疗程至今日继续。
     */
    fun findUnrecordedPastMedDates(
        today: LocalDate,
        sch: CycleSchedule,
        recordsByDate: Map<String, DailyCareEntity>
    ): List<LocalDate> {
        val activeMedList = when {
            !today.isBefore(sch.c1Start) && !today.isAfter(sch.c1End) -> sch.c1MedDates
            !today.isBefore(sch.c2Start) && !today.isAfter(sch.c2End) -> sch.c2MedDates
            else -> emptyList()
        }
        return activeMedList.filter { d ->
            if (!d.isBefore(today)) return@filter false
            val rec = recordsByDate[formatDateKey(d)]
            (rec?.capsuleCount ?: 0) == 0 && rec?.etoposideSkipped != true
        }
    }

    fun getEtoposideDayRole(
        date: LocalDate,
        sch: CycleSchedule,
        recordsByDate: Map<String, DailyCareEntity> = emptyMap()
    ): EtoposideDayRole {
        val rec = recordsByDate[formatDateKey(date)]
        val skipReason = rec?.etoposideSkipReason.orEmpty()

        // Cycle 1 skipped day
        if (date in sch.c1SkippedDates) {
            val dayNum = ChronoUnit.DAYS.between(sch.c1Start, date).toInt() + 1
            return EtoposideDayRole(
                inCycle = true,
                cycle = 1,
                dayNum = dayNum,
                isMedDay = false,
                isSkippedDay = true,
                skipReason = skipReason,
                medDayIndex = 0,
                restDayIndex = 0,
                label = "第一疗程 · 未按时服用（疗程顺延）",
                shortBadge = "暂缓"
            )
        }
        // Cycle 1 active med day
        val c1MedIdx = sch.c1MedDates.indexOf(date)
        if (c1MedIdx >= 0) {
            val dNum = ChronoUnit.DAYS.between(sch.c1Start, date).toInt() + 1
            return EtoposideDayRole(
                inCycle = true,
                cycle = 1,
                dayNum = dNum,
                isMedDay = true,
                medDayIndex = c1MedIdx + 1,
                restDayIndex = 0,
                label = "第一疗程 服药D${c1MedIdx + 1}/5",
                shortBadge = "服药D${c1MedIdx + 1}"
            )
        }
        // Cycle 1 rest day
        if (date.isAfter(sch.c1MedEnd) && !date.isAfter(sch.c1End)) {
            val restIdx = ChronoUnit.DAYS.between(sch.c1MedEnd, date).toInt()
            val dNum = ChronoUnit.DAYS.between(sch.c1Start, date).toInt() + 1
            return EtoposideDayRole(
                inCycle = true,
                cycle = 1,
                dayNum = dNum,
                isMedDay = false,
                medDayIndex = 0,
                restDayIndex = restIdx,
                label = "第一疗程 休息D$restIdx/16",
                shortBadge = "休息D$restIdx"
            )
        }

        // Cycle 2 skipped day
        if (date in sch.c2SkippedDates) {
            val dayNum = ChronoUnit.DAYS.between(sch.c2Start, date).toInt() + 1
            return EtoposideDayRole(
                inCycle = true,
                cycle = 2,
                dayNum = dayNum,
                isMedDay = false,
                isSkippedDay = true,
                skipReason = skipReason,
                medDayIndex = 0,
                restDayIndex = 0,
                label = "第二疗程 · 未按时服用（疗程顺延）",
                shortBadge = "暂缓"
            )
        }
        // Cycle 2 active med day
        val c2MedIdx = sch.c2MedDates.indexOf(date)
        if (c2MedIdx >= 0) {
            val dNum = ChronoUnit.DAYS.between(sch.c2Start, date).toInt() + 1
            return EtoposideDayRole(
                inCycle = true,
                cycle = 2,
                dayNum = dNum,
                isMedDay = true,
                medDayIndex = c2MedIdx + 1,
                restDayIndex = 0,
                label = "第二疗程 服药D${c2MedIdx + 1}/5",
                shortBadge = "服药D${c2MedIdx + 1}"
            )
        }
        // Cycle 2 rest day
        if (date.isAfter(sch.c2MedEnd) && !date.isAfter(sch.c2End)) {
            val restIdx = ChronoUnit.DAYS.between(sch.c2MedEnd, date).toInt()
            val dNum = ChronoUnit.DAYS.between(sch.c2Start, date).toInt() + 1
            return EtoposideDayRole(
                inCycle = true,
                cycle = 2,
                dayNum = dNum,
                isMedDay = false,
                medDayIndex = 0,
                restDayIndex = restIdx,
                label = "第二疗程 休息D$restIdx/16",
                shortBadge = "休息D$restIdx"
            )
        }

        if (date.isBefore(sch.c1Start)) {
            return EtoposideDayRole(false, 0, 0, false, false, "", 0, 0, "疗程开始前", "疗程前")
        }
        if (date.isAfter(sch.c1End) && date.isBefore(sch.c2Start)) {
            return EtoposideDayRole(false, 0, 0, false, false, "", 0, 0, "疗程间隔顺延", "间隔期")
        }
        return EtoposideDayRole(false, 0, 0, false, false, "", 0, 0, "两疗程结束 · 待复诊", "复诊期")
    }

    fun recommendNextPatchSite(lastSite: String): String {
        val rotation = listOf(
            "左胸 + 右胸（双侧胸前）",
            "左上臂 + 右上臂（双侧上臂）",
            "左肩背 + 右肩背（双侧肩背）"
        )
        if (lastSite.isBlank()) return rotation.first()
        val exactIdx = rotation.indexOf(lastSite)
        if (exactIdx >= 0) return rotation[(exactIdx + 1) % rotation.size]
        return when {
            lastSite.contains("胸") -> rotation[1]
            lastSite.contains("上臂") -> rotation[2]
            lastSite.contains("肩背") -> rotation[0]
            else -> rotation[0]
        }
    }

    fun getFentanylStatusForDate(
        targetDate: LocalDate,
        recordsByDate: Map<String, DailyCareEntity>,
        now: LocalDateTime = LocalDateTime.now()
    ): FentanylStatus {
        val targetKey = formatDateKey(targetDate)
        val todayRec = recordsByDate[targetKey]
        val todayCount = todayRec?.patchCount ?: 0

        if (todayCount > 0 && todayRec != null) {
            val appliedTimeStr = todayRec.patchTimes.firstOrNull { parseTimeOrNull(it) != null }.orEmpty()
            val appliedTime = parseTimeOrNull(appliedTimeStr)
            val nextDate = targetDate.plusDays(3)
            val nextDateTime = appliedTime?.let { LocalDateTime.of(targetDate, it).plusHours(72) }
            val remainingHours = nextDateTime?.let { Duration.between(now, it).toHours() }
            return FentanylStatus(
                stage = FentanylStage.APPLIED_TODAY,
                appliedCount = todayCount,
                lastDate = targetDate,
                lastTimeLabel = appliedTimeStr.ifBlank { todayRec.patchTimes.firstOrNull { it.isNotBlank() }.orEmpty() },
                lastSite = todayRec.patchSite,
                nextChangeDate = nextDate,
                nextChangeDateTime = nextDateTime,
                remainingHours = remainingHours,
                dayIndex = 1,
                badgeText = if (todayCount == 2) "今日已换贴 2/2片" else "今日已贴 $todayCount/2片",
                shortCalendarText = "换贴$todayCount/2",
                recommendedNextSite = recommendNextPatchSite(todayRec.patchSite)
            )
        }

        val lastBefore = recordsByDate.values
            .filter { it.patchCount > 0 && it.dateKey < targetKey }
            .maxByOrNull { it.dateKey }

        if (lastBefore == null) {
            return FentanylStatus(
                stage = FentanylStage.NONE,
                appliedCount = 0,
                lastDate = null,
                lastTimeLabel = "",
                lastSite = "",
                nextChangeDate = null,
                nextChangeDateTime = null,
                remainingHours = null,
                dayIndex = 0,
                badgeText = "待首次贴敷",
                shortCalendarText = "",
                recommendedNextSite = recommendNextPatchSite("")
            )
        }

        val lastDate = parseDateOrDefault(lastBefore.dateKey, targetDate)
        val appliedTimeStr = lastBefore.patchTimes.firstOrNull { parseTimeOrNull(it) != null }.orEmpty()
        val appliedTime = parseTimeOrNull(appliedTimeStr)
        val nextDate = lastDate.plusDays(3)
        val nextDateTime = appliedTime?.let { LocalDateTime.of(lastDate, it).plusHours(72) }
        val remainingHours = nextDateTime?.let { Duration.between(now, it).toHours() }
        val gap = ChronoUnit.DAYS.between(lastDate, targetDate).toInt()
        val recommended = recommendNextPatchSite(lastBefore.patchSite)

        return when {
            gap == 1 -> FentanylStatus(
                stage = FentanylStage.WEARING,
                appliedCount = 0,
                lastDate = lastDate,
                lastTimeLabel = appliedTimeStr,
                lastSite = lastBefore.patchSite,
                nextChangeDate = nextDate,
                nextChangeDateTime = nextDateTime,
                remainingHours = remainingHours,
                dayIndex = 2,
                badgeText = "持续贴敷中 · 第2/3天",
                shortCalendarText = "贴敷D2/3",
                recommendedNextSite = recommended
            )
            gap == 2 -> FentanylStatus(
                stage = FentanylStage.WEARING,
                appliedCount = 0,
                lastDate = lastDate,
                lastTimeLabel = appliedTimeStr,
                lastSite = lastBefore.patchSite,
                nextChangeDate = nextDate,
                nextChangeDateTime = nextDateTime,
                remainingHours = remainingHours,
                dayIndex = 3,
                badgeText = "持续贴敷中 · 第3/3天",
                shortCalendarText = "贴敷D3/3",
                recommendedNextSite = recommended
            )
            gap == 3 -> FentanylStatus(
                stage = FentanylStage.DUE_TODAY,
                appliedCount = 0,
                lastDate = lastDate,
                lastTimeLabel = appliedTimeStr,
                lastSite = lastBefore.patchSite,
                nextChangeDate = targetDate,
                nextChangeDateTime = nextDateTime,
                remainingHours = remainingHours,
                dayIndex = 4,
                badgeText = if (appliedTimeStr.isNotBlank()) "今日 $appliedTimeStr 到期换贴" else "今日到期换贴 (满72小时)",
                shortCalendarText = "今日换贴",
                recommendedNextSite = recommended
            )
            else -> FentanylStatus(
                stage = FentanylStage.OVERDUE,
                appliedCount = 0,
                lastDate = lastDate,
                lastTimeLabel = appliedTimeStr,
                lastSite = lastBefore.patchSite,
                nextChangeDate = nextDate,
                nextChangeDateTime = nextDateTime,
                remainingHours = remainingHours,
                dayIndex = gap + 1,
                badgeText = "已超期 ${gap - 3} 天未换贴",
                shortCalendarText = "应换贴",
                recommendedNextSite = recommended
            )
        }
    }

    fun getActiveExtraPatches(
        today: LocalDate,
        recordsByDate: Map<String, DailyCareEntity>,
        now: LocalDateTime = LocalDateTime.now()
    ): List<ActiveExtraPatch> {
        val result = mutableListOf<ActiveExtraPatch>()
        val oldestKey = formatDateKey(today.minusDays(5))
        recordsByDate.values
            .filter { it.dateKey >= oldestKey && it.dateKey <= formatDateKey(today) }
            .sortedByDescending { it.dateKey }
            .forEach { rec ->
                val date = parseDateOrNull(rec.dateKey) ?: return@forEach
                rec.extraPatches.forEach { p ->
                    if (!p.removed) {
                        val t = parseTimeOrNull(p.time)
                        val exp = t?.let { LocalDateTime.of(date, it).plusHours(72) }
                            ?: LocalDateTime.of(date.plusDays(3), LocalTime.of(20, 0))
                        val rem = Duration.between(now, exp).toHours()
                        if (rem >= -48) {
                            result.add(
                                ActiveExtraPatch(
                                    dateKey = rec.dateKey,
                                    date = date,
                                    patch = p,
                                    expireDateTime = exp,
                                    remainingHours = rem
                                )
                            )
                        }
                    }
                }
            }
        return result
    }

    fun getNaturalWeekBloodInfo(
        date: LocalDate,
        recordsByDate: Map<String, DailyCareEntity>
    ): NaturalWeekBloodInfo {
        val monday = getNaturalWeekMonday(date)
        val sunday = monday.plusDays(6)
        val done = mutableListOf<LocalDate>()
        for (i in 0..6) {
            val d = monday.plusDays(i.toLong())
            if (recordsByDate[formatDateKey(d)]?.bloodTest == true) {
                done.add(d)
            }
        }
        return NaturalWeekBloodInfo(
            monday = monday,
            sunday = sunday,
            count = done.size,
            datesDone = done
        )
    }

    fun computeProgressStats(
        config: CareConfigEntity,
        recordsByDate: Map<String, DailyCareEntity>
    ): CycleProgressStats {
        val sch = getCycleSchedule(config, recordsByDate)
        var c1 = 0
        var d1 = sch.c1Start
        while (!d1.isAfter(sch.c1End)) {
            c1 += recordsByDate[formatDateKey(d1)]?.capsuleCount ?: 0
            d1 = d1.plusDays(1)
        }
        var c2 = 0
        var d2 = sch.c2Start
        while (!d2.isAfter(sch.c2End)) {
            c2 += recordsByDate[formatDateKey(d2)]?.capsuleCount ?: 0
            d2 = d2.plusDays(1)
        }
        val total = c1 + c2
        val percent = ((total * 100.0) / 40.0).toInt().coerceIn(0, 100)
        val totalBlood = recordsByDate.values.count { it.bloodTest }
        val totalPatches = recordsByDate.values.count { it.patchCount > 0 }
        val totalExtras = recordsByDate.values.sumOf { it.extraPatchCount }
        return CycleProgressStats(
            c1Taken = c1,
            c2Taken = c2,
            totalTaken = total,
            percent = percent,
            totalBloodCount = totalBlood,
            totalPatchChanges = totalPatches,
            totalExtraPatches = totalExtras,
            totalDelayDays = sch.totalDelayDays
        )
    }

    fun getCycleWeeks(cycleStart: LocalDate, cycleEnd: LocalDate): List<LocalDate> {
        val firstMonday = getNaturalWeekMonday(cycleStart)
        val lastMonday = getNaturalWeekMonday(cycleEnd)
        val result = mutableListOf<LocalDate>()
        var cursor = firstMonday
        while (!cursor.isAfter(lastMonday)) {
            result.add(cursor)
            cursor = cursor.plusDays(7)
        }
        return result
    }

    fun analyzeLatestBloodAlerts(
        records: List<DailyCareEntity>,
        labMetrics: List<LabMetricEntity> = emptyList()
    ): List<BloodAlert> {
        val latestDateKey = (
            records.filter { it.bloodTest && it.hasAnyBloodMetrics }.map { it.dateKey } +
                labMetrics.filter { !it.notApplicable && it.value != null }.map { it.dateKey }
            ).maxOrNull() ?: return emptyList()

        val date = parseDateOrNull(latestDateKey) ?: return emptyList()
        val rec = records.firstOrNull { it.dateKey == latestDateKey }
        val dayLabs = labMetrics.filter { it.dateKey == latestDateKey && !it.notApplicable && it.value != null }
            .associateBy { it.metricName }

        val wbc = dayLabs[CareConstants.METRIC_WBC]?.value ?: rec?.wbc
        val anc = dayLabs[CareConstants.METRIC_ANC]?.value ?: rec?.anc
        val plt = dayLabs[CareConstants.METRIC_PLT]?.value ?: rec?.plt
        val hgb = dayLabs[CareConstants.METRIC_HGB]?.value ?: rec?.hgb

        val alerts = mutableListOf<BloodAlert>()
        wbc?.let { v ->
            if (v < 3.0) {
                alerts.add(
                    BloodAlert(
                        date = date,
                        metric = CareConstants.METRIC_WBC,
                        valueText = "${formatMetric(v)} ×10⁹/L",
                        isUrgent = v < 2.0,
                        guidance = if (v < 2.0) "白细胞明显偏低，建议尽快联系主治医生评估是否需要升白治疗，注意预防感染。" else "白细胞略偏低，请密切复查血常规并注意戴口罩防感染。"
                    )
                )
            }
        }
        anc?.let { v ->
            if (v < 1.5) {
                alerts.add(
                    BloodAlert(
                        date = date,
                        metric = CareConstants.METRIC_ANC,
                        valueText = "${formatMetric(v)} ×10⁹/L",
                        isUrgent = v < 1.0,
                        guidance = if (v < 1.0) "中性粒细胞低于 1.0，感染风险较高，如伴发热请立即就医并联系主治医生。" else "中性粒细胞偏低，请按医嘱复查，保持清淡熟食。"
                    )
                )
            }
        }
        plt?.let { v ->
            if (v < 100.0) {
                alerts.add(
                    BloodAlert(
                        date = date,
                        metric = CareConstants.METRIC_PLT,
                        valueText = "${formatMetric(v)} ×10⁹/L",
                        isUrgent = v < 50.0,
                        guidance = if (v < 50.0) "血小板低于 50，请避免磕碰、硬食并尽快联系医生处理。" else "血小板偏低，请留意牙龈或皮肤瘀点并按期复查。"
                    )
                )
            }
        }
        hgb?.let { v ->
            if (v < 95.0) {
                alerts.add(
                    BloodAlert(
                        date = date,
                        metric = CareConstants.METRIC_HGB,
                        valueText = "${formatMetric(v)} g/L",
                        isUrgent = v < 80.0,
                        guidance = "血红蛋白偏低，容易乏力头晕，起身请放慢动作，复诊时给医生查看。"
                    )
                )
            }
        }
        return alerts
    }

    fun formatMetric(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.2f", value).trimEnd('0').trimEnd('.')
    }

    fun buildDoctorSummaryText(
        config: CareConfigEntity,
        recordsByDate: Map<String, DailyCareEntity>,
        labMetrics: List<LabMetricEntity> = emptyList(),
        today: LocalDate = LocalDate.now()
    ): String {
        val sch = getCycleSchedule(config, recordsByDate)
        val stats = computeProgressStats(config, recordsByDate)
        val fen = getFentanylStatusForDate(today, recordsByDate)
        val bloodRecords = recordsByDate.values.filter { it.bloodTest }.sortedBy { it.dateKey }
        val labsByDate = labMetrics.groupBy { it.dateKey }
        val symptomCounts = recordsByDate.values
            .flatMap { it.symptoms }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }

        return buildString {
            appendLine("【暖程药记 · 依托泊苷 & 芬太尼复诊摘要】")
            appendLine("生成日期：${formatChineseMDW(today)}")
            appendLine()
            appendLine("一、依托泊苷口服双疗程（5个服药日 + 16天休息）")
            appendLine("• 第一疗程：${formatShortMD(sch.c1Start)}～${formatShortMD(sch.c1End)}，已服 ${stats.c1Taken}/20 粒${if (sch.c1DelayDays > 0) "（因暂停/未按时服用顺延 ${sch.c1DelayDays} 天）" else ""}")
            appendLine("• 第二疗程：${formatShortMD(sch.c2Start)}～${formatShortMD(sch.c2End)}，已服 ${stats.c2Taken}/20 粒${if (sch.c2DelayDays > 0) "（顺延 ${sch.c2DelayDays} 天）" else ""}")
            appendLine("• 双疗程总进度：${stats.totalTaken}/40 粒（${stats.percent}%）")
            appendLine("• 两疗程后复查：${formatChineseMDW(sch.effectiveFollowUpDue)}${if (config.followUpCompleted) "（已完成复诊：${config.followUpDate}）" else "（待复诊）"}")
            appendLine()
            appendLine("二、芬太尼透皮贴（常规 2.5mg × 2片 = 5mg，每72小时更换）")
            appendLine("• 常规换贴记录：${stats.totalPatchChanges} 次 · 临时追加：${stats.totalExtraPatches} 贴")
            appendLine("• 当前状态：${fen.badgeText}")
            if (fen.lastDate != null) {
                appendLine("• 最近常规贴敷：${formatChineseMDW(fen.lastDate)}${if (fen.lastTimeLabel.isNotBlank()) " ${fen.lastTimeLabel}" else ""}${if (fen.lastSite.isNotBlank()) " · 部位：${fen.lastSite}" else ""}")
            }
            if (fen.nextChangeDate != null) {
                appendLine("• 下次常规换贴：${formatChineseMDW(fen.nextChangeDate)}${if (fen.recommendedNextSite.isNotBlank()) "（建议轮换：${fen.recommendedNextSite}）" else ""}")
            }
            val recentExtras = recordsByDate.values
                .flatMap { rec -> rec.extraPatches.map { rec.dateKey to it } }
                .sortedByDescending { it.first }
                .take(6)
            if (recentExtras.isNotEmpty()) {
                appendLine("• 近期临时追加记录：")
                recentExtras.forEach { (dk, p) ->
                    val status = if (p.removed) "已揭除" else "贴敷中"
                    val reasonPart = if (p.reason.isNotBlank()) " · ${p.reason}" else ""
                    val sitePart = if (p.site.isNotBlank()) " · ${p.site}" else ""
                    appendLine("  - $dk ${p.time} 追加 ${formatMetric(p.doseMg)}mg$sitePart$reasonPart（$status）")
                }
            }
            appendLine()
            appendLine("三、抽血检查记录（共 ${bloodRecords.size} 次）")
            if (bloodRecords.isEmpty()) {
                appendLine("• 暂无血检记录")
            } else {
                bloodRecords.takeLast(8).forEach { r ->
                    val dynamicItems = labsByDate[r.dateKey].orEmpty().map { m ->
                        if (m.notApplicable) "${m.metricName}:不适用"
                        else {
                            val refStr = m.refText.ifBlank { LabReportParser.formatRefRange(m.refLow, m.refHigh) }
                            val refPart = if (refStr.isNotBlank()) "[参考$refStr]" else ""
                            "${m.metricName}:${m.value?.let { formatMetric(it) } ?: ""}${if (m.flag.isNotBlank()) "(${m.flag})" else ""}$refPart"
                        }
                    }
                    val fallbackMetrics = if (dynamicItems.isEmpty()) {
                        buildList {
                            r.wbc?.let { add("WBC ${formatMetric(it)}") }
                            r.anc?.let { add("ANC ${formatMetric(it)}") }
                            r.plt?.let { add("PLT ${formatMetric(it)}") }
                            r.hgb?.let { add("HGB ${formatMetric(it)}") }
                        }
                    } else dynamicItems
                    val extra = (fallbackMetrics + listOfNotNull(r.bloodNotes.takeIf { it.isNotBlank() })).joinToString("，")
                    appendLine("• ${r.dateKey}${if (extra.isNotBlank()) "：$extra" else "：已完成血检"}")
                }
            }
            if (symptomCounts.isNotEmpty()) {
                appendLine()
                appendLine("四、期间身体状态与反应频次")
                appendLine("• " + symptomCounts.joinToString("、") { "${it.key}(${it.value}天)" })
            }
        }.trim()
    }
}
