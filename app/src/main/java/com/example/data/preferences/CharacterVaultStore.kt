package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.SavedCharacter
import com.example.domain.service.CharacterVaultRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.characterVaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "historias_character_vault")

class CharacterVaultStore(private val context: Context) : CharacterVaultRepository {
    private object Keys {
        val CHARACTERS_JSON = stringPreferencesKey("saved_characters_json")
        fun migratedKey(userId: String) = androidx.datastore.preferences.core.booleanPreferencesKey("cloud_migrated_$userId")
    }

    override val characters: Flow<List<SavedCharacter>> =
        context.characterVaultDataStore.data.map { prefs ->
            decodeAll(prefs[Keys.CHARACTERS_JSON].orEmpty())
        }

    suspend fun getAllOnce(): List<SavedCharacter> {
        var result: List<SavedCharacter> = emptyList()
        context.characterVaultDataStore.edit { prefs ->
            result = decodeAll(prefs[Keys.CHARACTERS_JSON].orEmpty())
        }
        return result
    }

    suspend fun replaceAll(list: List<SavedCharacter>) {
        context.characterVaultDataStore.edit { prefs ->
            prefs[Keys.CHARACTERS_JSON] = encodeAll(list)
        }
    }

    suspend fun isCloudMigrated(userId: String): Boolean {
        var done = false
        context.characterVaultDataStore.edit { prefs ->
            done = prefs[Keys.migratedKey(userId)] ?: false
        }
        return done
    }

    suspend fun markCloudMigrated(userId: String) {
        context.characterVaultDataStore.edit { prefs ->
            prefs[Keys.migratedKey(userId)] = true
        }
    }

    override suspend fun upsertCharacter(character: SavedCharacter) {
        if (character.name.isBlank()) return
        context.characterVaultDataStore.edit { prefs ->
            val current = decodeAll(prefs[Keys.CHARACTERS_JSON].orEmpty()).toMutableList()
            val idx = current.indexOfFirst { it.id == character.id }
            if (idx >= 0) current[idx] = character else current.add(0, character)
            prefs[Keys.CHARACTERS_JSON] = encodeAll(current)
        }
    }

    override suspend fun deleteCharacter(characterId: String) {
        if (characterId.isBlank()) return
        context.characterVaultDataStore.edit { prefs ->
            val updated = decodeAll(prefs[Keys.CHARACTERS_JSON].orEmpty()).filterNot { it.id == characterId }
            prefs[Keys.CHARACTERS_JSON] = encodeAll(updated)
        }
    }

    companion object {
        internal fun encodeAll(list: List<SavedCharacter>): String {
            val arr = JSONArray()
            list.forEach { ch ->
                arr.put(
                    JSONObject().apply {
                        put("id", ch.id)
                        put("name", ch.name)
                        put("speciesOrRole", ch.speciesOrRole)
                        put("appearance", ch.appearance)
                        put("personality", ch.personality)
                        put("catchphrase", ch.catchphrase)
                        put("createdAtEpochMs", ch.createdAtEpochMs)
                    }
                )
            }
            return arr.toString()
        }

        internal fun decodeAll(raw: String): List<SavedCharacter> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val name = obj.optString("name").trim()
                        if (id.isEmpty() || name.isEmpty()) continue
                        add(
                            SavedCharacter(
                                id = id,
                                name = name,
                                speciesOrRole = obj.optString("speciesOrRole", "").trim(),
                                appearance = obj.optString("appearance", "").trim(),
                                personality = obj.optString("personality", "").trim(),
                                catchphrase = obj.optString("catchphrase", "").trim(),
                                createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L)
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
