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
}
