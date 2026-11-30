package com.heykiki.routines

import android.Manifest
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.heykiki.MainActivity
import com.heykiki.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * A routine: a task Kiki runs on a schedule, like "Every day at 9:00, tidy my Downloads".
 *
 * Kiki works by using the screen, and Android won't let an app do that on a locked phone. So:
 *  - at the routine's time, if the phone is unlocked, Kiki starts right away;
 *  - if it's locked, the routine waits and runs the moment you unlock (a notification says so,
 *    with a Skip button);
 *  - a missed routine runs once at the next unlock, never several times over.
 */
@Serializable
data class Routine(
    val id: String,
    val task: String,
    val hour: Int,
    val minute: Int,
    /** ISO days 1 (Mon) .. 7 (Sun). Empty means every day. */
    val days: Set<Int> = emptySet(),
    val enabled: Boolean = true,
    /** Epoch day this routine last ran or was skipped, so it never runs twice in a day. */
    val lastDay: Long = -1,
) {
    fun runsOn(day: DayOfWeek) = days.isEmpty() || day.value in days

    fun timeLabel(): String = "%d:%02d".format(hour, minute)

    fun daysLabel(): String = when {
        days.isEmpty() || days.size == 7 -> "Every day"
        days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
        days == setOf(6, 7) -> "Weekends"
        else -> days.sorted().joinToString(", ") { DayOfWeek.of(it).name.take(3).lowercase().replaceFirstChar(Char::uppercase) }
    }
}

object Routines {
    private const val PREFS = "kiki_routines"
    private const val KEY = "routines"
    private const val CHANNEL = "routines"
    const val EXTRA_RUN = "com.heykiki.RUN_ROUTINE"
    private const val ACTION_DUE = "com.heykiki.ROUTINE_DUE"
    private const val ACTION_SKIP = "com.heykiki.ROUTINE_SKIP"

    private val json = Json { ignoreUnknownKeys = true }
    private val _all = MutableStateFlow<List<Routine>>(emptyList())
    val all: StateFlow<List<Routine>> = _all
    private var loaded = false

    // ---------- Store ----------

    fun load(ctx: Context): List<Routine> {
        if (!loaded) {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            _all.value = raw?.let { runCatching { json.decodeFromString<List<Routine>>(it) }.getOrNull() } ?: emptyList()
            loaded = true
        }
        return _all.value
    }

    private fun save(ctx: Context, list: List<Routine>) {
        _all.value = list
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, json.encodeToString(list)).apply()
    }

    fun upsert(ctx: Context, r: Routine) {
        val list = load(ctx).filterNot { it.id == r.id } + r
        save(ctx, list.sortedBy { it.hour * 60 + it.minute })
        scheduleAll(ctx)
    }

    fun delete(ctx: Context, id: String) {
        save(ctx, load(ctx).filterNot { it.id == id })
        cancelNotice(ctx, id)
        scheduleAll(ctx)
    }

    private fun markDone(ctx: Context, id: String) {
        val today = LocalDate.now().toEpochDay()
        save(ctx, load(ctx).map { if (it.id == id) it.copy(lastDay = today) else it })
    }

    // ---------- Due logic ----------

    /** Routines whose time has passed today and haven't run today. */
    fun due(ctx: Context, now: LocalDateTime = LocalDateTime.now()): List<Routine> {
        val today = now.toLocalDate()
        return load(ctx).filter {
            it.enabled && it.runsOn(today.dayOfWeek) && it.lastDay < today.toEpochDay() &&
                (now.hour * 60 + now.minute) >= (it.hour * 60 + it.minute)
        }
    }

    /** Next moment any enabled routine is due, or null. */
    private fun nextTrigger(ctx: Context, now: LocalDateTime = LocalDateTime.now()): LocalDateTime? =
        load(ctx).filter { it.enabled }.mapNotNull { r ->
            (0..7).asSequence().map { now.toLocalDate().plusDays(it.toLong()) }
                .filter { r.runsOn(it.dayOfWeek) }
                .map { it.atTime(r.hour, r.minute) }
                .firstOrNull { it.isAfter(now) }
        }.minOrNull()

    /** One alarm for the next due routine. Inexact, so no special alarm permission is needed. */
    fun scheduleAll(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, 0, Intent(ctx, RoutineReceiver::class.java).setAction(ACTION_DUE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
        val next = nextTrigger(ctx) ?: return
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun phoneInUse(ctx: Context): Boolean {
        val power = ctx.getSystemService(PowerManager::class.java)
        val lock = ctx.getSystemService(KeyguardManager::class.java)
        return power.isInteractive && !lock.isKeyguardLocked
    }

    /**
     * Runs the first due routine now if the phone is in use, otherwise leaves it waiting for unlock.
     * Called by the alarm and by Kiki's accessibility service when the phone is unlocked.
     */
    fun runDueIfPossible(ctx: Context) {
        val r = due(ctx).firstOrNull() ?: return
        if (!phoneInUse(ctx)) {
            notifyWaiting(ctx, r)
            return
        }
        markDone(ctx, r.id)
        cancelNotice(ctx, r.id)
        // Kiki's accessibility service is bound by the system, which lets us open the app from here.
        ctx.startActivity(
            Intent(ctx, MainActivity::class.java)
                .putExtra(EXTRA_RUN, r.task)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    fun skip(ctx: Context, id: String) {
        markDone(ctx, id)
        cancelNotice(ctx, id)
    }

    // ---------- Notifications ----------

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun notifyWaiting(ctx: Context, r: Routine) {
        if (!canNotify(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Routines", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val skip = PendingIntent.getBroadcast(
            ctx, r.id.hashCode(),
            Intent(ctx, RoutineReceiver::class.java).setAction(ACTION_SKIP).putExtra("id", r.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_kiki_foreground)
            .setContentTitle("Kiki will run a routine")
            .setContentText("${r.task} · starts when you unlock")
            .addAction(0, "Skip", skip)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(r.id.hashCode(), n) }
    }

    private fun cancelNotice(ctx: Context, id: String) =
        NotificationManagerCompat.from(ctx).cancel(id.hashCode())

    internal fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SKIP -> intent.getStringExtra("id")?.let { skip(ctx, it) }
            ACTION_DUE -> runDueIfPossible(ctx)
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
        }
        scheduleAll(ctx)
    }
}

/** Alarm, Skip button and reboot all land here. */
class RoutineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Routines.onReceive(context, intent)
}
