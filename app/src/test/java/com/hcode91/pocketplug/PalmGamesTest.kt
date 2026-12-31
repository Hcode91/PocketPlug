package com.hcode91.pocketplug

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PalmGamesTest {
    private fun db(name: String, type: String, creator: String, size: Int = 200) = ByteArray(size).also { b -> name.toByteArray().copyInto(b); (type + creator).toByteArray().copyInto(b, 60) }
    private fun zip(vararg f: Pair<String, ByteArray>) = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> for ((n, d) in f) { z.putNextEntry(ZipEntry(n)); z.write(d); z.closeEntry() } } }.toByteArray()
    private fun games(f: (PalmGames) -> Unit) { val d = File.createTempFile("palm", "").apply { delete(); mkdirs() }; try { f(PalmGames(d)) } finally { d.deleteRecursively() } }
    private fun PalmGames.put(vararg f: Pair<String, ByteArray>, current: PalmGames.Game? = null) = add(f.map { it.first to ByteArrayInputStream(it.second) }, current)

    @Test fun looseFiles() = games { g ->
        val l = g.put("Mines.prc" to db("PMines", "appl", "MINE"), "Mines data.pdb" to db("MinesDB", "DATA", "MINE"), "Bike.prc" to db("BikeX", "appl", "BIKE"), "note.txt" to ByteArray(9))
        assertEquals(setOf("Mines", "Bike"), l.map { it.title }.toSet())
        assertEquals(2, g.find("mines")!!.files.size); assertEquals("PMines", PalmGames.start(g.find("Mines")!!))
        g.put("extra.pdb" to db("Lvl", "DATA", "XXXX"), current = g.find("Bike")); assertEquals(2, g.find("Bike")!!.files.size)
        assertTrue(g.put("only.pdb" to db("Lvl", "DATA", "XXXX")).isEmpty())
    }

    @Test fun zips() = games { g ->
        assertEquals(listOf("My Game"), g.put("My_Game.zip" to zip("a/g.prc" to db("G", "appl", "GAME"), "a/tool.prc" to db("T", "appl", "TOOL", 400), "a/d.pdb" to db("D", "DATA", "GAME"), "readme.txt" to ByteArray(5))).map { it.title })
        assertEquals(3, g.find("My Game")!!.files.size)
        val v = g.put("Shooter (Canada).zip" to zip("prc/Colour/s.prc" to db("Shoot", "appl", "SHOT"), "prc/Colour/p.pdb" to db("P", "DATA", "SHOT"), "prc/Gray/s.prc" to db("Shoot", "appl", "SHOT")))
        assertEquals(setOf("Shooter (Canada) (Colour)", "Shooter (Canada) (Gray)"), v.map { it.title }.toSet())
        assertEquals("Shooter (Canada) (Gray)", g.find("Shooter", true)!!.title); assertEquals("Shooter (Canada) (Colour)", g.find("Shooter: The Game")!!.title); assertNull(g.find("Shot"))
        assertEquals(1, g.list().first { it.title.endsWith("(Gray)") }.files.size)
        assertEquals(4, g.put("pack.zip" to zip(*"ABCD".map { "$it.prc" to db("N$it", "appl", "CR0$it") }.toTypedArray())).size)
    }
}
