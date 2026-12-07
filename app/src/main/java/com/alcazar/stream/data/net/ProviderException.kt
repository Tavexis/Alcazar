package com.alcazar.stream.data.net

enum class ProviderErrorKind {
    NETWORK,
    TIMEOUT,
    AUTH,
    RATE_LIMIT,
    NOT_FOUND,
    SERVER,
    HTTP,
    INVALID_RESPONSE,
    INVALID_CONFIGURATION,
    UNKNOWN,
}

/**
 * A failure that originates from provider integration or networking.
 * The message is safe to display to a user and never includes credentials.
 */
class ProviderException(
    val kind: ProviderErrorKind,
    override val message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
