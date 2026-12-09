package app.hannun.core.domain.port

import app.hannun.core.domain.model.ReportDraft

/** User-initiated platform actions; email opens an editable draft and never sends it. */
interface ReportActions {
    fun openEmail(draft: ReportDraft): Boolean

    fun copyDetails(text: String): Boolean
}
