package app.antidoomscrolling.pool

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class DomainClassifierTest {
    @Test
    @DisplayName("POOL-25: matches target domains and subdomains while rejecting lookalikes and handling scheme, case, port, and path")
    fun classifiesTargetAndOtherDomainsAccurately() {
        val targets = listOf(
            "youtube.com",
            "https://m.youtube.com/watch?v=abc",
            "HTTPS://WWW.YOUTUBE.COM:443/shorts/123",
            "youtu.be/dQw4w9WgXcQ",
            "instagram.com/reels/",
            "www.instagram.com",
            "tiktok.com/@user",
            "vm.tiktok.com/ZM123/",
        )
        for (input in targets) {
            assertEquals(BrowserContentState.TARGET_DOMAIN, DomainClassifier.classify(input), "Expected TARGET for $input")
        }

        val others = listOf(
            "https://notyoutube.com/watch",
            "https://youtube.com.example.net/video",
            "https://example.org/search?q=youtube.com",
            "https://news.ycombinator.com",
            "https://wikipedia.org/wiki/TikTok",
        )
        for (input in others) {
            assertEquals(BrowserContentState.OTHER_DOMAIN, DomainClassifier.classify(input), "Expected OTHER for $input")
        }

        assertEquals(BrowserContentState.URL_UNREADABLE, DomainClassifier.classify(null))
        assertEquals(BrowserContentState.URL_UNREADABLE, DomainClassifier.classify(""))
        assertEquals(BrowserContentState.URL_UNREADABLE, DomainClassifier.classify("   "))
    }

    @Test
    @DisplayName("POOL-26: DomainClassifier is stateless and returns identical results across interleaved calls")
    fun classifierIsStatelessAcrossCalls() {
        assertEquals(BrowserContentState.TARGET_DOMAIN, DomainClassifier.classify("https://youtube.com"))
        assertEquals(BrowserContentState.OTHER_DOMAIN, DomainClassifier.classify("https://example.com"))
        assertEquals(BrowserContentState.URL_UNREADABLE, DomainClassifier.classify(null))
        assertEquals(BrowserContentState.TARGET_DOMAIN, DomainClassifier.classify("https://youtube.com"))
        assertEquals(BrowserContentState.OTHER_DOMAIN, DomainClassifier.classify("https://example.com"))
    }
}
