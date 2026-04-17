package com.example.stop_app_fix

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppMonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, buildOngoingNotification())
        prefs(this).edit().putBoolean(KEY_IS_MONITORING, true).apply()
        scheduleTick()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        prefs(this).edit().putBoolean(KEY_IS_MONITORING, false).apply()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun scheduleTick() {
        handler.postDelayed({
            tick()
            scheduleTick()
        }, TICK_MS)
    }

    private fun tick() {
        try {
            val now = System.currentTimeMillis()
            Log.d(TAG, "tick start: now=$now")
            resetIfNewDay(this, now)

            val prefs = prefs(this)
            val lastTick = prefs.getLong(KEY_LAST_TICK, 0L).let { if (it == 0L) now else it }
            var total = prefs.getLong(KEY_TOTAL, 0L)
            var pkg = getForegroundPackage() ?: ""
            Log.d(TAG, "detected pkg=$pkg lastTick=$lastTick totalBefore=$total")

            // Fallback: if package detection failed, reuse last known package
            // when it was a target and the last tick was recent (helps when
            // UsageEvents are sparse on some devices).
            if (pkg.isEmpty()) {
                val lastPkg = prefs.getString(KEY_CURRENT_PKG, "") ?: ""
                if (lastPkg.isNotEmpty() && TARGETS.contains(lastPkg) && (now - lastTick) <= 30_000L) {
                    pkg = lastPkg
                    Log.d(TAG, "using fallback lastPkg=$lastPkg (now-lastTick=${now-lastTick})")
                }
            }

            if (TARGETS.contains(pkg)) {
                val delta = (now - lastTick).coerceAtLeast(0L)
                total += delta
                prefs.edit().putString(KEY_CURRENT_PKG, pkg).apply()
            } else {
                prefs.edit().remove(KEY_CURRENT_PKG).apply()
            }

            prefs.edit()
                .putLong(KEY_TOTAL, total)
                .putLong(KEY_LAST_TICK, now)
                .apply()

            Log.d(TAG, "totalAfter=$total")

            if (total >= THIRTY_MIN && !prefs.getBoolean(KEY_REMINDER_SENT, false)) {
                sendReminder()
                prefs.edit().putBoolean(KEY_REMINDER_SENT, true).apply()
                Log.d(TAG, "reminder sent")
            }

            if (total >= SIXTY_MIN && TARGETS.contains(pkg)) {
                val lastForce = prefs.getLong(KEY_LAST_FORCE, 0L)
                if (now - lastForce > FORCE_COOLDOWN_MS) {
                    SosmedAccessibilityService.requestGoHome()
                    prefs.edit().putLong(KEY_LAST_FORCE, now).apply()
                    sendBlocked()
                    Log.d(TAG, "blocked and requested go home")
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "tick error", t)
        }
    }

    private fun getForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val begin = end - 30000L
        val events = usm.queryEvents(begin, end)
        val event = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                lastPkg = event.packageName
            }
        }

        if (lastPkg.isNullOrEmpty()) {
            try {
                Log.d(TAG, "no recent MOVE_TO_FOREGROUND events, trying aggregate stats")
                val stats = usm.queryAndAggregateUsageStats(begin, end)
                var latestPkg: String? = null
                var latestTime = 0L
                for ((pkg, usage) in stats) {
                    val t = usage.lastTimeUsed
                    if (t > latestTime) {
                        latestTime = t
                        latestPkg = pkg
                    }
                }
                if (!latestPkg.isNullOrEmpty()) {
                    Log.d(TAG, "aggregate fallback detected pkg=$latestPkg lastTime=$latestTime")
                    lastPkg = latestPkg
                }
            } catch (t: Throwable) {
                Log.e(TAG, "aggregate stats fallback failed", t)
            }
        }
        return lastPkg
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Stop Sosmed",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildOngoingNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Stop Sosmed aktif")
            .setContentText("Monitoring penggunaan sosmed")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
    }

    private fun sendReminder() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Reminder 30 menit")
            .setContentText("Waktu sosmed sudah 30 menit. Rehat sebentar.")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .build()
        nm.notify(NOTIF_REMINDER, notif)
    }

    private fun sendBlocked() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Waktu habis")
            .setContentText("Batas 1 jam tercapai. Keluar dari sosmed.")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .build()
        nm.notify(NOTIF_BLOCKED, notif)
    }

    companion object {
        private const val CHANNEL_ID = "stop_sosmed_channel"
        private const val NOTIF_ID = 1001
        private const val NOTIF_REMINDER = 1002
        private const val NOTIF_BLOCKED = 1003
        private const val TICK_MS = 5000L
        private const val THIRTY_MIN = 30 * 60 * 1000L
        private const val SIXTY_MIN = 60 * 60 * 1000L
        private const val FORCE_COOLDOWN_MS = 20000L

        private const val PREFS = "stop_sosmed_prefs"
        private const val KEY_TOTAL = "total_ms"
        private const val KEY_IS_MONITORING = "is_monitoring"
        private const val KEY_LAST_TICK = "last_tick"
        private const val KEY_CURRENT_PKG = "current_pkg"
        private const val KEY_REMINDER_SENT = "reminder_sent"
        private const val KEY_LAST_FORCE = "last_force"
        private const val KEY_LAST_DATE = "last_date"

        private val TARGETS = setOf(
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.facebook.katana"
        )

        fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        fun getStatus(ctx: Context): Map<String, Any> {
            val prefs = prefs(ctx)
            return mapOf(
                "totalMs" to prefs.getLong(KEY_TOTAL, 0L),
                "currentApp" to (prefs.getString(KEY_CURRENT_PKG, "-") ?: "-"),
                "isMonitoring" to prefs.getBoolean(KEY_IS_MONITORING, false)
            )
        }

        fun setMonitoring(ctx: Context, enabled: Boolean) {
            prefs(ctx).edit().putBoolean(KEY_IS_MONITORING, enabled).apply()
        }

        fun resetToday(ctx: Context) {
            prefs(ctx).edit()
                .putLong(KEY_TOTAL, 0L)
                .putLong(KEY_LAST_TICK, 0L)
                .putBoolean(KEY_REMINDER_SENT, false)
                .putLong(KEY_LAST_FORCE, 0L)
                .remove(KEY_CURRENT_PKG)
                .putString(KEY_LAST_DATE, today())
                .apply()
        }

        private fun resetIfNewDay(ctx: Context, now: Long) {
            val prefs = prefs(ctx)
            val lastDate = prefs.getString(KEY_LAST_DATE, "") ?: ""
            val today = today()
            if (lastDate != today) {
                resetToday(ctx)
            }
        }

        private fun today(): String {
            val sdf = SimpleDateFormat("yyyyMMdd", Locale.US)
            return sdf.format(Date())
        }

        private const val TAG = "AppMonitorService"
    }
}
