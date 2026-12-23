package com.warmcare.meds.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.warmcare.meds.data.CareConstants
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.data.ExtraFentanylPatch
import com.warmcare.meds.data.LabMetricEntity
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.CycleSchedule
import com.warmcare.meds.ui.theme.LocalWarmCareColors
import java.time.LocalTime
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DayDetailSheet(
    dateKey: String,
    initialRecord: DailyCareEntity,
    dayLabMetrics: List<LabMetricEntity>,
    allRecordsByDate: Map<String, DailyCareEntity>,
    schedule: CycleSchedule,
    recommendedSite: String,
    defaultReminderTime: String,
    onOpenLabScanForDate: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (DailyCareEntity) -> Unit
) {
    val colors = LocalWarmCareColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val date = CareScheduleEngine.parseDateOrDefault(dateKey)
    val role = CareScheduleEngine.getEtoposideDayRole(date, schedule, allRecordsByDate)

    var capsules by remember(dateKey) { mutableStateOf(initialRecord.capsules) }
    var capsuleTimes by remember(dateKey) { mutableStateOf(initialRecord.capsuleTimes) }
    var etoposideSkipped by remember(dateKey) { mutableStateOf(initialRecord.etoposideSkipped) }
    var etoposideSkipReason by remember(dateKey) { mutableStateOf(initialRecord.etoposideSkipReason) }
    var patches by remember(dateKey) { mutableStateOf(initialRecord.patches) }
    var patchTimes by remember(dateKey) { mutableStateOf(initialRecord.patchTimes) }
    var patchSite by remember(dateKey) { mutableStateOf(initialRecord.patchSite) }
    var extraPatches by remember(dateKey) { mutableStateOf(initialRecord.extraPatches) }
    var showAddExtraDialog by remember { mutableStateOf(false) }
    var bloodTest by remember(dateKey) { mutableStateOf(initialRecord.bloodTest) }
    var bloodTime by remember(dateKey) { mutableStateOf(initialRecord.bloodTime) }
    var bloodNotes by remember(dateKey) { mutableStateOf(initialRecord.bloodNotes) }
    var wbcText by remember(dateKey) { mutableStateOf(initialRecord.wbc?.let { CareScheduleEngine.formatMetric(it) } ?: "") }
    var ancText by remember(dateKey) { mutableStateOf(initialRecord.anc?.let { CareScheduleEngine.formatMetric(it) } ?: "") }
    var pltText by remember(dateKey) { mutableStateOf(initialRecord.plt?.let { CareScheduleEngine.formatMetric(it) } ?: "") }
    var hgbText by remember(dateKey) { mutableStateOf(initialRecord.hgb?.let { CareScheduleEngine.formatMetric(it) } ?: "") }
    var hasPainScore by remember(dateKey) { mutableStateOf(initialRecord.painScore != null) }
    var painScore by remember(dateKey) { mutableStateOf(initialRecord.painScore ?: 2) }
    var symptoms by remember(dateKey) { mutableStateOf(initialRecord.symptoms.toSet()) }
    var note by remember(dateKey) { mutableStateOf(initialRecord.note) }

    var siteMenuExpanded by remember { mutableStateOf(false) }
    var pickingTimeTarget by remember { mutableStateOf<String?>(null) }

    if (showAddExtraDialog) {
        AddExtraPatchDialog(
            dateKey = dateKey,
            recommendedSite = recommendedSite,
            onDismiss = { showAddExtraDialog = false },
            onConfirm = { newPatch ->
                extraPatches = extraPatches + newPatch
                showAddExtraDialog = false
            }
        )
    }

    if (pickingTimeTarget != null) {
        val currentStr = when (pickingTimeTarget) {
            "cap" -> capsuleTimes.firstOrNull { it.isNotBlank() } ?: defaultReminderTime
            "patch" -> patchTimes.firstOrNull { it.isNotBlank() } ?: CareScheduleEngine.formatTimeHM(LocalTime.now())
            else -> bloodTime.ifBlank { CareScheduleEngine.formatTimeHM(LocalTime.now()) }
        }
        val initLocalTime = CareScheduleEngine.parseTimeOrNull(currentStr) ?: LocalTime.now()
        val label = when (pickingTimeTarget) {
            "cap" -> "选择依托泊苷实际服药时间"
            "patch" -> "选择芬太尼贴敷时间（用于72h精确倒计时）"
            else -> "选择抽血检查时间"
        }
        WarmTimePickerDialog(
            initialTime = initLocalTime,
            title = label,
            onDismiss = { pickingTimeTarget = null },
            onConfirm = { picked ->
                val hm = CareScheduleEngine.formatTimeHM(picked)
                when (pickingTimeTarget) {
                    "cap" -> capsuleTimes = capsules.mapIndexed { idx, on -> if (on) hm else capsuleTimes[idx] }
                    "patch" -> patchTimes = patches.mapIndexed { idx, on -> if (on) hm else patchTimes[idx] }
                    "blood" -> bloodTime = hm
                }
                pickingTimeTarget = null
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    WarmPillBadge(
                        text = role.label,
                        containerColor = when {
                            role.isSkippedDay -> colors.bloodSoft
                            role.isMedDay -> colors.etoposideSoft
                            else -> colors.elevated
                        },
                        contentColor = when {
                            role.isSkippedDay -> colors.blood
                            role.isMedDay -> colors.etoposide
                            else -> colors.inkSecondary
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$dateKey · ${CareScheduleEngine.formatChineseMDW(date)}",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.inkPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = colors.inkSecondary)
                }
            }

            // 1. Etoposide 4 capsules + Missed-Dose Delay Toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("依托泊苷胶囊 (4粒)", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (capsules.any { it }) {
                            TextButton(onClick = { pickingTimeTarget = "cap" }) {
                                Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(capsuleTimes.firstOrNull { it.isNotBlank() } ?: defaultReminderTime)
                            }
                        }
                        TextButton(
                            onClick = {
                                val allOn = capsules.all { it }
                                if (allOn) {
                                    capsules = listOf(false, false, false, false)
                                    capsuleTimes = listOf("", "", "", "")
                                } else {
                                    capsules = listOf(true, true, true, true)
                                    capsuleTimes = capsuleTimes.map { it.ifBlank { defaultReminderTime } }
                                    etoposideSkipped = false
                                    etoposideSkipReason = ""
                                }
                            }
                        ) {
                            Text(if (capsules.all { it }) "清空" else "全选4粒", color = colors.etoposide)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (i in 0..3) {
                        val on = capsules[i]
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    val next = capsules.toMutableList()
                                    val nextT = capsuleTimes.toMutableList()
                                    next[i] = !on
                                    nextT[i] = if (next[i]) nextT[i].ifBlank { defaultReminderTime } else ""
                                    capsules = next
                                    capsuleTimes = nextT
                                    if (next.any { it }) {
                                        etoposideSkipped = false
                                        etoposideSkipReason = ""
                                    }
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (on) colors.etoposide else colors.elevated
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (on) "第${i + 1}粒 ✓" else "第${i + 1}粒",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (on) Color.White else colors.inkPrimary
                                )
                            }
                        }
                    }
                }

                // Missed-dose / Postpone toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (etoposideSkipped) colors.bloodSoft else colors.elevated.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (etoposideSkipped) colors.blood.copy(alpha = 0.5f) else colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val nextSkip = !etoposideSkipped
                                    etoposideSkipped = nextSkip
                                    if (nextSkip) {
                                        capsules = listOf(false, false, false, false)
                                        capsuleTimes = listOf("", "", "", "")
                                    } else {
                                        etoposideSkipReason = ""
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PauseCircleOutline,
                                contentDescription = null,
                                tint = if (etoposideSkipped) colors.blood else colors.inkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (etoposideSkipped) "已标记：当日未按时服用（整体疗程自动后延）" else "标记当日未按时服用依托泊苷（疗程顺延）",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (etoposideSkipped) colors.blood else colors.inkPrimary
                                )
                                Text(
                                    text = "不计入 5 个服药日，后续恢复服药后整体疗程与复查自动顺延",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkSecondary
                                )
                            }
                            Checkbox(
                                checked = etoposideSkipped,
                                onCheckedChange = { nextSkip ->
                                    etoposideSkipped = nextSkip
                                    if (nextSkip) {
                                        capsules = listOf(false, false, false, false)
                                        capsuleTimes = listOf("", "", "", "")
                                    } else {
                                        etoposideSkipReason = ""
                                    }
                                }
                            )
                        }

                        if (etoposideSkipped) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CareConstants.SKIP_REASONS.forEach { reason ->
                                    val active = etoposideSkipReason == reason
                                    Surface(
                                        onClick = { etoposideSkipReason = if (active) "" else reason },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (active) colors.blood else colors.surface,
                                        border = BorderStroke(1.dp, if (active) colors.blood else colors.border)
                                    ) {
                                        Text(
                                            text = reason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) Color.White else colors.inkPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Fentanyl 2 patches + time + site
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("芬太尼透皮贴 (2.5mg × 2片)", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (patches.any { it }) {
                            TextButton(onClick = { pickingTimeTarget = "patch" }) {
                                Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(patchTimes.firstOrNull { it.isNotBlank() } ?: "设时间")
                            }
                        }
                        TextButton(
                            onClick = {
                                val allOn = patches.all { it }
                                if (allOn) {
                                    patches = listOf(false, false)
                                    patchTimes = listOf("", "")
                                } else {
                                    val nowHM = CareScheduleEngine.formatTimeHM(LocalTime.now())
                                    patches = listOf(true, true)
                                    patchTimes = patchTimes.map { it.ifBlank { nowHM } }
                                    if (patchSite.isBlank()) patchSite = recommendedSite
                                }
                            }
                        ) {
                            Text(if (patches.all { it }) "清空" else "贴好2片", color = colors.fentanyl)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (i in 0..1) {
                        val on = patches[i]
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    val nowHM = CareScheduleEngine.formatTimeHM(LocalTime.now())
                                    val next = patches.toMutableList()
                                    val nextT = patchTimes.toMutableList()
                                    next[i] = !on
                                    nextT[i] = if (next[i]) nextT[i].ifBlank { nowHM } else ""
                                    patches = next
                                    patchTimes = nextT
                                    if (next.any { it } && patchSite.isBlank()) {
                                        patchSite = recommendedSite
                                    }
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (on) colors.fentanyl else colors.elevated
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (on) "第${i + 1}片 (2.5mg) ✓" else "第${i + 1}片 (2.5mg)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (on) Color.White else colors.inkPrimary
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { siteMenuExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.border),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(
                            text = patchSite.ifBlank { "选择贴敷部位（建议：$recommendedSite）" },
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
                        DropdownMenuItem(
                            text = { Text("清空部位", color = colors.inkMuted) },
                            onClick = {
                                patchSite = ""
                                siteMenuExpanded = false
                            }
                        )
                        CareConstants.ALL_PATCH_SITES.forEach { site ->
                            DropdownMenuItem(
                                text = { Text(site) },
                                onClick = {
                                    patchSite = site
                                    siteMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                // Extra fentanyl patches (temporary add-ons for breakthrough/worsening pain)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.fentanylSoft.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, colors.fentanyl.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "临时追加芬太尼贴（不影响常规 72h 周期）",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.fentanyl
                                )
                                Text(
                                    text = if (extraPatches.isEmpty()) "疼痛加剧需临时多贴时记录于此"
                                    else "当日已追加 ${extraPatches.size} 贴 · 当日总贴敷 ${CareScheduleEngine.formatMetric(patches.count { it } * 2.5 + extraPatches.sumOf { it.doseMg })}mg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkSecondary
                                )
                            }
                            TextButton(onClick = { showAddExtraDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.fentanyl)
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("追加一贴", color = colors.fentanyl)
                            }
                        }

                        extraPatches.forEach { ep ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ep.time.ifBlank { "未设时间" }} · ${CareScheduleEngine.formatMetric(ep.doseMg)}mg${if (ep.removed) "（已揭除）" else "（贴敷中）"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (ep.removed) colors.inkMuted else colors.fentanyl
                                        )
                                        val desc = listOfNotNull(
                                            ep.site.takeIf { it.isNotBlank() },
                                            ep.reason.takeIf { it.isNotBlank() }
                                        ).joinToString(" · ")
                                        if (desc.isNotBlank()) {
                                            Text(desc, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            extraPatches = extraPatches.map {
                                                if (it.id == ep.id) it.copy(
                                                    removed = !it.removed,
                                                    removedAt = if (!it.removed) "$dateKey ${CareScheduleEngine.formatTimeHM(LocalTime.now())}" else ""
                                                ) else it
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            if (ep.removed) "恢复" else "揭除",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.sage
                                        )
                                    }
                                    IconButton(
                                        onClick = { extraPatches = extraPatches.filterNot { it.id == ep.id } },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "删除",
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Blood Test & OCR Scan Shortcut + Structured Core Fields + Scanned Dynamic Chips
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.bloodSoft.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, colors.blood.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                bloodTest = !bloodTest
                                if (bloodTest && bloodTime.isBlank()) {
                                    bloodTime = CareScheduleEngine.formatTimeHM(LocalTime.now())
                                }
                            }
                        ) {
                            Checkbox(
                                checked = bloodTest,
                                onCheckedChange = {
                                    bloodTest = it
                                    if (it && bloodTime.isBlank()) {
                                        bloodTime = CareScheduleEngine.formatTimeHM(LocalTime.now())
                                    }
                                }
                            )
                            Text("当日已完成血液检查", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                        }
                        if (bloodTest) {
                            TextButton(onClick = { pickingTimeTarget = "blood" }) {
                                Text(bloodTime.ifBlank { "时间" }, color = colors.blood)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenLabScanForDate(dateKey)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.blood.copy(alpha = 0.55f))
                    ) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = colors.blood, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("拍 / 选当日医院化验单自动识别全部指标", style = MaterialTheme.typography.labelMedium, color = colors.blood)
                    }

                    if (dayLabMetrics.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dayLabMetrics.forEach { m ->
                                val label = if (m.notApplicable) {
                                    "${m.metricName}: 不适用"
                                } else {
                                    "${m.metricName}: ${m.value?.let { CareScheduleEngine.formatMetric(it) } ?: ""} ${m.unit}"
                                }
                                WarmPillBadge(
                                    text = label.trim(),
                                    containerColor = colors.surface,
                                    contentColor = if (m.notApplicable) colors.inkMuted else colors.inkPrimary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricField("白细胞 WBC", wbcText, { wbcText = it }, Modifier.weight(1f))
                        MetricField("中性粒 ANC", ancText, { ancText = it }, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricField("血小板 PLT", pltText, { pltText = it }, Modifier.weight(1f))
                        MetricField("血红蛋白 HGB", hgbText, { hgbText = it }, Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        value = bloodNotes,
                        onValueChange = { bloodNotes = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text("血检文字备注（选填）") }
                    )
                }
            }

            // 4. Pain Score
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (hasPainScore) "今日疼痛评分：$painScore / 10" else "记录今日疼痛评分（选填）",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    TextButton(onClick = { hasPainScore = !hasPainScore }) {
                        Text(if (hasPainScore) "不记录" else "+ 记录评分", color = colors.fentanyl)
                    }
                }
                if (hasPainScore) {
                    Slider(
                        value = painScore.toFloat(),
                        onValueChange = { painScore = it.roundToInt().coerceIn(0, 10) },
                        valueRange = 0f..10f,
                        steps = 9
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0 无痛", style = MaterialTheme.typography.labelSmall, color = colors.sage)
                        Text("5 中度", style = MaterialTheme.typography.labelSmall, color = colors.blood)
                        Text("10 剧痛", style = MaterialTheme.typography.labelSmall, color = colors.rose)
                    }
                }
            }

            // 5. Symptom Tags
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("当日身体状态标签", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CareConstants.SYMPTOM_TAGS.forEach { tag ->
                        val active = tag in symptoms
                        Surface(
                            onClick = {
                                symptoms = if (active) symptoms - tag else symptoms + tag
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) colors.etoposide else colors.elevated,
                            border = BorderStroke(1.dp, if (active) colors.etoposide else colors.border)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.White else colors.inkPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // 6. Diary Note
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                label = { Text("饮食 / 睡眠 / 医生嘱咐备注") }
            )

            // Save Button
            Button(
                onClick = {
                    val wbcVal = wbcText.trim().toDoubleOrNull()
                    val ancVal = ancText.trim().toDoubleOrNull()
                    val pltVal = pltText.trim().toDoubleOrNull()
                    val hgbVal = hgbText.trim().toDoubleOrNull()
                    val finalBlood = bloodTest || wbcVal != null || ancVal != null || pltVal != null || hgbVal != null || dayLabMetrics.isNotEmpty()
                    val anyCap = capsules.any { it }
                    val saved = DailyCareEntity(
                        dateKey = dateKey,
                        bloodTest = finalBlood,
                        bloodTime = if (finalBlood) bloodTime else "",
                        bloodNotes = bloodNotes.trim(),
                        wbc = wbcVal,
                        anc = ancVal,
                        plt = pltVal,
                        hgb = hgbVal,
                        painScore = if (hasPainScore) painScore else null,
                        note = note.trim(),
                        etoposideSkipped = if (anyCap) false else etoposideSkipped,
                        etoposideSkipReason = if (anyCap || !etoposideSkipped) "" else etoposideSkipReason.trim()
                    )
                        .withCapsules(capsules, capsuleTimes)
                        .withPatches(patches, patchTimes, patchSite)
                        .withExtraPatches(extraPatches)
                        .withSymptoms(symptoms.toList())
                    onSave(saved)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.etoposide,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("保存当日记录并自动更新疗程", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddExtraPatchDialog(
    dateKey: String,
    recommendedSite: String,
    onDismiss: () -> Unit,
    onConfirm: (ExtraFentanylPatch) -> Unit
) {
    val colors = LocalWarmCareColors.current
    var timeStr by remember { mutableStateOf(CareScheduleEngine.formatTimeHM(LocalTime.now())) }
    var showTimePicker by remember { mutableStateOf(false) }
    var doseMg by remember { mutableStateOf(2.5) }
    var site by remember { mutableStateOf(recommendedSite.substringBefore(" + ").takeIf { it.isNotBlank() } ?: "") }
    var siteMenuOpen by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf(CareConstants.EXTRA_PATCH_REASONS.first()) }
    var note by remember { mutableStateOf("") }

    if (showTimePicker) {
        WarmTimePickerDialog(
            initialTime = CareScheduleEngine.parseTimeOrNull(timeStr) ?: LocalTime.now(),
            title = "选择临时追加芬太尼贴敷时间",
            onDismiss = { showTimePicker = false },
            onConfirm = { picked ->
                timeStr = CareScheduleEngine.formatTimeHM(picked)
                showTimePicker = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("临时追加芬太尼贴", style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary)
                Text("日期：$dateKey · 独立计时 72 小时，不影响常规 2 片换贴周期", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Time & Dose
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("贴敷时间", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
                    Surface(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.fentanylSoft
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = colors.fentanyl, modifier = Modifier.size(15.dp))
                            Text(timeStr, style = MaterialTheme.typography.labelLarge, color = colors.fentanyl)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("追加剂量（单片规格）", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CareConstants.EXTRA_PATCH_DOSES_MG.forEach { d ->
                            val selected = doseMg == d
                            Surface(
                                onClick = { doseMg = d },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) colors.fentanyl else colors.elevated,
                                border = BorderStroke(1.dp, if (selected) colors.fentanyl else colors.border)
                            ) {
                                Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        "${CareScheduleEngine.formatMetric(d)}mg",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else colors.inkPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("贴敷部位（请避开旧贴处）", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { siteMenuOpen = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Text(
                                text = site.ifBlank { "选择贴敷部位（选填）" },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        DropdownMenu(
                            expanded = siteMenuOpen,
                            onDismissRequest = { siteMenuOpen = false }
                        ) {
                            CareConstants.SINGLE_PATCH_SITES.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s) },
                                    onClick = {
                                        site = s
                                        siteMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("追加原因", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CareConstants.EXTRA_PATCH_REASONS.forEach { r ->
                            val selected = reason == r
                            Surface(
                                onClick = { reason = if (selected) "" else r },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) colors.fentanyl else colors.elevated,
                                border = BorderStroke(1.dp, if (selected) colors.fentanyl else colors.border)
                            ) {
                                Text(
                                    text = r,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else colors.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text("补充说明（选填，如疼痛部位/程度）", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.roseSoft.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, colors.rose.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "安全提示：临时追加芬太尼贴建议经主治医生确认剂量；避开热源并核对旧贴是否已撕除。若出现明显嗜睡、意识模糊或呼吸变慢，请立即就医。",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val combinedReason = listOf(reason.trim(), note.trim()).filter { it.isNotEmpty() }.joinToString(" · ")
                    val id = "ep_${System.currentTimeMillis()}_${(100..999).random()}"
                    onConfirm(
                        ExtraFentanylPatch(
                            id = id,
                            time = timeStr,
                            doseMg = doseMg,
                            site = site.trim(),
                            reason = combinedReason
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.fentanyl, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("确认追加")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = colors.inkSecondary)
            }
        }
    )
}

@Composable
private fun MetricField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            if (input.isEmpty() || input.matches(Regex("""^\d{0,4}(\.\d{0,2})?$"""))) {
                onValueChange(input)
            }
        },
        modifier = modifier,
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
    )
}
