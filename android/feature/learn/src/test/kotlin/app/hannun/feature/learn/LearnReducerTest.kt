package app.hannun.feature.learn

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.domain.usecase.RatingOutcome
import app.hannun.core.domain.usecase.SkipOutcome
import app.hannun.core.domain.usecase.UndoOutcome
import app.hannun.core.testing.aProgress
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LearnReducerTest {
    private val cards = listOf("a", "b", "c").map { CardUi(CardId(it), Category.DAILY, "표지$it", "meaning $it", "$it.webp", "$it.ogg") }
    private val reducer = LearnReducer(cards)
    private val session = aSession(cardIds = cards.map { it.id.value })
    private val view = SessionRules.view(session, emptyList())
    private val initial get() = reducer.initial(view).state

    private fun commit(state: LearnState = initial) = reducer.reduce(state, LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))

    @Test
    fun `stale session refresh is token guarded preserves motion and does not restore undo or an answer strip`() {
        val committing = commit(initial.copy(motion = MotionMode.REDUCED)).state
        reducer.refresh(initial, 1, view).state shouldBe initial
        reducer.refresh(committing, 0, view).state shouldBe committing
        val refreshed = reducer.refresh(committing, 1, outcome().view)
        refreshed.state.token shouldBe 1
        refreshed.state.motion shouldBe MotionMode.REDUCED
        refreshed.state.front!!.id shouldBe CardId("b")
        refreshed.state.undoAvailable shouldBe false
        refreshed.state.strip shouldBe null
        refreshed.effects.shouldContain(LearnEffect.CancelStripTimer)
        val next = commit(refreshed.state)
        next.state.token shouldBe 2
        reducer.reduce(next.state, LearnIntent.FlightFinished(1)).state shouldBe next.state
    }

    @Test
    fun `retrying a failed rating preserves its direction with a fresh token and ignores old completion`() {
        val committing = reducer.reduce(initial, LearnIntent.Commit(Rating.AGAIN, CommitSource.KEY)).state
        val failed = reducer.reduce(committing, LearnIntent.SaveFailed(1)).state
        reducer.reduce(failed, LearnIntent.RetryFailed).state shouldBe failed
        val returned = reducer.reduce(failed, LearnIntent.ReturnFinished(1)).state
        val retried = reducer.reduce(returned, LearnIntent.RetryFailed)
        retried.effects.shouldContain(LearnEffect.Rate(2, CardId("a"), Rating.AGAIN))
        retried.state.error shouldBe null
        reducer.reduce(retried.state, LearnIntent.SaveSucceeded(1, outcome())).state shouldBe retried.state
        reducer.reduce(initial, LearnIntent.RetryFailed).effects shouldBe emptyList()
    }

    @Test
    fun `retrying a failed undo repeats undo rather than rating the current card`() {
        val advanced =
            reducer
                .reduce(
                    reducer.reduce(commit().state, LearnIntent.SaveSucceeded(1, outcome())).state,
                    LearnIntent.FlightFinished(1),
                ).state
        val undoing = reducer.reduce(advanced, LearnIntent.UndoClicked).state
        val failed = reducer.reduce(undoing, LearnIntent.OperationFailed(2)).state
        val retried = reducer.reduce(failed, LearnIntent.RetryFailed)
        retried.effects.shouldContain(LearnEffect.Undo(3))
        retried.state.operation shouldBe PendingOperation(OperationKind.UNDO, 3)
    }

    @Test
    fun `retrying a failed skip repeats skip with no rating effect`() {
        val broken = reducer.reduce(initial, LearnIntent.ImageFailed(CardId("a"))).state
        val skipping = reducer.reduce(broken, LearnIntent.SkipCard).state
        val failed = reducer.reduce(skipping, LearnIntent.OperationFailed(1)).state
        val retried = reducer.reduce(failed, LearnIntent.RetryFailed)
        retried.effects.shouldContain(LearnEffect.Skip(2, CardId("a")))
        retried.effects.filterIsInstance<LearnEffect.Rate>().size shouldBe 0
    }

    private fun outcome(
        session: Session = this.session,
        rating: Rating = Rating.GOT_IT,
    ): RatingOutcome {
        val event = anEvent("rated-a", session.id, CardId("a").value, rating)
        val updated = session.copy(status = SessionRules.statusFor(session, listOf(event)), undoableEventId = event.id)
        return RatingOutcome(event, aProgress("a", lastRating = rating), SessionRules.view(updated, listOf(event)))
    }

    @Test
    fun `UI-02 tapping nudges without exposing an answer or changing progress`() {
        val next = reducer.reduce(initial, LearnIntent.CardTapped)
        next.state shouldBe initial
        next.effects.shouldContain(LearnEffect.Nudge)
        next.effects.shouldContain(LearnEffect.ShowHint)
        next.state.strip shouldBe null
    }

    @Test
    fun `commit locks duplicates stops audio and starts one save and flight`() {
        val next = commit()
        next.state.phase shouldBe LearnPhase.Committing(1, Rating.GOT_IT)
        next.effects.shouldContain(LearnEffect.Rate(1, CardId("a"), Rating.GOT_IT))
        next.effects.shouldContain(LearnEffect.Fly(1, Rating.GOT_IT, MotionMode.FULL))
        next.effects.shouldContain(LearnEffect.StopAudio)
        next.effects.shouldContain(LearnEffect.CommitHaptic)
        listOf(
            LearnIntent.Commit(Rating.AGAIN, CommitSource.SWIPE),
            LearnIntent.CardTapped,
            LearnIntent.UndoClicked,
            LearnIntent.SkipCard,
        ).forEach {
            reducer.reduce(next.state, it).state shouldBe next.state
            reducer.reduce(next.state, it).effects shouldBe emptyList()
        }
    }

    @Test
    fun `save and flight barrier covers both orders and never advances with only one completion`() {
        listOf(true, false).forEach { saveFirst ->
            val committing = commit().state
            val first = if (saveFirst) LearnIntent.SaveSucceeded(1, outcome()) else LearnIntent.FlightFinished(1)
            val second = if (saveFirst) LearnIntent.FlightFinished(1) else LearnIntent.SaveSucceeded(1, outcome())
            val waiting = reducer.reduce(committing, first)
            waiting.state.front!!.id shouldBe CardId("a")
            waiting.state.strip shouldBe null
            (waiting.state.phase is LearnPhase.Committing) shouldBe true
            val advanced = reducer.reduce(waiting.state, second)
            advanced.state.phase shouldBe LearnPhase.Idle
            advanced.state.front!!.id shouldBe CardId("b")
            advanced.state.stack.map { it.id } shouldBe listOf(CardId("c"))
            advanced.state.view!!.completedCount shouldBe 1
            advanced.state.strip!!
                .card.id shouldBe CardId("a")
            advanced.state.undoAvailable shouldBe true
            advanced.effects.shouldContain(LearnEffect.StartStripTimer(1))
        }
    }

    @Test
    fun `UI-14 failed save returns the card and keeps an error after return finishes`() {
        val failed = reducer.reduce(commit().state, LearnIntent.SaveFailed(1))
        failed.state.phase shouldBe LearnPhase.Returning(1)
        failed.state.front!!.id shouldBe CardId("a")
        failed.state.strip shouldBe null
        failed.effects shouldBe listOf(LearnEffect.Return(1, MotionMode.FULL))
        val returned = reducer.reduce(failed.state, LearnIntent.ReturnFinished(1))
        returned.state.phase shouldBe LearnPhase.Idle
        returned.state.error shouldBe LearnError.STORAGE
        returned.state.view!!.completedCount shouldBe 0
    }

    @Test
    fun `outdated save flight return and strip callbacks cannot change current work`() {
        val committing = commit().state
        listOf(
            LearnIntent.SaveSucceeded(0, outcome()),
            LearnIntent.SaveFailed(0),
            LearnIntent.FlightFinished(0),
            LearnIntent.ReturnFinished(0),
        ).forEach {
            reducer.reduce(committing, it).state shouldBe committing
        }
        val advanced =
            reducer
                .reduce(
                    reducer.reduce(committing, LearnIntent.SaveSucceeded(1, outcome())).state,
                    LearnIntent.FlightFinished(1),
                ).state
        reducer.reduce(advanced, LearnIntent.StripExpired(0)).state shouldBe advanced
        reducer.reduce(advanced, LearnIntent.StripExpired(1)).state.strip shouldBe null
    }

    @Test
    fun `UI-07 last card navigates once with last answer toast instead of a lingering strip`() {
        val one = session.copy(orderedCardIds = listOf(CardId("a")))
        val state = reducer.initial(SessionRules.view(one, emptyList())).state
        val saving = commit(state).state
        val saved = reducer.reduce(saving, LearnIntent.SaveSucceeded(1, outcome(one))).state
        val finished = reducer.reduce(saved, LearnIntent.FlightFinished(1))
        finished.state.front shouldBe null
        finished.state.strip shouldBe null
        finished.effects.shouldContain(LearnEffect.NavigateToResult(session.id))
        finished.effects.shouldContain(LearnEffect.LastAnswer(cards.first()))
        reducer.reduce(finished.state, LearnIntent.FlightFinished(1)).effects shouldBe emptyList()
    }

    @Test
    fun `UI-19 undo locks input and restores the card while invalidating the answer timer`() {
        val advanced =
            reducer
                .reduce(
                    reducer.reduce(commit().state, LearnIntent.SaveSucceeded(1, outcome())).state,
                    LearnIntent.FlightFinished(1),
                ).state
        val undoing = reducer.reduce(advanced, LearnIntent.UndoClicked)
        undoing.effects.shouldContain(LearnEffect.Undo(2))
        reducer.reduce(undoing.state, LearnIntent.Commit(Rating.AGAIN, CommitSource.KEY)).state shouldBe undoing.state
        val restored = reducer.reduce(undoing.state, LearnIntent.UndoSucceeded(2, UndoOutcome(null, view)))
        restored.state.front!!.id shouldBe CardId("a")
        restored.state.strip shouldBe null
        restored.state.undoAvailable shouldBe false
        restored.state.view!!.completedCount shouldBe 0
        restored.effects.shouldContain(LearnEffect.CancelStripTimer)
    }

    @Test
    fun `UI-15 and 16 image failure blocks evaluation and skip decreases only the denominator`() {
        val broken = reducer.reduce(initial, LearnIntent.ImageFailed(CardId("a"))).state
        reducer.reduce(broken, LearnIntent.Commit(Rating.GOT_IT, CommitSource.SWIPE)).state shouldBe broken
        val retry = reducer.reduce(broken, LearnIntent.RetryImage)
        retry.state.imageError shouldBe true
        retry.effects shouldBe listOf(LearnEffect.ReloadImage(CardId("a")))
        reducer.reduce(retry.state, LearnIntent.ImageLoaded(CardId("a"))).state.imageError shouldBe false
        val skipping = reducer.reduce(broken, LearnIntent.SkipCard)
        skipping.effects.shouldContain(LearnEffect.Skip(1, CardId("a")))
        val skippedView = SessionRules.view(session.copy(skippedCardIds = setOf(CardId("a"))), emptyList())
        val skipped = reducer.reduce(skipping.state, LearnIntent.SkipSucceeded(1, SkipOutcome(skippedView)))
        skipped.state.front!!.id shouldBe CardId("b")
        skipped.state.view!!.plannedCount shouldBe 2
        skipped.state.view.completedCount shouldBe 0
        skipped.state.strip shouldBe null
    }

    @Test
    fun `background stops audio without removing the answer or cancelling its deadline`() {
        val advanced =
            reducer
                .reduce(
                    reducer.reduce(commit().state, LearnIntent.SaveSucceeded(1, outcome())).state,
                    LearnIntent.FlightFinished(1),
                ).state
        val background = reducer.reduce(advanced, LearnIntent.Backgrounded)
        background.state shouldBe advanced
        background.effects.shouldContainExactly(LearnEffect.StopAudio)
    }

    @Test
    fun `reduced motion requests immediate flight while preserving the save barrier`() {
        val reduced = reducer.reduce(initial, LearnIntent.MotionChanged(MotionMode.REDUCED)).state
        val saving = commit(reduced)
        saving.effects.shouldContain(LearnEffect.Fly(1, Rating.GOT_IT, MotionMode.REDUCED))
        val flight = reducer.reduce(saving.state, LearnIntent.FlightFinished(1))
        flight.state.front!!.id shouldBe CardId("a")
        flight.state.strip shouldBe null
    }

    @Test
    fun `auxiliary actions never reveal or rate the current card and stay locked during a commit`() {
        val actions =
            listOf(
                LearnIntent.ListenClicked to listOf(LearnEffect.PlayAudio(CardId("a"))),
                LearnIntent.ZoomClicked to listOf(LearnEffect.StopAudio, LearnEffect.OpenZoom(CardId("a"))),
                LearnIntent.ReportClicked to listOf(LearnEffect.StopAudio, LearnEffect.OpenReport(CardId("a"))),
                LearnIntent.LeaveClicked to listOf(LearnEffect.StopAudio, LearnEffect.ConfirmLeave),
            )
        actions.forEach { (intent, effects) ->
            reducer.reduce(initial, intent).effects shouldBe effects
            reducer.reduce(initial, intent).state shouldBe initial
            reducer.reduce(commit().state, intent).effects shouldBe emptyList()
        }
        val advanced =
            reducer
                .reduce(
                    reducer.reduce(commit().state, LearnIntent.SaveSucceeded(1, outcome())).state,
                    LearnIntent.FlightFinished(1),
                ).state
        reducer.reduce(advanced, LearnIntent.StripListenClicked).effects shouldBe listOf(LearnEffect.PlayAudio(CardId("a")))
        reducer.reduce(advanced, LearnIntent.StripPhraseClicked).effects shouldBe
            listOf(LearnEffect.StopAudio, LearnEffect.OpenPhrase(CardId("a")))
        val leaving = reducer.reduce(advanced, LearnIntent.LeaveConfirmed)
        leaving.state.strip shouldBe null
        leaving.effects.shouldContain(LearnEffect.CancelStripTimer)
        leaving.effects.shouldContain(LearnEffect.NavigateHome)
    }

    @Test
    fun `exit requests lock further actions before the host consumes navigation`() {
        val leaving = reducer.reduce(initial, LearnIntent.LeaveConfirmed)
        leaving.effects.shouldContain(LearnEffect.NavigateHome)
        val result = reducer.initial(outcome(session.copy(orderedCardIds = listOf(CardId("a")))).view)
        listOf(leaving.state, result.state).forEach { exiting ->
            val actions = listOf(LearnIntent.Commit(Rating.AGAIN, CommitSource.KEY), LearnIntent.LeaveConfirmed, LearnIntent.LeaveClicked)
            actions.forEach { intent ->
                reducer.reduce(exiting, intent).state shouldBe exiting
                reducer.reduce(exiting, intent).effects shouldBe emptyList()
            }
        }
    }

    @Test
    fun `closed sessions cannot expose an interactive front card`() {
        listOf(SessionStatus.COMPLETED, SessionStatus.ABANDONED, SessionStatus.UNAVAILABLE).forEach { status ->
            val closed = reducer.initial(SessionRules.view(session.copy(status = status), emptyList()))
            closed.state.error shouldBe LearnError.UNAVAILABLE
            closed.state.front shouldBe null
            reducer.reduce(closed.state, LearnIntent.Commit(Rating.AGAIN, CommitSource.BUTTON)).effects shouldBe emptyList()
        }
    }

    @Test
    fun `transition matrix rejects stale callbacks and preserves invariants for every phase`() {
        val committing = commit().state
        val rated = outcome()
        val advanced =
            reducer
                .reduce(
                    reducer.reduce(committing, LearnIntent.SaveSucceeded(1, rated)).state,
                    LearnIntent.FlightFinished(1),
                ).state
        val skipping = SessionRules.view(session.copy(skippedCardIds = setOf(CardId("a"))), emptyList())
        val skippedAll =
            SessionRules.view(
                session.copy(skippedCardIds = session.orderedCardIds.toSet(), status = SessionStatus.UNAVAILABLE),
                emptyList(),
            )
        val finished = outcome(session.copy(orderedCardIds = listOf(CardId("a")))).view
        val states =
            listOf(
                initial,
                initial.copy(front = null, stack = CardQueue()),
                initial.copy(loading = true),
                initial.copy(imageError = true),
                advanced,
                committing,
                committing.copy(phase = LearnPhase.Committing(1, Rating.GOT_IT, outcome = rated)),
                committing.copy(phase = LearnPhase.Committing(1, Rating.GOT_IT, flightDone = true)),
                initial.copy(phase = LearnPhase.Returning(1), error = LearnError.STORAGE),
                advanced.copy(operation = PendingOperation(OperationKind.UNDO, 1)),
                initial.copy(operation = PendingOperation(OperationKind.SKIP, 1), imageError = true),
                initial.copy(motion = MotionMode.REDUCED),
            )
        val callbacks =
            listOf(0L, 1L, 2L).flatMap { token ->
                listOf(
                    LearnIntent.SaveSucceeded(token, rated),
                    LearnIntent.SaveFailed(token),
                    LearnIntent.FlightFinished(token),
                    LearnIntent.ReturnFinished(token),
                    LearnIntent.StripExpired(token),
                    LearnIntent.OperationFailed(token),
                    LearnIntent.UndoSucceeded(token, UndoOutcome(null, view)),
                    LearnIntent.SkipSucceeded(token, SkipOutcome(skipping)),
                    LearnIntent.SkipSucceeded(token, SkipOutcome(skippedAll)),
                    LearnIntent.SkipSucceeded(token, SkipOutcome(finished)),
                )
            }
        val actions =
            listOf(
                LearnIntent.CardTapped,
                LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON),
                LearnIntent.Commit(Rating.AGAIN, CommitSource.SWIPE),
                LearnIntent.UndoClicked,
                LearnIntent.SkipCard,
                LearnIntent.RetryImage,
                LearnIntent.ListenClicked,
                LearnIntent.StripListenClicked,
                LearnIntent.StripPhraseClicked,
                LearnIntent.ZoomClicked,
                LearnIntent.ReportClicked,
                LearnIntent.LeaveClicked,
                LearnIntent.LeaveConfirmed,
                LearnIntent.Backgrounded,
                LearnIntent.MotionChanged(MotionMode.FULL),
                LearnIntent.MotionChanged(MotionMode.REDUCED),
                LearnIntent.ImageFailed(CardId("a")),
                LearnIntent.ImageFailed(CardId("b")),
                LearnIntent.ImageLoaded(CardId("a")),
                LearnIntent.ImageLoaded(CardId("b")),
            )
        states.forEach { state ->
            (callbacks + actions).forEach { intent ->
                val transition = reducer.reduce(state, intent)
                transition.state.sessionId shouldBe state.sessionId
                if (intent == LearnIntent.CardTapped) transition.state shouldBe state
                val writes = transition.effects.filterIsInstance<LearnEffect.Rate>()
                if (writes.isNotEmpty()) {
                    (intent is LearnIntent.Commit) shouldBe true
                    state.phase shouldBe LearnPhase.Idle
                    state.operation shouldBe null
                    state.imageError shouldBe false
                    writes.size shouldBe 1
                    transition.state.token shouldBe state.token + 1
                }
            }
        }
        reducer.initial(finished).effects shouldBe listOf(LearnEffect.NavigateToResult(session.id))
        LearnReducer(emptyList()).initial(view).state.error shouldBe LearnError.CONTENT
        LearnReducer(cards.take(1))
            .initial(view)
            .state.stack.size shouldBe 0
        val skippedFuture = SessionRules.view(session.copy(skippedCardIds = setOf(CardId("b"))), emptyList())
        reducer
            .initial(skippedFuture)
            .state.stack
            .map { it.id } shouldBe listOf(CardId("c"))
    }
}
