package app.hannun.fixture

class SilentTests {
    @Test
    fun `value returning expression body is silently skipped by junit`() = runBlocking { 42 }

    @Test
    fun `explicit unit return type is fine`(): Unit = runBlocking { 42 }

    @Test
    fun `block body is fine`() {
        runBlocking { 42 }
    }

    fun `not a test`() = 42
}
