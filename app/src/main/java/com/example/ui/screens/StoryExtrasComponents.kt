package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.domain.model.Story
import com.example.ui.viewmodel.MagicDictionaryUiState
import com.example.ui.viewmodel.StoryQuizUiState

private val WORD_TOKEN_REGEX = Regex("\\p{L}[\\p{L}\\-']*")

fun buildInteractiveChapterAnnotatedString(
    sentences: List<String>,
    highlightSentenceIndex: Int,
    highlightBg: Color,
    highlightFg: Color,
    dictionaryMode: Boolean,
    linkColor: Color,
    onWordTap: (word: String, contextSentence: String) -> Unit
): AnnotatedString = buildAnnotatedString {
    sentences.forEachIndexed { senIdx, sentence ->
        val isHighlighted = senIdx == highlightSentenceIndex
        val baseStyle = if (isHighlighted) {
            SpanStyle(
                background = highlightBg,
                color = highlightFg,
                fontWeight = FontWeight.Bold
            )
        } else {
            SpanStyle()
        }

        if (!dictionaryMode) {
            if (isHighlighted) {
                withStyle(baseStyle) { append(sentence) }
            } else {
                append(sentence)
            }
        } else {
            var cursor = 0
            WORD_TOKEN_REGEX.findAll(sentence).forEach { match ->
                if (match.range.first > cursor) {
                    val gap = sentence.substring(cursor, match.range.first)
                    withStyle(baseStyle) { append(gap) }
                }
                val token = match.value
                if (token.length >= 3) {
                    val linkStyle = baseStyle.copy(
                        color = if (isHighlighted) highlightFg else linkColor,
                        textDecoration = TextDecoration.Underline
                    )
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "word_${senIdx}_${match.range.first}",
                            styles = TextLinkStyles(style = linkStyle),
                            linkInteractionListener = { onWordTap(token, sentence) }
                        )
                    ) {
                        append(token)
                    }
                } else {
                    withStyle(baseStyle) { append(token) }
                }
                cursor = match.range.last + 1
            }
            if (cursor < sentence.length) {
                withStyle(baseStyle) { append(sentence.substring(cursor)) }
            }
        }

        if (senIdx < sentences.lastIndex) append(" ")
    }
}

@Composable
fun BatchIllustrateProgressCard(
    current: Int,
    total: Int,
    label: String,
    failedCount: Int,
    onCancel: () -> Unit
) {
    val progress = if (total > 0) (current.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_illustrate_progress_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label.ifBlank { "Ilustrando livro..." },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Arte $current de $total" + if (failedCount > 0) " • $failedCount falha(s)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("cancel_batch_illustrate_button")
                ) {
                    Text("Parar")
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
fun BatchIllustrateDialog(
    story: Story,
    onDismiss: () -> Unit,
    onConfirm: (includeCover: Boolean, regenerateExisting: Boolean) -> Unit
) {
    var includeCover by remember { mutableStateOf(true) }
    var regenerateExisting by remember { mutableStateOf(false) }

    val pendingCount = remember(story, includeCover, regenerateExisting) {
        val coverCount = if (includeCover && (regenerateExisting || story.coverImagePath.isBlank())) 1 else 0
        val chaptersCount = story.chapters.indices.count { idx ->
            regenerateExisting || story.imagePaths.getOrNull(idx).orEmpty().isBlank()
        }
        coverCount + chaptersCount
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ilustrar Livro Inteiro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Crie a capa e as cenas de cada capítulo em sequência com estilo visual consistente.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = includeCover,
                        onCheckedChange = { includeCover = it }
                    )
                    Text("Incluir capa personalizada", style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = regenerateExisting,
                        onCheckedChange = { regenerateExisting = it }
                    )
                    Text("Refazer artes que já existem", style = MaterialTheme.typography.bodyMedium)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (pendingCount == 0) {
                            "Todas as páginas selecionadas já estão ilustradas!"
                        } else {
                            "Serão geradas $pendingCount arte(s) em sequência. Você pode parar quando quiser."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(includeCover, regenerateExisting) },
                enabled = pendingCount > 0,
                modifier = Modifier.testTag("confirm_batch_illustrate_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ilustrar ($pendingCount)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun MagicDictionaryDialog(
    state: MagicDictionaryUiState,
    onSearchWord: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchText by remember(state.queryWord) { mutableStateOf(state.queryWord) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Dicionário Mágico")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    label = { Text("Explorar palavra") },
                    singleLine = true,
                    trailingIcon = {
                        androidx.compose.material3.IconButton(
                            onClick = { if (searchText.isNotBlank()) onSearchWord(searchText.trim()) },
                            modifier = Modifier.testTag("dictionary_search_button")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Buscar significado")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dictionary_word_input")
                )

                when {
                    state.isLoading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text(
                                "Procurando a explicação mágica de '${state.queryWord}'...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    !state.errorMessage.isNullOrBlank() -> {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    state.definition != null -> {
                        val def = state.definition
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = def.word.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                if (def.syllables.isNotBlank()) {
                                    Text(
                                        text = "Sílabas: ${def.syllables}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = def.meaning,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        if (def.exampleSentence.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Exemplo:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    "\"${def.exampleSentence}\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic
                                )
                            }
                        }
                        if (def.funTip.isNotBlank()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        Icons.Default.TipsAndUpdates,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = def.funTip,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Text(
                            "Toque em qualquer palavra sublinhada da história ou digite acima para descobrir o significado.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.testTag("dictionary_close_button")) {
                Text("Entendi!")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoryQuizAndConversationCard(
    story: Story,
    quizState: StoryQuizUiState,
    onGenerateQuiz: (Boolean) -> Unit,
    onSelectAnswer: (questionIndex: Int, optionIndex: Int) -> Unit
) {
    val isThisStory = quizState.storyId == story.id
    val activeQuiz = if (isThisStory) quizState.quiz else null
    val isLoading = isThisStory && quizState.isLoading
    val errorMsg = if (isThisStory) quizState.errorMessage else null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("story_quiz_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Quiz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Perguntas Divertidas",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        "Quiz interativo e conversa em família sobre o valor da história",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            if (activeQuiz == null && !isLoading) {
                Button(
                    onClick = { onGenerateQuiz(false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_quiz_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gerar Quiz & Conversa")
                }
            }

            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                    Text(
                        "Criando perguntas mágicas sobre '${story.title}'...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            if (!errorMsg.isNullOrBlank()) {
                Text(
                    text = errorMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            AnimatedVisibility(visible = activeQuiz != null) {
                if (activeQuiz != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        activeQuiz.questions.forEachIndexed { qIdx, q ->
                            val selected = quizState.selectedAnswers[qIdx]
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${qIdx + 1}. ${q.question}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    q.options.forEachIndexed { optIdx, option ->
                                        val isChosen = selected == optIdx
                                        val isCorrect = optIdx == q.correctIndex
                                        val bgColor = when {
                                            selected == null -> MaterialTheme.colorScheme.surfaceVariant
                                            isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
                                            isChosen -> MaterialTheme.colorScheme.secondaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        }
                                        val borderColor = when {
                                            selected != null && isCorrect -> MaterialTheme.colorScheme.tertiary
                                            isChosen && !isCorrect -> MaterialTheme.colorScheme.secondary
                                            else -> Color.Transparent
                                        }
                                        Surface(
                                            onClick = { onSelectAnswer(qIdx, optIdx) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("quiz_q${qIdx}_opt${optIdx}"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = bgColor,
                                            border = if (borderColor != Color.Transparent) BorderStroke(1.5.dp, borderColor) else null
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (selected != null && isCorrect) {
                                                    Icon(
                                                        Icons.Default.CheckCircle,
                                                        contentDescription = "Resposta correta",
                                                        tint = MaterialTheme.colorScheme.tertiary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                } else if (selected != null && isChosen) {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = "Tente novamente",
                                                        tint = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Text(
                                                    text = option,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                    if (selected != null) {
                                        Text(
                                            text = if (selected == q.correctIndex) {
                                                "Acertou! ${q.explanation}"
                                            } else {
                                                "Quase lá! ${q.explanation}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        if (quizState.isCompleted) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = "Parabéns! Você acertou ${quizState.correctCount} de ${activeQuiz.questions.size} perguntas!",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (activeQuiz.conversationPrompts.isNotEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Forum,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            "Para Conversar em Família",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    activeQuiz.conversationPrompts.forEach { prompt ->
                                        Text(
                                            text = "• $prompt",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onGenerateQuiz(true) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Novas Perguntas")
                            }
                        }
                    }
                }
            }
        }
    }
}
