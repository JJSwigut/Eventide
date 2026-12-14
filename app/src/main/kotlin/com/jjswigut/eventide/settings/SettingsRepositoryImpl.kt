package com.jjswigut.eventide.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jjswigut.eventide.widget.HomeTideWidget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore by preferencesDataStore(name = "eventide_settings")

class SettingsRepositoryImpl(
    context: Context,
) : SettingsRepository {
    private val dataStore = context.applicationContext.settingsDataStore
    private val appContext = context.applicationContext

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            AppSettings(
                tideUnit = preferences[TIDE_UNIT_KEY]?.toTideUnit() ?: TideUnit.Feet,
                tempUnit = preferences[TEMP_UNIT_KEY]?.toTempUnit() ?: TempUnit.Fahrenheit,
                timeFormat = preferences[TIME_FORMAT_KEY]?.toTimeFormat() ?: TimeFormat.TwelveHour,
                homeStationId = preferences[HOME_STATION_ID_KEY],
                analyticsEnabled = preferences[ANALYTICS_ENABLED_KEY] ?: false,
            )
        }

    override suspend fun setTideUnit(tideUnit: TideUnit) {
        dataStore.edit { preferences ->
            preferences[TIDE_UNIT_KEY] = tideUnit.storageValue
        }
        HomeTideWidget.refresh(appContext)
    }

    override suspend fun setTempUnit(tempUnit: TempUnit) {
        dataStore.edit { preferences ->
            preferences[TEMP_UNIT_KEY] = tempUnit.storageValue
        }
    }

    override suspend fun setTimeFormat(timeFormat: TimeFormat) {
        dataStore.edit { preferences ->
            preferences[TIME_FORMAT_KEY] = timeFormat.storageValue
        }
        HomeTideWidget.refresh(appContext)
    }

    override suspend fun setHomeStationId(stationId: String?) {
        dataStore.edit { preferences ->
            if (stationId == null) {
                preferences.remove(HOME_STATION_ID_KEY)
            } else {
                preferences[HOME_STATION_ID_KEY] = stationId
            }
        }
        HomeTideWidget.refresh(appContext)
    }

    override suspend fun setAnalyticsEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[ANALYTICS_ENABLED_KEY] = enabled
        }
    }

    companion object {
        private val TIDE_UNIT_KEY = stringPreferencesKey("tide_unit")
        private val TEMP_UNIT_KEY = stringPreferencesKey("temp_unit")
        private val TIME_FORMAT_KEY = stringPreferencesKey("time_format")
        private val HOME_STATION_ID_KEY = stringPreferencesKey("home_station_id")
        private val ANALYTICS_ENABLED_KEY = booleanPreferencesKey("analytics_enabled")
    }
}
