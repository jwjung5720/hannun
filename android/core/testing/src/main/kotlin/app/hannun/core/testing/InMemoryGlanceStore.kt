package app.hannun.core.testing

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.GlanceTrial
import app.hannun.core.domain.port.GlanceStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.jupiter.api.Test
import java.time.Instant

fun aGlance(
    id: String = "g1",
    card: String = "exit",
    choice: String = card,
    exposure: Int = GlanceTrial.GLANCE_START_MS,
    session: String = "s1",
    at: String = "2026-10-31T00:00:00Z",
    shown: Int = exposure,
) = GlanceTrial(id, session, CardId(card), exposure, shown, CardId(choice), Instant.parse(at))

class InMemoryGlanceStore : GlanceStore {
    private val mutex = Mutex()
    private val rows = linkedMapOf<String, GlanceTrial>()
    var failWrites = false

    override suspend fun trials(): List<GlanceTrial> =
        mutex.withLock {
            rows.values.sortedWith(compareBy<GlanceTrial> { it.answeredAt }.thenBy { it.id })
        }

    override suspend fun insert(trial: GlanceTrial) =
        mutex.withLock {
            check(!failWrites) { "injected" }
            check(trial.id !in rows) { "Duplicate glance trial" }
            rows[trial.id] = trial
        }
}

/** Every GlanceStore adapter must pass this suite (in-memory and Room). */
abstract class GlanceStoreContract {
    protected abstract fun createStore(): GlanceStore

    @Test
    fun `trials round trip oldest first with an ID tie break`(): Unit =
        runBlocking {
            val store = createStore()
            store.trials() shouldBe emptyList()
            val late = aGlance("a", at = "2026-10-31T00:00:02Z")
            val tieHigh = aGlance("c", card = "takeout", choice = "exit", exposure = 800, shown = 812)
            val tieLow = aGlance("b", exposure = 1250)
            store.insert(late)
            store.insert(tieHigh)
            store.insert(tieLow)
            store.trials() shouldBe listOf(tieLow, tieHigh, late)
        }

    @Test
    fun `duplicate trial ids are rejected without changing the history`(): Unit =
        runBlocking {
            val store = createStore()
            store.insert(aGlance("a"))
            runCatching { store.insert(aGlance("a", choice = "takeout")) }.isFailure shouldBe true
            store.trials() shouldBe listOf(aGlance("a"))
        }
}
