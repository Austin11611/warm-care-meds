package com.warmcare.meds.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.ui.adaptive.rememberFoldableLayoutState
import com.warmcare.meds.ui.components.DayDetailSheet
import com.warmcare.meds.ui.components.LabReportImportSheet
import com.warmcare.meds.ui.screens.BackupAndImportScreen
import com.warmcare.meds.ui.screens.BloodAndReviewScreen
import com.warmcare.meds.ui.screens.CycleCalendarScreen
import com.warmcare.meds.ui.screens.TodayCareScreen
import com.warmcare.meds.ui.theme.LocalWarmCareColors
import com.warmcare.meds.viewmodel.CareViewModel
import kotlinx.coroutines.launch

private data class NavTab(
    val label: String,
    val icon: ImageVector
)

@Composable
fun WarmCareApp(viewModel: CareViewModel) {
    val colors = LocalWarmCareColors.current
    val uiState by viewModel.uiState.collectAsState()
    val pendingImport by viewModel.pendingImport.collectAsState()
    val editingDateKey by viewModel.editingDateKey.collectAsState()
    val labScanSession by viewModel.labScanSession.collectAsState()
    val foldable = rememberFoldableLayoutState()

    var selectedTab by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val tabs = remember {
        listOf(
            NavTab("今日打卡", Icons.Rounded.Medication),
            NavTab("疗程日历", Icons.Rounded.CalendarMonth),
            NavTab("血检复查", Icons.Rounded.Bloodtype),
            NavTab("导入备份", Icons.Rounded.CloudSync)
        )
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Incoming backup preview dialog
    if (pendingImport != null) {
        val payload = pendingImport!!
        val totalCap = payload.records.sumOf { it.capsuleCount }
        val totalPatch = payload.records.count { it.patchCount > 0 }
        val totalBlood = payload.records.count { it.bloodTest }

        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingImport() },
            title = { Text("已识别到旧数据备份") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "来源：${payload.sourceFormatLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.etoposide
                    )
                    Text(
                        text = "第一疗程起始日：${payload.config.cycle1Start}\n" +
                            "共包含 ${payload.records.size} 天记录：\n" +
                            "• 依托泊苷累计：$totalCap 粒\n" +
                            "• 芬太尼换贴：$totalPatch 次\n" +
                            "• 血常规记录：$totalBlood 次（含 ${payload.labMetrics.size} 项化验指标）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "导入前会自动在本地时光机留存当前数据快照，您可以选择「智能合并」或「完整覆盖恢复」。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Button(
                        onClick = { viewModel.confirmImport(mergeMode = true) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.etoposide, contentColor = Color.White)
                    ) {
                        Text("智能合并导入（推荐 · 不丢现有记录）")
                    }
                    OutlinedButton(
                        onClick = { viewModel.confirmImport(mergeMode = false) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("完整覆盖恢复（与备份完全一致）")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingImport() }) {
                    Text("暂不导入")
                }
            }
        )
    }

    // Lab Report OCR Scan & Review Bottom Sheet
    if (labScanSession != null) {
        val historyMetricNames = remember(uiState.labMetrics) {
            uiState.labMetrics.map { it.metricName }.distinct()
        }
        LabReportImportSheet(
            session = labScanSession!!,
            existingHistoryMetricNames = historyMetricNames,
            onAppendImages = { uris -> viewModel.appendLabReportImages(uris, labScanSession!!.targetDateKey) },
            onUpdateDate = viewModel::updateLabScanDate,
            onUpdateDrafts = viewModel::updateLabDrafts,
            onReparseRawText = { txt -> viewModel.appendLabRawText(txt, replaceAll = true) },
            onClearQueue = viewModel::clearLabScanQueue,
            onSave = viewModel::saveLabScanDrafts,
            onDismiss = viewModel::closeLabScanSheet
        )
    }

    // Day detail modal bottom sheet
    if (editingDateKey != null) {
        val dateKey = editingDateKey!!
        val date = CareScheduleEngine.parseDateOrDefault(dateKey)
        val initialRec = uiState.recordsByDate[dateKey] ?: DailyCareEntity(dateKey = dateKey)
        val dayLabs = uiState.labMetrics.filter { it.dateKey == dateKey }
        val recommendedSite = CareScheduleEngine.getFentanylStatusForDate(date, uiState.recordsByDate).recommendedNextSite

        DayDetailSheet(
            dateKey = dateKey,
            initialRecord = initialRec,
            dayLabMetrics = dayLabs,
            allRecordsByDate = uiState.recordsByDate,
            schedule = uiState.schedule,
            recommendedSite = recommendedSite,
            defaultReminderTime = uiState.config.etoposideReminderTime,
            onOpenLabScanForDate = viewModel::openLabScanSheet,
            onDismiss = viewModel::closeDayEditor,
            onSave = { viewModel.saveDayRecord(it) }
        )
    }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    Scaffold(
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            WarmCareTopBar(
                onQuickScanClick = { viewModel.openLabScanSheet(CareScheduleEngine.formatDateKey(uiState.today)) },
                onQuickImportClick = { selectedTab = 3 }
            )
        },
        bottomBar = {
            if (!foldable.isExpandedWidth) {
                NavigationBar(
                    containerColor = colors.surface,
                    tonalElevation = 0.dp
                ) {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (foldable.isExpandedWidth) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavigationRail(
                    containerColor = colors.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.size(12.dp))
                    tabs.forEachIndexed { index, tab ->
                        NavigationRailItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }

                if (selectedTab == 0 || selectedTab == 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TodayCareScreen(
                            uiState = uiState,
                            onToggleCapsule = viewModel::toggleTodayCapsule,
                            onToggleAllCapsules = viewModel::toggleAllTodayCapsules,
                            onMarkTodaySkipped = viewModel::markTodayEtoposideSkipped,
                            onResumeTodayEtoposide = viewModel::resumeTodayEtoposide,
                            onPostponePastMedDays = viewModel::postponeUnrecordedPastMedDaysToToday,
                            onUpdateReminderTime = viewModel::updateEtoposideReminderTime,
                            onTogglePatch = viewModel::toggleTodayPatch,
                            onCheckAllPatches = viewModel::checkAllTodayPatches,
                            onUpdatePatchSite = viewModel::updateTodayPatchSite,
                            onAddExtraPatch = viewModel::addExtraPatch,
                            onToggleExtraPatchRemoved = viewModel::toggleExtraPatchRemoved,
                            onRemoveExtraPatch = viewModel::removeExtraPatch,
                            onToggleBloodToday = viewModel::toggleTodayBloodTest,
                            onOpenLabScan = viewModel::openLabScanSheet,
                            onToggleFollowUp = viewModel::toggleFollowUpCompleted,
                            onOpenDayEditor = viewModel::openDayEditor,
                            onNavigateToBloodReview = { selectedTab = 2 },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        CycleCalendarScreen(
                            uiState = uiState,
                            onUpdateCycle1Start = viewModel::updateCycle1Start,
                            onUpdateCycle2Start = viewModel::updateCycle2Start,
                            onShiftCycle1ToToday = viewModel::shiftCycle1ToToday,
                            onOpenDayEditor = viewModel::openDayEditor,
                            onToggleFollowUp = viewModel::toggleFollowUpCompleted,
                            modifier = Modifier
                                .weight(1.08f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (selectedTab) {
                            2 -> BloodAndReviewScreen(
                                uiState = uiState,
                                onOpenDayEditor = viewModel::openDayEditor,
                                onOpenLabScan = viewModel::openLabScanSheet,
                                onToggleMetricNotApplicable = viewModel::toggleLabMetricNotApplicable,
                                onUpdateCustomFollowUp = viewModel::updateCustomFollowUpTarget,
                                onToggleFollowUpCompleted = viewModel::toggleFollowUpCompleted,
                                onToggleChecklistItem = viewModel::toggleChecklistItem,
                                onShowMessage = showMessage,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> BackupAndImportScreen(
                                uiState = uiState,
                                onParseBackupText = viewModel::parseIncomingBackupText,
                                onExportJson = viewModel::exportBackupJson,
                                onRestoreSnapshot = viewModel::restoreSnapshot,
                                onUpdateReminders = viewModel::updateReminderSettings,
                                onShowMessage = showMessage,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> TodayCareScreen(
                        uiState = uiState,
                        onToggleCapsule = viewModel::toggleTodayCapsule,
                        onToggleAllCapsules = viewModel::toggleAllTodayCapsules,
                        onMarkTodaySkipped = viewModel::markTodayEtoposideSkipped,
                        onResumeTodayEtoposide = viewModel::resumeTodayEtoposide,
                        onPostponePastMedDays = viewModel::postponeUnrecordedPastMedDaysToToday,
                        onUpdateReminderTime = viewModel::updateEtoposideReminderTime,
                        onTogglePatch = viewModel::toggleTodayPatch,
                        onCheckAllPatches = viewModel::checkAllTodayPatches,
                        onUpdatePatchSite = viewModel::updateTodayPatchSite,
                        onAddExtraPatch = viewModel::addExtraPatch,
                        onToggleExtraPatchRemoved = viewModel::toggleExtraPatchRemoved,
                        onRemoveExtraPatch = viewModel::removeExtraPatch,
                        onToggleBloodToday = viewModel::toggleTodayBloodTest,
                        onOpenLabScan = viewModel::openLabScanSheet,
                        onToggleFollowUp = viewModel::toggleFollowUpCompleted,
                        onOpenDayEditor = viewModel::openDayEditor,
                        onNavigateToBloodReview = { selectedTab = 2 },
                        modifier = Modifier.fillMaxSize()
                    )
                    1 -> CycleCalendarScreen(
                        uiState = uiState,
                        onUpdateCycle1Start = viewModel::updateCycle1Start,
                        onUpdateCycle2Start = viewModel::updateCycle2Start,
                        onShiftCycle1ToToday = viewModel::shiftCycle1ToToday,
                        onOpenDayEditor = viewModel::openDayEditor,
                        onToggleFollowUp = viewModel::toggleFollowUpCompleted,
                        modifier = Modifier.fillMaxSize()
                    )
                    2 -> BloodAndReviewScreen(
                        uiState = uiState,
                        onOpenDayEditor = viewModel::openDayEditor,
                        onOpenLabScan = viewModel::openLabScanSheet,
                        onToggleMetricNotApplicable = viewModel::toggleLabMetricNotApplicable,
                        onUpdateCustomFollowUp = viewModel::updateCustomFollowUpTarget,
                        onToggleFollowUpCompleted = viewModel::toggleFollowUpCompleted,
                        onToggleChecklistItem = viewModel::toggleChecklistItem,
                        onShowMessage = showMessage,
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> BackupAndImportScreen(
                        uiState = uiState,
                        onParseBackupText = viewModel::parseIncomingBackupText,
                        onExportJson = viewModel::exportBackupJson,
                        onRestoreSnapshot = viewModel::restoreSnapshot,
                        onUpdateReminders = viewModel::updateReminderSettings,
                        onShowMessage = showMessage,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun WarmCareTopBar(
    onQuickScanClick: () -> Unit,
    onQuickImportClick: () -> Unit
) {
    val colors = LocalWarmCareColors.current
    Surface(
        color = colors.canvas,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "暖程药记",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "依托泊苷 · 芬太尼 · 化验单识图",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = onQuickScanClick,
                    shape = RoundedCornerShape(999.dp),
                    color = colors.bloodSoft
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = "扫化验单",
                            tint = colors.blood,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "扫化验单",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.blood,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Surface(
                    onClick = onQuickImportClick,
                    shape = RoundedCornerShape(999.dp),
                    color = colors.etoposideSoft
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudSync,
                            contentDescription = "导入",
                            tint = colors.etoposide,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "导入",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.etoposide,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
