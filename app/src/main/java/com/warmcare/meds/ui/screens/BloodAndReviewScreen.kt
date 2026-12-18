package com.warmcare.meds.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.LabMetricEntity
import com.warmcare.meds.domain.CareReportExporter
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.LabReportParser
import com.warmcare.meds.ui.components.SectionHeaderRow
import com.warmcare.meds.ui.components.WarmCard
import com.warmcare.meds.ui.components.WarmDatePickerDialog
import com.warmcare.meds.ui.components.WarmPillBadge
import com.warmcare.meds.ui.theme.LocalWarmCareColors
import com.warmcare.meds.viewmodel.CareUiState
import java.time.temporal.ChronoUnit

private data class TimelineMetricPoint(
    val dateKey: String,
    val shortDate: String,
    val value: Double?,
    val isNotApplicable: Boolean,
    val isMissing: Boolean,
    val unit: String,
    val refLow: Double?,
    val refHigh: Double?,
    val refText: String = "",
    val refFromReport: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BloodAndReviewScreen(
    uiState: CareUiState,
    onOpenDayEditor: (String) -> Unit,
    onOpenLabScan: (String) -> Unit,
    onToggleMetricNotApplicable: (String, String) -> Unit,
    onUpdateCustomFollowUp: (String) -> Unit,
    onToggleFollowUpCompleted: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWarmCareColors.current
    val context = LocalContext.current
    val today = uiState.today
    val todayKey = CareScheduleEngine.formatDateKey(today)
    val sch = uiState.schedule
    val weekBlood = CareScheduleEngine.getNaturalWeekBloodInfo(today, uiState.recordsByDate)

    val bloodRecords = remember(uiState.recordsList) {
        uiState.recordsList.filter { it.bloodTest }.sortedByDescending { it.dateKey }
    }
    val allBloodDatesAsc = remember(uiState.recordsList, uiState.labMetrics) {
        (uiState.recordsList.filter { it.bloodTest }.map { it.dateKey } +
            uiState.labMetrics.map { it.dateKey })
            .distinct()
            .sorted()
    }
    val labsByDate = remember(uiState.labMetrics) {
        uiState.labMetrics.groupBy { it.dateKey }
    }
    val alerts = remember(uiState.recordsList, uiState.labMetrics) {
        CareScheduleEngine.analyzeLatestBloodAlerts(uiState.recordsList, uiState.labMetrics)
    }

    val metricNames = uiState.allMetricNames.ifEmpty { CareConstants.CORE_BLOOD_METRICS }
    var selectedMetricName by remember(metricNames) {
        mutableStateOf(
            if (metricNames.isNotEmpty()) metricNames.first() else CareConstants.METRIC_WBC
        )
    }
    if (selectedMetricName !in metricNames && metricNames.isNotEmpty()) {
        selectedMetricName = metricNames.first()
    }

    var pickingFollowUpDate by remember { mutableStateOf(false) }

    if (pickingFollowUpDate) {
        WarmDatePickerDialog(
            initialDate = sch.effectiveFollowUpDue,
            title = "设置医院预约复查日期",
            onDismiss = { pickingFollowUpDate = false },
            onConfirm = { picked ->
                pickingFollowUpDate = false
                onUpdateCustomFollowUp(CareScheduleEngine.formatDateKey(picked))
            }
        )
    }

    // Build timeline points across ALL blood test dates for the selected indicator
    val timelinePoints = remember(allBloodDatesAsc, labsByDate, uiState.recordsByDate, selectedMetricName) {
        val (defaultLo, defaultHi) = LabReportParser.defaultReferenceFor(selectedMetricName)
        val defaultUnit = LabReportParser.defaultUnitFor(selectedMetricName)
        allBloodDatesAsc.map { dk ->
            val entry = labsByDate[dk]?.firstOrNull { it.metricName == selectedMetricName }
            val rec = uiState.recordsByDate[dk]
            val fallbackVal = when (selectedMetricName) {
                CareConstants.METRIC_WBC -> rec?.wbc
                CareConstants.METRIC_ANC -> rec?.anc
                CareConstants.METRIC_PLT -> rec?.plt
                CareConstants.METRIC_HGB -> rec?.hgb
                else -> null
            }
            when {
                entry != null && entry.notApplicable -> TimelineMetricPoint(
                    dateKey = dk,
                    shortDate = dk.substring(5),
                    value = null,
                    isNotApplicable = true,
                    isMissing = false,
                    unit = entry.unit.ifBlank { defaultUnit },
                    refLow = entry.refLow ?: defaultLo,
                    refHigh = entry.refHigh ?: defaultHi,
                    refText = entry.refText.ifBlank { LabReportParser.formatRefRange(entry.refLow ?: defaultLo, entry.refHigh ?: defaultHi) },
                    refFromReport = entry.refFromReport
                )
                entry != null && entry.value != null -> TimelineMetricPoint(
                    dateKey = dk,
                    shortDate = dk.substring(5),
                    value = entry.value,
                    isNotApplicable = false,
                    isMissing = false,
                    unit = entry.unit.ifBlank { defaultUnit },
                    refLow = entry.refLow ?: defaultLo,
                    refHigh = entry.refHigh ?: defaultHi,
                    refText = entry.refText.ifBlank { LabReportParser.formatRefRange(entry.refLow ?: defaultLo, entry.refHigh ?: defaultHi) },
                    refFromReport = entry.refFromReport
                )
                fallbackVal != null -> TimelineMetricPoint(
                    dateKey = dk,
                    shortDate = dk.substring(5),
                    value = fallbackVal,
                    isNotApplicable = false,
                    isMissing = false,
                    unit = defaultUnit,
                    refLow = defaultLo,
                    refHigh = defaultHi,
                    refText = LabReportParser.formatRefRange(defaultLo, defaultHi),
                    refFromReport = false
                )
                else -> TimelineMetricPoint(
                    dateKey = dk,
                    shortDate = dk.substring(5),
                    value = null,
                    isNotApplicable = false,
                    isMissing = true,
                    unit = defaultUnit,
                    refLow = defaultLo,
                    refHigh = defaultHi,
                    refText = LabReportParser.formatRefRange(defaultLo, defaultHi),
                    refFromReport = false
                )
            }
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Hero OCR Blood Report Scanner Card
        item {
            WarmCard(
                containerColor = colors.bloodSoft.copy(alpha = 0.65f),
                borderColor = colors.blood.copy(alpha = 0.45f)
            ) {
                SectionHeaderRow(
                    icon = Icons.Rounded.DocumentScanner,
                    iconTint = colors.blood,
                    iconBg = colors.surface,
                    title = "医院抽血报告单拍照识图",
                    subtitle = "自动识别项目名称、数值、参考区间并生成专属趋势曲线"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onOpenLabScan(todayKey) },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.blood, contentColor = Color.White)
                    ) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("拍 / 选化验单识别", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { onOpenDayEditor(todayKey) },
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.blood.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.blood, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("手动补录", style = MaterialTheme.typography.labelMedium, color = colors.blood)
                    }
                }
            }
        }

        // 1. Bone Marrow Safety Alert Card
        if (alerts.isNotEmpty()) {
            item {
                WarmCard(
                    containerColor = colors.roseSoft,
                    borderColor = colors.rose.copy(alpha = 0.5f)
                ) {
                    SectionHeaderRow(
                        icon = Icons.Rounded.WarningAmber,
                        iconTint = colors.rose,
                        iconBg = colors.surface,
                        title = "血常规指标温和提示",
                        subtitle = "依托泊苷疗程期间请重点留意白细胞、中性粒与血小板"
                    )
                    alerts.forEach { alert ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface.copy(alpha = 0.85f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(alert.metric, style = MaterialTheme.typography.labelLarge, color = colors.rose)
                                Text(alert.valueText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.rose)
                            }
                            Text(alert.guidance, style = MaterialTheme.typography.bodySmall, color = colors.inkPrimary)
                        }
                    }
                }
            }
        }

        // 2. Dynamic Multi-Indicator Curve Card (Supports any scanned indicator + "不适用")
        item {
            val numericCount = timelinePoints.count { it.value != null }
            val latestRefPt = timelinePoints.lastOrNull { it.refFromReport } ?: timelinePoints.lastOrNull { it.refLow != null || it.refHigh != null }
            val refLow = latestRefPt?.refLow
            val refHigh = latestRefPt?.refHigh
            val unit = timelinePoints.lastOrNull { it.unit.isNotBlank() }?.unit.orEmpty()

            WarmCard(borderColor = colors.blood.copy(alpha = 0.35f)) {
                SectionHeaderRow(
                    icon = Icons.Rounded.Bloodtype,
                    iconTint = colors.blood,
                    iconBg = colors.bloodSoft,
                    title = "全项目抽血指标曲线",
                    subtitle = "本周血检 ${weekBlood.count}/2 次 · 共追踪 ${metricNames.size} 项指标"
                )

                // Scrollable Dynamic Indicator Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    metricNames.forEach { name ->
                        val active = name == selectedMetricName
                        Surface(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedMetricName = name },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) colors.blood else colors.elevated,
                            border = BorderStroke(1.dp, if (active) colors.blood else colors.border)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color.White else colors.inkPrimary
                                )
                            }
                        }
                    }
                }

                if (numericCount == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.elevated.copy(alpha = 0.65f))
                            .padding(vertical = 20.dp, horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val refHint = if (refLow != null && refHigh != null) {
                            "（参考范围 ${CareScheduleEngine.formatMetric(refLow)}～${CareScheduleEngine.formatMetric(refHigh)} $unit）"
                        } else ""
                        Text(
                            text = "拍一张医院化验单或手动录入「$selectedMetricName」后，这里会自动绘出变化曲线$refHint；若某次抽血未查该项目，可直接标为「不适用」。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                } else {
                    DynamicLabTrendChart(
                        points = timelinePoints,
                        refLow = refLow,
                        refHigh = refHigh,
                        unit = unit,
                        lineColor = colors.blood,
                        safeColor = colors.sage,
                        alertColor = colors.rose,
                        mutedColor = colors.inkMuted,
                        gridColor = colors.border
                    )
                }

                // Per-date timeline pills for the selected metric (easy 1-tap toggle for "不适用"!)
                if (timelinePoints.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "「$selectedMetricName」历次抽血对照（未检项目可一键标为不适用）",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                        timelinePoints.reversed().take(6).forEach { pt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.elevated.copy(alpha = 0.55f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = pt.dateKey,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.inkPrimary
                                )
                                when {
                                    pt.value != null -> {
                                        val outOfRange = (pt.refLow != null && pt.value < pt.refLow) ||
                                            (pt.refHigh != null && pt.value > pt.refHigh)
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "${CareScheduleEngine.formatMetric(pt.value)} ${pt.unit}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (outOfRange) colors.rose else colors.sage
                                            )
                                            if (pt.refText.isNotBlank()) {
                                                Text(
                                                    text = "${if (pt.refFromReport) "本院参考" else "默认参考"} ${pt.refText}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkMuted
                                                )
                                            }
                                        }
                                    }
                                    pt.isNotApplicable -> {
                                        Surface(
                                            onClick = { onToggleMetricNotApplicable(pt.dateKey, selectedMetricName) },
                                            shape = RoundedCornerShape(999.dp),
                                            color = colors.surface,
                                            border = BorderStroke(1.dp, colors.border)
                                        ) {
                                            Text(
                                                text = "不适用（点此取消）",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.inkSecondary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    else -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                onClick = { onToggleMetricNotApplicable(pt.dateKey, selectedMetricName) },
                                                shape = RoundedCornerShape(999.dp),
                                                color = colors.bloodSoft
                                            ) {
                                                Text(
                                                    text = "标为不适用",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.blood,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                            Surface(
                                                onClick = { onOpenDayEditor(pt.dateKey) },
                                                shape = RoundedCornerShape(999.dp),
                                                color = colors.surface,
                                                border = BorderStroke(1.dp, colors.border)
                                            ) {
                                                Text(
                                                    text = "补填数值",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent Blood Draw History List (all metrics per date)
                if (bloodRecords.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "历次抽血完整记录",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkPrimary
                        )
                        bloodRecords.take(6).forEach { rec ->
                            val dayMetrics = labsByDate[rec.dateKey].orEmpty()
                            Surface(
                                onClick = { onOpenDayEditor(rec.dateKey) },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.elevated.copy(alpha = 0.6f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${rec.dateKey}${if (rec.bloodTime.isNotBlank()) "  ${rec.bloodTime}" else ""}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.inkPrimary
                                        )
                                        Text("查看/编辑", style = MaterialTheme.typography.labelMedium, color = colors.blood)
                                    }
                                    if (dayMetrics.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            dayMetrics.forEach { m ->
                                                val shortName = m.metricName.substringBefore(" ")
                                                val chipText = if (m.notApplicable) {
                                                    "$shortName: 不适用"
                                                } else {
                                                    val refStr = m.refText.ifBlank { LabReportParser.formatRefRange(m.refLow, m.refHigh) }
                                                    val refSuffix = if (refStr.isNotBlank()) " ($refStr)" else ""
                                                    "$shortName: ${m.value?.let { CareScheduleEngine.formatMetric(it) } ?: ""}${if (m.flag == "H") "↑" else if (m.flag == "L") "↓" else ""}$refSuffix"
                                                }
                                                WarmPillBadge(
                                                    text = chipText,
                                                    containerColor = when {
                                                        m.notApplicable -> colors.surface
                                                        m.flag == "H" || m.flag == "L" -> colors.roseSoft
                                                        else -> colors.sageSoft
                                                    },
                                                    contentColor = when {
                                                        m.notApplicable -> colors.inkMuted
                                                        m.flag == "H" || m.flag == "L" -> colors.rose
                                                        else -> colors.sage
                                                    }
                                                )
                                            }
                                        }
                                    } else if (rec.bloodNotes.isNotBlank()) {
                                        Text(rec.bloodNotes, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Post-2-Cycle Hospital Follow-Up Hub
        item {
            val daysLeft = ChronoUnit.DAYS.between(today, sch.effectiveFollowUpDue)
            val checkedItems = remember(uiState.config.followUpChecklistCsv) {
                uiState.config.followUpChecklistCsv.split("|").filter { it.isNotBlank() }.toSet()
            }

            WarmCard(borderColor = if (uiState.config.followUpCompleted) colors.sage.copy(alpha = 0.4f) else colors.rose.copy(alpha = 0.4f)) {
                SectionHeaderRow(
                    icon = Icons.Rounded.LocalHospital,
                    iconTint = if (uiState.config.followUpCompleted) colors.sage else colors.rose,
                    iconBg = if (uiState.config.followUpCompleted) colors.sageSoft else colors.roseSoft,
                    title = "两疗程后医院复查中心",
                    subtitle = if (sch.totalDelayDays > 0) {
                        "已随疗程顺延 +${sch.totalDelayDays} 天自动重算复查日期"
                    } else {
                        "第 2 周期（服药5天+休16天满3周）结束后复查"
                    },
                    trailing = {
                        WarmPillBadge(
                            text = when {
                                uiState.config.followUpCompleted -> "已完成"
                                daysLeft > 0 -> "还有 $daysLeft 天"
                                else -> "已到复查期"
                            },
                            containerColor = if (uiState.config.followUpCompleted) colors.sageSoft else colors.roseSoft,
                            contentColor = if (uiState.config.followUpCompleted) colors.sage else colors.rose
                        )
                    }
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.elevated.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (sch.isFollowUpCustom) "已预约自定义复查日" else "按双疗程自动推算复查日",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                            Text(
                                text = CareScheduleEngine.formatChineseMDW(sch.effectiveFollowUpDue),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.inkPrimary
                            )
                        }
                        Row {
                            if (sch.isFollowUpCustom) {
                                TextButton(onClick = { onUpdateCustomFollowUp("") }) {
                                    Text("恢复默认", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            OutlinedButton(
                                onClick = { pickingFollowUpDate = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.border),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(Icons.Rounded.EditCalendar, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("改日期", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                Text(
                    text = "复诊行前准备清单 (${checkedItems.size}/${CareConstants.FOLLOW_UP_CHECKLIST_ITEMS.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.inkPrimary
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CareConstants.FOLLOW_UP_CHECKLIST_ITEMS.forEach { item ->
                        val done = item in checkedItems
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleChecklistItem(item) }
                                .background(if (done) colors.sageSoft.copy(alpha = 0.65f) else colors.elevated.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (done) colors.sage else colors.inkMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (done) colors.sage else colors.inkPrimary
                            )
                        }
                    }
                }

                Button(
                    onClick = onToggleFollowUpCompleted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.config.followUpCompleted) colors.sage else colors.rose,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        if (uiState.config.followUpCompleted) {
                            "已完成复诊（${uiState.config.followUpDate}，再点可撤销）"
                        } else {
                            "打卡已完成两疗程后医院复诊"
                        }
                    )
                }
            }
        }

        // 4. Doctor / Family Handover Summary Export Card
        item {
            WarmCard {
                SectionHeaderRow(
                    icon = Icons.Rounded.HealthAndSafety,
                    iconTint = colors.sage,
                    iconBg = colors.sageSoft,
                    title = "复诊汇总一键导出（发微信 / 给医生）",
                    subtitle = "汇总双疗程粒数、顺延记录、芬太尼部位与全部抽血指标"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val ok = CareReportExporter.shareSummaryPoster(
                                context,
                                uiState.config,
                                uiState.recordsByDate,
                                uiState.labMetrics
                            )
                            if (!ok) onShowMessage("生成复诊汇总长图失败，请重试")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.etoposide,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("发复诊长图", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = {
                            val summary = CareScheduleEngine.buildDoctorSummaryText(
                                uiState.config,
                                uiState.recordsByDate,
                                uiState.labMetrics,
                                today
                            )
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("暖程药记复诊摘要", summary))
                            onShowMessage("已复制复诊摘要文本，可直接粘贴发给医生或家人")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("复制文本摘要", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DynamicLabTrendChart(
    points: List<TimelineMetricPoint>,
    refLow: Double?,
    refHigh: Double?,
    unit: String,
    lineColor: Color,
    safeColor: Color,
    alertColor: Color,
    mutedColor: Color,
    gridColor: Color
) {
    val colors = LocalWarmCareColors.current
    val validValues = points.mapNotNull { it.value }
    if (validValues.isEmpty()) return

    val latestVal = validValues.last()
    val outOfRangeLatest = (refLow != null && latestVal < refLow) || (refHigh != null && latestVal > refHigh)
    val naCount = points.count { it.isNotApplicable }

    val lowBound = listOfNotNull(validValues.minOrNull(), refLow).min()
    val highBound = listOfNotNull(validValues.maxOrNull(), refHigh).max()
    val padding = ((highBound - lowBound) * 0.2).coerceAtLeast(if (highBound > 10) 2.0 else 0.5)
    val minV = (lowBound - padding).coerceAtLeast(0.0)
    val maxV = highBound + padding
    val span = (maxV - minV).coerceAtLeast(1.0)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "最新：${CareScheduleEngine.formatMetric(latestVal)} $unit",
                style = MaterialTheme.typography.labelLarge,
                color = if (outOfRangeLatest) alertColor else safeColor
            )
            val refLabel = when {
                refLow != null && refHigh != null -> "参考 ${CareScheduleEngine.formatMetric(refLow)}～${CareScheduleEngine.formatMetric(refHigh)}"
                refHigh != null -> "参考 <${CareScheduleEngine.formatMetric(refHigh)}"
                refLow != null -> "参考 >${CareScheduleEngine.formatMetric(refLow)}"
                else -> ""
            }
            Text(
                text = listOf(refLabel, if (naCount > 0) "不适用 ${naCount}次" else "").filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.elevated.copy(alpha = 0.55f))
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            val w = size.width
            val h = size.height

            fun yOf(v: Double): Float = h - (((v - minV) / span).toFloat() * h)

            // Reference safe band
            if (refLow != null && refHigh != null) {
                val topY = yOf(refHigh).coerceIn(0f, h)
                val botY = yOf(refLow).coerceIn(0f, h)
                drawRect(
                    color = safeColor.copy(alpha = 0.12f),
                    topLeft = Offset(0f, topY),
                    size = Size(w, (botY - topY).coerceAtLeast(2f))
                )
            }
            if (refLow != null) {
                val ly = yOf(refLow).coerceIn(0f, h)
                drawLine(
                    color = safeColor.copy(alpha = 0.55f),
                    start = Offset(0f, ly),
                    end = Offset(w, ly),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }
            if (refHigh != null) {
                val hy = yOf(refHigh).coerceIn(0f, h)
                drawLine(
                    color = safeColor.copy(alpha = 0.55f),
                    start = Offset(0f, hy),
                    end = Offset(w, hy),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            // Bottom axis
            drawLine(color = gridColor, start = Offset(0f, h), end = Offset(w, h), strokeWidth = 2f)

            val numericCoords = mutableListOf<Pair<Offset, TimelineMetricPoint>>()
            val naCoords = mutableListOf<Offset>()

            points.forEachIndexed { idx, pt ->
                val x = if (points.size == 1) w / 2f else (idx.toFloat() / (points.size - 1)) * w
                if (pt.value != null) {
                    numericCoords.add(Offset(x, yOf(pt.value).coerceIn(0f, h)) to pt)
                } else if (pt.isNotApplicable) {
                    naCoords.add(Offset(x, h - 8f))
                }
            }

            if (numericCoords.size >= 2) {
                val path = Path()
                numericCoords.forEachIndexed { idx, (pt, _) ->
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
            }

            // Draw "不适用" hollow markers on bottom baseline without breaking the real trend curve
            naCoords.forEach { pos ->
                drawCircle(color = Color.White, radius = 8f, center = pos)
                drawCircle(color = mutedColor, radius = 8f, center = pos, style = Stroke(width = 3f))
            }

            // Draw real measured points
            numericCoords.forEach { (pos, pt) ->
                val v = pt.value!!
                val abnormal = (refLow != null && v < refLow) || (refHigh != null && v > refHigh)
                drawCircle(color = Color.White, radius = 10f, center = pos)
                drawCircle(color = if (abnormal) alertColor else lineColor, radius = 7f, center = pos)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(points.first().shortDate, style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
            if (points.size > 1) {
                Text(points.last().shortDate, style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
            }
        }
    }
}
