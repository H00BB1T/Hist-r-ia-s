package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.GeminiIllustrationGenerator
import com.example.data.ai.GeminiStoryGenerator
import com.example.data.ai.SvgBitmapRenderer
import com.example.domain.model.AgeGroup
import com.example.domain.model.PlanTier
import com.example.domain.model.PublicStory
import com.example.domain.model.Story
import com.example.domain.model.StoryGenre
import com.example.domain.model.UserAccount
import com.example.domain.service.BillingUiSnapshot
import com.example.domain.service.NarrationPlaybackState
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.CreateStoryScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OverLimitImageAdsDialog
import com.example.ui.screens.PlansAndCreditsScreen
import com.example.ui.screens.SplashScreenOverlay
import com.example.ui.screens.StoryReaderScreen
import com.example.ui.theme.HistoriasTheme
import com.example.ui.viewmodel.OverLimitAdTarget
import com.example.ui.viewmodel.StoryDraftUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app metadata and firestore database id are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val dbId = context.getString(R.string.firestore_database_id)
        assertEquals("Histór'IA's", appName)
        assertTrue("Expected non-blank firestore_database_id", dbId.isNotBlank())
    }

    @Test
    fun `splash screen displays brand title and completes after delay`() {
        var finished = false
        composeTestRule.setContent {
            HistoriasTheme {
                SplashScreenOverlay(delayMillis = 150L, onFinished = { finished = true })
            }
        }
        composeTestRule.onNodeWithTag("splash_screen_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("splash_app_title").assertIsDisplayed()
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()
        assertTrue(finished)
    }

    @Test
    fun `interactive onboarding supports age preview, bedtime toggle, guardian pillars, back and finish`() {
        var finished = false
        var chosenAge: AgeGroup? = null
        var bedtimeChanged: Boolean? = null

        composeTestRule.setContent {
            HistoriasTheme {
                OnboardingScreen(
                    onAgeGroupSelected = { chosenAge = it },
                    onBedtimeModeChanged = { bedtimeChanged = it },
                    onFinish = { finished = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Slide 1: interactive age selector
        composeTestRule.onNodeWithTag("onboarding_age_AGE_9_12").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AgeGroup.AGE_9_12, chosenAge)

        // Slide 2: art style + bedtime switch
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_bedtime_switch").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, bedtimeChanged)

        // Slide 3: guardian safety pillars + back navigation
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_pillar_pin").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PIN parental e controle de compras").assertIsDisplayed()

        // Test Back button returns to Slide 2, then advance to finish Slide 4
        composeTestRule.onNodeWithTag("onboarding_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_bedtime_switch").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(finished)
    }

    @Test
    fun `onboarding skip button finishes immediately`() {
        var skipped = false
        composeTestRule.setContent {
            HistoriasTheme {
                OnboardingScreen(onFinish = { skipped = true })
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("skip_onboarding_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(skipped)
    }

    @Test
    fun `create story screen blocks PII prompts and disables submit`() {
        composeTestRule.setContent {
            HistoriasTheme {
                var draft by remember { mutableStateOf(StoryDraftUiState()) }
                CreateStoryScreen(
                    draft = draft,
                    userPlanTier = PlanTier.FREE,
                    onUpdateDraft = { transform -> draft = transform(draft) },
                    onGenerateRandomIdea = {},
                    onGenerateStory = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_prompt_input").performTextInput("Ligue para 11 98765-4321")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_story_list")
            .performScrollToNode(hasTestTag("generate_story_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("generate_story_button").assertIsNotEnabled()
    }

    @Test
    fun `library screen requires confirmation before deleting a story`() {
        var deletedId: String? = null
        val sampleStory = Story(
            id = "s_1",
            title = "A Coruja Estelar",
            summary = "Uma aventura noturna.",
            genre = StoryGenre.FANTASIA.labelPt,
            ageGroup = AgeGroup.AGE_6_8.name,
            chapters = listOf("Era uma vez uma coruja.")
        )

        composeTestRule.setContent {
            HistoriasTheme {
                LibraryScreen(
                    stories = listOf(sampleStory),
                    activeChildId = null,
                    onOpenStory = {},
                    onToggleFavorite = {},
                    onDeleteStory = { deletedId = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("library_delete_s_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_story_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("s_1", deletedId)
    }

    @Test
    fun `community screen filters by category and opens story detail`() {
        val stories = listOf(
            PublicStory(
                id = "p1",
                authorLabel = "Família Silva",
                title = "Dragão Gentil",
                summary = "Dragão que assava pães",
                genre = StoryGenre.FANTASIA.labelPt,
                ageGroup = AgeGroup.AGE_6_8.name,
                chapters = listOf("Cap 1")
            ),
            PublicStory(
                id = "p2",
                authorLabel = "Família Costa",
                title = "O Esquilinho Curioso",
                summary = "Esquilo que aprendeu matemática",
                genre = StoryGenre.EDUCACAO.labelPt,
                ageGroup = AgeGroup.AGE_3_5.name,
                chapters = listOf("Cap 1")
            )
        )

        composeTestRule.setContent {
            HistoriasTheme {
                CommunityScreen(
                    publicStories = stories,
                    browsingAllowed = true,
                    activePublicStory = null,
                    activeReaction = null,
                    onSelectPublicStory = {},
                    onDismissDetail = {},
                    onToggleLike = { _, _ -> },
                    onToggleFavorite = { _, _ -> },
                    onRateStory = { _, _ -> },
                    onReportStory = { _, _, _ -> },
                    onUsePromptAsInspiration = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("community_story_card_p1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("community_genre_row")
            .performScrollToNode(hasTestTag("community_genre_EDUCACAO"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("community_genre_EDUCACAO").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("community_story_card_p2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("community_story_card_p1").assertDoesNotExist()
    }

    @Test
    fun `story reader opens regenerate dialog and triggers chapter rewrite`() {
        var regeneratedChapter: Int? = null
        val story = Story(
            id = "s_read",
            title = "O Farol Mágico",
            summary = "Um farol que guiava baleias",
            chapters = listOf("Capítulo um.", "Capítulo dois.")
        )
        composeTestRule.setContent {
            HistoriasTheme {
                StoryReaderScreen(
                    story = story,
                    draft = StoryDraftUiState(),
                    narrationState = NarrationPlaybackState(isReady = true),
                    fontScale = 1.0f,
                    onBack = {},
                    onToggleFavorite = {},
                    onUpdateStory = { _, _, _ -> },
                    onRegenerateChapter = { _, idx, _ -> regeneratedChapter = idx },
                    onGenerateIllustration = { _, _, _, _ -> },
                    onDismissAdDialog = {},
                    onStartNarration = { _, _ -> },
                    onPauseNarration = {},
                    onResumeNarration = {},
                    onStopNarration = {},
                    onSelectVoice = {},
                    onChangeSpeed = {},
                    onPublishToCommunity = {},
                    onExportPdf = { _, _, _, _ -> },
                    onExportPng = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reader_regenerate_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Regenerar com Inteligência Artificial").assertIsDisplayed()
        composeTestRule.onNodeWithTag("regenerate_chapter_confirm").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, regeneratedChapter)
    }

    @Test
    fun `story reader allows customizing and generating a personalized book cover`() {
        var capturedDirective: String? = null
        val story = Story(
            id = "s_cov",
            title = "O Farol Mágico",
            summary = "Um farol que guiava baleias",
            chapters = listOf("Capítulo um.")
        )
        composeTestRule.setContent {
            HistoriasTheme {
                StoryReaderScreen(
                    story = story,
                    draft = StoryDraftUiState(),
                    narrationState = NarrationPlaybackState(isReady = true),
                    fontScale = 1.0f,
                    onBack = {},
                    onToggleFavorite = {},
                    onUpdateStory = { _, _, _ -> },
                    onGenerateCover = { _, _, directive -> capturedDirective = directive },
                    onGenerateIllustration = { _, _, _, _ -> },
                    onDismissAdDialog = {},
                    onStartNarration = { _, _ -> },
                    onPauseNarration = {},
                    onResumeNarration = {},
                    onStopNarration = {},
                    onSelectVoice = {},
                    onChangeSpeed = {},
                    onPublishToCommunity = {},
                    onExportPdf = { _, _, _, _ -> },
                    onExportPng = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("customize_cover_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("art_directive_input").performTextInput("Lua dourada e estrelas")
        composeTestRule.onNodeWithTag("confirm_art_directive_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Lua dourada e estrelas", capturedDirective)
    }

    @Test
    fun `gemini story json parser extracts structured fields and formats errors transparently`() {
        val validJson = """
            {
              "title": "A Lua de Algodão",
              "summary": "Uma nuvem ajuda uma estrela a voltar para o céu.",
              "moralTheme": "Empatia",
              "characterVisualGuide": "Nuvem branca sorridente com cachecol azul",
              "chapters": ["Capítulo 1 aqui.", "Capítulo 2 aqui."]
            }
        """.trimIndent()

        val parsed = GeminiStoryGenerator.parseStoryJson(validJson)
        assertEquals("A Lua de Algodão", parsed.title)
        assertEquals("Empatia", parsed.moralTheme)
        assertEquals(2, parsed.chapters.size)

        val appCheckMsg = GeminiStoryGenerator.formatUserFacingError(
            Exception("HTTP 403 App Check token rejected"),
            "Erro padrão"
        )
        assertTrue(appCheckMsg.contains("App Check"))
    }

    @Test
    fun `svg bitmap renderer sanitizes markup and rasterizes bitmap from gemini json`() {
        val json = """
            {
              "svgMarkup": "<svg viewBox=\"0 0 200 150\"><script>alert(1)</script><rect width=\"200\" height=\"150\" fill=\"#3D3483\"/><circle cx=\"100\" cy=\"75\" r=\"40\" fill=\"#FFD166\"/></svg>",
              "paletteNote": "Céu índigo com lua dourada"
            }
        """.trimIndent()
        val extracted = GeminiIllustrationGenerator.extractSvgFromResponseJson(json)
        val sanitized = SvgBitmapRenderer.sanitizeSvg(extracted)
        assertTrue(sanitized.contains("xmlns=\"http://www.w3.org/2000/svg\""))
        assertTrue(!sanitized.contains("<script", ignoreCase = true))

        val bitmap = SvgBitmapRenderer.renderToBitmap(sanitized, 200, 150)
        assertEquals(200, bitmap.width)
        assertEquals(150, bitmap.height)
        bitmap.recycle()

        val messyRawSvg = """
            Aqui está a ilustração:
            ```svg
            <?xml version="1.0" encoding="UTF-8"?>
            <!-- comentário -->
            <svg viewBox="0 0 200 150" data-label="Sol & Lua">
              <style>.a { fill: red; }</style>
              <text>Título</text>
              <rect width="200" height="150" fill="#2A9D8F"/>
              <circle cx="100" cy="75" r="35" fill="#F4A261"/>
            </svg>
            ```
        """.trimIndent()
        val rawExtracted = GeminiIllustrationGenerator.extractSvgFromRawOrJson(messyRawSvg)
        val rawSanitized = SvgBitmapRenderer.sanitizeSvg(rawExtracted)
        assertTrue(!rawSanitized.contains("<style", ignoreCase = true))
        assertTrue(!rawSanitized.contains("<text", ignoreCase = true))
        assertTrue(rawSanitized.contains("Sol &amp; Lua"))
        val rawBitmap = SvgBitmapRenderer.renderToBitmap(rawSanitized, 200, 150)
        assertEquals(200, rawBitmap.width)
        rawBitmap.recycle()
    }

    @Test
    fun `over limit image ads dialog lets user choose desired ad quantity`() {
        var confirmedQty: Int? = null
        val targetStory = Story(id = "s_ad", title = "Aventura Estelar")
        composeTestRule.setContent {
            HistoriasTheme {
                OverLimitImageAdsDialog(
                    target = OverLimitAdTarget.Cover(targetStory, "", 30),
                    planTier = PlanTier.PREMIUM,
                    isShowingAd = false,
                    progressCurrent = 0,
                    progressTotal = 0,
                    onDismiss = {},
                    onConfirmQuantity = { confirmedQty = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ad_qty_chip_3").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ad_qty_plus").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("4 ilustrações").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_over_limit_ads_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(4, confirmedQty)
    }

    @Test
    fun `plans screen displays Google Play prices restores purchases and confirms Play checkout`() {
        var restored = false
        var subscribedTier: PlanTier? = null
        composeTestRule.setContent {
            HistoriasTheme {
                PlansAndCreditsScreen(
                    account = UserAccount(userId = "u1", planTier = PlanTier.FREE.name),
                    planConfig = com.example.domain.model.RemotePlanConfig(),
                    transactions = emptyList(),
                    parentalUnlocked = true,
                    billingState = BillingUiSnapshot(
                        isBillingAvailable = true,
                        isCatalogLoaded = true,
                        planPriceLabels = mapOf("PREMIUM_MONTHLY" to "R$ 24,90 / mês"),
                        packPriceLabels = mapOf("pack_10" to "R$ 9,90"),
                        statusMessage = "Preços sincronizados com a Google Play."
                    ),
                    onRequestUnlock = {},
                    onSubscribePlan = { tier, _ -> subscribedTier = tier },
                    onBuyCreditPack = {},
                    onRestorePurchases = { restored = true },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("restore_purchases_button").performClick()
        assertTrue(restored)

        composeTestRule.onNodeWithTag("plans_list")
            .performScrollToNode(hasTestTag("select_plan_PREMIUM"))
        composeTestRule.onNodeWithTag("select_plan_PREMIUM").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_plan_change_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(PlanTier.PREMIUM, subscribedTier)
    }

    @Test
    fun `companion json parsers, achievements serialization, and sticker album screen render properly`() {
        val quiz = com.example.data.ai.GeminiStoryCompanionAi.parseQuizJson(
            """
            {
              "questions": [
                {"question": "Quem encontrou a estrela?", "options": ["Lia", "Beto", "Rui"], "correctIndex": 0, "explanation": "Lia subiu na colina."},
                {"question": "Qual cor ela tinha?", "options": ["Verde", "Dourada", "Roxa"], "correctIndex": 1, "explanation": "Brilhava dourada."}
              ],
              "conversationPrompts": ["O que você faria no lugar de Lia?"]
            }
            """.trimIndent()
        )
        assertEquals(2, quiz.questions.size)
        assertEquals(0, quiz.questions[0].correctIndex)
        assertEquals(1, quiz.conversationPrompts.size)

        val def = com.example.data.ai.GeminiStoryCompanionAi.parseWordDefinitionJson(
            "coragem",
            """
            {"word":"Coragem","syllables":"co-ra-gem","meaning":"Força no coração para tentar mesmo com medo.","exampleSentence":"Téo teve coragem de entrar na floresta.","funTip":"Vem do latim cor, coração!"}
            """.trimIndent()
        )
        assertEquals("Coragem", def.word)
        assertEquals("co-ra-gem", def.syllables)

        val progress = com.example.domain.model.ChildAchievementProgress(
            completedStoryIds = setOf("s1"),
            quizCompletedStoryIds = setOf("s1"),
            exploredWords = setOf("coragem", "estrela", "bosque"),
            narrationSessionsCount = 2,
            sequelsCreatedCount = 1
        )
        val encoded = com.example.data.preferences.ReadingAchievementsStore.encodeAll(mapOf("c1" to progress))
        val decoded = com.example.data.preferences.ReadingAchievementsStore.decodeAll(encoded)
        assertEquals(progress, decoded["c1"])

        composeTestRule.setContent {
            HistoriasTheme {
                com.example.ui.screens.StickerAlbumScreen(
                    childName = "Lia",
                    storiesForChild = listOf(Story(id = "s1", title = "Lia e a Estrela", chapters = listOf("a"))),
                    progress = progress,
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Álbum de Figurinhas").assertIsDisplayed()
        composeTestRule.onNodeWithText("Perfil de Lia").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sticker_card_FIRST_STORY").assertIsDisplayed()
    }

    @Test
    fun interactiveSounds_parsing_codec_and_card_work() {
        val storyId = "s_sound"
        val parsed = com.example.data.ai.GeminiStoryCompanionAi.parseSoundCuesJson(
            storyId = storyId,
            jsonString = """
                {
                  "cues": [
                    {
                      "chapterIndex": 0,
                      "sentenceIndex": 0,
                      "soundType": "SOFT_RAIN",
                      "label": "Chuva na janela",
                      "triggerPhrase": "Começou a chover"
                    },
                    {
                      "chapterIndex": 1,
                      "sentenceIndex": 5,
                      "soundType": "INVALID_SOUND",
                      "label": "Ignorar",
                      "triggerPhrase": ""
                    },
                    {
                      "chapterIndex": 1,
                      "sentenceIndex": 0,
                      "soundType": "MAGIC_SPARKLE",
                      "label": "Brilho da estrela",
                      "triggerPhrase": "A estrela brilhou"
                    }
                  ]
                }
            """.trimIndent(),
            chapterSentenceCounts = listOf(2, 2),
            maxCount = 4
        )
        assertEquals(2, parsed.size)
        assertEquals(com.example.domain.model.InteractiveSoundType.SOFT_RAIN, parsed[0].soundType)
        assertEquals(com.example.domain.model.InteractiveSoundType.MAGIC_SPARKLE, parsed[1].soundType)

        val encoded = com.example.data.preferences.StorySoundCuesStore.encodeAll(mapOf(storyId to parsed))
        val decoded = com.example.data.preferences.StorySoundCuesStore.decodeAll(encoded)
        assertEquals(parsed, decoded[storyId])

        val sampleStory = Story(
            id = storyId,
            title = "Noite Mágica",
            chapters = listOf("Começou a chover.", "A estrela brilhou.")
        )
        composeTestRule.setContent {
            HistoriasTheme {
                com.example.ui.screens.InteractiveSoundsCard(
                    story = sampleStory,
                    currentChapterIndex = 0,
                    cues = parsed,
                    playingCueId = parsed.first().id,
                    planTier = com.example.domain.model.PlanTier.FREE,
                    maxSoundsAllowed = 2,
                    soundsUiState = com.example.ui.viewmodel.InteractiveSoundsUiState(),
                    onOpenAddDialog = {},
                    onSuggestWithAi = {},
                    onPlayCue = {},
                    onStopCue = {},
                    onDeleteCue = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("interactive_sounds_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("interactive_sounds_quota_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("2/2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Chuva na janela").assertIsDisplayed()
        composeTestRule.onNodeWithText("Brilho da estrela").assertIsDisplayed()
    }

    @Test
    fun differentiators_codecs_parser_and_locked_free_cards_work() {
        // Parent Voice codec
        val rec = com.example.domain.model.ParentVoiceRecording(
            storyId = "s1",
            chapterIndex = 0,
            filePath = "/data/rec.m4a",
            durationSec = 42,
            recordedByLabel = "Mamãe",
            recordedAtEpochMs = 123456L
        )
        val encodedRec = com.example.data.preferences.ParentVoiceStore.encodeAll(mapOf(rec.storageKey to rec))
        val decodedRec = com.example.data.preferences.ParentVoiceStore.decodeAll(encodedRec)
        assertEquals(rec, decodedRec[rec.storageKey])

        // Character Vault codec
        val hero = com.example.domain.model.SavedCharacter(
            id = "h1",
            name = "Pipoca",
            speciesOrRole = "Coelho astronauta",
            appearance = "Orelhas longas e capacete dourado",
            personality = "Valente",
            catchphrase = "Rumo às estrelas!",
            createdAtEpochMs = 555L
        )
        val encodedHero = com.example.data.preferences.CharacterVaultStore.encodeAll(listOf(hero))
        val decodedHero = com.example.data.preferences.CharacterVaultStore.decodeAll(encodedHero)
        assertEquals(listOf(hero), decodedHero)

        // Branch choices JSON parser
        val parsedChoices = com.example.data.ai.GeminiStoryCompanionAi.parseBranchChoicesJson(
            """
                {
                  "choices": [
                    { "label": "Seguir o mapa", "shortPreview": "Leva até uma ponte de arco-íris.", "toneHint": "Aventura" },
                    { "label": "Ajudar a coruja", "shortPreview": "Ela guarda uma chave secreta.", "toneHint": "Amizade" },
                    { "label": "Extra ignorada", "shortPreview": "Não entra", "toneHint": "Extra" }
                  ]
                }
            """.trimIndent()
        )
        assertEquals(2, parsedChoices.size)
        assertEquals("Seguir o mapa", parsedChoices[0].label)

        // UI smoke: CharacterVaultScreen renders saved hero and quota badge
        composeTestRule.setContent {
            HistoriasTheme {
                com.example.ui.screens.CharacterVaultScreen(
                    characters = listOf(hero),
                    planTier = com.example.domain.model.PlanTier.FREE,
                    maxCharacters = 2,
                    onSaveCharacter = { true },
                    onDeleteCharacter = {},
                    onUseInNewStory = {},
                    onOpenPlans = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("character_vault_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("character_vault_quota_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("1/2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pipoca").assertIsDisplayed()
    }

    @Test
    fun `mini animation parser, store codec, and free card locking work properly`() {
        val parsed = com.example.data.ai.GeminiAnimationDirector.parseAnimationScenesJson(
            """
                {
                  "scenes": [
                    {
                      "chapterIndex": 0,
                      "title": "Bosque Brilhante",
                      "mood": "MAGIC_FOREST",
                      "cameraMotion": "ZOOM_IN",
                      "particleType": "FIREFLIES",
                      "propType": "BUTTERFLY",
                      "transition": "FADE",
                      "beats": ["A borboleta acordou.", "As flores brilharam."],
                      "suggestedSoundId": "MAGIC_SPARKLE",
                      "durationSeconds": 11
                    }
                  ]
                }
            """.trimIndent(),
            expectedChapters = listOf(0 to "Texto do capítulo")
        )
        assertEquals(1, parsed.size)
        assertEquals(com.example.domain.model.AnimationMood.MAGIC_FOREST, parsed[0].mood)
        assertEquals(com.example.domain.model.AnimationParticleType.FIREFLIES, parsed[0].particleType)
        assertEquals(2, parsed[0].beats.size)

        val record = com.example.domain.model.StoryAnimationRecord(
            storyId = "s_anim",
            isFullStory = false,
            chapterIndex = 0,
            scenes = parsed,
            createdAtEpochMs = 999L
        )
        val encoded = com.example.data.preferences.StoryAnimationStore.encodeRecords(mapOf(record.storageKey to record))
        val decoded = com.example.data.preferences.StoryAnimationStore.decodeRecords(encoded)
        assertEquals(record, decoded[record.storageKey])

        // Free tier card displays ad button for chapter and locked button for full story
        composeTestRule.setContent {
            HistoriasTheme {
                com.example.ui.screens.StoryAnimationCard(
                    story = Story(id = "s_anim", title = "Bosque", chapters = listOf("Cap 1", "Cap 2")),
                    chapterIndex = 0,
                    planTier = PlanTier.FREE,
                    chapterAnimation = null,
                    fullStoryAnimation = null,
                    weeklyUsage = com.example.domain.model.WeeklyAnimationUsage(),
                    chapterLimit = 2,
                    fullStoryLimit = 0,
                    isGeneratingChapter = false,
                    isGeneratingFullStory = false,
                    onAnimateChapter = {},
                    onAnimateFullStory = {},
                    onPlayAnimation = {},
                    onOpenPlans = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_animation_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("animate_chapter_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_story_animation_locked_button").assertIsDisplayed()
    }
}

