package com.patulod.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.patulodPreferences: DataStore<Preferences> by preferencesDataStore(name = "patulod")

/**
 * Small, non-sensitive choices kept on the phone with DataStore (stack.md §7).
 * Tokens never go here: they live in the Keystore-encrypted TokenStore.
 */
class AppPreferences(context: Context) {

    private val store = context.applicationContext.patulodPreferences

    /** The customer app's onboarding was seen once on this install; sign-in comes straight up after. */
    val onboardingSeen: Flow<Boolean> = store.data.map { it[ONBOARDING_SEEN] ?: false }

    suspend fun markOnboardingSeen() {
        store.edit { it[ONBOARDING_SEEN] = true }
    }

    /**
     * The rider's service area, as a service-area slug: the feed shows errands
     * that start or end there. Null shows every area.
     */
    val riderArea: Flow<String?> = store.data.map { it[RIDER_AREA] }

    suspend fun setRiderArea(slug: String?) {
        store.edit { prefs -> if (slug == null) prefs.remove(RIDER_AREA) else prefs[RIDER_AREA] = slug }
    }

    private companion object {
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
        val RIDER_AREA = stringPreferencesKey("rider_area")
    }
}
