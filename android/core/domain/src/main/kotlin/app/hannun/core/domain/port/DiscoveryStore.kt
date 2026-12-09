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

/**
 * Reads text in an app-private photo on the device. Results are only suggestions: the learner still
 * confirms the word, and a failure or an empty result never blocks recording.
 */
interface SignTextReader {
    suspend fun read(photo: String): List<String>

    /** Lines with their boxes when the reader knows them; the gallery uses this to find the sign lettering. */
    suspend fun readSign(photo: String): app.hannun.core.domain.model.SignTextReading =
        app.hannun.core.domain.model
            .SignTextReading(
                read(photo).map {
                    app.hannun.core.domain.model
                        .SignTextLine(it)
                },
            )
}
