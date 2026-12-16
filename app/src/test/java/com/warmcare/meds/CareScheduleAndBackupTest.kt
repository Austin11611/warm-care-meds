package com.warmcare.meds

import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.data.LabMetricEntity
import com.warmcare.meds.domain.BackupJsonCodec
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.FentanylStage
import com.warmcare.meds.domain.LabReportParser
import com.warmcare.meds.domain.OcrLineBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CareScheduleAndBackupTest {

    @Test
    fun twoCycleScheduleAndFollowUpDateMatchClinicalRegimen() {
        val cfg = CareConstants.defaultCalibratedConfig() // cycle1Start = 2026-11-25
        val sch = CareScheduleEngine.getCycleSchedule(cfg)

        assertEquals(LocalDate.of(2026, 11, 25), sch.c1Start)
        assertEquals(LocalDate.of(2026, 11, 29), sch.c1MedEnd) // 5 days
        assertEquals(LocalDate.of(2026, 12, 15), sch.c1End)    // 21 days total
        assertEquals(LocalDate.of(2026, 12, 16), sch.c2Start)  // +21 days
        assertEquals(LocalDate.of(2026, 12, 20), sch.c2MedEnd) // 5 days
        assertEquals(LocalDate.of(2027, 1, 5), sch.c2End)      // 42nd day
        assertEquals(LocalDate.of(2027, 1, 6), sch.effectiveFollowUpDue)
        assertEquals(0, sch.totalDelayDays)

        val day1 = CareScheduleEngine.getEtoposideDayRole(LocalDate.of(2026, 11, 25), sch)
        assertTrue(day1.inCycle && day1.isMedDay && day1.cycle == 1 && day1.medDayIndex == 1)

        val rest1 = CareScheduleEngine.getEtoposideDayRole(LocalDate.of(2026, 11, 30), sch)
        assertTrue(rest1.inCycle && !rest1.isMedDay && rest1.restDayIndex == 1)

        val c2Day3 = CareScheduleEngine.getEtoposideDayRole(LocalDate.of(2026, 12, 18), sch)
        assertTrue(c2Day3.inCycle && c2Day3.isMedDay && c2Day3.cycle == 2 && c2Day3.medDayIndex == 3)
    }

    @Test
    fun etoposideSkippedDaysShiftEntireCycleRestCycle2AndFollowUp() {
        val cfg = CareConstants.defaultCalibratedConfig() // 2026-11-25
        val records = mapOf(
            "2026-11-25" to DailyCareEntity(dateKey = "2026-11-25", capsule1 = true, capsule2 = true, capsule3 = true, capsule4 = true),
            "2026-11-26" to DailyCareEntity(dateKey = "2026-11-26", capsule1 = true, capsule2 = true, capsule3 = true, capsule4 = true),
            "2026-11-27" to DailyCareEntity(dateKey = "2026-11-27", etoposideSkipped = true, etoposideSkipReason = "白细胞偏低"),
            "2026-11-28" to DailyCareEntity(dateKey = "2026-11-28", etoposideSkipped = true, etoposideSkipReason = "遵医嘱暂缓")
        )

        val sch = CareScheduleEngine.getCycleSchedule(cfg, records)
        assertEquals(2, sch.c1DelayDays)
        assertEquals(2, sch.totalDelayDays)
        assertEquals(
            listOf(
                LocalDate.of(2026, 11, 25),
                LocalDate.of(2026, 11, 26),
                LocalDate.of(2026, 11, 29),
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 12, 1)
            ),
            sch.c1MedDates
        )
        assertEquals(LocalDate.of(2026, 12, 1), sch.c1MedEnd)
        assertEquals(LocalDate.of(2026, 12, 17), sch.c1End)   // shifted +2 days
        assertEquals(LocalDate.of(2026, 12, 18), sch.c2Start) // shifted +2 days
        assertEquals(LocalDate.of(2027, 1, 7), sch.c2End)     // shifted +2 days
        assertEquals(LocalDate.of(2027, 1, 8), sch.effectiveFollowUpDue) // shifted +2 days

        val skippedRole = CareScheduleEngine.getEtoposideDayRole(LocalDate.of(2026, 11, 27), sch, records)
        assertTrue(skippedRole.isSkippedDay)
        assertEquals("白细胞偏低", skippedRole.skipReason)

        val resumedRole = CareScheduleEngine.getEtoposideDayRole(LocalDate.of(2026, 11, 29), sch, records)
        assertTrue(resumedRole.isMedDay && resumedRole.medDayIndex == 3)
    }

    @Test
    fun laterResumptionAutomaticallyDelaysUnrecordedGapDay() {
        val cfg = CareConstants.defaultCalibratedConfig() // 2026-11-25
        // Patient took 11/25, missed 11/26 (without clicking skip), resumed 11/27
        val records = mapOf(
            "2026-11-25" to DailyCareEntity(dateKey = "2026-11-25", capsule1 = true, capsule2 = true, capsule3 = true, capsule4 = true),
            "2026-11-27" to DailyCareEntity(dateKey = "2026-11-27", capsule1 = true, capsule2 = true, capsule3 = true, capsule4 = true)
        )
        val sch = CareScheduleEngine.getCycleSchedule(cfg, records)
        assertEquals(1, sch.c1DelayDays)
        assertTrue(LocalDate.of(2026, 11, 26) in sch.c1SkippedDates)
        assertEquals(LocalDate.of(2026, 11, 30), sch.c1MedEnd)
        assertEquals(LocalDate.of(2027, 1, 7), sch.effectiveFollowUpDue)
    }

    @Test
    fun hospitalLabReportOcrParserExtractsKnownAndCustomIndicators() {
        val boxes = listOf(
            // Header with report date
            OcrLineBox("某某肿瘤医院检验报告单", 100f, 20f, 600f, 55f),
            OcrLineBox("姓名: 张某   采样日期: 2026-12-16 08:30", 80f, 70f, 700f, 100f),
            OcrLineBox("项目名称", 80f, 120f, 260f, 150f),
            OcrLineBox("结果", 350f, 120f, 430f, 150f),
            OcrLineBox("单位", 470f, 120f, 560f, 150f),
            OcrLineBox("参考区间", 610f, 120f, 760f, 150f),
            // Row 1: WBC
            OcrLineBox("1 白细胞计数 WBC", 80f, 170f, 300f, 200f),
            OcrLineBox("2.85 ↓", 350f, 172f, 440f, 202f),
            OcrLineBox("10^9/L", 470f, 171f, 560f, 201f),
            OcrLineBox("3.50-9.50", 610f, 170f, 750f, 200f),
            // Row 2: ANC
            OcrLineBox("2 中性粒细胞绝对值 NEUT#", 80f, 220f, 320f, 250f),
            OcrLineBox("1.42 L", 350f, 221f, 440f, 251f),
            OcrLineBox("10^9/L", 470f, 220f, 560f, 250f),
            OcrLineBox("1.80-6.30", 610f, 222f, 750f, 252f),
            // Row 3: CRP (high)
            OcrLineBox("C反应蛋白 CRP", 80f, 270f, 290f, 300f),
            OcrLineBox("18.6 ↑", 350f, 271f, 440f, 301f),
            OcrLineBox("mg/L", 470f, 270f, 540f, 300f),
            OcrLineBox("<10.0", 610f, 272f, 710f, 302f),
            // Row 4: Tumor marker CYFRA21-1 (number in name!)
            OcrLineBox("细胞角蛋白19片段 CYFRA21-1", 80f, 320f, 330f, 350f),
            OcrLineBox("4.12 ↑", 350f, 322f, 440f, 352f),
            OcrLineBox("ng/mL", 470f, 321f, 560f, 351f),
            OcrLineBox("0-3.3", 610f, 320f, 710f, 350f),
            // Row 5: Unlisted custom hospital indicator
            OcrLineBox("前白蛋白", 80f, 370f, 240f, 400f),
            OcrLineBox("185 ↓", 350f, 371f, 440f, 401f),
            OcrLineBox("mg/L", 470f, 370f, 550f, 400f),
            OcrLineBox("200-400", 610f, 372f, 740f, 402f)
        )

        val parsed = LabReportParser.parseFromSpatialBoxes(boxes)
        assertEquals("2026-12-16", parsed.detectedDate)
        assertEquals(5, parsed.metrics.size)

        val byName = parsed.metrics.associateBy { it.metricName }
        assertEquals(2.85, byName[CareConstants.METRIC_WBC]!!.value!!, 0.001)
        assertEquals("L", byName[CareConstants.METRIC_WBC]!!.flag)
        assertEquals("×10⁹/L", byName[CareConstants.METRIC_WBC]!!.unit)

        assertEquals(1.42, byName[CareConstants.METRIC_ANC]!!.value!!, 0.001)
        assertEquals("L", byName[CareConstants.METRIC_ANC]!!.flag)

        assertEquals(18.6, byName["C反应蛋白 (CRP)"]!!.value!!, 0.001)
        assertEquals("H", byName["C反应蛋白 (CRP)"]!!.flag)

        assertEquals(4.12, byName["细胞角蛋白19片段 (CYFRA21-1)"]!!.value!!, 0.001)
        assertEquals("H", byName["细胞角蛋白19片段 (CYFRA21-1)"]!!.flag)

        val custom = byName["前白蛋白"]
        assertNotNull(custom)
        assertEquals(185.0, custom!!.value!!, 0.001)
        assertEquals(200.0, custom.refLow!!, 0.001)
        assertEquals(400.0, custom.refHigh!!, 0.001)
        assertEquals("L", custom.flag)
    }

    @Test
    fun fentanyl72HourCountdownAndSiteRotationWorkAccurately() {
        val records = mapOf(
            "2026-11-25" to DailyCareEntity(
                dateKey = "2026-11-25",
                patch1 = true,
                patch2 = true,
                patchTime1 = "10:00",
                patchTime2 = "10:00",
                patchSite = "左胸 + 右胸（双侧胸前）"
            )
        )

        val day2 = CareScheduleEngine.getFentanylStatusForDate(
            targetDate = LocalDate.of(2026, 11, 26),
            recordsByDate = records,
            now = LocalDateTime.of(2026, 11, 26, 10, 0)
        )
        assertEquals(FentanylStage.WEARING, day2.stage)
        assertEquals(2, day2.dayIndex)
        assertEquals(48L, day2.remainingHours)
        assertEquals("左上臂 + 右上臂（双侧上臂）", day2.recommendedNextSite)
    }

    @Test
    fun backupRoundTripPreservesSkipFlagsAndNotApplicableLabMetrics() {
        val cfg = CareConstants.defaultCalibratedConfig()
        val recs = listOf(
            DailyCareEntity(dateKey = "2026-11-27", etoposideSkipped = true, etoposideSkipReason = "发热暂缓"),
            DailyCareEntity(dateKey = "2026-12-16", bloodTest = true, wbc = 4.1)
        )
        val labs = listOf(
            LabMetricEntity(dateKey = "2026-12-16", metricName = CareConstants.METRIC_WBC, value = 4.1, unit = "×10⁹/L", refLow = 3.5, refHigh = 9.5),
            LabMetricEntity(dateKey = "2026-12-16", metricName = "C反应蛋白 (CRP)", value = null, notApplicable = true, unit = "mg/L")
        )

        val json = BackupJsonCodec.exportToJson(cfg, recs, labs)
        val reparsed = BackupJsonCodec.parseFromRawText(json).getOrThrow()

        val rSkip = reparsed.records.first { it.dateKey == "2026-11-27" }
        assertTrue(rSkip.etoposideSkipped)
        assertEquals("发热暂缓", rSkip.etoposideSkipReason)

        val crp = reparsed.labMetrics.first { it.metricName == "C反应蛋白 (CRP)" }
        assertTrue(crp.notApplicable)
        assertEquals(null, crp.value)
        assertFalse(reparsed.labMetrics.first { it.metricName == CareConstants.METRIC_WBC }.notApplicable)
    }

    @Test
    fun continuousMultiScreenshotMergeAppendsAndDeduplicatesOverlappingRows() {
        // Screenshot 1 (top of hospital scroll report): WBC + ANC + PLT
        val shot1 = LabReportParser.parseFromLines(
            listOf(
                "采样日期: 2026-12-16",
                "白细胞计数 WBC  3.80  10^9/L  3.50-9.50",
                "中性粒细胞绝对值 NEUT#  1.95  10^9/L  1.80-6.30",
                "血小板计数 PLT  158  10^9/L  125-350"
            )
        )
        // Screenshot 2 (scrolled down, overlaps PLT and adds HGB + ALT + CRP)
        val shot2 = LabReportParser.parseFromLines(
            listOf(
                "血小板计数 PLT  158  10^9/L  125-350",
                "血红蛋白 HGB  112 ↓  g/L  115-150",
                "谷丙转氨酶 ALT  28  U/L  7-40",
                "C反应蛋白 CRP  14.2 ↑  mg/L  0-10"
            )
        )

        val step1 = LabReportParser.mergeDrafts(emptyList(), shot1.metrics, "图1")
        assertEquals(3, step1.addedCount)
        assertEquals(0, step1.deduplicatedCount)

        val step2 = LabReportParser.mergeDrafts(step1.merged, shot2.metrics, "图2")
        assertEquals(3, step2.addedCount)       // HGB, ALT, CRP added
        assertEquals(1, step2.deduplicatedCount) // overlapping PLT deduplicated!
        assertEquals(6, step2.merged.size)
        assertEquals("图1", step2.merged.first { it.metricName == CareConstants.METRIC_PLT }.sourceTag)
        assertEquals("图2", step2.merged.first { it.metricName == CareConstants.METRIC_HGB }.sourceTag)
        assertEquals("图2", step2.merged.first { it.metricName == "C反应蛋白 (CRP)" }.sourceTag)
    }

    @Test
    fun mobileMiniProgramTwoLineCardsNeverEmitFakeReferenceValueMetric() {
        // Mirrors real Chinese hospital WeChat Mini Program scroll screenshots:
        // - Top-left name, bottom-left "参考值：...", right-centered value grouped with 参考值 row (Layout B!)
        // - Top row name + value, bottom row "参考值：..." (Layout A!)
        // - Multi-gender range "参考值：男130-175 女115-150"
        // - Cut-off top edge showing ONLY "参考值：3.5-9.5  4.2" without a name above it
        val mobileLines = listOf(
            "参考值：3.50-9.50  4.20  10^9/L",          // Cut-off top card without name -> MUST NOT emit "参考值："
            "平均血红蛋白浓度",                          // Layout B: name alone on line 1
            "参考值：316-354  332  g/L",                // Layout B: value grouped on 参考值 line!
            "单核细胞绝对值  0.48  10^9/L",             // Layout A: name+value on line 1
            "参考值：0.10-0.60",                        // Layout A: pure 参考值 on line 2
            "血红蛋白",                                 // Layout B + multi-gender reference range!
            "参考值：男130-175 女115-150  108 ↓  g/L",
            "血小板分布宽度",                            // Layout C: 3 stacked lines
            "参考值：9.0-17.0",
            "12.4 fL",
            "视黄醇结合蛋白",                            // Custom unlisted indicator in Layout B!
            "参考值：25.0-70.0  19.8 ↓  mg/L"
        )

        val parsed = LabReportParser.parseFromLines(mobileLines)
        assertFalse(parsed.metrics.any { it.metricName.contains("参考") })
        assertEquals(5, parsed.metrics.size)

        val byName = parsed.metrics.associateBy { it.metricName }
        assertEquals(332.0, byName["平均血红蛋白浓度 (MCHC)"]!!.value!!, 0.001)
        assertEquals(316.0, byName["平均血红蛋白浓度 (MCHC)"]!!.refLow!!, 0.001)
        assertEquals(0.48, byName["单核细胞绝对值 (MONO#)"]!!.value!!, 0.001)
        assertEquals(108.0, byName[CareConstants.METRIC_HGB]!!.value!!, 0.001)
        assertEquals("L", byName[CareConstants.METRIC_HGB]!!.flag)
        assertEquals(12.4, byName["血小板分布宽度 (PDW)"]!!.value!!, 0.001)
        assertEquals(19.8, byName["视黄醇结合蛋白"]!!.value!!, 0.001)
        assertEquals("L", byName["视黄醇结合蛋白"]!!.flag)
    }
}
