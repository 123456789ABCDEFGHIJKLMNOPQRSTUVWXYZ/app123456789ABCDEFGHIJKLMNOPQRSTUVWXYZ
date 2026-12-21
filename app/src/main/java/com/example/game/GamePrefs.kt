package com.example.game

import android.content.Context
import android.content.SharedPreferences

/**
 * Lightweight persistent storage for best score, total flights, bird skin, sky mode, and audio mute.
 */
class GamePrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var bestScore: Int
        get() = prefs.getInt(KEY_BEST_SCORE, 0)
        set(value) = prefs.edit().putInt(KEY_BEST_SCORE, value).apply()

    var totalRuns: Int
        get() = prefs.getInt(KEY_TOTAL_RUNS, 0)
        set(value) = prefs.edit().putInt(KEY_TOTAL_RUNS, value).apply()

    var selectedSkin: BirdSkin
        get() = BirdSkin.fromId(prefs.getString(KEY_SKIN, BirdSkin.CLASSIC.id))
        set(value) = prefs.edit().putString(KEY_SKIN, value.id).apply()

    var skyMode: SkyMode
        get() = SkyMode.fromId(prefs.getString(KEY_SKY_MODE, SkyMode.AUTO.id))
        set(value) = prefs.edit().putString(KEY_SKY_MODE, value.id).apply()

    var isMuted: Boolean
        get() = prefs.getBoolean(KEY_MUTED, false)
        set(value) = prefs.edit().putBoolean(KEY_MUTED, value).apply()

    companion object {
        private const val PREFS_NAME = "pixel_flap_prefs"
        private const val KEY_BEST_SCORE = "best_score"
        private const val KEY_TOTAL_RUNS = "total_runs"
        private const val KEY_SKIN = "selected_skin"
        private const val KEY_SKY_MODE = "sky_mode"
        private const val KEY_MUTED = "is_muted"
    }
}
