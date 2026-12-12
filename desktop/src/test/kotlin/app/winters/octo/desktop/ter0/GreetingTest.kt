package app.winters.octo.desktop.ter0

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GreetingTest {
    private fun at(hour: Int) = LocalDateTime.of(2026, 12, 12, hour, 0)

    @Test
    fun theGreetingFollowsTheHour() {
        assertEquals("Good morning, ter0zak", greeting("ter0zak", at(9)))
        assertEquals("Good afternoon, ter0zak", greeting("ter0zak", at(14)))
        assertEquals("Good evening", greeting(null, at(20)))
        val late = greeting("ter0zak", at(2))
        assertTrue(late, late.endsWith("ter0zak?"))
        assertTrue(greeting(" ", at(3)).endsWith("?"))
    }
}
