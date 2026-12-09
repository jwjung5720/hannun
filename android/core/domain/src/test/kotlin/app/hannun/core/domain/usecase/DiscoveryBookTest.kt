package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.DiscoveryMode
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.model.MissionId
import app.hannun.core.domain.rules.DiscoveryRules
import app.hannun.core.testing.FakeDiscoveryPhotos
import app.hannun.core.testing.FakeGalleryPhotos
import app.hannun.core.testing.FakeSignTextReader
import app.hannun.core.testing.InMemoryDiscoveryStore
import app.hannun.core.testing.InMemoryGalleryStore
import app.hannun.core.testing.aDiscovery
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class DiscoveryBookTest {
    private val store = InMemoryDiscoveryStore()
    private val photos = FakeDiscoveryPhotos()
    private val time = CurrentTime(Clock.fixed(Instant.parse("2026-10-31T09:00:00Z"), ZoneOffset.UTC))
    private val book = DiscoveryBook(store, photos, time)
    private val available = setOf("exit", "transfer", "subway", "takeout", "restroom").map(::CardId).toSet()

    private fun command(
        id: String = "d1",
        card: String = "exit",
        guess: String? = null,
        photo: String? = null,
        note: String? = null,
    ) = RecordDiscovery(id, CardId(card), guess?.let(::CardId), photo, note)

    @Test
    fun `photos and raw OCR remain in the gallery after passport cancellation or deletion`(): Unit =
        runBlocking {
            val archiveStore = InMemoryGalleryStore()
            val archive = FakeGalleryPhotos(photos)
            val gallery = SignGallery(archiveStore, archive, photos, time)
            val reading = DiscoveryBook(store, photos, time, reader = FakeSignTextReader(listOf("출구", "모르는 간판")), gallery = gallery)
            val name = reading.importPhoto("camera").valueOrNull()!!
            reading.suggest(name, mapOf(CardId("exit") to "출구")) shouldBe listOf(CardId("exit"))
            reading.discardPhoto(name)
            reading.cleanOrphans(emptySet())
            gallery
                .list()
                .valueOrNull()!!
                .single()
                .recognizedText shouldBe "출구\n모르는 간판"
            archive.stored shouldBe setOf(name)
            photos.stored shouldBe emptySet()
            val second = reading.importPhoto("camera").valueOrNull()!!
            reading.record(command(photo = second), available)
            reading.delete("d1")
            archive.stored shouldBe setOf(name, second)
        }

    @Test
    fun `legacy source photos are kept until the migrated gallery copy can be made`(): Unit =
        runBlocking {
            val name = photos.import("camera")
            val archiveStore = InMemoryGalleryStore()
            archiveStore.insert(GalleryPhoto(name, time.now()))
            val archive = FakeGalleryPhotos(photos)
            archive.failCopy = true
            val gallery = SignGallery(archiveStore, archive, photos, time)
            val preserving = DiscoveryBook(store, photos, time, gallery = gallery)
            store.insert(aDiscovery("d1", photo = name))
            preserving.delete("d1")
            preserving.cleanOrphans(emptySet())
            photos.stored shouldBe setOf(name)
            archive.failCopy = false
            gallery.list()
            preserving.cleanOrphans(emptySet())
            photos.stored shouldBe emptySet()
            archive.stored shouldBe setOf(name)
        }

    @Test
    fun `helped and guessed discoveries are recorded separately with a trimmed note`(): Unit =
        runBlocking {
            book.record(command("d1", note = "  역 3번 출구  "), available).valueOrNull() shouldBe
                aDiscovery("d1", at = "2026-10-31T09:00:00Z", note = "역 3번 출구")
            book.record(command("d2", card = "takeout", guess = "exit"), available).valueOrNull()!!.let {
                it.mode shouldBe DiscoveryMode.GUESSED
                it.guessedCorrectly shouldBe false
            }
            book.record(command("d3", card = "restroom", guess = "restroom", note = "   "), available).valueOrNull()!!.let {
                it.guessedCorrectly shouldBe true
                it.note shouldBe null
            }
            book.list().valueOrNull()!!.map { it.id } shouldBe listOf("d3", "d2", "d1")
        }

    @Test
    fun `unknown cards, unknown guesses and long notes are rejected without writing`(): Unit =
        runBlocking {
            book.record(command(card = "busstop"), available).errorOrNull() shouldBe DiscoveryError.UNKNOWN_CARD
            book.record(command(guess = "busstop"), available).errorOrNull() shouldBe DiscoveryError.INVALID
            book.record(command(note = "가".repeat(81)), available).errorOrNull() shouldBe DiscoveryError.INVALID
            book.record(command(photo = "../escape.jpg"), available).errorOrNull() shouldBe DiscoveryError.INVALID
            store.all() shouldBe emptyList()
        }

    @Test
    fun `retrying the same record after an uncertain failure never duplicates it`(): Unit =
        runBlocking {
            store.failWrites = true
            book.record(command(photo = "p.jpg"), available).errorOrNull() shouldBe DiscoveryError.STORAGE
            store.failWrites = false
            book.record(command(photo = "p.jpg"), available).valueOrNull()!!.id shouldBe "d1"
            book.record(command(photo = "p.jpg"), available).valueOrNull()!!.id shouldBe "d1"
            store.all().size shouldBe 1
        }

    @Test
    fun `deleting removes the record first and its photo best effort`(): Unit =
        runBlocking {
            val photo = book.importPhoto("content://picked/1").valueOrNull()!!
            book.record(command(photo = photo), available)
            photos.failDelete = true
            book.delete("d1").valueOrNull() shouldBe Unit
            store.all() shouldBe emptyList()
            photos.failDelete = false
            book.cleanOrphans(keep = emptySet())
            photos.stored shouldBe emptySet()
        }

    @Test
    fun `failed photo import and failed deletes are typed errors`(): Unit =
        runBlocking {
            photos.failImport = true
            book.importPhoto("content://bad").errorOrNull() shouldBe DiscoveryError.PHOTO
            store.insert(aDiscovery("d1"))
            store.failWrites = true
            book.delete("d1").errorOrNull() shouldBe DiscoveryError.STORAGE
            book.deleteAll().errorOrNull() shouldBe DiscoveryError.STORAGE
            store.failWrites = false
            book.deleteAll().valueOrNull() shouldBe Unit
            store.all() shouldBe emptyList()
        }

    @Test
    fun `orphan cleanup keeps referenced photos and the one being recorded`(): Unit =
        runBlocking {
            val kept = book.importPhoto("a").valueOrNull()!!
            val pending = book.importPhoto("b").valueOrNull()!!
            val orphan = book.importPhoto("c").valueOrNull()!!
            book.record(command(photo = kept), available)
            book.cleanOrphans(keep = setOf(pending))
            photos.stored shouldBe setOf(kept, pending)
            photos.stored.contains(orphan) shouldBe false
        }

    @Test
    fun `recognized text suggests installed cards in reading order ignoring OCR spacing`(): Unit =
        runBlocking {
            val korean = mapOf("exit" to "출구", "transfer" to "환승", "restroom" to "화장실", "takeout" to "포장").mapKeys { CardId(it.key) }
            DiscoveryRules.suggest(listOf("3번 출구 →", "환 승 통로"), korean) shouldBe listOf(CardId("exit"), CardId("transfer"))
            DiscoveryRules.suggest(listOf("화장실·포장 가능"), korean) shouldBe listOf(CardId("restroom"), CardId("takeout"))
            DiscoveryRules.suggest(listOf("EXIT", ""), korean) shouldBe emptyList()
            DiscoveryRules.suggest(listOf("출구 출구"), korean) shouldBe listOf(CardId("exit"))
        }

    @Test
    fun `text reading is optional and failures only mean no suggestions`(): Unit =
        runBlocking {
            val korean = mapOf(CardId("exit") to "출구")
            val reader = FakeSignTextReader(listOf("출구"))
            val reading = DiscoveryBook(store, photos, time, reader = reader)
            reading.suggest("p.jpg", korean) shouldBe listOf(CardId("exit"))
            reader.fail = true
            reading.suggest("p.jpg", korean) shouldBe emptyList()
            book.suggest("p.jpg", korean) shouldBe emptyList()
            reading.canRead shouldBe true
            book.canRead shouldBe false
        }

    @Test
    fun `missions count distinct found cards among those installed`(): Unit =
        runBlocking {
            val found = listOf(aDiscovery("1", "exit"), aDiscovery("2", "exit"), aDiscovery("3", "takeout"))
            val missions = DiscoveryRules.missions(found, available).associateBy { it.id }
            missions.getValue(MissionId.SUBWAY).cardIds.map { it.value } shouldBe listOf("exit", "transfer", "subway")
            missions.getValue(MissionId.SUBWAY).found shouldBe setOf(CardId("exit"))
            missions.getValue(MissionId.SUBWAY).complete shouldBe false
            missions.getValue(MissionId.CAFE).complete shouldBe true
            missions.getValue(MissionId.FACILITY).cardIds shouldBe listOf(CardId("restroom"))
            DiscoveryRules.missions(found, setOf(CardId("exit"))).map { it.id } shouldBe listOf(MissionId.SUBWAY)
        }

    @Test
    fun `guess choices are stable for a seed, include the answer once and never repeat`(): Unit =
        runBlocking {
            val pool = available.toList()
            val first = DiscoveryRules.choices(CardId("exit"), pool, "d1")
            first shouldBe DiscoveryRules.choices(CardId("exit"), pool.reversed(), "d1")
            first.size shouldBe 3
            first.count { it == CardId("exit") } shouldBe 1
            first.distinct().size shouldBe 3
            DiscoveryRules.choices(CardId("exit"), listOf(CardId("exit"), CardId("subway")), "x").toSet() shouldBe
                setOf(CardId("exit"), CardId("subway"))
        }
}
