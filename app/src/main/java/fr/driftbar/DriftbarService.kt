package fr.driftbar

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.min

/**
 * Service au premier plan qui affiche la poignée et la colonne d'applis.
 * Relancé au démarrage du téléphone (BootReceiver) ou via la tuile rapide.
 */
class DriftbarService : Service() {

    companion object {
        /** Vrai tant que la barre tourne (faux si Android a tué l'appli). */
        @Volatile var running = false

        /** Démarre la barre (à appeler depuis une activité visible ou au démarrage). */
        fun start(ctx: Context) {
            if (!Settings.canDrawOverlays(ctx)) return
            ctx.startForegroundService(Intent(ctx, DriftbarService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, DriftbarService::class.java))
        }
    }

    private var wm: WindowManager? = null
    private var handle: FrameLayout? = null
    private var panel: View? = null
    private var handleParams: WindowManager.LayoutParams? = null

    // État utilisé pour masquer la poignée automatiquement
    private var statusHiddenByInsets = false
    private var imeByInsets = false
    private var hidden = false

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            Prefs.FAVS -> closePanel()
            Prefs.Y -> Unit
            Prefs.ENABLED -> if (!Prefs.enabled(this)) stopSelf()
            Prefs.HIDE_FULL, Prefs.HIDE_KB -> updateHidden()
            else -> if (Prefs.enabled(this)) {
                closePanel()
                buildHandle()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startAsForeground()
        Prefs.get(this).registerOnSharedPreferenceChangeListener(prefListener)
        if (Prefs.enabled(this)) buildHandle() else stopSelf()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (handle == null && Prefs.enabled(this)) buildHandle()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        cleanup()
        super.onDestroy()
    }

    private fun startAsForeground() {
        val ch = "driftbar"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(ch, "Barre Driftbar", NotificationManager.IMPORTANCE_MIN)
        )
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n: Notification = Notification.Builder(this, ch)
            .setContentTitle("Driftbar est active")
            .setSmallIcon(R.drawable.ic_tile)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun cleanup() {
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(prefListener)
        closePanel()
        removeHandle()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    // ---------- Poignée sur le bord ----------

    private fun removeHandle() {
        handle?.let { h -> try { wm?.removeView(h) } catch (_: Exception) {} }
        handle = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildHandle() {
        val w = wm ?: return
        removeHandle()
        hidden = false

        val right = Prefs.rightSide(this)
        val side = if (right) Gravity.END else Gravity.START
        val bw = dp(Prefs.barWidth(this))
        val bh = dp(Prefs.barHeight(this))
        val alpha = (Prefs.barAlpha(this).coerceIn(10, 100) * 255) / 100
        val color = (Prefs.barColor(this) and 0x00FFFFFF) or (alpha shl 24)

        val container = FrameLayout(this)
        val bar = View(this).apply {
            background = GradientDrawable().apply {
                setColor(color)
                cornerRadius = bw / 2f
            }
        }
        container.addView(bar, FrameLayout.LayoutParams(bw, bh, side or Gravity.CENTER_VERTICAL))

        val params = WindowManager.LayoutParams(
            bw + dp(16), bh + dp(20),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = side or Gravity.TOP
            x = 0
            y = Prefs.handleY(this@DriftbarService)
        }
        handleParams = params

        container.setOnTouchListener(HandleTouch(right))
        container.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                statusHiddenByInsets = !insets.isVisible(WindowInsets.Type.statusBars())
                imeByInsets = insets.isVisible(WindowInsets.Type.ime())
                v.post { updateHidden() }
            }
            insets
        }

        try {
            w.addView(container, params)
            handle = container
        } catch (_: Exception) {
            handle = null
        }
    }

    /** Masque la poignée en plein écran ou quand le clavier est ouvert (selon les réglages). */
    private fun updateHidden() {
        val h = handle ?: return
        val params = handleParams ?: return
        val fullscreen = statusHiddenByInsets
        val keyboard = imeByInsets
        val hide = (Prefs.hideFullscreen(this) && fullscreen) ||
                (Prefs.hideKeyboard(this) && keyboard)
        if (hide == hidden) return
        hidden = hide
        if (hide) closePanel()
        h.alpha = if (hide) 0f else 1f
        params.flags = if (hide) {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        }
        try { wm?.updateViewLayout(h, params) } catch (_: Exception) {}
    }

    /** Glisser vers l'intérieur ou appuyer = ouvrir ; appui long puis glisser = déplacer. */
    private inner class HandleTouch(private val right: Boolean) : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startY = 0
        private var moveMode = false
        private var consumed = false
        private val longPress = Runnable {
            moveMode = true
            handle?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            val params = handleParams ?: return false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startY = params.y
                    moveMode = false; consumed = false
                    v.postDelayed(longPress, 400)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (moveMode) {
                        params.y = (startY + dy).toInt().coerceAtLeast(0)
                        try { wm?.updateViewLayout(v, params) } catch (_: Exception) {}
                    } else if (abs(dx) > dp(8) || abs(dy) > dp(8)) {
                        v.removeCallbacks(longPress)
                        val inward = if (right) -dx else dx
                        if (!consumed && inward > dp(20)) {
                            consumed = true
                            openPanel()
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.removeCallbacks(longPress)
                    if (moveMode) {
                        Prefs.setHandleY(this@DriftbarService, params.y)
                    } else if (!consumed &&
                        abs(e.rawX - downX) < dp(8) && abs(e.rawY - downY) < dp(8)
                    ) {
                        if (panel == null) openPanel() else closePanel()
                    }
                }
            }
            return true
        }
    }

    // ---------- Colonne d'applis ----------

    @SuppressLint("ClickableViewAccessibility")
    private fun openPanel() {
        val w = wm ?: return
        if (panel != null || hidden) return
        val right = Prefs.rightSide(this)
        val favs = Prefs.favorites(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }
        val iconSize = dp(56)
        var count = 0

        for (pkg in favs) {
            val icon = try { packageManager.getApplicationIcon(pkg) } catch (_: Exception) { null } ?: continue
            val iv = ImageView(this).apply {
                setImageDrawable(icon)
                setPadding(dp(6), dp(6), dp(6), dp(6))
                setOnClickListener {
                    closePanel()
                    FreeformLauncher.launchFloating(this@DriftbarService, pkg)
                }
                setOnLongClickListener {
                    closePanel()
                    FreeformLauncher.launchNormal(this@DriftbarService, pkg)
                    true
                }
            }
            col.addView(iv, LinearLayout.LayoutParams(iconSize, iconSize))
            count++
        }

        if (count == 0) {
            col.addView(TextView(this).apply {
                text = "Ajoute des\napplis dans\nDriftbar"
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 11f
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(6))
            })
        }

        // Séparateur + bouton réglages
        col.addView(View(this).apply { setBackgroundColor(0x33FFFFFF) },
            LinearLayout.LayoutParams(dp(28), dp(1)).apply { topMargin = dp(6); bottomMargin = dp(2) })
        val gear = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_preferences)
            setColorFilter(0xFFDDDDDD.toInt())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setOnClickListener {
                closePanel()
                startActivity(Intent(this@DriftbarService, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        col.addView(gear, LinearLayout.LayoutParams(iconSize, iconSize))
        count++

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(col)
            background = GradientDrawable().apply {
                setColor(0xF01C1B1F.toInt())
                cornerRadius = dp(28).toFloat()
            }
            setOnTouchListener { _, ev ->
                if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) closePanel()
                false
            }
        }

        val maxH = (resources.displayMetrics.heightPixels * 0.7).toInt()
        val h = min(count * iconSize + dp(32), maxH)
        val params = WindowManager.LayoutParams(
            dp(72), h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (right) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
            x = dp(8)
        }

        scroll.translationX = if (right) dp(90).toFloat() else -dp(90).toFloat()
        scroll.alpha = 0f
        try {
            w.addView(scroll, params)
        } catch (_: Exception) {
            return
        }
        scroll.animate().translationX(0f).alpha(1f).setDuration(180).start()
        panel = scroll
    }

    private fun closePanel() {
        panel?.let { p -> try { wm?.removeView(p) } catch (_: Exception) {} }
        panel = null
    }
}
