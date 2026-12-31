package dev.appaudit

import dev.appaudit.core.ProcNetParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcNetParserTest {

    private val header =
        "  sl  local_address rem_address   st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode"

    @Test
    fun parsesIpv4EstablishedConnection() {
        val line = "   0: 0100007F:1F90 08080808:01BB 01 00000000:00000000 02:00000A2B 00000000 10123 0 12345 2 0000000000000000 100 0 0 10 0"
        val rows = ProcNetParser.parse(listOf(header, line))
        assertEquals(1, rows.size)
        val c = rows[0]
        assertEquals(10123, c.uid)
        assertEquals(8080, c.localPort)        // 0x1F90
        assertEquals("8.8.8.8", c.remoteAddress) // 0x08080808
        assertEquals(443, c.remotePort)        // 0x01BB
        assertEquals("ESTABLISHED", c.state)
        assertTrue(c.isExternal)
    }

    @Test
    fun listeningSocketIsNotExternal() {
        val line = "   1: 00000000000000000000000000000000:1F90 00000000000000000000000000000000:0000 0A 00000000:00000000 00:00000000 00000000 1000 0 22222 1 0000000000000000 100 0 0 10 0"
        val rows = ProcNetParser.parse(listOf(line))
        assertEquals(1, rows.size)
        assertEquals("LISTEN", rows[0].state)
        assertFalse(rows[0].isExternal)
    }

    @Test
    fun decodesIpv4MappedIpv6AndPlainIpv6() {
        assertEquals("127.0.0.1", ProcNetParser.decodeAddress("0000000000000000FFFF00000100007F"))
        assertEquals("0000:0000:0000:0000:0000:0000:0000:0001",
            ProcNetParser.decodeAddress("00000000000000000000000001000000"))
        assertEquals("192.168.1.10", ProcNetParser.decodeAddress("0A01A8C0"))
    }

    @Test
    fun skipsHeaderAndMalformedLines() {
        val rows = ProcNetParser.parse(
            listOf(header, "", "garbage", "0: zz:1 zzz:2 01 0 0 0 10123")
        )
        assertTrue(rows.isEmpty())
    }
}
