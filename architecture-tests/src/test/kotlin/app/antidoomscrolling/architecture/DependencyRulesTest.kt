package app.antidoomscrolling.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.jupiter.api.Test

class DependencyRulesTest {
    @Test
    fun `core modules and application have no android imports`() {
        val pureModules = listOf("core/common", "core/time", "core/pool", "application")
        Konsist
            .scopeFromProject()
            .files
            .filter { file -> pureModules.any { file.path.replace('\\', '/').contains("/$it/src/main/") } }
            .assertFalse { file ->
                file.imports.any { it.name.startsWith("android.") || it.name.startsWith("androidx.") }
            }
    }
}
