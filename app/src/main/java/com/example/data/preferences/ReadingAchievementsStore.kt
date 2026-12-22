package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ChildAchievementProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.achievementsDataStore: DataStore<Preferences> by preferencesDataStore(name = "historias_achievements")

interface ReadingAchievementsRepository {
    val allProgress: Flow<Map<String, ChildAchievementProgress>>
    suspend fun markStoryCompleted(childKey: String, storyId: String)
    suspend fun markQuizCompleted(childKey: String, storyId: String)
    suspend fun recordExploredWord(childKey: String, word: String)
    suspend fun incrementNarrationSession(childKey: String)
    suspend fun incrementSequelCreated(childKey: String)
}

class ReadingAchievementsStore(private val context: Context) : ReadingAchievementsRepository {
    private object Keys {
        val PROGRESS_JSON = stringPreferencesKey("child_achievements_json")
        fun migratedKey(userId: String) = androidx.datastore.preferences.core.booleanPreferencesKey("cloud_migrated_$userId")
    }

    override val allProgress: Flow<Map<String, ChildAchievementProgress>> =
        context.achievementsDataStore.data.map { prefs ->
            decodeAll(prefs[Keys.PROGRESS_JSON].orEmpty())
        }

    suspend fun getAllOnce(): Map<String, ChildAchievementProgress> {
        var result: Map<String, ChildAchievementProgress> = emptyMap()
        context.achievementsDataStore.edit { prefs ->
            result = decodeAll(prefs[Keys.PROGRESS_JSON].orEmpty())
        }
        return result
    }

    suspend fun replaceAll(map: Map<String, ChildAchievementProgress>) {
        context.achievementsDataStore.edit { prefs ->
            prefs[Keys.PROGRESS_JSON] = encodeAll(map)
        }
    }

    suspend fun isCloudMigrated(userId: String): Boolean {
        var done = false
        context.achievementsDataStore.edit { prefs ->
            done = prefs[Keys.migratedKey(userId)] ?: false
        }
        return done
    }

    suspend fun markCloudMigrated(userId: String) {
        context.achievementsDataStore.edit { prefs ->
            prefs[Keys.migratedKey(userId)] = true
        }
    }

    override suspend fun markStoryCompleted(childKey: String, storyId: String) {
        if (storyId.isBlank()) return
        updateChild(childKey) { current ->
            current.copy(completedStoryIds = current.completedStoryIds + storyId)
        }
    }

    override suspend fun markQuizCompleted(childKey: String, storyId: String) {
        if (storyId.isBlank()) return
        updateChild(childKey) { current ->
            current.copy(quizCompletedStoryIds = current.quizCompletedStoryIds + storyId)
        }
    }

    override suspend fun recordExploredWord(childKey: String, word: String) {
        val clean = word.trim().lowercase()
        if (clean.isBlank()) return
        updateChild(childKey) { current ->
            current.copy(exploredWords = current.exploredWords + clean)
        }
    }

    override suspend fun incrementNarrationSession(childKey: String) {
        updateChild(childKey) { current ->
            current.copy(narrationSessionsCount = current.narrationSessionsCount + 1)
        }
    }

    override suspend fun incrementSequelCreated(childKey: String) {
        updateChild(childKey) { current ->
            current.copy(sequelsCreatedCount = current.sequelsCreatedCount + 1)
        }
    }

    private suspend fun updateChild(
        childKey: String,
        transform: (ChildAchievementProgress) -> ChildAchievementProgress
    ) {
        val safeKey = childKey.ifBlank { "default_child" }
        context.achievementsDataStore.edit { prefs ->
            val currentMap = decodeAll(prefs[Keys.PROGRESS_JSON].orEmpty()).toMutableMap()
            val updated = transform(currentMap[safeKey] ?: ChildAchievementProgress())
            currentMap[safeKey] = updated
            prefs[Keys.PROGRESS_JSON] = encodeAll(currentMap)
        }
    }

    companion object {
        internal fun encodeAll(map: Map<String, ChildAchievementProgress>): String {
            val root = JSONObject()
            map.forEach { (key, value) ->
                val obj = JSONObject().apply {
                    put("completedStoryIds", JSONArray(value.completedStoryIds.toList()))
                    put("quizCompletedStoryIds", JSONArray(value.quizCompletedStoryIds.toList()))
                    put("exploredWords", JSONArray(value.exploredWords.toList()))
                    put("narrationSessionsCount", value.narrationSessionsCount)
                    put("sequelsCreatedCount", value.sequelsCreatedCount)
                }
                root.put(key, obj)
            }
            return root.toString()
        }

        internal fun decodeAll(raw: String): Map<String, ChildAchievementProgress> {
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val result = mutableMapOf<String, ChildAchievementProgress>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    result[key] = ChildAchievementProgress(
                        completedStoryIds = readStringSet(obj.optJSONArray("completedStoryIds")),
                        quizCompletedStoryIds = readStringSet(obj.optJSONArray("quizCompletedStoryIds")),
                        exploredWords = readStringSet(obj.optJSONArray("exploredWords")),
                        narrationSessionsCount = obj.optInt("narrationSessionsCount", 0),
                        sequelsCreatedCount = obj.optInt("sequelsCreatedCount", 0)
                    )
                }
                result.toMap()
            }.getOrDefault(emptyMap())
        }

        private fun readStringSet(array: JSONArray?): Set<String> {
            if (array == null) return emptySet()
            return buildSet {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }
    }
}
