package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.InteractiveSoundType
import com.example.domain.model.StorySoundCue
import com.example.domain.service.StorySoundCuesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.soundCuesDataStore: DataStore<Preferences> by preferencesDataStore(name = "historias_sound_cues")

class StorySoundCuesStore(private val context: Context) : StorySoundCuesRepository {
    private object Keys {
        val CUES_JSON = stringPreferencesKey("story_sound_cues_json")
        fun migratedKey(userId: String) = androidx.datastore.preferences.core.booleanPreferencesKey("cloud_migrated_$userId")
    }

    override val allSoundCues: Flow<Map<String, List<StorySoundCue>>> =
        context.soundCuesDataStore.data.map { prefs ->
            decodeAll(prefs[Keys.CUES_JSON].orEmpty())
        }

    suspend fun getAllOnce(): Map<String, List<StorySoundCue>> {
        var result: Map<String, List<StorySoundCue>> = emptyMap()
        context.soundCuesDataStore.edit { prefs ->
            result = decodeAll(prefs[Keys.CUES_JSON].orEmpty())
        }
        return result
    }

    suspend fun replaceAll(map: Map<String, List<StorySoundCue>>) {
        context.soundCuesDataStore.edit { prefs ->
            val normalized = map.mapValues { (_, list) -> sortCues(list) }.filterValues { it.isNotEmpty() }
            prefs[Keys.CUES_JSON] = encodeAll(normalized)
        }
    }

    suspend fun isCloudMigrated(userId: String): Boolean {
        var done = false
        context.soundCuesDataStore.edit { prefs ->
            done = prefs[Keys.migratedKey(userId)] ?: false
        }
        return done
    }

    suspend fun markCloudMigrated(userId: String) {
        context.soundCuesDataStore.edit { prefs ->
            prefs[Keys.migratedKey(userId)] = true
        }
    }

    override suspend fun addCue(cue: StorySoundCue) {
        if (cue.storyId.isBlank()) return
        context.soundCuesDataStore.edit { prefs ->
            val map = decodeAll(prefs[Keys.CUES_JSON].orEmpty()).toMutableMap()
            val list = map[cue.storyId].orEmpty().toMutableList()
            list.add(cue)
            map[cue.storyId] = sortCues(list)
            prefs[Keys.CUES_JSON] = encodeAll(map)
        }
    }

    override suspend fun replaceForStory(storyId: String, cues: List<StorySoundCue>) {
        if (storyId.isBlank()) return
        context.soundCuesDataStore.edit { prefs ->
            val map = decodeAll(prefs[Keys.CUES_JSON].orEmpty()).toMutableMap()
            if (cues.isEmpty()) {
                map.remove(storyId)
            } else {
                map[storyId] = sortCues(cues)
            }
            prefs[Keys.CUES_JSON] = encodeAll(map)
        }
    }

    override suspend fun deleteCue(storyId: String, cueId: String) {
        if (storyId.isBlank() || cueId.isBlank()) return
        context.soundCuesDataStore.edit { prefs ->
            val map = decodeAll(prefs[Keys.CUES_JSON].orEmpty()).toMutableMap()
            val updated = map[storyId].orEmpty().filterNot { it.id == cueId }
            if (updated.isEmpty()) map.remove(storyId) else map[storyId] = updated
            prefs[Keys.CUES_JSON] = encodeAll(map)
        }
    }

    override suspend fun clearForStory(storyId: String) {
        if (storyId.isBlank()) return
        context.soundCuesDataStore.edit { prefs ->
            val map = decodeAll(prefs[Keys.CUES_JSON].orEmpty()).toMutableMap()
            map.remove(storyId)
            prefs[Keys.CUES_JSON] = encodeAll(map)
        }
    }

    companion object {
        private fun sortCues(cues: List<StorySoundCue>): List<StorySoundCue> =
            cues.sortedWith(compareBy({ it.chapterIndex }, { it.sentenceIndex }, { it.id }))

        internal fun encodeAll(map: Map<String, List<StorySoundCue>>): String {
            val root = JSONObject()
            map.forEach { (storyId, cues) ->
                val array = JSONArray()
                cues.forEach { cue ->
                    array.put(
                        JSONObject().apply {
                            put("id", cue.id)
                            put("storyId", cue.storyId)
                            put("chapterIndex", cue.chapterIndex)
                            put("sentenceIndex", cue.sentenceIndex)
                            put("soundType", cue.soundType.name)
                            put("label", cue.label)
                            put("triggerPhrase", cue.triggerPhrase)
                        }
                    )
                }
                root.put(storyId, array)
            }
            return root.toString()
        }

        internal fun decodeAll(raw: String): Map<String, List<StorySoundCue>> {
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val result = mutableMapOf<String, List<StorySoundCue>>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val storyId = keys.next()
                    val array = root.optJSONArray(storyId) ?: continue
                    val list = buildList {
                        for (i in 0 until array.length()) {
                            val obj = array.optJSONObject(i) ?: continue
                            val soundType = InteractiveSoundType.fromNameOrNull(obj.optString("soundType"))
                                ?: continue
                            val id = obj.optString("id").trim()
                            if (id.isEmpty()) continue
                            add(
                                StorySoundCue(
                                    id = id,
                                    storyId = obj.optString("storyId", storyId).ifBlank { storyId },
                                    chapterIndex = obj.optInt("chapterIndex", 0).coerceAtLeast(0),
                                    sentenceIndex = obj.optInt("sentenceIndex", 0).coerceAtLeast(0),
                                    soundType = soundType,
                                    label = obj.optString("label", soundType.labelPt).ifBlank { soundType.labelPt },
                                    triggerPhrase = obj.optString("triggerPhrase", "")
                                )
                            )
                        }
                    }
                    if (list.isNotEmpty()) {
                        result[storyId] = sortCues(list)
                    }
                }
                result.toMap()
            }.getOrDefault(emptyMap())
        }
    }
}
