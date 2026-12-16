package com.warmcare.meds.domain

import com.warmcare.meds.data.CareConfigEntity
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.DailyCareEntity
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class CycleSchedule(
    val c1Start: LocalDate,
    val c1MedEnd: LocalDate,
    val c1End: LocalDate,
    val c2Start: LocalDate,
    val c2MedEnd: LocalDate,
    val c2End: LocalDate,
    val defaultFollowUpDue: LocalDate,
    val effectiveFollowUpDue: LocalDate,
    val isFollowUpCustom: Boolean
)

data class EtoposideDayRole(
    val inCycle: Boolean,
    val cycle: Int,
    val dayNum: Int,
    val isMedDay: Boolean,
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

data class CycleProgressStats(
    val c1Taken: Int,
    val c2Taken: Int,
    val totalTaken: Int,
    val totalTarget: Int = 40,
    val percent: Int,
    val totalBloodCount: Int,
    val totalPatchChanges: Int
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

    fun getCycleSchedule(config: CareConfigEntity): CycleSchedule {
        val c1Start = parseDateOrNull(config.cycle1Start) ?: LocalDate.of(2026, 11, 25)
        val c1MedEnd = c1Start.plusDays(4)
        val c1End = c1Start.plusDays(20)
        val c2Start = parseDateOrNull(config.cycle2StartCustom) ?: c1Start.plusDays(21)
        val c2MedEnd = c2Start.plusDays(4)
        val c2End = c2Start.plusDays(20)
        val defaultFollowUpDue = c2End.plusDays(1)
        val customFollowUp = parseDateOrNull(config.followUpTargetCustom)
        return CycleSchedule(
            c1Start = c1Start,
            c1MedEnd = c1MedEnd,
            c1End = c1End,
            c2Start = c2Start,
            c2MedEnd = c2MedEnd,
            c2End = c2End,
            defaultFollowUpDue = defaultFollowUpDue,
            effectiveFollowUpDue = customFollowUp ?: defaultFollowUpDue,
            isFollowUpCustom = customFollowUp != null
        )
    }

    fun getEtoposideDayRole(date: LocalDate, sch: CycleSchedule): EtoposideDayRole {
        val d1 = ChronoUnit.DAYS.between(sch.c1Start, date).toInt()
        if (d1 in 0..20) {
            val dayNum = d1 + 1
            val isMed = dayNum <= 5
            return EtoposideDayRole(
                inCycle = true,
                cycle = 1,
                dayNum = dayNum,
                isMedDay = isMed,
                medDayIndex = if (isMed) dayNum else 0,
                restDayIndex = if (isMed) 0 else dayNum - 5,
                label = if (isMed) "第一疗程 服药D$dayNum/5" else "第一疗程 休息D${dayNum - 5}/16",
                shortBadge = if (isMed) "服药D$dayNum" else "休息D${dayNum - 5}"
            )
        }
        val d2 = ChronoUnit.DAYS.between(sch.c2Start, date).toInt()
        if (d2 in 0..20) {
            val dayNum = d2 + 1
            val isMed = dayNum <= 5
            return EtoposideDayRole(
                inCycle = true,
                cycle = 2,
                dayNum = dayNum,
                isMedDay = isMed,
                medDayIndex = if (isMed) dayNum else 0,
                restDayIndex = if (isMed) 0 else dayNum - 5,
                label = if (isMed) "第二疗程 服药D$dayNum/5" else "第二疗程 休息D${dayNum - 5}/16",
                shortBadge = if (isMed) "服药D$dayNum" else "休息D${dayNum - 5}"
            )
        }
        if (date.isBefore(sch.c1Start)) {
            return EtoposideDayRole(false, 0, 0, false, 0, 0, "疗程开始前", "疗程前")
        }
        if (date.isAfter(sch.c1End) && date.isBefore(sch.c2Start)) {
            return EtoposideDayRole(false, 0, 0, false, 0, 0, "疗程间隔顺延", "间隔期")
        }
        return EtoposideDayRole(false, 0, 0, false, 0, 0, "两疗程结束 · 待复诊", "复诊期")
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

        // Find latest patch strictly before targetDate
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
        val sch = getCycleSchedule(config)
        var c1 = 0
        for (i in 0..20) {
            c1 += recordsByDate[formatDateKey(sch.c1Start.plusDays(i.toLong()))]?.capsuleCount ?: 0
        }
        var c2 = 0
        for (i in 0..20) {
            c2 += recordsByDate[formatDateKey(sch.c2Start.plusDays(i.toLong()))]?.capsuleCount ?: 0
        }
        val total = c1 + c2
        val percent = ((total * 100.0) / 40.0).toInt().coerceIn(0, 100)
        val totalBlood = recordsByDate.values.count { it.bloodTest }
        val totalPatches = recordsByDate.values.count { it.patchCount > 0 }
        return CycleProgressStats(
            c1Taken = c1,
            c2Taken = c2,
            totalTaken = total,
            percent = percent,
            totalBloodCount = totalBlood,
            totalPatchChanges = totalPatches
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

    fun analyzeLatestBloodAlerts(records: List<DailyCareEntity>): List<BloodAlert> {
        val latest = records
            .filter { it.bloodTest && it.hasAnyBloodMetrics }
            .maxByOrNull { it.dateKey } ?: return emptyList()
        val date = parseDateOrNull(latest.dateKey) ?: return emptyList()
        val alerts = mutableListOf<BloodAlert>()
        latest.wbc?.let { v ->
            if (v < 3.0) {
                alerts.add(
                    BloodAlert(
                        date = date,
                        metric = "白细胞 (WBC)",
                        valueText = "${formatMetric(v)} ×10⁹/L",
                        isUrgent = v < 2.0,
                        guidance = if (v < 2.0) "白细胞明显偏低，建议尽快联系主治医生评估是否需要升白治疗，注意预防感染。" else "白细胞略偏低，请密切复查血常规并注意戴口罩防感染。"
                    )
                )
            }
        }
        latest.anc?.let { v ->
            if (v < 1.5) {
                alerts.add(
                    BloodAlert(
                        date = date,
                        metric = "中性粒细胞 (ANC)",
                        valueText = "${formatMetric(v)} ×10⁹/L",
                        isUrgent = v < 1.0,
                        guidance = if (v < 1.0) "中性粒细胞低于 1.0，感染风险较高，如伴发热请立即就医并联系主治医生。" else "中性粒细胞偏低，请按医嘱复查，保持清淡熟食。"
                    )
                )
            }
        }
        latest.plt?.let { v ->
            if (v < 100.0) {
                alerts.add(
                    BloodAlert(
                        date = date,
                        metric = "血小板 (PLT)",
                        valueText = "${formatMetric(v)} ×10⁹/L",
                        isUrgent = v < 50.0,
                        guidance = if (v < 50.0) "血小板低于 50，请避免磕碰、硬食并尽快联系医生处理。" else "血小板偏低，请留意牙龈或皮肤瘀点并按期复查。"
                    )
                )
            }
        }
        latest.hgb?.let { v ->
            if (v < 95.0) {
                alerts.add(
                    BloodAlert(
                        date = date,
                        metric = "血红蛋白 (HGB)",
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
        today: LocalDate = LocalDate.now()
    ): String {
        val sch = getCycleSchedule(config)
        val stats = computeProgressStats(config, recordsByDate)
        val fen = getFentanylStatusForDate(today, recordsByDate)
        val bloodRecords = recordsByDate.values.filter { it.bloodTest }.sortedBy { it.dateKey }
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
            appendLine("一、依托泊苷口服双疗程（4粒×5天，21天/疗程）")
            appendLine("• 第一疗程：${formatShortMD(sch.c1Start)}～${formatShortMD(sch.c1End)}（服药 ${formatShortMD(sch.c1Start)}～${formatShortMD(sch.c1MedEnd)}），已服 ${stats.c1Taken}/20 粒")
            appendLine("• 第二疗程：${formatShortMD(sch.c2Start)}～${formatShortMD(sch.c2End)}（服药 ${formatShortMD(sch.c2Start)}～${formatShortMD(sch.c2MedEnd)}），已服 ${stats.c2Taken}/20 粒")
            appendLine("• 双疗程总进度：${stats.totalTaken}/40 粒（${stats.percent}%）")
            appendLine("• 两疗程后复查：${formatChineseMDW(sch.effectiveFollowUpDue)}${if (config.followUpCompleted) "（已完成复诊：${config.followUpDate}）" else "（待复诊）"}")
            appendLine()
            appendLine("二、芬太尼透皮贴（2.5mg × 2片 = 5mg，每72小时更换）")
            appendLine("• 累计换贴记录：${stats.totalPatchChanges} 次")
            appendLine("• 当前状态：${fen.badgeText}")
            if (fen.lastDate != null) {
                appendLine("• 最近贴敷：${formatChineseMDW(fen.lastDate)}${if (fen.lastTimeLabel.isNotBlank()) " ${fen.lastTimeLabel}" else ""}${if (fen.lastSite.isNotBlank()) " · 部位：${fen.lastSite}" else ""}")
            }
            if (fen.nextChangeDate != null) {
                appendLine("• 下次换贴：${formatChineseMDW(fen.nextChangeDate)}${if (fen.recommendedNextSite.isNotBlank()) "（建议轮换：${fen.recommendedNextSite}）" else ""}")
            }
            appendLine()
            appendLine("三、血常规检查记录（共 ${bloodRecords.size} 次）")
            if (bloodRecords.isEmpty()) {
                appendLine("• 暂无血检记录")
            } else {
                bloodRecords.takeLast(8).forEach { r ->
                    val metrics = buildList {
                        r.wbc?.let { add("WBC ${formatMetric(it)}") }
                        r.anc?.let { add("ANC ${formatMetric(it)}") }
                        r.plt?.let { add("PLT ${formatMetric(it)}") }
                        r.hgb?.let { add("HGB ${formatMetric(it)}") }
                    }.joinToString("，")
                    val extra = listOf(metrics, r.bloodNotes).filter { it.isNotBlank() }.joinToString(" | ")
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
