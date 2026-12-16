package com.warmcare.meds.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.domain.CareReportExporter
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.ui.components.SectionHeaderRow
import com.warmcare.meds.ui.components.WarmCard
import com.warmcare.meds.ui.components.WarmDatePickerDialog
import com.warmcare.meds.ui.components.WarmPillBadge
import com.warmcare.meds.ui.theme.LocalWarmCareColors
import com.warmcare.meds.viewmodel.CareUiState
import java.time.temporal.ChronoUnit

@Composable
fun BloodAndReviewScreen(
    uiState: CareUiState,
    onOpenDayEditor: (String) -> Unit,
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
    val alerts = remember(uiState.recordsList) {
        CareScheduleEngine.analyzeLatestBloodAlerts(uiState.recordsList)
    }

    var selectedMetricIdx by remember { mutableIntStateOf(0) } // 0=WBC, 1=ANC, 2=PLT, 3=HGB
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

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Bone Marrow Safety Alert Card (only shown when latest CBC has low values)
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

        // 2. Blood Routine Trend Card
        item {
            val metricMeta = listOf(
                Triple("白细胞 WBC", "×10⁹/L", 3.5),
                Triple("中性粒 ANC", "×10⁹/L", 1.8),
                Triple("血小板 PLT", "×10⁹/L", 125.0),
                Triple("血红蛋白 HGB", "g/L", 115.0)
            )
            val (mTitle, mUnit, safeFloor) = metricMeta[selectedMetricIdx]
            val series = remember(bloodRecords, selectedMetricIdx) {
                bloodRecords.reversed().mapNotNull { rec ->
                    val v = when (selectedMetricIdx) {
                        0 -> rec.wbc
                        1 -> rec.anc
                        2 -> rec.plt
                        else -> rec.hgb
                    }
                    if (v != null) rec.dateKey.substring(5) to v else null
                }
            }

            WarmCard(borderColor = colors.blood.copy(alpha = 0.35f)) {
                SectionHeaderRow(
                    icon = Icons.Rounded.Bloodtype,
                    iconTint = colors.blood,
                    iconBg = colors.bloodSoft,
                    title = "血常规趋势与周达标",
                    subtitle = "本周已完成 ${weekBlood.count}/2 次 · 累计 ${bloodRecords.size} 次",
                    trailing = {
                        OutlinedButton(
                            onClick = { onOpenDayEditor(todayKey) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.blood.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.blood, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("记血检", style = MaterialTheme.typography.labelMedium, color = colors.blood)
                        }
                    }
                )

                // Metric Selector Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("WBC", "ANC", "PLT", "HGB").forEachIndexed { idx, label ->
                        val active = idx == selectedMetricIdx
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedMetricIdx = idx },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) colors.blood else colors.elevated
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color.White else colors.inkSecondary
                                )
                            }
                        }
                    }
                }

                if (series.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.elevated.copy(alpha = 0.65f))
                            .padding(vertical = 22.dp, horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "录入任意一次血检的 $mTitle 数值后，这里会自动绘出变化趋势与安全参考线（参考下限 ${CareScheduleEngine.formatMetric(safeFloor)} $mUnit）",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                } else {
                    BloodTrendMiniChart(
                        points = series,
                        safeFloor = safeFloor,
                        unit = mUnit,
                        lineColor = colors.blood,
                        safeColor = colors.sage,
                        lowColor = colors.rose,
                        gridColor = colors.border
                    )
                }

                // Recent Blood Log List
                if (bloodRecords.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        bloodRecords.take(6).forEach { rec ->
                            val metrics = buildList {
                                rec.wbc?.let { add("WBC ${CareScheduleEngine.formatMetric(it)}") }
                                rec.anc?.let { add("ANC ${CareScheduleEngine.formatMetric(it)}") }
                                rec.plt?.let { add("PLT ${CareScheduleEngine.formatMetric(it)}") }
                                rec.hgb?.let { add("HGB ${CareScheduleEngine.formatMetric(it)}") }
                            }.joinToString(" · ")

                            Surface(
                                onClick = { onOpenDayEditor(rec.dateKey) },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.elevated.copy(alpha = 0.6f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${rec.dateKey}${if (rec.bloodTime.isNotBlank()) "  ${rec.bloodTime}" else ""}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.inkPrimary
                                        )
                                        Text(
                                            text = listOf(metrics, rec.bloodNotes)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" | ")
                                                .ifBlank { "已完成血常规（点击补填具体指标）" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.inkSecondary
                                        )
                                    }
                                    Text("编辑", style = MaterialTheme.typography.labelMedium, color = colors.blood)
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
                    subtitle = "第 2 周期（服药5天+休16天满3周）结束后复查",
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

                // Follow-up date row + custom date picker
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

                // Follow-up prep checklist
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
                    subtitle = "汇总双疗程粒数、芬太尼部位轮换、历次血常规与身体反应"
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
                                uiState.recordsByDate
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
private fun BloodTrendMiniChart(
    points: List<Pair<String, Double>>,
    safeFloor: Double,
    unit: String,
    lineColor: Color,
    safeColor: Color,
    lowColor: Color,
    gridColor: Color
) {
    val colors = LocalWarmCareColors.current
    val values = points.map { it.second }
    val minV = minOf(values.min(), safeFloor * 0.75)
    val maxV = maxOf(values.max(), safeFloor * 1.35)
    val span = (maxV - minV).coerceAtLeast(1.0)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "最新：${CareScheduleEngine.formatMetric(values.last())} $unit",
                style = MaterialTheme.typography.labelLarge,
                color = if (values.last() < safeFloor) lowColor else safeColor
            )
            Text(
                text = "参考下限 ${CareScheduleEngine.formatMetric(safeFloor)} $unit",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.elevated.copy(alpha = 0.55f))
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            val w = size.width
            val h = size.height

            // Safe floor dashed line
            val floorY = h - (((safeFloor - minV) / span).toFloat() * h)
            drawLine(
                color = safeColor.copy(alpha = 0.65f),
                start = Offset(0f, floorY),
                end = Offset(w, floorY),
                strokeWidth = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )

            // Bottom axis
            drawLine(
                color = gridColor,
                start = Offset(0f, h),
                end = Offset(w, h),
                strokeWidth = 2f
            )

            val coords = points.mapIndexed { idx, (_, v) ->
                val x = if (points.size == 1) w / 2f else (idx.toFloat() / (points.size - 1)) * w
                val y = h - (((v - minV) / span).toFloat() * h)
                Offset(x, y) to v
            }

            if (coords.size >= 2) {
                val path = Path()
                coords.forEachIndexed { idx, (pt, _) ->
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
            }

            coords.forEach { (pt, v) ->
                val dotColor = if (v < safeFloor) lowColor else lineColor
                drawCircle(color = Color.White, radius = 10f, center = pt)
                drawCircle(color = dotColor, radius = 7f, center = pt)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(points.first().first, style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
            if (points.size > 1) {
                Text(points.last().first, style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
            }
        }
    }
}
