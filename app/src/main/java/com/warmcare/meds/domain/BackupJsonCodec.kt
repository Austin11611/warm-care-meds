package com.warmcare.meds.domain

import com.warmcare.meds.data.CareConfigEntity
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.data.ExtraFentanylPatch
import com.warmcare.meds.data.LabMetricEntity

data class ParsedBackupPayload(
    val config: CareConfigEntity,
    val records: List<DailyCareEntity>,
    val labMetrics: List<LabMetricEntity> = emptyList(),
    val sourceFormatLabel: String
)

/**
 * 100% 兼容原 Gemini HTML 网页版 (version 5) 的 JSON 备份编解码器。
 * v1.1.0 扩展支持 etoposideSkipped/etoposideSkipReason 及动态化验指标 labMetrics（含“不适用”）。
 */
object BackupJsonCodec {

    private val DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

    fun encodeExtraPatchesJson(list: List<ExtraFentanylPatch>): String {
        if (list.isEmpty()) return "[]"
        val sb = StringBuilder("[")
        list.forEachIndexed { idx, p ->
            if (idx > 0) sb.append(", ")
            sb.append("{")
            sb.append("\"id\": ${quote(p.id)}, ")
            sb.append("\"time\": ${quote(p.time)}, ")
            sb.append("\"doseMg\": ${if (p.doseMg % 1.0 == 0.0) p.doseMg.toInt() else p.doseMg}, ")
            sb.append("\"site\": ${quote(p.site)}, ")
            sb.append("\"reason\": ${quote(p.reason)}, ")
            sb.append("\"removed\": ${p.removed}, ")
            sb.append("\"removedAt\": ${quote(p.removedAt)}")
            sb.append("}")
        }
        sb.append("]")
        return sb.toString()
    }

    fun decodeExtraPatchesJson(rawJson: String?): List<ExtraFentanylPatch> {
        val text = rawJson?.trim().orEmpty()
        if (text.isEmpty() || text == "[]") return emptyList()
        return runCatching {
            val arr = MiniJsonParser(text).parseValue() as? List<*> ?: return emptyList()
            parseExtraPatchesList(arr)
        }.getOrDefault(emptyList())
    }

    private fun parseExtraPatchesList(rawList: List<*>?): List<ExtraFentanylPatch> {
        if (rawList.isNullOrEmpty()) return emptyList()
        return rawList.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val dose = m.doubleOrNull("doseMg")?.takeIf { it > 0 } ?: 2.5
            val time = m.str("time")
            val site = m.str("site")
            val reason = m.str("reason")
            val id = m.str("id").ifBlank { "ep_legacy_${idx}_${time}_${dose}" }
            ExtraFentanylPatch(
                id = id,
                time = time,
                doseMg = dose,
                site = site,
                reason = reason,
                removed = m.bool("removed", false),
                removedAt = m.str("removedAt")
            )
        }
    }

    fun mergeExtraPatches(
        existing: List<ExtraFentanylPatch>,
        incoming: List<ExtraFentanylPatch>
    ): List<ExtraFentanylPatch> {
        if (existing.isEmpty()) return incoming
        if (incoming.isEmpty()) return existing
        val map = LinkedHashMap<String, ExtraFentanylPatch>()
        fun keyOf(p: ExtraFentanylPatch): String =
            if (p.id.isNotBlank() && !p.id.startsWith("ep_legacy_")) p.id
            else "${p.time}|${p.doseMg}|${p.site}|${p.reason}"
        existing.forEach { map[keyOf(it)] = it }
        incoming.forEach { inc ->
            val k = keyOf(inc)
            val old = map[k]
            if (old == null) {
                map[k] = inc
            } else {
                val removed = old.removed || inc.removed
                map[k] = old.copy(
                    time = inc.time.ifBlank { old.time },
                    doseMg = if (inc.doseMg > 0) inc.doseMg else old.doseMg,
                    site = inc.site.ifBlank { old.site },
                    reason = mergeText(old.reason, inc.reason),
                    removed = removed,
                    removedAt = if (removed) inc.removedAt.ifBlank { old.removedAt } else ""
                )
            }
        }
        return map.values.toList()
    }

    fun exportToJson(
        config: CareConfigEntity,
        records: List<DailyCareEntity>,
        labMetrics: List<LabMetricEntity> = emptyList()
    ): String {
        val sb = StringBuilder(3072)
        sb.append("{\n")
        sb.append("  \"version\": 5,\n")
        sb.append("  \"appSource\": \"WarmCareMeds-Android-v1.4\",\n")
        sb.append("  \"dataRevision\": \"2026-11-27-v5-offline-fast\",\n")
        sb.append("  \"updatedAt\": ${config.updatedAt},\n")
        sb.append("  \"cycle1Start\": ${quote(config.cycle1Start)},\n")
        sb.append("  \"cycle2StartCustom\": ${quote(config.cycle2StartCustom)},\n")
        sb.append("  \"etoposideReminderTime\": ${quote(config.etoposideReminderTime)},\n")
        sb.append("  \"followUpCompleted\": ${config.followUpCompleted},\n")
        sb.append("  \"followUpDate\": ${quote(config.followUpDate)},\n")
        sb.append("  \"followUpTargetCustom\": ${quote(config.followUpTargetCustom)},\n")
        sb.append("  \"followUpChecklistCsv\": ${quote(config.followUpChecklistCsv)},\n")
        sb.append("  \"autoDownloadDaily\": true,\n")
        sb.append("  \"dailyRecords\": {\n")

        val labsByDate = labMetrics.groupBy { it.dateKey }
        val sorted = records.filter { !it.isEmpty || labsByDate.containsKey(it.dateKey) }.sortedBy { it.dateKey }
        sorted.forEachIndexed { idx, r ->
            sb.append("    ${quote(r.dateKey)}: {\n")
            sb.append("      \"capsules\": [${r.capsule1}, ${r.capsule2}, ${r.capsule3}, ${r.capsule4}],\n")
            sb.append("      \"capsuleTimes\": [${quote(r.capsuleTime1)}, ${quote(r.capsuleTime2)}, ${quote(r.capsuleTime3)}, ${quote(r.capsuleTime4)}],\n")
            sb.append("      \"etoposideSkipped\": ${r.etoposideSkipped},\n")
            sb.append("      \"etoposideSkipReason\": ${quote(r.etoposideSkipReason)},\n")
            sb.append("      \"patches\": [${r.patch1}, ${r.patch2}],\n")
            sb.append("      \"patchTimes\": [${quote(r.patchTime1)}, ${quote(r.patchTime2)}],\n")
            sb.append("      \"patchSite\": ${quote(r.patchSite)},\n")
            val extras = r.extraPatches
            if (extras.isNotEmpty()) {
                sb.append("      \"extraPatches\": ${encodeExtraPatchesJson(extras)},\n")
            }
            sb.append("      \"bloodTest\": ${r.bloodTest},\n")
            sb.append("      \"bloodTime\": ${quote(r.bloodTime)},\n")
            sb.append("      \"bloodNotes\": ${quote(r.bloodNotes)},\n")
            if (r.wbc != null) sb.append("      \"wbc\": ${r.wbc},\n")
            if (r.anc != null) sb.append("      \"anc\": ${r.anc},\n")
            if (r.plt != null) sb.append("      \"plt\": ${r.plt},\n")
            if (r.hgb != null) sb.append("      \"hgb\": ${r.hgb},\n")
            if (r.painScore != null) sb.append("      \"painScore\": ${r.painScore},\n")
            val dayLabs = labsByDate[r.dateKey].orEmpty()
            if (dayLabs.isNotEmpty()) {
                sb.append("      \"labMetrics\": [\n")
                dayLabs.forEachIndexed { lIdx, m ->
                    sb.append("        {")
                    sb.append("\"metricName\": ${quote(m.metricName)}, ")
                    sb.append("\"value\": ${m.value?.toString() ?: "null"}, ")
                    sb.append("\"notApplicable\": ${m.notApplicable}, ")
                    sb.append("\"unit\": ${quote(m.unit)}, ")
                    sb.append("\"refLow\": ${m.refLow?.toString() ?: "null"}, ")
                    sb.append("\"refHigh\": ${m.refHigh?.toString() ?: "null"}, ")
                    sb.append("\"refText\": ${quote(m.refText)}, ")
                    sb.append("\"refFromReport\": ${m.refFromReport}, ")
                    sb.append("\"flag\": ${quote(m.flag)}")
                    sb.append("}")
                    if (lIdx < dayLabs.lastIndex) sb.append(",")
                    sb.append("\n")
                }
                sb.append("      ],\n")
            }
            val symArr = r.symptoms.joinToString(", ") { quote(it) }
            sb.append("      \"symptoms\": [$symArr],\n")
            sb.append("      \"note\": ${quote(r.note)}\n")
            sb.append("    }")
            if (idx < sorted.lastIndex) sb.append(",")
            sb.append("\n")
        }

        sb.append("  }\n")
        sb.append("}")
        return sb.toString()
    }

    fun parseFromRawText(rawInput: String, fallbackConfig: CareConfigEntity = CareConfigEntity()): Result<ParsedBackupPayload> {
        return runCatching {
            val extracted = extractJsonObjectText(rawInput)
                ?: throw IllegalArgumentException("未在文本或文件中找到有效的 JSON 备份数据")
            val root = MiniJsonParser(extracted).parseValue() as? Map<*, *>
                ?: throw IllegalArgumentException("备份根节点不是有效的 JSON 对象")

            val actualRoot: Map<*, *> = if (root["payload"] is String && root["dailyRecords"] == null) {
                MiniJsonParser(root["payload"] as String).parseValue() as? Map<*, *>
                    ?: throw IllegalArgumentException("镜像备份负载格式无效")
            } else {
                root
            }

            val cycle1Raw = actualRoot.str("cycle1Start")
            val cycle2Raw = actualRoot.str("cycle2StartCustom")
            val reminderRaw = actualRoot.str("etoposideReminderTime")
            val followTargetRaw = actualRoot.str("followUpTargetCustom")

            val config = fallbackConfig.copy(
                id = 1,
                cycle1Start = if (DATE_REGEX.matches(cycle1Raw)) cycle1Raw else fallbackConfig.cycle1Start,
                cycle2StartCustom = if (DATE_REGEX.matches(cycle2Raw)) cycle2Raw else "",
                etoposideReminderTime = if (CareScheduleEngine.parseTimeOrNull(reminderRaw) != null) reminderRaw else fallbackConfig.etoposideReminderTime,
                followUpCompleted = actualRoot.bool("followUpCompleted", false),
                followUpDate = actualRoot.str("followUpDate"),
                followUpTargetCustom = if (DATE_REGEX.matches(followTargetRaw)) followTargetRaw else fallbackConfig.followUpTargetCustom,
                followUpChecklistCsv = actualRoot.str("followUpChecklistCsv").ifBlank { fallbackConfig.followUpChecklistCsv },
                updatedAt = (actualRoot["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )

            val recordsMap = actualRoot["dailyRecords"] as? Map<*, *>
                ?: throw IllegalArgumentException("备份中缺少 dailyRecords 字段，请确认这是本系统或原网页版导出的备份")

            val parsedRecords = mutableListOf<DailyCareEntity>()
            val parsedLabs = mutableListOf<LabMetricEntity>()

            recordsMap.forEach { (k, v) ->
                val dateKey = k?.toString()?.trim().orEmpty()
                if (!DATE_REGEX.matches(dateKey)) return@forEach
                val obj = v as? Map<*, *> ?: return@forEach

                val capsules = (obj["capsules"] as? List<*>)?.map { it == true } ?: emptyList()
                val capsuleTimes = (obj["capsuleTimes"] as? List<*>)?.map { it?.toString().orEmpty() } ?: emptyList()
                val patches = (obj["patches"] as? List<*>)?.map { it == true } ?: emptyList()
                val patchTimes = (obj["patchTimes"] as? List<*>)?.map { it?.toString().orEmpty() } ?: emptyList()
                val symptoms = (obj["symptoms"] as? List<*>)?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } } ?: emptyList()

                val bloodNotes = obj.str("bloodNotes")
                val wbc = obj.doubleOrNull("wbc") ?: extractMetricFromNotes(bloodNotes, listOf("白细胞", "WBC", "wbc"))
                val anc = obj.doubleOrNull("anc") ?: extractMetricFromNotes(bloodNotes, listOf("中性粒细胞", "中性粒", "ANC", "anc"))
                val plt = obj.doubleOrNull("plt") ?: extractMetricFromNotes(bloodNotes, listOf("血小板", "PLT", "plt"))
                val hgb = obj.doubleOrNull("hgb") ?: extractMetricFromNotes(bloodNotes, listOf("血红蛋白", "血色素", "HGB", "Hb", "hgb"))

                val dayLabsFromJson = (obj["labMetrics"] as? List<*>)?.mapNotNull { rawItem ->
                    val m = rawItem as? Map<*, *> ?: return@mapNotNull null
                    val name = m.str("metricName")
                    if (name.isBlank()) return@mapNotNull null
                    LabMetricEntity(
                        dateKey = dateKey,
                        metricName = name,
                        value = m.doubleOrNull("value"),
                        notApplicable = m.bool("notApplicable", false),
                        unit = m.str("unit"),
                        refLow = m.doubleOrNull("refLow"),
                        refHigh = m.doubleOrNull("refHigh"),
                        refText = m.str("refText"),
                        refFromReport = m.bool("refFromReport", false),
                        flag = m.str("flag")
                    )
                }.orEmpty()

                val dayMetricNames = dayLabsFromJson.map { it.metricName }.toMutableSet()
                parsedLabs.addAll(dayLabsFromJson)

                // Backfill legacy WBC/ANC/PLT/HGB into labMetrics if not already listed
                if (wbc != null && dayMetricNames.add(CareConstants.METRIC_WBC)) {
                    parsedLabs.add(LabMetricEntity(dateKey = dateKey, metricName = CareConstants.METRIC_WBC, value = wbc, unit = "×10⁹/L", refLow = 3.5, refHigh = 9.5))
                }
                if (anc != null && dayMetricNames.add(CareConstants.METRIC_ANC)) {
                    parsedLabs.add(LabMetricEntity(dateKey = dateKey, metricName = CareConstants.METRIC_ANC, value = anc, unit = "×10⁹/L", refLow = 1.8, refHigh = 6.3))
                }
                if (plt != null && dayMetricNames.add(CareConstants.METRIC_PLT)) {
                    parsedLabs.add(LabMetricEntity(dateKey = dateKey, metricName = CareConstants.METRIC_PLT, value = plt, unit = "×10⁹/L", refLow = 125.0, refHigh = 350.0))
                }
                if (hgb != null && dayMetricNames.add(CareConstants.METRIC_HGB)) {
                    parsedLabs.add(LabMetricEntity(dateKey = dateKey, metricName = CareConstants.METRIC_HGB, value = hgb, unit = "g/L", refLow = 115.0, refHigh = 150.0))
                }

                val entity = DailyCareEntity(
                    dateKey = dateKey,
                    capsule1 = capsules.getOrElse(0) { false },
                    capsule2 = capsules.getOrElse(1) { false },
                    capsule3 = capsules.getOrElse(2) { false },
                    capsule4 = capsules.getOrElse(3) { false },
                    capsuleTime1 = capsuleTimes.getOrElse(0) { "" },
                    capsuleTime2 = capsuleTimes.getOrElse(1) { "" },
                    capsuleTime3 = capsuleTimes.getOrElse(2) { "" },
                    capsuleTime4 = capsuleTimes.getOrElse(3) { "" },
                    patch1 = patches.getOrElse(0) { false },
                    patch2 = patches.getOrElse(1) { false },
                    patchTime1 = patchTimes.getOrElse(0) { "" },
                    patchTime2 = patchTimes.getOrElse(1) { "" },
                    patchSite = obj.str("patchSite"),
                    extraPatchesJson = encodeExtraPatchesJson(parseExtraPatchesList(obj["extraPatches"] as? List<*>)),
                    bloodTest = obj.bool("bloodTest", false) || dayLabsFromJson.isNotEmpty(),
                    bloodTime = obj.str("bloodTime"),
                    bloodNotes = bloodNotes,
                    wbc = wbc,
                    anc = anc,
                    plt = plt,
                    hgb = hgb,
                    painScore = (obj["painScore"] as? Number)?.toInt()?.coerceIn(0, 10),
                    symptomsCsv = symptoms.distinct().joinToString("|"),
                    note = obj.str("note"),
                    etoposideSkipped = obj.bool("etoposideSkipped", false),
                    etoposideSkipReason = obj.str("etoposideSkipReason")
                )
                if (!entity.isEmpty || dayLabsFromJson.isNotEmpty()) {
                    parsedRecords.add(entity)
                }
            }

            val sourceLabel = if (actualRoot.str("appSource").contains("WarmCareMeds")) {
                "暖程药记安卓端备份"
            } else {
                "原网页版 (HTML v5) 备份"
            }

            ParsedBackupPayload(
                config = config,
                records = parsedRecords.sortedBy { it.dateKey },
                labMetrics = parsedLabs,
                sourceFormatLabel = sourceLabel
            )
        }
    }

    fun mergeRecords(
        existing: Map<String, DailyCareEntity>,
        incoming: List<DailyCareEntity>
    ): List<DailyCareEntity> {
        val merged = existing.toMutableMap()
        incoming.forEach { inc ->
            val old = merged[inc.dateKey]
            if (old == null) {
                merged[inc.dateKey] = inc
            } else {
                val capFlags = (0..3).map { i -> old.capsules[i] || inc.capsules[i] }
                val capTimes = (0..3).map { i ->
                    when {
                        inc.capsuleTimes[i].isNotBlank() -> inc.capsuleTimes[i]
                        else -> old.capsuleTimes[i]
                    }
                }
                val patFlags = (0..1).map { i -> old.patches[i] || inc.patches[i] }
                val patTimes = (0..1).map { i ->
                    when {
                        inc.patchTimes[i].isNotBlank() -> inc.patchTimes[i]
                        else -> old.patchTimes[i]
                    }
                }
                val anyCap = capFlags.any { it }
                merged[inc.dateKey] = old.copy(
                    capsule1 = capFlags[0],
                    capsule2 = capFlags[1],
                    capsule3 = capFlags[2],
                    capsule4 = capFlags[3],
                    capsuleTime1 = capTimes[0],
                    capsuleTime2 = capTimes[1],
                    capsuleTime3 = capTimes[2],
                    capsuleTime4 = capTimes[3],
                    etoposideSkipped = if (anyCap) false else (old.etoposideSkipped || inc.etoposideSkipped),
                    etoposideSkipReason = mergeText(old.etoposideSkipReason, inc.etoposideSkipReason),
                    patch1 = patFlags[0],
                    patch2 = patFlags[1],
                    patchTime1 = patTimes[0],
                    patchTime2 = patTimes[1],
                    patchSite = inc.patchSite.ifBlank { old.patchSite },
                    extraPatchesJson = encodeExtraPatchesJson(mergeExtraPatches(old.extraPatches, inc.extraPatches)),
                    bloodTest = old.bloodTest || inc.bloodTest,
                    bloodTime = inc.bloodTime.ifBlank { old.bloodTime },
                    bloodNotes = mergeText(old.bloodNotes, inc.bloodNotes),
                    wbc = inc.wbc ?: old.wbc,
                    anc = inc.anc ?: old.anc,
                    plt = inc.plt ?: old.plt,
                    hgb = inc.hgb ?: old.hgb,
                    painScore = inc.painScore ?: old.painScore,
                    symptomsCsv = (old.symptoms + inc.symptoms).distinct().joinToString("|"),
                    note = mergeText(old.note, inc.note)
                )
            }
        }
        return merged.values.sortedBy { it.dateKey }
    }

    fun mergeLabMetrics(
        existing: List<LabMetricEntity>,
        incoming: List<LabMetricEntity>
    ): List<LabMetricEntity> {
        val map = LinkedHashMap<Pair<String, String>, LabMetricEntity>()
        existing.forEach { map[it.dateKey to it.metricName] = it }
        incoming.forEach { inc ->
            val key = inc.dateKey to inc.metricName
            val old = map[key]
            if (old == null || (old.notApplicable && !inc.notApplicable && inc.value != null) || inc.value != null) {
                val keepOldRef = old != null && old.refFromReport && !inc.refFromReport
                map[key] = inc.copy(
                    id = old?.id ?: 0L,
                    refLow = if (keepOldRef) old!!.refLow else (inc.refLow ?: old?.refLow),
                    refHigh = if (keepOldRef) old!!.refHigh else (inc.refHigh ?: old?.refHigh),
                    refText = if (keepOldRef) old!!.refText else inc.refText.ifBlank { old?.refText.orEmpty() },
                    refFromReport = inc.refFromReport || (old?.refFromReport == true)
                )
            }
        }
        return map.values.toList()
    }

    private fun mergeText(a: String, b: String): String {
        val tA = a.trim()
        val tB = b.trim()
        return when {
            tA.isEmpty() -> tB
            tB.isEmpty() -> tA
            tA == tB -> tA
            tB.contains(tA) -> tB
            tA.contains(tB) -> tA
            else -> "$tA；$tB"
        }
    }

    private fun extractMetricFromNotes(notes: String, keywords: List<String>): Double? {
        if (notes.isBlank()) return null
        for (kw in keywords) {
            val regex = Regex("""${Regex.escape(kw)}\s*[:：=\s]*([0-9]+(?:\.[0-9]+)?)""")
            val m = regex.find(notes)
            val parsed = m?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            if (parsed != null && parsed > 0) return parsed
        }
        return null
    }

    fun extractJsonObjectText(raw: String): String? {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private fun Map<*, *>.str(key: String): String = (this[key] as? String)?.trim().orEmpty()

    private fun Map<*, *>.bool(key: String, default: Boolean): Boolean = (this[key] as? Boolean) ?: default

    private fun Map<*, *>.doubleOrNull(key: String): Double? {
        return when (val v = this[key]) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull()
            else -> null
        }
    }

    private fun quote(s: String): String {
        val out = StringBuilder(s.length + 2)
        out.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        out.append(String.format("\\u%04x", ch.code))
                    } else {
                        out.append(ch)
                    }
                }
            }
        }
        out.append('"')
        return out.toString()
    }

    private class MiniJsonParser(private val text: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= text.length) throw IllegalArgumentException("JSON 提前结束")
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("位置 $pos 遇到非法字符 '${text[pos]}'")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (pos >= text.length || text[pos] != '"') {
                    throw IllegalArgumentException("位置 $pos 期望对象键名")
                }
                val key = parseString()
                skipWhitespace()
                if (pos >= text.length || text[pos] != ':') {
                    throw IllegalArgumentException("位置 $pos 期望冒号")
                }
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos >= text.length) throw IllegalArgumentException("JSON 对象未闭合")
                when (text[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("位置 $pos 期望逗号或 '}'")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (pos >= text.length) throw IllegalArgumentException("JSON 数组未闭合")
                when (text[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("位置 $pos 期望逗号或 ']'")
                }
            }
        }

        private fun parseString(): String {
            pos++
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) throw IllegalArgumentException("转义字符不完整")
                        when (val esc = text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) throw IllegalArgumentException("Unicode 转义不完整")
                                val hex = text.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("字符串未闭合")
        }

        private fun parseLiteral(expected: String, result: Any?): Any? {
            if (!text.startsWith(expected, pos)) {
                throw IllegalArgumentException("位置 $pos 期望 $expected")
            }
            pos += expected.length
            return result
        }

        private fun parseNumber(): Number {
            val start = pos
            if (text[pos] == '-') pos++
            while (pos < text.length && text[pos] in '0'..'9') pos++
            var isFloat = false
            if (pos < text.length && text[pos] == '.') {
                isFloat = true
                pos++
                while (pos < text.length && text[pos] in '0'..'9') pos++
            }
            if (pos < text.length && (text[pos] == 'e' || text[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < text.length && (text[pos] == '+' || text[pos] == '-')) pos++
                while (pos < text.length && text[pos] in '0'..'9') pos++
            }
            val raw = text.substring(start, pos)
            return if (isFloat) raw.toDouble() else raw.toLongOrNull() ?: raw.toDouble()
        }

        private fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }
    }
}
