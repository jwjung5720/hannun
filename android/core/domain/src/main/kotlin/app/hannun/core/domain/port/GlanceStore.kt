package app.hannun.core.domain.port

import app.hannun.core.domain.model.GlanceTrial

/** Append-only glance answers. Card exposure levels are recomputed from this history. */
interface GlanceStore {
    /** Oldest first, ties broken by ID. Corrupt rows are skipped, never deleted. */
    suspend fun trials(): List<GlanceTrial>

    /** Rejects a duplicate ID. */
    suspend fun insert(trial: GlanceTrial)
}
