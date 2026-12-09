package app.hannun.core.data

import app.hannun.core.domain.port.DiscoveryStore
import app.hannun.core.testing.DiscoveryStoreContract
import app.hannun.core.testing.aDiscovery
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class RoomDiscoveryStoreTest : DiscoveryStoreContract() {
    private val databases = mutableListOf<LearningDatabase>()

    override fun createStore(): DiscoveryStore {
        val database = LearningDatabase.open(RuntimeEnvironment.getApplication(), null)
        databases.add(database)
        return RoomDiscoveryStore(database)
    }

    @Test
    fun `a corrupt row is skipped and kept instead of crashing the passport`(): Unit =
        runBlocking {
            val database = LearningDatabase.open(RuntimeEnvironment.getApplication(), null).also(databases::add)
            val store = RoomDiscoveryStore(database)
            store.insert(aDiscovery("ok"))
            database.openHelper.writableDatabase.execSQL(
                "INSERT INTO discovery VALUES ('bad', 'exit', 0, 'HELPED', 1, '../x.jpg', NULL)",
            )
            store.all().map { it.id } shouldBe listOf("ok")
            database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM discovery").use {
                it.moveToFirst()
                it.getInt(0) shouldBe 2
            }
        }

    @Test
    fun `progress reset keeps the personal passport`(): Unit =
        runBlocking {
            val database = LearningDatabase.open(RuntimeEnvironment.getApplication(), null).also(databases::add)
            RoomDiscoveryStore(database).insert(aDiscovery("kept"))
            RoomLearningStore(database).resetProgress()
            RoomDiscoveryStore(database).all().map { it.id } shouldBe listOf("kept")
        }

    @After
    fun close() {
        databases.forEach { it.close() }
    }
}
