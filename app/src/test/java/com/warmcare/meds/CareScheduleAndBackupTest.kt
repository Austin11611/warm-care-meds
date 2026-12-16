package com.warmcare.meds

import com.warmcare.meds.data.CareConfigEntity
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.domain.BackupJsonCodec
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.FentanylStage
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

        val day1 = CareScheduleEngine.getEtoposideDayRole(LocalDate.of(2026, 11, 25), sch)
        assertTrue(day1.inCycle && day1.isMedDay && day1.cycle == 1 && day1.medDayIndex == 1)

        val rest1 = CareScheduleEngine.getEtoposideDayRole(LocalDate.of(2026, 11, 30), sch)
        assertTrue(rest1.inCycle && !rest1.isMedDay && rest1.restDayIndex == 1)

        val c2Day3 = CareScheduleEngine.getEtoposideDayRole(LocalDate.of(2026, 12, 18), sch)
        assertTrue(c2Day3.inCycle && c2Day3.isMedDay && c2Day3.cycle == 2 && c2Day3.medDayIndex == 3)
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

        val dayDue = CareScheduleEngine.getFentanylStatusForDate(
            targetDate = LocalDate.of(2026, 11, 28),
            recordsByDate = records,
            now = LocalDateTime.of(2026, 11, 28, 10, 0)
        )
        assertEquals(FentanylStage.DUE_TODAY, dayDue.stage)
        assertEquals(LocalDate.of(2026, 11, 28), dayDue.nextChangeDate)

        val overdue = CareScheduleEngine.getFentanylStatusForDate(
            targetDate = LocalDate.of(2026, 11, 30),
            recordsByDate = records
        )
        assertEquals(FentanylStage.OVERDUE, overdue.stage)
    }

    @Test
    fun naturalWeekBloodCountAndAlertsDetectLowValues() {
        // 2026-11-25 (Wed) & 2026-11-28 (Sat) are in the same Mon 11/23 - Sun 11/29 week
        val records = mapOf(
            "2026-11-25" to DailyCareEntity(dateKey = "2026-11-25", bloodTest = true, wbc = 4.2, anc = 2.1, plt = 160.0),
            "2026-11-28" to DailyCareEntity(dateKey = "2026-11-28", bloodTest = true, wbc = 2.4, anc = 1.1, plt = 92.0)
        )
        val info = CareScheduleEngine.getNaturalWeekBloodInfo(LocalDate.of(2026, 11, 26), records)
        assertEquals(LocalDate.of(2026, 11, 23), info.monday)
        assertEquals(LocalDate.of(2026, 11, 29), info.sunday)
        assertEquals(2, info.count)

        val alerts = CareScheduleEngine.analyzeLatestBloodAlerts(records.values.toList())
        assertEquals(3, alerts.size)
        assertTrue(alerts.any { it.metric.contains("WBC") })
        assertTrue(alerts.any { it.metric.contains("ANC") })
        assertTrue(alerts.any { it.metric.contains("PLT") })
    }

    @Test
    fun importHtmlV5BackupEmbeddedInWeChatMessageAndRoundTrip() {
        val htmlV5WeChatMessage = """
            妈妈之前的备份记录：
            {
              "version": 5,
              "dataRevision": "2026-11-27-v5-offline-fast",
              "updatedAt": 1764230400000,
              "cycle1Start": "2026-11-25",
              "cycle2StartCustom": "2026-12-17",
              "etoposideReminderTime": "20:00",
              "followUpCompleted": false,
              "followUpDate": "",
              "dailyRecords": {
                "2026-11-25": {
                  "capsules": [true, true, true, true],
                  "capsuleTimes": ["20:00", "20:00", "20:00", "20:00"],
                  "patches": [true, true],
                  "patchTimes": ["09:30", "09:30"],
                  "patchSite": "左胸 + 右胸（双侧胸前）",
                  "bloodTest": true,
                  "bloodTime": "08:40",
                  "bloodNotes": "白细胞 4.6 血小板 185",
                  "symptoms": ["精神良好", "睡眠安稳"],
                  "note": "首日服药顺利"
                }
              }
            }
            转发保存
        """.trimIndent()

        val parsed = BackupJsonCodec.parseFromRawText(htmlV5WeChatMessage).getOrThrow()
        assertEquals("2026-11-25", parsed.config.cycle1Start)
        assertEquals("2026-12-17", parsed.config.cycle2StartCustom)
        assertEquals(1, parsed.records.size)

        val rec = parsed.records.first()
        assertEquals(4, rec.capsuleCount)
        assertEquals(2, rec.patchCount)
        assertEquals("左胸 + 右胸（双侧胸前）", rec.patchSite)
        assertTrue(rec.bloodTest)
        // Auto-extracted from freeform HTML bloodNotes!
        assertNotNull(rec.wbc)
        assertEquals(4.6, rec.wbc!!, 0.01)
        assertEquals(185.0, rec.plt!!, 0.01)
        assertEquals(listOf("精神良好", "睡眠安稳"), rec.symptoms)

        // Round-trip export -> import
        val exported = BackupJsonCodec.exportToJson(parsed.config, parsed.records)
        val reParsed = BackupJsonCodec.parseFromRawText(exported).getOrThrow()
        assertEquals(parsed.records.size, reParsed.records.size)
        assertEquals("首日服药顺利", reParsed.records.first().note)
    }

    @Test
    fun smartMergePreservesBothLocalAndImportedRecords() {
        val existing = mapOf(
            "2026-11-25" to DailyCareEntity(dateKey = "2026-11-25", capsule1 = true, capsule2 = true, note = "本地记录"),
            "2026-11-27" to DailyCareEntity(dateKey = "2026-11-27", bloodTest = true, bloodTime = "09:00")
        )
        val incoming = listOf(
            DailyCareEntity(
                dateKey = "2026-11-25",
                capsule1 = true,
                capsule2 = true,
                capsule3 = true,
                capsule4 = true,
                patch1 = true,
                patch2 = true,
                patchSite = "左胸 + 右胸（双侧胸前）",
                note = "网页旧备份"
            )
        )
        val merged = BackupJsonCodec.mergeRecords(existing, incoming).associateBy { it.dateKey }
        assertEquals(2, merged.size)
        assertEquals(4, merged["2026-11-25"]!!.capsuleCount)
        assertEquals(2, merged["2026-11-25"]!!.patchCount)
        assertTrue(merged["2026-11-25"]!!.note.contains("本地记录"))
        assertTrue(merged["2026-11-25"]!!.note.contains("网页旧备份"))
        assertTrue(merged["2026-11-27"]!!.bloodTest)
        assertFalse(merged["2026-11-27"]!!.isEmpty)
    }
}
