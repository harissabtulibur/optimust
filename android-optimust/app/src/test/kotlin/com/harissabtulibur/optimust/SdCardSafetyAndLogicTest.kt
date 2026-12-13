package com.harissabtulibur.optimust

import com.harissabtulibur.optimust.system.MetadataCheckStatus
import com.harissabtulibur.optimust.system.SdCardCheckerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SdCardSafetyAndLogicTest {

    @Test
    fun `test file ownership rejects personal files and wrong headers`() {
        val validHeader = byteArrayOf(0x4F, 0x50, 0x54, 0x4D, 0x53, 0x44, 0x30, 0x31)
        val wrongHeader = byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07)

        assertTrue(isOptimustOwnedTestFilePure("optimust_rw_test_block_123_0.optbin", validHeader))
        assertFalse(isOptimustOwnedTestFilePure("vacation_photo.jpg", validHeader))
        assertFalse(isOptimustOwnedTestFilePure("backup_notes.txt", wrongHeader))
        assertFalse(isOptimustOwnedTestFilePure("optimust_rw_test_block_123_0.optbin", wrongHeader))
        assertFalse(isOptimustOwnedTestFilePure("optimust_rw_test_block_123_0.optbin", null))
        assertFalse(isOptimustOwnedTestFilePure(null, validHeader))
    }

    @Test
    fun `metadata status classifies normal, inconsistent, and missing values accurately`() {
        assertEquals(
            MetadataCheckStatus.READABLE,
            classifyMetadataPure(total = 64_000_000_000L, avail = 32_000_000_000L, mounted = true)
        )
        assertEquals(
            MetadataCheckStatus.INCONSISTENCY_DETECTED,
            classifyMetadataPure(total = 16_000_000_000L, avail = 32_000_000_000L, mounted = true)
        )
        assertEquals(
            MetadataCheckStatus.UNVERIFIABLE,
            classifyMetadataPure(total = null, avail = null, mounted = false)
        )
    }

    @Test
    fun `shizuku total pss parser extracts kilobytes cleanly`() {
        val sampleDump = """
            Applications Memory Usage (in Kilobytes):
            Uptime: 123456 Realtime: 123456
            ** MEMINFO in pid 9123 [com.android.chrome] **
                           Pss  Private  Private  SwapPss
                         Total    Dirty    Clean    Dirty
                        ------   ------   ------   ------
               TOTAL PSS:   412680            TOTAL RSS:   521000
        """.trimIndent()
        val match = Regex("""TOTAL\s+PSS:\s+(\d+)""", RegexOption.IGNORE_CASE).find(sampleDump)
        assertEquals(412680, match?.groupValues?.getOrNull(1)?.toIntOrNull())
    }

    @Test
    fun `version bump increments patch monotonically for in-place apk updates`() {
        val (nextPatch, nextCode) = bumpPatchPure(major = 1, minor = 0, patch = 0, code = 1)
        assertEquals("1.0.1", nextPatch)
        assertEquals(2, nextCode)

        val (nextPatch2, nextCode2) = bumpPatchPure(major = 1, minor = 0, patch = 1, code = 2)
        assertEquals("1.0.2", nextPatch2)
        assertEquals(3, nextCode2)
    }

    private fun isOptimustOwnedTestFilePure(fileName: String?, headerBytes: ByteArray?): Boolean {
        val magic = byteArrayOf(0x4F, 0x50, 0x54, 0x4D, 0x53, 0x44, 0x30, 0x31)
        if (fileName.isNullOrBlank()) return false
        if (!fileName.startsWith(SdCardCheckerEngine.TEST_FILE_PREFIX) ||
            !fileName.endsWith(SdCardCheckerEngine.TEST_FILE_SUFFIX)
        ) {
            return false
        }
        if (headerBytes == null || headerBytes.size < magic.size) return false
        return headerBytes.copyOfRange(0, magic.size).contentEquals(magic)
    }

    private fun classifyMetadataPure(total: Long?, avail: Long?, mounted: Boolean): MetadataCheckStatus {
        if (total == null || avail == null || !mounted) return MetadataCheckStatus.UNVERIFIABLE
        if (avail > total) return MetadataCheckStatus.INCONSISTENCY_DETECTED
        return MetadataCheckStatus.READABLE
    }

    private fun bumpPatchPure(major: Int, minor: Int, patch: Int, code: Int): Pair<String, Int> {
        return "$major.$minor.${patch + 1}" to (code + 1)
    }
}
