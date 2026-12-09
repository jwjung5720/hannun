package app.hannun.core.domain.port

import app.hannun.core.domain.model.ChallengeCatalog

interface ChallengeContentRepository {
    /** Only the app's debug composition root may enable previews; original DRAFT status stays intact. */
    val previewsAllowed: Boolean get() = false

    /** Null means the exact requested version is unavailable; never substitute another version. */
    suspend fun catalog(version: String? = null): ChallengeCatalog?
}
