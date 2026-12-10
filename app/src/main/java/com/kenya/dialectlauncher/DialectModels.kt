package com.kenya.dialectlauncher

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val Context.dataStore by preferencesDataStore(name = "dialect_prefs")

@Serializable
data class DialectPack(
    val meta: MetaInfo,
    val keyboard_config: KeyboardConfig,
    val launcher_tiles: Map<String, String>,
    val status_and_alerts: Map<String, String>,
    val onboarding_wizard: Map<String, String>,
    val subscription_prompt: Map<String, String>
)

@Serializable
data class MetaInfo(
    val dialect_id: String,
    val display_name: String,
    val english_name: String,
    val region_flavor: String,
    val version: String
)

@Serializable
data class KeyboardConfig(
    val extra_top_row_keys: List<String>,
    val spacebar_label: String,
    val enter_label: String,
    val quick_phrases: List<String>
)

object DialectRepository {
    private val jsonParser = Json { ignoreUnknownKeys = true }
    private val SELECTED_DIALECT = stringPreferencesKey("selected_dialect")

    fun loadAllDialects(context: Context): List<DialectPack> {
        val files = context.assets.list("dialects") ?: return emptyList()
        return files.filter { it.endsWith(".json") }.mapNotNull { fileName ->
            runCatching {
                val raw = context.assets.open("dialects/$fileName").bufferedReader().use { it.readText() }
                jsonParser.decodeFromString<DialectPack>(raw)
            }.getOrNull()
        }
    }

    fun getSelectedDialectId(context: Context): Flow<String?> {
        return context.dataStore.data.map { prefs -> prefs[SELECTED_DIALECT] }
    }

    suspend fun saveSelectedDialectId(context: Context, dialectId: String) {
        context.dataStore.edit { prefs -> prefs[SELECTED_DIALECT] = dialectId }
    }
}
