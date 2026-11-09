package com.freedomfighter.readersmindful

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.freedomfighter.readersmindful.data.Alarms

/**
 * Fired by AlarmManager at the exact instant of a bowl. Its only job is to hand
 * straight over to the foreground [BellService], which rings and re-arms.
 * Starting a foreground service from an exact-alarm broadcast is explicitly
 * allowed by the OS even while the device is idle, so this is reliable.
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            // One-shot exact alarm set by BootReceiver on Android 15+ (see there).
            Alarms.RESUME -> BellService.send(context, BellService.ACTION_RESUME)
            Alarms.RING_INTERVAL -> BellService.send(context, BellService.ACTION_RING_INTERVAL)
            Alarms.RING_PERIOD -> BellService.send(context, BellService.ACTION_RING_PERIOD)
            Alarms.RING_SCHEDULED -> {
                val id = intent.data?.lastPathSegment?.toIntOrNull() ?: return
                BellService.send(context, BellService.ACTION_RING_SCHEDULED, id)
                // This bell is now in the past: re-arm so it rolls to tomorrow.
                Alarms.rescheduleAll(context)
            }
        }
    }
}

/**
 * AlarmManager alarms do not survive a reboot, a time change or an app update.
 * Re-arm everything from storage so a running reminder or period carries on and
 * the scheduled bowls keep ringing.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Alarms.rearmAll(context)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED ->
                if (com.freedomfighter.readersmindful.data.Session.anyRunning(context)) {
                    // The bowls are armed again above; the service only brings the notification
                    // back. Android 15+ refuses a mediaPlayback foreground service started straight
                    // from a boot broadcast, so there an exact alarm brings it back a minute later,
                    // which is an allowed path.
                    if (android.os.Build.VERSION.SDK_INT >= 35) Alarms.resumeLater(context)
                    else BellService.send(context, BellService.ACTION_RESUME)
                }
            // A time or timezone change only moves the bowls; starting a service from those
            // broadcasts is not allowed in the background.
        }
        com.freedomfighter.readersmindful.widget.MindfulWidgets.refresh(context)
    }
}
