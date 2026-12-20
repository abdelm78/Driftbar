package fr.driftbar

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Tuile des réglages rapides.
 * Barre active → un appui la met en pause.
 * Barre arrêtée (ou tuée par le système) → un appui la relance.
 */
class ToggleTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        if (Prefs.enabled(this) && DriftbarService.running) {
            Prefs.setEnabled(this, false)
            DriftbarService.stop(this)
            refresh()
        } else {
            launchStarter()
            Handler(Looper.getMainLooper()).postDelayed({ refresh() }, 600)
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun launchStarter() {
        val intent = Intent(this, StarterActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(
                this, 1, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val on = Prefs.enabled(this) && DriftbarService.running
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = if (on) "Active" else "Arrêtée"
        }
        tile.updateTile()
    }
}
