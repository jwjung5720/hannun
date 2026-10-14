package app.hannun.core.domain.result

/** Success or a typed failure; domain operations never throw for expected failures. */
sealed interface DomainResult<out V, out E> {
    data class Ok<out V>(
        val value: V,
    ) : DomainResult<V, Nothing>

    data class Err<out E>(
        val error: E,
    ) : DomainResult<Nothing, E>

    fun valueOrNull(): V? = (this as? Ok)?.value

    fun errorOrNull(): E? = (this as? Err)?.error
}
