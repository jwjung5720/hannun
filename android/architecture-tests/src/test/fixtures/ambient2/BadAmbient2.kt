package app.hannun.core.domain.fixture

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Calendar
import kotlin.random.Random

class BadAmbient2 {
    fun a() = LocalDate.now(ZoneId.systemDefault())
    fun b() = Clock.systemUTC()
    fun c() = Clock.systemDefaultZone()
    fun d() = listOf(1, 2, 3).shuffled()
    fun e() = Random.nextInt()
    fun f() = Calendar.getInstance()
    fun g() = ZonedDateTime.now()
    fun h() = Math.random()
}
