package com.alcazar.stream.data.provider

import kotlinx.serialization.Serializable

/**
 * Per-provider configuration. Slots are independent: each one has its own endpoint, token,
 * enabled flag and demo-mode flag.
 *
 * [baseUrl] must be an HTTPS endpoint supplied by the provider operator, implementing the
 * documented contract in README.md. The app never ships provider URLs or credentials.
 */
@Serializable
data class ProviderConfig(
    val id: String,
    val displayName: String,
    val enabled: Boolean = true,
    val demoMode: Boolean = true,
    val baseUrl: String = "",
    val apiToken: String = "",
)

object ProviderDefaults {
    /** Stable slot identifiers used in navigation and storage. */
    val slots: List<ProviderConfig> = listOf(
        ProviderConfig(id = "light", displayName = "Light"),
        ProviderConfig(id = "nebula", displayName = "Nebula"),
        ProviderConfig(id = "polaris", displayName = "Polaris"),
        ProviderConfig(id = "sirius", displayName = "Sirius"),
    )

    fun merged(stored: List<ProviderConfig>): List<ProviderConfig> {
        val byId = stored.associateBy { it.id }
        return slots.map { slot ->
            byId[slot.id]?.let { saved ->
                saved.copy(id = slot.id, displayName = slot.displayName)
            } ?: slot
        }
    }
}
