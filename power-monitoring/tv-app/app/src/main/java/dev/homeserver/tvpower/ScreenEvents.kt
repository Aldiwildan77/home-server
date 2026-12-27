package dev.homeserver.tvpower

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import android.os.Process

const val HISTORY = 7 * 24 * 60 * MINUTE

fun hasUsageAccess(context: Context): Boolean =
    context.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName,
    ) == AppOpsManager.MODE_ALLOWED

fun isScreenOn(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java).isInteractive

fun readScreenEvents(context: Context, now: Long): List<ScreenEvent> {
    val usage = context.getSystemService(UsageStatsManager::class.java).queryEvents(now - HISTORY, now)
    val found = mutableListOf<ScreenEvent>()
    val event = UsageEvents.Event()
    while (usage.getNextEvent(event)) {
        when (event.eventType) {
            UsageEvents.Event.SCREEN_INTERACTIVE -> found += ScreenEvent(event.timeStamp, true)
            UsageEvents.Event.SCREEN_NON_INTERACTIVE,
            UsageEvents.Event.DEVICE_SHUTDOWN -> found += ScreenEvent(event.timeStamp, false)
        }
    }
    return found
}
