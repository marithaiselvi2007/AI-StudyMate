package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.DocumentChunkEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiStudyService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class SourceCitation(
    val documentName: String,
    val pageNumber: Int,
    val supportingQuote: String,
)

data class GroundedChatResponse(
    val answer: String,
    val supported: Boolean,
    val citations: List<SourceCitation>,
    val suggestedSwitchSubject: String? = null,
)

object StudySubjects {
    val presets = listOf(
        "Python Programming",
        "Java Programming",
        "Data Structures",
        "Artificial Intelligence",
        "Machine Learning",
        "Database Management Systems",
        "Computer Networks",
        "Mathematics",
        "Science",
    )

    private val subjectKeywords: Map<String, List<String>> = mapOf(
        "Python Programming" to listOf("python", "pandas", "numpy", "pytest", "pip", "virtualenv", "django", "flask", "fastapi", "list comprehension", "__init__"),
        "Java Programming" to listOf("java", "jvm", "jdk", "spring boot", "public static void main", "system.out", "maven", "gradle"),
        "Data Structures" to listOf("linked list", "binary tree", "avl tree", "red-black tree", "hash table", "quicksort", "mergesort", "dijkstra", "stack", "queue", "heap", "big o"),
        "Artificial Intelligence" to listOf("a* search", "minimax", "alpha-beta", "turing test", "expert system", "heuristic search", "knowledge representation"),
        "Machine Learning" to listOf("gradient descent", "neural network", "backpropagation", "random forest", "svm", "overfitting", "scikit-learn", "regression", "classification"),
        "Database Management Systems" to listOf("sql", "bcnf", "normalization", "foreign key", "acid properties", "rdbms", "relational algebra", "join query", "chromadb"),
        "Computer Networks" to listOf("tcp/ip", "osi model", "http", "dns", "routing", "subnetting", "packet switching", "mac address", "udp"),
        "Mathematics" to listOf("calculus", "integral", "derivative", "eigenvalue", "eigenvector", "matrix", "differential equation", "probability", "trigonometry"),
        "Science" to listOf("photosynthesis", "mitochondria", "thermodynamics", "periodic table", "quantum", "chemical bond", "newton's law", "gravity", "biology", "physics", "chemistry"),
    )

    fun detectOffSubjectMention(question: String, activeSubject: String): String? {
        val active = activeSubject.trim()
        if (active.isBlank()) return null
        val qLower = question.lowercase()
        val activeLower = active.lowercase()

        // If the question explicitly mentions the active subject, keep it in the active subject.
        if (qLower.contains(activeLower)) return null
        val activeKeywords = subjectKeywords[active].orEmpty()
        if (activeKeywords.any { containsTerm(qLower, it) }) return null

        for ((candidate, keywords) in subjectKeywords) {
            if (candidate.equals(active, ignoreCase = true)) continue
            if (containsTerm(qLower, candidate.lowercase()) || keywords.any { containsTerm(qLower, it) }) {
                return candidate
            }
        }
        return null
    }

    private fun containsTerm(text: String, term: String): Boolean {
        return Regex("\\b${Regex.escape(term)}\\b").containsMatchIn(text)
    }
}

data class GroundedSummaryResponse(
    val title: String,
    val content: String,
    val citations: List<SourceCitation>,
)

data class QuizQuestionItem(
    val question: String,
    val questionType: String, // "MCQ" or "SHORT_ANSWER"
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String,
    val topicTag: String,
    val sourceDocument: String,
    val sourcePage: Int,
    val userAnswer: String = "",
    val isCorrect: Boolean = false,
)

data class GeneratedFlashcard(
    val question: String,
    val answer: String,
    val topic: String,
    val sourcePage: Int,
)

class GeminiStudyService {

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun citationSchema(): Schema = Schema.obj(
        properties = mapOf(
            "documentName" to Schema.string("Exact document name from the provided context"),
            "pageNumber" to Schema.integer("Exact 1-based page number from the provided context"),
            "supportingQuote" to Schema.string("Short verbatim snippet from that page supporting the point"),
        )
    )

    private val chatSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "supported" to Schema.boolean("True if answered reliably (either from study excerpts when PDFs are present, or as subject tutoring when no PDF filter is active)"),
                "suggestedSwitchSubject" to Schema.string("Empty string unless the student clearly asked about a DIFFERENT academic subject than the active subject, in which case set to that detected subject name (e.g. 'Java Programming')"),
                "answer" to Schema.string("Clear educational answer grounded strictly in excerpts (when excerpts provided) or focused on the active subject, or unavailability/subject-switch prompt"),
                "citations" to Schema.array(
                    items = citationSchema(),
                    description = "List of source citations with exact document name and page number"
                ),
            )
        )
    }

    private val primaryChatModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, chatSchema, 4096)
    }

    private val fallbackChatModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, chatSchema, 4096)
    }

    private val summarySchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Concise title for the summary or explanation"),
                "content" to Schema.string("Well-structured markdown-free plain text with clear headings and bullet points"),
                "citations" to Schema.array(
                    items = citationSchema(),
                    description = "Supporting document names and page numbers used"
                ),
            )
        )
    }

    private val primarySummaryModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, summarySchema, 4096)
    }

    private val fallbackSummaryModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, summarySchema, 4096)
    }

    private val quizSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string("Question derived strictly from the study excerpts"),
                            "questionType" to Schema.enumeration(listOf("MCQ", "SHORT_ANSWER"), "Type of question"),
                            "options" to Schema.array(Schema.string(), "4 answer options for MCQ, or empty list for SHORT_ANSWER"),
                            "correctAnswer" to Schema.string("Exact correct option string for MCQ, or concise model answer for SHORT_ANSWER"),
                            "explanation" to Schema.string("Clear explanation of why the answer is correct based on the text"),
                            "topicTag" to Schema.string("Short 2-4 word topic name"),
                            "sourceDocument" to Schema.string("Document name"),
                            "sourcePage" to Schema.integer("Exact 1-based page number"),
                        )
                    ),
                    description = "Generated quiz questions grounded in the retrieved document chunks"
                )
            )
        )
    }

    private val primaryQuizModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, quizSchema, 8192)
    }

    private val fallbackQuizModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, quizSchema, 8192)
    }

    private val flashcardSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "flashcards" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string("Front of flashcard: concise prompt or concept question"),
                            "answer" to Schema.string("Back of flashcard: crisp accurate answer grounded in the text"),
                            "topic" to Schema.string("Short topic label"),
                            "sourcePage" to Schema.integer("Exact 1-based page number"),
                        )
                    ),
                    description = "Generated study flashcards"
                )
            )
        )
    }

    private val primaryFlashcardModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, flashcardSchema, 6144)
    }

    private val fallbackFlashcardModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, flashcardSchema, 6144)
    }

    private val primaryGeneralModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackGeneralModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        tokens: Int,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = tokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun formatContext(chunks: List<DocumentChunkEntity>): String {
        if (chunks.isEmpty()) return "NO_CHUNKS_AVAILABLE"
        return chunks.joinToString("\n\n") { chunk ->
            "[Document: ${chunk.documentTitle} | Page: ${chunk.pageNumber}]\n${chunk.content}"
        }
    }

    suspend fun answerQuestionGrounded(
        question: String,
        retrievedChunks: List<DocumentChunkEntity>,
        recentHistory: List<Pair<String, String>>,
        preferredLanguage: String,
        activeSubject: String = "",
        strictPdfOnly: Boolean = true,
    ): GroundedChatResponse {
        val detectedMismatch = StudySubjects.detectOffSubjectMention(question, activeSubject)
        if (detectedMismatch != null) {
            return GroundedChatResponse(
                answer = "This conversation is currently focused on $activeSubject, while your question appears to be about $detectedMismatch. Would you like to switch this conversation's subject to $detectedMismatch?",
                supported = false,
                citations = emptyList(),
                suggestedSwitchSubject = detectedMismatch,
            )
        }

        if (strictPdfOnly && retrievedChunks.isEmpty()) {
            return GroundedChatResponse(
                answer = "This information is not available in your uploaded study materials.",
                supported = false,
                citations = emptyList(),
            )
        }

        val historyBlock = if (recentHistory.isNotEmpty()) {
            recentHistory.takeLast(6).joinToString("\n") { (role, msg) ->
                "${if (role == "user") "Student" else "Tutor"}: ${msg.take(400)}"
            }
        } else "None"

        val subjectLine = if (activeSubject.isNotBlank()) activeSubject else "General Study"
        val prompt = if (retrievedChunks.isNotEmpty()) {
            """
                You are AI StudyMate, a strict source-grounded academic tutor.
                Active conversation subject: $subjectLine
                Language preference: $preferredLanguage.

                CRITICAL RULES:
                1. Stay strictly focused on the active subject: "$subjectLine". If the student's question clearly asks about a DIFFERENT subject (for example asking Java while studying Python Programming), set "supported" to false, set "suggestedSwitchSubject" to that detected subject name, set "citations" to [], and ask if they would like to switch subjects.
                2. Otherwise, prioritize and answer ONLY using facts explicitly present in the STUDY EXCERPTS below.
                3. Do NOT fabricate facts, page numbers, document names, or outside knowledge.
                4. If the STUDY EXCERPTS do not contain sufficient information to answer the student's question, set "supported" to false, set "suggestedSwitchSubject" to "", set "citations" to [], and set "answer" to the exact sentence:
                   "This information is not available in your uploaded study materials."
                5. Whenever "supported" is true, include accurate citations matching the exact documentName and pageNumber shown in the excerpts.

                RECENT CONVERSATION:
                $historyBlock

                STUDY EXCERPTS:
                ${formatContext(retrievedChunks)}

                STUDENT QUESTION:
                $question
            """.trimIndent()
        } else {
            """
                You are AI StudyMate, a focused academic tutor.
                Active conversation subject: $subjectLine
                Language preference: $preferredLanguage.

                CRITICAL RULES:
                1. Stay strictly focused on the active subject: "$subjectLine".
                2. If the student's question clearly belongs to a DIFFERENT subject than "$subjectLine", set "supported" to false, set "suggestedSwitchSubject" to that detected subject name, set "citations" to [], and politely ask whether they want to switch this chat to that subject before answering.
                3. Otherwise, give a clear, student-friendly, accurate educational explanation tailored to "$subjectLine", set "supported" to true, "suggestedSwitchSubject" to "", and "citations" to [].

                RECENT CONVERSATION:
                $historyBlock

                STUDENT QUESTION:
                $question
            """.trimIndent()
        }

        val jsonStr = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val obj = JSONObject(jsonStr)
        val supported = obj.optBoolean("supported", false)
        val suggestedSwitch = obj.optString("suggestedSwitchSubject", "").trim().takeIf {
            it.isNotBlank() && !it.equals(activeSubject, ignoreCase = true)
        }
        val answer = obj.optString("answer", "").ifBlank {
            "This information is not available in your uploaded study materials."
        }
        val citations = if (supported && retrievedChunks.isNotEmpty()) parseCitations(obj.optJSONArray("citations")) else emptyList()
        return GroundedChatResponse(
            answer = if (!supported && suggestedSwitch == null && retrievedChunks.isNotEmpty()) {
                "This information is not available in your uploaded study materials."
            } else {
                answer
            },
            supported = supported,
            citations = citations,
            suggestedSwitchSubject = suggestedSwitch,
        )
    }

    suspend fun generateSummaryOrExplanation(
        documentTitle: String,
        topic: String,
        mode: String,
        difficulty: String,
        length: String,
        retrievedChunks: List<DocumentChunkEntity>,
        preferredLanguage: String,
    ): GroundedSummaryResponse {
        val prompt = """
            You are AI StudyMate creating a grounded learning guide.
            Language: $preferredLanguage
            Document: $documentTitle
            Topic focus: ${topic.ifBlank { "Overall document" }}
            Output mode: $mode
            Difficulty level: $difficulty
            Target length: $length

            RULES:
            1. Base your explanation/summary strictly on the STUDY EXCERPTS below.
            2. Do NOT invent citations or outside facts not supported by the excerpts.
            3. If the requested topic is not found in the excerpts, state clearly: "This information is not available in your uploaded study materials."
            4. Format content cleanly with plain-text section headers and bullet points (avoid heavy raw markdown symbols).
            5. Include supporting citations with exact documentName and pageNumber.

            STUDY EXCERPTS:
            ${formatContext(retrievedChunks)}
        """.trimIndent()

        val jsonStr = runWithFallback(primarySummaryModel, fallbackSummaryModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val obj = JSONObject(jsonStr)
        return GroundedSummaryResponse(
            title = obj.optString("title", "$mode: $documentTitle"),
            content = obj.optString("content", "This information is not available in your uploaded study materials."),
            citations = parseCitations(obj.optJSONArray("citations"))
        )
    }

    suspend fun generateQuizQuestions(
        documentTitle: String,
        topic: String,
        difficulty: String,
        questionType: String,
        count: Int,
        retrievedChunks: List<DocumentChunkEntity>,
    ): List<QuizQuestionItem> {
        val typeInstruction = when (questionType) {
            "MCQ" -> "Generate strictly MCQ questions with 4 distinct options each."
            "SHORT_ANSWER" -> "Generate strictly SHORT_ANSWER questions with an empty options array []."
            else -> "Mix MCQ (4 options) and SHORT_ANSWER (empty options array) questions."
        }
        val prompt = """
            Generate exactly $count study quiz questions grounded ONLY in the STUDY EXCERPTS below.
            Document: $documentTitle
            Topic focus: ${topic.ifBlank { "Key concepts in the material" }}
            Difficulty: $difficulty
            Format rule: $typeInstruction
            Every question must include an accurate sourceDocument, sourcePage (integer from the excerpts), topicTag, correctAnswer, and explanation explaining why the answer is correct from the material.

            STUDY EXCERPTS:
            ${formatContext(retrievedChunks)}
        """.trimIndent()

        val jsonStr = runWithFallback(primaryQuizModel, fallbackQuizModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val obj = JSONObject(jsonStr)
        val arr = obj.optJSONArray("questions") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { idx ->
            val q = arr.optJSONObject(idx) ?: return@mapNotNull null
            val optsArr = q.optJSONArray("options") ?: JSONArray()
            val options = (0 until optsArr.length()).map { optsArr.optString(it) }.filter { it.isNotBlank() }
            val qType = q.optString("questionType", if (options.isNotEmpty()) "MCQ" else "SHORT_ANSWER")
            QuizQuestionItem(
                question = q.optString("question", "").trim(),
                questionType = qType,
                options = options,
                correctAnswer = q.optString("correctAnswer", "").trim(),
                explanation = q.optString("explanation", "").trim(),
                topicTag = q.optString("topicTag", topic.ifBlank { "General" }).trim(),
                sourceDocument = q.optString("sourceDocument", documentTitle).trim(),
                sourcePage = q.optInt("sourcePage", 1).coerceAtLeast(1),
            )
        }.filter { it.question.isNotBlank() && it.correctAnswer.isNotBlank() }
    }

    suspend fun generateFlashcards(
        documentTitle: String,
        topic: String,
        count: Int,
        retrievedChunks: List<DocumentChunkEntity>,
    ): List<GeneratedFlashcard> {
        val prompt = """
            Create $count concise study flashcards grounded ONLY in the STUDY EXCERPTS below.
            Document: $documentTitle
            Topic focus: ${topic.ifBlank { "Core definitions and key concepts" }}
            Each flashcard must have a clear front question, a crisp back answer, a short topic label, and the exact sourcePage integer from the excerpts.

            STUDY EXCERPTS:
            ${formatContext(retrievedChunks)}
        """.trimIndent()

        val jsonStr = runWithFallback(primaryFlashcardModel, fallbackFlashcardModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val obj = JSONObject(jsonStr)
        val arr = obj.optJSONArray("flashcards") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { idx ->
            val item = arr.optJSONObject(idx) ?: return@mapNotNull null
            val q = item.optString("question", "").trim()
            val a = item.optString("answer", "").trim()
            if (q.isBlank() || a.isBlank()) return@mapNotNull null
            GeneratedFlashcard(
                question = q,
                answer = a,
                topic = item.optString("topic", topic.ifBlank { "Key Concept" }).trim(),
                sourcePage = item.optInt("sourcePage", 1).coerceAtLeast(1),
            )
        }
    }

    suspend fun generateLearningRecommendations(
        weakTopics: List<String>,
        strongTopics: List<String>,
        averageScore: Int,
        documentTitles: List<String>,
        studyMinutesTotal: Int,
    ): String {
        val prompt = """
            You are an academic learning coach. Provide 3 concise, actionable study recommendations based strictly on this student's real saved metrics:
            - Uploaded Documents: ${documentTitles.ifEmpty { listOf("None yet") }.joinToString(", ")}
            - Average Quiz Score: $averageScore%
            - Total Study Time: $studyMinutesTotal minutes
            - Weak Topics from Mistakes: ${weakTopics.ifEmpty { listOf("None identified yet") }.joinToString(", ")}
            - Strong Topics: ${strongTopics.ifEmpty { listOf("None identified yet") }.joinToString(", ")}

            Keep it encouraging, concrete, and formatted as 3 numbered bullet items without markdown symbols.
        """.trimIndent()

        return runWithFallback(primaryGeneralModel, fallbackGeneralModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString().trim()
        }
    }

    suspend fun extractTextFromScannedPageBitmap(bitmap: Bitmap, pageNumber: Int): String {
        val prompt = content {
            image(bitmap)
            text("Transcribe all readable educational text, headings, equations, and bullet points from page $pageNumber accurately. Return plain text only. If the page is blank or unreadable, return empty text.")
        }
        return runWithFallback(primaryGeneralModel, fallbackGeneralModel) { model ->
            model.generateContent(prompt).text.orEmpty().trim()
        }
    }

    private fun parseCitations(arr: JSONArray?): List<SourceCitation> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val item = arr.optJSONObject(i) ?: return@mapNotNull null
            val docName = item.optString("documentName", "").trim()
            val page = item.optInt("pageNumber", 0)
            val quote = item.optString("supportingQuote", "").trim()
            if (docName.isBlank() || page <= 0) null
            else SourceCitation(docName, page, quote)
        }
    }
}
