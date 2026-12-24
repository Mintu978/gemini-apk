package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.AppSettings
import com.example.data.model.GeminiModelOption
import com.example.data.model.PersonaPreset
import com.example.data.model.ThinkingBudgetOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "gemini_lite_settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val THINKING_BUDGET = stringPreferencesKey("thinking_budget")
        val SEARCH_GROUNDING = booleanPreferencesKey("search_grounding")
        val STREAMING = booleanPreferencesKey("streaming")
        val FOLLOW_UPS = booleanPreferencesKey("follow_ups")
        val AUTO_SPEAK_VOICE = booleanPreferencesKey("auto_speak_voice")
        val PERSONA_PRESET = stringPreferencesKey("persona_preset")
        val CUSTOM_PROMPT = stringPreferencesKey("custom_prompt")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val budget = runCatching {
            ThinkingBudgetOption.valueOf(prefs[Keys.THINKING_BUDGET] ?: ThinkingBudgetOption.HIGH.name)
        }.getOrDefault(ThinkingBudgetOption.HIGH)
        val storedRepo = prefs[Keys.GITHUB_REPO].orEmpty().trim()
        AppSettings(
            defaultModel = GeminiModelOption.fromId(prefs[Keys.DEFAULT_MODEL]),
            thinkingBudget = budget,
            searchGroundingEnabled = prefs[Keys.SEARCH_GROUNDING] ?: false,
            streamingEnabled = prefs[Keys.STREAMING] ?: true,
            followUpsEnabled = prefs[Keys.FOLLOW_UPS] ?: true,
            autoSpeakVoiceMode = prefs[Keys.AUTO_SPEAK_VOICE] ?: true,
            personaPreset = PersonaPreset.fromId(prefs[Keys.PERSONA_PRESET]),
            customSystemInstruction = prefs[Keys.CUSTOM_PROMPT].orEmpty(),
            githubRepo = storedRepo.ifBlank { BuildConfig.GITHUB_REPO },
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true
        )
    }

    suspend fun updateDefaultModel(model: GeminiModelOption) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_MODEL] = model.id }
    }

    suspend fun setThinkingBudget(budget: ThinkingBudgetOption) {
        context.settingsDataStore.edit { it[Keys.THINKING_BUDGET] = budget.name }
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

    suspend fun setAutoSpeakVoice(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SPEAK_VOICE] = enabled }
    }

    suspend fun setPersonaPreset(preset: PersonaPreset) {
        context.settingsDataStore.edit { it[Keys.PERSONA_PRESET] = preset.id }
    }

    suspend fun setCustomPrompt(prompt: String) {
        context.settingsDataStore.edit { it[Keys.CUSTOM_PROMPT] = prompt.trim() }
    }

    suspend fun setGithubRepo(repo: String) {
        context.settingsDataStore.edit { it[Keys.GITHUB_REPO] = repo.trim() }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }
}
