package com.warmcare.meds.domain

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.warmcare.meds.data.CareConfigEntity
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.data.LabMetricEntity
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object CareReportExporter {

    fun shareJsonBackup(context: Context, jsonText: String): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val dateStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
            val file = File(dir, "依托泊苷芬太尼打卡备份_$dateStr.json")
            file.writeText(jsonText, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "暖程药记备份 ($dateStr)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "分享 .json 备份文件到微信或网盘").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun saveJsonToDownloads(context: Context, jsonText: String): String? {
        return runCatching {
            val dateStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
            val fileName = "依托泊苷芬太尼打卡备份_$dateStr.json"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/暖程药记")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                }
                "下载/暖程药记/$fileName"
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "暖程药记").apply { mkdirs() }
                val f = File(dir, fileName)
                f.writeText(jsonText, Charsets.UTF_8)
                f.absolutePath
            }
        }.getOrNull()
    }

    fun shareSummaryPoster(
        context: Context,
        config: CareConfigEntity,
        recordsByDate: Map<String, DailyCareEntity>,
        labMetrics: List<LabMetricEntity> = emptyList()
    ): Boolean {
        return runCatching {
            val bitmap = renderSummaryBitmap(config, recordsByDate, labMetrics)
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val dateStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
            val file = File(dir, "暖程药记_复诊汇总_$dateStr.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "发送复诊汇总长图到微信").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun renderSummaryBitmap(
        config: CareConfigEntity,
        recordsByDate: Map<String, DailyCareEntity>,
        labMetrics: List<LabMetricEntity>
    ): Bitmap {
        val today = LocalDate.now()
        val sch = CareScheduleEngine.getCycleSchedule(config, recordsByDate)
        val stats = CareScheduleEngine.computeProgressStats(config, recordsByDate)
        val fen = CareScheduleEngine.getFentanylStatusForDate(today, recordsByDate)
        val bloodList = recordsByDate.values.filter { it.bloodTest }.sortedByDescending { it.dateKey }.take(6)
        val labsByDate = labMetrics.groupBy { it.dateKey }

        val width = 1080
        val height = 1520 + (bloodList.size * 76)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Warm linen background
        canvas.drawColor(Color.parseColor("#FAF6F0"))

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFDF9")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EAE0D4")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2E251F")
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7A6B5E")
            textSize = 28f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2E251F")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B3F36")
            textSize = 30f
        }
        val accentTerracotta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C96A42")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val accentPlum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7E629C")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Header
        canvas.drawText("暖程药记 · 复诊与用药汇总", 60f, 108f, titlePaint)
        canvas.drawText(
            "依托泊苷双疗程 · 芬太尼透皮贴 · 血常规追踪  |  ${CareScheduleEngine.formatChineseMDW(today)}",
            60f,
            154f,
            subtitlePaint
        )

        var y = 200f

        // Card 1: Etoposide 2 cycles
        val c1Rect = RectF(56f, y, width - 56f, y + 360f)
        canvas.drawRoundRect(c1Rect, 36f, 36f, cardPaint)
        canvas.drawRoundRect(c1Rect, 36f, 36f, borderPaint)
        canvas.drawText("一、依托泊苷口服双疗程", 92f, y + 68f, sectionPaint)
        canvas.drawText("${stats.totalTaken} / 40 粒 (${stats.percent}%)", width - 380f, y + 68f, accentTerracotta)

        // Progress bar
        val barBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFE5DA") }
        val barFg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C96A42") }
        canvas.drawRoundRect(RectF(92f, y + 96f, width - 92f, y + 122f), 13f, 13f, barBg)
        val fillRight = 92f + ((width - 184f) * (stats.percent / 100f)).coerceAtLeast(18f)
        canvas.drawRoundRect(RectF(92f, y + 96f, fillRight, y + 122f), 13f, 13f, barFg)

        canvas.drawText(
            "第一疗程：${CareScheduleEngine.formatShortMD(sch.c1Start)}～${CareScheduleEngine.formatShortMD(sch.c1End)}（服药5天 + 休16天）  已服 ${stats.c1Taken}/20 粒",
            92f,
            y + 184f,
            bodyPaint
        )
        canvas.drawText(
            "第二疗程：${CareScheduleEngine.formatShortMD(sch.c2Start)}～${CareScheduleEngine.formatShortMD(sch.c2End)}（服药5天 + 休16天）  已服 ${stats.c2Taken}/20 粒",
            92f,
            y + 240f,
            bodyPaint
        )
        val followLine = if (config.followUpCompleted) {
            "两疗程后医院复诊：已完成（${config.followUpDate}）"
        } else {
            "预计复诊日期：${CareScheduleEngine.formatChineseMDW(sch.effectiveFollowUpDue)} 起"
        }
        canvas.drawText(followLine, 92f, y + 300f, bodyPaint)

        y += 396f

        // Card 2: Fentanyl status
        val c2Rect = RectF(56f, y, width - 56f, y + 290f)
        canvas.drawRoundRect(c2Rect, 36f, 36f, cardPaint)
        canvas.drawRoundRect(c2Rect, 36f, 36f, borderPaint)
        canvas.drawText("二、芬太尼透皮贴 (2.5mg × 2片 = 5mg)", 92f, y + 68f, sectionPaint)
        canvas.drawText(fen.badgeText, 92f, y + 132f, accentPlum)
        val extraSuffix = if (stats.totalExtraPatches > 0) " · 临时追加 ${stats.totalExtraPatches} 贴" else ""
        val lastFenLine = if (fen.lastDate != null) {
            "最近贴敷：${CareScheduleEngine.formatChineseMDW(fen.lastDate)} ${fen.lastTimeLabel}   常规换贴 ${stats.totalPatchChanges} 次$extraSuffix"
        } else {
            "暂无贴敷记录$extraSuffix"
        }
        canvas.drawText(lastFenLine, 92f, y + 190f, bodyPaint)
        val nextFenLine = if (fen.nextChangeDate != null) {
            "下次换贴：${CareScheduleEngine.formatChineseMDW(fen.nextChangeDate)}   建议轮换：${fen.recommendedNextSite}"
        } else {
            "每 72 小时更换一次，建议左右对称轮换部位"
        }
        canvas.drawText(nextFenLine, 92f, y + 244f, bodyPaint)

        y += 326f

        // Card 3: Blood tests
        val c3Height = 160f + (bloodList.size.coerceAtLeast(1) * 76f)
        val c3Rect = RectF(56f, y, width - 56f, y + c3Height)
        canvas.drawRoundRect(c3Rect, 36f, 36f, cardPaint)
        canvas.drawRoundRect(c3Rect, 36f, 36f, borderPaint)
        canvas.drawText("三、近期血常规检查记录（累计 ${stats.totalBloodCount} 次）", 92f, y + 68f, sectionPaint)
        var by = y + 130f
        if (bloodList.isEmpty()) {
            canvas.drawText("暂无血检记录，建议自然周每周检查 2 次。", 92f, by, bodyPaint)
        } else {
            bloodList.forEach { r ->
                val dynamicStr = labsByDate[r.dateKey].orEmpty().take(4).joinToString("  ") { m ->
                    if (m.notApplicable) "${m.metricName.substringBefore(" ")}:不适用"
                    else "${m.metricName.substringBefore(" ")} ${m.value?.let { CareScheduleEngine.formatMetric(it) } ?: ""}"
                }
                val fallbackMetrics = if (dynamicStr.isBlank()) {
                    buildList {
                        r.wbc?.let { add("WBC ${CareScheduleEngine.formatMetric(it)}") }
                        r.anc?.let { add("ANC ${CareScheduleEngine.formatMetric(it)}") }
                        r.plt?.let { add("PLT ${CareScheduleEngine.formatMetric(it)}") }
                        r.hgb?.let { add("HGB ${CareScheduleEngine.formatMetric(it)}") }
                    }.joinToString("  ")
                } else dynamicStr
                val info = listOf(fallbackMetrics, r.bloodNotes).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "已完成血常规检查" }
                canvas.drawText("${r.dateKey}   ${info.take(40)}", 92f, by, bodyPaint)
                by += 72f
            }
        }

        // Footer
        canvas.drawText("由「暖程药记」离线生成 · 祝平安顺遂，早日康复", 60f, height - 48f, subtitlePaint)
        return bitmap
    }
}
