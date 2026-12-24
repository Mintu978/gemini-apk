package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.GeminiModelOption
import com.example.data.model.PersonaPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "gemini_lite_settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val SEARCH_GROUNDING = booleanPreferencesKey("search_grounding")
        val STREAMING = booleanPreferencesKey("streaming")
        val FOLLOW_UPS = booleanPreferencesKey("follow_ups")
        val PERSONA_PRESET = stringPreferencesKey("persona_preset")
        val CUSTOM_PROMPT = stringPreferencesKey("custom_prompt")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            defaultModel = GeminiModelOption.fromId(prefs[Keys.DEFAULT_MODEL]),
            searchGroundingEnabled = prefs[Keys.SEARCH_GROUNDING] ?: true,
            streamingEnabled = prefs[Keys.STREAMING] ?: true,
            followUpsEnabled = prefs[Keys.FOLLOW_UPS] ?: true,
            personaPreset = PersonaPreset.fromId(prefs[Keys.PERSONA_PRESET]),
            customSystemInstruction = prefs[Keys.CUSTOM_PROMPT].orEmpty()
        )
    }

    suspend fun updateDefaultModel(model: GeminiModelOption) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_MODEL] = model.id }
    }

    suspend fun setSearchGrounding(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SEARCH_GROUNDING] = enabled }
    }

    suspend fun setStreaming(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.STREAMING] = enabled }
    }

    suspend fun setFollowUps(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.FOLLOW_UPS] = enabled }
    }

    suspend fun setPersonaPreset(preset: PersonaPreset) {
        context.settingsDataStore.edit { it[Keys.PERSONA_PRESET] = preset.id }
    }

    suspend fun setCustomPrompt(prompt: String) {
        context.settingsDataStore.edit { it[Keys.CUSTOM_PROMPT] = prompt.trim() }
    }
}
