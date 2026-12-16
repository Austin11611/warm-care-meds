package com.warmcare.meds

import android.app.Application
import com.warmcare.meds.notifications.CareReminderScheduler

class WarmCareApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CareReminderScheduler.ensureChannel(this)
    }
}
