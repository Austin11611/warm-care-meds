package com.warmcare.meds.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.data.ExtraFentanylPatch
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.FentanylStage
import com.warmcare.meds.ui.components.AddExtraPatchDialog
import com.warmcare.meds.ui.components.SectionHeaderRow
import com.warmcare.meds.ui.components.WarmCard
import com.warmcare.meds.ui.components.WarmPillBadge
import com.warmcare.meds.ui.components.WarmTimePickerDialog
import com.warmcare.meds.ui.theme.LocalWarmCareColors
import com.warmcare.meds.viewmodel.CareUiState
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayCareScreen(
    uiState: CareUiState,
    onToggleCapsule: (Int) -> Unit,
    onToggleAllCapsules: () -> Unit,
    onMarkTodaySkipped: (String) -> Unit,
    onResumeTodayEtoposide: () -> Unit,
    onPostponePastMedDays: (List<LocalDate>, String) -> Unit,
    onUpdateReminderTime: (String) -> Unit,
    onTogglePatch: (Int) -> Unit,
    onCheckAllPatches: (String?) -> Unit,
    onUpdatePatchSite: (String) -> Unit,
    onAddExtraPatch: (String, ExtraFentanylPatch) -> Unit,
    onToggleExtraPatchRemoved: (String, String) -> Unit,
    onRemoveExtraPatch: (String, String) -> Unit,
    onToggleBloodToday: () -> Unit,
    onOpenLabScan: (String) -> Unit,
    onToggleFollowUp: () -> Unit,
    onOpenDayEditor: (String) -> Unit,
    onNavigateToBloodReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWarmCareColors.current
    val today = uiState.today
    val todayKey = CareScheduleEngine.formatDateKey(today)
    val todayRec = uiState.recordsByDate[todayKey] ?: DailyCareEntity(dateKey = todayKey)
    val role = CareScheduleEngine.getEtoposideDayRole(today, uiState.schedule, uiState.recordsByDate)
    val fen = CareScheduleEngine.getFentanylStatusForDate(today, uiState.recordsByDate)
    val activeExtraPatches = remember(today, uiState.recordsByDate) {
        CareScheduleEngine.getActiveExtraPatches(today, uiState.recordsByDate)
    }
    val weekBlood = CareScheduleEngine.getNaturalWeekBloodInfo(today, uiState.recordsByDate)
    val unrecordedPast = remember(today, uiState.schedule, uiState.recordsByDate) {
        CareScheduleEngine.findUnrecordedPastMedDates(today, uiState.schedule, uiState.recordsByDate)
    }

    var showReminderTimeDialog by remember { mutableStateOf(false) }
    var showAddExtraPatchDialog by remember { mutableStateOf(false) }
    var showSkipReasonDialog by remember { mutableStateOf(false) }
    var selectedSkipReason by remember { mutableStateOf("身体不适") }
    var customSkipReason by remember { mutableStateOf("") }

    if (showAddExtraPatchDialog) {
        AddExtraPatchDialog(
            dateKey = todayKey,
            recommendedSite = fen.recommendedNextSite,
            onDismiss = { showAddExtraPatchDialog = false },
            onConfirm = { newPatch ->
                showAddExtraPatchDialog = false
                onAddExtraPatch(todayKey, newPatch)
            }
        )
    }

    if (showReminderTimeDialog) {
        val initTime = CareScheduleEngine.parseTimeOrNull(uiState.config.etoposideReminderTime) ?: LocalTime.of(20, 0)
        WarmTimePickerDialog(
            initialTime = initTime,
            title = "设置依托泊苷每日服药提醒时间",
            onDismiss = { showReminderTimeDialog = false },
            onConfirm = { picked ->
                showReminderTimeDialog = false
                onUpdateReminderTime(CareScheduleEngine.formatTimeHM(picked))
            }
        )
    }

    if (showSkipReasonDialog) {
        AlertDialog(
            onDismissRequest = { showSkipReasonDialog = false },
            title = { Text("记录今日未按时服用依托泊苷") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "标记后今日不计入 5 个服药日，后续剩余服药日、16 天休息期、第二疗程及复查日期都会自动整体后延 1 天。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CareConstants.SKIP_REASONS.forEach { reason ->
                            val active = selectedSkipReason == reason
                            Surface(
                                onClick = { selectedSkipReason = reason },
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) colors.blood else colors.elevated,
                                border = BorderStroke(1.dp, if (active) colors.blood else colors.border)
                            ) {
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color.White else colors.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customSkipReason,
                        onValueChange = { customSkipReason = it },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text("补充说明（选填）") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val finalReason = listOf(selectedSkipReason, customSkipReason.trim())
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        showSkipReasonDialog = false
                        customSkipReason = ""
                        onMarkTodaySkipped(finalReason)
                    }
                ) { Text("确认暂缓并顺延疗程", fontWeight = FontWeight.Bold, color = colors.blood) }
            },
            dismissButton = {
                TextButton(onClick = { showSkipReasonDialog = false }) { Text("取消") }
            }
        )
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Cycle Overview Card
        item {
            WarmCard(
                containerColor = colors.surface,
                borderColor = colors.border
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = CareScheduleEngine.formatChineseMDW(today),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                role.isSkippedDay -> "第${if (role.cycle == 1) "一" else "二"}疗程 · 今日暂缓服药"
                                role.inCycle -> "第${if (role.cycle == 1) "一" else "二"}疗程 · ${if (role.isMedDay) "服药第 ${role.medDayIndex}/5 天" else "休息第 ${role.restDayIndex}/16 天"}"
                                else -> role.label
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.inkPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        WarmPillBadge(
                            text = "${uiState.stats.percent}%",
                            containerColor = colors.etoposideSoft,
                            contentColor = colors.etoposide
                        )
                        if (uiState.schedule.totalDelayDays > 0) {
                            WarmPillBadge(
                                text = "已顺延 +${uiState.schedule.totalDelayDays} 天",
                                containerColor = colors.bloodSoft,
                                contentColor = colors.blood
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "依托泊苷双疗程总进度",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                        Text(
                            text = "${uiState.stats.totalTaken} / 40 粒",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.etoposide
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (uiState.stats.percent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = colors.etoposide,
                        trackColor = colors.elevated,
                        strokeCap = StrokeCap.Round
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniStatTile(
                        label = "第一疗程",
                        value = "${uiState.stats.c1Taken}/20粒",
                        accent = colors.etoposide,
                        modifier = Modifier.weight(1f)
                    )
                    MiniStatTile(
                        label = "第二疗程",
                        value = "${uiState.stats.c2Taken}/20粒",
                        accent = colors.fentanyl,
                        modifier = Modifier.weight(1f)
                    )
                    MiniStatTile(
                        label = "本周血检",
                        value = "${weekBlood.count}/2次",
                        accent = if (weekBlood.count >= 2) colors.sage else colors.blood,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 1.5 Unrecorded Past Med Days Auto-Postpone Helper Banner
        if (unrecordedPast.isNotEmpty()) {
            item {
                WarmCard(
                    containerColor = colors.bloodSoft,
                    borderColor = colors.blood.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = "检测到前 ${unrecordedPast.size} 天（${unrecordedPast.joinToString("、") { CareScheduleEngine.formatShortMD(it) }}）未记录服依托泊苷",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "如果当时因身体状况未按时服用，点击下方即可将这 ${unrecordedPast.size} 天记为「未按时服用」，并将剩余疗程与复查日期顺延至今日继续。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    Button(
                        onClick = { onPostponePastMedDays(unrecordedPast, "前几日未按时服用，顺延至今日继续") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.blood, contentColor = Color.White)
                    ) {
                        Text("标记前 ${unrecordedPast.size} 天未服，疗程顺延至今日继续", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 2. Today Etoposide Card (Active Med Day / Skipped Day / Rest Day)
        item {
            if (role.isSkippedDay) {
                WarmCard(
                    containerColor = colors.surface,
                    borderColor = colors.blood.copy(alpha = 0.45f)
                ) {
                    SectionHeaderRow(
                        icon = Icons.Rounded.PauseCircleOutline,
                        iconTint = colors.blood,
                        iconBg = colors.bloodSoft,
                        title = "今日已标记：未按时服用依托泊苷",
                        subtitle = role.skipReason.ifBlank { "整体疗程与复查日已自动向后顺延" },
                        trailing = {
                            WarmPillBadge(
                                text = "疗程顺延中",
                                containerColor = colors.bloodSoft,
                                contentColor = colors.blood
                            )
                        }
                    )
                    Text(
                        text = "今日不计入 5 个服药日；后续一旦恢复服药，将自动从恢复当天继续计数并顺延整个疗程及复查日（当前预计复查：${CareScheduleEngine.formatChineseMDW(uiState.schedule.effectiveFollowUpDue)}）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    Button(
                        onClick = onResumeTodayEtoposide,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.etoposide, contentColor = Color.White)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("今天恢复服药（改回正常服药日）", style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else if (role.isMedDay) {
                val takenCount = todayRec.capsuleCount
                val remTimeStr = uiState.config.etoposideReminderTime
                WarmCard(
                    containerColor = colors.surface,
                    borderColor = colors.etoposide.copy(alpha = 0.35f)
                ) {
                    SectionHeaderRow(
                        icon = Icons.Rounded.Medication,
                        iconTint = colors.etoposide,
                        iconBg = colors.etoposideSoft,
                        title = "依托泊苷胶囊 · 共 4 粒",
                        subtitle = "${role.label} · 计划 $remTimeStr 温水整粒吞服",
                        trailing = {
                            WarmPillBadge(
                                text = "$takenCount / 4 粒",
                                containerColor = if (takenCount == 4) colors.sageSoft else colors.etoposideSoft,
                                contentColor = if (takenCount == 4) colors.sage else colors.etoposide
                            )
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (takenCount == 4) {
                                "今日 4 粒已全部完成打卡，请多喝温水注意休息。"
                            } else {
                                "点下方胶囊打卡；若今日身体不适暂未服药，可点下方「未按时服用」自动顺延疗程。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = { showReminderTimeDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            color = colors.elevated
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccessTime,
                                    contentDescription = "调整服药时间",
                                    tint = colors.inkSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = remTimeStr,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.inkPrimary
                                )
                            }
                        }
                    }

                    // 2x2 grid of 4 tactile capsules
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (row in 0..1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (col in 0..1) {
                                    val idx = row * 2 + col
                                    val checked = todayRec.capsules[idx]
                                    val tLabel = todayRec.capsuleTimes[idx].ifBlank { remTimeStr }
                                    DoseToggleButton(
                                        title = "第 ${idx + 1} 粒",
                                        subtitle = if (checked) "已服 $tLabel" else "点此打卡",
                                        checked = checked,
                                        activeBg = colors.etoposide,
                                        inactiveBg = colors.elevated,
                                        onClick = { onToggleCapsule(idx) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onToggleAllCapsules,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (takenCount == 4) colors.sage else colors.etoposide,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = if (takenCount == 4) Icons.Rounded.CheckCircle else Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (takenCount == 4) "今日 4 粒已全部完成（再点可撤销）" else "一键打卡今晚 4 粒依托泊苷",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (takenCount == 0) {
                        OutlinedButton(
                            onClick = { showSkipReasonDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.blood.copy(alpha = 0.5f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PauseCircleOutline,
                                contentDescription = null,
                                tint = colors.blood,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "今日未按时服用（暂停 · 整体疗程自动后延）",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.blood
                            )
                        }
                    }
                }
            } else {
                val restHint = when {
                    role.cycle == 1 && !role.isMedDay -> {
                        val d = ChronoUnit.DAYS.between(today, uiState.schedule.c2Start).coerceAtLeast(0)
                        "第一疗程休息期（第 ${role.restDayIndex}/16 天），今日无需服用依托泊苷；距第二疗程开服（${CareScheduleEngine.formatShortMD(uiState.schedule.c2Start)}）还有 $d 天。"
                    }
                    role.cycle == 2 && !role.isMedDay -> {
                        val d = ChronoUnit.DAYS.between(today, uiState.schedule.effectiveFollowUpDue).coerceAtLeast(0)
                        "第二疗程休息期（第 ${role.restDayIndex}/16 天），今日无需服胶囊；距两疗程后复诊（${CareScheduleEngine.formatShortMD(uiState.schedule.effectiveFollowUpDue)}）还有 $d 天。"
                    }
                    else -> "今日非依托泊苷服药日，请安心休养，按计划关注芬太尼换贴与自然周血常规检查。"
                }
                WarmCard(
                    containerColor = colors.surface,
                    borderColor = colors.sage.copy(alpha = 0.35f)
                ) {
                    SectionHeaderRow(
                        icon = Icons.Rounded.Spa,
                        iconTint = colors.sage,
                        iconBg = colors.sageSoft,
                        title = "今日为依托泊苷休息期",
                        subtitle = role.label
                    )
                    Text(
                        text = restHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                    OutlinedButton(
                        onClick = { onOpenDayEditor(todayKey) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditCalendar,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("记录今日体感 / 补录用药详情")
                    }
                }
            }
        }

        // 3. Today Fentanyl Patch Card
        item {
            val isUrgent = fen.stage == FentanylStage.DUE_TODAY || fen.stage == FentanylStage.OVERDUE
            val badgeBg = when (fen.stage) {
                FentanylStage.APPLIED_TODAY -> colors.sageSoft
                FentanylStage.DUE_TODAY, FentanylStage.OVERDUE -> colors.roseSoft
                else -> colors.fentanylSoft
            }
            val badgeFg = when (fen.stage) {
                FentanylStage.APPLIED_TODAY -> colors.sage
                FentanylStage.DUE_TODAY, FentanylStage.OVERDUE -> colors.rose
                else -> colors.fentanyl
            }

            var siteMenuExpanded by remember { mutableStateOf(false) }

            WarmCard(
                containerColor = colors.surface,
                borderColor = if (isUrgent) colors.rose.copy(alpha = 0.45f) else colors.fentanyl.copy(alpha = 0.32f)
            ) {
                SectionHeaderRow(
                    icon = Icons.Rounded.Healing,
                    iconTint = colors.fentanyl,
                    iconBg = colors.fentanylSoft,
                    title = "芬太尼透皮贴 · 2.5mg × 2片",
                    subtitle = "总量 5mg · 每满 72 小时（3天）换贴",
                    trailing = {
                        WarmPillBadge(
                            text = fen.badgeText,
                            containerColor = badgeBg,
                            contentColor = badgeFg
                        )
                    }
                )

                val detailText = buildString {
                    when (fen.stage) {
                        FentanylStage.APPLIED_TODAY -> {
                            append("下次换贴：${fen.nextChangeDate?.let { CareScheduleEngine.formatChineseMDW(it) }.orEmpty()}")
                            if (fen.lastTimeLabel.isNotBlank()) append(" ${fen.lastTimeLabel}")
                            if (fen.lastSite.isNotBlank()) append(" · 当前部位：${fen.lastSite}")
                        }
                        FentanylStage.WEARING -> {
                            append("上次贴敷：${fen.lastDate?.let { CareScheduleEngine.formatChineseMDW(it) }.orEmpty()}")
                            if (fen.lastTimeLabel.isNotBlank()) append(" ${fen.lastTimeLabel}")
                            if (fen.lastSite.isNotBlank()) append("（${fen.lastSite}）")
                            append("\n下次换贴：${fen.nextChangeDate?.let { CareScheduleEngine.formatChineseMDW(it) }.orEmpty()}")
                            fen.remainingHours?.takeIf { it > 0 }?.let { hrs ->
                                val d = hrs / 24
                                val h = hrs % 24
                                append(" · 约剩余 ${if (d > 0) "${d}天" else ""}${h}小时")
                            }
                        }
                        FentanylStage.DUE_TODAY -> {
                            append("上次贴敷（${fen.lastDate?.let { CareScheduleEngine.formatShortMD(it) }.orEmpty()} ${fen.lastTimeLabel}）已满 72 小时，请揭除旧贴清洁皮肤后更换 2 片新贴。")
                        }
                        FentanylStage.OVERDUE -> {
                            append("距上次贴敷（${fen.lastDate?.let { CareScheduleEngine.formatShortMD(it) }.orEmpty()}）已超 3 天，请尽快确认是否已更换新贴。")
                        }
                        FentanylStage.NONE -> {
                            append("记录贴敷后将自动启动 72 小时倒计时，并智能提示下一次皮肤轮换部位。")
                        }
                    }
                }

                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )

                if (fen.recommendedNextSite.isNotBlank() && fen.stage != FentanylStage.APPLIED_TODAY) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.fentanylSoft.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Autorenew,
                                contentDescription = null,
                                tint = colors.fentanyl,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "建议本次轮换部位：${fen.recommendedNextSite}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = colors.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (i in 0..1) {
                        val checked = todayRec.patches[i]
                        val tLabel = todayRec.patchTimes[i].ifBlank { "已贴" }
                        DoseToggleButton(
                            title = "第 ${i + 1} 片 · 2.5mg",
                            subtitle = if (checked) "已贴好 $tLabel" else "点此贴敷打卡",
                            checked = checked,
                            activeBg = colors.fentanyl,
                            inactiveBg = colors.elevated,
                            onClick = { onTogglePatch(i) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1.25f)) {
                        OutlinedButton(
                            onClick = { siteMenuExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.border),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text(
                                text = todayRec.patchSite.ifBlank { "选择贴敷部位..." },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = siteMenuExpanded,
                            onDismissRequest = { siteMenuExpanded = false }
                        ) {
                            CareConstants.ALL_PATCH_SITES.forEach { site ->
                                DropdownMenuItem(
                                    text = { Text(site, style = MaterialTheme.typography.bodyMedium) },
                                    onClick = {
                                        siteMenuExpanded = false
                                        onUpdatePatchSite(site)
                                    }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { onCheckAllPatches(todayRec.patchSite.ifBlank { fen.recommendedNextSite }) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.fentanyl,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Text(
                            text = if (todayRec.patchCount == 2) "已贴 2/2 片" else "一键贴好2片",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }

                // Active temporary extra patches across recent days
                if (todayRec.extraPatchCount > 0 || activeExtraPatches.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.roseSoft.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, colors.rose.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "临时追加芬太尼（贴敷中 ${activeExtraPatches.size} 贴）",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.rose
                                )
                                if (todayRec.extraPatchCount > 0) {
                                    Text(
                                        text = "今日总贴 ${CareScheduleEngine.formatMetric(todayRec.totalPatchDoseMg)}mg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkSecondary
                                    )
                                }
                            }
                            if (activeExtraPatches.isEmpty()) {
                                Text(
                                    text = "今日追加的临时贴已全部标记揭除",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkSecondary
                                )
                            } else {
                                activeExtraPatches.forEach { ap ->
                                    val remText = when {
                                        ap.remainingHours == null -> "独立计时72h"
                                        ap.remainingHours > 0 -> {
                                            val d = ap.remainingHours / 24
                                            val h = ap.remainingHours % 24
                                            "约剩 ${if (d > 0) "${d}天" else ""}${h}小时满72h"
                                        }
                                        else -> "已满72h · 请确认揭除"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = colors.surface,
                                        border = BorderStroke(1.dp, colors.border)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${CareScheduleEngine.formatShortMD(ap.date)} ${ap.patch.time} · 追加 ${CareScheduleEngine.formatMetric(ap.patch.doseMg)}mg",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.inkPrimary
                                                )
                                                val sub = listOfNotNull(
                                                    ap.patch.site.takeIf { it.isNotBlank() },
                                                    ap.patch.reason.takeIf { it.isNotBlank() },
                                                    remText
                                                ).joinToString(" · ")
                                                Text(
                                                    text = sub,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if ((ap.remainingHours ?: 1L) <= 0L) colors.rose else colors.inkSecondary
                                                )
                                            }
                                            TextButton(
                                                onClick = { onToggleExtraPatchRemoved(ap.dateKey, ap.patch.id) },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("已揭除", style = MaterialTheme.typography.labelSmall, color = colors.sage)
                                            }
                                            Surface(
                                                onClick = { onRemoveExtraPatch(ap.dateKey, ap.patch.id) },
                                                shape = CircleShape,
                                                color = Color.Transparent
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "删除",
                                                    tint = colors.inkMuted,
                                                    modifier = Modifier
                                                        .padding(4.dp)
                                                        .size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showAddExtraPatchDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.fentanyl.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.fentanyl,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "疼痛加剧 · 临时追加一贴芬太尼",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.fentanyl
                    )
                }
            }
        }

        // 4. This Week Blood Test (with OCR Scan) + Post-2-Cycle Hospital Review
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WarmCard(
                    modifier = Modifier.weight(1f),
                    borderColor = if (weekBlood.count >= 2) colors.sage.copy(alpha = 0.35f) else colors.blood.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bloodtype,
                            contentDescription = null,
                            tint = colors.blood,
                            modifier = Modifier.size(22.dp)
                        )
                        WarmPillBadge(
                            text = "本周 ${weekBlood.count}/2",
                            containerColor = if (weekBlood.count >= 2) colors.sageSoft else colors.bloodSoft,
                            contentColor = if (weekBlood.count >= 2) colors.sage else colors.blood
                        )
                    }
                    Text(
                        text = "抽血检查",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "${CareScheduleEngine.formatShortMD(weekBlood.monday)}～${CareScheduleEngine.formatShortMD(weekBlood.sunday)} 每周 2 次",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    Button(
                        onClick = { onOpenLabScan(todayKey) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.blood,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("扫化验单录入", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onToggleBloodToday,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (todayRec.bloodTest) colors.sage else colors.border),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text(
                            text = if (todayRec.bloodTest) "今日已血检 ✓" else "快速打卡血检",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (todayRec.bloodTest) colors.sage else colors.inkPrimary
                        )
                    }
                }

                val daysToFollow = ChronoUnit.DAYS.between(today, uiState.schedule.effectiveFollowUpDue)
                WarmCard(
                    modifier = Modifier.weight(1f),
                    borderColor = if (uiState.config.followUpCompleted) colors.sage.copy(alpha = 0.35f) else colors.rose.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalHospital,
                            contentDescription = null,
                            tint = if (uiState.config.followUpCompleted) colors.sage else colors.rose,
                            modifier = Modifier.size(22.dp)
                        )
                        WarmPillBadge(
                            text = when {
                                uiState.config.followUpCompleted -> "已复诊"
                                daysToFollow > 0 -> "还有${daysToFollow}天"
                                else -> "已到复诊期"
                            },
                            containerColor = if (uiState.config.followUpCompleted) colors.sageSoft else colors.roseSoft,
                            contentColor = if (uiState.config.followUpCompleted) colors.sage else colors.rose
                        )
                    }
                    Text(
                        text = "两疗程后复查",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = CareScheduleEngine.formatChineseMDW(uiState.schedule.effectiveFollowUpDue),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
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
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = if (uiState.config.followUpCompleted) "已完成复诊" else "登记复诊完成",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = onNavigateToBloodReview,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.border),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text("指标曲线与汇总", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Reminder indicator footer
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.elevated.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (uiState.config.remindersEnabled) {
                            "离线提醒已开启：服药日 ${uiState.config.etoposideReminderTime} · 芬太尼满72h · 复诊前提醒"
                        } else {
                            "本地通知提醒当前已关闭，可在「导入备份」中随时开启"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MiniStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalWarmCareColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.elevated.copy(alpha = 0.75f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}

@Composable
private fun DoseToggleButton(
    title: String,
    subtitle: String,
    checked: Boolean,
    activeBg: Color,
    inactiveBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWarmCareColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (checked) activeBg else inactiveBg,
        border = BorderStroke(1.dp, if (checked) activeBg else colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (checked) Color.White.copy(alpha = 0.9f) else colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (checked) Color.White else colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (checked) Color.White else colors.surface),
                contentAlignment = Alignment.Center
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "已打卡",
                        tint = activeBg,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
