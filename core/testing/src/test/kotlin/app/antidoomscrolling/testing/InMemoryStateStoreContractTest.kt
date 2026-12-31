package app.antidoomscrolling.testing

import app.antidoomscrolling.application.ports.PersistedState
import app.antidoomscrolling.application.ports.StateStore

class InMemoryStateStoreContractTest : StateStoreContract() {
    override fun createStore(initial: PersistedState): StateStore = InMemoryStateStore(initial)
}
