package com.personalos.app.data.security

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val Context.personalOsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "personal_os_prefs"
)

/**
 * 12 ثيماً متكاملاً للبطاقات والصفحات والعناصر الفردية
 */
enum class CardThemePreset(
    val id: String,
    val labelEn: String,
    val labelAr: String,
    val lightStartHex: Long,
    val lightEndHex: Long,
    val lightBorderHex: Long,
    val darkStartHex: Long,
    val darkEndHex: Long,
    val darkBorderHex: Long
) {
    DEFAULT("default", "Default", "افتراضي", 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000),
    OCEAN("ocean", "Ocean Breeze", "نسيم المحيط", 0xFFE3F2FD, 0xFFF3F9FF, 0xFF90CAF9, 0xFF102A43, 0xFF16324F, 0xFF2B5B84),
    EMERALD("emerald", "Emerald Mint", "زمردي", 0xFFE8F5E9, 0xFFF4FBF5, 0xFFA5D6A7, 0xFF0F2E22, 0xFF173D2E, 0xFF2E6F54),
    AMBER("amber", "Warm Amber", "كهرماني", 0xFFFFF8E1, 0xFFFFFDF5, 0xFFFFE082, 0xFF33260D, 0xFF423212, 0xFF7A5C1E),
    ROSE("rose", "Soft Rose", "وردي ناعم", 0xFFFCE4EC, 0xFFFFF5F8, 0xFFF48FB1, 0xFF361422, 0xFF471C2E, 0xFF823454),
    LAVENDER("lavender", "Lavender Mist", "لافندر", 0xFFF3E5F5, 0xFFFAF4FC, 0xFFCE93D8, 0xFF281736, 0xFF362047, 0xFF663D85),
    SLATE("slate", "Graphite Slate", "رمادي أردوازي", 0xFFECEFF1, 0xFFF7F9FA, 0xFFB0BEC5, 0xFF1C2329, 0xFF263038, 0xFF4A5A66),
    SUNSET("sunset", "Coral Sunset", "غروب مرجاني", 0xFFFBE9E7, 0xFFFFF6F5, 0xFFFFAB91, 0xFF381A14, 0xFF4A231B, 0xFF874133),
    TEAL("teal", "Deep Teal", "فيروزي داكن", 0xFFE0F2F1, 0xFFF2FAF9, 0xFF80CBC4, 0xFF0E2E2C, 0xFF153D3B, 0xFF296E6A),
    INDIGO("indigo", "Midnight Indigo", "نيلي ليلي", 0xFFE8EAF6, 0xFFF5F6FC, 0xFF9FA8DA, 0xFF161B38, 0xFF1F264D, 0xFF3D4A8F),
    SAND("sand", "Desert Sand", "رمال الصحراء", 0xFFF5EFE6, 0xFFFAF7F2, 0xFFD7C8B6, 0xFF2E271F, 0xFF3D342A, 0xFF6E5E4C),
    ROYAL("royal", "Royal Gold", "ذهبي ملكي", 0xFFFFF3E0, 0xFFFFFAF2, 0xFFFFCC80, 0xFF33220E, 0xFF452E13, 0xFF805522);

    fun resolveColors(isDark: Boolean): Triple<Color, Color, Color>? {
        if (this == DEFAULT) return null
        return if (isDark) {
            Triple(Color(darkStartHex), Color(darkEndHex), Color(darkBorderHex))
        } else {
            Triple(Color(lightStartHex), Color(lightEndHex), Color(lightBorderHex))
        }
    }

    companion object {
        fun fromId(id: String?): CardThemePreset =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

data class TrashedItemRecord(
    val id: String,
    val type: String, // "NOTE" | "TASK"
    val title: String,
    val body: String,
    val tagsCsv: String,
    val extraMeta: String, // priority or pinned
    val deletedAtEpochMillis: Long
)

data class UserSettingsState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val currencyCode: String = "EGP",
    val githubGistId: String = "",
    val hasGithubToken: Boolean = false,
    val globalAccentTheme: CardThemePreset = CardThemePreset.DEFAULT,
    val pageThemes: Map<String, CardThemePreset> = emptyMap(),
    val itemThemes: Map<String, CardThemePreset> = emptyMap(),
    val trashItems: List<TrashedItemRecord> = emptyList(),
    val useDynamicColor: Boolean = false,
    val appLockEnabled: Boolean = false,
    val hiddenHubs: Set<String> = emptySet(),
    val viewModes: Map<String, String> = emptyMap(),
    val dailyDigestEnabled: Boolean = false,
    val dailyDigestHour: Int = 8,
    val dailyDigestMinute: Int = 0,
    val onboardingDone: Boolean = false,
    /** Notes-lock credential: type is PASSWORD / PATTERN, or empty when no lock is set. */
    val vaultLockType: String = "",
    val vaultSalt: String = "",
    val vaultHash: String = "",
    /** false until the first DataStore emission, so the UI never flashes defaults (language / onboarding / lock). */
    val isLoaded: Boolean = false
) {
    fun resolveThemeFor(pageKey: String, itemId: String? = null): CardThemePreset {
        if (itemId != null) {
            val itemSpecific = itemThemes[itemId]
            if (itemSpecific != null && itemSpecific != CardThemePreset.DEFAULT) return itemSpecific
        }
        val pageSpecific = pageThemes[pageKey]
        if (pageSpecific != null && pageSpecific != CardThemePreset.DEFAULT) return pageSpecific
        return globalAccentTheme
    }
}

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
        val GLOBAL_ACCENT_THEME = stringPreferencesKey("global_accent_theme")
        val PAGE_THEMES_JSON = stringPreferencesKey("page_themes_json")
        val ITEM_THEMES_JSON = stringPreferencesKey("item_themes_json")
        val TRASH_ITEMS_JSON = stringPreferencesKey("trash_items_json")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val HIDDEN_HUBS = stringSetPreferencesKey("hidden_hubs")
        val VIEW_MODES = stringSetPreferencesKey("view_modes")
        val DIGEST_ENABLED = booleanPreferencesKey("daily_digest_enabled")
        val DIGEST_HOUR = intPreferencesKey("daily_digest_hour")
        val DIGEST_MINUTE = intPreferencesKey("daily_digest_minute")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val VAULT_TYPE = stringPreferencesKey("vault_lock_type")
        val VAULT_SALT = stringPreferencesKey("vault_lock_salt")
        val VAULT_HASH = stringPreferencesKey("vault_lock_hash")
    }

    val settingsFlow: Flow<UserSettingsState> = context.personalOsDataStore.data.map { prefs ->
        UserSettingsState(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.SYSTEM,
            // First launch (nothing stored yet): follow the device language.
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: Locale.getDefault().language),
            currencyCode = prefs[Keys.CURRENCY] ?: "EGP",
            githubGistId = prefs[Keys.GITHUB_GIST_ID] ?: "",
            hasGithubToken = !prefs[Keys.ENCRYPTED_GITHUB_TOKEN].isNullOrBlank(),
            globalAccentTheme = CardThemePreset.fromId(prefs[Keys.GLOBAL_ACCENT_THEME]),
            pageThemes = decodeThemeMap(prefs[Keys.PAGE_THEMES_JSON]),
            itemThemes = decodeThemeMap(prefs[Keys.ITEM_THEMES_JSON]),
            trashItems = decodeTrashList(prefs[Keys.TRASH_ITEMS_JSON]),
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
            hiddenHubs = prefs[Keys.HIDDEN_HUBS] ?: emptySet(),
            viewModes = (prefs[Keys.VIEW_MODES] ?: emptySet())
                .mapNotNull { e -> e.split('|').takeIf { it.size == 2 }?.let { it[0] to it[1] } }
                .toMap(),
            dailyDigestEnabled = prefs[Keys.DIGEST_ENABLED] ?: false,
            dailyDigestHour = prefs[Keys.DIGEST_HOUR] ?: 8,
            dailyDigestMinute = prefs[Keys.DIGEST_MINUTE] ?: 0,
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            vaultLockType = prefs[Keys.VAULT_TYPE] ?: "",
            vaultSalt = prefs[Keys.VAULT_SALT] ?: "",
            vaultHash = prefs[Keys.VAULT_HASH] ?: "",
            isLoaded = true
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

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.personalOsDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setHubHidden(hub: String, hidden: Boolean) {
        context.personalOsDataStore.edit {
            val cur = it[Keys.HIDDEN_HUBS] ?: emptySet()
            it[Keys.HIDDEN_HUBS] = if (hidden) cur + hub else cur - hub
        }
    }

    suspend fun setViewMode(section: String, mode: String) {
        context.personalOsDataStore.edit {
            val cur = (it[Keys.VIEW_MODES] ?: emptySet()).filterNot { e -> e.startsWith("$section|") }.toSet()
            it[Keys.VIEW_MODES] = cur + "$section|$mode"
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.personalOsDataStore.edit { it[Keys.APP_LOCK] = enabled }
    }

    suspend fun setDailyDigest(enabled: Boolean, hour: Int, minute: Int) {
        context.personalOsDataStore.edit {
            it[Keys.DIGEST_ENABLED] = enabled
            it[Keys.DIGEST_HOUR] = hour.coerceIn(0, 23)
            it[Keys.DIGEST_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setVaultLock(type: String, salt: String, hash: String) {
        context.personalOsDataStore.edit {
            it[Keys.VAULT_TYPE] = type
            it[Keys.VAULT_SALT] = salt
            it[Keys.VAULT_HASH] = hash
        }
    }

    suspend fun clearVaultLock() {
        context.personalOsDataStore.edit {
            it.remove(Keys.VAULT_TYPE)
            it.remove(Keys.VAULT_SALT)
            it.remove(Keys.VAULT_HASH)
        }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.personalOsDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    /** One-shot read used by background receivers (digest / boot) that have no Compose state. */
    suspend fun readSettingsOnce(): UserSettingsState = settingsFlow.first()

    suspend fun setGithubGistId(gistId: String) {
        context.personalOsDataStore.edit { it[Keys.GITHUB_GIST_ID] = gistId.trim() }
    }

    suspend fun setGlobalAccentTheme(preset: CardThemePreset) {
        context.personalOsDataStore.edit { it[Keys.GLOBAL_ACCENT_THEME] = preset.id }
    }

    suspend fun setPageTheme(pageKey: String, preset: CardThemePreset) {
        context.personalOsDataStore.edit { prefs ->
            val map = decodeThemeMap(prefs[Keys.PAGE_THEMES_JSON]).toMutableMap()
            if (preset == CardThemePreset.DEFAULT) map.remove(pageKey) else map[pageKey] = preset
            prefs[Keys.PAGE_THEMES_JSON] = encodeThemeMap(map)
        }
    }

    suspend fun setItemTheme(itemKey: String, preset: CardThemePreset) {
        context.personalOsDataStore.edit { prefs ->
            val map = decodeThemeMap(prefs[Keys.ITEM_THEMES_JSON]).toMutableMap()
            if (preset == CardThemePreset.DEFAULT) map.remove(itemKey) else map[itemKey] = preset
            prefs[Keys.ITEM_THEMES_JSON] = encodeThemeMap(map)
        }
    }

    suspend fun moveToTrash(record: TrashedItemRecord) {
        context.personalOsDataStore.edit { prefs ->
            val list = decodeTrashList(prefs[Keys.TRASH_ITEMS_JSON]).toMutableList()
            list.removeAll { it.id == record.id }
            list.add(0, record)
            prefs[Keys.TRASH_ITEMS_JSON] = encodeTrashList(list.take(100))
        }
    }

    suspend fun removeFromTrash(id: String) {
        context.personalOsDataStore.edit { prefs ->
            val list = decodeTrashList(prefs[Keys.TRASH_ITEMS_JSON]).filterNot { it.id == id }
            prefs[Keys.TRASH_ITEMS_JSON] = encodeTrashList(list)
        }
    }

    suspend fun clearTrash() {
        context.personalOsDataStore.edit { it.remove(Keys.TRASH_ITEMS_JSON) }
    }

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

    private fun decodeThemeMap(raw: String?): Map<String, CardThemePreset> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, CardThemePreset.fromId(obj.optString(k))) }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeThemeMap(map: Map<String, CardThemePreset>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v.id) }
        return obj.toString()
    }

    private fun decodeTrashList(raw: String?): List<TrashedItemRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                TrashedItemRecord(
                    id = o.getString("id"),
                    type = o.optString("type", "NOTE"),
                    title = o.optString("title", ""),
                    body = o.optString("body", ""),
                    tagsCsv = o.optString("tagsCsv", ""),
                    extraMeta = o.optString("extraMeta", ""),
                    deletedAtEpochMillis = o.optLong("deletedAt", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeTrashList(list: List<TrashedItemRecord>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("type", item.type)
                    put("title", item.title)
                    put("body", item.body)
                    put("tagsCsv", item.tagsCsv)
                    put("extraMeta", item.extraMeta)
                    put("deletedAt", item.deletedAtEpochMillis)
                }
            )
        }
        return arr.toString()
    }
}