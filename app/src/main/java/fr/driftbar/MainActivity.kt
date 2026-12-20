package fr.driftbar

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.Collections

class MainActivity : AppCompatActivity() {


    private lateinit var content: LinearLayout
    private lateinit var statusTitle: TextView
    private lateinit var statusSub: TextView
    private lateinit var enableSwitch: MaterialSwitch
    private lateinit var serviceHelp: LinearLayout
    private lateinit var overlayStatus: TextView
    private lateinit var overlayButton: MaterialButton
    private lateinit var favEmpty: TextView
    private lateinit var appsContainer: LinearLayout
    private lateinit var loadingText: TextView

    private val favs = mutableListOf<String>()
    private val appLabels = mutableMapOf<String, String>()
    private val appIcons = mutableMapOf<String, Drawable>()
    private val checkByPkg = mutableMapOf<String, CheckBox>()
    private val rowByPkg = LinkedHashMap<String, View>()
    private var updatingChecks = false

    private lateinit var favAdapter: FavAdapter
    private lateinit var touchHelper: ItemTouchHelper
    private val colorViews = mutableListOf<Pair<Int, View>>()

    private val barColors = listOf(
        0xFFFFFFFF.toInt(), 0xFF212121.toInt(), 0xFF4FC3F7.toInt(),
        0xFF7C6CF2.toInt(), 0xFF66BB6A.toInt(), 0xFFFFB74D.toInt(), 0xFFEF5350.toInt()
    )

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun attrColor(attr: Int, def: Int) = MaterialColors.getColor(this, attr, def)
    private val colorPrimary get() = attrColor(androidx.appcompat.R.attr.colorPrimary, 0xFF6750A4.toInt())
    private val colorMuted get() = attrColor(com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF777777.toInt())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        favs.addAll(Prefs.favorites(this))

        val scroll = NestedScrollView(this).apply { isFillViewport = true }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(scroll)

        // Le contenu commence sous la barre d'état et s'arrête au-dessus de la barre de navigation
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            content.setPadding(dp(16) + b.left, dp(20) + b.top, dp(16) + b.right, dp(24) + b.bottom)
            insets
        }

        buildHeader()
        buildStatusCard()
        buildPermissionsCard()
        buildHandleCard()
        buildFavoritesCard()
        buildAppsCard()
        loadApps()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    // ---------- Petits outils d'interface ----------

    private fun text(s: String, style: Int, color: Int? = null) = TextView(this).apply {
        text = s
        setTextAppearance(style)
        if (color != null) setTextColor(color)
    }

    private fun card(title: String, subtitle: String? = null): LinearLayout {
        val card = MaterialCardView(this, null, com.google.android.material.R.attr.materialCardViewFilledStyle).apply {
            radius = dp(24).toFloat()
        }
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }
        inner.addView(text(title, com.google.android.material.R.style.TextAppearance_Material3_TitleMedium))
        if (subtitle != null) {
            inner.addView(text(subtitle, com.google.android.material.R.style.TextAppearance_Material3_BodySmall, colorMuted).apply {
                setPadding(0, dp(2), 0, dp(6))
            })
        }
        card.addView(inner)
        content.addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })
        return inner
    }

    private fun switchRow(parent: LinearLayout, label: String, checked: Boolean, onChange: (Boolean) -> Unit) =
        MaterialSwitch(this).apply {
            text = label
            isChecked = checked
            setOnCheckedChangeListener { _, c -> onChange(c) }
            parent.addView(this, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

    private fun sliderRow(parent: LinearLayout, label: String, unit: String, from: Int, to: Int, value: Int, onChange: (Int) -> Unit) {
        val title = text("$label : ${value.coerceIn(from, to)}$unit",
            com.google.android.material.R.style.TextAppearance_Material3_BodyMedium).apply {
            setPadding(0, dp(10), 0, 0)
        }
        parent.addView(title)
        val slider = Slider(this).apply {
            valueFrom = from.toFloat()
            valueTo = to.toFloat()
            stepSize = 1f
            this.value = value.coerceIn(from, to).toFloat()
            addOnChangeListener { _, v, fromUser ->
                title.text = "$label : ${v.toInt()}$unit"
                if (fromUser) onChange(v.toInt())
            }
        }
        parent.addView(slider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun button(label: String, outlined: Boolean, onClick: () -> Unit) =
        (if (outlined) MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
        else MaterialButton(this)).apply {
            text = label
            isAllCaps = false
            setOnClickListener { onClick() }
        }

    // ---------- En-tête ----------

    private fun buildHeader() {
        content.addView(text("Driftbar", com.google.android.material.R.style.TextAppearance_Material3_HeadlineLarge))
        content.addView(text("Tes applis favorites, sur le bord de l'écran",
            com.google.android.material.R.style.TextAppearance_Material3_BodyMedium, colorMuted).apply {
            setPadding(0, dp(2), 0, dp(18))
        })
    }

    // ---------- Carte état (bouton marche/arrêt unique) ----------

    private fun buildStatusCard() {
        val c = card("État")
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        statusTitle = text("", com.google.android.material.R.style.TextAppearance_Material3_TitleLarge)
        statusSub = text("", com.google.android.material.R.style.TextAppearance_Material3_BodySmall, colorMuted)
        texts.addView(statusTitle)
        texts.addView(statusSub)
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        enableSwitch = MaterialSwitch(this)
        row.addView(enableSwitch)
        c.addView(row)

        serviceHelp = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        serviceHelp.addView(text(
            "Si la barre a disparu (après « tout effacer » par exemple), touche cet interrupteur " +
                    "ou la tuile Driftbar dans tes réglages rapides pour la relancer.\n\n" +
                    "Pour ajouter la tuile : ouvre les réglages rapides, touche le crayon ✏️ " +
                    "et fais glisser Driftbar dans tes tuiles.",
            com.google.android.material.R.style.TextAppearance_Material3_BodyMedium))
        c.addView(serviceHelp)
    }

    private fun refreshStatus() {
        val overlay = Settings.canDrawOverlays(this)
        // L'appli est visible : on peut relancer la barre si elle a été tuée
        if (overlay && Prefs.enabled(this) && !DriftbarService.running) {
            DriftbarService.start(this)
        }
        showStatus(overlay)
        // Le service met un court instant à démarrer : on rafraîchit l'affichage juste après
        content.postDelayed({ if (!isFinishing) showStatus(Settings.canDrawOverlays(this)) }, 500)
    }

    private fun showStatus(overlay: Boolean) {
        val enabled = Prefs.enabled(this)
        val running = DriftbarService.running
        enableSwitch.setOnCheckedChangeListener(null)
        enableSwitch.isChecked = enabled && overlay
        enableSwitch.setOnCheckedChangeListener { _, c ->
            if (c && !Settings.canDrawOverlays(this)) {
                enableSwitch.setOnCheckedChangeListener(null)
                enableSwitch.isChecked = false
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                return@setOnCheckedChangeListener
            }
            Prefs.setEnabled(this, c)
            if (c) DriftbarService.start(this) else DriftbarService.stop(this)
            refreshStatus()
        }
        when {
            !overlay -> {
                statusTitle.text = "Autorisation requise"
                statusSub.text = "Autorise l'affichage par-dessus les autres applis"
            }
            enabled && running -> {
                statusTitle.text = "Barre active"
                statusSub.text = "Relance automatique au démarrage du téléphone"
            }
            enabled -> {
                statusTitle.text = "Démarrage…"
                statusSub.text = "La barre se lance"
            }
            else -> {
                statusTitle.text = "Barre en pause"
                statusSub.text = "Réactive-la ici ou depuis la tuile rapide"
            }
        }

        overlayStatus.text = if (overlay) "✓  Affichage par-dessus les autres applis autorisé"
        else "Driftbar a besoin de s'afficher par-dessus les autres applis"
        overlayStatus.setTextColor(if (overlay) colorPrimary else colorMuted)
        overlayButton.visibility = if (overlay) View.GONE else View.VISIBLE
    }

    private fun openAppDetails() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    // ---------- Carte autorisations ----------

    private fun buildPermissionsCard() {
        val c = card("Autorisations")
        overlayStatus = text("", com.google.android.material.R.style.TextAppearance_Material3_BodyMedium).apply {
            setPadding(0, dp(6), 0, dp(4))
        }
        c.addView(overlayStatus)
        overlayButton = button("Autoriser", false) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        c.addView(overlayButton)

        val maker = Build.MANUFACTURER.lowercase()
        if (maker in setOf("xiaomi", "redmi", "poco")) {
            c.addView(text("Sur Xiaomi, autorise aussi « Afficher les fenêtres pop-up en arrière-plan ».",
                com.google.android.material.R.style.TextAppearance_Material3_BodyMedium).apply {
                setPadding(0, dp(12), 0, dp(4))
            })
            c.addView(button("Autorisations Xiaomi", true) { openXiaomiPerms() })
        }
    }

    private fun openXiaomiPerms() {
        val miui = Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
            .putExtra("extra_pkgname", packageName)
        try {
            startActivity(miui)
        } catch (e: Exception) {
            openAppDetails()
        }
    }

    // ---------- Carte poignée ----------

    private fun buildHandleCard() {
        val c = card("Poignée", "Les changements s'appliquent tout de suite")
        switchRow(c, "Sur le bord droit", Prefs.rightSide(this)) { Prefs.setRightSide(this, it) }
        sliderRow(c, "Épaisseur", " dp", 3, 12, Prefs.barWidth(this)) { Prefs.setBarWidth(this, it) }
        sliderRow(c, "Hauteur", " dp", 40, 220, Prefs.barHeight(this)) { Prefs.setBarHeight(this, it) }
        sliderRow(c, "Opacité", " %", 10, 100, Prefs.barAlpha(this)) { Prefs.setBarAlpha(this, it) }

        c.addView(text("Couleur", com.google.android.material.R.style.TextAppearance_Material3_BodyMedium).apply {
            setPadding(0, dp(10), 0, dp(8))
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (col in barColors) {
            val v = View(this).apply {
                setOnClickListener {
                    Prefs.setBarColor(this@MainActivity, col)
                    refreshColorDots()
                }
            }
            colorViews.add(col to v)
            row.addView(v, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) })
        }
        c.addView(row)
        refreshColorDots()

        c.addView(View(this), LinearLayout.LayoutParams(1, dp(10)))
        switchRow(c, "Masquer en plein écran (vidéos, jeux)", Prefs.hideFullscreen(this)) { Prefs.setHideFullscreen(this, it) }
        switchRow(c, "Masquer quand le clavier est ouvert", Prefs.hideKeyboard(this)) { Prefs.setHideKeyboard(this, it) }
    }

    private fun refreshColorDots() {
        val current = Prefs.barColor(this)
        for ((col, v) in colorViews) {
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(col)
                if (col == current) setStroke(dp(3), colorPrimary) else setStroke(dp(1), 0x44888888)
            }
        }
    }

    // ---------- Carte favoris (réordonnables) ----------

    private fun buildFavoritesCard() {
        val c = card("Favoris", "Maintiens ☰ et fais glisser pour changer l'ordre")
        favEmpty = text("Aucun favori pour l'instant : coche des applis ci-dessous.",
            com.google.android.material.R.style.TextAppearance_Material3_BodyMedium, colorMuted).apply {
            setPadding(0, dp(8), 0, dp(4))
        }
        c.addView(favEmpty)

        val rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            isNestedScrollingEnabled = false
        }
        favAdapter = FavAdapter()
        rv.adapter = favAdapter
        touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0
        ) {
            override fun onMove(r: RecyclerView, a: RecyclerView.ViewHolder, b: RecyclerView.ViewHolder): Boolean {
                val from = a.bindingAdapterPosition
                val to = b.bindingAdapterPosition
                if (from < 0 || to < 0) return false
                Collections.swap(favs, from, to)
                favAdapter.notifyItemMoved(from, to)
                return true
            }

            override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {}

            override fun clearView(r: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(r, vh)
                vh.itemView.alpha = 1f
                saveFavs()
            }

            override fun onSelectedChanged(vh: RecyclerView.ViewHolder?, state: Int) {
                super.onSelectedChanged(vh, state)
                if (state == ItemTouchHelper.ACTION_STATE_DRAG) vh?.itemView?.alpha = 0.7f
            }
        })
        touchHelper.attachToRecyclerView(rv)
        c.addView(rv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        updateFavEmpty()
    }

    private fun saveFavs() = Prefs.setFavorites(this, favs)

    private fun updateFavEmpty() {
        favEmpty.visibility = if (favs.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun addFav(pkg: String) {
        if (pkg in favs) return
        favs.add(pkg)
        favAdapter.notifyItemInserted(favs.size - 1)
        saveFavs(); updateFavEmpty()
    }

    private fun removeFav(pkg: String) {
        val i = favs.indexOf(pkg)
        if (i < 0) return
        favs.removeAt(i)
        favAdapter.notifyItemRemoved(i)
        saveFavs(); updateFavEmpty()
        updatingChecks = true
        checkByPkg[pkg]?.isChecked = false
        updatingChecks = false
    }

    private inner class FavHolder(
        root: LinearLayout,
        val drag: TextView,
        val icon: ImageView,
        val label: TextView,
        val remove: TextView
    ) : RecyclerView.ViewHolder(root)

    private inner class FavAdapter : RecyclerView.Adapter<FavHolder>() {
        override fun getItemCount() = favs.size

        @SuppressLint("ClickableViewAccessibility")
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FavHolder {
            val root = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
                layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val drag = TextView(this@MainActivity).apply {
                text = "☰"
                textSize = 20f
                setTextColor(colorMuted)
                gravity = Gravity.CENTER
            }
            val icon = ImageView(this@MainActivity)
            val label = text("", com.google.android.material.R.style.TextAppearance_Material3_BodyLarge).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(12), 0, dp(8), 0)
            }
            val remove = TextView(this@MainActivity).apply {
                text = "✕"
                textSize = 18f
                setTextColor(colorMuted)
                gravity = Gravity.CENTER
            }
            root.addView(drag, LinearLayout.LayoutParams(dp(36), dp(44)))
            root.addView(icon, LinearLayout.LayoutParams(dp(36), dp(36)))
            root.addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            root.addView(remove, LinearLayout.LayoutParams(dp(40), dp(44)))
            val h = FavHolder(root, drag, icon, label, remove)
            drag.setOnTouchListener { _, e ->
                if (e.actionMasked == MotionEvent.ACTION_DOWN) touchHelper.startDrag(h)
                false
            }
            remove.setOnClickListener {
                val pos = h.bindingAdapterPosition
                if (pos >= 0) removeFav(favs[pos])
            }
            return h
        }

        override fun onBindViewHolder(h: FavHolder, position: Int) {
            val pkg = favs[position]
            h.label.text = appLabels[pkg] ?: pkg
            h.icon.setImageDrawable(appIcons[pkg])
        }
    }

    // ---------- Carte toutes les applis (avec recherche) ----------

    private fun buildAppsCard() {
        val c = card("Toutes les applis", "Coche celles à mettre dans la barre")
        val til = TextInputLayout(this).apply {
            hint = "Rechercher une appli"
            setPadding(0, dp(6), 0, dp(6))
        }
        val edit = TextInputEditText(til.context).apply { maxLines = 1; isSingleLine = true }
        til.addView(edit)
        c.addView(til, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        edit.doAfterTextChanged { filterApps(it?.toString() ?: "") }

        loadingText = text("Chargement des applis…",
            com.google.android.material.R.style.TextAppearance_Material3_BodyMedium, colorMuted).apply {
            setPadding(0, dp(8), 0, dp(8))
        }
        c.addView(loadingText)
        appsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(appsContainer)
    }

    private fun filterApps(q: String) {
        val query = q.trim().lowercase()
        for ((pkg, row) in rowByPkg) {
            val label = (appLabels[pkg] ?: pkg).lowercase()
            row.visibility = if (query.isEmpty() || label.contains(query) || pkg.contains(query)) View.VISIBLE else View.GONE
        }
    }

    private fun loadApps() {
        Thread {
            val pm = packageManager
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(i, 0)
                .map { Triple(it.activityInfo.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm)) }
                .distinctBy { it.first }
                .filter { it.first != packageName }
                .sortedBy { it.second.lowercase() }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                for ((p, l, ic) in apps) {
                    appLabels[p] = l
                    appIcons[p] = ic
                }
                loadingText.visibility = View.GONE
                for ((p, l, ic) in apps) {
                    val row = appRow(p, l, ic)
                    rowByPkg[p] = row
                    appsContainer.addView(row)
                }
                favAdapter.notifyDataSetChanged()
            }
        }.start()
    }

    private fun appRow(pkg: String, label: String, icon: Drawable): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        r.addView(ImageView(this).apply { setImageDrawable(icon) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        val cb = CheckBox(this).apply {
            text = label
            isChecked = pkg in favs
            setPadding(dp(8), 0, 0, 0)
            setOnCheckedChangeListener { _, checked ->
                if (updatingChecks) return@setOnCheckedChangeListener
                if (checked) addFav(pkg) else removeFav(pkg)
            }
        }
        checkByPkg[pkg] = cb
        r.addView(cb, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        r.setOnClickListener { cb.toggle() }
        return r
    }
}
