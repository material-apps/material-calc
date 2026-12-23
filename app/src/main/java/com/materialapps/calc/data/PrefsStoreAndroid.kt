package com.materialapps.calc.data

import android.content.Context

/** Android SharedPreferences-backed [PrefsStore] for `material_calc_prefs` (spec §10). */
class SharedPrefsStore(context: Context) : PrefsStore {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = try {
        prefs.getString(key, null)
    } catch (e: ClassCastException) {
        null
    }

    override fun getInt(key: String): Int? = try {
        if (prefs.contains(key)) prefs.getInt(key, 0) else null
    } catch (e: ClassCastException) {
        null
    }

    override fun getBoolean(key: String): Boolean? = try {
        if (prefs.contains(key)) prefs.getBoolean(key, false) else null
    } catch (e: ClassCastException) {
        null
    }

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    companion object {
        const val PREFS_NAME = "material_calc_prefs"
    }
}
