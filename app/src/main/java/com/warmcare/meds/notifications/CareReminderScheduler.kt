package com.warmcare.meds.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.warmcare.meds.MainActivity
import com.warmcare.meds.R
import com.warmcare.meds.data.CareConfigEntity
import com.warmcare.meds.data.CareRepository
import com.warmcare.meds.data.DailyCareEntity
import com.warmcare.meds.data.WarmCareDatabase
import com.warmcare.meds.domain.CareScheduleEngine
import com.warmcare.meds.domain.FentanylStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object CareReminderScheduler {
    const val CHANNEL_ID = "warm_care_meds_reminders"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIF_ID = "extra_notif_id"

    private const val REQ_ETOPOSIDE = 2001
    private const val REQ_FENTANYL = 2002
    private const val REQ_FOLLOWUP = 2003

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "用药与换贴提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "依托泊苷服药、芬太尼72小时换贴及复查日期提醒"
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun rescheduleAll(
        context: Context,
        config: CareConfigEntity,
        records: List<DailyCareEntity>
    ) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancel(context, alarmManager, REQ_ETOPOSIDE)
        cancel(context, alarmManager, REQ_FENTANYL)
        cancel(context, alarmManager, REQ_FOLLOWUP)

        if (!config.remindersEnabled) return

        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val recordsMap = records.associateBy { it.dateKey }
        val sch = CareScheduleEngine.getCycleSchedule(config, recordsMap)

        // 1. Next Etoposide medication day reminder
        if (config.etoposideReminderEnabled) {
            val remTime = CareScheduleEngine.parseTimeOrNull(config.etoposideReminderTime) ?: LocalTime.of(20, 0)
            val nextMedDate = findNextMedDate(today, now, remTime, sch, recordsMap)
            if (nextMedDate != null) {
                val triggerAt = LocalDateTime.of(nextMedDate, remTime)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                scheduleOneShot(
                    context = context,
                    alarmManager = alarmManager,
                    reqCode = REQ_ETOPOSIDE,
                    triggerAtMillis = triggerAt,
                    title = "依托泊苷服药提醒 (${CareScheduleEngine.formatTimeHM(remTime)})",
                    body = "今日为服药期，请温水整粒吞服 4 粒依托泊苷胶囊，服后记得打开暖程药记打卡。"
                )
            }
        }

        // 2. Next Fentanyl 72h change reminder
        if (config.fentanylReminderEnabled) {
            val fen = CareScheduleEngine.getFentanylStatusForDate(today, recordsMap, now)
            val targetDt = when {
                fen.nextChangeDateTime != null && fen.nextChangeDateTime.isAfter(now) -> fen.nextChangeDateTime
                fen.nextChangeDate != null && !fen.nextChangeDate.isBefore(today) -> {
                    val dt = LocalDateTime.of(fen.nextChangeDate, LocalTime.of(9, 0))
                    if (dt.isAfter(now)) dt else null
                }
                else -> null
            }
            if (targetDt != null && fen.stage != FentanylStage.NONE) {
                val triggerAt = targetDt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val siteTip = if (fen.recommendedNextSite.isNotBlank()) "建议轮换部位：${fen.recommendedNextSite}。" else ""
                scheduleOneShot(
                    context = context,
                    alarmManager = alarmManager,
                    reqCode = REQ_FENTANYL,
                    triggerAtMillis = triggerAt,
                    title = "芬太尼透皮贴换贴提醒 (满72小时)",
                    body = "已满 3 天换贴时间，请揭除旧贴清洁皮肤后贴上 2 片新贴（2.5mg×2）。$siteTip"
                )
            }
        }

        // 3. Follow-up reminder (1 day before at 09:00, or day of at 08:00)
        if (config.followUpReminderEnabled && !config.followUpCompleted) {
            val dayBefore = LocalDateTime.of(sch.effectiveFollowUpDue.minusDays(1), LocalTime.of(9, 0))
            val dayOf = LocalDateTime.of(sch.effectiveFollowUpDue, LocalTime.of(8, 0))
            val target = when {
                dayBefore.isAfter(now) -> dayBefore to "明日医院复查提醒"
                dayOf.isAfter(now) -> dayOf to "今日医院复查提醒"
                else -> null
            }
            if (target != null) {
                val triggerAt = target.first.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                scheduleOneShot(
                    context = context,
                    alarmManager = alarmManager,
                    reqCode = REQ_FOLLOWUP,
                    triggerAtMillis = triggerAt,
                    title = target.second,
                    body = "两疗程后复诊日为 ${CareScheduleEngine.formatChineseMDW(sch.effectiveFollowUpDue)}，请带齐血常规报告与复诊摘要。"
                )
            }
        }
    }

    private fun findNextMedDate(
        today: LocalDate,
        now: LocalDateTime,
        remTime: LocalTime,
        sch: com.warmcare.meds.domain.CycleSchedule,
        recordsMap: Map<String, DailyCareEntity>
    ): LocalDate? {
        for (offset in 0..45) {
            val d = today.plusDays(offset.toLong())
            val role = CareScheduleEngine.getEtoposideDayRole(d, sch)
            if (!role.isMedDay) continue
            val alreadyDone = (recordsMap[CareScheduleEngine.formatDateKey(d)]?.capsuleCount ?: 0) >= 4
            if (alreadyDone) continue
            val dt = LocalDateTime.of(d, remTime)
            if (dt.isAfter(now)) return d
        }
        return null
    }

    private fun scheduleOneShot(
        context: Context,
        alarmManager: AlarmManager,
        reqCode: Int,
        triggerAtMillis: Long,
        title: String,
        body: String
    ) {
        val intent = Intent(context, CareReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIF_ID, reqCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun cancel(context: Context, alarmManager: AlarmManager, reqCode: Int) {
        val intent = Intent(context, CareReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }
}

class CareReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        CareReminderScheduler.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val title = intent.getStringExtra(CareReminderScheduler.EXTRA_TITLE) ?: "暖程药记提醒"
        val body = intent.getStringExtra(CareReminderScheduler.EXTRA_BODY) ?: "请打开暖程药记核对今日用药与换贴计划。"
        val notifId = intent.getIntExtra(CareReminderScheduler.EXTRA_NOTIF_ID, 2000)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CareReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }
}

class BootReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = CareRepository(WarmCareDatabase.getInstance(context).careDao())
                val cfg = repo.getConfigOnce()
                val recs = repo.getAllRecordsOnce()
                CareReminderScheduler.rescheduleAll(context, cfg, recs)
            } finally {
                pending.finish()
            }
        }
    }
}
