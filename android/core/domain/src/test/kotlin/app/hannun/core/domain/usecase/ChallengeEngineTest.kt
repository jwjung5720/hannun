package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.port.ChallengeStore
import app.hannun.core.domain.port.ChallengeTransaction
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.testing.FakeChallengeContentRepository
import app.hannun.core.testing.InMemoryChallengeStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ChallengeEngineTest {
    private val store = InMemoryChallengeStore()
    private val content = FakeChallengeContentRepository()
    private val time = CurrentTime(Clock.fixed(Instant.parse("2026-10-28T00:00:00Z"), ZoneOffset.UTC))
    private val engine = ChallengeEngine(store, content, IdGenerator { "session" }, time)

    @Test
    fun `latest persisted session is recoverable without a navigation session ID`(): Unit =
        runBlocking {
            engine.start("payment", AppLanguage.EN)
            val recreated = ChallengeEngine(store, content, IdGenerator { "unused" }, time)
            recreated
                .resumeLatest(AppLanguage.JA)
                .valueOrNull()!!
                .session.id shouldBe "session"
            recreated
                .resumeLatest(AppLanguage.JA)
                .valueOrNull()!!
                .current!!
                .language shouldBe AppLanguage.EN
        }

    @Test
    fun `inconsistent saved cursor is a non destructive storage error`(): Unit =
        runBlocking {
            engine.start("payment", AppLanguage.EN)
            store.transaction { tx -> tx.saveSession(tx.session("session")!!.copy(cursor = 1)) }
            engine.load("session", AppLanguage.EN).errorOrNull() shouldBe ChallengeError.STORAGE
            store.transaction { it.session("session")!!.cursor } shouldBe 1
        }

    @Test
    fun `explanation is unscored and response survives engine recreation and language change`(): Unit =
        runBlocking {
            val initial = requireNotNull(engine.start("payment", AppLanguage.EN).valueOrNull())
            initial.session.currentActivityId shouldBe "intro"
            engine.advance("session", "intro", AppLanguage.EN).errorOrNull() shouldBe ChallengeError.STALE
            engine.answer(ChallengeAnswer("session", "intro", "a1", null), AppLanguage.EN).valueOrNull()!!.scoredCount shouldBe 0
            val restored = ChallengeEngine(store, content, IdGenerator { "unused" }, time).load("session", AppLanguage.JA).valueOrNull()!!
            restored.attempt!!.id shouldBe "a1"
            restored.current!!.fellBack shouldBe true
            restored.session.cursor shouldBe 0
            engine
                .advance("session", "intro", AppLanguage.JA)
                .valueOrNull()!!
                .session.currentActivityId shouldBe "question"
            engine.answer(ChallengeAnswer("session", "intro", "late", null), AppLanguage.EN).errorOrNull() shouldBe ChallengeError.STALE
        }

    @Test
    fun `first response is immutable concurrent retries are idempotent and choices are validated`(): Unit =
        runBlocking {
            engine.start("payment", AppLanguage.EN)
            engine.answer(ChallengeAnswer("session", "intro", "a1", null), AppLanguage.EN)
            engine.advance("session", "intro", AppLanguage.EN)
            engine.answer(ChallengeAnswer("session", "question", "a2", "missing"), AppLanguage.EN).errorOrNull() shouldBe
                ChallengeError.INVALID_CHOICE
            val command = ChallengeAnswer("session", "question", "a2", "after")
            List(8) { async { engine.answer(command, AppLanguage.EN).valueOrNull()!!.correctCount } }.awaitAll() shouldBe List(8) { 0 }
            store.transaction { it.attempts("session").size } shouldBe 2
            engine.answer(command.copy(choiceId = "before"), AppLanguage.EN).errorOrNull() shouldBe ChallengeError.ALREADY_ANSWERED
            engine
                .advance("session", "question", AppLanguage.EN)
                .valueOrNull()!!
                .session.completed shouldBe true
            engine.advance("session", "question", AppLanguage.EN).errorOrNull() shouldBe ChallengeError.STALE
        }

    @Test
    fun `missing pinned version preserves responses and does not use a newer answer key`(): Unit =
        runBlocking {
            engine.start("payment", AppLanguage.EN)
            engine.answer(ChallengeAnswer("session", "intro", "a1", null), AppLanguage.EN)
            content.value = content.value!!.copy(version = "test-2")
            engine.load("session", AppLanguage.EN).errorOrNull() shouldBe ChallengeError.CONTENT
            store.transaction { it.attempts("session").single().id } shouldBe "a1"
        }

    @Test
    fun `failed writes roll back and retry keeps the same answer and current activity`(): Unit =
        runBlocking {
            var fail = false
            val failing =
                object : ChallengeStore {
                    override suspend fun <T> transaction(block: suspend (ChallengeTransaction) -> T): T =
                        store.transaction {
                            val result = block(it)
                            if (fail) error("injected storage failure")
                            result
                        }
                }
            val subject = ChallengeEngine(failing, content, IdGenerator { "session" }, time)
            subject.start("payment", AppLanguage.EN)
            fail = true
            val command = ChallengeAnswer("session", "intro", "same-attempt", null)
            subject.answer(command, AppLanguage.EN).errorOrNull() shouldBe ChallengeError.STORAGE
            store.transaction { it.attempts("session") } shouldBe emptyList()
            fail = false
            subject
                .answer(command, AppLanguage.JA)
                .valueOrNull()!!
                .attempt!!
                .id shouldBe "same-attempt"
            fail = true
            subject.advance("session", "intro", AppLanguage.EN).errorOrNull() shouldBe ChallengeError.STORAGE
            store.transaction { it.session("session")!!.cursor } shouldBe 0
            fail = false
            subject
                .advance("session", "intro", AppLanguage.JA)
                .valueOrNull()!!
                .session.cursor shouldBe 1
        }

    @Test
    fun `unreviewed content cannot start a production lesson`(): Unit =
        runBlocking {
            content.value =
                content.value!!.let { catalog ->
                    catalog.copy(
                        activities =
                            catalog.activities.map { activity ->
                                activity.copy(
                                    translations =
                                        activity.translations.mapValues { (_, text) ->
                                            text.copy(status = app.hannun.core.domain.model.PublicationStatus.DRAFT)
                                        },
                                )
                            },
                    )
                }
            engine.start("payment", AppLanguage.EN).errorOrNull() shouldBe ChallengeError.UNAVAILABLE
            store.transaction { it.session("session") } shouldBe null
        }
}
