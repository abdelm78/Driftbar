package fr.driftbar

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.util.Log
import android.widget.Toast
import org.lsposed.hiddenapibypass.HiddenApiBypass

object FreeformLauncher {
    private const val WINDOWING_MODE_FREEFORM = 5

    /** Lance l'appli dans une fenêtre flottante centrée (si le système le permet). */
    fun launchFloating(ctx: Context, pkg: String) {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val dm = ctx.resources.displayMetrics
        val w = (dm.widthPixels * 0.85).toInt()
        val h = (dm.heightPixels * 0.55).toInt()
        val left = (dm.widthPixels - w) / 2
        val top = (dm.heightPixels - h) / 4

        val opts = ActivityOptions.makeBasic()
        opts.setLaunchBounds(Rect(left, top, left + w, top + h))
        try {
            HiddenApiBypass.invoke(
                ActivityOptions::class.java, opts,
                "setLaunchWindowingMode", WINDOWING_MODE_FREEFORM
            )
        } catch (t: Throwable) {
            Log.w("Driftbar", "setLaunchWindowingMode indisponible", t)
        }

        try {
            ctx.startActivity(intent, opts.toBundle())
        } catch (t: Throwable) {
            Log.w("Driftbar", "Lancement flottant refusé, lancement normal", t)
            launchNormal(ctx, pkg)
        }
    }

    /** Lancement plein écran classique. */
    fun launchNormal(ctx: Context, pkg: String) {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(intent)
        } catch (t: Throwable) {
            Toast.makeText(ctx, "Impossible d'ouvrir l'appli", Toast.LENGTH_SHORT).show()
        }
    }
}
