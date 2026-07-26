package com.oridex.agent.data

import android.content.Context
import androidx.core.content.edit
import com.oridex.agent.BuildConfig

class AppPreferences(context: Context) {
    private val preferences = context.getSharedPreferences(
        "oridex_agent_preferences",
        Context.MODE_PRIVATE,
    )

    var serverUrl: String
        get() = preferences.getString(KEY_SERVER_URL, null)
            ?: if (BuildConfig.DEBUG) "http://10.0.2.2:8787" else ""
        set(value) {
            preferences.edit { putString(KEY_SERVER_URL, value) }
        }

    var serverToken: String
        get() = preferences.getString(KEY_SERVER_TOKEN, "").orEmpty()
        set(value) {
            preferences.edit { putString(KEY_SERVER_TOKEN, value) }
        }

    private companion object {
        const val KEY_SERVER_URL = "server_url"
        const val KEY_SERVER_TOKEN = "server_token"
    }
}
