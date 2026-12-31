package app.antidoomscrolling.pool

enum class PackageCategory {
    SOCIAL_OR_VIDEO,
    BROWSER,
    OTHER,
}

object PackageClassifier {
    private val defaultSocialOrVideoPackages: Set<String> = setOf(
        "com.instagram.android",
        "com.instagram.barcelona",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.google.android.youtube",
        "com.reddit.frontpage",
        "com.twitter.android",
        "com.facebook.katana",
        "com.snapchat.android",
        "com.pinterest",
        "tv.twitch.android.app",
    )

    private val keywordMarkers: List<String> = listOf(
        "tiktok",
        "instagram",
        "youtube",
        "reddit",
        "facebook",
        "snapchat",
        "shorts",
        "reels",
        "doomscroll",
    )

    fun classify(
        packageName: String,
        knownBrowserPackages: Set<String> = emptySet(),
    ): PackageCategory {
        val normalized = packageName.lowercase()
        if (normalized in knownBrowserPackages.map { it.lowercase() }) {
            return PackageCategory.BROWSER
        }
        if (normalized in defaultSocialOrVideoPackages) {
            return PackageCategory.SOCIAL_OR_VIDEO
        }
        if (keywordMarkers.any { normalized.contains(it) }) {
            return PackageCategory.SOCIAL_OR_VIDEO
        }
        return PackageCategory.OTHER
    }

    fun shouldAutoPool(
        packageName: String,
        knownBrowserPackages: Set<String> = emptySet(),
    ): Boolean = classify(packageName, knownBrowserPackages) == PackageCategory.SOCIAL_OR_VIDEO
}
