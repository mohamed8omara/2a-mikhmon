package com.a2.mikhmon

import com.a2.mikhmon.net.Mndp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream

class MndpTest {

    private fun tlv(type: Int, value: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write((type shr 8) and 0xFF)
        out.write(type and 0xFF)
        out.write((value.size shr 8) and 0xFF)
        out.write(value.size and 0xFF)
        out.write(value)
        return out.toByteArray()
    }

    @Test
    fun readsIdentityVersionBoardMacAndIp() {
        val payload = ByteArrayOutputStream().apply {
            write(tlv(1, byteArrayOf(0x4C, 0x5E, 0x0C, 0x11, 0x22, 0x33)))
            write(tlv(2, "2A-Cafe".toByteArray()))
            write(tlv(3, "6.49.7".toByteArray()))
            write(tlv(7, "hAP lite".toByteArray()))
            write(tlv(12, byteArrayOf(192.toByte(), 168.toByte(), 88, 1)))
        }.toByteArray()

        val device = Mndp.parse(payload)!!
        assertEquals("2A-Cafe", device.identity)
        assertEquals("6.49.7", device.version)
        assertEquals("hAP lite", device.board)
        assertEquals("4C:5E:0C:11:22:33", device.mac)
        assertEquals("192.168.88.1", device.host)
    }

    @Test
    fun skipsUnknownTypesAndTruncatedTail() {
        val payload = ByteArrayOutputStream().apply {
            write(tlv(99, byteArrayOf(1, 2, 3)))
            write(tlv(2, "R1".toByteArray()))
            write(byteArrayOf(0, 2, 0, 40, 65))
        }.toByteArray()
        val device = Mndp.parse(payload)!!
        assertEquals("R1", device.identity)
    }

    @Test
    fun rejectsGarbage() {
        assertNull(Mndp.parse(byteArrayOf(9, 9, 9)))
        assertNull(Mndp.parse(ByteArray(0)))
    }

    @Test
    fun demoDeviceIsUsable() {
        val d = Mndp.demoDevice()
        assertEquals("192.168.88.1", d.host)
    }
}
