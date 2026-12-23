package com.miqat.pro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager

class AdhanAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra(AdhanForegroundService.EXTRA_PRAYER_NAME) ?: "الصلاة"
        val prayerTime = intent.getStringExtra(AdhanForegroundService.EXTRA_PRAYER_TIME) ?: ""
        val audioUrl = intent.getStringExtra(AdhanForegroundService.EXTRA_AUDIO_URL) ?: ""

        // إيقاظ المعالج والشاشة لحظة حلول وقت الأذان
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        @Suppress("DEPRECATION")
        val wl = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "miqat:adhan_alarm_wake"
        )
        wl.acquire(15_000L)

        // تشغيل خدمة الأذان الصوتية بالخلفية (يعمل أوفلاين من الملف المحلي أيضاً)
        val serviceIntent = Intent(context, AdhanForegroundService::class.java).apply {
            action = AdhanForegroundService.ACTION_START
            putExtra(AdhanForegroundService.EXTRA_PRAYER_NAME, prayerName)
            putExtra(AdhanForegroundService.EXTRA_PRAYER_TIME, prayerTime)
            putExtra(AdhanForegroundService.EXTRA_AUDIO_URL, audioUrl)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }

        val prefs = context.getSharedPreferences(
            MiqatCompactWidgetProvider.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val lockEnabled = prefs.getBoolean("prayer_lock_enabled", true)
        val requireOath = prefs.getBoolean("prayer_lock_require_oath", true)

        // إظهار واجهة الأذان/القفل الفاخرة فوق شاشة القفل حتى لو الشاشة مطفأة
        val lockIntent = Intent(context, PrayerLockActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(PrayerLockActivity.EXTRA_PRAYER_NAME, prayerName)
            putExtra(PrayerLockActivity.EXTRA_PRAYER_TIME, prayerTime)
            putExtra(PrayerLockActivity.EXTRA_REQUIRE_OATH, lockEnabled && requireOath)
            putExtra(PrayerLockActivity.EXTRA_IS_TEST, false)
        }
        context.startActivity(lockIntent)
    }
}
