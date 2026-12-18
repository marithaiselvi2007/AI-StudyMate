package com.example.data.rag

import com.example.data.local.DocumentChunkEntity
import kotlin.math.ln

object LocalRetriever {
    private val stopWords = setOf(
        "the", "is", "at", "which", "on", "a", "an", "and", "or", "for", "to", "of", "in",
        "with", "what", "why", "how", "when", "where", "who", "this", "that", "these", "those",
        "are", "was", "were", "be", "been", "being", "have", "has", "had", "do", "does", "did",
        "from", "by", "as", "it", "its", "can", "could", "would", "should", "about", "into",
        "please", "explain", "summarize", "tell", "me", "give", "notes"
    )

    fun tokenize(text: String): List<String> {
        return text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
    }

    fun extractKeywords(text: String): String {
        return tokenize(text)
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(30)
            .joinToString(" ") { it.key }
    }

    fun retrieveRelevantChunks(
        query: String,
        allChunks: List<DocumentChunkEntity>,
        topK: Int = 8,
    ): List<DocumentChunkEntity> {
        if (allChunks.isEmpty()) return emptyList()
        val queryTokens = tokenize(query).distinct()
        if (queryTokens.isEmpty()) {
            return sampleBroadly(allChunks, topK)
        }

        val totalDocs = allChunks.size.toDouble()
        val docFreq = mutableMapOf<String, Int>()
        queryTokens.forEach { term ->
            docFreq[term] = allChunks.count { chunk ->
                chunk.content.lowercase().contains(term) || chunk.keywords.contains(term)
            }.coerceAtLeast(1)
        }

        val normalizedQuery = query.lowercase().trim()
        val scored = allChunks.map { chunk ->
            val lowerContent = chunk.content.lowercase()
            var score = 0.0
            for (term in queryTokens) {
                val tf = countOccurrences(lowerContent, term)
                if (tf > 0) {
                    val idf = ln(1.0 + totalDocs / (docFreq[term] ?: 1))
                    score += (1.0 + ln(tf.toDouble())) * idf
                }
            }
            if (normalizedQuery.length >= 6 && lowerContent.contains(normalizedQuery)) {
                score += 6.0
            }
            chunk to score
        }

        val positive = scored.filter { it.second > 0.0 }
            .sortedByDescending { it.second }
            .take(topK)
            .map { it.first }

        return if (positive.isNotEmpty()) positive else sampleBroadly(allChunks, topK)
    }

    fun sampleBroadly(chunks: List<DocumentChunkEntity>, count: Int): List<DocumentChunkEntity> {
        if (chunks.size <= count) return chunks
        val step = chunks.size.toDouble() / count.toDouble()
        return (0 until count).map { i ->
            chunks[(i * step).toInt().coerceIn(0, chunks.lastIndex)]
        }.distinctBy { "${it.documentId}_${it.pageNumber}_${it.chunkIndex}" }
    }

    private fun countOccurrences(haystack: String, needle: String): Int {
        var count = 0
        var index = haystack.indexOf(needle)
        while (index >= 0) {
            count++
            index = haystack.indexOf(needle, index + needle.length)
        }
        return count
    }
}
