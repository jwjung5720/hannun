package app.hannun.core.data

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.ChallengeAttempt
import app.hannun.core.domain.model.ChallengeSession
import app.hannun.core.testing.aProgress
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class ChallengePersistenceTest {
    @Test
    fun `database is upgraded to v4 before challenge writes`() {
        val database = LearningDatabase.open(RuntimeEnvironment.getApplication(), null)
        try {
            database.openHelper.writableDatabase.version shouldBe 4
        } finally {
            database.close()
        }
    }

    @Test
    fun `reopen preserves first response and reset deletes both learning modes`(): Unit =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val name = "challenge-reopen.db"
            context.deleteDatabase(name)
            val now = Instant.parse("2026-10-28T00:00:00Z")
            val session = ChallengeSession("s1", "test-1", "payment", listOf("intro", "question"), 1, now)
            try {
                LearningDatabase.open(context, name).let { database ->
                    try {
                        RoomChallengeStore(database).transaction {
                            it.saveSession(session)
                            it.insertAttempt(ChallengeAttempt("a1", "s1", "intro", null, null, now))
                            it.insertAttempt(ChallengeAttempt("a2", "s1", "question", "before", true, now))
                        }
                        RoomLearningStore(database).transaction { it.saveProgress(aProgress("c1")) }
                    } finally {
                        database.close()
                    }
                }
                LearningDatabase.open(context, name).let { database ->
                    try {
                        val challenge = RoomChallengeStore(database)
                        challenge.transaction { it.session("s1") } shouldBe session
                        challenge.transaction { it.attempts("s1").size } shouldBe 2
                        RoomLearningStore(database).transaction { it.progress(CardId("c1")) } shouldBe aProgress("c1")
                        RoomLearningStore(database).resetProgress()
                        challenge.transaction { it.session("s1") } shouldBe null
                        challenge.transaction { it.attempts("s1") } shouldBe emptyList()
                        RoomLearningStore(database).transaction { it.allProgress() } shouldBe emptyMap()
                    } finally {
                        database.close()
                    }
                }
            } finally {
                context.deleteDatabase(name)
            }
        }
}
