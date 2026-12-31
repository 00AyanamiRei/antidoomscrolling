package app.antidoomscrolling.platform.config

import android.content.Context
import app.antidoomscrolling.pool.BrowserProfile
import kotlinx.serialization.json.Json

object BrowserProfileLoader {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(context: Context, assetName: String = "browsers.json"): List<BrowserProfile> {
        val raw = context.assets.open(assetName).bufferedReader().use { it.readText() }
        return parse(raw)
    }

    fun parse(rawJson: String): List<BrowserProfile> =
        json.decodeFromString<List<BrowserProfileDto>>(rawJson).map { dto ->
            BrowserProfile(
                packageName = dto.packageName,
                addressBarViewIds = dto.addressBarViewIds,
            )
        }
}
