package sk.styk.martin.apkanalyzer.core.common.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val KEY_COLOR_SCHEME = stringPreferencesKey("dayNightPref")
private val KEY_FINGERPRINT_FORMAT = stringPreferencesKey("fingerprint_format")
private val KEY_ONBOARDING = booleanPreferencesKey("first_app_start")
private val KEY_APP_START_NUMBER = intPreferencesKey("app_start_number")
private val KEY_RECENTLY_VIEWED_ENABLED = booleanPreferencesKey("recently_viewed_apps_enabled")
private val KEY_APP_DETAIL_QUALIFIED_SESSION_COUNT = intPreferencesKey("app_detail_qualified_session_count")
private val KEY_REVIEW_FLOW_REQUESTED = booleanPreferencesKey("review_flow_requested")
private val KEY_INVENTORY_EXPORT_COLUMNS = stringSetPreferencesKey("inventory_export_columns")
private val KEY_INVENTORY_EXPORT_FORMAT = stringPreferencesKey("inventory_export_format")
private val KEY_INVENTORY_EXPORT_INTRO_DISMISSED = booleanPreferencesKey("inventory_export_intro_dismissed")
private val KEY_WHAT_CHANGED_LAST_VISIT_AT = longPreferencesKey("what_changed_last_visit_at")
private val KEY_WHAT_CHANGED_RANGE = stringPreferencesKey("what_changed_range")
private val KEY_REVIEW_FLOW_REQUESTED_AT = longPreferencesKey("review_flow_requested_at")
private val KEY_SUPPORT_PROMPT_SHOWN_COUNT = intPreferencesKey("support_prompt_shown_count")
private val KEY_SUPPORT_PROMPT_LAST_VERSION = longPreferencesKey("support_prompt_last_version")

private val KEY_APP_HISTORY_RECORDING_ENABLED = booleanPreferencesKey("app_history_recording_enabled")

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_settings",
    produceMigrations = { context ->
        listOf(
            SharedPreferencesMigration(
                context = context,
                sharedPreferencesName = "sk.styk.martin.apkanalyzer_preferences",
                keysToMigrate =
                setOf(
                    KEY_COLOR_SCHEME.name,
                    KEY_ONBOARDING.name,
                    KEY_APP_START_NUMBER.name,
                ),
            ),
        )
    },
)

@Suppress("UNCHECKED_CAST")
@Singleton
class DataStorePersistenceRepository
@Inject
constructor(@param:ApplicationContext private val context: Context) : PersistenceRepository {
    override fun <T : Any> observe(key: Key<T>): Flow<T> = context.dataStore.data.map { key.read(it) }

    override suspend fun <T : Any> get(key: Key<T>): T = context.dataStore.data.first().let { key.read(it) }

    override suspend fun <T : Any> save(key: Key<T>, value: T) {
        context.dataStore.edit { prefs -> key.write(prefs, value) }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun <T : Any> Key<T>.read(prefs: Preferences): T = when (this) {
        Key.ColorScheme -> {
            prefs[KEY_COLOR_SCHEME].toColorAppScheme()
        }

        Key.HexFingerprintFormat -> {
            prefs[KEY_FINGERPRINT_FORMAT].toFingerprintFormat()
        }

        Key.OnboardingRequired -> {
            prefs.getOrDefault(KEY_ONBOARDING, true)
        }

        Key.AppStartNumber -> {
            prefs.getOrDefault(KEY_APP_START_NUMBER, 0)
        }

        Key.RecentlyViewedAppsEnabled -> {
            prefs.getOrDefault(KEY_RECENTLY_VIEWED_ENABLED, true)
        }

        Key.AppDetailQualifiedSessionCount -> {
            prefs.getOrDefault(KEY_APP_DETAIL_QUALIFIED_SESSION_COUNT, 0)
        }

        Key.ReviewFlowRequested -> {
            prefs.getOrDefault(KEY_REVIEW_FLOW_REQUESTED, false)
        }

        Key.InventoryExportColumns -> {
            prefs.getOrDefault(KEY_INVENTORY_EXPORT_COLUMNS, emptySet<String>())
        }

        Key.InventoryExportFormat -> {
            prefs.getOrDefault(KEY_INVENTORY_EXPORT_FORMAT, "")
        }

        Key.InventoryExportIntroDismissed -> {
            prefs.getOrDefault(KEY_INVENTORY_EXPORT_INTRO_DISMISSED, false)
        }

        Key.WhatChangedLastVisitAt -> {
            prefs.getOrDefault(KEY_WHAT_CHANGED_LAST_VISIT_AT, 0L)
        }

        Key.WhatChangedRange -> {
            prefs.getOrDefault(KEY_WHAT_CHANGED_RANGE, "")
        }

        Key.ReviewFlowRequestedAt -> {
            prefs.getOrDefault(KEY_REVIEW_FLOW_REQUESTED_AT, 0L)
        }

        Key.SupportPromptShownCount -> {
            prefs.getOrDefault(KEY_SUPPORT_PROMPT_SHOWN_COUNT, 0)
        }

        Key.SupportPromptLastVersion -> {
            prefs.getOrDefault(KEY_SUPPORT_PROMPT_LAST_VERSION, 0L)
        }

        Key.AppHistoryRecordingEnabled -> {
            prefs.getOrDefault(KEY_APP_HISTORY_RECORDING_ENABLED, true)
        }
    } as T

    private fun <T : Any> Key<T>.write(prefs: MutablePreferences, value: T) = when (this) {
        Key.ColorScheme -> {
            prefs[KEY_COLOR_SCHEME] =
                when (value as ColorAppScheme) {
                    ColorAppScheme.Day -> "light"
                    ColorAppScheme.Night -> "dark"
                    ColorAppScheme.FollowSystem -> "system"
                }
        }

        Key.HexFingerprintFormat -> {
            prefs[KEY_FINGERPRINT_FORMAT] =
                when (value as FingerprintFormat) {
                    FingerprintFormat.ColonSeparated -> "colon_separated"
                    FingerprintFormat.Continuous -> "continuous"
                }
        }

        Key.OnboardingRequired -> {
            prefs[KEY_ONBOARDING] = value as Boolean
        }

        Key.AppStartNumber -> {
            prefs[KEY_APP_START_NUMBER] = value as Int
        }

        Key.RecentlyViewedAppsEnabled -> {
            prefs[KEY_RECENTLY_VIEWED_ENABLED] = value as Boolean
        }

        Key.AppDetailQualifiedSessionCount -> {
            prefs[KEY_APP_DETAIL_QUALIFIED_SESSION_COUNT] = value as Int
        }

        Key.ReviewFlowRequested -> {
            prefs[KEY_REVIEW_FLOW_REQUESTED] = value as Boolean
        }

        Key.InventoryExportColumns -> {
            prefs[KEY_INVENTORY_EXPORT_COLUMNS] = value as Set<String>
        }

        Key.InventoryExportFormat -> {
            prefs[KEY_INVENTORY_EXPORT_FORMAT] = value as String
        }

        Key.InventoryExportIntroDismissed -> {
            prefs[KEY_INVENTORY_EXPORT_INTRO_DISMISSED] = value as Boolean
        }

        Key.WhatChangedLastVisitAt -> {
            prefs[KEY_WHAT_CHANGED_LAST_VISIT_AT] = value as Long
        }

        Key.WhatChangedRange -> {
            prefs[KEY_WHAT_CHANGED_RANGE] = value as String
        }

        Key.ReviewFlowRequestedAt -> {
            prefs[KEY_REVIEW_FLOW_REQUESTED_AT] = value as Long
        }

        Key.SupportPromptShownCount -> {
            prefs[KEY_SUPPORT_PROMPT_SHOWN_COUNT] = value as Int
        }

        Key.SupportPromptLastVersion -> {
            prefs[KEY_SUPPORT_PROMPT_LAST_VERSION] = value as Long
        }

        Key.AppHistoryRecordingEnabled -> {
            prefs[KEY_APP_HISTORY_RECORDING_ENABLED] = value as Boolean
        }
    }
}

private fun <V : Any> Preferences.getOrDefault(key: Preferences.Key<V>, default: V): V = this[key] ?: default

private fun String?.toColorAppScheme(): ColorAppScheme = when (this) {
    "light" -> ColorAppScheme.Day
    "dark" -> ColorAppScheme.Night
    else -> ColorAppScheme.FollowSystem
}

private fun String?.toFingerprintFormat(): FingerprintFormat = when (this) {
    "continuous" -> FingerprintFormat.Continuous
    else -> FingerprintFormat.ColonSeparated
}
