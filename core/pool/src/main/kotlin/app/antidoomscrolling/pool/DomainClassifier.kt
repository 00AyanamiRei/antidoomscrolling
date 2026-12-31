package app.antidoomscrolling.pool

/**
 * Stateless classifier that maps a transient address-bar string to a [BrowserContentState].
 * Never retains any input string between calls.
 */
object DomainClassifier {
    val DEFAULT_TARGET_DOMAINS: Set<String> = setOf(
        "youtube.com",
        "youtu.be",
        "instagram.com",
        "tiktok.com",
    )

    fun extractTargetDomain(
        rawAddress: String?,
        targetDomains: Set<String> = DEFAULT_TARGET_DOMAINS,
    ): String? {
        val trimmed = rawAddress?.trim()
        if (trimmed.isNullOrEmpty()) {
            return null
        }
        val withoutScheme = trimmed.substringAfter("://", missingDelimiterValue = trimmed)
        val authority = withoutScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        val withoutUserInfo = authority.substringAfterLast('@', missingDelimiterValue = authority)
        val domain = withoutUserInfo.substringBefore(':').lowercase().trimEnd('.')
        if (domain.isEmpty()) {
            return null
        }
        return targetDomains.firstOrNull { target ->
            val normalizedTarget = target.lowercase().trimEnd('.')
            domain == normalizedTarget || domain.endsWith(".$normalizedTarget")
        }?.lowercase()?.trimEnd('.')
    }

    fun classify(
        rawAddress: String?,
        targetDomains: Set<String> = DEFAULT_TARGET_DOMAINS,
    ): BrowserContentState {
        val trimmed = rawAddress?.trim()
        if (trimmed.isNullOrEmpty()) {
            return BrowserContentState.URL_UNREADABLE
        }
        val withoutScheme = trimmed.substringAfter("://", missingDelimiterValue = trimmed)
        val authority = withoutScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        val withoutUserInfo = authority.substringAfterLast('@', missingDelimiterValue = authority)
        val domain = withoutUserInfo.substringBefore(':').lowercase().trimEnd('.')
        if (domain.isEmpty()) {
            return BrowserContentState.URL_UNREADABLE
        }
        val matches = targetDomains.any { target ->
            val normalizedTarget = target.lowercase().trimEnd('.')
            domain == normalizedTarget || domain.endsWith(".$normalizedTarget")
        }
        return if (matches) {
            BrowserContentState.TARGET_DOMAIN
        } else {
            BrowserContentState.OTHER_DOMAIN
        }
    }
}
