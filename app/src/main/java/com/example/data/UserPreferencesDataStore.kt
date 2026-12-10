package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.PingTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pinghandle_prefs")

data class UserPrefsSnapshot(
    val language: AppLanguage = AppLanguage.EN,
    val theme: PingTheme = PingTheme.CYAN,
    val soundEnabled: Boolean = true,
    val localAvatarsByUid: Map<String, String> = emptyMap()
)

class UserPreferencesDataStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        fun avatarForUid(uid: String) = stringPreferencesKey("local_avatar_$uid")
    }

    val prefsFlow: Flow<UserPrefsSnapshot> = context.dataStore.data.map { prefs ->
        val avatarMap = prefs.asMap()
            .entries
            .mapNotNull { (key, value) ->
                val name = key.name
                val path = value as? String
                if (name.startsWith("local_avatar_") && !path.isNullOrBlank()) {
                    name.removePrefix("local_avatar_") to path
                } else {
                    null
                }
            }
            .toMap()

        UserPrefsSnapshot(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            theme = PingTheme.fromKey(prefs[Keys.THEME]),
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            localAvatarsByUid = avatarMap
        )
    }

    suspend fun setLocalAvatarPath(uid: String, path: String?) {
        context.dataStore.edit { prefs ->
            val key = Keys.avatarForUid(uid)
            if (path.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                prefs[key] = path
            }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setTheme(theme: PingTheme) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME] = theme.key
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }
}
