package com.hcode91.pocketplug

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class J2meTest {
    private fun zip(vararg f: Pair<String, ByteArray>) = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> for ((n, d) in f) { z.putNextEntry(ZipEntry(n)); z.write(d); z.closeEntry() } } }.toByteArray()
    private fun jar(name: String) = zip("A.class" to ByteArray(4), "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\r\nMIDlet-Name: $name\r\nMIDlet-1: $name, /i.png,\r\n  A\r\n".toByteArray())
    private fun games(n: String, d: ByteArray) = ArrayList<Pair<String, String?>>().also { l -> J2me.games(n, d) { t, _, jad -> l += t to jad } }

    @Test fun findsGames() {
        assertEquals(listOf("Kart" to null), games("x.jar", jar("Kart")))
        assertEquals(listOf("Kart" to "MIDlet-Name: Kart"), games("x.zip", zip("kart.jar" to jar("Kart"), "kart.jad" to "MIDlet-Name: Kart".toByteArray(), "read.txt" to ByteArray(9))))
        assertEquals(setOf("A", "B"), games("x.zip", zip("a.jar" to jar("A"), "in/b.zip" to zip("b.jar" to jar("B")))).map { it.first }.toSet())
        assertEquals(0, games("x.zip", zip("lib.jar" to zip("META-INF/MANIFEST.MF" to "Manifest-Version: 1.0".toByteArray()))).size)
        assertNull(J2me.manifest(ByteArray(40).inputStream()))
    }
    @Test fun readsManifests() {
        val m = J2me.attributes("MIDlet-1: Kart, /i.png,\r\n  A\nMIDlet-Version:1.2\n")
        assertEquals("Kart, /i.png, A", m["MIDlet-1"]); assertEquals("1.2", m["MIDlet-Version"])
    }
    @Test fun guessesScreens() {
        assertEquals(176 to 220, J2me.screen("Kart_176x220_K750", emptyMap())); assertEquals(360 to 640, J2me.screen("Kart", mapOf("Nokia-MIDlet-Original-Display-Size" to "360,640")))
        assertEquals(240 to 320, J2me.screen("Kart 2007", emptyMap())); assertEquals(640 to 360, J2me.screen("T", mapOf("MIDlet-Screen-Mode" to "landscape", "MIDlet-Touch-Support" to "true")))
    }
}
