package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AnimationCameraMotion
import com.example.domain.model.AnimationMood
import com.example.domain.model.AnimationParticleType
import com.example.domain.model.AnimationPropType
import com.example.domain.model.AnimationSceneSpec
import com.example.domain.model.AnimationTransitionType
import com.example.domain.model.StoryAnimationRecord
import com.example.domain.model.WeeklyAnimationUsage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.animationDataStore: DataStore<Preferences> by preferencesDataStore(name = "historias_animations")

interface StoryAnimationRepository {
    val animations: Flow<Map<String, StoryAnimationRecord>>
    val weeklyUsage: Flow<WeeklyAnimationUsage>
    suspend fun saveAnimation(record: StoryAnimationRecord)
    suspend fun recordUsage(isFullStory: Boolean, nowEpochMs: Long = System.currentTimeMillis())
    suspend fun deleteForStory(storyId: String)
}

class StoryAnimationStore(private val context: Context) : StoryAnimationRepository {
    private object Keys {
        val RECORDS_JSON = stringPreferencesKey("animation_records_json")
        val WEEK_RESET_MS = longPreferencesKey("animation_week_reset_ms")
        val CHAPTER_USED = intPreferencesKey("chapter_animations_used")
        val FULL_STORY_USED = intPreferencesKey("full_story_animations_used")
    }

    override val animations: Flow<Map<String, StoryAnimationRecord>> =
        context.animationDataStore.data.map { prefs ->
            decodeRecords(prefs[Keys.RECORDS_JSON].orEmpty())
        }

    override val weeklyUsage: Flow<WeeklyAnimationUsage> =
        context.animationDataStore.data.map { prefs ->
            normalizeUsage(
                resetMs = prefs[Keys.WEEK_RESET_MS] ?: 0L,
                chapterUsed = prefs[Keys.CHAPTER_USED] ?: 0,
                fullUsed = prefs[Keys.FULL_STORY_USED] ?: 0,
                nowEpochMs = System.currentTimeMillis()
            )
        }

    override suspend fun saveAnimation(record: StoryAnimationRecord) {
        if (record.storyId.isBlank() || record.scenes.isEmpty()) return
        context.animationDataStore.edit { prefs ->
            val current = decodeRecords(prefs[Keys.RECORDS_JSON].orEmpty()).toMutableMap()
            current[record.storageKey] = record
            prefs[Keys.RECORDS_JSON] = encodeRecords(current)
        }
    }

    override suspend fun recordUsage(isFullStory: Boolean, nowEpochMs: Long) {
        context.animationDataStore.edit { prefs ->
            val normalized = normalizeUsage(
                resetMs = prefs[Keys.WEEK_RESET_MS] ?: 0L,
                chapterUsed = prefs[Keys.CHAPTER_USED] ?: 0,
                fullUsed = prefs[Keys.FULL_STORY_USED] ?: 0,
                nowEpochMs = nowEpochMs
            )
            prefs[Keys.WEEK_RESET_MS] = if (normalized.weekResetEpochMs <= 0L) nowEpochMs else normalized.weekResetEpochMs
            if (isFullStory) {
                prefs[Keys.FULL_STORY_USED] = normalized.fullStoryAnimationsUsed + 1
                prefs[Keys.CHAPTER_USED] = normalized.chapterAnimationsUsed
            } else {
                prefs[Keys.CHAPTER_USED] = normalized.chapterAnimationsUsed + 1
                prefs[Keys.FULL_STORY_USED] = normalized.fullStoryAnimationsUsed
            }
        }
    }

    override suspend fun deleteForStory(storyId: String) {
        if (storyId.isBlank()) return
        context.animationDataStore.edit { prefs ->
            val current = decodeRecords(prefs[Keys.RECORDS_JSON].orEmpty())
                .filterValues { it.storyId != storyId }
            prefs[Keys.RECORDS_JSON] = encodeRecords(current)
        }
    }

    companion object {
        private const val ONE_WEEK_MS = 7L * 24L * 60L * 60L * 1000L

        internal fun normalizeUsage(
            resetMs: Long,
            chapterUsed: Int,
            fullUsed: Int,
            nowEpochMs: Long
        ): WeeklyAnimationUsage {
            return if (resetMs <= 0L || (nowEpochMs - resetMs) >= ONE_WEEK_MS) {
                WeeklyAnimationUsage(
                    weekResetEpochMs = nowEpochMs,
                    chapterAnimationsUsed = 0,
                    fullStoryAnimationsUsed = 0
                )
            } else {
                WeeklyAnimationUsage(
                    weekResetEpochMs = resetMs,
                    chapterAnimationsUsed = chapterUsed.coerceAtLeast(0),
                    fullStoryAnimationsUsed = fullUsed.coerceAtLeast(0)
                )
            }
        }

        internal fun encodeRecords(map: Map<String, StoryAnimationRecord>): String {
            val root = JSONObject()
            map.forEach { (key, record) ->
                val scenesArr = JSONArray()
                record.scenes.forEach { scene ->
                    scenesArr.put(
                        JSONObject().apply {
                            put("chapterIndex", scene.chapterIndex)
                            put("title", scene.title)
                            put("mood", scene.mood.name)
                            put("cameraMotion", scene.cameraMotion.name)
                            put("particleType", scene.particleType.name)
                            put("propType", scene.propType.name)
                            put("transition", scene.transition.name)
                            put("beats", JSONArray(scene.beats))
                            put("suggestedSoundId", scene.suggestedSoundId)
                            put("durationSeconds", scene.durationSeconds)
                        }
                    )
                }
                root.put(
                    key,
                    JSONObject().apply {
                        put("storyId", record.storyId)
                        put("isFullStory", record.isFullStory)
                        put("chapterIndex", record.chapterIndex)
                        put("createdAtEpochMs", record.createdAtEpochMs)
                        put("scenes", scenesArr)
                    }
                )
            }
            return root.toString()
        }

        internal fun decodeRecords(raw: String): Map<String, StoryAnimationRecord> {
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val out = mutableMapOf<String, StoryAnimationRecord>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    val storyId = obj.optString("storyId").trim()
                    if (storyId.isEmpty()) continue
                    val scenesArr = obj.optJSONArray("scenes") ?: continue
                    val scenes = buildList {
                        for (i in 0 until scenesArr.length()) {
                            val s = scenesArr.optJSONObject(i) ?: continue
                            val beatsArr = s.optJSONArray("beats")
                            val beats = buildList {
                                if (beatsArr != null) {
                                    for (j in 0 until beatsArr.length()) {
                                        val b = beatsArr.optString(j).trim()
                                        if (b.isNotEmpty()) add(b)
                                    }
                                }
                            }
                            add(
                                AnimationSceneSpec(
                                    chapterIndex = s.optInt("chapterIndex", i).coerceAtLeast(0),
                                    title = s.optString("title", "Cena ${i + 1}").ifBlank { "Cena ${i + 1}" },
                                    mood = AnimationMood.fromRaw(s.optString("mood")),
                                    cameraMotion = AnimationCameraMotion.fromRaw(s.optString("cameraMotion")),
                                    particleType = AnimationParticleType.fromRaw(s.optString("particleType")),
                                    propType = AnimationPropType.fromRaw(s.optString("propType")),
                                    transition = AnimationTransitionType.fromRaw(s.optString("transition")),
                                    beats = beats,
                                    suggestedSoundId = s.optString("suggestedSoundId", "").trim(),
                                    durationSeconds = s.optInt("durationSeconds", 10).coerceIn(7, 16)
                                )
                            )
                        }
                    }
                    if (scenes.isNotEmpty()) {
                        val isFullStory = obj.optBoolean("isFullStory", false)
                        val chapterIndex = obj.optInt("chapterIndex", if (isFullStory) -1 else 0)
                        out[key] = StoryAnimationRecord(
                            storyId = storyId,
                            isFullStory = isFullStory,
                            chapterIndex = chapterIndex,
                            scenes = scenes,
                            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L)
                        )
                    }
                }
                out.toMap()
            }.getOrDefault(emptyMap())
        }
    }
}
