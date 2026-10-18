package app.hannun.core.data

import android.database.sqlite.SQLiteDatabase
import io.kotest.matchers.shouldBe
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class DatabasePreservationTest {
    @Test
    fun `MIG-04 corrupt database bytes survive a failed open`() {
        val context = RuntimeEnvironment.getApplication()
        val file = context.getDatabasePath("corrupt-preserved.db")
        file.parentFile!!.mkdirs()
        val bytes = ByteArray(512) { (it % 251).toByte() }
        file.writeBytes(bytes)
        val database = LearningDatabase.open(context, file.name)
        try {
            assertThrows(Exception::class.java) { database.openHelper.writableDatabase }
        } finally {
            database.close()
        }
        file.isFile shouldBe true
        file.readBytes().contentEquals(bytes) shouldBe true
    }

    @Test
    fun `MIG-05 unsupported database versions preserve existing rows`() {
        val context = RuntimeEnvironment.getApplication()
        val file = context.getDatabasePath("future-preserved.db")
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            it.execSQL("CREATE TABLE marker(value TEXT NOT NULL)")
            it.execSQL("INSERT INTO marker VALUES ('keep')")
            it.version = 99
        }
        val database = LearningDatabase.open(context, file.name)
        try {
            assertThrows(Exception::class.java) { database.openHelper.writableDatabase }
        } finally {
            database.close()
        }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { raw ->
            raw.rawQuery("SELECT value FROM marker", null).use {
                it.moveToFirst() shouldBe true
                it.getString(0) shouldBe "keep"
            }
            raw.version shouldBe 99
        }
    }
}
