package com.warmcare.meds.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.FentanylStage
import com.warmcare.meds.ui.components.SectionHeaderRow
import com.warmcare.meds.ui.components.WarmCard
import com.warmcare.meds.ui.components.WarmDatePickerDialog
import com.warmcare.meds.ui.components.WarmPillBadge
import com.warmcare.meds.ui.theme.LocalWarmCareColors
import com.warmcare.meds.viewmodel.CareUiState

@Composable
fun CycleCalendarScreen(
    uiState: CareUiState,
    onUpdateCycle1Start: (String) -> Unit,
    onUpdateCycle2Start: (String) -> Unit,
    onShiftCycle1ToToday: () -> Unit,
    onOpenDayEditor: (String) -> Unit,
    onToggleFollowUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWarmCareColors.current
    val sch = uiState.schedule
    val today = uiState.today

    var activeCycle by remember {
        mutableIntStateOf(if (today.isBefore(sch.c2Start)) 1 else 2)
    }
    var pickingCycle1 by remember { mutableStateOf(false) }
    var pickingCycle2 by remember { mutableStateOf(false) }
    var showShiftConfirm by remember { mutableStateOf(false) }

    if (pickingCycle1) {
        WarmDatePickerDialog(
            initialDate = sch.c1Start,
            title = "选择第一疗程第1天（依托泊苷开服日）",
            onDismiss = { pickingCycle1 = false },
            onConfirm = { picked ->
                pickingCycle1 = false
                onUpdateCycle1Start(CareScheduleEngine.formatDateKey(picked))
            }
        )
    }

    if (pickingCycle2) {
        WarmDatePickerDialog(
            initialDate = sch.c2Start,
            title = "自定义第二疗程第1天",
            onDismiss = { pickingCycle2 = false },
            onConfirm = { picked ->
                pickingCycle2 = false
                onUpdateCycle2Start(CareScheduleEngine.formatDateKey(picked))
            }
        )
    }

    if (showShiftConfirm) {
        AlertDialog(
            onDismissRequest = { showShiftConfirm = false },
            title = { Text("确认顺延至今日第 1 天？") },
            text = {
                Text("将把第一疗程依托泊苷开服日改为今天（${CareScheduleEngine.formatDateKey(today)}），按吃5天+休16天重新排期。已记录的芬太尼与血检不受影响。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showShiftConfirm = false
                        onShiftCycle1ToToday()
                    }
                ) { Text("确认顺延") }
            },
            dismissButton = {
                TextButton(onClick = { showShiftConfirm = false }) { Text("取消") }
            }
        )
    }

    val cycleStart = if (activeCycle == 1) sch.c1Start else sch.c2Start
    val cycleEnd = if (activeCycle == 1) sch.c1End else sch.c2End
    val weeks = remember(cycleStart, cycleEnd) {
        CareScheduleEngine.getCycleWeeks(cycleStart, cycleEnd)
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Schedule Config & Cycle Switcher Card
        item {
            WarmCard {
                SectionHeaderRow(
                    icon = Icons.Rounded.CalendarMonth,
                    iconTint = colors.etoposide,
                    iconBg = colors.etoposideSoft,
                    title = "自然周全景记录表",
                    subtitle = if (sch.totalDelayDays > 0) {
                        "因暂停/未按时服用，整体疗程已顺延 +${sch.totalDelayDays} 天 · 轻点任意日期可调整"
                    } else {
                        "轻点任意一天即可补录依托泊苷、未按时服用顺延、芬太尼与血检"
                    }
                )

                // Start date pickers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pickingCycle1 = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.border),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("第一疗程起始", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                            Text(CareScheduleEngine.formatDateKey(sch.c1Start), style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
                        }
                    }
                    OutlinedButton(
                        onClick = { pickingCycle2 = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.border),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("第二疗程起始", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                            Text(CareScheduleEngine.formatDateKey(sch.c2Start), style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
                        }
                    }
                }

                // Shift to today button + Cycle 1 / 2 tabs
                OutlinedButton(
                    onClick = { showShiftConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.etoposide.copy(alpha = 0.4f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventRepeat,
                        contentDescription = null,
                        tint = colors.etoposide,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("一键顺延第一疗程至今日第 1 天", style = MaterialTheme.typography.labelMedium, color = colors.etoposide)
                }

                // Segmented Cycle Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.elevated)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CycleTabButton(
                        label = "第一疗程 (${CareScheduleEngine.formatShortMD(sch.c1Start)}～${CareScheduleEngine.formatShortMD(sch.c1End)})",
                        selected = activeCycle == 1,
                        accent = colors.etoposide,
                        onClick = { activeCycle = 1 },
                        modifier = Modifier.weight(1f)
                    )
                    CycleTabButton(
                        label = "第二疗程 (${CareScheduleEngine.formatShortMD(sch.c2Start)}～${CareScheduleEngine.formatShortMD(sch.c2End)})",
                        selected = activeCycle == 2,
                        accent = colors.fentanyl,
                        onClick = { activeCycle = 2 },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Natural Weeks (Monday - Sunday)
        itemsIndexed(weeks) { weekIdx, monday ->
            val sunday = monday.plusDays(6)
            val weekBlood = CareScheduleEngine.getNaturalWeekBloodInfo(monday, uiState.recordsByDate)

            WarmCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "自然周 ${weekIdx + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "周一 ${CareScheduleEngine.formatShortMD(monday)} ～ 周日 ${CareScheduleEngine.formatShortMD(sunday)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                    WarmPillBadge(
                        text = "本周血检 ${weekBlood.count}/2",
                        containerColor = if (weekBlood.count >= 2) colors.sageSoft else colors.bloodSoft,
                        contentColor = if (weekBlood.count >= 2) colors.sage else colors.blood
                    )
                }

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                        Text(
                            text = w,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted
                        )
                    }
                }

                // 7 day cells
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (i in 0..6) {
                        val date = monday.plusDays(i.toLong())
                        val key = CareScheduleEngine.formatDateKey(date)
                        val rec = uiState.recordsByDate[key]
                        val role = CareScheduleEngine.getEtoposideDayRole(date, sch, uiState.recordsByDate)
                        val fen = CareScheduleEngine.getFentanylStatusForDate(date, uiState.recordsByDate)
                        val isToday = date == today
                        val inActiveCycle = role.cycle == activeCycle
                        val capCount = rec?.capsuleCount ?: 0
                        val hasBlood = rec?.bloodTest == true

                        val bgColor = when {
                            !inActiveCycle -> colors.elevated.copy(alpha = 0.45f)
                            role.isSkippedDay -> colors.bloodSoft
                            role.isMedDay && capCount == 4 -> colors.sageSoft
                            role.isMedDay -> colors.etoposideSoft
                            else -> colors.elevated.copy(alpha = 0.85f)
                        }
                        val borderColor = if (isToday) colors.etoposide else colors.border

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(92.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenDayEditor(key) },
                            shape = RoundedCornerShape(12.dp),
                            color = bgColor,
                            border = BorderStroke(if (isToday) 1.8.dp else 0.8.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (isToday) "今" else "${date.monthValue}/${date.dayOfMonth}",
                                    fontSize = 10.sp,
                                    fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Bold,
                                    color = if (isToday) colors.etoposide else colors.inkPrimary,
                                    maxLines = 1
                                )

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // Etoposide tag
                                    val medText = when {
                                        role.isSkippedDay -> "暂缓"
                                        role.inCycle && role.isMedDay -> if (capCount == 4) "药4/4" else "药$capCount/4"
                                        role.inCycle -> "休D${role.restDayIndex}"
                                        else -> ""
                                    }
                                    if (medText.isNotEmpty()) {
                                        TinyCalendarTag(
                                            text = medText,
                                            bg = when {
                                                role.isSkippedDay -> colors.blood.copy(alpha = 0.26f)
                                                role.isMedDay -> if (capCount == 4) colors.sage.copy(alpha = 0.2f) else colors.etoposide.copy(alpha = 0.2f)
                                                else -> colors.surface.copy(alpha = 0.7f)
                                            },
                                            fg = when {
                                                role.isSkippedDay -> colors.blood
                                                role.isMedDay -> if (capCount == 4) colors.sage else colors.etoposide
                                                else -> colors.inkMuted
                                            }
                                        )
                                    }

                                    // Fentanyl tag
                                    val extraCnt = rec?.extraPatchCount ?: 0
                                    if (fen.shortCalendarText.isNotEmpty() || extraCnt > 0) {
                                        val urgentFen = fen.stage == FentanylStage.DUE_TODAY || fen.stage == FentanylStage.OVERDUE
                                        val fenLabel = when (fen.stage) {
                                            FentanylStage.APPLIED_TODAY -> if (extraCnt > 0) "贴${fen.appliedCount}+$extraCnt" else "贴${fen.appliedCount}/2"
                                            FentanylStage.WEARING -> if (extraCnt > 0) "贴+${extraCnt}" else "贴D${fen.dayIndex}"
                                            FentanylStage.DUE_TODAY -> if (extraCnt > 0) "换+${extraCnt}" else "换贴!"
                                            FentanylStage.OVERDUE -> if (extraCnt > 0) "超+${extraCnt}" else "超期!"
                                            FentanylStage.NONE -> "+${extraCnt}贴"
                                        }
                                        TinyCalendarTag(
                                            text = fenLabel,
                                            bg = if (urgentFen || extraCnt > 0) colors.rose.copy(alpha = 0.22f) else colors.fentanyl.copy(alpha = 0.18f),
                                            fg = if (urgentFen || extraCnt > 0) colors.rose else colors.fentanyl
                                        )
                                    }

                                    // Blood tag
                                    if (hasBlood) {
                                        TinyCalendarTag(
                                            text = "血检",
                                            bg = colors.blood.copy(alpha = 0.22f),
                                            fg = colors.blood
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Follow-up Banner
        item {
            WarmCard(borderColor = colors.rose.copy(alpha = 0.35f)) {
                SectionHeaderRow(
                    icon = Icons.Rounded.LocalHospital,
                    iconTint = if (uiState.config.followUpCompleted) colors.sage else colors.rose,
                    iconBg = if (uiState.config.followUpCompleted) colors.sageSoft else colors.roseSoft,
                    title = "两疗程后医院复诊节点",
                    subtitle = "双疗程（42天）至 ${CareScheduleEngine.formatChineseMDW(sch.c2End)} 结束，建议 ${CareScheduleEngine.formatChineseMDW(sch.effectiveFollowUpDue)} 起复查"
                )
                Button(
                    onClick = onToggleFollowUp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.config.followUpCompleted) colors.sage else colors.rose,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (uiState.config.followUpCompleted) "已完成复诊（再点可撤销）" else "登记已完成医院复诊")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CycleTabButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWarmCareColors.current
    Surface(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colors.surface else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.45f)) else null
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TinyCalendarTag(
    text: String,
    bg: Color,
    fg: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}
