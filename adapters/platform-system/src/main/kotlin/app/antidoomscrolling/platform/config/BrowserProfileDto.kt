package app.antidoomscrolling.platform.config

import kotlinx.serialization.Serializable

@Serializable
data class BrowserProfileDto(
    val packageName: String,
    val addressBarViewIds: List<String>,
)
