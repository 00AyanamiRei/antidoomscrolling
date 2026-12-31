package app.antidoomscrolling.application.engine

import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.Step

interface ModuleReducer {
    val name: String

    fun reduce(state: EngineState, event: EngineEvent): Step<EngineState, Effect>
}
