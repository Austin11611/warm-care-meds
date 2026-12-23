package com.warmcare.meds.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.warmcare.meds.domain.BackupJsonCodec

data class ExtraFentanylPatch(
    val id: String,
    val time: String = "",
    val doseMg: Double = 2.5,
    val site: String = "",
    val reason: String = "",
    val removed: Boolean = false,
    val removedAt: String = ""
)

@Entity(tableName = "care_config")
data class CareConfigEntity(
    @PrimaryKey val id: Int = 1,
    val cycle1Start: String = "2026-11-25",
    val cycle2StartCustom: String = "",
    val etoposideReminderTime: String = "20:00",
    val followUpCompleted: Boolean = false,
    val followUpDate: String = "",
    val followUpTargetCustom: String = "",
    val followUpChecklistCsv: String = "",
    val remindersEnabled: Boolean = true,
    val etoposideReminderEnabled: Boolean = true,
    val fentanylReminderEnabled: Boolean = true,
    val followUpReminderEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_care_records")
data class DailyCareEntity(
    @PrimaryKey val dateKey: String,
    val capsule1: Boolean = false,
    val capsule2: Boolean = false,
    val capsule3: Boolean = false,
    val capsule4: Boolean = false,
    val capsuleTime1: String = "",
    val capsuleTime2: String = "",
    val capsuleTime3: String = "",
    val capsuleTime4: String = "",
    val patch1: Boolean = false,
    val patch2: Boolean = false,
    val patchTime1: String = "",
    val patchTime2: String = "",
    val patchSite: String = "",
    val bloodTest: Boolean = false,
    val bloodTime: String = "",
    val bloodNotes: String = "",
    val wbc: Double? = null,
    val anc: Double? = null,
    val plt: Double? = null,
    val hgb: Double? = null,
    val painScore: Int? = null,
    val symptomsCsv: String = "",
    val note: String = "",
    val etoposideSkipped: Boolean = false,
    val etoposideSkipReason: String = "",
    val extraPatchesJson: String = "[]"
) {
    val capsules: List<Boolean>
        get() = listOf(capsule1, capsule2, capsule3, capsule4)

    val capsuleTimes: List<String>
        get() = listOf(capsuleTime1, capsuleTime2, capsuleTime3, capsuleTime4)

    val capsuleCount: Int
        get() = capsules.count { it }

    val patches: List<Boolean>
        get() = listOf(patch1, patch2)

    val patchTimes: List<String>
        get() = listOf(patchTime1, patchTime2)

    val patchCount: Int
        get() = patches.count { it }

    val extraPatches: List<ExtraFentanylPatch>
        get() = BackupJsonCodec.decodeExtraPatchesJson(extraPatchesJson)

    val extraPatchCount: Int
        get() = extraPatches.size

    val totalPatchDoseMg: Double
        get() = patchCount * 2.5 + extraPatches.sumOf { it.doseMg }

    val symptoms: List<String>
        get() = if (symptomsCsv.isBlank()) emptyList() else symptomsCsv.split("|").filter { it.isNotBlank() }

    val hasAnyBloodMetrics: Boolean
        get() = wbc != null || anc != null || plt != null || hgb != null

    val isEmpty: Boolean
        get() = capsuleCount == 0 &&
            !etoposideSkipped &&
            etoposideSkipReason.isBlank() &&
            patchCount == 0 &&
            extraPatchesJson.let { it.isBlank() || it.trim() == "[]" } &&
            patchSite.isBlank() &&
            !bloodTest &&
            bloodNotes.isBlank() &&
            !hasAnyBloodMetrics &&
            painScore == null &&
            symptomsCsv.isBlank() &&
            note.isBlank()

    fun withCapsules(flags: List<Boolean>, times: List<String>): DailyCareEntity = copy(
        capsule1 = flags.getOrElse(0) { false },
        capsule2 = flags.getOrElse(1) { false },
        capsule3 = flags.getOrElse(2) { false },
        capsule4 = flags.getOrElse(3) { false },
        capsuleTime1 = times.getOrElse(0) { "" },
        capsuleTime2 = times.getOrElse(1) { "" },
        capsuleTime3 = times.getOrElse(2) { "" },
        capsuleTime4 = times.getOrElse(3) { "" }
    )

    fun withPatches(flags: List<Boolean>, times: List<String>, site: String = patchSite): DailyCareEntity = copy(
        patch1 = flags.getOrElse(0) { false },
        patch2 = flags.getOrElse(1) { false },
        patchTime1 = times.getOrElse(0) { "" },
        patchTime2 = times.getOrElse(1) { "" },
        patchSite = site
    )

    fun withExtraPatches(list: List<ExtraFentanylPatch>): DailyCareEntity = copy(
        extraPatchesJson = BackupJsonCodec.encodeExtraPatchesJson(list)
    )

    fun withSymptoms(list: List<String>): DailyCareEntity = copy(
        symptomsCsv = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|")
    )
}

@Entity(
    tableName = "lab_metric_entries",
    indices = [Index(value = ["dateKey", "metricName"], unique = true)]
)
data class LabMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val metricName: String,
    val value: Double? = null,
    val notApplicable: Boolean = false,
    val unit: String = "",
    val refLow: Double? = null,
    val refHigh: Double? = null,
    val refText: String = "",
    val refFromReport: Boolean = false,
    val flag: String = "" // "", "H", "L"
)

@Entity(tableName = "backup_snapshots")
data class BackupSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val reason: String,
    val payloadJson: String
)

object CareConstants {
    const val METRIC_WBC = "白细胞 (WBC)"
    const val METRIC_ANC = "中性粒细胞 (ANC)"
    const val METRIC_PLT = "血小板 (PLT)"
    const val METRIC_HGB = "血红蛋白 (HGB)"

    val CORE_BLOOD_METRICS = listOf(
        METRIC_WBC,
        METRIC_ANC,
        METRIC_PLT,
        METRIC_HGB
    )

    val SKIP_REASONS = listOf(
        "身体不适",
        "发热",
        "白细胞偏低",
        "恶心乏力",
        "遵医嘱暂缓",
        "忘记服药"
    )

    val SYMPTOM_TAGS = listOf(
        "精神良好",
        "食欲正常",
        "轻微乏力",
        "轻度恶心",
        "疼痛缓解佳",
        "有突破性疼痛",
        "睡眠安稳",
        "皮肤无过敏"
    )

    val SYMMETRIC_PATCH_SITES = listOf(
        "左胸 + 右胸（双侧胸前）",
        "左上臂 + 右上臂（双侧上臂）",
        "左肩背 + 右肩背（双侧肩背）",
        "左胸 + 左上臂",
        "右胸 + 右上臂"
    )

    val SINGLE_PATCH_SITES = listOf(
        "左胸前平坦处",
        "右胸前平坦处",
        "左上臂外侧",
        "右上臂外侧",
        "左肩背部",
        "右肩背部"
    )

    val ALL_PATCH_SITES = SYMMETRIC_PATCH_SITES + SINGLE_PATCH_SITES

    val EXTRA_PATCH_DOSES_MG = listOf(1.25, 2.5, 5.0)

    val EXTRA_PATCH_REASONS = listOf(
        "换贴期疼痛加剧",
        "突破性疼痛",
        "遵医嘱临时加贴",
        "旧贴脱落补贴"
    )

    val FOLLOW_UP_CHECKLIST_ITEMS = listOf(
        "整理近两疗程全部血常规化验单",
        "携带近期影像检查片子或报告",
        "核对两疗程依托泊苷实际服药天数",
        "记录芬太尼镇痛效果与突破性疼痛次数",
        "清点剩余胶囊与透皮贴数量以便续方"
    )

    fun defaultCalibratedConfig(): CareConfigEntity = CareConfigEntity(
        id = 1,
        cycle1Start = "2026-11-25",
        cycle2StartCustom = "",
        etoposideReminderTime = "20:00",
        followUpCompleted = false,
        followUpDate = "",
        followUpTargetCustom = "",
        followUpChecklistCsv = ""
    )

    fun defaultCalibratedRecords(): List<DailyCareEntity> = listOf(
        DailyCareEntity(
            dateKey = "2026-11-25",
            capsule1 = true,
            capsule2 = true,
            capsule3 = true,
            capsule4 = true,
            capsuleTime1 = "20:00",
            capsuleTime2 = "20:00",
            capsuleTime3 = "20:00",
            capsuleTime4 = "20:00",
            patch1 = true,
            patch2 = true,
            patchTime1 = "已贴",
            patchTime2 = "已贴",
            patchSite = "左胸 + 右胸（双侧胸前）",
            bloodTest = true,
            bloodTime = "已检",
            note = "11月25日第1天服依托泊苷4粒；芬太尼贴2片（周六11月28日换贴）；本周第1次血检。"
        ),
        DailyCareEntity(
            dateKey = "2026-11-26",
            capsule1 = true,
            capsule2 = true,
            capsule3 = true,
            capsule4 = true,
            capsuleTime1 = "20:00",
            capsuleTime2 = "20:00",
            capsuleTime3 = "20:00",
            capsuleTime4 = "20:00"
        )
    )
}
