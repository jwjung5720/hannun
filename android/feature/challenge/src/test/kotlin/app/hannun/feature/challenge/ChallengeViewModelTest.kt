package app.hannun.feature.challenge

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ChallengeActivity
import app.hannun.core.domain.model.ChallengeAttempt
import app.hannun.core.domain.model.ChallengeCatalog
import app.hannun.core.domain.model.ChallengeChoice
import app.hannun.core.domain.model.ChallengeFragment
import app.hannun.core.domain.model.ChallengeKind
import app.hannun.core.domain.model.ChallengeLesson
import app.hannun.core.domain.model.ChallengePrompt
import app.hannun.core.domain.model.ChallengeSession
import app.hannun.core.domain.model.ChallengeTerm
import app.hannun.core.domain.model.ChallengeTranslation
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.port.ChallengeContentRepository
import app.hannun.core.domain.port.ChallengeStore
import app.hannun.core.domain.port.ChallengeTransaction
import app.hannun.core.domain.usecase.ChallengeEngine
import app.hannun.core.testing.InMemoryChallengeStore
import app.hannun.core.testing.SequentialIdGenerator
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ChallengeViewModelTest {
    private val memory = InMemoryChallengeStore()
    private val store = FailingChallengeStore(memory)
    private val content = TestChallengeContent(parkingCatalog(PublicationStatus.PUBLISHED))
    private val time = CurrentTime(Clock.fixed(Instant.parse("2026-10-31T00:00:00Z"), ZoneOffset.UTC))
    private val ids = SequentialIdGenerator("attempt")
    private val engine = ChallengeEngine(store, content, SequentialIdGenerator("session"), time)

    private fun model(
        scope: CoroutineScope,
        language: AppLanguage = AppLanguage.EN,
    ) = ChallengeViewModel(engine, content, ids, language, scope)

    private suspend fun attempts(): List<ChallengeAttempt> =
        memory.transaction { tx ->
            tx.latestSession()?.let { tx.attempts(it.id) }
                ?: emptyList()
        }

    private suspend fun session(): ChallengeSession? = memory.transaction { it.latestSession() }

    @Test
    fun `lists startable lessons with their Korean terms and no active challenge`(): Unit =
        runTest {
            val model = model(this)
            runCurrent()
            val state = model.state.value
            state.loading shouldBe false
            state.lessons.map { it.id } shouldBe listOf("parking")
            state.lessons.single().terms shouldBe listOf("가능", "불가")
            state.lessons.single().scoredCount shouldBe 2
            state.lessons.single().draft shouldBe false
            state.activity shouldBe null
            state.resume shouldBe null
        }

    @Test
    fun `draft lessons are hidden unless the composition root allows previews`(): Unit =
        runTest {
            content.value = parkingCatalog(PublicationStatus.DRAFT)
            val hidden = model(this)
            runCurrent()
            hidden.state.value.lessons shouldBe emptyList()
            hidden.accept(ChallengeIntent.Start("parking"))
            runCurrent()
            session() shouldBe null

            content.previews = true
            val preview = model(this)
            runCurrent()
            preview.state.value.lessons
                .single()
                .draft shouldBe true
        }

    @Test
    fun `home entry follows the same draft gate and tolerates broken content`(): Unit =
        runTest {
            content.value = parkingCatalog(PublicationStatus.DRAFT)
            content.hasStartableLessons(AppLanguage.EN) shouldBe false
            content.previews = true
            content.hasStartableLessons(AppLanguage.JA) shouldBe true
            content.value = parkingCatalog(PublicationStatus.DRAFT).copy(version = "manifest")
            content.hasStartableLessons(AppLanguage.EN) shouldBe false
            content.value = null
            content.hasStartableLessons(AppLanguage.EN) shouldBe false
        }

    @Test
    fun `explanation is shown immediately and acknowledged without a choice before moving on`(): Unit =
        runTest {
            val model = model(this)
            runCurrent()
            model.accept(ChallengeIntent.Start("parking"))
            runCurrent()
            val intro = model.state.value.activity!!
            intro.kind shouldBe ChallengeKind.EXPLAIN
            intro.explanation shouldBe "Allowed and unavailable differ."
            intro.signs.map { it.korean } shouldBe listOf("주차 가능", "주차 불가")
            intro.signs.first().highlights shouldBe listOf(ChallengeHighlight(3, 5))
            intro.answered shouldBe false
            model.accept(ChallengeIntent.Next)
            runCurrent()
            session()!!.cursor shouldBe 0
            model.accept(ChallengeIntent.Acknowledge)
            runCurrent()
            attempts().single().choiceId shouldBe null
            model.state.value.activity!!
                .answered shouldBe true
            model.accept(ChallengeIntent.Next)
            runCurrent()
            session()!!.cursor shouldBe 1
            model.state.value.activity!!
                .activityId shouldBe "compare"
        }

    @Test
    fun `scored question hides answer, feedback, explanation and hint highlights until answered`(): Unit =
        runTest {
            val model = startedAt("compare")
            val question = model.state.value.activity!!
            question.outcome shouldBe null
            question.explanation shouldBe null
            question.signs shouldBe emptyList()
            question.choices.map { it.text } shouldBe listOf("주차 가능", "주차 불가")
            question.choices.all { it.korean } shouldBe true
            question.choices.all { it.highlights.isEmpty() } shouldBe true
            question.toString().contains("Parking is allowed.") shouldBe false

            model.accept(ChallengeIntent.Choose("no"))
            runCurrent()
            val answered = model.state.value.activity!!
            answered.outcome!!.correct shouldBe false
            answered.outcome.selectedChoiceId shouldBe "no"
            answered.outcome.correctChoiceId shouldBe "yes"
            answered.outcome.feedback shouldBe "Parking is unavailable."
            answered.outcome.explanation shouldBe "가능 means allowed."
            answered.choices.first().highlights shouldBe listOf(ChallengeHighlight(3, 5))
        }

    @Test
    fun `repeated taps save only the first choice and never overwrite it`(): Unit =
        runTest {
            val model = startedAt("compare")
            model.accept(ChallengeIntent.Choose("yes"))
            model.accept(ChallengeIntent.Choose("no"))
            runCurrent()
            model.accept(ChallengeIntent.Choose("no"))
            runCurrent()
            attempts().filter { it.activityId == "compare" }.map { it.choiceId } shouldBe listOf("yes")
            model.state.value.activity!!
                .outcome!!
                .correct shouldBe true
        }

    @Test
    fun `failed answer keeps the question locked and retry resends the identical attempt`(): Unit =
        runTest {
            val model = startedAt("compare")
            store.failInsert = true
            model.accept(ChallengeIntent.Choose("no"))
            runCurrent()
            model.state.value.error shouldBe ChallengeUiError.STORAGE
            model.state.value.activity!!
                .outcome shouldBe null
            attempts().none { it.activityId == "compare" } shouldBe true
            model.accept(ChallengeIntent.Choose("yes"))
            runCurrent()
            store.attempted
                .filter { it.activityId == "compare" }
                .map { it.id to it.choiceId }
                .distinct()
                .size shouldBe 1
            store.failInsert = false
            model.accept(ChallengeIntent.Retry)
            runCurrent()
            val saved = attempts().single { it.activityId == "compare" }
            saved.choiceId shouldBe "no"
            saved.id shouldBe store.attempted.first { it.activityId == "compare" }.id
            model.state.value.error shouldBe null
        }

    @Test
    fun `failed advance stays on the answered activity and retry moves exactly one step`(): Unit =
        runTest {
            val model = startedAt("compare")
            model.accept(ChallengeIntent.Choose("yes"))
            runCurrent()
            store.failSave = true
            model.accept(ChallengeIntent.Next)
            runCurrent()
            model.state.value.error shouldBe ChallengeUiError.STORAGE
            model.state.value.activity!!
                .activityId shouldBe "compare"
            model.state.value.activity!!
                .answered shouldBe true
            store.failSave = false
            model.accept(ChallengeIntent.Retry)
            model.accept(ChallengeIntent.Next)
            runCurrent()
            session()!!.cursor shouldBe 2
            model.state.value.activity!!
                .activityId shouldBe "action"
        }

    @Test
    fun `language change only relocalizes the same activity and keeps the saved answer`(): Unit =
        runTest {
            val model = startedAt("compare")
            model.accept(ChallengeIntent.Choose("no"))
            runCurrent()
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            val japanese = model.state.value.activity!!
            japanese.activityId shouldBe "compare"
            japanese.language shouldBe AppLanguage.JA
            japanese.question shouldBe "駐車できるのはどちら"
            japanese.outcome!!.feedback shouldBe "駐車できません。"
            session()!!.cursor shouldBe 1
            attempts().size shouldBe 2
        }

    @Test
    fun `language change during a save relocalizes after the save finishes`(): Unit =
        runTest {
            val model = startedAt("compare")
            model.accept(ChallengeIntent.Choose("yes"))
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            model.state.value.activity!!
                .language shouldBe AppLanguage.JA
            model.state.value.activity!!
                .outcome!!
                .correct shouldBe true
        }

    @Test
    fun `language change while the write is suspended in storage still relocalizes its result`(): Unit =
        runTest {
            val model = startedAt("compare")
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            store.gate = gate
            model.accept(ChallengeIntent.Choose("yes"))
            runCurrent()
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            store.gate = null
            gate.complete(Unit)
            runCurrent()
            val shown = model.state.value.activity!!
            shown.outcome!!.correct shouldBe true
            shown.language shouldBe AppLanguage.JA
            shown.question shouldBe "駐車できるのはどちら"
        }

    @Test
    fun `recreated screen offers the unfinished challenge and resumes on the saved activity`(): Unit =
        runTest {
            val first = startedAt("compare")
            first.accept(ChallengeIntent.Choose("yes"))
            runCurrent()
            val recreated = model(this, AppLanguage.JA)
            runCurrent()
            val resume = recreated.state.value.resume!!
            resume.lessonId shouldBe "parking"
            resume.position shouldBe 1
            resume.total shouldBe 3
            recreated.state.value.activity shouldBe null
            recreated.accept(ChallengeIntent.Resume)
            runCurrent()
            val restored = recreated.state.value.activity!!
            restored.activityId shouldBe "compare"
            restored.outcome!!.correct shouldBe true
        }

    @Test
    fun `finishing shows the scored summary and is no longer offered as resumable`(): Unit =
        runTest {
            val model = startedAt("action")
            model.accept(ChallengeIntent.Choose("away"))
            runCurrent()
            model.accept(ChallengeIntent.Next)
            runCurrent()
            val summary = model.state.value.summary!!
            summary.scored shouldBe 2
            summary.correct shouldBe 2
            model.state.value.activity shouldBe null
            model.accept(ChallengeIntent.Lessons)
            runCurrent()
            model.state.value.summary shouldBe null
            model.state.value.resume shouldBe null
            model(this)
                .also { runCurrent() }
                .state.value.resume shouldBe null
        }

    @Test
    fun `missing catalog version reports content error without deleting the saved answer`(): Unit =
        runTest {
            val model = startedAt("compare")
            model.accept(ChallengeIntent.Choose("yes"))
            runCurrent()
            content.value = parkingCatalog(PublicationStatus.PUBLISHED).copy(version = "parking-2")
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            model.state.value.error shouldBe ChallengeUiError.CONTENT
            attempts().size shouldBe 2
            val recreated = model(this)
            runCurrent()
            recreated.state.value.error shouldBe ChallengeUiError.CONTENT
            recreated.state.value.lessons.size shouldBe 1
        }

    @Test
    fun `a session removed elsewhere returns to the lesson list`(): Unit =
        runTest {
            val model = startedAt("compare")
            store.lost = true
            model.accept(ChallengeIntent.Choose("yes"))
            runCurrent()
            model.state.value.activity shouldBe null
            model.state.value.error shouldBe ChallengeUiError.MISSING
            model.state.value.lessons.size shouldBe 1
        }

    private fun TestScope.startedAt(activityId: String): ChallengeViewModel {
        val model = model(this)
        runCurrent()
        model.accept(ChallengeIntent.Start("parking"))
        runCurrent()
        while (model.state.value.activity!!
                .activityId != activityId
        ) {
            val current = model.state.value.activity!!
            if (current.kind == ChallengeKind.EXPLAIN) {
                model.accept(ChallengeIntent.Acknowledge)
            } else {
                model.accept(ChallengeIntent.Choose(current.choices.first().id))
            }
            runCurrent()
            model.accept(ChallengeIntent.Next)
            runCurrent()
        }
        model.state.value.error shouldNotBe ChallengeUiError.STORAGE
        return model
    }
}

internal class TestChallengeContent(
    var value: ChallengeCatalog?,
    var previews: Boolean = false,
) : ChallengeContentRepository {
    override val previewsAllowed: Boolean get() = previews

    override suspend fun catalog(version: String?): ChallengeCatalog? = value?.takeIf { version == null || it.version == version }
}

/** Throws inside the transaction so the in-memory store rolls the whole write back. */
internal class FailingChallengeStore(
    private val inner: InMemoryChallengeStore,
) : ChallengeStore {
    var failInsert = false
    var failSave = false

    /** Simulates a progress reset from settings while this screen stays open. */
    var lost = false
    val attempted = mutableListOf<ChallengeAttempt>()

    /** Holds the next transaction open, like a slow Room write, until completed. */
    var gate: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    override suspend fun <T> transaction(block: suspend (ChallengeTransaction) -> T): T =
        inner.transaction { tx ->
            gate?.await()
            block(
                object : ChallengeTransaction by tx {
                    override suspend fun session(id: String): ChallengeSession? = if (lost) null else tx.session(id)

                    override suspend fun latestSession(): ChallengeSession? = if (lost) null else tx.latestSession()

                    override suspend fun saveSession(session: ChallengeSession) {
                        check(!failSave) { "injected" }
                        tx.saveSession(session)
                    }

                    override suspend fun insertAttempt(attempt: ChallengeAttempt) {
                        attempted += attempt
                        check(!failInsert) { "injected" }
                        tx.insertAttempt(attempt)
                    }
                },
            )
        }
}

internal fun parkingCatalog(status: PublicationStatus): ChallengeCatalog {
    val reviewer = if (status == PublicationStatus.DRAFT) null else "test-only-reviewer"
    val date = if (status == PublicationStatus.DRAFT) null else "2026-10-31"

    fun translation(
        question: String,
        explanation: String,
        choices: List<ChallengeChoice> = emptyList(),
    ) = ChallengeTranslation(question, explanation, choices, status, reviewer, date)
    return ChallengeCatalog(
        "parking-1",
        listOf(ChallengeTerm("allowed", "가능"), ChallengeTerm("unavailable", "불가")),
        listOf(
            ChallengePrompt("yes", "주차 가능", listOf(ChallengeFragment("allowed", 3, 5))),
            ChallengePrompt("no", "주차 불가", listOf(ChallengeFragment("unavailable", 3, 5))),
        ),
        listOf(
            ChallengeActivity(
                "intro",
                1,
                ChallengeKind.EXPLAIN,
                listOf("yes", "no"),
                null,
                mapOf(
                    "en" to translation("Read the parking word", "Allowed and unavailable differ."),
                    "ja" to translation("駐車の言葉を読む", "「가능」は可能、「불가」は不可です。"),
                ),
            ),
            ChallengeActivity(
                "compare",
                1,
                ChallengeKind.COMPARE,
                listOf("yes", "no"),
                "yes",
                mapOf(
                    "en" to
                        translation(
                            "Which sign allows parking?",
                            "가능 means allowed.",
                            listOf(
                                ChallengeChoice("yes", "주차 가능", "Parking is allowed."),
                                ChallengeChoice("no", "주차 불가", "Parking is unavailable."),
                            ),
                        ),
                    "ja" to
                        translation(
                            "駐車できるのはどちら",
                            "「가능」は可能です。",
                            listOf(
                                ChallengeChoice("yes", "주차 가능", "駐車できます。"),
                                ChallengeChoice("no", "주차 불가", "駐車できません。"),
                            ),
                        ),
                ),
            ),
            ChallengeActivity(
                "action",
                1,
                ChallengeKind.ACTION,
                listOf("no"),
                "away",
                mapOf(
                    "en" to
                        translation(
                            "You see this at a gate. What do you do?",
                            "불가 means unavailable.",
                            listOf(
                                ChallengeChoice("away", "Find another place to park.", "Parking is unavailable here."),
                                ChallengeChoice("park", "Park at the gate.", "Read the last word again."),
                            ),
                        ),
                ),
            ),
        ),
        listOf(ChallengeLesson("parking", listOf("intro", "compare", "action"))),
    )
}
