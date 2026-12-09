package app.hannun.feature.passport

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Discovery
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.DiscoveryRules
import app.hannun.core.domain.usecase.DiscoveryBook
import app.hannun.core.domain.usecase.DiscoveryError
import app.hannun.core.domain.usecase.RecordDiscovery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The sign passport: personal finds linked to cards the learner picks. It never rates cards or
 * changes reviews. Language is display only, so it is not part of the ViewModel key.
 */
class PassportViewModel(
    private val book: DiscoveryBook,
    private val content: ContentRepository,
    private val ids: IdGenerator,
    language: AppLanguage,
    private val scope: CoroutineScope,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(PassportState())
    val state: StateFlow<PassportState> = mutableState
    private var language = language
    private var cards: Map<CardId, LocalizedCard> = emptyMap()
    private var discoveries: List<Discovery> = emptyList()
    private var retry: (suspend () -> Unit)? = null

    /** Suggestions belong to one photo file, so replacing the photo drops them. */
    private var read: Pair<String, List<CardId>>? = null

    init {
        launchAction {
            reload()
            // A record interrupted by process death leaves its imported photo behind.
            book.cleanOrphans(keep = setOfNotNull(state.value.draft?.photo))
        }
    }

    fun updateLanguage(next: AppLanguage) {
        if (next == language) return
        language = next
        scope.launch { reload() }
    }

    fun accept(intent: PassportIntent) {
        val current = state.value
        val draft = current.draft
        when (intent) {
            PassportIntent.StartRecord -> if (current.available && draft == null && !current.busy) setDraft(RecordDraft(ids.newId()))
            is PassportIntent.PhotoPicked ->
                when {
                    current.busy -> Unit
                    draft?.step == RecordStep.PHOTO -> launchAction { importPhoto(draft, intent.source) }
                    // The camera app can outlive this process; its photo then arrives before any draft exists.
                    draft == null && current.available -> {
                        val restarted = RecordDraft(ids.newId())
                        setDraft(restarted)
                        launchAction { importPhoto(restarted, intent.source) }
                    }
                }
            PassportIntent.PhotoUnavailable -> if (draft != null) fail(PassportError.PHOTO)
            PassportIntent.SkipPhoto ->
                if (draft?.step == RecordStep.PHOTO) {
                    clearError()
                    setDraft(draft.copy(step = RecordStep.WORD))
                }
            is PassportIntent.Query -> if (draft?.step == RecordStep.WORD) setDraft(draft.copy(query = intent.text.take(MAX_QUERY)))
            is PassportIntent.PickWord ->
                if (draft?.step == RecordStep.WORD && intent.id in cards) setDraft(draft.copy(step = RecordStep.MODE, cardId = intent.id))
            PassportIntent.ShowMeaning -> if (draft?.step == RecordStep.MODE) setDraft(draft.showMeaning())
            PassportIntent.GuessFirst ->
                if (draft?.step == RecordStep.MODE) {
                    // A guess after seeing the answer would not be a first guess.
                    setDraft(
                        if (draft.cardId in
                            draft.revealed
                        ) {
                            draft.showMeaning()
                        } else {
                            draft.copy(step = RecordStep.GUESS, guessing = true)
                        },
                    )
                }
            is PassportIntent.Guess ->
                if (draft?.step == RecordStep.GUESS && current.guesses.any { it.id == intent.id }) {
                    setDraft(
                        draft.copy(step = RecordStep.REVEAL, guess = intent.id, revealed = draft.revealed + setOfNotNull(draft.cardId)),
                    )
                }
            is PassportIntent.Note -> if (draft != null) setDraft(draft.copy(note = intent.text.take(Discovery.MAX_NOTE)))
            PassportIntent.Save -> if (draft?.step == RecordStep.REVEAL && !current.busy) launchAction { save(draft) }
            PassportIntent.Back -> if (draft != null && !current.busy) back(draft)
            PassportIntent.Cancel -> if (draft != null && !current.busy) cancel(draft)
            is PassportIntent.Delete -> if (!current.busy) mutableState.value = current.copy(delete = DeleteRequest.One(intent.id))
            PassportIntent.DeleteAll ->
                if (!current.busy &&
                    current.entries.isNotEmpty()
                ) {
                    mutableState.value = current.copy(delete = DeleteRequest.All)
                }
            PassportIntent.DismissDelete -> mutableState.value = current.copy(delete = null)
            PassportIntent.ConfirmDelete -> {
                val request = current.delete ?: return
                if (current.busy) return
                mutableState.value = current.copy(delete = null)
                launchAction { delete(request) }
            }
            PassportIntent.Retry -> {
                val action = retry ?: return
                if (!current.busy) launchAction(action)
            }
            PassportIntent.DismissError -> clearError()
            PassportIntent.FindInPhoto -> {
                val photo = draft?.photo
                if (draft?.step == RecordStep.WORD && photo != null && book.canRead && !current.busy) launchAction { readPhoto(photo) }
            }
        }
    }

    private fun RecordDraft.showMeaning() =
        copy(
            step = RecordStep.REVEAL,
            guessing = false,
            guess = null,
            revealed =
                revealed + setOfNotNull(cardId),
        )

    private fun back(draft: RecordDraft) {
        clearError()
        when (draft.step) {
            RecordStep.PHOTO -> cancel(draft)
            RecordStep.WORD -> setDraft(draft.copy(step = RecordStep.PHOTO))
            RecordStep.MODE, RecordStep.REVEAL ->
                setDraft(
                    draft.copy(step = RecordStep.WORD, cardId = null, guess = null, guessing = false),
                )
            RecordStep.GUESS -> setDraft(draft.copy(step = RecordStep.MODE, guessing = false))
        }
    }

    private fun cancel(draft: RecordDraft) {
        clearError()
        setDraft(null)
        draft.photo?.let { photo -> scope.launch { book.discardPhoto(photo) } }
    }

    private suspend fun importPhoto(
        draft: RecordDraft,
        source: String,
    ) {
        when (val imported = book.importPhoto(source)) {
            is DomainResult.Ok -> {
                draft.photo?.let { book.discardPhoto(it) }
                clearError()
                // The learner may have cancelled while the photo was being copied.
                if (state.value.draft?.id == draft.id) {
                    setDraft(state.value.draft!!.copy(photo = imported.value, step = RecordStep.WORD))
                } else {
                    book.discardPhoto(imported.value)
                }
            }
            is DomainResult.Err -> fail(PassportError.PHOTO)
        }
    }

    private suspend fun readPhoto(photo: String) {
        val found = book.suggest(photo, cards.mapValues { it.value.card.koreanText })
        read = photo to found
        setDraft(state.value.draft)
    }

    private suspend fun save(draft: RecordDraft) {
        val cardId = draft.cardId ?: return
        val command = RecordDiscovery(draft.id, cardId, if (draft.guessing) draft.guess else null, draft.photo, draft.note)
        when (val saved = book.record(command, cards.keys)) {
            is DomainResult.Ok -> {
                clearError()
                setDraft(null)
                reload()
            }
            is DomainResult.Err ->
                when (saved.error) {
                    DiscoveryError.STORAGE -> fail(PassportError.STORAGE) { save(draft) }
                    else -> {
                        reload()
                        fail(PassportError.CONTENT)
                    }
                }
        }
    }

    private suspend fun delete(request: DeleteRequest) {
        val result =
            when (request) {
                is DeleteRequest.One -> book.delete(request.id)
                DeleteRequest.All -> book.deleteAll()
            }
        if (result is DomainResult.Err) {
            fail(PassportError.STORAGE) { delete(request) }
        } else {
            clearError()
            reload()
        }
    }

    private suspend fun reload() {
        val target = language
        val catalog =
            try {
                content.catalog(target).cards
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fail(PassportError.CONTENT) { reload() }
                null
            }
        if (catalog != null) cards = catalog.associateBy { it.card.id }
        when (val listed = book.list()) {
            is DomainResult.Ok -> discoveries = listed.value
            is DomainResult.Err -> fail(PassportError.STORAGE) { reload() }
        }
        mutableState.value =
            state.value.copy(
                loading = false,
                available = cards.isNotEmpty(),
                canRead = book.canRead,
                entries = discoveries.map { PassportEntry(it, cards[it.cardId]?.let(::display)) },
                missions =
                    DiscoveryRules.missions(discoveries, cards.keys).map { mission ->
                        MissionUi(
                            mission.id,
                            mission.cardIds.mapNotNull { id -> cards[id]?.let { WordOption(id, it.card.koreanText) } },
                            mission.found,
                            mission.complete,
                        )
                    },
            )
        setDraft(state.value.draft)
        if (target != language) reload()
    }

    /** Derives the word list, guess choices and reveal from the draft so nothing leaks early. */
    private fun setDraft(draft: RecordDraft?) {
        val words =
            if (draft?.step == RecordStep.WORD) {
                val query = draft.query.trim()
                cards.values.filter { query.isEmpty() || it.card.koreanText.contains(query) }.map {
                    WordOption(it.card.id, it.card.koreanText)
                }
            } else {
                emptyList()
            }
        val cardId = draft?.cardId
        val guesses =
            if (draft != null && cardId != null && draft.step == RecordStep.GUESS) {
                DiscoveryRules.choices(cardId, cards.keys.toList(), draft.id).mapNotNull { id -> cards[id]?.let(::guessOption) }
            } else {
                emptyList()
            }
        val reveal =
            if (draft?.step == RecordStep.REVEAL && cardId != null) {
                cards[cardId]?.let { card ->
                    val guess = draft.guess?.let { id -> cards[id]?.let(::guessOption) }
                    Reveal(display(card), guess, if (draft.guessing) draft.guess == cardId else null)
                }
            } else {
                null
            }
        val picked = cardId?.let { id -> cards[id]?.let { WordOption(id, it.card.koreanText) } }
        val readNow = read?.takeIf { draft?.step == RecordStep.WORD && draft.photo != null && it.first == draft.photo }
        val suggestions = readNow?.second?.mapNotNull { id -> cards[id]?.let { WordOption(id, it.card.koreanText) } } ?: emptyList()
        mutableState.value =
            state.value.copy(
                draft = draft,
                words = words,
                picked = picked,
                guesses = guesses,
                reveal = reveal,
                suggestions = suggestions,
                readFinished = readNow != null,
            )
    }

    private fun display(card: LocalizedCard) =
        PassportCard(
            card.card.id,
            card.card.koreanText,
            card.content.translation.meaning,
            card.content.translation.context,
            card.content.language,
            card.content.translation.status != PublicationStatus.PUBLISHED,
        )

    private fun guessOption(card: LocalizedCard) = GuessOption(card.card.id, card.content.translation.meaning, card.content.language)

    private fun launchAction(action: suspend () -> Unit) {
        mutableState.value = state.value.copy(busy = true)
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fail(PassportError.STORAGE) { reload() }
            } finally {
                mutableState.value = state.value.copy(busy = false)
            }
        }
    }

    private fun fail(
        error: PassportError,
        again: (suspend () -> Unit)? = null,
    ) {
        retry = again
        mutableState.value = state.value.copy(error = error, canRetry = again != null)
    }

    private fun clearError() {
        retry = null
        mutableState.value = state.value.copy(error = null, canRetry = false)
    }

    private companion object {
        const val MAX_QUERY = 40
    }
}
