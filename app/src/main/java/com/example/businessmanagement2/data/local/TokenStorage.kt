package com.example.businessmanagement2.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_tokens")

@Singleton
class TokenStorage @Inject constructor(@ApplicationContext private val context: Context) {

    private object PreferencesKeys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val ACTIVE_BUSINESS_ID = stringPreferencesKey("active_business_id")
    }

    @Volatile
    var cachedAccessToken: String? = null
        private set

    @Volatile
    var cachedRefreshToken: String? = null
        private set

    @Volatile
    var cachedActiveBusinessId: String? = null
        private set

    val accessTokenFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            val token = preferences[PreferencesKeys.ACCESS_TOKEN]
            cachedAccessToken = token
            token
        }

    val refreshTokenFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            val token = preferences[PreferencesKeys.REFRESH_TOKEN]
            cachedRefreshToken = token
            token
        }

    val activeBusinessIdFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            val id = preferences[PreferencesKeys.ACTIVE_BUSINESS_ID]
            cachedActiveBusinessId = id
            id
        }

    suspend fun getActiveBusinessId(): String? {
        return cachedActiveBusinessId ?: activeBusinessIdFlow.first()
    }

    suspend fun saveTokens(accessToken: String, refreshToken: String) {
        cachedAccessToken = accessToken
        cachedRefreshToken = refreshToken
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ACCESS_TOKEN] = accessToken
            preferences[PreferencesKeys.REFRESH_TOKEN] = refreshToken
        }
    }

    suspend fun saveActiveBusinessId(businessId: String) {
        cachedActiveBusinessId = businessId
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ACTIVE_BUSINESS_ID] = businessId
        }
    }

    suspend fun clearActiveBusinessId() {
        cachedActiveBusinessId = null
        context.dataStore.edit { preferences ->
            preferences.remove(PreferencesKeys.ACTIVE_BUSINESS_ID)
        }
    }

    suspend fun clearTokens() {
        cachedAccessToken = null
        cachedRefreshToken = null
        cachedActiveBusinessId = null
        context.dataStore.edit { preferences ->
            preferences.remove(PreferencesKeys.ACCESS_TOKEN)
            preferences.remove(PreferencesKeys.REFRESH_TOKEN)
            preferences.remove(PreferencesKeys.ACTIVE_BUSINESS_ID)
        }
    }
}
