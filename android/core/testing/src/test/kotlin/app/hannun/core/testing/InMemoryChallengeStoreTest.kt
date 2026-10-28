package app.hannun.core.testing

import app.hannun.core.domain.port.ChallengeStore

class InMemoryChallengeStoreTest : ChallengeStoreContract() {
    override fun createStore(): ChallengeStore = InMemoryChallengeStore()
}
