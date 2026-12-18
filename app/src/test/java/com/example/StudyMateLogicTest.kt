package com.example

import com.example.data.ai.StudySubjects
import com.example.data.cloud.UserProfile
import com.example.data.local.DocumentChunkEntity
import com.example.data.rag.LocalRetriever
import com.example.data.remote.BackendChatResponse
import com.example.data.remote.StudyMateBackendClient
import com.example.ui.theme.AccentPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyMateLogicTest {

    @Test
    fun `local retriever ranks matching PDF page chunks first`() {
        val chunks = listOf(
            DocumentChunkEntity(
                id = 1L,
                userId = "u1",
                documentId = "doc1",
                documentTitle = "Biology_Notes.pdf",
                pageNumber = 2,
                chunkIndex = 0,
                content = "Mitochondria generate ATP through oxidative phosphorylation and cellular respiration.",
                keywords = "mitochondria generate atp oxidative phosphorylation cellular respiration"
            ),
            DocumentChunkEntity(
                id = 2L,
                userId = "u1",
                documentId = "doc1",
                documentTitle = "Biology_Notes.pdf",
                pageNumber = 7,
                chunkIndex = 0,
                content = "Photosynthesis converts light energy into glucose inside chloroplasts during Calvin cycle.",
                keywords = "photosynthesis light energy glucose chloroplasts calvin cycle"
            ),
        )

        val results = LocalRetriever.retrieveRelevantChunks("How do chloroplasts do photosynthesis?", chunks, topK = 1)
        assertEquals(1, results.size)
        assertEquals(7, results.first().pageNumber)
    }

    @Test
    fun `local retriever broad sampling respects requested count`() {
        val chunks = (1..20).map { page ->
            DocumentChunkEntity(
                id = page.toLong(),
                userId = "u1",
                documentId = "doc1",
                documentTitle = "OS_Lecture.pdf",
                pageNumber = page,
                chunkIndex = 0,
                content = "Operating system chapter page $page",
                keywords = "operating system page"
            )
        }
        val sampled = LocalRetriever.sampleBroadly(chunks, 5)
        assertEquals(5, sampled.size)
        assertEquals(1, sampled.first().pageNumber)
    }

    @Test
    fun `user profile serialization strips nulls and omits DocumentId key`() {
        val profile = UserProfile(
            id = "u123",
            userId = "u123",
            fullName = "Aarav Sharma",
            email = "aarav@example.com",
            photoUrl = null,
            studentCategory = "Undergraduate student",
            preferredLanguage = "English",
            classOrGrade = null,
            courseOrDegree = "B.Tech AI",
            subjects = listOf("Machine Learning", "Databases"),
            onboardingCompleted = true,
        )

        val createMap = profile.toCreateMap()
        assertFalse(createMap.containsKey("id"))
        assertFalse(createMap.containsKey("photoUrl"))
        assertFalse(createMap.containsKey("classOrGrade"))
        assertEquals("Aarav Sharma", createMap["fullName"])
        assertEquals(true, createMap["onboardingCompleted"])

        val updateMap = profile.toProfileUpdateMap()
        assertFalse(updateMap.containsKey("createdAt"))
        assertTrue(updateMap.containsKey("updatedAt"))
        assertEquals("B.Tech AI", updateMap["courseOrDegree"])
    }

    @Test
    fun `subject detector catches off subject questions and keeps same subject intact`() {
        val detected = StudySubjects.detectOffSubjectMention(
            question = "Explain Java JVM memory management and public static void main.",
            activeSubject = "Python Programming",
        )
        assertEquals("Java Programming", detected)

        val sameSubject = StudySubjects.detectOffSubjectMention(
            question = "How do list comprehensions work in Python?",
            activeSubject = "Python Programming",
        )
        assertNull(sameSubject)
    }

    @Test
    fun `accent palette maps legacy values and exposes all six requested accents`() {
        assertEquals(6, AccentPalette.entries.size)
        assertEquals(AccentPalette.BLUE, AccentPalette.fromStored("INDIGO"))
        assertEquals(AccentPalette.GREEN, AccentPalette.fromStored("EMERALD"))
        assertEquals(AccentPalette.ORANGE, AccentPalette.fromStored("AMBER"))
        assertEquals(AccentPalette.PINK, AccentPalette.fromStored("CORAL"))
        assertEquals(AccentPalette.PURPLE, AccentPalette.fromStored("PURPLE"))
        assertEquals(AccentPalette.TEAL, AccentPalette.fromStored("TEAL"))
    }

    @Test
    fun `moshi parses fastapi chat response including citations and switch subject`() {
        val client = StudyMateBackendClient()
        val adapter = client.moshi.adapter(BackendChatResponse::class.java)
        val json = """
            {
              "supported": true,
              "answer": "Backpropagation updates neural network weights via gradients.",
              "citations": [
                {
                  "document_name": "ML_Unit2.pdf",
                  "page_number": 9,
                  "supporting_quote": "Chain rule computes weight gradients."
                }
              ],
              "suggested_switch_subject": ""
            }
        """.trimIndent()

        val parsed = adapter.fromJson(json)!!
        assertTrue(parsed.supported)
        assertEquals(1, parsed.citations.size)
        assertEquals("ML_Unit2.pdf", parsed.citations.first().documentName)
        assertEquals(9, parsed.citations.first().pageNumber)
        assertEquals("", parsed.suggestedSwitchSubject)
    }
}
