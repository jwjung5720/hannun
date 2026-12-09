package app.hannun.core.domain.rules

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Discovery
import app.hannun.core.domain.model.Mission
import app.hannun.core.domain.model.MissionId
import kotlin.random.Random

object DiscoveryRules {
    /**
     * Purpose-based missions that work anywhere (no places, no location). Only installed cards count,
     * so a mission never asks for a sign the learner cannot look up.
     */
    private val missionCards: Map<MissionId, List<String>> =
        linkedMapOf(
            MissionId.SUBWAY to listOf("exit", "transfer", "subway", "entrance"),
            MissionId.CAFE to listOf("takeout", "checkout"),
            MissionId.FACILITY to listOf("restroom", "pharmacy", "convenience"),
        )

    fun missions(
        discoveries: List<Discovery>,
        available: Set<CardId>,
    ): List<Mission> {
        val found = discoveries.map { it.cardId }.toSet()
        return missionCards.mapNotNull { (id, cards) ->
            val installed = cards.map(::CardId).filter { it in available }
            if (installed.isEmpty()) null else Mission(id, installed, found.intersect(installed.toSet()))
        }
    }

    /** Up to three meanings to pick from, stable for one record so a retry or rotation shows the same set. */
    fun choices(
        target: CardId,
        candidates: List<CardId>,
        seed: String,
    ): List<CardId> {
        val random = Random(seed.hashCode())
        val others =
            candidates
                .distinct()
                .filter { it != target }
                .sortedBy { it.value }
                .shuffled(random)
                .take(2)
        return (others + target).sortedBy { it.value }.shuffled(random)
    }

    /**
     * Installed cards whose Korean appears in recognized text, in reading order. OCR often splits
     * syllables with spaces or punctuation, so only Hangul and digits are compared.
     */
    fun suggest(
        lines: List<String>,
        korean: Map<CardId, String>,
        limit: Int = 5,
    ): List<CardId> {
        val text = compact(lines.joinToString(""))
        if (text.isEmpty()) return emptyList()
        return korean
            .mapNotNull { (id, word) ->
                val key = compact(word)
                if (key.isEmpty()) null else text.indexOf(key).takeIf { it >= 0 }?.let { Triple(id, it, key.length) }
            }.sortedWith(compareBy<Triple<CardId, Int, Int>> { it.second }.thenByDescending { it.third }.thenBy { it.first.value })
            .map { it.first }
            .take(limit)
    }

    private fun compact(value: String) = value.filter { it in '가'..'힣' || it in 'ㄱ'..'ㆎ' || it.isDigit() }
}
