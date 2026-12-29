package dev.cluvex.zedsecure.domain.config

import kotlinx.serialization.Serializable

@Serializable
data class ServerGroup(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
)
