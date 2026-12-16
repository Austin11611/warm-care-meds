package com.warmcare.meds.domain

import com.warmcare.meds.data.CareConstants
import java.time.LocalDate
import kotlin.math.abs

data class OcrLineBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val centerY: Float get() = (top + bottom) / 2f
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
}

data class ParsedLabMetricDraft(
    val metricName: String,
    val value: Double?,
    val notApplicable: Boolean = false,
    val unit: String = "",
    val refLow: Double? = null,
    val refHigh: Double? = null,
    val flag: String = "",
    val sourceTag: String = ""
)

data class MergedDraftsResult(
    val merged: List<ParsedLabMetricDraft>,
    val addedCount: Int,
    val deduplicatedCount: Int
)

data class ParsedLabReport(
    val detectedDate: String?,
    val metrics: List<ParsedLabMetricDraft>,
    val rawText: String
)

private data class KnownLabMetricSpec(
    val canonicalName: String,
    val defaultUnit: String,
    val defaultRefLow: Double?,
    val defaultRefHigh: Double?,
    val aliases: List<String>
)

/**
 * 医院抽血化验单（血常规 / 肝肾功能 / 电解质 / 肿瘤标志物 / 炎症凝血等）离线解析引擎。
 * 支持按 2D 行坐标重建表格行，也支持纯文本逐行解析。
 */
object LabReportParser {

    private val KNOWN_SPECS = listOf(
        // 血常规核心指标
        KnownLabMetricSpec(
            CareConstants.METRIC_WBC, "×10⁹/L", 3.5, 9.5,
            listOf("白细胞计数", "白细胞总数", "白细胞", "WBC")
        ),
        KnownLabMetricSpec(
            CareConstants.METRIC_ANC, "×10⁹/L", 1.8, 6.3,
            listOf("中性粒细胞绝对值", "中性粒细胞计数", "中性粒绝对值", "中性粒细胞数", "NEUT#", "NEU#", "ANC", "GRAN#")
        ),
        KnownLabMetricSpec(
            CareConstants.METRIC_PLT, "×10⁹/L", 125.0, 350.0,
            listOf("血小板计数", "血小板总数", "血小板", "PLT")
        ),
        KnownLabMetricSpec(
            CareConstants.METRIC_HGB, "g/L", 115.0, 150.0,
            listOf("血红蛋白浓度", "血红蛋白", "血色素", "HGB", "HB")
        ),
        KnownLabMetricSpec(
            "红细胞 (RBC)", "×10¹²/L", 3.8, 5.1,
            listOf("红细胞计数", "红细胞", "RBC")
        ),
        KnownLabMetricSpec(
            "中性粒细胞% (NEUT%)", "%", 40.0, 75.0,
            listOf("中性粒细胞百分比", "中性粒细胞比率", "中性粒细胞比值", "NEUT%", "NEU%", "GR%")
        ),
        KnownLabMetricSpec(
            "淋巴细胞绝对值 (LYM#)", "×10⁹/L", 1.1, 3.2,
            listOf("淋巴细胞绝对值", "淋巴细胞计数", "淋巴细胞数", "LYMPH#", "LYM#")
        ),
        KnownLabMetricSpec(
            "淋巴细胞% (LYM%)", "%", 20.0, 50.0,
            listOf("淋巴细胞百分比", "淋巴细胞比率", "淋巴细胞比值", "LYMPH%", "LYM%")
        ),
        KnownLabMetricSpec(
            "单核细胞绝对值 (MONO#)", "×10⁹/L", 0.1, 0.6,
            listOf("单核细胞绝对值", "单核细胞计数", "MONO#", "MON#")
        ),
        KnownLabMetricSpec(
            "红细胞压积 (HCT)", "%", 35.0, 45.0,
            listOf("红细胞压积", "红细胞比容", "血细胞比容", "HCT")
        ),
        // 炎症与凝血
        KnownLabMetricSpec(
            "超敏C反应蛋白 (hs-CRP)", "mg/L", 0.0, 3.0,
            listOf("超敏C反应蛋白", "超敏CRP", "全程C反应蛋白", "hs-CRP", "HS-CRP")
        ),
        KnownLabMetricSpec(
            "C反应蛋白 (CRP)", "mg/L", 0.0, 10.0,
            listOf("C反应蛋白", "C-反应蛋白", "CRP")
        ),
        KnownLabMetricSpec(
            "降钙素原 (PCT)", "ng/mL", 0.0, 0.05,
            listOf("降钙素原", "PCT")
        ),
        KnownLabMetricSpec(
            "D-二聚体 (D-Dimer)", "mg/L", 0.0, 0.5,
            listOf("D-二聚体", "D二聚体", "血浆D-二聚体", "D-Dimer", "DD")
        ),
        KnownLabMetricSpec(
            "纤维蛋白原 (FIB)", "g/L", 2.0, 4.0,
            listOf("纤维蛋白原", "FIB")
        ),
        // 肝功能
        KnownLabMetricSpec(
            "谷丙转氨酶 (ALT)", "U/L", 7.0, 40.0,
            listOf("丙氨酸氨基转移酶", "谷丙转氨酶", "ALT", "GPT")
        ),
        KnownLabMetricSpec(
            "谷草转氨酶 (AST)", "U/L", 13.0, 35.0,
            listOf("天门冬氨酸氨基转移酶", "天冬氨酸氨基转移酶", "谷草转氨酶", "AST", "GOT")
        ),
        KnownLabMetricSpec(
            "总胆红素 (TBIL)", "μmol/L", 0.0, 21.0,
            listOf("总胆红素", "TBIL", "T-BIL")
        ),
        KnownLabMetricSpec(
            "直接胆红素 (DBIL)", "μmol/L", 0.0, 6.8,
            listOf("直接胆红素", "DBIL", "D-BIL")
        ),
        KnownLabMetricSpec(
            "白蛋白 (ALB)", "g/L", 40.0, 55.0,
            listOf("白蛋白", "血清白蛋白", "ALB")
        ),
        KnownLabMetricSpec(
            "总蛋白 (TP)", "g/L", 65.0, 85.0,
            listOf("总蛋白", "血清总蛋白", "TP")
        ),
        KnownLabMetricSpec(
            "碱性磷酸酶 (ALP)", "U/L", 35.0, 100.0,
            listOf("碱性磷酸酶", "ALP", "AKP")
        ),
        KnownLabMetricSpec(
            "谷氨酰转移酶 (GGT)", "U/L", 7.0, 45.0,
            listOf("γ-谷氨酰转移酶", "谷氨酰转移酶", "谷氨酰转肽酶", "GGT")
        ),
        KnownLabMetricSpec(
            "乳酸脱氢酶 (LDH)", "U/L", 120.0, 250.0,
            listOf("乳酸脱氢酶", "LDH")
        ),
        // 肾功能 & 电解质
        KnownLabMetricSpec(
            "肌酐 (CREA)", "μmol/L", 41.0, 81.0,
            listOf("肌酐", "血肌酐", "血清肌酐", "CREA", "Cr", "CRE")
        ),
        KnownLabMetricSpec(
            "尿素 (UREA)", "mmol/L", 2.6, 7.5,
            listOf("尿素氮", "尿素", "血尿素", "UREA", "BUN")
        ),
        KnownLabMetricSpec(
            "尿酸 (UA)", "μmol/L", 155.0, 357.0,
            listOf("尿酸", "血尿酸", "UA")
        ),
        KnownLabMetricSpec(
            "血钾 (K)", "mmol/L", 3.5, 5.3,
            listOf("血清钾", "钾离子", "血钾", "钾", "K+")
        ),
        KnownLabMetricSpec(
            "血钠 (Na)", "mmol/L", 137.0, 147.0,
            listOf("血清钠", "钠离子", "血钠", "钠", "Na+")
        ),
        KnownLabMetricSpec(
            "血钙 (Ca)", "mmol/L", 2.11, 2.52,
            listOf("血清钙", "钙离子", "血钙", "总钙", "Ca")
        ),
        KnownLabMetricSpec(
            "血氯 (Cl)", "mmol/L", 99.0, 110.0,
            listOf("血清氯", "氯离子", "血氯", "氯", "Cl-")
        ),
        KnownLabMetricSpec(
            "血糖 (GLU)", "mmol/L", 3.9, 6.1,
            listOf("葡萄糖", "空腹血糖", "血糖", "GLU")
        ),
        // 常见肿瘤标志物（依托泊苷常见于小细胞肺癌/生殖细胞瘤等）
        KnownLabMetricSpec(
            "癌胚抗原 (CEA)", "ng/mL", 0.0, 5.0,
            listOf("癌胚抗原", "CEA")
        ),
        KnownLabMetricSpec(
            "神经元特异性烯醇化酶 (NSE)", "ng/mL", 0.0, 16.3,
            listOf("神经元特异性烯醇化酶", "烯醇化酶", "NSE")
        ),
        KnownLabMetricSpec(
            "胃泌素释放肽前体 (ProGRP)", "pg/mL", 0.0, 69.2,
            listOf("胃泌素释放肽前体", "ProGRP", "PROGRP")
        ),
        KnownLabMetricSpec(
            "细胞角蛋白19片段 (CYFRA21-1)", "ng/mL", 0.0, 3.3,
            listOf("细胞角蛋白19片段", "非小细胞肺癌相关抗原", "CYFRA21-1", "CYFRA211")
        ),
        KnownLabMetricSpec(
            "糖类抗原125 (CA125)", "U/mL", 0.0, 35.0,
            listOf("糖类抗原125", "CA125", "CA-125")
        ),
        KnownLabMetricSpec(
            "鳞状细胞癌抗原 (SCC)", "ng/mL", 0.0, 1.5,
            listOf("鳞状细胞癌抗原", "鳞癌抗原", "SCC")
        )
    )

    private val HEADER_NOISE_KEYWORDS = listOf(
        "姓名", "性别", "年龄", "科室", "病区", "床号", "样本号", "标本号", "条码",
        "申请医生", "检验者", "审核者", "打印时间", "采样时间", "报告时间", "接收时间",
        "核收时间", "送检时间", "门诊号", "住院号", "病历号", "临床诊断", "检验报告单",
        "检验科", "仅对本次", "此结果", "项目名称", "代号", "英文简称", "参考区间", "参考范围",
        "标本类型", "仪器型号", "联系电话", "页码", "第1页", "地址"
    )

    private val UNIT_REGEX = Regex(
        """(10\^[0-9]+/L|×10[⁹¹²0-9]+/L|x10\^?[0-9]+/L|g/L|mg/L|ug/L|μg/L|ng/mL|pg/mL|U/L|U/mL|IU/L|umol/L|μmol/L|mmol/L|fL|pg|%|s|秒|mm/h)""",
        RegexOption.IGNORE_CASE
    )

    private val RANGE_REGEX = Regex("""(\d+(?:\.\d+)?)\s*[-~～—–]\s*(\d+(?:\.\d+)?)""")
    private val UPPER_ONLY_RANGE_REGEX = Regex("""[<＜≤]\s*(\d+(?:\.\d+)?)""")
    private val DATE_EXTRACT_REGEX = Regex("""(202[4-9])\s*[-/.年]\s*(\d{1,2})\s*[-/.月]\s*(\d{1,2})""")

    fun canonicalizeMetricName(rawName: String): String {
        val cleaned = rawName.trim()
        val matched = matchKnownSpec(cleaned)
        return matched?.canonicalName ?: cleaned
    }

    fun defaultReferenceFor(metricName: String): Pair<Double?, Double?> {
        val matched = matchKnownSpec(metricName)
        return (matched?.defaultRefLow) to (matched?.defaultRefHigh)
    }

    fun defaultUnitFor(metricName: String): String {
        return matchKnownSpec(metricName)?.defaultUnit.orEmpty()
    }

    /**
     * 连续多张滚动/分页化验单截图智能追加合并与重叠行去重：
     * - 同名指标自动去重（保留已有数值或用新扫描的数值补全不适用/空值，并补全缺失的单位和参考区间）
     * - 新指标按顺序追加到列表末尾，并附带来源标记（如 "图1"、"图2"）
     */
    fun mergeDrafts(
        existing: List<ParsedLabMetricDraft>,
        incoming: List<ParsedLabMetricDraft>,
        sourceTag: String
    ): MergedDraftsResult {
        val result = existing.toMutableList()
        var added = 0
        var deduped = 0

        for (rawItem in incoming) {
            val canonical = canonicalizeMetricName(rawItem.metricName)
            if (canonical.isBlank()) continue
            val item = rawItem.copy(
                metricName = canonical,
                sourceTag = rawItem.sourceTag.ifBlank { sourceTag }
            )
            val existingIdx = result.indexOfFirst {
                it.metricName.equals(canonical, ignoreCase = true)
            }
            if (existingIdx < 0) {
                result.add(item)
                added++
            } else {
                deduped++
                val prev = result[existingIdx]
                val preferIncomingValue = (prev.notApplicable || prev.value == null) && (!item.notApplicable && item.value != null)
                val mergedValue = if (preferIncomingValue) item.value else prev.value
                val mergedNA = if (preferIncomingValue) false else prev.notApplicable
                val mergedUnit = prev.unit.ifBlank { item.unit }
                val mergedRefLow = prev.refLow ?: item.refLow
                val mergedRefHigh = prev.refHigh ?: item.refHigh
                val mergedFlag = when {
                    mergedNA || mergedValue == null -> ""
                    preferIncomingValue && item.flag.isNotBlank() -> item.flag
                    prev.flag.isNotBlank() -> prev.flag
                    mergedRefHigh != null && mergedValue > mergedRefHigh -> "H"
                    mergedRefLow != null && mergedValue < mergedRefLow -> "L"
                    else -> ""
                }
                result[existingIdx] = prev.copy(
                    value = mergedValue,
                    notApplicable = mergedNA,
                    unit = mergedUnit,
                    refLow = mergedRefLow,
                    refHigh = mergedRefHigh,
                    flag = mergedFlag
                )
            }
        }
        return MergedDraftsResult(
            merged = result,
            addedCount = added,
            deduplicatedCount = deduped
        )
    }

    fun parseFromSpatialBoxes(boxes: List<OcrLineBox>): ParsedLabReport {
        if (boxes.isEmpty()) return ParsedLabReport(null, emptyList(), "")

        val heights = boxes.map { it.height }.sorted()
        val medianH = heights[heights.size / 2].coerceAtLeast(10f)
        val rowThreshold = medianH * 0.65f

        val sorted = boxes.sortedBy { it.centerY }
        val rows = mutableListOf<MutableList<OcrLineBox>>()
        for (box in sorted) {
            val existing = rows.lastOrNull { row ->
                val avgY = row.map { it.centerY }.average().toFloat()
                abs(box.centerY - avgY) <= rowThreshold
            }
            if (existing != null) {
                existing.add(box)
            } else {
                rows.add(mutableListOf(box))
            }
        }

        val reconstructedLines = rows.map { row ->
            row.sortedBy { it.left }.joinToString("  ") { it.text.trim() }
        }
        return parseFromLines(reconstructedLines)
    }

    fun parseFromRawText(rawText: String): ParsedLabReport {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return parseFromLines(lines)
    }

    fun parseFromLines(lines: List<String>): ParsedLabReport {
        val rawJoined = lines.joinToString("\n")
        val detectedDate = detectReportDate(lines)
        val seenNames = LinkedHashSet<String>()
        val results = mutableListOf<ParsedLabMetricDraft>()

        for (line in lines) {
            val parsed = parseSingleRow(line) ?: continue
            if (seenNames.add(parsed.metricName)) {
                results.add(parsed)
            }
        }

        return ParsedLabReport(
            detectedDate = detectedDate,
            metrics = results,
            rawText = rawJoined
        )
    }

    private fun detectReportDate(lines: List<String>): String? {
        // Prefer lines mentioning 采样 / 检验 / 报告 / 送检
        val prioritized = lines.filter {
            it.contains("采样") || it.contains("报告") || it.contains("检验") || it.contains("送检") || it.contains("日期")
        } + lines

        for (line in prioritized) {
            val m = DATE_EXTRACT_REGEX.find(line) ?: continue
            val y = m.groupValues[1].toIntOrNull() ?: continue
            val mo = m.groupValues[2].toIntOrNull() ?: continue
            val d = m.groupValues[3].toIntOrNull() ?: continue
            val valid = runCatching { LocalDate.of(y, mo, d) }.getOrNull() ?: continue
            return CareScheduleEngine.formatDateKey(valid)
        }
        return null
    }

    private fun parseSingleRow(rawLine: String): ParsedLabMetricDraft? {
        val trimmed = rawLine.trim()
        if (trimmed.length < 3) return null
        if (HEADER_NOISE_KEYWORDS.any { trimmed.contains(it) }) return null
        // Skip lines that look purely like timestamps or IDs
        if (DATE_EXTRACT_REGEX.containsMatchIn(trimmed)) return null

        // Strip leading table row number like "1 ", "02.", "12)"
        val line = trimmed.replace(Regex("""^\d{1,2}\s*[.、)\s]\s*(?=[\u4e00-\u9fa5A-Za-z])"""), "")

        // Extract reference range (and remove it from value search space)
        var refLow: Double? = null
        var refHigh: Double? = null
        var lineWithoutRange = line
        val rangeMatch = RANGE_REGEX.find(line)
        if (rangeMatch != null) {
            refLow = rangeMatch.groupValues[1].toDoubleOrNull()
            refHigh = rangeMatch.groupValues[2].toDoubleOrNull()
            lineWithoutRange = line.removeRange(rangeMatch.range)
        } else {
            val upperMatch = UPPER_ONLY_RANGE_REGEX.find(line)
            if (upperMatch != null) {
                refLow = 0.0
                refHigh = upperMatch.groupValues[1].toDoubleOrNull()
                lineWithoutRange = line.removeRange(upperMatch.range)
            }
        }

        // Extract unit (and remove it so "10^9/L" doesn't get parsed as numeric value "10"!)
        val unitMatch = UNIT_REGEX.find(lineWithoutRange)
        val detectedUnit = unitMatch?.value.orEmpty()
        val lineForValue = if (unitMatch != null) {
            lineWithoutRange.removeRange(unitMatch.range)
        } else {
            lineWithoutRange
        }

        // First try known metric dictionary match
        val knownSpec = matchKnownSpec(lineForValue)

        // Find numeric measurement value
        // Mask digits embedded inside indicator names like "细胞角蛋白19片段", "CYFRA21-1", "CA125", "CA19-9", "B12"
        val cleanedForNum = lineForValue
            .replace(Regex("""(?i)(CYFRA\s*21-?1|CA\s*-?\s*\d{2,3}(?:-\d)?|IL-?\d+|CD\d+|Ig[GAMED]|B\d{1,2}|CK-?MB|T[34])"""), " ")
            .replace(Regex("""(?<=[\u4e00-\u9fa5A-Za-z])\d{1,3}(?:-\d{1,2})?(?=[\u4e00-\u9fa5A-Za-z])"""), " ")

        val valueRegex = Regex("""(?<![\d.])(\d{1,5}(?:\.\d{1,3})?)\s*([↑↓HhLl\*＋+－-]?)(?![\d.])""")
        val candidates = valueRegex.findAll(cleanedForNum).toList()
        if (candidates.isEmpty()) return null

        // Prefer standalone measurement numbers (separated from the indicator name on the left)
        val valueMatch = candidates.firstOrNull { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@firstOrNull false
            val prevChar = if (m.range.first > 0) cleanedForNum[m.range.first - 1] else ' '
            val separated = prevChar.isWhitespace() || prevChar in listOf(':', '：', '|', '\t', ')', '）')
            v < 50000.0 && m.range.first > 0 && separated
        } ?: candidates.firstOrNull { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@firstOrNull false
            v < 50000.0 && m.range.first > 0
        } ?: return null

        val value = valueMatch.groupValues[1].toDoubleOrNull() ?: return null
        val flagSymbol = valueMatch.groupValues[2]

        // Extract candidate metric name (text to the left of the value)
        val rawNamePart = cleanedForNum.substring(0, valueMatch.range.first)
            .replace(Regex("""[：:|\[\]()（）*↑↓]+$"""), "")
            .trim()

        val finalName: String
        val finalUnit: String
        val finalRefLow: Double?
        val finalRefHigh: Double?

        if (knownSpec != null) {
            finalName = knownSpec.canonicalName
            finalUnit = normalizeUnit(detectedUnit.ifBlank { knownSpec.defaultUnit })
            finalRefLow = refLow ?: knownSpec.defaultRefLow
            finalRefHigh = refHigh ?: knownSpec.defaultRefHigh
        } else {
            // Generic hospital indicator fallback: require at least 2 CJK chars or 2+ Latin letters
            val originalNamePart = lineForValue.substring(0, valueMatch.range.first.coerceAtMost(lineForValue.length))
                .replace(Regex("""[：:|\[\]*↑↓]+$"""), "")
                .trim()
            val cleanGeneric = originalNamePart.replace(Regex("""\s+"""), " ").trim()
            val hasChinese = cleanGeneric.count { it in '\u4e00'..'\u9fa5' } >= 2
            val hasAlpha = cleanGeneric.count { it in 'A'..'Z' || it in 'a'..'z' } >= 2
            if ((!hasChinese && !hasAlpha) || cleanGeneric.length > 26) return null
            // Require either a detected unit OR a reference range for unknown indicators to avoid random text noise
            if (detectedUnit.isBlank() && refLow == null && refHigh == null) return null

            finalName = cleanGeneric
            finalUnit = normalizeUnit(detectedUnit)
            finalRefLow = refLow
            finalRefHigh = refHigh
        }

        val computedFlag = when {
            flagSymbol.contains("↑") || flagSymbol.equals("H", ignoreCase = true) || line.contains("↑") -> "H"
            flagSymbol.contains("↓") || flagSymbol.equals("L", ignoreCase = true) || line.contains("↓") -> "L"
            finalRefHigh != null && value > finalRefHigh -> "H"
            finalRefLow != null && value < finalRefLow -> "L"
            else -> ""
        }

        return ParsedLabMetricDraft(
            metricName = finalName,
            value = value,
            notApplicable = false,
            unit = finalUnit,
            refLow = finalRefLow,
            refHigh = finalRefHigh,
            flag = computedFlag
        )
    }

    private fun matchKnownSpec(text: String): KnownLabMetricSpec? {
        val upper = text.uppercase()
        // Check longer Chinese/full aliases first, then exact word-boundary short English codes
        for (spec in KNOWN_SPECS) {
            for (alias in spec.aliases) {
                if (alias == "白蛋白" && Regex("""[前红球脂糖角微铁肌]白蛋白""").containsMatchIn(text)) {
                    continue
                }
                val isShortAscii = alias.all { it.code < 128 } && alias.length <= 5
                if (isShortAscii) {
                    val boundaryRegex = Regex("""(?<![A-Za-z0-9])${Regex.escape(alias.uppercase())}(?![A-Za-z0-9#%])""")
                    if (boundaryRegex.containsMatchIn(upper)) return spec
                } else {
                    if (upper.contains(alias.uppercase())) return spec
                }
            }
        }
        return null
    }

    private fun normalizeUnit(raw: String): String {
        val u = raw.trim()
        return when {
            u.matches(Regex("""(?i)x?10\^9/L""")) -> "×10⁹/L"
            u.matches(Regex("""(?i)x?10\^12/L""")) -> "×10¹²/L"
            u.equals("umol/L", ignoreCase = true) -> "μmol/L"
            u.equals("ug/L", ignoreCase = true) -> "μg/L"
            else -> u
        }
    }
}
