package app.hannun.feature.passport

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Discovery
import app.hannun.core.domain.model.MissionId

enum class PassportError { STORAGE, CONTENT, PHOTO }

/** A card's display text. Only shown once the learner has chosen to see or guess the meaning. */
data class PassportCard(
    val id: CardId,
    val korean: String,
    val meaning: String,
    val context: String,
    val language: AppLanguage,
    val draft: Boolean,
)

/** Korean only: the word list must not reveal meanings before the learner chooses how to check. */
data class WordOption(
    val id: CardId,
    val korean: String,
)

/** A meaning to pick when guessing first. It carries no correctness flag. */
data class GuessOption(
    val id: CardId,
    val meaning: String,
    val language: AppLanguage,
)

data class PassportEntry(
    val discovery: Discovery,
    /** Null when the card was withdrawn from the installed guide after it was recorded. */
    val card: PassportCard?,
)

data class MissionUi(
    val id: MissionId,
    val signs: List<WordOption>,
    val found: Set<CardId>,
    val complete: Boolean,
)

enum class RecordStep { PHOTO, WORD, MODE, GUESS, REVEAL }

data class RecordDraft(
    val id: String,
    val step: RecordStep = RecordStep.PHOTO,
    val photo: String? = null,
    val query: String = "",
    val cardId: CardId? = null,
    val guessing: Boolean = false,
    val guess: CardId? = null,
    val note: String = "",
    /** Cards whose meaning this record already showed; they can no longer be recorded as guessed first. */
    val revealed: Set<CardId> = emptySet(),
)

/** Revealed only after the learner asked for the meaning or made a guess. */
data class Reveal(
    val card: PassportCard,
    val guess: GuessOption?,
    val correct: Boolean?,
)

sealed interface DeleteRequest {
    data class One(
        val id: String,
    ) : DeleteRequest

    data object All : DeleteRequest
}

data class PassportState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val available: Boolean = false,
    val entries: List<PassportEntry> = emptyList(),
    val missions: List<MissionUi> = emptyList(),
    val draft: RecordDraft? = null,
    val words: List<WordOption> = emptyList(),
    /** The Korean the learner picked (no meaning). */
    val picked: WordOption? = null,
    /** True when on-device text reading is available in this build. */
    val canRead: Boolean = false,
    /** Korean found in the current photo, after the learner asked; never meanings. */
    val suggestions: List<WordOption> = emptyList(),
    /** The current photo was read (possibly finding nothing). */
    val readFinished: Boolean = false,
    val guesses: List<GuessOption> = emptyList(),
    val reveal: Reveal? = null,
    val delete: DeleteRequest? = null,
    val error: PassportError? = null,
    val canRetry: Boolean = false,
)

sealed interface PassportIntent {
    data object StartRecord : PassportIntent

    data class PhotoPicked(
        val source: String,
    ) : PassportIntent

    data object PhotoUnavailable : PassportIntent

    data object SkipPhoto : PassportIntent

    /** Runs on-device text reading on the current photo; only on the learner's request. */
    data object FindInPhoto : PassportIntent

    data class Query(
        val text: String,
    ) : PassportIntent

    data class PickWord(
        val id: CardId,
    ) : PassportIntent

    data object ShowMeaning : PassportIntent

    data object GuessFirst : PassportIntent

    data class Guess(
        val id: CardId,
    ) : PassportIntent

    data class Note(
        val text: String,
    ) : PassportIntent

    data object Save : PassportIntent

    /** One step back in the record flow; from the first step it cancels and discards the photo. */
    data object Back : PassportIntent

    data object Cancel : PassportIntent

    data class Delete(
        val id: String,
    ) : PassportIntent

    data object DeleteAll : PassportIntent

    data object ConfirmDelete : PassportIntent

    data object DismissDelete : PassportIntent

    data object Retry : PassportIntent

    data object DismissError : PassportIntent
}
