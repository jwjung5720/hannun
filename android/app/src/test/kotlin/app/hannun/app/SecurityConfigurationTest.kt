package app.hannun.app

import android.content.pm.PackageManager
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SecurityConfigurationTest {
    private val context get() = RuntimeEnvironment.getApplication()

    private fun tags(name: String): List<Map<String, String>> {
        val id = context.resources.getIdentifier(name, "xml", context.packageName)
        (id != 0) shouldBe true
        val rows = mutableListOf<Map<String, String>>()
        context.resources.getXml(id).use { parser ->
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG) {
                    rows +=
                        (0 until parser.attributeCount).associate { parser.getAttributeName(it) to parser.getAttributeValue(it) } +
                        ("tag" to parser.name)
                }
            }
        }
        return rows
    }

    @Test
    fun `release networking explicitly forbids cleartext and trusts system certificates only`() {
        val tags = tags("network_security_config")
        tags.first { it["tag"] == "base-config" }["cleartextTrafficPermitted"] shouldBe "false"
        tags.filter { it["tag"] == "certificates" }.map { it["src"] } shouldBe listOf("system")
    }

    @Test
    fun `backup preserves learning and settings while excluding downloadable packs`() {
        listOf("backup_rules", "data_extraction_rules").forEach { name ->
            val rows = tags(name)
            rows.any { it["tag"] == "include" && it["domain"] == "database" } shouldBe true
            rows.any { it["tag"] == "include" && it["domain"] == "file" && it["path"] == "datastore/" } shouldBe true
            rows.filter { it["tag"] == "include" && it["domain"] == "file" }.none {
                it["path"] == "." || "packs/".startsWith(requireNotNull(it["path"]))
            } shouldBe true
        }
    }

    @Test
    fun `ML Kit does not start with the app but only when a photo is read`() {
        val providers =
            context.packageManager
                .getPackageInfo(context.packageName, PackageManager.GET_PROVIDERS)
                .providers
                .orEmpty()
                .map { it.name }
        providers.none { it == "com.google.mlkit.common.internal.MlKitInitProvider" } shouldBe true
    }

    @Test
    fun `only required normal permissions survive manifest merging`() {
        val permissions =
            context.packageManager
                .getPackageInfo(
                    context.packageName,
                    PackageManager.GET_PERMISSIONS,
                ).requestedPermissions
                .orEmpty()
                .toSet()
        permissions -
            setOf(
                "android.permission.INTERNET",
                "android.permission.ACCESS_NETWORK_STATE",
                "android.permission.WAKE_LOCK",
                "android.permission.RECEIVE_BOOT_COMPLETED",
                "${context.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            ) shouldBe
            emptySet()
    }
}
