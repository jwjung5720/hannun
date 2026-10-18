package app.hannun.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class SettingsStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `settings defaults and reading choice survive reopen and learning reset`(): Unit =
        runBlocking {
            val file = File(temporaryFolder.root, "settings.preferences_pb")
            val job = SupervisorJob()
            val settings =
                SettingsStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO), produceFile = { file }))
            settings.values.first() shouldBe AppSettings()
            settings.values.first().showJapaneseReading shouldBe true
            val saved = AppSettings(3, true, "FOOD", "ja", true, showJapaneseReading = false)
            settings.update { saved }
            val context = RuntimeEnvironment.getApplication()
            val pack = File(temporaryFolder.root, "packs/base/manifest.json")
            requireNotNull(pack.parentFile).mkdirs()
            pack.writeText("content-sentinel")
            val db = LearningDatabase.open(context, null)
            try {
                RoomLearningStore(db).resetProgress()
                settings.values.first() shouldBe saved
                pack.readText() shouldBe "content-sentinel"
            } finally {
                db.close()
                job.cancelAndJoin()
            }
            val nextJob = SupervisorJob()
            try {
                val reopened =
                    SettingsStore(
                        PreferenceDataStoreFactory.create(scope = CoroutineScope(nextJob + Dispatchers.IO), produceFile = { file }),
                    )
                reopened.values.first() shouldBe saved
                reopened.update { it.copy(appLanguage = null) }
                reopened.values.first().appLanguage shouldBe null
            } finally {
                nextJob.cancelAndJoin()
            }
        }
}
