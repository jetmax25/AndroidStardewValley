package com.pickledgames.stardewvalleyguide.testing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * ASV-634 (BACKLOG 16.4.4): every file of `app/src/main/java` that declares a `ConcurrentHashMap<…, Mutex>` lock map
 * has its owner in `RoomTestDb.processLocks`, so the teardown lock check (ASV-525) sees the map. A source scan of the
 * declarations, read with their comments removed; `RoomTestDb.kt` is read as text.
 */
class ProcessLockCoverageTest {

    @Test
    fun everyLockMapsOwnerIsInProcessLocks() {
        val withMaps = sources(MAIN).filter { LOCK_MAP.containsMatchIn(code(it)) }
        assertTrue("the scan found no ConcurrentHashMap<…, Mutex> declaration under $MAIN", withMaps.isNotEmpty())

        val listed = LOCKED_CLASS.findAll(processLocksBody()).map { it.groupValues[1] }.toSet()
        val missing = withMaps.filter { file -> DECLARED_TYPE.findAll(code(file)).none { it.groupValues[1] in listed } }
        assertTrue(
            "no `X::class.java` in RoomTestDb.processLocks for the lock map(s) declared in: " +
                missing.joinToString { it.name },
            missing.isEmpty(),
        )
    }

    private fun sources(path: String): List<File> = dir(path).walk().filter { it.extension == "kt" || it.extension == "java" }.toList()

    /** Gradle runs unit tests in `app/`; an IDE may run them in the root. */
    private fun dir(path: String): File =
        listOf(path, "app/$path").map(::File).firstOrNull { it.exists() }
            ?: error("$path not found from ${File(".").absolutePath}")

    private fun code(file: File): String = file.readText().replace(COMMENT, "")

    /** The body of `processLocks`, from its `buildList {` to the matching brace: other uses in the file do not count. */
    private fun processLocksBody(): String {
        val text = code(dir(ROOM_TEST_DB))
        val start = text.indexOf("fun processLocks(")
        assertFalse("RoomTestDb.processLocks not found", start < 0)
        val open = text.indexOf('{', start)
        var depth = 0
        for (i in open until text.length) {
            if (text[i] == '{') depth++
            if (text[i] == '}' && --depth == 0) return text.substring(open, i)
        }
        error("RoomTestDb.processLocks has no closing brace")
    }

    private companion object {
        const val MAIN = "src/main/java"
        const val ROOM_TEST_DB = "src/test/java/com/pickledgames/stardewvalleyguide/testing/RoomTestDb.kt"

        /** Block comments and line comments (a `//` after a colon is a URL's, not a comment). */
        val COMMENT = Regex("""/\*[\s\S]*?\*/|(?<!:)//[^\n]*""")
        val LOCK_MAP = Regex("""ConcurrentHashMap<[^()=\n]*\bMutex>""")
        val DECLARED_TYPE = Regex("""\b(?:class|object)\s+([A-Z]\w*)""")
        val LOCKED_CLASS = Regex("""\b(\w+)::class\.java""")
    }
}
