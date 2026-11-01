package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Discovery
import app.hannun.core.domain.model.DiscoveryMode
import app.hannun.core.domain.port.DiscoveryPhotos
import app.hannun.core.domain.port.DiscoveryStore
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import app.hannun.core.domain.port.SignTextReader
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.DiscoveryRules
import kotlinx.coroutines.CancellationException

enum class DiscoveryError { STORAGE, PHOTO, UNKNOWN_CARD, INVALID }

/** [id] is chosen once per record attempt so a retry after an uncertain failure cannot duplicate it. */
data class RecordDiscovery(
    val id: String,
    val cardId: CardId,
    /** The meaning the learner picked before it was shown; null when they asked for help directly. */
    val guess: CardId?,
    val photo: String?,
    val note: String?,
)

/** The sign passport's only business rules: validation, idempotent records and photo cleanup. */
class DiscoveryBook(
    private val store: DiscoveryStore,
    private val photos: DiscoveryPhotos,
    private val time: CurrentTime,
    private val logger: Logger = NoopLogger,
    private val reader: SignTextReader? = null,
    private val gallery: SignGallery? = null,
) {
    val canRead: Boolean get() = reader != null

    /** Optional help: recognition errors become an empty suggestion list, never a blocking error. */
    suspend fun suggest(
        photo: String,
        korean: Map<CardId, String>,
    ): List<CardId> {
        val active = reader ?: return emptyList()
        if (!photo.matches(Discovery.PHOTO_NAME)) return emptyList()
        return try {
            val lines = active.read(photo)
            gallery?.saveText(photo, lines)
            DiscoveryRules.suggest(lines, korean)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            logger.warn("DiscoveryBook") { "Text recognition unavailable" }
            emptyList()
        }
    }

    suspend fun list(): DomainResult<List<Discovery>, DiscoveryError> =
        guardStorage(DiscoveryError.STORAGE) { DomainResult.Ok(store.all()) }

    suspend fun importPhoto(source: String): DomainResult<String, DiscoveryError> =
        guardStorage(DiscoveryError.PHOTO) {
            val name = photos.import(source)
            if (!name.matches(Discovery.PHOTO_NAME)) return@guardStorage DomainResult.Err(DiscoveryError.PHOTO)
            if (gallery?.archive(name) is DomainResult.Err) return@guardStorage DomainResult.Err(DiscoveryError.PHOTO)
            DomainResult.Ok(name)
        }

    /** For a photo the learner abandoned before saving. */
    suspend fun discardPhoto(name: String) =
        bestEffort {
            if (gallery?.canDiscardSource(name) != false) photos.delete(name)
        }

    suspend fun record(
        command: RecordDiscovery,
        available: Set<CardId>,
    ): DomainResult<Discovery, DiscoveryError> {
        if (command.cardId !in available) return DomainResult.Err(DiscoveryError.UNKNOWN_CARD)
        val note = command.note?.trim()?.takeIf { it.isNotEmpty() }
        if ((command.guess != null && command.guess !in available) ||
            (note != null && note.length > Discovery.MAX_NOTE) ||
            (command.photo != null && !command.photo.matches(Discovery.PHOTO_NAME)) ||
            command.id.isBlank() ||
            command.id.length > 64
        ) {
            return DomainResult.Err(DiscoveryError.INVALID)
        }
        val discovery =
            Discovery(
                command.id,
                command.cardId,
                time.now(),
                if (command.guess == null) DiscoveryMode.HELPED else DiscoveryMode.GUESSED,
                command.guess?.let { it == command.cardId },
                command.photo,
                note,
            )
        return guardStorage(DiscoveryError.STORAGE) {
            try {
                store.insert(discovery)
                DomainResult.Ok(discovery)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                // The earlier attempt may have committed before reporting a failure.
                store.all().firstOrNull { it.id == command.id }?.let { DomainResult.Ok(it) } ?: throw failure
            }
        }
    }

    suspend fun delete(id: String): DomainResult<Unit, DiscoveryError> =
        guardStorage(DiscoveryError.STORAGE) {
            store.delete(id)?.photo?.let { name -> discardPhoto(name) }
            DomainResult.Ok(Unit)
        }

    suspend fun deleteAll(): DomainResult<Unit, DiscoveryError> =
        guardStorage(DiscoveryError.STORAGE) {
            store.deleteAll().mapNotNull { it.photo }.forEach { name -> discardPhoto(name) }
            DomainResult.Ok(Unit)
        }

    /** Removes files left behind by a crash or a failed delete; records stay the source of truth. */
    suspend fun cleanOrphans(keep: Set<String>) =
        bestEffort {
            val referenced = store.all().mapNotNull { it.photo }.toSet() + (gallery?.sourceReferences() ?: emptySet())
            (photos.names() - referenced - keep).forEach { name -> bestEffort { photos.delete(name) } }
        }

    private suspend fun bestEffort(block: suspend () -> Unit) {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            logger.warn("DiscoveryBook") { "Photo cleanup deferred" }
        }
    }
}
