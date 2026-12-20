package fr.driftbar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Relance la barre au démarrage du téléphone (si elle était activée). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && Prefs.enabled(ctx)) {
            try { DriftbarService.start(ctx) } catch (_: Exception) {}
        }
    }
}
