package com.hcode91.pocketplug

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BeosImportTest {
    @Test fun splitPartsAreOrdered() {
        val n = BeosImport.partOrder(listOf("a.zip", "a.z10", "a.z02", "a.z01").map { 0 to it }).map { it.second }
        assertEquals(listOf("a.z01", "a.z02", "a.z10", "a.zip"), n)
    }

    @Test fun findsTheImageBehindASplitMark() {
        val disc = ByteArray(41_000_000) { (it * 31).toByte() }
        val b = ByteArrayOutputStream()
        ZipOutputStream(b).use { z ->
            z.putNextEntry(ZipEntry("read me.txt")); z.write(ByteArray(100)); z.closeEntry()
            z.putNextEntry(ZipEntry("BeOS/disc.image")); z.write(disc); z.closeEntry()
        }
        val to = File.createTempFile("beos", ".img")
        for (mark in listOf(byteArrayOf(), byteArrayOf(0x50, 0x4b, 7, 8))) {
            assertTrue(BeosImport.unzipDisc(ByteArrayInputStream(mark + b.toByteArray()), to, AtomicLong(), 0))
            assertArrayEquals(disc, to.readBytes())
        }
        to.delete()
    }

    /** the real thing, when BEOS_PARTS names the parts of a split .zip (in order, separated by |) */
    @Test fun realParts() {
        val parts = System.getenv("BEOS_PARTS")?.split("|") ?: return
        val to = File(System.getenv("BEOS_OUT")!!)
        val s = java.io.SequenceInputStream(java.util.Collections.enumeration(parts.map { File(it).inputStream() }))
        assertTrue(BeosImport.unzipDisc(s, to, AtomicLong(), 0))
    }
}
