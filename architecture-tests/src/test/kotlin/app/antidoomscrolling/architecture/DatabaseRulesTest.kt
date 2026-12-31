package app.antidoomscrolling.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.jupiter.api.Test

class DatabaseRulesTest {
    @Test
    fun `no fallbackToDestructiveMigration in production sources`() {
        Konsist
            .scopeFromProject()
            .files
            .filter { it.path.replace('\\', '/').contains("/src/main/") }
            .assertFalse { file ->
                file.text.contains("fallbackToDestructiveMigration")
            }
    }
}
