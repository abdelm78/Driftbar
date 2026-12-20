package fr.driftbar

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/**
 * Écran invisible ouvert par la tuile : Android n'autorise le démarrage de la barre
 * que depuis un écran visible. Il démarre la barre puis se ferme aussitôt.
 */
class StarterActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.provider.Settings.canDrawOverlays(this)) {
            Prefs.setEnabled(this, true)
            DriftbarService.start(this)
        } else {
            Toast.makeText(this, "Ouvre Driftbar pour autoriser l'affichage par-dessus les autres applis", Toast.LENGTH_LONG).show()
        }
        finish()
        overridePendingTransition(0, 0)
    }
}
