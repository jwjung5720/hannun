package app.hannun.app

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.port.AppDispatchers
import app.hannun.core.domain.port.AppLanguageController
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

internal interface AppLanguagePlatform {
    fun currentTag(): String?

    fun apply(tag: String)
}

/** The platform is authoritative; the DataStore field mirrors it and never overwrites OS choices. */
internal class AndroidAppLanguageController(
    private val settings: SettingsRepository,
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
    private val platform: AppLanguagePlatform,
) : AppLanguageController {
    private val mutex = Mutex()

    override suspend fun setLanguage(language: AppLanguage) {
        withContext(dispatchers.main) {
            mutex.withLock {
                platform.apply(language.tag)
                mirror()
            }
        }
    }

    suspend fun synchronize() {
        withContext(dispatchers.main) { mutex.withLock { mirror() } }
    }

    private suspend fun mirror() {
        try {
            val tag =
                platform
                    .currentTag()
                    ?.substringBefore('-')
                    ?.lowercase(Locale.ROOT)
                    ?.takeIf { value -> AppLanguage.entries.any { it.tag == value } }
            if (settings.values.first().appLanguage != tag) settings.update { it.copy(appLanguage = tag) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            logger.warn("AppLanguageController") { "App language preference mirror unavailable" }
        }
    }
}
