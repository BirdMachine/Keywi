package com.dessalines.thumbkey.ui.components.keyboard

import java.util.Locale

internal enum class CandidateKind { TYPED, COMPLETION, CORRECTION }

internal data class SuggestionCandidate(val text: String, val kind: CandidateKind)

internal fun plainSpellingToken(token: String): Boolean =
    token.length in 3..24 &&
        token.all { it in 'a'..'z' || it in 'A'..'Z' || it == '\'' } &&
        token.first().isLetter() && token.last().isLetter() &&
        token.drop(1).none { it.isUpperCase() } // Ignore acronyms and identifier-like mixed case.

internal fun restoreSpellingCase(word: String, token: String): String =
    if (token.firstOrNull()?.isUpperCase() == true) word.replaceFirstChar { it.titlecase(Locale.US) } else word

/** Frequency-ordered deletion index: one insertion, deletion, substitution or adjacent swap. */
internal class SpellingIndex(words: List<String>) {
    private val ranked = words.map { it.lowercase(Locale.US) }.filter(::plainSpellingToken).distinct()
    private val known = words.map { it.lowercase(Locale.US) }.toHashSet()
    private val deletionIndex = HashMap<String, MutableList<Int>>()

    init {
        ranked.forEachIndexed { rank, word ->
            deletions(word).forEach { deletion -> deletionIndex.getOrPut(deletion) { mutableListOf() }.add(rank) }
        }
    }

    fun corrections(token: String, knownPersonalWords: Collection<String>, limit: Int = 2): List<String> {
        if (!plainSpellingToken(token) || limit <= 0) return emptyList()
        val query = token.lowercase(Locale.US)
        if (query in known || knownPersonalWords.any { it.equals(query, ignoreCase = true) }) return emptyList()
        val variants = deletions(query)
        val ranks = sortedSetOf<Int>()
        deletionIndex[query]?.let(ranks::addAll)
        variants.forEach { variant ->
            deletionIndex[variant]?.let(ranks::addAll)
        }
        // Shorter words (one deletion from the query) are already cheap exact lookups.
        val shorter = variants.filter { it in known && plainSpellingToken(it) }.mapNotNull { rankedPosition[it] }
        ranks.addAll(shorter)
        return ranks.asSequence()
            .map { ranked[it] }
            .filter { !it.startsWith(query) && oneSpellingEdit(query, it) }
            .take(limit)
            .map { restoreSpellingCase(it, token) }
            .toList()
    }

    private val rankedPosition = ranked.withIndex().associate { it.value to it.index }

    private fun deletions(word: String): Set<String> =
        word.indices.mapTo(mutableSetOf()) { word.removeRange(it, it + 1) }
}

internal fun oneSpellingEdit(a: String, b: String): Boolean {
    if (a == b || kotlin.math.abs(a.length - b.length) > 1) return false
    if (a.length == b.length) {
        val differences = a.indices.filter { a[it] != b[it] }
        return differences.size == 1 ||
            (differences.size == 2 && differences[1] == differences[0] + 1 &&
                a[differences[0]] == b[differences[1]] && a[differences[1]] == b[differences[0]])
    }
    val longer = if (a.length > b.length) a else b
    val shorter = if (a.length > b.length) b else a
    return longer.indices.any { longer.removeRange(it, it + 1) == shorter }
}

/** Preserve true completions, but reserve a visible place for the best correction. */
internal fun combineCandidates(completions: List<String>, corrections: List<String>, limit: Int): List<SuggestionCandidate> {
    if (limit <= 0) return emptyList()
    val seen = mutableSetOf<String>()
    val output = mutableListOf<SuggestionCandidate>()
    fun add(word: String, kind: CandidateKind) {
        if (output.size < limit && seen.add(word.lowercase(Locale.US))) output.add(SuggestionCandidate(word, kind))
    }
    completions.firstOrNull()?.let { add(it, CandidateKind.COMPLETION) }
    corrections.firstOrNull()?.let { add(it, CandidateKind.CORRECTION) }
    completions.drop(1).forEach { add(it, CandidateKind.COMPLETION) }
    corrections.drop(1).forEach { add(it, CandidateKind.CORRECTION) }
    return output
}
