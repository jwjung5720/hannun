package app.hannun.core.data

import app.hannun.core.domain.port.ChallengeStore
import app.hannun.core.testing.ChallengeStoreContract
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class RoomChallengeStoreTest : ChallengeStoreContract() {
    private val databases = mutableListOf<LearningDatabase>()

    @Test
    fun `Room enforces foreign keys for challenge responses`(): Unit =
        runBlocking {
            runCatching { createStore().transaction { it.insertAttempt(attempt()) } }.isFailure shouldBe true
        }

    override fun createStore(): ChallengeStore {
        val database = LearningDatabase.open(RuntimeEnvironment.getApplication(), null)
        databases.add(database)
        return RoomChallengeStore(database)
    }

    @After
    fun close() {
        databases.forEach { it.close() }
    }
}
