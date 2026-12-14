package com.thousandlabs.allblue.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Les quatre icônes de l'appli. */
enum class AppIcon(val alias: String, val label: String, val moment: String) {
    A("IconeA", "Poisson des 4 mers", "Nuit"),
    B("IconeB", "Bouteille à la mer", "Matin"),
    C("IconeC", "Barre du navire", "Après-midi"),
    D("IconeD", "Cap sur l'horizon", "Soir")
}

/**
 * Change l'icône de l'appli selon le moment de la journée (ou garde l'icône choisie).
 * Le changement n'a lieu que lorsque l'appli n'est pas à l'écran, pour ne jamais la fermer en cours d'utilisation.
 */
object IconSwitcher {
    private const val KEY = "icon_mode" // -1 : changeante, sinon index de l'icône fixe
    @Volatile var appVisible = false

    fun mode(): Int = Prefs.getInt(KEY, -1)
    fun setMode(m: Int) = Prefs.putInt(KEY, m)

    fun forHour(hour: Int): AppIcon = when (hour) {
        in 6..11 -> AppIcon.B
        in 12..17 -> AppIcon.C
        in 18..20 -> AppIcon.D
        else -> AppIcon.A
    }

    fun wanted(): AppIcon {
        val m = mode()
        return if (m in AppIcon.entries.indices) AppIcon.entries[m] else forHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    }

    fun current(context: Context): AppIcon? = AppIcon.entries.firstOrNull { isEnabled(context, it) }

    private fun component(context: Context, icon: AppIcon) = ComponentName(context.packageName, "${context.packageName}.${icon.alias}")

    private fun isEnabled(context: Context, icon: AppIcon): Boolean {
        val state = context.packageManager.getComponentEnabledSetting(component(context, icon))
        return when (state) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            else -> icon == AppIcon.C // état d'origine déclaré dans le manifeste
        }
    }

    /** Applique l'icône voulue si elle a changé (jamais quand l'appli est à l'écran). */
    fun apply(context: Context) {
        if (appVisible) return
        val target = wanted()
        if (current(context) == target) return
        runCatching {
            val pm = context.packageManager
            // on active d'abord la nouvelle, pour que l'appli reste toujours visible dans le tiroir
            pm.setComponentEnabledSetting(component(context, target), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            AppIcon.entries.filter { it != target }.forEach {
                pm.setComponentEnabledSetting(component(context, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }

    /** Heure exacte du prochain changement de tranche (6 h, 12 h, 18 h, 21 h). */
    private fun nextSlotAt(): Long {
        val c = Calendar.getInstance()
        val h = c.get(Calendar.HOUR_OF_DAY)
        val next = listOf(6, 12, 18, 21).firstOrNull { it > h } ?: 30 // 30 = 6 h le lendemain
        c.add(Calendar.HOUR_OF_DAY, next - h)
        c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 5); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    /**
     * Trois filets de sécurité pour que l'icône change toute seule :
     * 1. un réveil Android à l'heure pile de chaque tranche (il passe même en mode économie) ;
     * 2. une vérification toutes les 15 minutes en secours ;
     * 3. un contrôle à chaque extinction de l'écran.
     * Le réveil est reprogrammé après un redémarrage, une mise à jour ou un changement d'heure.
     */
    fun schedule(context: Context) {
        val app = context.applicationContext
        val wm = WorkManager.getInstance(app)
        wm.enqueueUniquePeriodicWork("icone", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<IconWorker>(15, TimeUnit.MINUTES).build())
        scheduleNextSlot(app)
        listenScreenOff(app)
    }

    fun scheduleNextSlot(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, 7501, Intent(context, IconReceiver::class.java).setAction(IconReceiver.ACTION_SLOT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val at = nextSlotAt()
        runCatching {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }.onFailure { runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) } }
    }

    private var screenReceiver: BroadcastReceiver? = null

    private fun listenScreenOff(context: Context) {
        if (screenReceiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { runCatching { apply(c.applicationContext) } }
        }
        runCatching {
            androidx.core.content.ContextCompat.registerReceiver(
                context, r, IntentFilter(Intent.ACTION_SCREEN_OFF), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenReceiver = r
        }
    }
}

class IconWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        IconSwitcher.apply(applicationContext)
        // le réveil de la prochaine tranche est reposé à chaque passage (s'il a été annulé par le téléphone)
        runCatching { IconSwitcher.scheduleNextSlot(applicationContext) }
        return Result.success()
    }
}

/** Réveil de tranche horaire, redémarrage du téléphone, mise à jour d'All Blue, changement d'heure. */
class IconReceiver : BroadcastReceiver() {
    companion object { const val ACTION_SLOT = "com.thousandlabs.allblue.ICONE_TRANCHE" }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SLOT, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, "android.intent.action.QUICKBOOT_POWERON" -> {
                runCatching { IconSwitcher.apply(context.applicationContext) }
                runCatching { IconSwitcher.schedule(context.applicationContext) }
            }
        }
    }
}
