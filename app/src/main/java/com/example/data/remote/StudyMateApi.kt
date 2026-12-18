package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.File
import java.util.concurrent.TimeUnit

data class BackendHealthDto(
    val status: String = "",
    @Json(name = "gemini_configured") val geminiConfigured: Boolean = false,
)

data class BackendCitationDto(
    @Json(name = "document_name") val documentName: String = "",
    @Json(name = "page_number") val pageNumber: Int = 1,
    @Json(name = "supporting_quote") val supportingQuote: String = "",
)

data class BackendUploadDocResponse(
    val id: String = "",
    val title: String = "",
    val subject: String = "",
    @Json(name = "page_count") val pageCount: Int = 0,
    @Json(name = "chunk_count") val chunkCount: Int = 0,
    val status: String = "",
)

data class BackendChatRequest(
    @Json(name = "user_id") val userId: String,
    @Json(name = "conversation_id") val conversationId: String,
    val subject: String,
    val question: String,
    @Json(name = "document_id") val documentId: String? = null,
    @Json(name = "preferred_language") val preferredLanguage: String = "English",
)

data class BackendChatResponse(
    val supported: Boolean = false,
    val answer: String = "",
    val citations: List<BackendCitationDto> = emptyList(),
    @Json(name = "suggested_switch_subject") val suggestedSwitchSubject: String = "",
)

data class BackendSummaryRequest(
    @Json(name = "user_id") val userId: String,
    @Json(name = "document_id") val documentId: String,
    val topic: String,
    val mode: String,
    val difficulty: String,
    val length: String,
    @Json(name = "preferred_language") val preferredLanguage: String = "English",
)

data class BackendSummaryResponse(
    val title: String = "",
    val content: String = "",
    val citations: List<BackendCitationDto> = emptyList(),
)

data class BackendQuizGenerateRequest(
    @Json(name = "user_id") val userId: String,
    @Json(name = "document_id") val documentId: String,
    val topic: String,
    val difficulty: String,
    @Json(name = "question_type") val questionType: String,
    val count: Int,
)

data class BackendQuizQuestionDto(
    val question: String = "",
    @Json(name = "question_type") val questionType: String = "MCQ",
    val options: List<String> = emptyList(),
    @Json(name = "correct_answer") val correctAnswer: String = "",
    val explanation: String = "",
    @Json(name = "topic_tag") val topicTag: String = "",
    @Json(name = "source_document") val sourceDocument: String = "",
    @Json(name = "source_page") val sourcePage: Int = 1,
    @Json(name = "user_answer") val userAnswer: String = "",
)

data class BackendQuizGenerateResponse(
    val questions: List<BackendQuizQuestionDto> = emptyList(),
)

data class BackendQuizSubmitRequest(
    @Json(name = "user_id") val userId: String,
    @Json(name = "document_id") val documentId: String,
    @Json(name = "document_title") val documentTitle: String,
    val topic: String,
    val difficulty: String,
    @Json(name = "question_type") val questionType: String,
    val questions: List<BackendQuizQuestionDto>,
    @Json(name = "duration_seconds") val durationSeconds: Int,
)

data class BackendFlashcardGenerateRequest(
    @Json(name = "user_id") val userId: String,
    @Json(name = "document_id") val documentId: String,
    val topic: String,
    val count: Int,
)

data class BackendFlashcardDto(
    val id: String = "",
    val topic: String = "",
    val question: String = "",
    val answer: String = "",
    @Json(name = "source_page") val sourcePage: Int = 1,
)

data class BackendFlashcardGenerateResponse(
    val flashcards: List<BackendFlashcardDto> = emptyList(),
)

data class BackendActivityRequest(
    @Json(name = "user_id") val userId: String,
    val subject: String,
    val topic: String,
    @Json(name = "duration_minutes") val durationMinutes: Int,
    @Json(name = "activity_type") val activityType: String,
)

data class BackendRecommendationsDto(
    val recommendations: String = "",
)

interface StudyMateApi {
    @GET("health")
    suspend fun health(): BackendHealthDto

    @Multipart
    @POST("api/documents/upload")
    suspend fun uploadDocument(
        @Part("user_id") userId: RequestBody,
        @Part("subject") subject: RequestBody,
        @Part("doc_id") docId: RequestBody,
        @Part file: MultipartBody.Part,
    ): BackendUploadDocResponse

    @DELETE("api/documents/{docId}")
    suspend fun deleteDocument(
        @Path("docId") docId: String,
        @Query("user_id") userId: String,
    ): Map<String, Any>

    @POST("api/chat/ask")
    suspend fun askChat(@Body body: BackendChatRequest): BackendChatResponse

    @POST("api/summaries/generate")
    suspend fun generateSummary(@Body body: BackendSummaryRequest): BackendSummaryResponse

    @POST("api/quizzes/generate")
    suspend fun generateQuiz(@Body body: BackendQuizGenerateRequest): BackendQuizGenerateResponse

    @POST("api/quizzes/submit")
    suspend fun submitQuiz(@Body body: BackendQuizSubmitRequest): Map<String, Any>

    @POST("api/flashcards/generate")
    suspend fun generateFlashcards(@Body body: BackendFlashcardGenerateRequest): BackendFlashcardGenerateResponse

    @POST("api/progress/activity")
    suspend fun logActivity(@Body body: BackendActivityRequest): Map<String, Any>

    @GET("api/progress/{userId}/recommendations")
    suspend fun getRecommendations(@Path("userId") userId: String): BackendRecommendationsDto
}

class StudyMateBackendClient {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    @Volatile
    private var cachedUrl: String? = null

    @Volatile
    private var cachedApi: StudyMateApi? = null

    fun createApi(baseUrl: String): StudyMateApi {
        val normalized = baseUrl.trim().let {
            if (it.isBlank()) "http://10.0.2.2:8000/"
            else if (it.endsWith("/")) it else "$it/"
        }
        val existing = cachedApi
        if (existing != null && cachedUrl == normalized) return existing

        val retrofit = Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        return retrofit.create(StudyMateApi::class.java).also {
            cachedUrl = normalized
            cachedApi = it
        }
    }

    suspend fun uploadPdfIfReachable(
        baseUrl: String,
        userId: String,
        subject: String,
        docId: String,
        pdfFile: File,
        displayName: String,
    ): Result<BackendUploadDocResponse> = runCatching {
        val api = createApi(baseUrl)
        val textType = "text/plain".toMediaType()
        val fileBody = pdfFile.asRequestBody("application/pdf".toMediaType())
        val part = MultipartBody.Part.createFormData("file", displayName, fileBody)
        api.uploadDocument(
            userId = userId.toRequestBody(textType),
            subject = subject.toRequestBody(textType),
            docId = docId.toRequestBody(textType),
            file = part,
        )
    }
}
