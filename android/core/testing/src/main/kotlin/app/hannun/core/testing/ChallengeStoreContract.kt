package app.hannun.core.testing

import app.hannun.core.domain.model.ChallengeAttempt
import app.hannun.core.domain.model.ChallengeSession
import app.hannun.core.domain.port.ChallengeStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Instant

abstract class ChallengeStoreContract {
    protected abstract fun createStore(): ChallengeStore

    @Test
    fun `latest session recovers commit before navigation and uses deterministic start order`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction { it.latestSession() } shouldBe null
            val old = session("old")
            val next = session("new").copy(startedAt = old.startedAt.plusSeconds(1))
            store.transaction {
                it.saveSession(old)
                it.saveSession(next)
            }
            store.transaction { it.latestSession() } shouldBe next
            store.transaction { it.saveSession(old.copy(cursor = old.activityIds.size)) }
            store.transaction { it.latestSession() } shouldBe next
        }

    protected fun session(id: String = "s1") =
        ChallengeSession(id, "test-1", "payment", listOf("intro", "question"), 0, Instant.parse("2026-10-28T00:00:00Z"))

    protected fun attempt(
        id: String = "a1",
        sessionId: String = "s1",
        activity: String = "intro",
    ) = ChallengeAttempt(id, sessionId, activity, null, null, Instant.parse("2026-10-28T00:00:00Z"))

    @Test
    fun `sessions and append only responses round trip`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction { it.session("missing") } shouldBe null
            store.transaction {
                it.saveSession(session())
                it.insertAttempt(attempt())
            }
            store.transaction { it.session("s1") } shouldBe session()
            store.transaction { it.attempts("s1") } shouldBe listOf(attempt())
            store.transaction { it.saveSession(session().copy(cursor = 1)) }
            store.transaction { it.session("s1")!!.cursor } shouldBe 1
        }

    @Test
    fun `rollback removes every write and preserves prior responses`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction {
                it.saveSession(session())
                it.insertAttempt(attempt())
            }
            runCatching {
                store.transaction {
                    it.saveSession(session().copy(cursor = 1))
                    it.insertAttempt(attempt("a2", activity = "question"))
                    error("fail")
                }
            }.isFailure shouldBe true
            store.transaction { it.session("s1")!!.cursor } shouldBe 0
            store.transaction { it.attempts("s1") } shouldBe listOf(attempt())
        }

    @Test
    fun `response without session is rejected`(): Unit =
        runBlocking {
            val store = createStore()
            runCatching { store.transaction { it.insertAttempt(attempt()) } }.isFailure shouldBe true
        }

    @Test
    fun `duplicate response ID and duplicate activity are rejected without replacement`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction {
                it.saveSession(session())
                it.insertAttempt(attempt())
            }
            runCatching { store.transaction { it.insertAttempt(attempt("a2")) } }.isFailure shouldBe true
            runCatching { store.transaction { it.insertAttempt(attempt(activity = "question")) } }.isFailure shouldBe true
            store.transaction { it.attempts("s1") } shouldBe listOf(attempt())
        }

    @Test
    fun `concurrent transactions cannot insert two first responses`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction { it.saveSession(session()) }
            val successes =
                List(8) { index ->
                    async {
                        runCatching { store.transaction { it.insertAttempt(attempt("a$index")) } }.isSuccess
                    }
                }.awaitAll()
            successes.count { it } shouldBe 1
            store.transaction { it.attempts("s1").size } shouldBe 1
        }
}
