package app.hannun.core.data

import app.hannun.core.data.challenge.BundledChallengeRepository
import app.hannun.core.data.challenge.ChallengeCatalogParser
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ChallengeKind
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.rules.ChallengeLocalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class ChallengeAssetsTest {
    @Test
    fun `every bundled version has matching source bytes valid references and an indexed hash`(): Unit =
        runBlocking {
            val assets = RuntimeEnvironment.getApplication().assets
            val manifest = JSONObject(assets.open("challenges/manifest.json").bufferedReader().use { it.readText() })
            val files = manifest.getJSONObject("files")
            val versions = files.keys().asSequence().toSet()
            assertTrue(versions.isNotEmpty() && manifest.getString("current_version") in versions)
            val source = File(requireNotNull(System.getProperty("hannun.challengeSource")))
            val expected = versions.map { "$it.json" }.toSet()
            assertEquals(
                expected,
                source
                    .listFiles()!!
                    .filter { it.extension == "json" }
                    .map { it.name }
                    .toSet(),
            )
            assertEquals(expected, assets.list("challenges")!!.filter { it != "manifest.json" }.toSet())
            val repository = BundledChallengeRepository(assets, Dispatchers.IO)
            versions.forEach { version ->
                assertEquals(version, repository.catalog(version)!!.version)
                val bundled = assets.open("challenges/$version.json").use { it.readBytes() }
                assertTrue(source.resolve("$version.json").readBytes().contentEquals(bundled))
            }
        }

    @Test
    fun `challenge catalog is packaged as an independent versioned asset`() {
        val assets = RuntimeEnvironment.getApplication().assets
        assertTrue("Missing independently bundled challenge catalog", assets.list("challenges")!!.contains("challenge-1.json"))
        val json = org.json.JSONObject(assets.open("challenges/challenge-1.json").bufferedReader().use { it.readText() })
        assertEquals(9, json.getJSONArray("activities").length())
        assertEquals(3, json.getJSONArray("lessons").length())
    }

    private fun bytes(): ByteArray =
        RuntimeEnvironment
            .getApplication()
            .assets
            .open("challenges/challenge-1.json")
            .use { it.readBytes() }

    @Test
    fun `current catalog adds transit and restroom lessons in draft and keeps version one restorable`(): Unit =
        runBlocking {
            val assets = RuntimeEnvironment.getApplication().assets
            val catalog = BundledChallengeRepository(assets, Dispatchers.IO).catalog()!!
            assertEquals("challenge-2", catalog.version)
            assertEquals(listOf("permission", "exclusive", "payment", "transit", "restroom"), catalog.lessons.map { it.id })
            assertEquals(15, catalog.activities.size)
            assertEquals(10, catalog.activities.count { it.kind != ChallengeKind.EXPLAIN })
            // The permission explanation names 금지, so it must also show a 금지 sign.
            assertTrue(
                catalog.activities
                    .first { it.id == "permission_intro" }
                    .promptIds
                    .contains("no_photos"),
            )
            val first = BundledChallengeRepository(assets, Dispatchers.IO).catalog("challenge-1")!!
            assertEquals(9, first.activities.size)
            assertEquals(listOf("parking_yes", "parking_no"), first.activities.first { it.id == "permission_intro" }.promptIds)
            assertTrue(catalog.activities.all { activity -> activity.translations.values.all { it.status == PublicationStatus.DRAFT } })
            assertTrue(catalog.activities.all { ChallengeLocalizer.localize(it, AppLanguage.EN) == null })
            assertTrue(
                catalog.activities.all { ChallengeLocalizer.localize(it, AppLanguage.JA, preview = true)!!.language == AppLanguage.JA },
            )
            assertFalse(BundledChallengeRepository(assets, Dispatchers.IO).previewsAllowed)
            assertTrue(BundledChallengeRepository(assets, Dispatchers.IO, previewsAllowed = true).previewsAllowed)
            assertEquals(null, BundledChallengeRepository(assets, Dispatchers.IO).catalog("absent"))
            val source = File(requireNotNull(System.getProperty("hannun.challengeSource")), "challenge-1.json")
            assertTrue("Rebuild challenge assets after editing source", source.readBytes().contentEquals(bytes()))
        }

    @Test
    fun `runtime rejects invalid schema references choices fragments and premature publication`() {
        val original = bytes().toString(Charsets.UTF_8)
        val mutations: List<(JSONObject) -> Unit> =
            listOf(
                { it.put("schema_version", 2) },
                {
                    it
                        .getJSONArray("lessons")
                        .getJSONObject(0)
                        .getJSONArray("activity_ids")
                        .put(0, "missing")
                },
                { it.getJSONArray("activities").getJSONObject(1).put("correct_choice_id", "missing") },
                {
                    it
                        .getJSONArray("prompts")
                        .getJSONObject(0)
                        .getJSONArray("fragments")
                        .getJSONObject(0)
                        .put("start", 0)
                },
                {
                    it
                        .getJSONArray("activities")
                        .getJSONObject(0)
                        .getJSONObject("l10n")
                        .getJSONObject("en")
                        .put("status", "published")
                },
                {
                    it
                        .getJSONArray(
                            "activities",
                        ).getJSONObject(
                            1,
                        ).getJSONObject("l10n")
                        .getJSONObject("ja")
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .put("id", "wrong_locale_id")
                },
            )
        mutations.forEach { mutation ->
            val changed = JSONObject(original).also(mutation).toString().toByteArray()
            assertThrows(Exception::class.java) { ChallengeCatalogParser().parse(changed) }
        }
        val duplicate = original.replaceFirst("\"schema_version\": 1", "\"schema_version\": 1, \"schema_version\": 1")
        assertThrows(Exception::class.java) { ChallengeCatalogParser().parse(duplicate.toByteArray()) }
    }
}
