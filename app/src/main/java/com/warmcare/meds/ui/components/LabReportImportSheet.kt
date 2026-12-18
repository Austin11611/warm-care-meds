package com.warmcare.meds.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.LabReportParser
import com.warmcare.meds.domain.ParsedLabMetricDraft
import com.warmcare.meds.ui.theme.LocalWarmCareColors
import com.warmcare.meds.viewmodel.LabScanSession
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LabReportImportSheet(
    session: LabScanSession,
    existingHistoryMetricNames: List<String>,
    onAppendImages: (List<Uri>) -> Unit,
    onUpdateDate: (String) -> Unit,
    onUpdateDrafts: (List<ParsedLabMetricDraft>) -> Unit,
    onReparseRawText: (String) -> Unit,
    onClearQueue: () -> Unit,
    onSave: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalWarmCareColors.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var pickingDate by remember { mutableStateOf(false) }
    var showRawTextEditor by remember { mutableStateOf(false) }
    var editableRawText by remember(session.rawText) { mutableStateOf(session.rawText) }
    var showAddMetricRow by remember { mutableStateOf(false) }
    var newMetricName by remember { mutableStateOf("") }
    var newMetricVal by remember { mutableStateOf("") }
    var newMetricUnit by remember { mutableStateOf("") }
    var newMetricNA by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Multi-select up to 15 screenshots at once, appending seamlessly!
    val multiGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
    ) { uris ->
        if (uris.isNotEmpty()) onAppendImages(uris)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            onAppendImages(listOf(uri))
        }
    }

    if (pickingDate) {
        WarmDatePickerDialog(
            initialDate = CareScheduleEngine.parseDateOrDefault(session.targetDateKey),
            title = "选择本次抽血检查日期",
            onDismiss = { pickingDate = false },
            onConfirm = { picked ->
                pickingDate = false
                onUpdateDate(CareScheduleEngine.formatDateKey(picked))
            }
        )
    }

    val currentNames = remember(session.drafts) { session.drafts.map { it.metricName }.toSet() }
    val missingHistoricalMetrics = remember(existingHistoryMetricNames, currentNames) {
        existingHistoryMetricNames.filter { it !in currentNames }
    }
    val hasScannedAny = session.scannedSources.isNotEmpty() || session.drafts.isNotEmpty()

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        tint = colors.blood,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text("多图连续识图 · 医院化验单", style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary)
                        Text("可一次连选多张滚动/分页截图，持续追加且自动去重重叠行", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = colors.inkSecondary)
                }
            }

            // Continuous Multi-Select Gallery + Camera Append Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        multiGalleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !session.isScanning,
                    modifier = Modifier
                        .weight(1.25f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.blood, contentColor = Color.White)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasScannedAny) "+ 继续多选截图追加" else "批量选多张截图",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(
                    onClick = {
                        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
                        val photoFile = File(dir, "lab_report_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                        pendingCameraUri = uri
                        cameraLauncher.launch(uri)
                    },
                    enabled = !session.isScanning,
                    modifier = Modifier
                        .weight(0.95f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(if (hasScannedAny) "继续拍一张" else "拍照识图", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Scanned Queue Strip (shows each screenshot added in this draw + Clear button)
            if (session.scannedSources.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.elevated.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "本次抽血已连续录入 ${session.scannedSources.size} 张截图 · 累计 ${session.drafts.size} 项指标",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onClearQueue,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp), tint = colors.inkSecondary)
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("清空", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            session.scannedSources.forEach { src ->
                                val tagText = buildString {
                                    append("${src.label} +${src.addedCount}项")
                                    if (src.dedupCount > 0) append("·重${src.dedupCount}")
                                }
                                WarmPillBadge(
                                    text = tagText,
                                    containerColor = colors.surface,
                                    contentColor = colors.blood
                                )
                            }
                        }
                    }
                }
            }

            // Report Date selector (+ alternate detected date switch chip if any)
            Surface(
                onClick = { pickingDate = true },
                shape = RoundedCornerShape(14.dp),
                color = colors.elevated.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, colors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.EditCalendar, contentDescription = null, tint = colors.blood, modifier = Modifier.size(18.dp))
                            Text(
                                text = "本次抽血统一日期：${session.targetDateKey}",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkPrimary
                            )
                        }
                        Text("修改", style = MaterialTheme.typography.labelMedium, color = colors.blood)
                    }
                    if (!session.alternateDetectedDate.isNullOrBlank()) {
                        Surface(
                            onClick = { onUpdateDate(session.alternateDetectedDate) },
                            shape = RoundedCornerShape(999.dp),
                            color = colors.bloodSoft
                        ) {
                            Text(
                                text = "后续截图检测到另一日期 ${session.alternateDetectedDate} · 点此切换",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.blood,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Multi-Image Queue Progress Bar
            if (session.isScanning) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.bloodSoft.copy(alpha = 0.7f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.4.dp, color = colors.blood)
                            Text(
                                text = session.statusNote ?: "正在连续识别截图...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.inkPrimary
                            )
                        }
                        if (session.scanningTotalCount > 1) {
                            LinearProgressIndicator(
                                progress = {
                                    (session.scanningCurrentIndex.toFloat() / session.scanningTotalCount.toFloat()).coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = colors.blood,
                                trackColor = colors.surface,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }
            } else if (!session.statusNote.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.sageSoft.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = session.statusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.sage,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (!session.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.roseSoft
                ) {
                    Text(
                        text = session.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.rose,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Accumulated Drafts List with smart auto-verification summary
            if (session.drafts.isNotEmpty()) {
                val activeDrafts = session.drafts.filter { !it.notApplicable }
                val reviewCount = activeDrafts.count { it.needsReview }
                val refCount = activeDrafts.count { it.refFromReport }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (reviewCount == 0) colors.sageSoft.copy(alpha = 0.72f) else colors.bloodSoft.copy(alpha = 0.72f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (reviewCount == 0) {
                                "已自动核对 ${activeDrafts.size} / ${activeDrafts.size} 项 ✓（直接点底部保存即可）"
                            } else {
                                "共 ${activeDrafts.size} 项：${activeDrafts.size - reviewCount} 项已自动核对，仅 $reviewCount 项建议确认"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (reviewCount == 0) colors.sage else colors.blood
                        )
                        Text(
                            text = "已同步提取 $refCount 项本院参考值（可直接在卡片内修改）",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    session.drafts.forEachIndexed { idx, item ->
                        LabDraftRowCard(
                            draft = item,
                            onChange = { updated ->
                                val list = session.drafts.toMutableList()
                                list[idx] = updated
                                onUpdateDrafts(list)
                            },
                            onDelete = {
                                val list = session.drafts.toMutableList()
                                list.removeAt(idx)
                                onUpdateDrafts(list)
                            }
                        )
                    }
                }
            }

            // Unified end-of-batch missing historical metrics -> 1-tap "不适用"
            if (missingHistoricalMetrics.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.elevated.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "全部截图未包含的历史项目（可标为「不适用」）",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val additions = missingHistoricalMetrics.map { name ->
                                        val (lo, hi) = LabReportParser.defaultReferenceFor(name)
                                        ParsedLabMetricDraft(
                                            metricName = name,
                                            value = null,
                                            notApplicable = true,
                                            unit = LabReportParser.defaultUnitFor(name),
                                            refLow = lo,
                                            refHigh = hi,
                                            sourceTag = "不适用"
                                        )
                                    }
                                    onUpdateDrafts(session.drafts + additions)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("全部标为不适用", style = MaterialTheme.typography.labelMedium, color = colors.blood)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            missingHistoricalMetrics.forEach { name ->
                                Surface(
                                    onClick = {
                                        val (lo, hi) = LabReportParser.defaultReferenceFor(name)
                                        onUpdateDrafts(
                                            session.drafts + ParsedLabMetricDraft(
                                                metricName = name,
                                                value = null,
                                                notApplicable = true,
                                                unit = LabReportParser.defaultUnitFor(name),
                                                refLow = lo,
                                                refHigh = hi,
                                                sourceTag = "不适用"
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = colors.surface,
                                    border = BorderStroke(1.dp, colors.border)
                                ) {
                                    Text(
                                        text = "+ $name (不适用)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Manual add custom indicator
            if (!showAddMetricRow) {
                OutlinedButton(
                    onClick = { showAddMetricRow = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("手动补加一项指标（或填入不适用）", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.elevated.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("添加自定义指标", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
                        OutlinedTextField(
                            value = newMetricName,
                            onValueChange = { newMetricName = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            label = { Text("指标名称（如：白细胞、CRP、肌酐、CEA）") }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = if (newMetricNA) "不适用" else newMetricVal,
                                onValueChange = {
                                    if (!newMetricNA && (it.isEmpty() || it.matches(Regex("""^\d{0,5}(\.\d{0,3})?$""")))) {
                                        newMetricVal = it
                                    }
                                },
                                enabled = !newMetricNA,
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text("数值") }
                            )
                            OutlinedTextField(
                                value = newMetricUnit,
                                onValueChange = { newMetricUnit = it },
                                modifier = Modifier.weight(0.8f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("单位(选填)") }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { newMetricNA = !newMetricNA },
                                shape = RoundedCornerShape(999.dp),
                                color = if (newMetricNA) colors.blood else colors.surface,
                                border = BorderStroke(1.dp, if (newMetricNA) colors.blood else colors.border)
                            ) {
                                Text(
                                    text = if (newMetricNA) "已设为：不适用" else "改为「不适用」",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (newMetricNA) Color.White else colors.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Row {
                                TextButton(onClick = { showAddMetricRow = false }) { Text("取消") }
                                TextButton(
                                    onClick = {
                                        val cleanName = LabReportParser.canonicalizeMetricName(newMetricName)
                                        val parsedVal = newMetricVal.toDoubleOrNull()
                                        if (cleanName.isNotBlank() && (newMetricNA || parsedVal != null)) {
                                            val (lo, hi) = LabReportParser.defaultReferenceFor(cleanName)
                                            val unit = newMetricUnit.ifBlank { LabReportParser.defaultUnitFor(cleanName) }
                                            val merged = LabReportParser.mergeDrafts(
                                                existing = session.drafts,
                                                incoming = listOf(
                                                    ParsedLabMetricDraft(
                                                        metricName = cleanName,
                                                        value = if (newMetricNA) null else parsedVal,
                                                        notApplicable = newMetricNA,
                                                        unit = unit,
                                                        refLow = lo,
                                                        refHigh = hi,
                                                        sourceTag = "手动"
                                                    )
                                                ),
                                                sourceTag = "手动"
                                            )
                                            onUpdateDrafts(merged.merged)
                                            newMetricName = ""
                                            newMetricVal = ""
                                            newMetricUnit = ""
                                            newMetricNA = false
                                            showAddMetricRow = false
                                        }
                                    }
                                ) { Text("加入列表", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }

            // Collapsible raw OCR text re-parser
            if (session.rawText.isNotBlank()) {
                TextButton(
                    onClick = { showRawTextEditor = !showRawTextEditor },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(if (showRawTextEditor) "收起累计识图原文" else "查看 / 修正识图原文")
                }
                if (showRawTextEditor) {
                    OutlinedTextField(
                        value = editableRawText,
                        onValueChange = { editableRawText = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        label = { Text("累计识图原文（可修改后重新解析）") }
                    )
                    OutlinedButton(
                        onClick = { onReparseRawText(editableRawText) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("按上方文字重新解析全部指标")
                    }
                }
            }

            // Primary Save + Save & Continue Next Draw Buttons
            Button(
                onClick = { onSave(false) },
                enabled = !session.isScanning && session.drafts.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.blood,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "保存全部 ${session.drafts.size} 项指标并生成曲线",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (session.drafts.isNotEmpty()) {
                OutlinedButton(
                    onClick = { onSave(true) },
                    enabled = !session.isScanning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.blood.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "保存本次，并留在识图页继续录另一天",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.blood
                    )
                }
            }
        }
    }
}

@Composable
private fun LabDraftRowCard(
    draft: ParsedLabMetricDraft,
    onChange: (ParsedLabMetricDraft) -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalWarmCareColors.current
    var editingName by remember(draft.metricName) { mutableStateOf(false) }
    var nameText by remember(draft.metricName) { mutableStateOf(draft.metricName) }
    var valText by remember(draft.metricName, draft.notApplicable, draft.value) {
        mutableStateOf(
            if (draft.notApplicable) "" else draft.value?.let { CareScheduleEngine.formatMetric(it) } ?: ""
        )
    }
    var refEditText by remember(draft.metricName, draft.refText) {
        mutableStateOf(draft.refText.ifBlank { LabReportParser.formatRefRange(draft.refLow, draft.refHigh) })
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (draft.notApplicable) colors.elevated.copy(alpha = 0.55f) else colors.surface,
        border = BorderStroke(
            width = if (!draft.notApplicable && draft.needsReview) 1.5.dp else 1.dp,
            color = when {
                draft.notApplicable -> colors.border
                draft.needsReview -> colors.blood.copy(alpha = 0.65f)
                draft.flag == "H" || draft.flag == "L" -> colors.rose.copy(alpha = 0.45f)
                else -> colors.border
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (editingName) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text("修改指标名称", style = MaterialTheme.typography.labelSmall) }
                    )
                    TextButton(
                        onClick = {
                            val clean = nameText.trim()
                            if (clean.isNotEmpty()) {
                                val canon = LabReportParser.canonicalizeMetricName(clean)
                                onChange(draft.copy(metricName = canon, needsReview = false))
                            }
                            editingName = false
                        }
                    ) { Text("确定", fontWeight = FontWeight.Bold) }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = draft.metricName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary
                        )
                        if (draft.sourceTag.isNotBlank()) {
                            WarmPillBadge(
                                text = draft.sourceTag,
                                containerColor = colors.elevated,
                                contentColor = colors.inkSecondary
                            )
                        }
                        if (!draft.notApplicable && draft.needsReview) {
                            WarmPillBadge(
                                text = "请核对",
                                containerColor = colors.bloodSoft,
                                contentColor = colors.blood
                            )
                        }
                        if (!draft.notApplicable && (draft.flag == "H" || draft.flag == "L")) {
                            WarmPillBadge(
                                text = if (draft.flag == "H") "偏高 ↑" else "偏低 ↓",
                                containerColor = colors.roseSoft,
                                contentColor = colors.rose
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { editingName = true },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("改名", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "移除", tint = colors.inkMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = if (draft.notApplicable) "不适用" else valText,
                    onValueChange = { input ->
                        if (!draft.notApplicable && (input.isEmpty() || input.matches(Regex("""^\d{0,5}(\.\d{0,3})?$""")))) {
                            valText = input
                            val parsed = input.toDoubleOrNull()
                            val newFlag = LabReportParser.computeFlag(parsed, false, "", draft.refLow, draft.refHigh)
                            onChange(draft.copy(value = parsed, flag = newFlag))
                        }
                    },
                    enabled = !draft.notApplicable,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = {
                        Text(
                            text = "数值${if (draft.unit.isNotBlank()) " (${draft.unit})" else ""}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )

                if (!draft.notApplicable) {
                    OutlinedTextField(
                        value = refEditText,
                        onValueChange = { input ->
                            refEditText = input
                            val parsedRef = LabReportParser.parseReferenceText(input)
                            val newLow = parsedRef?.low
                            val newHigh = parsedRef?.high
                            val newFlag = LabReportParser.computeFlag(draft.value, false, "", newLow, newHigh)
                            onChange(
                                draft.copy(
                                    refLow = newLow,
                                    refHigh = newHigh,
                                    refText = input.trim(),
                                    refFromReport = input.isNotBlank(),
                                    flag = newFlag
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = {
                            Text(
                                text = if (draft.refFromReport) "报告参考值" else "默认参考值",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }

                Surface(
                    onClick = {
                        val nextNA = !draft.notApplicable
                        onChange(
                            draft.copy(
                                notApplicable = nextNA,
                                value = if (nextNA) null else valText.toDoubleOrNull(),
                                flag = if (nextNA) "" else draft.flag,
                                needsReview = if (nextNA) false else draft.needsReview
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (draft.notApplicable) colors.inkSecondary else colors.elevated,
                    modifier = Modifier.height(48.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = if (draft.notApplicable) "不适用✓" else "不适用",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (draft.notApplicable) Color.White else colors.inkPrimary
                        )
                    }
                }
            }
        }
    }
}
