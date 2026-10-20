package app.hannun.app

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.testing.aProgress
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class PersistenceWiringTest {
    @Test
    fun `application root wires persistent learning and settings stores`(): Unit =
        runBlocking {
            val app = RuntimeEnvironment.getApplication() as HannunApplication
            val container = app.container
            container.learningStore.transaction { it.saveProgress(aProgress("c1")) }
            container.settings.update { it.copy(appLanguage = "ja") }
            container.resetProgress()
            container.learningStore.transaction { it.allProgress().size } shouldBe 0
            container.settings.values
                .first()
                .appLanguage shouldBe "ja"
            container.content.version() shouldBe "base-1"
            container.content.cards(AppLanguage.EN).size shouldBe 10
            AppContainer(app).content.cards(AppLanguage.EN) shouldBe emptyList()
        }
}
