package app.hannun.core.data

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.usecase.RateCard
import app.hannun.core.domain.usecase.RateCommand
import app.hannun.core.domain.usecase.RecoverSessions
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.aSession
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class RoomUseCaseTest {
    private val db = LearningDatabase.open(RuntimeEnvironment.getApplication(), null)
    private val store = RoomLearningStore(db)
    private val time = CurrentTime(FakeClock())

    @After
    fun close() {
        db.close()
    }

    @Test
    fun `RAT-15 concurrent ratings commit only one event and progress increment`(): Unit =
        runBlocking {
            store.transaction { it.saveSession(aSession("s1")) }
            val rate = RateCard(store, time)
            val results =
                List(20) { index ->
                    async(Dispatchers.Default) {
                        rate(RateCommand(SessionId("s1"), CardId("c1"), Rating.GOT_IT, EventId("e$index")))
                    }
                }.awaitAll()
            results.count { it is DomainResult.Ok } shouldBe 1
            store.transaction {
                it.progress(CardId("c1"))?.consecutiveKnown shouldBe 1
                it.events(SessionId("s1")).size shouldBe 1
            }
        }

    @Test
    fun `SES-15 recovery completes result pending and clears undo`(): Unit =
        runBlocking {
            store.transaction { it.saveSession(aSession("s1", cardIds = listOf("c1"))) }
            RateCard(store, time)(RateCommand(SessionId("s1"), CardId("c1"), Rating.GOT_IT, EventId("e1")))
            RecoverSessions(store, time)()
            store.transaction {
                it.session(SessionId("s1"))?.status shouldBe SessionStatus.COMPLETED
                it.session(SessionId("s1"))?.undoableEventId shouldBe null
                it.events(SessionId("s1")).size shouldBe 1
            }
        }
}
