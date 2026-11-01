package app.hannun.core.testing

class InMemoryGalleryStoreTest : GalleryStoreContract() {
    override fun createStore() = InMemoryGalleryStore()
}
