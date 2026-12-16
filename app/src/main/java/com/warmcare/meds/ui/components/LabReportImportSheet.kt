package com.warmcare.meds.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
    onPickImage: (Uri) -> Unit,
    onUpdateDate: (String) -> Unit,
    onUpdateDrafts: (List<ParsedLabMetricDraft>) -> Unit,
    onReparseRawText: (String) -> Unit,
    onSave: () -> Unit,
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

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickImage(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            onPickImage(uri)
        }
    }

    if (pickingDate) {
        WarmDatePickerDialog(
            initialDate = CareScheduleEngine.parseDateOrDefault(session.targetDateKey),
            title = "选择化验单采样 / 检查日期",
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
                        Text("化验单拍照 / 识图录入", style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary)
                        Text("离线识别项目名称、数值、单位与参考区间", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = colors.inkSecondary)
                }
            }

            // Pick from Gallery or Take Photo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.blood, contentColor = Color.White)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("选报告照片", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = {
                        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
                        val photoFile = File(dir, "lab_report_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                        pendingCameraUri = uri
                        cameraLauncher.launch(uri)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("拍照识图", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Report Date selector
            Surface(
                onClick = { pickingDate = true },
                shape = RoundedCornerShape(14.dp),
                color = colors.elevated.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, colors.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.EditCalendar, contentDescription = null, tint = colors.blood, modifier = Modifier.size(18.dp))
                        Text("报告检查日期：${session.targetDateKey}", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
                    }
                    Text("修改", style = MaterialTheme.typography.labelMedium, color = colors.blood)
                }
            }

            // Scanning spinner
            if (session.isScanning) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.bloodSoft.copy(alpha = 0.6f))
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = colors.blood)
                    Text("正在离线识别化验单表格中的指标名称与数值...", style = MaterialTheme.typography.bodyMedium, color = colors.inkPrimary)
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

            // Recognized drafts list
            if (session.drafts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "已识别 ${session.drafts.size} 项指标（可核对修改或标为不适用）",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkPrimary
                    )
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

            // Missing historical metrics -> 1-tap mark as "不适用"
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
                                text = "本次未检的历史项目（可标为「不适用」）",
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
                                            refHigh = hi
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
                                                refHigh = hi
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
                    Text("手动添加一项化验指标（或填入不适用）", style = MaterialTheme.typography.labelMedium)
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
                                            onUpdateDrafts(
                                                session.drafts + ParsedLabMetricDraft(
                                                    metricName = cleanName,
                                                    value = if (newMetricNA) null else parsedVal,
                                                    notApplicable = newMetricNA,
                                                    unit = unit,
                                                    refLow = lo,
                                                    refHigh = hi
                                                )
                                            )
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
                    Text(if (showRawTextEditor) "收起识图原文" else "查看 / 修正识图原文")
                }
                if (showRawTextEditor) {
                    OutlinedTextField(
                        value = editableRawText,
                        onValueChange = { editableRawText = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        label = { Text("识图原文（可修改后重新解析）") }
                    )
                    OutlinedButton(
                        onClick = { onReparseRawText(editableRawText) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("按上方文字重新解析指标")
                    }
                }
            }

            // Confirm Save Button
            Button(
                onClick = onSave,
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
                    text = "保存 ${session.drafts.size} 项指标并生成曲线",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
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
    var valText by remember(draft.metricName, draft.notApplicable, draft.value) {
        mutableStateOf(
            if (draft.notApplicable) "" else draft.value?.let { CareScheduleEngine.formatMetric(it) } ?: ""
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (draft.notApplicable) colors.elevated.copy(alpha = 0.55f) else colors.surface,
        border = BorderStroke(
            1.dp,
            when {
                draft.notApplicable -> colors.border
                draft.flag == "H" || draft.flag == "L" -> colors.rose.copy(alpha = 0.45f)
                else -> colors.border
            }
        )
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
                    if (!draft.notApplicable && (draft.flag == "H" || draft.flag == "L")) {
                        WarmPillBadge(
                            text = if (draft.flag == "H") "偏高 ↑" else "偏低 ↓",
                            containerColor = colors.roseSoft,
                            contentColor = colors.rose
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "移除", tint = colors.inkMuted, modifier = Modifier.size(18.dp))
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
                            val newFlag = when {
                                parsed == null -> ""
                                draft.refHigh != null && parsed > draft.refHigh -> "H"
                                draft.refLow != null && parsed < draft.refLow -> "L"
                                else -> ""
                            }
                            onChange(draft.copy(value = parsed, flag = newFlag))
                        }
                    },
                    enabled = !draft.notApplicable,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = {
                        val refStr = if (draft.refLow != null && draft.refHigh != null) {
                            "参考 ${CareScheduleEngine.formatMetric(draft.refLow)}-${CareScheduleEngine.formatMetric(draft.refHigh)}"
                        } else {
                            "数值"
                        }
                        Text("${draft.unit.ifBlank { "数值" }} · $refStr", style = MaterialTheme.typography.labelSmall)
                    }
                )

                Surface(
                    onClick = {
                        val nextNA = !draft.notApplicable
                        onChange(
                            draft.copy(
                                notApplicable = nextNA,
                                value = if (nextNA) null else valText.toDoubleOrNull(),
                                flag = if (nextNA) "" else draft.flag
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (draft.notApplicable) colors.inkSecondary else colors.elevated,
                    modifier = Modifier.height(48.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = if (draft.notApplicable) "不适用 ✓" else "不适用",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (draft.notApplicable) Color.White else colors.inkPrimary
                        )
                    }
                }
            }
        }
    }
}
