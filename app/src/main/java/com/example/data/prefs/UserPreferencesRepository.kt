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
import com.example.ui.theme.ProfileAppearanceConfig
import com.example.ui.theme.ProfileAppearanceKeys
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
    val profileAppearances: Map<String, ProfileAppearanceConfig> = emptyMap(),
    val soundEnabled: Boolean = true,
    val selectedSoundId: String = "soft_pop",
    val dashboardColorAccent: com.example.ui.theme.DashboardColorAccent = com.example.ui.theme.DashboardColorAccent.DEFAULT,
    val dashboardCustomHex: String = "#2468F5",
    val accountLowBalanceLimits: Map<Long, AccountLowBalanceLimit> = emptyMap(),
    val alertDedupeKeys: Set<String> = emptySet(),
    val balanceAlertsEnabled: Boolean = true,
    val budgetAlertsEnabled: Boolean = true,
    val animationStyleId: String = "spring_bounce",
    val buttonDesignStyleId: String = "vibrant_gradient",
    val categoryAuditHistory: List<CategoryAuditRecord> = emptyList(),
    val hiddenCategoryIds: Set<Long> = emptySet(),
) {
    val activeCustomTheme: CustomThemeConfig?
        get() = customThemes.firstOrNull { it.id == activeCustomThemeId } ?: customThemes.firstOrNull()
    val isPinEnabled: Boolean get() = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()
    val hasPinRecovery: Boolean
        get() = isPinEnabled &&
            pinRecoveryQuestion.isNotBlank() &&
            !pinRecoveryAnswerHash.isNullOrBlank() &&
            !pinRecoveryAnswerSalt.isNullOrBlank()

    fun legacyPersonalAppearance(): ProfileAppearanceConfig = ProfileAppearanceConfig(
        themePreset = themePreset,
        themeMode = themeMode,
        customThemes = customThemes,
        activeCustomThemeId = activeCustomThemeId,
        ledgerDesign = ledgerDesign,
        hideBalances = hideBalances,
    )

    fun appearanceFor(profileKey: String): ProfileAppearanceConfig {
        profileAppearances[profileKey]?.let { return it }
        return if (profileKey == ProfileAppearanceKeys.PERSONAL) {
            legacyPersonalAppearance()
        } else {
            ProfileAppearanceConfig()
        }
    }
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
        val PROFILE_APPEARANCES_JSON = stringPreferencesKey("profile_appearances_json")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SELECTED_SOUND_ID = stringPreferencesKey("selected_sound_id")
        val DASHBOARD_COLOR_ACCENT = stringPreferencesKey("dashboard_color_accent")
        val DASHBOARD_CUSTOM_HEX = stringPreferencesKey("dashboard_custom_hex")
        val ACCOUNT_LOW_BALANCE_LIMITS_JSON = stringPreferencesKey("account_low_balance_limits_json")
        val ALERT_DEDUPE_KEYS_JSON = stringPreferencesKey("alert_dedupe_keys_json")
        val BALANCE_ALERTS_ENABLED = booleanPreferencesKey("balance_alerts_enabled")
        val BUDGET_ALERTS_ENABLED = booleanPreferencesKey("budget_alerts_enabled")
        val ANIMATION_STYLE_ID = stringPreferencesKey("animation_style_id")
        val BUTTON_DESIGN_STYLE_ID = stringPreferencesKey("button_design_style_id")
        val CATEGORY_AUDIT_HISTORY_JSON = stringPreferencesKey("category_audit_history_json")
        val HIDDEN_CATEGORY_IDS_JSON = stringPreferencesKey("hidden_category_ids_json")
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
            profileAppearances = ProfileAppearanceConfig.deserializeMap(prefs[Keys.PROFILE_APPEARANCES_JSON]),
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            selectedSoundId = prefs[Keys.SELECTED_SOUND_ID] ?: "soft_pop",
            dashboardColorAccent = com.example.ui.theme.DashboardColorAccent.fromId(prefs[Keys.DASHBOARD_COLOR_ACCENT]),
            dashboardCustomHex = com.example.ui.theme.ThemeColorUtils.normalizeHex(prefs[Keys.DASHBOARD_CUSTOM_HEX], "#2468F5"),
            accountLowBalanceLimits = AccountLowBalanceLimit.deserializeMap(prefs[Keys.ACCOUNT_LOW_BALANCE_LIMITS_JSON]),
            alertDedupeKeys = PrefCollectionCodec.deserializeStringSet(prefs[Keys.ALERT_DEDUPE_KEYS_JSON]),
            balanceAlertsEnabled = prefs[Keys.BALANCE_ALERTS_ENABLED] ?: true,
            budgetAlertsEnabled = prefs[Keys.BUDGET_ALERTS_ENABLED] ?: true,
            animationStyleId = prefs[Keys.ANIMATION_STYLE_ID] ?: "spring_bounce",
            buttonDesignStyleId = prefs[Keys.BUTTON_DESIGN_STYLE_ID] ?: "vibrant_gradient",
            categoryAuditHistory = CategoryAuditRecord.deserializeList(prefs[Keys.CATEGORY_AUDIT_HISTORY_JSON]),
            hiddenCategoryIds = PrefCollectionCodec.deserializeLongSet(prefs[Keys.HIDDEN_CATEGORY_IDS_JSON]),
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
        updateProfileAppearance(ProfileAppearanceKeys.PERSONAL) { it.copy(hideBalances = hide) }
    }

    suspend fun setThemePreset(preset: AppThemePreset) {
        updateProfileAppearance(ProfileAppearanceKeys.PERSONAL) { it.copy(themePreset = preset) }
    }

    suspend fun setThemeSelection(preset: AppThemePreset, mode: ThemeMode, customThemeId: String? = null) {
        setProfileThemeSelection(ProfileAppearanceKeys.PERSONAL, preset, mode, customThemeId)
    }

    suspend fun saveCustomTheme(config: CustomThemeConfig, applyImmediately: Boolean = true) {
        saveProfileCustomTheme(ProfileAppearanceKeys.PERSONAL, config, applyImmediately)
    }

    suspend fun deleteCustomTheme(id: String) {
        deleteProfileCustomTheme(ProfileAppearanceKeys.PERSONAL, id)
    }

    suspend fun selectCustomTheme(id: String) {
        selectProfileCustomTheme(ProfileAppearanceKeys.PERSONAL, id)
    }

    suspend fun setSelectedAppIcon(iconId: String) {
        context.dataStore.edit { it[Keys.SELECTED_APP_ICON_ID] = iconId }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setSelectedSoundId(soundId: String) {
        context.dataStore.edit {
            it[Keys.SELECTED_SOUND_ID] = soundId
            it[Keys.SOUND_ENABLED] = soundId != "off"
        }
    }

    suspend fun setLedgerDesign(config: LedgerDesignConfig) {
        setProfileLedgerDesign(ProfileAppearanceKeys.PERSONAL, config)
    }

    suspend fun resetLedgerDesign() {
        resetProfileLedgerDesign(ProfileAppearanceKeys.PERSONAL)
    }

    private fun readProfileAppearanceFromPrefs(
        prefs: Preferences,
        profileKey: String,
    ): ProfileAppearanceConfig {
        val map = ProfileAppearanceConfig.deserializeMap(prefs[Keys.PROFILE_APPEARANCES_JSON])
        map[profileKey]?.let { return it }
        return if (profileKey == ProfileAppearanceKeys.PERSONAL) {
            ProfileAppearanceConfig(
                themePreset = AppThemePreset.fromId(prefs[Keys.THEME_PRESET]),
                themeMode = runCatching {
                    ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
                }.getOrDefault(ThemeMode.SYSTEM),
                customThemes = CustomThemeConfig.deserializeList(prefs[Keys.CUSTOM_THEMES_JSON]),
                activeCustomThemeId = prefs[Keys.ACTIVE_CUSTOM_THEME_ID],
                ledgerDesign = LedgerDesignConfig.fromJson(prefs[Keys.LEDGER_DESIGN_JSON]),
                hideBalances = prefs[Keys.HIDE_BALANCES] ?: false,
            )
        } else {
            ProfileAppearanceConfig()
        }
    }

    private fun mirrorPersonalToLegacyKeys(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        config: ProfileAppearanceConfig,
    ) {
        prefs[Keys.THEME_PRESET] = config.themePreset.id
        prefs[Keys.THEME_MODE] = config.themeMode.name
        prefs[Keys.CUSTOM_THEMES_JSON] = CustomThemeConfig.serializeList(config.customThemes)
        if (config.activeCustomThemeId != null) {
            prefs[Keys.ACTIVE_CUSTOM_THEME_ID] = config.activeCustomThemeId
        } else {
            prefs.remove(Keys.ACTIVE_CUSTOM_THEME_ID)
        }
        prefs[Keys.LEDGER_DESIGN_JSON] = config.ledgerDesign.toJson()
        prefs[Keys.HIDE_BALANCES] = config.hideBalances
    }

    suspend fun setProfileAppearance(profileKey: String, config: ProfileAppearanceConfig) {
        context.dataStore.edit { prefs ->
            val map = ProfileAppearanceConfig.deserializeMap(prefs[Keys.PROFILE_APPEARANCES_JSON]).toMutableMap()
            map[profileKey] = config
            prefs[Keys.PROFILE_APPEARANCES_JSON] = ProfileAppearanceConfig.serializeMap(map)
            if (profileKey == ProfileAppearanceKeys.PERSONAL) {
                mirrorPersonalToLegacyKeys(prefs, config)
            }
        }
    }

    suspend fun updateProfileAppearance(
        profileKey: String,
        transform: (ProfileAppearanceConfig) -> ProfileAppearanceConfig,
    ) {
        context.dataStore.edit { prefs ->
            val map = ProfileAppearanceConfig.deserializeMap(prefs[Keys.PROFILE_APPEARANCES_JSON]).toMutableMap()
            val updated = transform(readProfileAppearanceFromPrefs(prefs, profileKey))
            map[profileKey] = updated
            prefs[Keys.PROFILE_APPEARANCES_JSON] = ProfileAppearanceConfig.serializeMap(map)
            if (profileKey == ProfileAppearanceKeys.PERSONAL) {
                mirrorPersonalToLegacyKeys(prefs, updated)
            }
        }
    }

    suspend fun setProfileThemeSelection(
        profileKey: String,
        preset: AppThemePreset,
        mode: ThemeMode,
        customThemeId: String? = null,
    ) {
        updateProfileAppearance(profileKey) { current ->
            current.copy(
                themePreset = preset,
                themeMode = mode,
                activeCustomThemeId = customThemeId ?: current.activeCustomThemeId,
            )
        }
    }

    suspend fun saveProfileCustomTheme(
        profileKey: String,
        config: CustomThemeConfig,
        applyImmediately: Boolean = true,
    ) {
        updateProfileAppearance(profileKey) { current ->
            val list = current.customThemes.toMutableList()
            val idx = list.indexOfFirst { it.id == config.id }
            if (idx >= 0) list[idx] = config else list.add(config)
            current.copy(
                customThemes = list,
                activeCustomThemeId = if (applyImmediately) config.id else current.activeCustomThemeId,
                themePreset = if (applyImmediately) AppThemePreset.CUSTOM else current.themePreset,
            )
        }
    }

    suspend fun deleteProfileCustomTheme(profileKey: String, id: String) {
        updateProfileAppearance(profileKey) { current ->
            val remaining = current.customThemes.filterNot { it.id == id }
            val nextActive = if (current.activeCustomThemeId == id) remaining.firstOrNull()?.id else current.activeCustomThemeId
            val nextPreset = if (current.activeCustomThemeId == id && nextActive == null && current.themePreset == AppThemePreset.CUSTOM) {
                AppThemePreset.CLASSIC_BLUE
            } else {
                current.themePreset
            }
            current.copy(
                customThemes = remaining,
                activeCustomThemeId = nextActive,
                themePreset = nextPreset,
            )
        }
    }

    suspend fun selectProfileCustomTheme(profileKey: String, id: String) {
        updateProfileAppearance(profileKey) { current ->
            current.copy(
                activeCustomThemeId = id,
                themePreset = AppThemePreset.CUSTOM,
            )
        }
    }

    suspend fun setProfileLedgerDesign(profileKey: String, config: LedgerDesignConfig) {
        updateProfileAppearance(profileKey) { it.copy(ledgerDesign = config) }
    }

    suspend fun resetProfileLedgerDesign(profileKey: String) {
        updateProfileAppearance(profileKey) { it.copy(ledgerDesign = LedgerDesignConfig()) }
    }

    suspend fun setDashboardColorAccent(
        accent: com.example.ui.theme.DashboardColorAccent,
        customHex: String? = null,
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DASHBOARD_COLOR_ACCENT] = accent.id
            if (!customHex.isNullOrBlank()) {
                prefs[Keys.DASHBOARD_CUSTOM_HEX] = com.example.ui.theme.ThemeColorUtils.normalizeHex(customHex, "#2468F5")
            }
        }
    }

    suspend fun resetDashboardColorAccent() {
        context.dataStore.edit { prefs ->
            prefs[Keys.DASHBOARD_COLOR_ACCENT] = com.example.ui.theme.DashboardColorAccent.DEFAULT.id
            prefs[Keys.DASHBOARD_CUSTOM_HEX] = "#2468F5"
        }
    }

    suspend fun setAccountLowBalanceLimit(accountId: Long, thresholdMinor: Long, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = AccountLowBalanceLimit.deserializeMap(prefs[Keys.ACCOUNT_LOW_BALANCE_LIMITS_JSON]).toMutableMap()
            if (thresholdMinor <= 0L && !enabled) {
                current.remove(accountId)
            } else {
                current[accountId] = AccountLowBalanceLimit(
                    accountId = accountId,
                    thresholdMinor = thresholdMinor.coerceAtLeast(0L),
                    enabled = enabled,
                )
            }
            prefs[Keys.ACCOUNT_LOW_BALANCE_LIMITS_JSON] = AccountLowBalanceLimit.serializeMap(current)
            // Clear existing low-balance dedupe key for this account so new limit evaluates cleanly
            val dedupe = PrefCollectionCodec.deserializeStringSet(prefs[Keys.ALERT_DEDUPE_KEYS_JSON])
                .filterNot { it.startsWith("acc_low_${accountId}_") }
                .toSet()
            prefs[Keys.ALERT_DEDUPE_KEYS_JSON] = PrefCollectionCodec.serializeStringSet(dedupe)
        }
    }

    suspend fun setAlertDedupeKeys(keys: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALERT_DEDUPE_KEYS_JSON] = PrefCollectionCodec.serializeStringSet(keys)
        }
    }

    suspend fun setBalanceAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BALANCE_ALERTS_ENABLED] = enabled }
    }

    suspend fun setBudgetAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BUDGET_ALERTS_ENABLED] = enabled }
    }

    suspend fun setAnimationStyleId(styleId: String) {
        context.dataStore.edit { it[Keys.ANIMATION_STYLE_ID] = styleId }
    }

    suspend fun setButtonDesignStyleId(styleId: String) {
        context.dataStore.edit { it[Keys.BUTTON_DESIGN_STYLE_ID] = styleId }
    }

    suspend fun appendCategoryAuditRecord(record: CategoryAuditRecord) {
        context.dataStore.edit { prefs ->
            val current = CategoryAuditRecord.deserializeList(prefs[Keys.CATEGORY_AUDIT_HISTORY_JSON]).toMutableList()
            current.add(0, record)
            prefs[Keys.CATEGORY_AUDIT_HISTORY_JSON] = CategoryAuditRecord.serializeList(current)
        }
    }

    suspend fun setHiddenCategoryIds(ids: Set<Long>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDDEN_CATEGORY_IDS_JSON] = PrefCollectionCodec.serializeLongSet(ids)
        }
    }
}


