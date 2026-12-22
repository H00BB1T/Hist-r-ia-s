package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ParentVoiceRecording
import com.example.domain.service.ParentVoiceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.parentVoiceDataStore: DataStore<Preferences> by preferencesDataStore(name = "historias_parent_voice")

class ParentVoiceStore(private val context: Context) : ParentVoiceRepository {
    private object Keys {
        val RECORDINGS_JSON = stringPreferencesKey("parent_voice_recordings_json")
    }

    override val allRecordings: Flow<Map<String, ParentVoiceRecording>> =
        context.parentVoiceDataStore.data.map { prefs ->
            decodeAll(prefs[Keys.RECORDINGS_JSON].orEmpty())
        }

    override suspend fun saveRecording(recording: ParentVoiceRecording) {
        if (recording.storyId.isBlank() || recording.filePath.isBlank()) return
        context.parentVoiceDataStore.edit { prefs ->
            val map = decodeAll(prefs[Keys.RECORDINGS_JSON].orEmpty()).toMutableMap()
            map[recording.storageKey] = recording
            prefs[Keys.RECORDINGS_JSON] = encodeAll(map)
        }
    }

    override suspend fun deleteRecording(storageKey: String) {
        if (storageKey.isBlank()) return
        context.parentVoiceDataStore.edit { prefs ->
            val map = decodeAll(prefs[Keys.RECORDINGS_JSON].orEmpty()).toMutableMap()
            map.remove(storageKey)
            prefs[Keys.RECORDINGS_JSON] = encodeAll(map)
        }
    }

    companion object {
        internal fun encodeAll(map: Map<String, ParentVoiceRecording>): String {
            val root = JSONObject()
            map.forEach { (key, rec) ->
                root.put(
                    key,
                    JSONObject().apply {
                        put("storyId", rec.storyId)
                        put("chapterIndex", rec.chapterIndex)
                        put("filePath", rec.filePath)
                        put("durationSec", rec.durationSec)
                        put("recordedByLabel", rec.recordedByLabel)
                        put("recordedAtEpochMs", rec.recordedAtEpochMs)
                    }
                )
            }
            return root.toString()
        }

        internal fun decodeAll(raw: String): Map<String, ParentVoiceRecording> {
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val out = mutableMapOf<String, ParentVoiceRecording>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    val storyId = obj.optString("storyId").trim()
                    val path = obj.optString("filePath").trim()
                    if (storyId.isEmpty() || path.isEmpty()) continue
                    out[key] = ParentVoiceRecording(
                        storyId = storyId,
                        chapterIndex = obj.optInt("chapterIndex", 0).coerceAtLeast(0),
                        filePath = path,
                        durationSec = obj.optInt("durationSec", 0).coerceAtLeast(0),
                        recordedByLabel = obj.optString("recordedByLabel", "Mamãe/Papai").ifBlank { "Mamãe/Papai" },
                        recordedAtEpochMs = obj.optLong("recordedAtEpochMs", 0L)
                    )
                }
                out.toMap()
            }.getOrDefault(emptyMap())
        }
    }
}
