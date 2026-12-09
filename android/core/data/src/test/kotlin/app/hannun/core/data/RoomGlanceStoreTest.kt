package app.hannun.core.data

import app.hannun.core.domain.port.GlanceStore
import app.hannun.core.testing.GlanceStoreContract
import app.hannun.core.testing.aGlance
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class RoomGlanceStoreTest : GlanceStoreContract() {
    private val databases = mutableListOf<LearningDatabase>()

    private fun open() = LearningDatabase.open(RuntimeEnvironment.getApplication(), null).also(databases::add)

    override fun createStore(): GlanceStore = RoomGlanceStore(open())

    @Test
    fun `a corrupt row is skipped and kept`(): Unit =
        runBlocking {
            val database = open()
            RoomGlanceStore(database).insert(aGlance("ok"))
            database.openHelper.writableDatabase.execSQL("INSERT INTO glance_trial VALUES ('bad', 's', 'exit', 5, 0, 'exit', 0)")
            RoomGlanceStore(database).trials().map { it.id } shouldBe listOf("ok")
            database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM glance_trial").use {
                it.moveToFirst()
                it.getInt(0) shouldBe 2
            }
        }

    @Test
    fun `progress reset removes glance practice with the other learning records`(): Unit =
        runBlocking {
            val database = open()
            RoomGlanceStore(database).insert(aGlance("g"))
            RoomLearningStore(database).resetProgress()
            RoomGlanceStore(database).trials() shouldBe emptyList()
        }

    @After
    fun close() {
        databases.forEach { it.close() }
    }
}
