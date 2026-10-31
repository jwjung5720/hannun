package app.hannun.core.testing

import app.hannun.core.domain.port.DiscoveryStore

class InMemoryDiscoveryStoreTest : DiscoveryStoreContract() {
    override fun createStore(): DiscoveryStore = InMemoryDiscoveryStore()
}
