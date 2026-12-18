package com.warmcare.meds.domain

import com.warmcare.meds.data.CareConstants
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class OcrLineBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val angleDeg: Double = 0.0
) {
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val width: Float get() = (right - left).coerceAtLeast(1f)
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
}

data class ParsedLabMetricDraft(
    val metricName: String,
    val value: Double?,
    val notApplicable: Boolean = false,
    val unit: String = "",
    val refLow: Double? = null,
    val refHigh: Double? = null,
    val refText: String = "",
    val refFromReport: Boolean = false,
    val flag: String = "",
    val sourceTag: String = "",
    val needsReview: Boolean = false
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

data class ParsedReferenceRange(
    val low: Double?,
    val high: Double?,
    val text: String
)

private data class KnownLabMetricSpec(
    val canonicalName: String,
    val defaultUnit: String,
    val defaultRefLow: Double?,
    val defaultRefHigh: Double?,
    val aliases: List<String>
)

/**
 * 医院抽血化验单（纸质报告单 + 微信小程序/医院App多行卡片 + 双栏A4报告）离线解析引擎 v1.3.0。
 * 核心修复：
 * 1. 修复 ML Kit / Tesseract 中文识图在小数点后插空格（如 "0. 4"、"0. 09"、"0. 1-0. 6"、"0. 02-0. 52"）导致
 *    数值被截断（0.4→4、0.09→9、1.1→1、0.86→86）以及参考区间倒置（1-0、2-0）的严重问题；
 * 2. 强制校验证明参考区间合法性（refLow <= refHigh），完整保存每家医院各自的 refText 与 refFromReport；
 * 3. 修复常见医院 OCR 汉字形近错别字（如「单枝细胞」→「单核细胞」）并补全「分类值」等院内简称；
 * 4. 空间坐标自动纠偏倾角 + 垂直重叠行聚类 + 双栏纸质化验单自动切分；
 * 5. 自动校验并标出真正需要人工核对的少数条目，避免用户逐行排查。
 */
object LabReportParser {

    private val KNOWN_SPECS = listOf(
        // 血常规五分类（全套 24 项，涵盖「分类值」「绝对值」「计数」「百分比」「比率」等写法）
        KnownLabMetricSpec(
            CareConstants.METRIC_WBC, "×10⁹/L", 3.5, 9.5,
            listOf("白细胞计数", "白细胞总数", "白细胞数目", "白细胞测定", "白细胞", "WBC")
        ),
        KnownLabMetricSpec(
            CareConstants.METRIC_ANC, "×10⁹/L", 1.8, 6.3,
            listOf("中性粒细胞绝对值", "中性粒细胞计数", "中性粒绝对值", "中性粒细胞数目", "中性粒细胞数", "中性细胞绝对值", "中性绝对值", "NEUT#", "NEU#", "ANC", "GRAN#")
        ),
        KnownLabMetricSpec(
            "中性粒细胞% (NEUT%)", "%", 40.0, 75.0,
            listOf("中性粒细胞百分比", "中性粒细胞分类值", "中性粒细胞比率", "中性粒细胞比值", "中性粒细胞比例", "中性粒细胞占比", "中性粒细胞百分率", "中性粒分类值", "中性细胞比率", "NEUT%", "NEU%", "GR%")
        ),
        KnownLabMetricSpec(
            "淋巴细胞绝对值 (LYM#)", "×10⁹/L", 1.1, 3.2,
            listOf("淋巴细胞绝对值", "淋巴细胞计数", "淋巴细胞数目", "淋巴细胞数", "LYMPH#", "LYM#")
        ),
        KnownLabMetricSpec(
            "淋巴细胞% (LYM%)", "%", 20.0, 50.0,
            listOf("淋巴细胞百分比", "淋巴细胞分类值", "淋巴细胞比率", "淋巴细胞比值", "淋巴细胞比例", "淋巴细胞占比", "淋巴细胞百分率", "LYMPH%", "LYM%")
        ),
        KnownLabMetricSpec(
            "单核细胞绝对值 (MONO#)", "×10⁹/L", 0.1, 0.6,
            listOf("单核细胞绝对值", "单核细胞计数", "单核细胞数目", "单核细胞数", "MONO#", "MON#")
        ),
        KnownLabMetricSpec(
            "单核细胞% (MONO%)", "%", 3.0, 10.0,
            listOf("单核细胞百分比", "单核细胞分类值", "单核细胞比率", "单核细胞比值", "单核细胞比例", "单核细胞占比", "单核细胞百分率", "MONO%", "MON%")
        ),
        KnownLabMetricSpec(
            "嗜酸性粒细胞绝对值 (EOS#)", "×10⁹/L", 0.02, 0.52,
            listOf("嗜酸性粒细胞绝对值", "嗜酸性粒细胞计数", "嗜酸粒细胞绝对值", "嗜酸性粒细胞数目", "嗜酸细胞绝对值", "EO#", "EOS#")
        ),
        KnownLabMetricSpec(
            "嗜酸性粒细胞% (EOS%)", "%", 0.4, 8.0,
            listOf("嗜酸性粒细胞百分比", "嗜酸性粒细胞分类值", "嗜酸性粒细胞比率", "嗜酸性粒细胞比值", "嗜酸粒细胞百分比", "嗜酸粒细胞分类值", "嗜酸细胞比率", "EO%", "EOS%")
        ),
        KnownLabMetricSpec(
            "嗜碱性粒细胞绝对值 (BASO#)", "×10⁹/L", 0.0, 0.06,
            listOf("嗜碱性粒细胞绝对值", "嗜碱性粒细胞计数", "嗜碱粒细胞绝对值", "嗜碱性粒细胞数目", "嗜碱细胞绝对值", "BASO#", "BA#")
        ),
        KnownLabMetricSpec(
            "嗜碱性粒细胞% (BASO%)", "%", 0.0, 1.0,
            listOf("嗜碱性粒细胞百分比", "嗜碱性粒细胞分类值", "嗜碱性粒细胞比率", "嗜碱性粒细胞比值", "嗜碱粒细胞百分比", "嗜碱粒细胞分类值", "嗜碱细胞比率", "BASO%", "BA%")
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
            "血小板压积 (PCT-PLT)", "%", 0.11, 0.28,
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
            "超敏C反应蛋白 (hs-CRP)", "mg/L", 0.0, 10.0,
            listOf("超敏C反应蛋白", "超敏CRP", "全程C反应蛋白", "hs-CRP", "HS-CRP", "hsCRP")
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
        "检验科", "仅对本次", "此结果", "项目名称", "代号", "英文简称", "结果提示",
        "标本类型", "仪器型号", "联系电话", "页码", "第1页", "地址", "报告解读", "查看历史", "趋势图", "备注:"
    )

    private val REFERENCE_LINE_REGEX = Regex(
        """^\s*(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围|参考标准|参考)\s*[:：]?.*"""
    )

    private val FORBIDDEN_METRIC_NAME_PREFIXES = listOf(
        "参考值", "参考范围", "参考区间", "正常值", "正常范围", "参考",
        "检验结果", "检测结果", "结果", "单位", "提示", "状态", "异常",
        "男", "女", "成人", "儿童", "项目", "指标", "标准", "序号", "编号"
    )

    private val UNIT_REGEX = Regex(
        """(?:×|\*|x)?\s*10\s*[\^°⁹]?\s*9\s*/\s*[Ll1]|(?:×|\*|x)?\s*10\s*[\^°¹²]?\s*12\s*/\s*[Ll1]|×10[⁹¹²0-9]+/L|g/[Ll1]|mg/[Ll1]|ug/[Ll1]|μg/[Ll1]|ng/m[Ll1]|pg/m[Ll1]|U/[Ll1]|U/m[Ll1]|IU/[Ll1]|umol/[Ll1]|μmol/[Ll1]|mmol/[Ll1]|m[Ll1]/min|f[Ll1]|pg|%|s|秒|mm/h""",
        RegexOption.IGNORE_CASE
    )

    private val RANGE_REGEX = Regex("""(\d+(?:\.\d+)?)\s*[-~～—–]\s*(\d+(?:\.\d+)?)""")
    private val UPPER_ONLY_RANGE_REGEX = Regex("""[<＜≤]\s*(\d+(?:\.\d+)?)""")
    private val LOWER_ONLY_RANGE_REGEX = Regex("""[>＞≥]\s*(\d+(?:\.\d+)?)""")
    private val DATE_EXTRACT_REGEX = Regex("""(202[4-9])\s*[-/.年]\s*(\d{1,2})\s*[-/.月]\s*(\d{1,2})""")

    fun canonicalizeMetricName(rawName: String): String {
        val cleaned = normalizeOcrMedicalText(rawName).trim()
        val matched = matchKnownSpec(cleaned)
        return matched?.canonicalName ?: cleaned
    }

    fun defaultReferenceFor(metricName: String): Pair<Double?, Double?> {
        val matched = matchKnownSpec(metricName)
        return (matched?.defaultRefLow) to (matched?.defaultRefHigh)
    }

    fun defaultReferenceTextFor(metricName: String): String {
        val (lo, hi) = defaultReferenceFor(metricName)
        return formatRefRange(lo, hi)
    }

    fun defaultUnitFor(metricName: String): String {
        return matchKnownSpec(metricName)?.defaultUnit.orEmpty()
    }

    fun formatRefRange(low: Double?, high: Double?): String {
        return when {
            low != null && high != null && low <= high -> "${formatNumCompact(low)}-${formatNumCompact(high)}"
            high != null -> "<${formatNumCompact(high)}"
            low != null -> ">${formatNumCompact(low)}"
            else -> ""
        }
    }

    private fun formatNumCompact(v: Double): String {
        return if (v % 1.0 == 0.0) v.toInt().toString()
        else String.format("%.3f", v).trimEnd('0').trimEnd('.')
    }

    /**
     * 解析用户手动编辑或从化验单提取的参考值文本（严格拒绝倒置范围 refLow > refHigh）。
     */
    fun parseReferenceText(raw: String): ParsedReferenceRange? {
        val s = normalizeOcrText(raw).trim()
        if (s.isEmpty()) return null

        val rm = RANGE_REGEX.find(s)
        if (rm != null) {
            val lo = rm.groupValues[1].toDoubleOrNull()
            val hi = rm.groupValues[2].toDoubleOrNull()
            if (lo != null && hi != null && lo <= hi) {
                // Keep multi-gender full string if present, otherwise clean numeric range
                val display = if (s.contains("男") || s.contains("女")) s else "${rm.groupValues[1]}-${rm.groupValues[2]}"
                return ParsedReferenceRange(lo, hi, display)
            }
            return null
        }

        val um = UPPER_ONLY_RANGE_REGEX.find(s)
        if (um != null) {
            val hi = um.groupValues[1].toDoubleOrNull()
            if (hi != null && hi > 0) {
                return ParsedReferenceRange(0.0, hi, "<${um.groupValues[1]}")
            }
        }

        val lm = LOWER_ONLY_RANGE_REGEX.find(s)
        if (lm != null) {
            val lo = lm.groupValues[1].toDoubleOrNull()
            if (lo != null && lo >= 0) {
                return ParsedReferenceRange(lo, null, ">${lm.groupValues[1]}")
            }
        }

        return null
    }

    /**
     * 核心 OCR 文本清洗：彻底修复 "0. 4"、"0. 09"、"0. 1-0. 6"、"0. 02-0. 52"、"0。91"、"0,4"、"109/L" 等典型识别缺陷！
     */
    fun normalizeOcrText(raw: String): String {
        var s = raw
            .replace('　', ' ')
            .replace('０', '0').replace('１', '1').replace('２', '2').replace('３', '3').replace('４', '4')
            .replace('５', '5').replace('６', '6').replace('７', '7').replace('８', '8').replace('９', '9')
            .replace('．', '.')
            .replace('。', '.')
            .replace('·', '.')
            .replace('•', '.')
            .replace('－', '-')
            .replace('–', '-')
            .replace('—', '-')
            .replace('―', '-')
            .replace('~', '-')
            .replace('～', '-')
            .replace('％', '%')
            .replace('＜', '<')
            .replace('＞', '>')
            .replace('≤', '<')
            .replace('≥', '>')
            .replace('／', '/')
            .replace('：', ':')
            .replace('（', '(')
            .replace('）', ')')

        // Fix comma between digits (e.g. "0,09" -> "0.09")
        s = s.replace(Regex("""(\d)\s*,\s*(\d)"""), "$1.$2")

        // Fix spaces around decimal dots between digits! Repeat twice for chains like "0. 1-0. 6" or "0. 02-0. 52"
        // Protect leading row index like "1. 3.5" by only collapsing when left token has NO dot already (or right token starts a decimal fraction)
        repeat(3) {
            s = s.replace(Regex("""(?<![\d.])(\d{1,4})\s*\.\s+(\d{1,3})"""), "$1.$2")
            s = s.replace(Regex("""(?<![\d.])(\d{1,4})\s+\.\s*(\d{1,3})"""), "$1.$2")
        }

        // Fix broken double-dash or spaces around dash in range expressions: "0.1 - 0.6" -> "0.1-0.6", "0.02--0.52" -> "0.02-0.52"
        s = s.replace(Regex("""(\d+(?:\.\d+)?)\s*-+\s*(\d+(?:\.\d+)?)"""), "$1-$2")

        // Fix common OCR garbled superscript units BEFORE number parsing so "10^9/L" or "109/L" NEVER leaks "9" as value!
        s = s.replace(Regex("""(?:×|\*|x)?\s*10\s*[\^°⁹]?\s*9\s*/\s*[Ll1]""", RegexOption.IGNORE_CASE), " ×10⁹/L ")
        s = s.replace(Regex("""(?:×|\*|x)?\s*10\s*[\^°¹²]?\s*12\s*/\s*[Ll1]""", RegexOption.IGNORE_CASE), " ×10¹²/L ")
        s = s.replace(Regex("""(?<![A-Za-z])(m?g|u?g|μg|U|IU|umol|μmol|mmol|f)\s*/\s*[l1](?![A-Za-z])"""), "$1/L")
        s = s.replace(Regex("""(?<![A-Za-z])([np]g)\s*/\s*m[l1](?![A-Za-z])""", RegexOption.IGNORE_CASE), "$1/mL")

        // Fix stray spaces before %
        s = s.replace(Regex("""(\d+(?:\.\d+)?)\s+%"""), "$1%")

        return s.replace(Regex("""[ \t]{2,}"""), "  ").trim()
    }

    /**
     * 修正纸质化验单高频中文 OCR 形近错字（如「单枝细胞」→「单核细胞」、「白细跑」→「白细胞」）。
     */
    fun normalizeOcrMedicalText(raw: String): String {
        var s = normalizeOcrText(raw)
        val replacements = listOf(
            "单枝细胞" to "单核细胞",
            "单核细跑" to "单核细胞",
            "单核细抱" to "单核细胞",
            "单核细脃" to "单核细胞",
            "嗜酸性拉细胞" to "嗜酸性粒细胞",
            "嗜酸性粒细跑" to "嗜酸性粒细胞",
            "嗜酸姓粒细胞" to "嗜酸性粒细胞",
            "嗜酸性粒细抱" to "嗜酸性粒细胞",
            "嗜碱性拉细胞" to "嗜碱性粒细胞",
            "嗜碱性粒细跑" to "嗜碱性粒细胞",
            "嗜碱姓粒细胞" to "嗜碱性粒细胞",
            "嗜碱性粒细抱" to "嗜碱性粒细胞",
            "中性拉细胞" to "中性粒细胞",
            "中性粒细跑" to "中性粒细胞",
            "中牲粒细胞" to "中性粒细胞",
            "中性粒细抱" to "中性粒细胞",
            "沐巴细胞" to "淋巴细胞",
            "淋巴细跑" to "淋巴细胞",
            "淋巴细抱" to "淋巴细胞",
            "白细跑" to "白细胞",
            "白细抱" to "白细胞",
            "红细跑" to "红细胞",
            "红细抱" to "红细胞",
            "血红蛋自" to "血红蛋白",
            "血小扳" to "血小板",
            "血小板扳" to "血小板",
            "分类位" to "分类值",
            "绝対值" to "绝对值",
            "绝对位" to "绝对值",
            "绝对计数" to "绝对值"
        )
        for ((bad, good) in replacements) {
            if (s.contains(bad)) s = s.replace(bad, good)
        }
        return s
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
                // Prefer hospital-extracted reference over default reference
                val preferIncomingRef = (!prev.refFromReport && item.refFromReport) || (prev.refText.isBlank() && item.refText.isNotBlank())
                val mergedRefLow = if (preferIncomingRef) item.refLow else (prev.refLow ?: item.refLow)
                val mergedRefHigh = if (preferIncomingRef) item.refHigh else (prev.refHigh ?: item.refHigh)
                val mergedRefText = if (preferIncomingRef) item.refText else prev.refText.ifBlank { item.refText }
                val mergedRefFromReport = prev.refFromReport || item.refFromReport
                val mergedFlag = computeFlag(mergedValue, mergedNA, item.flag.ifBlank { prev.flag }, mergedRefLow, mergedRefHigh)
                result[existingIdx] = prev.copy(
                    value = mergedValue,
                    notApplicable = mergedNA,
                    unit = mergedUnit,
                    refLow = mergedRefLow,
                    refHigh = mergedRefHigh,
                    refText = mergedRefText,
                    refFromReport = mergedRefFromReport,
                    flag = mergedFlag,
                    needsReview = evaluateNeedsReview(canonical, mergedValue, mergedUnit, mergedRefLow, mergedRefHigh, mergedRefFromReport)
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

        // Compute median residual skew angle to make row grouping immune to slight camera tilt
        val wideAngles = boxes
            .filter { it.width >= it.height * 2.4f && abs(it.angleDeg) <= 22.0 }
            .map { it.angleDeg }
            .sorted()
        val skewRad = if (wideAngles.size >= 3) {
            Math.toRadians(-wideAngles[wideAngles.size / 2])
        } else 0.0
        val cosA = cos(skewRad).toFloat()
        val sinA = sin(skewRad).toFloat()

        data class RotBox(val orig: OcrLineBox, val rotLeft: Float, val rotTop: Float, val rotBottom: Float, val rotCenterY: Float)
        val rotBoxes = boxes.map { b ->
            val rx = b.centerX * cosA - b.centerY * sinA
            val ry = b.centerX * sinA + b.centerY * cosA
            val halfW = b.width / 2f
            val halfH = b.height / 2f
            RotBox(
                orig = b,
                rotLeft = rx - halfW,
                rotTop = ry - halfH,
                rotBottom = ry + halfH,
                rotCenterY = ry
            )
        }

        val heights = boxes.map { it.height }.sorted()
        val medianH = heights[heights.size / 2].coerceAtLeast(10f)

        // Cluster boxes into horizontal rows using vertical overlap (robust even with mixed font sizes & arrows ↑↓)
        val sorted = rotBoxes.sortedBy { it.rotCenterY }
        val rows = mutableListOf<MutableList<RotBox>>()
        for (rb in sorted) {
            val matchRow = rows.lastOrNull { row ->
                val rowTop = row.map { it.rotTop }.average().toFloat()
                val rowBot = row.map { it.rotBottom }.average().toFloat()
                val rowCenterY = (rowTop + rowBot) / 2f
                val overlap = min(rowBot, rb.rotBottom) - maxOf(rowTop, rb.rotTop)
                val minH = min(rowBot - rowTop, rb.rotBottom - rb.rotTop).coerceAtLeast(1f)
                (overlap / minH >= 0.38f) || abs(rb.rotCenterY - rowCenterY) <= medianH * 0.52f
            }
            if (matchRow != null) {
                matchRow.add(rb)
            } else {
                rows.add(mutableListOf(rb))
            }
        }

        // Reconstruct each row left-to-right, smartly gluing split decimals ("0." + "91" -> "0.91")
        val reconstructedLines = rows.map { row ->
            val ordered = row.sortedBy { it.rotLeft }
            val sb = StringBuilder()
            for (i in ordered.indices) {
                val cur = ordered[i].orig.text.trim()
                if (cur.isEmpty()) continue
                if (i > 0) {
                    val prevRb = ordered[i - 1]
                    val prevText = prevRb.orig.text.trim()
                    val prevRight = prevRb.rotLeft + prevRb.orig.width
                    val gap = ordered[i].rotLeft - prevRight
                    val glueTight = (
                        gap <= medianH * 0.48f && (
                            prevText.endsWith(".") || prevText.endsWith("。") || prevText.endsWith("·") ||
                                prevText.endsWith("-") || prevText.endsWith("~") || prevText.endsWith("<") || prevText.endsWith(">") ||
                                cur.startsWith(".") || cur.startsWith("-") || cur.startsWith("%") || cur.startsWith("/")
                            )
                        )
                    sb.append(if (glueTight) "" else "  ")
                }
                sb.append(cur)
            }
            sb.toString()
        }

        return parseFromLines(reconstructedLines)
    }

    fun parseFromRawText(rawText: String): ParsedLabReport {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return parseFromLines(lines)
    }

    fun parseFromLines(rawLines: List<String>): ParsedLabReport {
        val normalizedLines = rawLines.map { normalizeOcrMedicalText(it) }.filter { it.isNotBlank() }
        val rawJoined = normalizedLines.joinToString("\n")
        val detectedDate = detectReportDate(normalizedLines)

        // Step 1: If text looks like a column-by-column Live Text dump (N names -> N values -> N refs), zip it back into rows!
        val uncolumned = tryZipColumnarLines(normalizedLines)

        // Step 2: Stitch mobile 2-line / 3-line hospital report cards ("指标名" + "参考值：..." + "数值")
        val stitchedLines = stitchMobileCardLines(uncolumned)

        // Step 3: Split dual-column A4 paper rows ("白细胞 8.39 3.5-9.5  血小板 185 125-350")
        val expandedRows = stitchedLines.flatMap { splitDualColumnRow(it) }

        val seenNames = LinkedHashSet<String>()
        val results = mutableListOf<ParsedLabMetricDraft>()

        for (line in expandedRows) {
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

    /**
     * 当 iPhone 实况文本或某些 PDF 按列竖向复制（如先复制 5 个指标名，再复制 5 个数值，再复制 5 个参考值）时，
     * 自动把竖列重新拼回横行。
     */
    private fun tryZipColumnarLines(lines: List<String>): List<String> {
        val nameBlock = mutableListOf<String>()
        val valueBlock = mutableListOf<String>()
        val refBlock = mutableListOf<String>()
        val unitBlock = mutableListOf<String>()

        var stage = 0 // 0=names, 1=values, 2=refs/units
        var matchedAll = true
        val contentLines = lines.filter { !isHeaderNoiseLine(it) }
        if (contentLines.size < 6) return lines

        for (l in contentLines) {
            val isPureName = looksLikePureNameColumnCell(l)
            val isPureVal = Regex("""^\d{1,5}(?:\.\d{1,3})?\s*[↑↓HhLl\*]?$""").matches(l.trim())
            val isPureRef = isReferenceStartLine(l) || Regex("""^\d+(?:\.\d+)?-\d+(?:\.\d+)?$""").matches(l.trim())
            val isPureUnit = UNIT_REGEX.matches(l.trim())
            when {
                stage == 0 && isPureName -> nameBlock.add(l)
                (stage == 0 || stage == 1) && isPureVal && nameBlock.size >= 3 -> {
                    stage = 1
                    valueBlock.add(l)
                }
                (stage == 1 || stage == 2) && isPureRef && valueBlock.size == nameBlock.size -> {
                    stage = 2
                    refBlock.add(l)
                }
                (stage == 1 || stage == 2) && isPureUnit && valueBlock.size == nameBlock.size -> {
                    stage = 2
                    unitBlock.add(l)
                }
                else -> {
                    matchedAll = false
                    break
                }
            }
        }

        if (!matchedAll || nameBlock.size < 3 || nameBlock.size != valueBlock.size) {
            return lines
        }

        return nameBlock.indices.map { i ->
            buildString {
                append(nameBlock[i])
                append("  ")
                append(valueBlock[i])
                if (unitBlock.size == nameBlock.size) {
                    append("  ")
                    append(unitBlock[i])
                }
                if (refBlock.size == nameBlock.size) {
                    append("  参考值:")
                    append(refBlock[i])
                }
            }
        }
    }

    private fun looksLikePureNameColumnCell(line: String): Boolean {
        if (isHeaderNoiseLine(line) || isReferenceStartLine(line)) return false
        if (matchKnownSpec(line) != null) {
            val stripped = line.replace(Regex("""(?i)(CYFRA\s*21-?1|CA\s*-?\s*\d{2,3}(?:-\d)?|IL-?\d+|B\d{1,2})"""), "")
            return !Regex("""\d""").containsMatchIn(stripped)
        }
        return line.length in 2..18 && line.count { it in '\u4e00'..'\u9fa5' } >= 2 && !Regex("""\d""").containsMatchIn(line)
    }

    private fun splitDualColumnRow(line: String): List<String> {
        // If there are >= 2 distinct reference ranges on the same horizontal row (typical A4 2-column hospital CBC sheet),
        // split between the first range/unit and the second metric name!
        val ranges = RANGE_REGEX.findAll(line).toList()
        if (ranges.size < 2) return listOf(line)
        // Skip multi-gender ranges like "男130-175 女115-150"
        if (line.contains("男") && line.contains("女")) return listOf(line)

        val splitPoints = mutableListOf<Int>()
        for (i in 0 until ranges.size - 1) {
            val afterFirst = ranges[i].range.last + 1
            val beforeSecond = ranges[i + 1].range.first
            if (beforeSecond <= afterFirst) continue
            val middle = line.substring(afterFirst, beforeSecond)
            // Find the start of the next Chinese metric name (or known abbreviation) inside `middle`
            val nextNameMatch = Regex("""\s+(?:\d{1,2}[.、\s]+)?([\u4e00-\u9fa5]{2,})""").find(middle)
            if (nextNameMatch != null && !middle.substring(nextNameMatch.range.first).trim().startsWith("参考")) {
                splitPoints.add(afterFirst + nextNameMatch.range.first)
            }
        }
        if (splitPoints.isEmpty()) return listOf(line)

        val parts = mutableListOf<String>()
        var prev = 0
        for (sp in splitPoints) {
            parts.add(line.substring(prev, sp).trim())
            prev = sp
        }
        parts.add(line.substring(prev).trim())
        return parts.filter { it.isNotBlank() }
    }

    private fun stitchMobileCardLines(lines: List<String>): List<String> {
        val stitched = mutableListOf<String>()

        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) continue

            if (isReferenceStartLine(line)) {
                if (stitched.isNotEmpty() && !isHeaderNoiseLine(stitched.last()) && !hasReferenceClause(stitched.last())) {
                    stitched[stitched.lastIndex] = "${stitched.last()}  $line"
                }
                continue
            }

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
        if (Regex("""^\s*(?:男|女|成人|儿童)?\s*:?\s*\d+(?:\.\d+)?-\d+(?:\.\d+)?.*""").matches(line)) {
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

    private fun stripReferenceClausesAndExtractRange(input: String): Triple<String, ParsedReferenceRange?, Boolean> {
        var text = input
        var parsedRef: ParsedReferenceRange? = null
        var hadExplicitRef = false

        val labeledRefRegex = Regex(
            """(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围|参考标准)\s*:?\s*(?:(?:(?:男|女|成人|儿童)\s*:?\s*)?(?:\d+(?:\.\d+)?-\d+(?:\.\d+)?|[<>]\s*\d+(?:\.\d+)?)\s*[,，;；/]*\s*)+"""
        )
        labeledRefRegex.findAll(text).forEach { m ->
            hadExplicitRef = true
            if (parsedRef == null) {
                parsedRef = parseReferenceText(m.value)
            }
        }
        text = labeledRefRegex.replace(text, " ")

        text = text.replace(Regex("""(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围|参考标准)\s*:?\s*(?:阴性|阳性|正常)?"""), " ")

        if (parsedRef == null) {
            // Find any valid range (strictly low <= high) in the remaining text
            for (rm in RANGE_REGEX.findAll(text)) {
                val lo = rm.groupValues[1].toDoubleOrNull()
                val hi = rm.groupValues[2].toDoubleOrNull()
                if (lo != null && hi != null && lo <= hi) {
                    parsedRef = ParsedReferenceRange(lo, hi, "${rm.groupValues[1]}-${rm.groupValues[2]}")
                    hadExplicitRef = true
                    break
                }
            }
        }
        if (parsedRef == null) {
            UPPER_ONLY_RANGE_REGEX.find(text)?.let { um ->
                val hi = um.groupValues[1].toDoubleOrNull()
                if (hi != null && hi > 0) {
                    parsedRef = ParsedReferenceRange(0.0, hi, "<${um.groupValues[1]}")
                    hadExplicitRef = true
                }
            }
        }
        if (parsedRef == null) {
            LOWER_ONLY_RANGE_REGEX.find(text)?.let { lm ->
                val lo = lm.groupValues[1].toDoubleOrNull()
                if (lo != null && lo >= 0) {
                    parsedRef = ParsedReferenceRange(lo, null, ">${lm.groupValues[1]}")
                    hadExplicitRef = true
                }
            }
        }

        // Always strip ALL range tokens so neither valid nor garbled ranges leak into value extraction!
        text = RANGE_REGEX.replace(text, " ")
        text = UPPER_ONLY_RANGE_REGEX.replace(text, " ")
        text = LOWER_ONLY_RANGE_REGEX.replace(text, " ")

        return Triple(text.replace(Regex("""\s+"""), " ").trim(), parsedRef, hadExplicitRef)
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
        val trimmed = normalizeOcrMedicalText(rawLine)
        if (trimmed.length < 3) return null
        if (isHeaderNoiseLine(trimmed)) return null
        if (isReferenceStartLine(trimmed)) return null

        // Strip leading table row number like "1 ", "02.", "12)"
        val line = trimmed.replace(Regex("""^\d{1,2}\s*[.、)\s]\s*(?=[\u4e00-\u9fa5A-Za-z])"""), "")

        // Extract unit BEFORE stripping reference clause
        val unitMatchInFull = UNIT_REGEX.find(line)
        val detectedUnit = unitMatchInFull?.value.orEmpty()

        // Extract hospital reference range precisely
        val (withoutRef, parsedRef, _) = stripReferenceClausesAndExtractRange(line)
        if (withoutRef.isBlank()) return null

        // Remove units cleanly so digits inside units ("10^9/L", "9/L") never become numeric values
        val lineForValue = UNIT_REGEX.replace(withoutRef, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        // Match known medical indicator dictionary (after OCR typo normalization!)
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
            val separated = prevChar.isWhitespace() || prevChar in listOf(':', '|', '\t', ')', ']')
            v < 50000.0 && m.range.first > 0 && separated
        } ?: candidates.firstOrNull { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@firstOrNull false
            v < 50000.0 && m.range.first > 0
        } ?: return null

        val value = valueMatch.groupValues[1].toDoubleOrNull() ?: return null
        val flagSymbol = valueMatch.groupValues[2]

        val refFromReport = parsedRef != null
        val finalName: String
        val finalUnit: String
        val finalRefLow: Double?
        val finalRefHigh: Double?
        val finalRefText: String

        if (knownSpec != null) {
            finalName = knownSpec.canonicalName
            finalUnit = normalizeUnit(detectedUnit.ifBlank { knownSpec.defaultUnit })
            finalRefLow = if (parsedRef != null) parsedRef.low else knownSpec.defaultRefLow
            finalRefHigh = if (parsedRef != null) parsedRef.high else knownSpec.defaultRefHigh
            finalRefText = parsedRef?.text ?: formatRefRange(knownSpec.defaultRefLow, knownSpec.defaultRefHigh)
        } else {
            val originalNamePart = lineForValue.substring(0, valueMatch.range.first.coerceAtMost(lineForValue.length))
                .replace(Regex("""[:|\[\]*↑↓]+$"""), "")
                .trim()
            val cleanGeneric = originalNamePart.replace(Regex("""\s+"""), " ").trim()
            if (isForbiddenMetricName(cleanGeneric)) return null
            val hasChinese = cleanGeneric.count { it in '\u4e00'..'\u9fa5' } >= 2
            val hasAlpha = cleanGeneric.count { it in 'A'..'Z' || it in 'a'..'z' } >= 2
            if ((!hasChinese && !hasAlpha) || cleanGeneric.length > 26) return null
            if (detectedUnit.isBlank() && parsedRef == null) return null

            finalName = cleanGeneric
            finalUnit = normalizeUnit(detectedUnit)
            finalRefLow = parsedRef?.low
            finalRefHigh = parsedRef?.high
            finalRefText = parsedRef?.text.orEmpty()
        }

        val rawFlag = when {
            flagSymbol.contains("↑") || flagSymbol.equals("H", ignoreCase = true) || withoutRef.contains("↑") -> "H"
            flagSymbol.contains("↓") || flagSymbol.equals("L", ignoreCase = true) || withoutRef.contains("↓") -> "L"
            else -> ""
        }
        val computedFlag = computeFlag(value, false, rawFlag, finalRefLow, finalRefHigh)
        val needsReview = evaluateNeedsReview(finalName, value, finalUnit, finalRefLow, finalRefHigh, refFromReport)

        return ParsedLabMetricDraft(
            metricName = finalName,
            value = value,
            notApplicable = false,
            unit = finalUnit,
            refLow = finalRefLow,
            refHigh = finalRefHigh,
            refText = finalRefText,
            refFromReport = refFromReport,
            flag = computedFlag,
            needsReview = needsReview
        )
    }

    fun computeFlag(
        value: Double?,
        notApplicable: Boolean,
        hintFlag: String,
        refLow: Double?,
        refHigh: Double?
    ): String {
        if (notApplicable || value == null) return ""
        // Always prioritize exact numeric comparison against the hospital's own reference range
        if (refLow != null && refHigh != null && refLow <= refHigh) {
            return when {
                value < refLow -> "L"
                value > refHigh -> "H"
                else -> ""
            }
        }
        if (refHigh != null && value > refHigh) return "H"
        if (refLow != null && value < refLow) return "L"
        return when {
            hintFlag.equals("H", ignoreCase = true) || hintFlag.contains("↑") -> "H"
            hintFlag.equals("L", ignoreCase = true) || hintFlag.contains("↓") -> "L"
            else -> ""
        }
    }

    private fun evaluateNeedsReview(
        metricName: String,
        value: Double?,
        unit: String,
        refLow: Double?,
        refHigh: Double?,
        refFromReport: Boolean
    ): Boolean {
        if (value == null) return true
        val isKnown = matchKnownSpec(metricName) != null
        if (!isKnown) return true
        if (refLow != null && refHigh != null && refLow > refHigh) return true
        if (unit == "%" && value > 100.0) return true
        if (!refFromReport && refLow == null && refHigh == null) return true
        return false
    }

    private fun isForbiddenMetricName(name: String): Boolean {
        val compact = name.replace(Regex("""[\s:：（）()\-]"""), "")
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
            u.matches(Regex("""(?i)(?:×|\*|x)?\s*10\s*[\^°⁹]?\s*9\s*/\s*[Ll1]""")) -> "×10⁹/L"
            u.matches(Regex("""(?i)(?:×|\*|x)?\s*10\s*[\^°¹²]?\s*12\s*/\s*[Ll1]""")) -> "×10¹²/L"
            u.matches(Regex("""(?i)umol/[l1]""")) -> "μmol/L"
            u.matches(Regex("""(?i)ug/[l1]""")) -> "μg/L"
            u.matches(Regex("""(?i)mg/[l1]""")) -> "mg/L"
            u.matches(Regex("""(?i)g/[l1]""")) -> "g/L"
            u.matches(Regex("""(?i)mmol/[l1]""")) -> "mmol/L"
            u.matches(Regex("""(?i)ng/m[l1]""")) -> "ng/mL"
            u.matches(Regex("""(?i)pg/m[l1]""")) -> "pg/mL"
            u.matches(Regex("""(?i)u/[l1]""")) -> "U/L"
            else -> u
        }
    }
}
