package app.hannun.core.testing

import app.hannun.core.domain.port.GlanceStore

class InMemoryGlanceStoreTest : GlanceStoreContract() {
    override fun createStore(): GlanceStore = InMemoryGlanceStore()
}
