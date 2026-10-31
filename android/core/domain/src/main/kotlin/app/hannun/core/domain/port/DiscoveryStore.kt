package app.hannun.core.domain.port

import app.hannun.core.domain.model.Discovery

/** Personal sign passport records. Each call is atomic; it is independent of card reviews and challenges. */
interface DiscoveryStore {
    /** Newest first; ties broken by descending ID. Corrupt rows are skipped, never deleted. */
    suspend fun all(): List<Discovery>

    /** Rejects a duplicate ID. */
    suspend fun insert(discovery: Discovery)

    suspend fun delete(id: String): Discovery?

    suspend fun deleteAll(): List<Discovery>
}

/** App-private photo files. Imports re-encode the image so metadata such as location is not kept. */
interface DiscoveryPhotos {
    suspend fun import(source: String): String

    suspend fun delete(name: String)

    suspend fun names(): Set<String>
}
