package app.hannun.feature.passport

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CardTranslation
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.ContentCard
import app.hannun.core.domain.model.DiscoveryMode
import app.hannun.core.domain.model.FocusRegion
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.LocalizedContent
import app.hannun.core.domain.model.MissionId
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.usecase.DiscoveryBook
import app.hannun.core.testing.FakeDiscoveryPhotos
import app.hannun.core.testing.FakeSignTextReader
import app.hannun.core.testing.InMemoryDiscoveryStore
import app.hannun.core.testing.SequentialIdGenerator
import app.hannun.core.testing.aDiscovery
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PassportViewModelTest {
    private val store = InMemoryDiscoveryStore()
    private val photos = FakeDiscoveryPhotos()
    private val time = CurrentTime(Clock.fixed(Instant.parse("2026-10-31T09:00:00Z"), ZoneOffset.UTC))
    private val book = DiscoveryBook(store, photos, time)
    private val content = TestContent()

    private fun TestScope.model(scope: CoroutineScope = this): PassportViewModel =
        PassportViewModel(book, content, SequentialIdGenerator("rec"), AppLanguage.EN, scope).also { runCurrent() }

    private fun TestScope.go(
        model: PassportViewModel,
        vararg intents: PassportIntent,
    ) {
        intents.forEach {
            model.accept(it)
            runCurrent()
        }
    }

    @Test
    fun `loads finds, missions and Korean-only word options`(): Unit =
        runTest {
            store.insert(aDiscovery("old", "exit", note = "역"))
            val model = model()
            val state = model.state.value
            state.loading shouldBe false
            state.available shouldBe true
            state.entries
                .single()
                .card!!
                .meaning shouldBe "Way out"
            state.missions.map { it.id } shouldBe listOf(MissionId.SUBWAY, MissionId.CAFE, MissionId.FACILITY)
            state.missions.first().found shouldBe setOf(CardId("exit"))
            go(model, PassportIntent.StartRecord, PassportIntent.SkipPhoto)
            model.state.value.words
                .map { it.korean } shouldBe listOf("출구", "환승", "포장", "화장실")
            model.state.value
                .toString()
                .contains("Way out") shouldBe true
            model.state.value.words
                .toString()
                .contains("Way out") shouldBe false
            model.state.value.reveal shouldBe null
        }

    @Test
    fun `asking for help reveals the meaning and saves a helped find with a note`(): Unit =
        runTest {
            val model = model()
            go(
                model,
                PassportIntent.StartRecord,
                PassportIntent.SkipPhoto,
                PassportIntent.PickWord(CardId("exit")),
            )
            model.state.value.draft!!
                .step shouldBe RecordStep.MODE
            model.state.value.reveal shouldBe null
            go(model, PassportIntent.ShowMeaning)
            model.state.value.reveal!!
                .card.meaning shouldBe "Way out"
            go(model, PassportIntent.Note("  Exit 3  "), PassportIntent.Save)
            model.state.value.draft shouldBe null
            val saved = store.all().single()
            saved.mode shouldBe DiscoveryMode.HELPED
            saved.note shouldBe "Exit 3"
            model.state.value.entries
                .single()
                .discovery.id shouldBe saved.id
        }

    @Test
    fun `guessing first hides the answer until a guess is made`(): Unit =
        runTest {
            val model = model()
            go(
                model,
                PassportIntent.StartRecord,
                PassportIntent.SkipPhoto,
                PassportIntent.PickWord(CardId("takeout")),
                PassportIntent.GuessFirst,
            )
            val choices = model.state.value.guesses
            choices.size shouldBe 3
            choices.count { it.id == CardId("takeout") } shouldBe 1
            model.state.value.reveal shouldBe null
            val wrong = choices.first { it.id != CardId("takeout") }
            go(model, PassportIntent.Guess(wrong.id))
            model.state.value.reveal!!
                .correct shouldBe false
            model.state.value.reveal!!
                .card.meaning shouldBe "To go"
            go(model, PassportIntent.Guess(CardId("takeout")))
            model.state.value.reveal!!
                .correct shouldBe false
            go(model, PassportIntent.Save)
            store.all().single().guessedCorrectly shouldBe false
        }

    @Test
    fun `a photo is imported once, replaced cleanly and discarded on cancel`(): Unit =
        runTest {
            val model = model()
            go(model, PassportIntent.StartRecord, PassportIntent.PhotoPicked("content://a"))
            val first =
                model.state.value.draft!!
                    .photo!!
            model.state.value.draft!!
                .step shouldBe RecordStep.WORD
            go(model, PassportIntent.Back, PassportIntent.PhotoPicked("content://b"))
            photos.stored shouldBe
                setOf(
                    model.state.value.draft!!
                        .photo!!,
                )
            photos.stored.contains(first) shouldBe false
            go(model, PassportIntent.Cancel)
            model.state.value.draft shouldBe null
            photos.stored shouldBe emptySet()
        }

    @Test
    fun `an unusable photo keeps the photo step and allows continuing without it`(): Unit =
        runTest {
            val model = model()
            photos.failImport = true
            go(model, PassportIntent.StartRecord, PassportIntent.PhotoPicked("content://bad"))
            model.state.value.error shouldBe PassportError.PHOTO
            model.state.value.draft!!
                .step shouldBe RecordStep.PHOTO
            go(model, PassportIntent.SkipPhoto)
            model.state.value.error shouldBe null
            model.state.value.draft!!
                .step shouldBe RecordStep.WORD
        }

    @Test
    fun `a failed save keeps the draft and retry saves exactly once`(): Unit =
        runTest {
            val model = model()
            go(
                model,
                PassportIntent.StartRecord,
                PassportIntent.PhotoPicked("content://a"),
                PassportIntent.PickWord(CardId("exit")),
                PassportIntent.ShowMeaning,
            )
            store.failWrites = true
            go(model, PassportIntent.Save)
            model.state.value.error shouldBe PassportError.STORAGE
            model.state.value.draft!!
                .step shouldBe RecordStep.REVEAL
            photos.stored.size shouldBe 1
            store.failWrites = false
            model.accept(PassportIntent.Retry)
            model.accept(PassportIntent.Save)
            runCurrent()
            store.all().size shouldBe 1
            store.all().single().photo shouldBe photos.stored.single()
        }

    @Test
    fun `deleting asks first and removes the record with its photo`(): Unit =
        runTest {
            val photo = photos.import("x")
            store.insert(aDiscovery("a", photo = photo))
            store.insert(aDiscovery("b", "takeout"))
            val model = model()
            go(model, PassportIntent.Delete("a"))
            store.all().size shouldBe 2
            model.state.value.delete shouldBe DeleteRequest.One("a")
            go(model, PassportIntent.DismissDelete, PassportIntent.ConfirmDelete)
            store.all().size shouldBe 2
            go(model, PassportIntent.Delete("a"), PassportIntent.ConfirmDelete)
            store.all().map { it.id } shouldBe listOf("b")
            photos.stored shouldBe emptySet()
            go(model, PassportIntent.DeleteAll, PassportIntent.ConfirmDelete)
            model.state.value.entries shouldBe emptyList()
        }

    @Test
    fun `leftover photos from an interrupted record are cleaned on open`(): Unit =
        runTest {
            val orphan = photos.import("x")
            val kept = photos.import("y")
            store.insert(aDiscovery("a", photo = kept))
            model()
            photos.stored shouldBe setOf(kept)
            photos.stored.contains(orphan) shouldBe false
        }

    @Test
    fun `language change relabels meanings and keeps the draft`(): Unit =
        runTest {
            val model = model()
            go(
                model,
                PassportIntent.StartRecord,
                PassportIntent.SkipPhoto,
                PassportIntent.PickWord(CardId("exit")),
                PassportIntent.ShowMeaning,
                PassportIntent.Note("memo"),
            )
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            model.state.value.reveal!!
                .card.meaning shouldBe "出口"
            model.state.value.draft!!
                .note shouldBe "memo"
        }

    @Test
    fun `search filters Korean words and an empty guide is unavailable`(): Unit =
        runTest {
            val model = model()
            go(model, PassportIntent.StartRecord, PassportIntent.SkipPhoto, PassportIntent.Query("화"))
            model.state.value.words
                .map { it.korean } shouldBe listOf("화장실")
            content.cards = emptyList()
            val empty = model()
            empty.state.value.available shouldBe false
            go(empty, PassportIntent.StartRecord)
            empty.state.value.draft shouldBe null
        }

    @Test
    fun `a camera photo returning after process death starts a record instead of being dropped`(): Unit =
        runTest {
            val recreated = model()
            recreated.state.value.draft shouldBe null
            go(recreated, PassportIntent.PhotoPicked("content://camera/capture"))
            val draft = recreated.state.value.draft!!
            draft.step shouldBe RecordStep.WORD
            photos.stored shouldBe setOf(draft.photo!!)
        }

    @Test
    fun `after the meaning was shown the same word cannot be recorded as guessed first`(): Unit =
        runTest {
            val model = model()
            go(
                model,
                PassportIntent.StartRecord,
                PassportIntent.SkipPhoto,
                PassportIntent.PickWord(CardId("exit")),
                PassportIntent.ShowMeaning,
                PassportIntent.Back,
                PassportIntent.PickWord(CardId("exit")),
                PassportIntent.GuessFirst,
            )
            model.state.value.guesses shouldBe emptyList()
            model.state.value.reveal!!
                .correct shouldBe null
            go(model, PassportIntent.Save)
            store.all().single().mode shouldBe DiscoveryMode.HELPED
        }

    @Test
    fun `a wrong guess cannot be retried after seeing the answer`(): Unit =
        runTest {
            val model = model()
            go(
                model,
                PassportIntent.StartRecord,
                PassportIntent.SkipPhoto,
                PassportIntent.PickWord(CardId("takeout")),
                PassportIntent.GuessFirst,
            )
            val wrong =
                model.state.value.guesses
                    .first { it.id != CardId("takeout") }
            go(
                model,
                PassportIntent.Guess(wrong.id),
                PassportIntent.Back,
                PassportIntent.PickWord(CardId("takeout")),
                PassportIntent.GuessFirst,
            )
            model.state.value.guesses shouldBe emptyList()
            go(model, PassportIntent.Save)
            store.all().single().mode shouldBe DiscoveryMode.HELPED
        }

    @Test
    fun `reading the photo runs only on request and suggests Korean without meanings`(): Unit =
        runTest {
            val reader = FakeSignTextReader(listOf("3번 출구", "화 장 실"))
            val model =
                PassportViewModel(
                    DiscoveryBook(store, photos, time, reader = reader),
                    content,
                    SequentialIdGenerator("rec"),
                    AppLanguage.EN,
                    this,
                )
            runCurrent()
            go(model, PassportIntent.StartRecord, PassportIntent.PhotoPicked("content://a"))
            model.state.value.canRead shouldBe true
            reader.requested shouldBe emptyList()
            model.state.value.suggestions shouldBe emptyList()
            go(model, PassportIntent.FindInPhoto)
            reader.requested shouldBe
                listOf(
                    model.state.value.draft!!
                        .photo!!,
                )
            model.state.value.suggestions
                .map { it.korean } shouldBe listOf("출구", "화장실")
            model.state.value.readFinished shouldBe true
            model.state.value.suggestions
                .toString()
                .contains("Way out") shouldBe false
            go(model, PassportIntent.PickWord(CardId("exit")))
            model.state.value.draft!!
                .step shouldBe RecordStep.MODE
        }

    @Test
    fun `failed or empty reading never blocks the record and a new photo clears old suggestions`(): Unit =
        runTest {
            val reader = FakeSignTextReader(listOf("출구"))
            val model =
                PassportViewModel(
                    DiscoveryBook(store, photos, time, reader = reader),
                    content,
                    SequentialIdGenerator("rec"),
                    AppLanguage.EN,
                    this,
                )
            runCurrent()
            go(model, PassportIntent.StartRecord, PassportIntent.PhotoPicked("content://a"), PassportIntent.FindInPhoto)
            model.state.value.suggestions.size shouldBe 1
            go(model, PassportIntent.Back, PassportIntent.PhotoPicked("content://b"))
            model.state.value.suggestions shouldBe emptyList()
            model.state.value.readFinished shouldBe false
            reader.fail = true
            go(model, PassportIntent.FindInPhoto)
            model.state.value.error shouldBe null
            model.state.value.readFinished shouldBe true
            model.state.value.suggestions shouldBe emptyList()
            model.state.value.words.size shouldBe 4
        }

    @Test
    fun `without a photo or a reader there is nothing to read`(): Unit =
        runTest {
            val model = model()
            model.state.value.canRead shouldBe false
            go(model, PassportIntent.StartRecord, PassportIntent.SkipPhoto, PassportIntent.FindInPhoto)
            model.state.value.readFinished shouldBe false
        }

    @Test
    fun `notes are limited to the stored maximum`(): Unit =
        runTest {
            val model = model()
            go(model, PassportIntent.StartRecord, PassportIntent.Note("가".repeat(200)))
            model.state.value.draft!!
                .note.length shouldBe 80
        }
}

internal class TestContent : ContentRepository {
    var cards: List<Triple<String, String, Pair<String, String>>> =
        listOf(
            Triple("exit", "출구", "Way out" to "出口"),
            Triple("transfer", "환승", "Transfer" to "乗り換え"),
            Triple("takeout", "포장", "To go" to "持ち帰り"),
            Triple("restroom", "화장실", "Restroom" to "トイレ"),
        )

    override suspend fun version(): String = "v1"

    override suspend fun cards(language: AppLanguage): List<LocalizedCard> =
        cards.map { (id, korean, meanings) ->
            fun translation(meaning: String) =
                CardTranslation(meaning, "Context $meaning", "문장", "Phrase", "Alt", null, null, PublicationStatus.DRAFT)
            val card =
                ContentCard(
                    CardId(id),
                    1,
                    Category.DAILY,
                    korean,
                    "$id.webp",
                    "$id.ogg",
                    FocusRegion(0.0, 0.0, 1.0, 1.0),
                    mapOf("en" to translation(meanings.first), "ja" to translation(meanings.second)),
                )
            val meaning = if (language == AppLanguage.JA) meanings.second else meanings.first
            LocalizedCard(card, LocalizedContent(translation(meaning), language, false))
        }
}
