package dev.appaudit

import dev.appaudit.core.AppOpsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppOpsParserTest {

    @Test
    fun parsesModeTimeRejectTimeAndDuration() {
        val rows = AppOpsParser.parse(
            listOf(
                "Package com.example.app:",
                "  Uid mode: ",
                "  CAMERA: allow; time=+1h2m ago; duration=+3s",
                "  android:read_clipboard: allow; time=+2d ago; rejectTime=+5h30m ago",
                "  RECORD_AUDIO: ignore",
                "  No operations.",
            )
        )
        assertEquals(3, rows.size)

        val camera = rows[0]
        assertEquals("CAMERA", camera.op)
        assertEquals("CAMERA", camera.displayName)
        assertEquals("allow", camera.mode)
        assertEquals((60 + 2) * 60_000L, camera.lastTimeAgoMillis)
        assertEquals(3_000L, camera.durationMillis)
        assertTrue(camera.isAllowed)

        val clipboard = rows[1]
        assertEquals("android:read_clipboard", clipboard.op)
        assertEquals("READ_CLIPBOARD", clipboard.displayName)
        assertEquals(2 * 86_400_000L, clipboard.lastTimeAgoMillis)
        assertEquals((5 * 60 + 30) * 60_000L, clipboard.rejectTimeAgoMillis)
        assertTrue(clipboard.isAllowed)

        val audio = rows[2]
        assertEquals("ignore", audio.mode)
        assertNull(audio.lastTimeAgoMillis)
        assertTrue(!audio.isAllowed)
    }

    @Test
    fun parsesAospDurationFormats() {
        assertEquals(90_061L, AppOpsParser.parseDuration("1m30s61ms"))
        assertEquals(86_400_000L, AppOpsParser.parseDuration("1d"))
        assertEquals(500L, AppOpsParser.parseDuration("500ms"))
        assertEquals(3_600_000L, AppOpsParser.parseDuration("+1h"))
        assertNull(AppOpsParser.parseDuration("soon"))
    }

    @Test
    fun parseAgoStripsSuffix() {
        assertEquals(2 * 3_600_000L, AppOpsParser.parseAgo("+2h ago"))
        assertEquals(60_000L, AppOpsParser.parseAgo("+1m ago"))
    }

    @Test
    fun rejectsHeaderAndGarbageLines() {
        val rows = AppOpsParser.parse(
            listOf("Package com.a.b:", "Uid 10123:", "Uid mode:", "garbage line", "  : allow")
        )
        assertTrue(rows.isEmpty())
    }
}
