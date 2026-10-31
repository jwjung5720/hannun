package app.hannun.core.testing

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Discovery
import app.hannun.core.domain.model.DiscoveryMode
import app.hannun.core.domain.port.DiscoveryStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Instant

fun aDiscovery(
    id: String = "d1",
    card: String = "exit",
    at: String = "2026-10-31T00:00:00Z",
    mode: DiscoveryMode = DiscoveryMode.HELPED,
    guessedCorrectly: Boolean? = null,
    photo: String? = null,
    note: String? = null,
) = Discovery(id, CardId(card), Instant.parse(at), mode, guessedCorrectly, photo, note)

/** Every DiscoveryStore adapter must pass this suite (in-memory and Room). */
abstract class DiscoveryStoreContract {
    protected abstract fun createStore(): DiscoveryStore

    @Test
    fun `records round trip newest first with a deterministic tie break`(): Unit =
        runBlocking {
            val store = createStore()
            store.all() shouldBe emptyList()
            val old = aDiscovery("a", at = "2026-10-30T00:00:00Z")
            val tieLow = aDiscovery("b", mode = DiscoveryMode.GUESSED, guessedCorrectly = false, photo = "p1.jpg", note = "역 3번")
            val tieHigh = aDiscovery("c", card = "takeout", mode = DiscoveryMode.GUESSED, guessedCorrectly = true)
            store.insert(old)
            store.insert(tieLow)
            store.insert(tieHigh)
            store.all() shouldBe listOf(tieHigh, tieLow, old)
        }

    @Test
    fun `duplicate ids are rejected without changing the stored record`(): Unit =
        runBlocking {
            val store = createStore()
            store.insert(aDiscovery("a"))
            runCatching { store.insert(aDiscovery("a", card = "takeout")) }.isFailure shouldBe true
            store.all() shouldBe listOf(aDiscovery("a"))
        }

    @Test
    fun `delete returns the removed record so its photo can be cleaned up`(): Unit =
        runBlocking {
            val store = createStore()
            store.insert(aDiscovery("a", photo = "a.jpg"))
            store.insert(aDiscovery("b"))
            store.delete("missing") shouldBe null
            store.delete("a") shouldBe aDiscovery("a", photo = "a.jpg")
            store.all().map { it.id } shouldBe listOf("b")
            store.deleteAll().map { it.id } shouldBe listOf("b")
            store.all() shouldBe emptyList()
        }
}
