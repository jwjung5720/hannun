package app.hannun.core.domain.rules

import java.text.Normalizer

internal fun normalizedSignSearchText(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase()
