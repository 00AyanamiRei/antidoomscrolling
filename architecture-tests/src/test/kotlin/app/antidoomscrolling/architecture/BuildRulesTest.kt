package app.antidoomscrolling.architecture

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class BuildRulesTest {
    @Test
    fun `no AndroidManifest declares INTERNET permission`() {
        val repoRoot = File(System.getProperty("user.dir")).parentFile
        val manifests = repoRoot
            .walkTopDown()
            .filter { it.name == "AndroidManifest.xml" && it.path.replace('\\', '/').contains("/src/main/") }
            .toList()
        assertTrue(manifests.isNotEmpty(), "Expected at least one AndroidManifest.xml in repository")
        for (manifest in manifests) {
            val content = manifest.readText()
            assertTrue(
                !content.contains("android.permission.INTERNET"),
                "Forbidden INTERNET permission found in ${manifest.path}",
            )
        }
    }
}
