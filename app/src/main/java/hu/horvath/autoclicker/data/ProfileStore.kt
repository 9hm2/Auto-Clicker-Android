package hu.horvath.autoclicker.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.profileDataStore by preferencesDataStore(name = "profiles")

/** Profilok mentése/betöltése: JSON lista egyetlen DataStore kulcsban. */
class ProfileStore(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val profiles: Flow<List<Profile>> = context.profileDataStore.data
        .map { prefs -> decode(prefs[KEY_PROFILES]) }

    val activeProfileName: Flow<String> = context.profileDataStore.data
        .map { prefs -> prefs[KEY_ACTIVE] ?: Profile.DEFAULT_NAME }

    suspend fun loadActiveProfile(): Profile {
        val name = activeProfileName.first()
        return profiles.first().firstOrNull { it.name == name } ?: Profile(name)
    }

    /** Beszúrás vagy felülírás név szerint. */
    suspend fun saveProfile(profile: Profile) {
        context.profileDataStore.edit { prefs ->
            val current = decode(prefs[KEY_PROFILES])
            val updated = current.filterNot { it.name == profile.name } + profile
            prefs[KEY_PROFILES] = json.encodeToString(updated)
        }
    }

    suspend fun deleteProfile(name: String) {
        context.profileDataStore.edit { prefs ->
            val updated = decode(prefs[KEY_PROFILES]).filterNot { it.name == name }
            prefs[KEY_PROFILES] = json.encodeToString(updated)
            if (prefs[KEY_ACTIVE] == name) {
                prefs.remove(KEY_ACTIVE)
            }
        }
    }

    suspend fun renameProfile(oldName: String, newName: String) {
        if (newName.isBlank() || oldName == newName) return
        context.profileDataStore.edit { prefs ->
            val current = decode(prefs[KEY_PROFILES])
            if (current.any { it.name == newName }) return@edit
            val updated = current.map { if (it.name == oldName) it.copy(name = newName) else it }
            prefs[KEY_PROFILES] = json.encodeToString(updated)
            if (prefs[KEY_ACTIVE] == oldName) {
                prefs[KEY_ACTIVE] = newName
            }
        }
    }

    suspend fun setActiveProfile(name: String) {
        context.profileDataStore.edit { prefs -> prefs[KEY_ACTIVE] = name }
    }

    private fun decode(raw: String?): List<Profile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<Profile>>(raw) }.getOrDefault(emptyList())
    }

    private companion object {
        val KEY_PROFILES = stringPreferencesKey("profiles_json")
        val KEY_ACTIVE = stringPreferencesKey("active_profile")
    }
}
