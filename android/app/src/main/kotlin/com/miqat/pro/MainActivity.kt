package com.miqat.pro

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private val channelName = "com.miqat.pro/native"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, channelName)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "checkOverlayPermission" -> {
                        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            Settings.canDrawOverlays(this)
                        } else true
                        result.success(granted)
                    }
                    "requestOverlayPermission" -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(intent)
                        }
                        result.success(true)
                    }
                    "checkBatteryOptimization" -> {
                        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                        val ignoring = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            pm.isIgnoringBatteryOptimizations(packageName)
                        } else true
                        result.success(ignoring)
                    }
                    "requestBatteryOptimization" -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:$packageName")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(intent)
                        }
                        result.success(true)
                    }
                    "checkExactAlarmPermission" -> {
                        val canSchedule = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                            am.canScheduleExactAlarms()
                        } else true
                        result.success(canSchedule)
                    }
                    "requestExactAlarmPermission" -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:$packageName")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(intent)
                        }
                        result.success(true)
                    }
                    "startAdhanService" -> {
                        val prayerName = call.argument<String>("prayerName") ?: "الصلاة"
                        val prayerTime = call.argument<String>("prayerTime") ?: ""
                        val audioUrl = call.argument<String>("audioUrl") ?: ""
                        val intent = Intent(this, AdhanForegroundService::class.java).apply {
                            action = AdhanForegroundService.ACTION_START
                            putExtra(AdhanForegroundService.EXTRA_PRAYER_NAME, prayerName)
                            putExtra(AdhanForegroundService.EXTRA_PRAYER_TIME, prayerTime)
                            putExtra(AdhanForegroundService.EXTRA_AUDIO_URL, audioUrl)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            startForegroundService(intent)
                        } else {
                            startService(intent)
                        }
                        result.success(true)
                    }
                    "stopAdhanService" -> {
                        stopService(Intent(this, AdhanForegroundService::class.java))
                        stopService(Intent(this, AdhanOverlayService::class.java))
                        result.success(true)
                    }
                    "showOverlay" -> {
                        val prayerName = call.argument<String>("prayerName") ?: "الصلاة"
                        val prayerTime = call.argument<String>("prayerTime") ?: ""
                        val canDraw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            Settings.canDrawOverlays(this)
                        } else true
                        if (!canDraw) {
                            result.success(false)
                            return@setMethodCallHandler
                        }
                        val intent = Intent(this, AdhanOverlayService::class.java).apply {
                            putExtra(AdhanForegroundService.EXTRA_PRAYER_NAME, prayerName)
                            putExtra(AdhanForegroundService.EXTRA_PRAYER_TIME, prayerTime)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            startForegroundService(intent)
                        } else {
                            startService(intent)
                        }
                        result.success(true)
                    }
                    "hideOverlay" -> {
                        stopService(Intent(this, AdhanOverlayService::class.java))
                        result.success(true)
                    }
                    "scheduleExactAdhan" -> {
                        val requestCode = call.argument<Int>("requestCode") ?: 1001
                        val triggerAtMillis = call.argument<Long>("triggerAtMillis") ?: 0L
                        val prayerName = call.argument<String>("prayerName") ?: "الصلاة"
                        val prayerTime = call.argument<String>("prayerTime") ?: ""
                        val audioUrl = call.argument<String>("audioUrl") ?: ""
                        if (triggerAtMillis <= System.currentTimeMillis()) {
                            result.success(false)
                            return@setMethodCallHandler
                        }
                        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                        val intent = Intent(this, AdhanAlarmReceiver::class.java).apply {
                            putExtra(AdhanForegroundService.EXTRA_PRAYER_NAME, prayerName)
                            putExtra(AdhanForegroundService.EXTRA_PRAYER_TIME, prayerTime)
                            putExtra(AdhanForegroundService.EXTRA_AUDIO_URL, audioUrl)
                        }
                        val pi = PendingIntent.getBroadcast(
                            this,
                            requestCode,
                            intent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                            } else {
                                am.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                            }
                            result.success(true)
                        } catch (_: SecurityException) {
                            result.success(false)
                        }
                    }
                    "getAppFilesDir" -> {
                        result.success(filesDir.absolutePath)
                    }
                    "updateLockScreenWidget" -> {
                        val nextName = call.argument<String>("nextName") ?: "الصلاة القادمة"
                        val nextTime = call.argument<String>("nextTime") ?: "--:--"
                        val hijriDate = call.argument<String>("hijriDate") ?: "مِيقَات"
                        val summary = call.argument<String>("summary") ?: ""
                        postLockScreenMiniWidget(nextName, nextTime, hijriDate, summary)
                        result.success(true)
                    }
                    "updateWidgets" -> {
                        val prefs = getSharedPreferences(
                            MiqatCompactWidgetProvider.PREFS_NAME,
                            Context.MODE_PRIVATE
                        )
                        prefs.edit()
                            .putString("next_name", call.argument<String>("nextName") ?: "الصلاة القادمة")
                            .putString("next_time", call.argument<String>("nextTime") ?: "--:--")
                            .putString("hijri_date", call.argument<String>("hijriDate") ?: "مِيقَات")
                            .putString("location", call.argument<String>("location") ?: "")
                            .putString("fajr", call.argument<String>("fajr") ?: "--:--")
                            .putString("dhuhr", call.argument<String>("dhuhr") ?: "--:--")
                            .putString("asr", call.argument<String>("asr") ?: "--:--")
                            .putString("maghrib", call.argument<String>("maghrib") ?: "--:--")
                            .putString("isha", call.argument<String>("isha") ?: "--:--")
                            .apply()
                        val nName = call.argument<String>("nextName") ?: "الصلاة القادمة"
                        val nTime = call.argument<String>("nextTime") ?: "--:--"
                        val hDate = call.argument<String>("hijriDate") ?: "مِيقَات"
                        val fSummary = "الفجر ${call.argument<String>("fajr") ?: "--:--"} · الظهر ${call.argument<String>("dhuhr") ?: "--:--"} · العصر ${call.argument<String>("asr") ?: "--:--"} · المغرب ${call.argument<String>("maghrib") ?: "--:--"} · العشاء ${call.argument<String>("isha") ?: "--:--"}"
                        MiqatCompactWidgetProvider.updateAll(this)
                        MiqatFullWidgetProvider.updateAll(this)
                        postLockScreenMiniWidget(nName, nTime, hDate, fSummary)
                        result.success(true)
                    }
                    "setPrayerLockConfig" -> {
                        val enabled = call.argument<Boolean>("enabled") ?: false
                        val requireOath = call.argument<Boolean>("requireOath") ?: true
                        val prefs = getSharedPreferences(
                            MiqatCompactWidgetProvider.PREFS_NAME,
                            Context.MODE_PRIVATE
                        )
                        prefs.edit()
                            .putBoolean("prayer_lock_enabled", enabled)
                            .putBoolean("prayer_lock_require_oath", requireOath)
                            .apply()
                        result.success(true)
                    }
                    "launchPrayerLockTest" -> {
                        val prayerName = call.argument<String>("prayerName") ?: "المغرب"
                        val prayerTime = call.argument<String>("prayerTime") ?: "18:05"
                        val requireOath = call.argument<Boolean>("requireOath") ?: true
                        val intent = Intent(this, PrayerLockActivity::class.java).apply {
                            putExtra(PrayerLockActivity.EXTRA_PRAYER_NAME, prayerName)
                            putExtra(PrayerLockActivity.EXTRA_PRAYER_TIME, prayerTime)
                            putExtra(PrayerLockActivity.EXTRA_REQUIRE_OATH, requireOath)
                            putExtra(PrayerLockActivity.EXTRA_IS_TEST, true)
                        }
                        startActivity(intent)
                        result.success(true)
                    }
                    else -> result.notImplemented()
                }
            }
    }

    private fun postLockScreenMiniWidget(
        nextName: String,
        nextTime: String,
        hijriDate: String,
        summary: String
    ) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "miqat_lock_widget_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                channelId,
                "ويدجت شاشة القفل (ميقات)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            7701,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        builder.setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("☾ $nextName — $nextTime")
            .setContentText(hijriDate)
            .setStyle(Notification.BigTextStyle().bigText("$hijriDate\n$summary"))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
        nm.notify(7701, builder.build())
    }
}
