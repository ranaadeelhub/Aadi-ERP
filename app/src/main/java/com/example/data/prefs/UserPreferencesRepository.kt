package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.LedgerDesignConfig
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "family_finance_prefs")

enum class AppSection {
    PERSONAL, BUSINESS
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val activeAppSection: AppSection = AppSection.PERSONAL,
    val language: AppLanguage = AppLanguage.EN,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val currencyCode: String = "PKR",
    val userName: String = "",
    val showBusinessAccounts: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricEnabled: Boolean = false,
    val autoLockImmediate: Boolean = true,
    val autoUpdateCheckEnabled: Boolean = true,
    val lastUpdateCheckAtMillis: Long = 0L,
    val snoozedUpdateTag: String? = null,
    val snoozeUntilMillis: Long = 0L,
    val lastNotifiedUpdateTag: String? = null,
    val hideBalances: Boolean = false,
    val pinRecoveryQuestion: String = "",
    val pinRecoveryAnswerHash: String? = null,
    val pinRecoveryAnswerSalt: String? = null,
    val autoBackupEnabled: Boolean = true,
    val lastAutoBackupAtMillis: Long = 0L,
    val lastAutoBackupError: String = "",
    val themePreset: AppThemePreset = AppThemePreset.CLASSIC_BLUE,
    val customThemes: List<CustomThemeConfig> = emptyList(),
    val activeCustomThemeId: String? = null,
    val selectedAppIconId: String = "classic_b",
    val ledgerDesign: LedgerDesignConfig = LedgerDesignConfig(),
) {
    val activeCustomTheme: CustomThemeConfig?
        get() = customThemes.firstOrNull { it.id == activeCustomThemeId } ?: customThemes.firstOrNull()
    val isPinEnabled: Boolean get() = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()
    val hasPinRecovery: Boolean
        get() = isPinEnabled &&
            pinRecoveryQuestion.isNotBlank() &&
            !pinRecoveryAnswerHash.isNullOrBlank() &&
            !pinRecoveryAnswerSalt.isNullOrBlank()
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val ACTIVE_APP_SECTION = stringPreferencesKey("active_app_section")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CURRENCY = stringPreferencesKey("currency_code")
        val USER_NAME = stringPreferencesKey("user_name")
        val SHOW_BUSINESS = booleanPreferencesKey("show_business")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_IMMEDIATE = booleanPreferencesKey("auto_lock_immediate")
        val LAST_BG_AT = longPreferencesKey("last_bg_at")
        val AUTO_UPDATE_CHECK = booleanPreferencesKey("auto_update_check_enabled")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        val SNOOZED_UPDATE_TAG = stringPreferencesKey("snoozed_update_tag")
        val SNOOZE_UNTIL_AT = longPreferencesKey("snooze_until_at")
        val LAST_NOTIFIED_UPDATE_TAG = stringPreferencesKey("last_notified_update_tag")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val PIN_RECOVERY_QUESTION = stringPreferencesKey("pin_recovery_question")
        val PIN_RECOVERY_HASH = stringPreferencesKey("pin_recovery_hash")
        val PIN_RECOVERY_SALT = stringPreferencesKey("pin_recovery_salt")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")
        val LAST_AUTO_BACKUP_ERROR = stringPreferencesKey("last_auto_backup_error")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val CUSTOM_THEMES_JSON = stringPreferencesKey("custom_themes_json")
        val ACTIVE_CUSTOM_THEME_ID = stringPreferencesKey("active_custom_theme_id")
        val SELECTED_APP_ICON_ID = stringPreferencesKey("selected_app_icon_id")
        val LEDGER_DESIGN_JSON = stringPreferencesKey("ledger_design_json")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            activeAppSection = runCatching {
                AppSection.valueOf(prefs[Keys.ACTIVE_APP_SECTION] ?: AppSection.PERSONAL.name)
            }.getOrDefault(AppSection.PERSONAL),
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: "en"),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            currencyCode = prefs[Keys.CURRENCY] ?: "PKR",
            userName = prefs[Keys.USER_NAME] ?: "",
            showBusinessAccounts = prefs[Keys.SHOW_BUSINESS] ?: false,
            pinHash = prefs[Keys.PIN_HASH],
            pinSalt = prefs[Keys.PIN_SALT],
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            autoLockImmediate = prefs[Keys.AUTO_LOCK_IMMEDIATE] ?: true,
            autoUpdateCheckEnabled = prefs[Keys.AUTO_UPDATE_CHECK] ?: true,
            lastUpdateCheckAtMillis = prefs[Keys.LAST_UPDATE_CHECK_AT] ?: 0L,
            snoozedUpdateTag = prefs[Keys.SNOOZED_UPDATE_TAG],
            snoozeUntilMillis = prefs[Keys.SNOOZE_UNTIL_AT] ?: 0L,
            lastNotifiedUpdateTag = prefs[Keys.LAST_NOTIFIED_UPDATE_TAG],
            hideBalances = prefs[Keys.HIDE_BALANCES] ?: false,
            pinRecoveryQuestion = prefs[Keys.PIN_RECOVERY_QUESTION] ?: "",
            pinRecoveryAnswerHash = prefs[Keys.PIN_RECOVERY_HASH],
            pinRecoveryAnswerSalt = prefs[Keys.PIN_RECOVERY_SALT],
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
            lastAutoBackupAtMillis = prefs[Keys.LAST_AUTO_BACKUP_AT] ?: 0L,
            lastAutoBackupError = prefs[Keys.LAST_AUTO_BACKUP_ERROR] ?: "",
            themePreset = AppThemePreset.fromId(prefs[Keys.THEME_PRESET]),
            customThemes = CustomThemeConfig.deserializeList(prefs[Keys.CUSTOM_THEMES_JSON]),
            activeCustomThemeId = prefs[Keys.ACTIVE_CUSTOM_THEME_ID],
            selectedAppIconId = prefs[Keys.SELECTED_APP_ICON_ID] ?: "classic_b",
            ledgerDesign = LedgerDesignConfig.fromJson(prefs[Keys.LEDGER_DESIGN_JSON]),
        )
    }

    suspend fun completeOnboarding(language: AppLanguage, currency: String, userName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = true
            prefs[Keys.LANGUAGE] = language.code
            prefs[Keys.CURRENCY] = currency
            prefs[Keys.USER_NAME] = userName.trim()
        }
    }

    suspend fun setActiveAppSection(section: AppSection) {
        context.dataStore.edit { it[Keys.ACTIVE_APP_SECTION] = section.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCurrency(code: String) {
        context.dataStore.edit { it[Keys.CURRENCY] = code }
    }

    suspend fun setUserName(name: String) {
        context.dataStore.edit { it[Keys.USER_NAME] = name.trim() }
    }

    suspend fun setShowBusinessAccounts(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_BUSINESS] = show }
    }

    suspend fun setPinCredentials(hash: String?, salt: String?) {
        context.dataStore.edit { prefs ->
            if (hash == null || salt == null) {
                prefs.remove(Keys.PIN_HASH)
                prefs.remove(Keys.PIN_SALT)
                prefs.remove(Keys.PIN_RECOVERY_QUESTION)
                prefs.remove(Keys.PIN_RECOVERY_HASH)
                prefs.remove(Keys.PIN_RECOVERY_SALT)
                prefs[Keys.BIOMETRIC_ENABLED] = false
            } else {
                prefs[Keys.PIN_HASH] = hash
                prefs[Keys.PIN_SALT] = salt
            }
        }
    }

    suspend fun setPinRecovery(question: String?, hash: String?, salt: String?) {
        context.dataStore.edit { prefs ->
            if (question.isNullOrBlank() || hash.isNullOrBlank() || salt.isNullOrBlank()) {
                prefs.remove(Keys.PIN_RECOVERY_QUESTION)
                prefs.remove(Keys.PIN_RECOVERY_HASH)
                prefs.remove(Keys.PIN_RECOVERY_SALT)
            } else {
                prefs[Keys.PIN_RECOVERY_QUESTION] = question.trim()
                prefs[Keys.PIN_RECOVERY_HASH] = hash
                prefs[Keys.PIN_RECOVERY_SALT] = salt
            }
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun recordAutoBackupResult(atMillis: Long, error: String = "") {
        context.dataStore.edit { prefs ->
            if (atMillis > 0L) {
                prefs[Keys.LAST_AUTO_BACKUP_AT] = atMillis
            }
            prefs[Keys.LAST_AUTO_BACKUP_ERROR] = error
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockImmediate(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LOCK_IMMEDIATE] = enabled }
    }

    suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_UPDATE_CHECK] = enabled }
    }

    suspend fun recordUpdateCheck(checkedAtMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK_AT] = checkedAtMillis }
    }

    suspend fun snoozeUpdate(tagName: String, snoozeUntilMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SNOOZED_UPDATE_TAG] = tagName
            prefs[Keys.SNOOZE_UNTIL_AT] = snoozeUntilMillis
        }
    }

    suspend fun clearUpdateSnooze() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SNOOZED_UPDATE_TAG)
            prefs.remove(Keys.SNOOZE_UNTIL_AT)
        }
    }

    suspend fun recordUpdateNotified(tagName: String) {
        context.dataStore.edit { it[Keys.LAST_NOTIFIED_UPDATE_TAG] = tagName }
    }

    suspend fun setHideBalances(hide: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_BALANCES] = hide }
    }

    suspend fun setThemePreset(preset: AppThemePreset) {
        context.dataStore.edit { it[Keys.THEME_PRESET] = preset.id }
    }

    suspend fun setThemeSelection(preset: AppThemePreset, mode: ThemeMode, customThemeId: String? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = preset.id
            prefs[Keys.THEME_MODE] = mode.name
            if (customThemeId != null) {
                prefs[Keys.ACTIVE_CUSTOM_THEME_ID] = customThemeId
            }
        }
    }

    suspend fun saveCustomTheme(config: CustomThemeConfig, applyImmediately: Boolean = true) {
        context.dataStore.edit { prefs ->
            val current = CustomThemeConfig.deserializeList(prefs[Keys.CUSTOM_THEMES_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == config.id }
            if (idx >= 0) current[idx] = config else current.add(config)
            prefs[Keys.CUSTOM_THEMES_JSON] = CustomThemeConfig.serializeList(current)
            if (applyImmediately) {
                prefs[Keys.ACTIVE_CUSTOM_THEME_ID] = config.id
                prefs[Keys.THEME_PRESET] = AppThemePreset.CUSTOM.id
            }
        }
    }

    suspend fun deleteCustomTheme(id: String) {
        context.dataStore.edit { prefs ->
            val remaining = CustomThemeConfig.deserializeList(prefs[Keys.CUSTOM_THEMES_JSON])
                .filterNot { it.id == id }
            prefs[Keys.CUSTOM_THEMES_JSON] = CustomThemeConfig.serializeList(remaining)
            if (prefs[Keys.ACTIVE_CUSTOM_THEME_ID] == id) {
                val fallback = remaining.firstOrNull()?.id
                if (fallback != null) {
                    prefs[Keys.ACTIVE_CUSTOM_THEME_ID] = fallback
                } else {
                    prefs.remove(Keys.ACTIVE_CUSTOM_THEME_ID)
                    if (prefs[Keys.THEME_PRESET] == AppThemePreset.CUSTOM.id) {
                        prefs[Keys.THEME_PRESET] = AppThemePreset.CLASSIC_BLUE.id
                    }
                }
            }
        }
    }

    suspend fun selectCustomTheme(id: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_CUSTOM_THEME_ID] = id
            prefs[Keys.THEME_PRESET] = AppThemePreset.CUSTOM.id
        }
    }

    suspend fun setSelectedAppIcon(iconId: String) {
        context.dataStore.edit { it[Keys.SELECTED_APP_ICON_ID] = iconId }
    }

    suspend fun setLedgerDesign(config: LedgerDesignConfig) {
        context.dataStore.edit { it[Keys.LEDGER_DESIGN_JSON] = config.toJson() }
    }

    suspend fun resetLedgerDesign() {
        context.dataStore.edit { it.remove(Keys.LEDGER_DESIGN_JSON) }
    }
}
