package com.ramadanplus.ui.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The backup file's own rules: a value keeps its kind, a set keeps its elements, and a file that is
 * not one of ours is refused instead of restoring nothing and reporting success.
 */
class BackupFormatTest {

    private val snapshot = BackupFormat.Snapshot(
        listOf(
            BackupFormat.Store(
                "reading_progress",
                mapOf(
                    "last_page" to BackupFormat.Entry(BackupFormat.Kind.INT, "42"),
                    "last_at" to BackupFormat.Entry(BackupFormat.Kind.LONG, "1796871420527"),
                    "last_surah" to BackupFormat.Entry(BackupFormat.Kind.STRING, "البقرة"),
                ),
            ),
            BackupFormat.Store(
                "adhkar",
                mapOf(
                    "favourites" to BackupFormat.Entry(BackupFormat.Kind.SET, "dua_qadr\u001Fdua_iftar"),
                    "counter_done" to BackupFormat.Entry(BackupFormat.Kind.BOOLEAN, "true"),
                    "scale" to BackupFormat.Entry(BackupFormat.Kind.FLOAT, "1.5"),
                ),
            ),
        ),
    )

    @Test
    fun aSnapshotSurvivesTheFileItIsWrittenTo() {
        val text = BackupFormat.encode(snapshot, exportedAtMillis = 1796871420527L)
        val back = BackupFormat.decode(text)

        assertEquals("every store is in the file", snapshot.stores.map { it.name }, back.stores.map { it.name })
        val progress = back.store("reading_progress")!!
        assertEquals(BackupFormat.Kind.INT, progress.values["last_page"]!!.kind)
        assertEquals(42, progress.values["last_page"]!!.asInt())
        assertEquals(1796871420527L, progress.values["last_at"]!!.asLong())
        assertEquals("البقرة", progress.values["last_surah"]!!.asString())
    }

    @Test
    fun aSetComesBackAsTheSameElements() {
        val back = BackupFormat.decode(BackupFormat.encode(snapshot, 0L))
        val favourites = back.store("adhkar")!!.values["favourites"]!!

        assertEquals(setOf("dua_qadr", "dua_iftar"), favourites.asSet())
    }

    @Test
    fun theOtherKindsComeBackAsThemselves() {
        val back = BackupFormat.decode(BackupFormat.encode(snapshot, 0L))
        val adhkar = back.store("adhkar")!!.values

        assertTrue(adhkar["counter_done"]!!.asBoolean())
        assertEquals(1.5f, adhkar["scale"]!!.asFloat(), 0.0001f)
    }

    @Test
    fun aFileThatIsNotABackupIsRefusedRatherThanRestoringNothing() {
        val wrong = runCatching { BackupFormat.decode("""{"hello":"world"}""") }
        assertTrue(wrong.exceptionOrNull() is BackupFormat.BackupException)

        val anotherApp = runCatching { BackupFormat.decode("""{"app":"other","version":1,"stores":[]}""") }
        assertTrue(anotherApp.exceptionOrNull() is BackupFormat.BackupException)

        val empty = runCatching { BackupFormat.decode("""{"app":"ramadan-plus","version":1,"stores":[]}""") }
        assertTrue(empty.exceptionOrNull() is BackupFormat.BackupException)
    }

    @Test
    fun aNewerVersionIsRefusedWithItsNumber() {
        val failure = runCatching {
            BackupFormat.decode("""{"app":"ramadan-plus","version":99,"stores":[{"name":"a","values":{}}]}""")
        }.exceptionOrNull()

        assertTrue(failure is BackupFormat.BackupException)
        assertTrue(failure!!.message!!.contains("99"))
    }

    @Test
    fun theSentenceCountsWhatIsInTheFile() {
        assertEquals("6 قيمة في 2 ملف", BackupFormat.describe(snapshot))
    }
}
