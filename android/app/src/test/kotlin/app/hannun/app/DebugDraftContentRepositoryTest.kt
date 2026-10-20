package app.hannun.app

import androidx.test.core.app.ApplicationProvider
import app.hannun.core.data.content.AssetPackSource
import app.hannun.core.data.content.PackContentRepository
import app.hannun.core.data.content.PackLoader
import app.hannun.core.data.content.PackValidator
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.PublicationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DebugDraftContentRepositoryTest {
    @Test
    fun `bundled drafts are playable only through explicit debug adapter`(): Unit =
        runBlocking {
            val source = AssetPackSource(ApplicationProvider.getApplicationContext<android.content.Context>().assets)
            val loader = PackLoader(source, PackValidator(1, strictLocales = false), Dispatchers.IO)
            val production = PackContentRepository(loader)
            assertTrue(production.cards(AppLanguage.EN).isEmpty())
            val debug = DebugDraftContentRepository(production, loader, source) { "Draft: $it" }
            for (language in AppLanguage.entries) {
                val catalog = debug.catalog(language)
                assertEquals(10, catalog.cards.size)
                assertEquals(
                    10,
                    catalog.cards
                        .map { it.card.id }
                        .distinct()
                        .size,
                )
                assertEquals(production.version(), catalog.version)
                assertTrue(catalog.cards.all { it.content.translation.status == PublicationStatus.DRAFT })
                assertTrue(
                    catalog.cards.all {
                        it.content.translation.meaning
                            .startsWith("Draft: ")
                    },
                )
                assertTrue(catalog.cards.all { it.card.image.startsWith("file:///android_asset/") })
                assertTrue(catalog.cards.all { it.card.audio.startsWith("file:///android_asset/") })
                assertEquals(catalog, debug.catalog(language, catalog.version))
            }
            assertTrue(production.cards(AppLanguage.EN).isEmpty())
        }
}
