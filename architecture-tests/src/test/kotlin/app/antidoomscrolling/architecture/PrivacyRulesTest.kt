package app.antidoomscrolling.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.jupiter.api.Test

class PrivacyRulesTest {
    private val forbiddenNames = setOf("url", "host")

    @Test
    fun `production classes have no properties named url or host`() {
        Konsist
            .scopeFromProject()
            .classes()
            .filter { it.containingFile.path.replace('\\', '/').contains("/src/main/") }
            .flatMap { it.properties() }
            .assertFalse { property ->
                property.name.lowercase() in forbiddenNames
            }
    }
}
