package app.hannun.core.data

import app.hannun.core.domain.port.LearningStore
import app.hannun.core.testing.LearningStoreContract
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class RoomLearningStoreTest : LearningStoreContract() {
    private val databases = mutableListOf<LearningDatabase>()

    @Test
    fun `foreign key rejects an event without a session`(): Unit =
        kotlinx.coroutines.runBlocking {
            val store = createStore()
            val failure =
                runCatching {
                    store.transaction {
                        it.saveEvent(
                            app.hannun.core.testing
                                .anEvent("orphan"),
                        )
                    }
                }
            org.junit.Assert.assertTrue(failure.exceptionOrNull() is IllegalStateException)
        }

    override fun createStore(): LearningStore {
        val database = LearningDatabase.open(RuntimeEnvironment.getApplication(), null)
        databases.add(database)
        return RoomLearningStore(database)
    }

    @After
    fun closeDatabases() {
        databases.forEach { it.close() }
    }
}
