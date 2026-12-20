package fr.driftbar

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    const val FAVS = "favs"
    const val RIGHT = "right"
    const val Y = "y"
    const val ENABLED = "enabled"
    const val BAR_W = "bar_w"
    const val BAR_H = "bar_h"
    const val BAR_ALPHA = "bar_alpha"
    const val BAR_COLOR = "bar_color"
    const val HIDE_FULL = "hide_full"
    const val HIDE_KB = "hide_kb"

    fun get(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences("driftbar", Context.MODE_PRIVATE)

    fun favorites(ctx: Context): List<String> =
        (get(ctx).getString(FAVS, "") ?: "").split(",").filter { it.isNotBlank() }

    fun setFavorites(ctx: Context, list: List<String>) =
        get(ctx).edit().putString(FAVS, list.joinToString(",")).apply()

    fun rightSide(ctx: Context) = get(ctx).getBoolean(RIGHT, true)
    fun setRightSide(ctx: Context, v: Boolean) = get(ctx).edit().putBoolean(RIGHT, v).apply()

    fun handleY(ctx: Context) = get(ctx).getInt(Y, 500)
    fun setHandleY(ctx: Context, v: Int) = get(ctx).edit().putInt(Y, v).apply()

    fun enabled(ctx: Context) = get(ctx).getBoolean(ENABLED, true)
    fun setEnabled(ctx: Context, v: Boolean) = get(ctx).edit().putBoolean(ENABLED, v).apply()

    /** Épaisseur de la poignée en dp (3 à 12). */
    fun barWidth(ctx: Context) = get(ctx).getInt(BAR_W, 5)
    fun setBarWidth(ctx: Context, v: Int) = get(ctx).edit().putInt(BAR_W, v).apply()

    /** Hauteur de la poignée en dp (40 à 220). */
    fun barHeight(ctx: Context) = get(ctx).getInt(BAR_H, 90)
    fun setBarHeight(ctx: Context, v: Int) = get(ctx).edit().putInt(BAR_H, v).apply()

    /** Opacité en % (10 à 100). */
    fun barAlpha(ctx: Context) = get(ctx).getInt(BAR_ALPHA, 70)
    fun setBarAlpha(ctx: Context, v: Int) = get(ctx).edit().putInt(BAR_ALPHA, v).apply()

    fun barColor(ctx: Context) = get(ctx).getInt(BAR_COLOR, 0xFFFFFFFF.toInt())
    fun setBarColor(ctx: Context, v: Int) = get(ctx).edit().putInt(BAR_COLOR, v).apply()

    fun hideFullscreen(ctx: Context) = get(ctx).getBoolean(HIDE_FULL, false)
    fun setHideFullscreen(ctx: Context, v: Boolean) = get(ctx).edit().putBoolean(HIDE_FULL, v).apply()

    fun hideKeyboard(ctx: Context) = get(ctx).getBoolean(HIDE_KB, false)
    fun setHideKeyboard(ctx: Context, v: Boolean) = get(ctx).edit().putBoolean(HIDE_KB, v).apply()
}
