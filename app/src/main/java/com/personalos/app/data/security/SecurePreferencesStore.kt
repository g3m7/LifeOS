package com.personalos.app.data.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.personalOsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "personal_os_prefs"
)

data class UserSettingsState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val currencyCode: String = "EGP",
    val githubGistId: String = "",
    val hasGithubToken: Boolean = false
)

class SecurePreferencesStore(
    private val context: Context,
    private val keystoreCrypto: KeystoreCryptoManager = KeystoreCryptoManager()
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val CURRENCY = stringPreferencesKey("currency_code")
        val GITHUB_GIST_ID = stringPreferencesKey("github_gist_id")
        val ENCRYPTED_GITHUB_TOKEN = stringPreferencesKey("enc_github_pat")
    }

    val settingsFlow: Flow<UserSettingsState> = context.personalOsDataStore.data.map { prefs ->
        UserSettingsState(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.SYSTEM,
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            currencyCode = prefs[Keys.CURRENCY] ?: "EGP",
            githubGistId = prefs[Keys.GITHUB_GIST_ID] ?: "",
            hasGithubToken = !prefs[Keys.ENCRYPTED_GITHUB_TOKEN].isNullOrBlank()
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.personalOsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.personalOsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setCurrencyCode(code: String) {
        context.personalOsDataStore.edit { it[Keys.CURRENCY] = code.trim().uppercase() }
    }

    suspend fun setGithubGistId(gistId: String) {
        context.personalOsDataStore.edit { it[Keys.GITHUB_GIST_ID] = gistId.trim() }
    }

    /**
     * Encrypts token via Android Keystore before saving to DataStore. Never exported to backups.
     */
    suspend fun saveGithubToken(plainToken: String?) {
        context.personalOsDataStore.edit { prefs ->
            if (plainToken.isNullOrBlank()) {
                prefs.remove(Keys.ENCRYPTED_GITHUB_TOKEN)
            } else {
                prefs[Keys.ENCRYPTED_GITHUB_TOKEN] = keystoreCrypto.encryptToEncodedString(plainToken.trim())
            }
        }
    }

    suspend fun readGithubToken(): String? {
        val encrypted = context.personalOsDataStore.data.first()[Keys.ENCRYPTED_GITHUB_TOKEN] ?: return null
        return keystoreCrypto.decryptFromEncodedString(encrypted)
    }
}