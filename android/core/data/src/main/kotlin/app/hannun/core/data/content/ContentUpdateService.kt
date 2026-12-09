package app.hannun.core.data.content

import app.hannun.core.domain.model.ContentUpdateFailure
import app.hannun.core.domain.model.ContentUpdateState
import app.hannun.core.domain.port.ContentUpdater
import app.hannun.core.domain.port.IdGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import java.nio.file.Files

data class UpdateOffer(
    val version: String,
    val schemaVersion: Int,
    val minAppVersion: Int,
    val archiveUrl: String,
    val size: Long,
    val sha256: String,
)

interface UpdateTransport {
    suspend fun latest(): UpdateOffer

    suspend fun download(
        offer: UpdateOffer,
        destination: File,
        progress: (Int) -> Unit,
    )
}

/** Manual checks and workers share this instance and therefore cannot install concurrently. */
class ContentUpdateService(
    private val packs: InstalledPackStore,
    private val transport: UpdateTransport?,
    private val downloads: File,
    private val appVersion: Int,
    private val io: CoroutineDispatcher,
    private val ids: IdGenerator,
) : ContentUpdater {
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow<ContentUpdateState>(ContentUpdateState.Idle)
    override val state: StateFlow<ContentUpdateState> = mutableState

    override suspend fun check() =
        withContext(io) {
            if (!mutex.tryLock()) return@withContext
            var temporary: File? = null
            try {
                val network = transport
                if (network == null) {
                    fail(ContentUpdateFailure.UNAVAILABLE)
                    return@withContext
                }
                mutableState.value = ContentUpdateState.Checking
                val offer = withTimeout(10_000) { network.latest() }
                require(offer.schemaVersion == 1 && offer.minAppVersion > 0)
                if (offer.minAppVersion > appVersion) {
                    fail(ContentUpdateFailure.APP_UPDATE_REQUIRED)
                    return@withContext
                }
                require(offer.version.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,79}")))
                require(offer.size in 1..SafePackArchive.MAX_ARCHIVE && offer.sha256.matches(Regex("[0-9a-f]{64}")))
                if (packs.active().pack.version == offer.version) {
                    mutableState.value = ContentUpdateState.Current
                    return@withContext
                }
                require(!Files.isSymbolicLink(downloads.toPath()))
                Files.createDirectories(downloads.toPath())
                if (downloads.usableSpace < offer.size + 131_072) throw PackSpaceException()
                val id = ids.newId().also { require(it.matches(Regex("[A-Za-z0-9_-]{1,80}"))) }
                temporary = File(downloads, "download-$id.zip")
                Files.createFile(temporary.toPath())
                mutableState.value = ContentUpdateState.Downloading(0)
                withTimeout(300_000) {
                    network.download(offer, temporary) { mutableState.value = ContentUpdateState.Downloading(it.coerceIn(0, 100)) }
                }
                mutableState.value = ContentUpdateState.Preparing
                val installed = packs.install(temporary, PackArchiveDescriptor(offer.version, offer.size, offer.sha256))
                mutableState.value = ContentUpdateState.Updated(installed.pack.version)
            } catch (_: TimeoutCancellationException) {
                fail(ContentUpdateFailure.NETWORK)
            } catch (cancelled: CancellationException) {
                mutableState.value = ContentUpdateState.Idle
                throw cancelled
            } catch (_: PackSpaceException) {
                fail(ContentUpdateFailure.STORAGE)
            } catch (_: IllegalArgumentException) {
                fail(ContentUpdateFailure.INVALID_CONTENT)
            } catch (_: IOException) {
                fail(ContentUpdateFailure.NETWORK)
            } finally {
                try {
                    temporary?.let { Files.deleteIfExists(it.toPath()) }
                } finally {
                    mutex.unlock()
                }
            }
        }

    private fun fail(reason: ContentUpdateFailure) {
        mutableState.value = ContentUpdateState.Failed(reason)
    }
}
