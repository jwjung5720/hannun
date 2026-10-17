package app.hannun.core.data

import app.hannun.core.data.content.AssetPackSource
import app.hannun.core.data.content.DirectoryPackSource
import app.hannun.core.data.content.PackContentRepository
import app.hannun.core.data.content.PackLoader
import app.hannun.core.data.content.PackValidator
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.PublicationStatus
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(ContractRunner::class)
@Config(sdk = [35])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ContentRepositoryTest {
    @Test
    fun `verifyContent validates all ten bundled cards with runtime validator`(): Unit =
        runBlocking {
            val source = DirectoryPackSource(File(requireNotNull(System.getProperty("hannun.contentRoot"))))
            val pack = PackLoader(source, PackValidator(1), Dispatchers.IO).load()
            pack.cards.size shouldBe 10
            pack.cards.all { it.translations.keys.containsAll(listOf("en", "ja")) } shouldBe true
            pack.cards.all { it.translations.getValue("ja").status == PublicationStatus.DRAFT } shouldBe true
        }

    @Test
    fun `asset loader validates bundle and excludes unsigned drafts from learner catalog`(): Unit =
        runBlocking {
            val loader = PackLoader(AssetPackSource(RuntimeEnvironment.getApplication().assets), PackValidator(1), Dispatchers.IO)
            val repository = PackContentRepository(loader)
            repository.version() shouldBe "base-1"
            repository.cards(AppLanguage.EN) shouldBe emptyList()
            repository.cards(AppLanguage.JA) shouldBe emptyList()
        }
}
