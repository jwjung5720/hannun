package app.hannun.core.domain.model

import java.time.Instant

/** HELPED: the meaning was shown right away. GUESSED: the learner chose a meaning before it was shown. */
enum class DiscoveryMode { HELPED, GUESSED }

/**
 * A sign the learner says they saw, linked to a card they chose themselves. It records neither a
 * location nor proof of a visit, and it never changes card reviews.
 */
data class Discovery(
    val id: String,
    val cardId: CardId,
    val foundAt: Instant,
    val mode: DiscoveryMode,
    val guessedCorrectly: Boolean?,
    /** File name in app-private storage, never a path or a content URI. */
    val photo: String?,
    val note: String?,
) {
    init {
        require(id.isNotBlank() && id.length <= 64)
        require((mode == DiscoveryMode.HELPED) == (guessedCorrectly == null))
        require(photo == null || photo.matches(PHOTO_NAME))
        require(note == null || (note.isNotBlank() && note == note.trim() && note.length <= MAX_NOTE))
    }

    companion object {
        const val MAX_NOTE = 80
        val PHOTO_NAME = Regex("[A-Za-z0-9_-]{1,64}\\.jpg")
    }
}

enum class MissionId { SUBWAY, CAFE, FACILITY }

data class Mission(
    val id: MissionId,
    val cardIds: List<CardId>,
    val found: Set<CardId>,
) {
    val complete: Boolean get() = cardIds.isNotEmpty() && found.containsAll(cardIds)
}
