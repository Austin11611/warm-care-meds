package com.warmcare.meds.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.warmcare.meds.data.BackupSnapshotEntity
import com.warmcare.meds.domain.CareReportExporter
import com.warmcare.meds.ui.components.SectionHeaderRow
import com.warmcare.meds.ui.components.WarmCard
import com.warmcare.meds.ui.components.WarmPillBadge
import com.warmcare.meds.ui.theme.LocalWarmCareColors
import com.warmcare.meds.viewmodel.CareUiState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupAndImportScreen(
    uiState: CareUiState,
    onParseBackupText: (String) -> Unit,
    onExportJson: suspend () -> String,
    onRestoreSnapshot: (BackupSnapshotEntity) -> Unit,
    onUpdateReminders: (Boolean?, Boolean?, Boolean?, Boolean?) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWarmCareColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pasteText by remember { mutableStateOf("") }
    var snapshotToConfirm by remember { mutableStateOf<BackupSnapshotEntity?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (content.isNullOrBlank()) {
                onShowMessage("读取文件失败，请确认文件为 .json 备份")
            } else {
                onParseBackupText(content)
            }
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateReminders(true, null, null, null)
            onShowMessage("通知权限已开启，将按疗程自动提醒")
        } else {
            onShowMessage("未授予通知权限，可在系统设置中开启")
        }
    }

    if (snapshotToConfirm != null) {
        val snap = snapshotToConfirm!!
        AlertDialog(
            onDismissRequest = { snapshotToConfirm = null },
            title = { Text("确认回退到此历史快照？") },
            text = { Text("将恢复到「${snap.reason}」时刻的数据。回退前系统会自动留存一份当前记录的快照，随时可以反悔。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        snapshotToConfirm = null
                        onRestoreSnapshot(snap)
                    }
                ) { Text("确认回退") }
            },
            dismissButton = {
                TextButton(onClick = { snapshotToConfirm = null }) { Text("取消") }
            }
        )
    }

    val timeFmt = remember { SimpleDateFormat("MM/dd HH:mm:ss", Locale.CHINA) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Super-Simple Old Data Import Card
        item {
            WarmCard(borderColor = colors.etoposide.copy(alpha = 0.4f)) {
                SectionHeaderRow(
                    icon = Icons.Rounded.FileUpload,
                    iconTint = colors.etoposide,
                    iconBg = colors.etoposideSoft,
                    title = "一键导入旧数据（100% 兼容原网页版）",
                    subtitle = "支持 .json 备份文件、微信复制的备份文本，也可在微信里直接选择「用暖程药记打开」"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            filePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.etoposide,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("选 .json 文件", style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clipText.isBlank()) {
                                onShowMessage("剪贴板为空：先在原网页版点「复制备份文本」再来点这里")
                            } else {
                                onParseBackupText(clipText)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.fentanyl,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("剪贴板秒导入", style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Manual paste box
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text("或直接粘贴微信里的备份文本") },
                    placeholder = { Text("支持整条带中文说明的微信消息，系统会自动提取里面的 JSON 数据...") }
                )

                if (pasteText.isNotBlank()) {
                    Button(
                        onClick = {
                            onParseBackupText(pasteText)
                            pasteText = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.sage,
                            contentColor = Color.White
                        )
                    ) {
                        Text("识别并预览导入上方文本")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.elevated.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = "最省心小技巧：以后在微信里收到原网页版的 .json 备份文件，直接点「用其他应用打开 → 暖程药记」即可秒导入；导入时还可以选「智能合并」，绝不覆盖已有记录。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // 2. Export Backup Card (100% compatible back to HTML too)
        item {
            WarmCard {
                SectionHeaderRow(
                    icon = Icons.Rounded.Shield,
                    iconTint = colors.sage,
                    iconBg = colors.sageSoft,
                    title = "导出与微信云端备份",
                    subtitle = "导出标准 JSON 格式，与原网页版双向互通"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                val json = onExportJson()
                                val ok = CareReportExporter.shareJsonBackup(context, json)
                                if (!ok) onShowMessage("分享失败，请使用「保存到下载」或「复制文本」")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.sage,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("发微信备份", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val json = onExportJson()
                                val path = CareReportExporter.saveJsonToDownloads(context, json)
                                onShowMessage(if (path != null) "已保存至：$path" else "保存失败，请改用分享或复制")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.border),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("存手机下载", style = MaterialTheme.typography.labelMedium)
                    }
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val json = onExportJson()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("暖程药记JSON备份", json))
                            onShowMessage("已复制完整备份文本，可发到微信收藏长期保存")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("复制完整 JSON 备份文本（发微信收藏）", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // 3. Offline Local Reminder Settings
        item {
            WarmCard {
                SectionHeaderRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconTint = colors.blood,
                    iconBg = colors.bloodSoft,
                    title = "手机本地定时提醒",
                    subtitle = "完全离线运行，按疗程自动排期"
                )

                ReminderToggleRow(
                    title = "开启用药与换贴提醒总开关",
                    subtitle = "需要允许手机发送通知",
                    checked = uiState.config.remindersEnabled,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                return@ReminderToggleRow
                            }
                        }
                        onUpdateReminders(wantEnable, null, null, null)
                    }
                )

                if (uiState.config.remindersEnabled) {
                    ReminderToggleRow(
                        title = "依托泊苷服药日提醒（${uiState.config.etoposideReminderTime}）",
                        subtitle = "仅在 5 天服药期提醒，休息期不打扰",
                        checked = uiState.config.etoposideReminderEnabled,
                        onCheckedChange = { onUpdateReminders(null, it, null, null) }
                    )
                    ReminderToggleRow(
                        title = "芬太尼满 72 小时换贴提醒",
                        subtitle = "按上次贴敷时间自动推算满 3 天换贴",
                        checked = uiState.config.fentanylReminderEnabled,
                        onCheckedChange = { onUpdateReminders(null, null, it, null) }
                    )
                    ReminderToggleRow(
                        title = "两疗程后医院复查提醒",
                        subtitle = "复查日前一天及当天早晨温馨提醒",
                        checked = uiState.config.followUpReminderEnabled,
                        onCheckedChange = { onUpdateReminders(null, null, null, it) }
                    )
                }
            }
        }

        // 4. Local Time Machine Snapshots
        item {
            WarmCard {
                SectionHeaderRow(
                    icon = Icons.Rounded.History,
                    iconTint = colors.fentanyl,
                    iconBg = colors.fentanylSoft,
                    title = "本地时光机快照（防误操作）",
                    subtitle = "每次打卡、改期或导入前自动留存，最多保留 25 份",
                    trailing = {
                        WarmPillBadge(
                            text = "${uiState.snapshots.size} 份",
                            containerColor = colors.fentanylSoft,
                            contentColor = colors.fentanyl
                        )
                    }
                )

                if (uiState.snapshots.isEmpty()) {
                    Text(
                        text = "暂无历史快照",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.snapshots.take(10).forEach { snap ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.elevated.copy(alpha = 0.65f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = snap.reason,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = timeFmt.format(Date(snap.timestamp)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkMuted
                                    )
                                }
                                TextButton(onClick = { snapshotToConfirm = snap }) {
                                    Text("回退", fontWeight = FontWeight.Bold, color = colors.fentanyl)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ReminderToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalWarmCareColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = colors.inkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
