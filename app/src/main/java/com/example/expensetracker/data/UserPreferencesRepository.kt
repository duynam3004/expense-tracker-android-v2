package com.example.expensetracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.expensetracker.model.DisplayCurrency
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

interface UserPreferencesRepository {
    val currency: Flow<DisplayCurrency>

    suspend fun setCurrency(currency: DisplayCurrency)
}

class DataStoreUserPreferencesRepository(
    context: Context,
) : UserPreferencesRepository {
    private val dataStore = context.applicationContext.settingsDataStore

    override val currency: Flow<DisplayCurrency> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences -> DisplayCurrency.fromCode(preferences[KEY_CURRENCY]) }

    override suspend fun setCurrency(currency: DisplayCurrency) {
        dataStore.edit { preferences ->
            preferences[KEY_CURRENCY] = currency.code
        }
    }

    private companion object {
        val KEY_CURRENCY = stringPreferencesKey("display_currency")
    }
}
