package app.antidoomscrolling.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.jupiter.api.Test

class TimeAccessRulesTest {
    @Test
    fun `no direct wall or elapsedRealtime clock access outside AndroidTimeSource`() {
        Konsist
            .scopeFromProject()
            .files
            .filter { file ->
                val normalized = file.path.replace('\\', '/')
                normalized.contains("/src/main/") && !normalized.endsWith("/AndroidTimeSource.kt")
            }
            .assertFalse { file ->
                val text = file.text
                text.contains("System.currentTimeMillis") || text.contains("elapsedRealtime")
            }
    }
}
