package app.hannun.core.domain.fixture

class BadFqn {
    fun log() = android.util.Log.d("tag", "message")
    fun json() = kotlinx.serialization.json.Json
}
