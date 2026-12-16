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
 * 医院抽血化验单（纸质报告单 + 微信小程序/医院App手机多行卡片截图）离线解析引擎。
 * v1.2.1 重点增强：
 * 1. 自动拼接手机端两行/三行卡片布局（如上方「指标名 + 数值」、下方「参考值：3.50-9.50」），绝不再把「参考值」误识为指标名；
 * 2. 自动拼接换行拆开的「指标名行 + 英文缩写/数值行」；
 * 3. 内置完整血常规五分类（24项）+ 肝肾功 + 电解质 + 凝血 + 肿瘤标志物共 58 项常见指标词典，同时兼容任意自定义项目。
 */
object LabReportParser {

    private val KNOWN_SPECS = listOf(
        // 血常规五分类（全套常见 24 项，长词/特定词排在短词前面）
        KnownLabMetricSpec(
            CareConstants.METRIC_WBC, "×10⁹/L", 3.5, 9.5,
            listOf("白细胞计数", "白细胞总数", "白细胞数目", "白细胞", "WBC")
        ),
        KnownLabMetricSpec(
            CareConstants.METRIC_ANC, "×10⁹/L", 1.8, 6.3,
            listOf("中性粒细胞绝对值", "中性粒细胞计数", "中性粒绝对值", "中性粒细胞数目", "中性粒细胞数", "NEUT#", "NEU#", "ANC", "GRAN#")
        ),
        KnownLabMetricSpec(
            "中性粒细胞% (NEUT%)", "%", 40.0, 75.0,
            listOf("中性粒细胞百分比", "中性粒细胞比率", "中性粒细胞比值", "NEUT%", "NEU%", "GR%")
        ),
        KnownLabMetricSpec(
            "淋巴细胞绝对值 (LYM#)", "×10⁹/L", 1.1, 3.2,
            listOf("淋巴细胞绝对值", "淋巴细胞计数", "淋巴细胞数目", "淋巴细胞数", "LYMPH#", "LYM#")
        ),
        KnownLabMetricSpec(
            "淋巴细胞% (LYM%)", "%", 20.0, 50.0,
            listOf("淋巴细胞百分比", "淋巴细胞比率", "淋巴细胞比值", "LYMPH%", "LYM%")
        ),
        KnownLabMetricSpec(
            "单核细胞绝对值 (MONO#)", "×10⁹/L", 0.1, 0.6,
            listOf("单核细胞绝对值", "单核细胞计数", "单核细胞数目", "单核细胞数", "MONO#", "MON#")
        ),
        KnownLabMetricSpec(
            "单核细胞% (MONO%)", "%", 3.0, 10.0,
            listOf("单核细胞百分比", "单核细胞比率", "单核细胞比值", "MONO%", "MON%")
        ),
        KnownLabMetricSpec(
            "嗜酸性粒细胞绝对值 (EOS#)", "×10⁹/L", 0.02, 0.52,
            listOf("嗜酸性粒细胞绝对值", "嗜酸性粒细胞计数", "嗜酸粒细胞绝对值", "嗜酸性粒细胞数目", "EO#", "EOS#")
        ),
        KnownLabMetricSpec(
            "嗜酸性粒细胞% (EOS%)", "%", 0.4, 8.0,
            listOf("嗜酸性粒细胞百分比", "嗜酸性粒细胞比率", "嗜酸粒细胞百分比", "EO%", "EOS%")
        ),
        KnownLabMetricSpec(
            "嗜碱性粒细胞绝对值 (BASO#)", "×10⁹/L", 0.0, 0.06,
            listOf("嗜碱性粒细胞绝对值", "嗜碱性粒细胞计数", "嗜碱粒细胞绝对值", "嗜碱性粒细胞数目", "BASO#", "BA#")
        ),
        KnownLabMetricSpec(
            "嗜碱性粒细胞% (BASO%)", "%", 0.0, 1.0,
            listOf("嗜碱性粒细胞百分比", "嗜碱性粒细胞比率", "嗜碱粒细胞百分比", "BASO%", "BA%")
        ),
        KnownLabMetricSpec(
            "平均血红蛋白浓度 (MCHC)", "g/L", 316.0, 354.0,
            listOf("平均血红蛋白浓度", "平均红细胞血红蛋白浓度", "红细胞平均血红蛋白浓度", "MCHC")
        ),
        KnownLabMetricSpec(
            "平均血红蛋白量 (MCH)", "pg", 27.0, 34.0,
            listOf("平均血红蛋白含量", "平均血红蛋白量", "平均红细胞血红蛋白含量", "平均红细胞血红蛋白量", "MCH")
        ),
        KnownLabMetricSpec(
            "平均红细胞体积 (MCV)", "fL", 82.0, 100.0,
            listOf("平均红细胞体积", "红细胞平均体积", "MCV")
        ),
        KnownLabMetricSpec(
            "红细胞分布宽度CV (RDW-CV)", "%", 11.6, 14.8,
            listOf("红细胞分布宽度CV", "红细胞分布宽度变异系数", "RDW-CV", "RDWCV")
        ),
        KnownLabMetricSpec(
            "红细胞分布宽度SD (RDW-SD)", "fL", 37.0, 54.0,
            listOf("红细胞分布宽度SD", "红细胞分布宽度标准差", "RDW-SD", "RDWSD")
        ),
        KnownLabMetricSpec(
            "红细胞压积 (HCT)", "%", 35.0, 45.0,
            listOf("红细胞压积", "红细胞比容", "血细胞比容", "红细胞比积", "HCT")
        ),
        KnownLabMetricSpec(
            CareConstants.METRIC_HGB, "g/L", 115.0, 150.0,
            listOf("血红蛋白浓度", "血红蛋白测定", "血红蛋白", "血色素", "HGB", "HB")
        ),
        KnownLabMetricSpec(
            "红细胞 (RBC)", "×10¹²/L", 3.8, 5.1,
            listOf("红细胞计数", "红细胞数目", "红细胞", "RBC")
        ),
        KnownLabMetricSpec(
            "血小板平均体积 (MPV)", "fL", 7.4, 12.5,
            listOf("平均血小板体积", "血小板平均体积", "MPV")
        ),
        KnownLabMetricSpec(
            "血小板分布宽度 (PDW)", "fL", 9.0, 17.0,
            listOf("血小板分布宽度", "PDW")
        ),
        KnownLabMetricSpec(
            "血小板压积 (血小板比容)", "%", 0.11, 0.28,
            listOf("血小板压积", "血小板比容", "血小板比积")
        ),
        KnownLabMetricSpec(
            "大血小板比率 (P-LCR)", "%", 13.0, 43.0,
            listOf("大型血小板比率", "大血小板比率", "大血小板比例", "P-LCR", "PLCR")
        ),
        KnownLabMetricSpec(
            CareConstants.METRIC_PLT, "×10⁹/L", 125.0, 350.0,
            listOf("血小板计数", "血小板总数", "血小板数目", "血小板", "PLT")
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
        KnownLabMetricSpec(
            "凝血酶原时间 (PT)", "s", 9.4, 12.5,
            listOf("凝血酶原时间", "PT")
        ),
        KnownLabMetricSpec(
            "国际标准化比值 (INR)", "", 0.8, 1.2,
            listOf("国际标准化比值", "凝血酶原国际标准化比值", "INR")
        ),
        KnownLabMetricSpec(
            "活化部分凝血活酶时间 (APTT)", "s", 25.0, 36.5,
            listOf("活化部分凝血活酶时间", "部分凝血活酶时间", "APTT")
        ),
        KnownLabMetricSpec(
            "凝血酶时间 (TT)", "s", 10.3, 16.6,
            listOf("凝血酶时间", "TT")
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
            "直接胆红素 (DBIL)", "μmol/L", 0.0, 6.8,
            listOf("直接胆红素", "结合胆红素", "DBIL", "D-BIL")
        ),
        KnownLabMetricSpec(
            "间接胆红素 (IBIL)", "μmol/L", 0.0, 14.0,
            listOf("间接胆红素", "非结合胆红素", "IBIL", "I-BIL")
        ),
        KnownLabMetricSpec(
            "总胆红素 (TBIL)", "μmol/L", 0.0, 21.0,
            listOf("总胆红素", "TBIL", "T-BIL")
        ),
        KnownLabMetricSpec(
            "总胆汁酸 (TBA)", "μmol/L", 0.0, 10.0,
            listOf("总胆汁酸", "TBA")
        ),
        KnownLabMetricSpec(
            "白球比 (A/G)", "", 1.2, 2.4,
            listOf("白球比", "白蛋白/球蛋白", "A/G")
        ),
        KnownLabMetricSpec(
            "球蛋白 (GLB)", "g/L", 20.0, 40.0,
            listOf("球蛋白", "血清球蛋白", "GLB")
        ),
        KnownLabMetricSpec(
            "白蛋白 (ALB)", "g/L", 40.0, 55.0,
            listOf("血清白蛋白", "白蛋白", "ALB")
        ),
        KnownLabMetricSpec(
            "总蛋白 (TP)", "g/L", 65.0, 85.0,
            listOf("血清总蛋白", "总蛋白", "TP")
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
            "估算肾小球滤过率 (eGFR)", "mL/min", 90.0, 150.0,
            listOf("估算肾小球滤过率", "肾小球滤过率", "eGFR", "EGFR")
        ),
        KnownLabMetricSpec(
            "肌酐 (CREA)", "μmol/L", 41.0, 81.0,
            listOf("血清肌酐", "血肌酐", "肌酐", "CREA", "Cr", "CRE")
        ),
        KnownLabMetricSpec(
            "尿素 (UREA)", "mmol/L", 2.6, 7.5,
            listOf("尿素氮", "血尿素", "尿素", "UREA", "BUN")
        ),
        KnownLabMetricSpec(
            "尿酸 (UA)", "μmol/L", 155.0, 357.0,
            listOf("血尿酸", "尿酸", "UA")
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
            listOf("空腹血糖", "葡萄糖", "血糖", "GLU")
        ),
        // 常见肿瘤标志物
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
        "检验科", "仅对本次", "此结果", "项目名称", "代号", "英文简称",
        "标本类型", "仪器型号", "联系电话", "页码", "第1页", "地址", "报告解读", "查看历史", "趋势图"
    )

    // Lines that carry ONLY reference range metadata for the metric card directly above them!
    private val REFERENCE_LINE_REGEX = Regex(
        """^\s*(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围|参考标准|参考)\s*[:：]?.*"""
    )

    private val FORBIDDEN_METRIC_NAME_PREFIXES = listOf(
        "参考值", "参考范围", "参考区间", "正常值", "正常范围", "参考",
        "检验结果", "检测结果", "结果", "单位", "提示", "状态", "异常",
        "男", "女", "成人", "儿童", "项目", "指标", "标准"
    )

    private val UNIT_REGEX = Regex(
        """(10\^[0-9]+/L|×10[⁹¹²0-9]+/L|x10\^?[0-9]+/L|g/L|mg/L|ug/L|μg/L|ng/mL|pg/mL|U/L|U/mL|IU/L|umol/L|μmol/L|mmol/L|mL/min|fL|pg|%|s|秒|mm/h)""",
        RegexOption.IGNORE_CASE
    )

    private val RANGE_REGEX = Regex("""(\d+(?:\.\d+)?)\s*[-~～—–]\s*(\d+(?:\.\d+)?)""")
    private val UPPER_ONLY_RANGE_REGEX = Regex("""[<＜≤]\s*(\d+(?:\.\d+)?)""")
    private val LOWER_ONLY_RANGE_REGEX = Regex("""[>＞≥]\s*(\d+(?:\.\d+)?)""")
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

        // Step 1: Stitch mobile 2-line / 3-line hospital report cards!
        // e.g. Line 1: "平均血红蛋白浓度   332" + Line 2: "参考值：316-354 g/L"
        // or   Line 1: "白细胞计数" + Line 2: "WBC  4.52 ×10^9/L" + Line 3: "参考值：3.50-9.50"
        val stitchedLines = stitchMobileCardLines(lines)

        val seenNames = LinkedHashSet<String>()
        val results = mutableListOf<ParsedLabMetricDraft>()

        for (line in stitchedLines) {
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

    private fun stitchMobileCardLines(lines: List<String>): List<String> {
        val stitched = mutableListOf<String>()

        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) continue

            // Case 1: Line begins with "参考值/参考范围/参考区间" (even if right-aligned Value got grouped on this same Y-row!)
            // Attach it to the preceding metric line unless the preceding line already has a reference clause attached.
            if (isReferenceStartLine(line)) {
                if (stitched.isNotEmpty() && !isHeaderNoiseLine(stitched.last()) && !hasReferenceClause(stitched.last())) {
                    stitched[stitched.lastIndex] = "${stitched.last()}  $line"
                }
                continue
            }

            // Case 2: Previous line still lacks a standalone measured value (orphan name or "Name + 参考值：..."),
            // and current line starts with a number or short English code + number (e.g. "4.52 ↑ 10^9/L" or "WBC 4.52")
            if (stitched.isNotEmpty() && looksLikeLineMissingValue(stitched.last()) && looksLikeValueContinuation(line)) {
                stitched[stitched.lastIndex] = "${stitched.last()}  $line"
                continue
            }

            stitched.add(line)
        }
        return stitched
    }

    private fun isHeaderNoiseLine(line: String): Boolean {
        return HEADER_NOISE_KEYWORDS.any { line.contains(it) } || DATE_EXTRACT_REGEX.containsMatchIn(line)
    }

    private fun isReferenceStartLine(line: String): Boolean {
        if (REFERENCE_LINE_REGEX.matches(line)) return true
        if (Regex("""^\s*(?:男|女|成人|儿童)?\s*[:：]?\s*\d+(?:\.\d+)?\s*[-~～—–]\s*\d+(?:\.\d+)?.*""").matches(line)) {
            return true
        }
        return false
    }

    private fun hasReferenceClause(line: String): Boolean {
        return Regex("""(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围)""").containsMatchIn(line)
    }

    private fun looksLikeLineMissingValue(line: String): Boolean {
        if (isHeaderNoiseLine(line) || isReferenceStartLine(line)) return false
        val withoutRef = stripReferenceClausesAndExtractRange(line).first.trim()
        if (withoutRef.length !in 2..26) return false
        val hasChinese = withoutRef.count { it in '\u4e00'..'\u9fa5' } >= 2
        if (!hasChinese) return false
        val strippedCode = withoutRef
            .replace(Regex("""(?i)(CYFRA\s*21-?1|CA\s*-?\s*\d{2,3}(?:-\d)?|IL-?\d+|B\d{1,2})"""), "")
            .replace(Regex("""(?<=[\u4e00-\u9fa5A-Za-z])\d{1,3}(?=[\u4e00-\u9fa5A-Za-z])"""), "")
        return !Regex("""(?<![\d.])\d+(?:\.\d+)?""").containsMatchIn(strippedCode)
    }

    private fun looksLikeValueContinuation(line: String): Boolean {
        if (isHeaderNoiseLine(line) || isReferenceStartLine(line)) return false
        return Regex("""^\s*(?:[A-Za-z][A-Za-z0-9#%/-]{0,10}\s+)?\d{1,5}(?:\.\d{1,3})?""").containsMatchIn(line)
    }

    /**
     * 精准剥离行内「参考值：3.50-9.50」「参考范围：男130-175 女115-150」「参考值：<10.0」等片段，
     * 而不吞掉排在同一行右侧的真实检验结果数值（解决微信/医院小程序右侧居中数值与参考值同行的错位问题）。
     */
    private fun stripReferenceClausesAndExtractRange(input: String): Triple<String, Double?, Double?> {
        var text = input
        var refLow: Double? = null
        var refHigh: Double? = null

        // Pattern matching labeled reference segments (including optional multi-gender ranges)
        val labeledRefRegex = Regex(
            """(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围|参考标准)\s*[:：]?\s*(?:(?:(?:男|女|成人|儿童)\s*[:：]?\s*)?(?:\d+(?:\.\d+)?\s*[-~～—–]\s*\d+(?:\.\d+)?|[<＜≤>＞≥]\s*\d+(?:\.\d+)?)\s*[,，;；/]*\s*)+"""
        )
        labeledRefRegex.findAll(text).forEach { m ->
            val seg = m.value
            if (refLow == null && refHigh == null) {
                RANGE_REGEX.find(seg)?.let { rm ->
                    refLow = rm.groupValues[1].toDoubleOrNull()
                    refHigh = rm.groupValues[2].toDoubleOrNull()
                } ?: UPPER_ONLY_RANGE_REGEX.find(seg)?.let { um ->
                    refLow = 0.0
                    refHigh = um.groupValues[1].toDoubleOrNull()
                } ?: LOWER_ONLY_RANGE_REGEX.find(seg)?.let { lm ->
                    refLow = lm.groupValues[1].toDoubleOrNull()
                }
            }
        }
        text = labeledRefRegex.replace(text, " ")

        // Remove any leftover bare "参考值:" label without numeric range (e.g. "参考值：阴性" or cut-off label)
        text = text.replace(Regex("""(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围|参考标准)\s*[:：]?\s*(?:阴性|阳性|正常)?"""), " ")

        // Also extract & remove any remaining unlabeled numeric ranges like "3.50-9.50" or "<10.0"
        if (refLow == null && refHigh == null) {
            RANGE_REGEX.find(text)?.let { rm ->
                refLow = rm.groupValues[1].toDoubleOrNull()
                refHigh = rm.groupValues[2].toDoubleOrNull()
            } ?: UPPER_ONLY_RANGE_REGEX.find(text)?.let { um ->
                refLow = 0.0
                refHigh = um.groupValues[1].toDoubleOrNull()
            } ?: LOWER_ONLY_RANGE_REGEX.find(text)?.let { lm ->
                refLow = lm.groupValues[1].toDoubleOrNull()
            }
        }
        text = RANGE_REGEX.replace(text, " ")
        text = UPPER_ONLY_RANGE_REGEX.replace(text, " ")
        text = LOWER_ONLY_RANGE_REGEX.replace(text, " ")

        return Triple(text.replace(Regex("""\s+"""), " ").trim(), refLow, refHigh)
    }

    private fun detectReportDate(lines: List<String>): String? {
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
        if (isHeaderNoiseLine(trimmed)) return null
        if (isReferenceStartLine(trimmed)) return null

        // Strip leading table row number like "1 ", "02.", "12)"
        val line = trimmed.replace(Regex("""^\d{1,2}\s*[.、)\s]\s*(?=[\u4e00-\u9fa5A-Za-z])"""), "")

        // Extract unit BEFORE stripping reference clause (in case unit was placed right after reference range)
        val unitMatchInFull = UNIT_REGEX.find(line)
        val detectedUnit = unitMatchInFull?.value.orEmpty()

        // Precisely remove reference ranges & labels ("参考值：3.50-9.50") while keeping right-column result values intact!
        val (withoutRef, refLow, refHigh) = stripReferenceClausesAndExtractRange(line)
        if (withoutRef.isBlank()) return null

        val lineForValue = UNIT_REGEX.replace(withoutRef, " ").replace(Regex("""\s+"""), " ").trim()

        // Match known metric dictionary on the main metric part
        val knownSpec = matchKnownSpec(lineForValue)

        // Mask digits embedded inside indicator names like "细胞角蛋白19片段", "CYFRA21-1", "CA125", "CA19-9", "B12"
        val cleanedForNum = lineForValue
            .replace(Regex("""(?i)(CYFRA\s*21-?1|CA\s*-?\s*\d{2,3}(?:-\d)?|IL-?\d+|CD\d+|Ig[GAMED]|B\d{1,2}|CK-?MB|T[34])"""), " ")
            .replace(Regex("""(?<=[\u4e00-\u9fa5A-Za-z])\d{1,3}(?:-\d{1,2})?(?=[\u4e00-\u9fa5A-Za-z])"""), " ")

        val valueRegex = Regex("""(?<![\d.])(\d{1,5}(?:\.\d{1,3})?)\s*([↑↓HhLl\*＋+－-]?)(?![\d.])""")
        val candidates = valueRegex.findAll(cleanedForNum).toList()
        if (candidates.isEmpty()) return null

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
            val originalNamePart = lineForValue.substring(0, valueMatch.range.first.coerceAtMost(lineForValue.length))
                .replace(Regex("""[：:|\[\]*↑↓]+$"""), "")
                .trim()
            val cleanGeneric = originalNamePart.replace(Regex("""\s+"""), " ").trim()
            if (isForbiddenMetricName(cleanGeneric)) return null
            val hasChinese = cleanGeneric.count { it in '\u4e00'..'\u9fa5' } >= 2
            val hasAlpha = cleanGeneric.count { it in 'A'..'Z' || it in 'a'..'z' } >= 2
            if ((!hasChinese && !hasAlpha) || cleanGeneric.length > 26) return null
            if (detectedUnit.isBlank() && refLow == null && refHigh == null) return null

            finalName = cleanGeneric
            finalUnit = normalizeUnit(detectedUnit)
            finalRefLow = refLow
            finalRefHigh = refHigh
        }

        val computedFlag = when {
            flagSymbol.contains("↑") || flagSymbol.equals("H", ignoreCase = true) || withoutRef.contains("↑") -> "H"
            flagSymbol.contains("↓") || flagSymbol.equals("L", ignoreCase = true) || withoutRef.contains("↓") -> "L"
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

    private fun isForbiddenMetricName(name: String): Boolean {
        val compact = name.replace(Regex("""[\s：:（）()\-]"""), "")
        if (compact.isEmpty()) return true
        return FORBIDDEN_METRIC_NAME_PREFIXES.any { prefix ->
            compact == prefix || compact.startsWith(prefix)
        }
    }

    private fun matchKnownSpec(text: String): KnownLabMetricSpec? {
        val upper = text.uppercase()
        for (spec in KNOWN_SPECS) {
            for (alias in spec.aliases) {
                if (alias == "白蛋白" && Regex("""[前红球脂糖角微铁肌]白蛋白""").containsMatchIn(text)) {
                    continue
                }
                if (alias == "血红蛋白" && Regex("""平均(?:红细胞)?血红蛋白""").containsMatchIn(text)) {
                    continue
                }
                if (alias == "血小板" && Regex("""(?:平均|大|大型)血小板|血小板(?:压积|比容|分布|平均)""").containsMatchIn(text)) {
                    continue
                }
                if (alias == "红细胞" && Regex("""平均红细胞|红细胞(?:分布|压积|比容|平均)""").containsMatchIn(text)) {
                    continue
                }
                if (alias == "球蛋白" && Regex("""[免疫微糖白]球蛋白|白球比""").containsMatchIn(text)) {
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
