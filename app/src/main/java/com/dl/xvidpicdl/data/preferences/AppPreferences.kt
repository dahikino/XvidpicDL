package com.dl.xvidpicdl.data.preferences

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _cookiesPath = MutableStateFlow(prefs.getString(KEY_COOKIES_PATH, null))
    val cookiesPath: StateFlow<String?> = _cookiesPath.asStateFlow()

    fun setCookiesPath(path: String?) {
        prefs.edit().putString(KEY_COOKIES_PATH, path).apply()
        _cookiesPath.value = path
    }

    fun getCookiesPath(): String? = prefs.getString(KEY_COOKIES_PATH, null)

    fun clearCookiesPath() {
        prefs.edit().remove(KEY_COOKIES_PATH).apply()
        _cookiesPath.value = null
    }

    companion object {
        private const val PREFS_NAME = "xvidpicdl_prefs"
        private const val KEY_COOKIES_PATH = "cookies_path"
    }
}
