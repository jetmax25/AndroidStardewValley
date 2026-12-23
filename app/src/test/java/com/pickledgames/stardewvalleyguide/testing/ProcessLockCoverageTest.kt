package com.pickledgames.stardewvalleyguide.testing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * ASV-634 (BACKLOG 16.4.4): every file of `app/src/main/java` that declares a `ConcurrentHashMap<…, Mutex>` lock map
 * has its owner in `RoomTestDb.processLocks`, so the teardown lock check (ASV-525) sees the map. A source scan of the
 * declarations (a `ConcurrentHashMap`, or a map typed `MutableMap`), read with their comments and string literals
 * removed; `RoomTestDb.kt` is read as text.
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

    /** The scan's two readings: a comment marker inside a string hides nothing, and a typed map counts. */
    @Test
    fun theScanSeesTypedMapsAndSkipsStringsAndComments() {
        val marker = "val glob = \"*/*\"\nprivate val locks = ConcurrentHashMap<Long, Mutex>()\n/* end */"
        assertTrue("a marker in a string hid the declaration", LOCK_MAP.containsMatchIn(stripped(marker)))
        assertTrue(LOCK_MAP.containsMatchIn(stripped("private val locks: MutableMap<Pair<Long, String>, Mutex> = HashMap()")))
        for (hidden in listOf(
            "// private val locks = ConcurrentHashMap<Long, Mutex>()",
            "/* MutableMap<Long, Mutex> */",
            "val name = \"ConcurrentHashMap<Long, Mutex>\"",
            "val url = \"\"\"http://x ConcurrentHashMap<Long, Mutex>\"\"\"",
        )) {
            assertFalse(hidden, LOCK_MAP.containsMatchIn(stripped(hidden)))
        }
    }

    private fun sources(path: String): List<File> = dir(path).walk().filter { it.extension == "kt" || it.extension == "java" }.toList()

    /** Gradle runs unit tests in `app/`; an IDE may run them in the root. */
    private fun dir(path: String): File =
        listOf(path, "app/$path").map(::File).firstOrNull { it.exists() }
            ?: error("$path not found from ${File(".").absolutePath}")

    private fun code(file: File): String = stripped(file.readText())

    private fun stripped(source: String): String = source.replace(COMMENT_OR_STRING, " ")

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

        /**
         * Comments and string and char literals, matched together from the left, so a comment marker inside a literal
         * opens no comment and a quote inside a comment opens no literal.
         */
        val COMMENT_OR_STRING = Regex(
            listOf(
                """/\*[\s\S]*?\*/""",
                """//[^\n]*""",
                "\"\"\"[\\s\\S]*?\"\"\"",
                """"(?:\\.|[^"\\\n])*"""",
                """'(?:\\.[^'\n]*|[^'\\\n])'""",
            ).joinToString("|"),
        )
        val LOCK_MAP = Regex("""\b(?:ConcurrentHashMap|MutableMap)<[^()=\n]*\bMutex>""")
        val DECLARED_TYPE = Regex("""\b(?:class|object)\s+([A-Z]\w*)""")
        val LOCKED_CLASS = Regex("""\b(\w+)::class\.java""")
    }
}
