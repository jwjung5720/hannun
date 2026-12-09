package app.hannun.core.domain.model

/** Stable identifier of a sign card. Never reused for a card with different learning text. */
@JvmInline
value class CardId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) { "CardId must not be blank" }
    }
}

@JvmInline
value class SessionId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) { "SessionId must not be blank" }
    }
}

/** Idempotency key of one rating action. */
@JvmInline
value class EventId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) { "EventId must not be blank" }
    }
}
