package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.result.map
import app.hannun.core.domain.rules.SessionPlanner
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.InMemoryLearningStore
import app.hannun.core.testing.SequentialIdGenerator
import java.time.Instant
import java.time.ZoneId

/** Wires the use cases to the in-memory store the way the app wires them to Room. */
class LearningFixture(
    val store: InMemoryLearningStore = InMemoryLearningStore(),
    val clock: FakeClock = FakeClock(Instant.parse("2026-10-14T00:00:00Z"), ZoneId.of("Asia/Seoul")),
    cardCount: Int = 5,
    val cards: List<Card> = List(cardCount) { Card(CardId("c$it"), Category.DAILY) },
) {
    private val time = CurrentTime(clock)
    private val sessionIds = SequentialIdGenerator("session")
    private var eventCounter = 0

    val startSession = StartSession(store, SessionPlanner(), sessionIds, time)
    val rateCard = RateCard(store, time)
    val undoRating = UndoRating(store, time)
    val skipCard = SkipCard(store)
    val finalizeSession = FinalizeSession(store, time)
    val abandonSession = AbandonSession(store)
    val resumeSession = ResumeSession(store)
    val recoverSessions = RecoverSessions(store, time)
    val loadSession = LoadSession(store)

    fun newEventId(): EventId = EventId("event-${++eventCounter}")

    suspend fun start(
        mode: SessionMode = SessionMode.TODAY,
        filter: CategoryFilter = CategoryFilter.All,
        cards: List<Card> = this.cards,
        requestedIds: List<CardId>? = null,
        replaceActive: Boolean = false,
    ) = startDetailed(mode, filter, cards, requestedIds, replaceActive).map { it.session }

    suspend fun startDetailed(
        mode: SessionMode = SessionMode.TODAY,
        filter: CategoryFilter = CategoryFilter.All,
        cards: List<Card> = this.cards,
        requestedIds: List<CardId>? = null,
        replaceActive: Boolean = false,
    ) = startSession(StartCommand(mode, filter, cards, requestedIds, PACK, replaceActive))

    suspend fun startOk(): Session = (start() as DomainResult.Ok).value

    suspend fun rate(
        session: SessionId,
        card: CardId,
        rating: Rating,
        eventId: EventId = newEventId(),
    ) = rateCard(RateCommand(session, card, rating, eventId))

    /** Rates whichever card is current, returning the card it rated. */
    suspend fun rateCurrent(
        session: SessionId,
        rating: Rating,
    ): CardId {
        val view = (loadSession(session) as DomainResult.Ok).value
        val card = requireNotNull(view.cursorCard) { "no current card" }
        rate(session, card, rating)
        return card
    }

    companion object {
        const val PACK = "pack-1"
    }
}
