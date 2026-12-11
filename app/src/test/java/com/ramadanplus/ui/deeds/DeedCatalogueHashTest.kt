package com.ramadanplus.ui.deeds

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The deed catalogue exists twice: as Kotlin in this app, and as `content/deeds.json`, which is the
 * file the server imports. This test is the thing that keeps them the same.
 *
 * The wording is the owner's: he read all 45 lines and approved them, so a sentence changed on one
 * side and not the other is not a tidy-up, it is a change to text he signed off - and the day sync is
 * switched on it would also be a catalogue that cannot be joined, with ids that do not match and a
 * plan that either breaks or doubles. A failing build is the cheapest place to find that.
 *
 * The canonical form is spelled out in the file itself so the server can compute the same hash:
 * one line per deed, `id<TAB>title_ar<TAB>detail_ar`, joined with newlines, UTF-8, SHA-256, lowercase.
 */
class DeedCatalogueHashTest {

    private fun canonical(): String =
        DeedCatalogue.all.joinToString("\n") { "${it.id}\t${it.titleAr}\t${it.detailAr}" }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }

    /** The shared file, found from the module directory the tests run in. */
    private fun sharedFile(): File {
        var dir: File? = File(".").absoluteFile
        while (dir != null) {
            val candidate = File(dir, "content/deeds.json")
            if (candidate.isFile) return candidate
            dir = dir.parentFile
        }
        throw AssertionError("content/deeds.json was not found above ${File(".").absolutePath}")
    }

    @Test
    fun `the catalogue the app shows hashes the same as the shared file`() {
        val recorded = Regex("\"catalogue_sha256\"\\s*:\\s*\"([0-9a-f]{64})\"")
            .find(sharedFile().readText())
            ?.groupValues
            ?.get(1)
        assertNotNull("content/deeds.json has no catalogue_sha256", recorded)
        assertEquals(
            "the app's deeds and content/deeds.json have drifted apart; change both or neither",
            recorded,
            sha256(canonical()),
        )
    }

    @Test
    fun `the shared file lists the same ids in the same order`() {
        val ids = Regex("\"id\"\\s*:\\s*\"(deed-[0-9]{2})\"")
            .findAll(sharedFile().readText())
            .map { it.groupValues[1] }
            .toList()
        assertEquals("the file must list every deed once", DeedCatalogue.all.size, ids.size)
        assertEquals("the order in the file is the order the app shows", DeedCatalogue.all.map { it.id }, ids)
    }

    @Test
    fun `the file says where the wording came from`() {
        val text = sharedFile().readText()
        assertTrue(
            "the note that this is the owner's approved text must stay in the file",
            text.contains("approved text"),
        )
        assertTrue(
            "the file must say the ids are deed-NN, because the server maps to them",
            text.contains("deed-NN"),
        )
    }
}
