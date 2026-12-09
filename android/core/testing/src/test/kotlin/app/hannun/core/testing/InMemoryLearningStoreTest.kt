package app.hannun.core.testing

import app.hannun.core.domain.port.LearningStore

/** The fake must satisfy the same contract as the production adapter. */
class InMemoryLearningStoreTest : LearningStoreContract() {
    override fun createStore(): LearningStore = InMemoryLearningStore()
}
