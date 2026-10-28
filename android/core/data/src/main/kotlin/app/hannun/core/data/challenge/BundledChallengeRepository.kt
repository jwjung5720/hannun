package app.hannun.core.data.challenge

import android.content.res.AssetManager
import app.hannun.core.data.content.strictPackJson
import app.hannun.core.domain.model.ChallengeCatalog
import app.hannun.core.domain.port.ChallengeContentRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

class BundledChallengeRepository(
    private val assets: AssetManager,
    private val io: CoroutineDispatcher,
    override val previewsAllowed: Boolean = false,
) : ChallengeContentRepository {
    private fun read(name: String): ByteArray =
        assets.open("challenges/$name").use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= 1_048_576)
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }

    override suspend fun catalog(version: String?): ChallengeCatalog? =
        withContext(io) {
            val manifest = strictPackJson(read("manifest.json"), "challenges.manifest")
            require(manifest.challengeInt("schema_version") == 1)
            val requested = version ?: manifest.challengeText("current_version")
            require(requested.matches(Regex("[a-zA-Z0-9._-]{1,80}")))
            require(!requested.equals("manifest", ignoreCase = true))
            val row = manifest.getJSONObject("files").opt(requested) ?: return@withContext null
            require(row is JSONObject)
            val file = row.challengeText("file")
            require(file == "$requested.json")
            val bytes = read(file)
            require(bytes.size == row.challengeInt("size"))
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            require(hash == row.challengeText("sha256"))
            ChallengeCatalogParser().parse(bytes).also { require(it.version == requested) }
        }
}
