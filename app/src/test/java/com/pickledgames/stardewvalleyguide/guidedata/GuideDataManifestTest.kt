package com.pickledgames.stardewvalleyguide.guidedata

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

/** Catches hand edits to `app/src/main/assets/guidedata/`: re-run `tools/sync_ios_content.py` instead. */
class GuideDataManifestTest {

    private val manifest = runBlocking { GuideDataTestFiles.guideData().manifest() }

    @Test
    fun everyAssetMatchesItsManifestSha256() {
        val mismatched = manifest.files.filter { (path, expected) ->
            sha256(GuideDataTestFiles.assetsDir.resolve(path).readBytes()) != expected
        }.keys
        assertTrue("sha256 differs from MANIFEST.json (hand edit?): $mismatched", mismatched.isEmpty())
    }

    @Test
    fun manifestListsExactlyTheAssetFiles() {
        val root = GuideDataTestFiles.assetsDir
        val onDisk = root.walkTopDown()
            .filter { it.isFile && !it.name.startsWith(".") } // Finder's .DS_Store
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filter { it != GuideData.MANIFEST }
            .toSortedSet()
        assertEquals(manifest.files.keys.toSortedSet(), onDisk)
    }

    @Test
    fun manifestPinsTheParityCommit() {
        assertTrue(manifest.iosCommit, manifest.iosCommit.startsWith("034ccf35"))
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
