package app.hannun.core.testing

import app.hannun.core.domain.model.Discovery
import app.hannun.core.domain.port.DiscoveryPhotos
import app.hannun.core.domain.port.DiscoveryStore
import app.hannun.core.domain.port.SignTextReader
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class InMemoryDiscoveryStore : DiscoveryStore {
    private val mutex = Mutex()
    private val rows = linkedMapOf<String, Discovery>()

    /** Makes the next writes throw, as a full disk or locked database would. */
    var failWrites = false

    override suspend fun all(): List<Discovery> =
        mutex.withLock { rows.values.sortedWith(compareByDescending<Discovery> { it.foundAt }.thenByDescending { it.id }) }

    override suspend fun insert(discovery: Discovery) =
        mutex.withLock {
            check(!failWrites) { "injected" }
            check(discovery.id !in rows) { "Duplicate discovery" }
            rows[discovery.id] = discovery
        }

    override suspend fun delete(id: String): Discovery? =
        mutex.withLock {
            check(!failWrites) { "injected" }
            rows.remove(id)
        }

    override suspend fun deleteAll(): List<Discovery> =
        mutex.withLock {
            check(!failWrites) { "injected" }
            rows.values.toList().also { rows.clear() }
        }
}

class FakeDiscoveryPhotos : DiscoveryPhotos {
    val stored = linkedSetOf<String>()
    var failImport = false
    var failDelete = false
    private var next = 0

    override suspend fun import(source: String): String {
        check(!failImport) { "unreadable" }
        return "photo-${++next}.jpg".also { stored += it }
    }

    override suspend fun delete(name: String) {
        check(!failDelete) { "locked" }
        stored -= name
    }

    override suspend fun names(): Set<String> = stored.toSet()
}

class FakeSignTextReader(
    var lines: List<String> = emptyList(),
) : SignTextReader {
    var fail = false
    val requested = mutableListOf<String>()

    /** When set, readSign returns these lines and boxes instead of [lines] without geometry. */
    var reading: app.hannun.core.domain.model.SignTextReading? = null

    override suspend fun readSign(photo: String): app.hannun.core.domain.model.SignTextReading {
        val custom = reading ?: return super.readSign(photo)
        requested += photo
        check(!fail) { "recognizer unavailable" }
        return custom
    }

    override suspend fun read(photo: String): List<String> {
        requested += photo
        check(!fail) { "recognizer unavailable" }
        return lines
    }
}
