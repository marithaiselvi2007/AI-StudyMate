package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.QuizAttemptEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.SuccessGreen
import com.example.viewmodel.QuizSessionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuizCentreScreen(
    documents: List<LocalDocumentEntity>,
    quizState: QuizSessionState,
    quizHistory: List<QuizAttemptEntity>,
    onStartQuiz: (LocalDocumentEntity, String, String, String, Int, Boolean) -> Unit,
    onSubmitAnswer: (String) -> Unit,
    onNextQuestion: () -> Unit,
    onResetQuiz: () -> Unit,
    onNavigateToDocuments: () -> Unit,
) {
    val readyDocs = remember(documents) { documents.filter { it.status == "READY" } }
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (quizState is QuizSessionState.Setup || quizState is QuizSessionState.Error) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("New Quiz") },
                    icon = { Icon(Icons.Default.Quiz, contentDescription = null) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("History (${quizHistory.size})") },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                )
            }
        }

        if (selectedTab == 1 && (quizState is QuizSessionState.Setup || quizState is QuizSessionState.Error)) {
            QuizHistoryTab(quizHistory)
        } else {
            when (quizState) {
                is QuizSessionState.Setup, is QuizSessionState.Error -> {
                    if (readyDocs.isEmpty()) {
                        LazyColumn(contentPadding = PaddingValues(16.dp)) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.UploadFile,
                                    title = "Upload Study Material for Quizzes",
                                    subtitle = "AI StudyMate creates MCQ & short-answer quizzes directly from your PDFs with real explanations and page citations.",
                                    actionLabel = "Upload PDF",
                                    onAction = onNavigateToDocuments,
                                )
                            }
                        }
                    } else {
                        QuizSetupView(
                            readyDocs = readyDocs,
                            errorMessage = (quizState as? QuizSessionState.Error)?.message,
                            onStartQuiz = onStartQuiz,
                        )
                    }
                }

                is QuizSessionState.Generating -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(14.dp))
                        Text("Generating grounded questions from your PDF...", style = MaterialTheme.typography.titleMedium)
                    }
                }

                is QuizSessionState.InProgress -> {
                    QuizRunnerView(
                        state = quizState,
                        onSubmitAnswer = onSubmitAnswer,
                        onNextQuestion = onNextQuestion,
                    )
                }

                is QuizSessionState.Completed -> {
                    QuizCompletedView(
                        state = quizState,
                        onResetQuiz = onResetQuiz,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuizSetupView(
    readyDocs: List<LocalDocumentEntity>,
    errorMessage: String?,
    onStartQuiz: (LocalDocumentEntity, String, String, String, Int, Boolean) -> Unit,
) {
    var selectedDoc by remember(readyDocs) { mutableStateOf(readyDocs.first()) }
    var docExpanded by remember { mutableStateOf(false) }
    var topicInput by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("Medium") }
    var questionType by remember { mutableStateOf("MCQ") }
    var questionCount by remember { mutableIntStateOf(5) }
    var immediateFeedback by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Image(
                painter = painterResource(id = R.drawable.img_quiz_banner_1797598137150),
                contentDescription = "Quiz Centre Banner",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(MaterialTheme.shapes.large),
                contentScale = ContentScale.Crop,
            )
        }

        if (errorMessage != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = docExpanded,
                        onExpandedChange = { docExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = selectedDoc.title,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Select Study Document") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = docExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = docExpanded, onDismissRequest = { docExpanded = false }) {
                            readyDocs.forEach { doc ->
                                DropdownMenuItem(
                                    text = { Text("${doc.title} (${doc.subject})") },
                                    onClick = {
                                        selectedDoc = doc
                                        docExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = { topicInput = it },
                        label = { Text("Topic Focus (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Question Format", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MCQ" to "Multiple Choice", "SHORT_ANSWER" to "Short Answer", "MIXED" to "Mixed").forEach { (key, label) ->
                            FilterChip(
                                selected = questionType == key,
                                onClick = { questionType = key },
                                label = { Text(label) },
                            )
                        }
                    }

                    Text("Difficulty", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Easy", "Medium", "Hard").forEach { d ->
                            FilterChip(
                                selected = difficulty == d,
                                onClick = { difficulty = d },
                                label = { Text(d) },
                            )
                        }
                    }

                    Text("Number of Questions", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 5, 8).forEach { cnt ->
                            FilterChip(
                                selected = questionCount == cnt,
                                onClick = { questionCount = cnt },
                                label = { Text("$cnt Questions") },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Immediate Feedback", style = MaterialTheme.typography.titleSmall)
                            Text("Show answer explanation after each question", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = immediateFeedback, onCheckedChange = { immediateFeedback = it })
                    }

                    Button(
                        onClick = { onStartQuiz(selectedDoc, topicInput, difficulty, questionType, questionCount, immediateFeedback) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_quiz_button"),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start AI Quiz")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizRunnerView(
    state: QuizSessionState.InProgress,
    onSubmitAnswer: (String) -> Unit,
    onNextQuestion: () -> Unit,
) {
    val q = state.questions[state.currentIndex]
    var selectedOption by remember(state.currentIndex) { mutableStateOf("") }
    var shortAnswer by remember(state.currentIndex) { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Question ${state.currentIndex + 1} of ${state.questions.size}", style = MaterialTheme.typography.titleMedium)
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = "${q.topicTag} • p.${q.sourcePage}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (state.currentIndex + 1).toFloat() / state.questions.size.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(q.question, style = MaterialTheme.typography.titleMedium)

                    if (q.questionType == "MCQ" && q.options.isNotEmpty()) {
                        q.options.forEach { option ->
                            val isChosen = (if (state.showFeedbackForCurrent) q.userAnswer else selectedOption) == option
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    state.showFeedbackForCurrent && option == q.correctAnswer -> SuccessGreen.copy(alpha = 0.16f)
                                    state.showFeedbackForCurrent && isChosen && !q.isCorrect -> ErrorCrimson.copy(alpha = 0.16f)
                                    isChosen -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !state.showFeedbackForCurrent) { selectedOption = option },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = isChosen,
                                        onClick = { if (!state.showFeedbackForCurrent) selectedOption = option },
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(option, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = if (state.showFeedbackForCurrent) q.userAnswer else shortAnswer,
                            onValueChange = { if (!state.showFeedbackForCurrent) shortAnswer = it },
                            label = { Text("Your Answer") },
                            minLines = 3,
                            enabled = !state.showFeedbackForCurrent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (state.showFeedbackForCurrent) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (q.isCorrect) SuccessGreen.copy(alpha = 0.15f) else ErrorCrimson.copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (q.isCorrect) "Correct!" else "Incorrect — Correct Answer: ${q.correctAnswer}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (q.isCorrect) SuccessGreen else ErrorCrimson,
                                )
                                Text(q.explanation, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "Source: ${q.sourceDocument} (Page ${q.sourcePage})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Button(onClick = onNextQuestion, modifier = Modifier.fillMaxWidth()) {
                            Text(if (state.currentIndex + 1 < state.questions.size) "Next Question" else "Finish & See Results")
                        }
                    } else {
                        val answerToSubmit = if (q.questionType == "MCQ") selectedOption else shortAnswer
                        Button(
                            onClick = { onSubmitAnswer(answerToSubmit) },
                            enabled = answerToSubmit.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (state.immediateFeedback) "Check Answer" else if (state.currentIndex + 1 < state.questions.size) "Submit & Next" else "Finish Quiz")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizCompletedView(
    state: QuizSessionState.Completed,
    onResetQuiz: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Quiz Complete!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${state.attempt.scorePercent}% (${state.attempt.correctCount}/${state.attempt.totalQuestions})",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onResetQuiz) {
                        Icon(Icons.Default.Replay, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Take Another Quiz")
                    }
                }
            }
        }

        items(state.questions) { q ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (q.isCorrect) Icons.Default.CheckCircle else Icons.Default.Close,
                            contentDescription = null,
                            tint = if (q.isCorrect) SuccessGreen else ErrorCrimson,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(q.question, style = MaterialTheme.typography.titleSmall)
                    }
                    Text("Your answer: ${q.userAnswer.ifBlank { "No answer" }}", style = MaterialTheme.typography.bodySmall)
                    if (!q.isCorrect) {
                        Text("Correct answer: ${q.correctAnswer}", style = MaterialTheme.typography.bodySmall, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                    }
                    Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Citation: ${q.sourceDocument} • Page ${q.sourcePage}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun QuizHistoryTab(attempts: List<QuizAttemptEntity>) {
    if (attempts.isEmpty()) {
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.History,
                    title = "No Quiz Attempts Yet",
                    subtitle = "Complete your first quiz to see scores, topic breakdowns, and accuracy history.",
                )
            }
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(attempts, key = { it.id }) { item ->
            val dateStr = remember(item.createdAtMs) {
                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(item.createdAtMs))
            }
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.documentTitle, style = MaterialTheme.typography.titleSmall)
                        Text("${item.topic} • ${item.difficulty} • $dateStr", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (item.scorePercent >= 75) SuccessGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = "${item.scorePercent}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
