package app.hannun.core.domain.fixture

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

class BadAmbient {
    fun a() = LocalDate.now()
    fun b() = Instant.now()
    fun c() = System.currentTimeMillis()
    fun d() = UUID.randomUUID()
    fun e() = Dispatchers.IO
    fun f() = Locale.getDefault()
    fun g() = Thread.sleep(1)
    fun h() = GlobalScope
}
