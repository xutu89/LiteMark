package com.litemark.app.domain

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrivacyAuditTest {

    @Test
    fun appManifest_declaresZeroNetworkAndNoCameraPermission() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = PrivacyAudit.inspect(context)
        assertFalse("Must NOT declare INTERNET", result.hasInternetPermission)
        assertFalse("Must NOT declare ACCESS_NETWORK_STATE", result.hasNetworkStatePermission)
        assertFalse("Must NOT declare CAMERA", result.hasCameraPermission)
        assertTrue("Zero network must be verified", result.isZeroNetworkVerified)
    }

    @Test
    fun clearTempCache_removesCameraAndSharedFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val camFile = File(PrivacyAudit.getCameraTempDir(context.cacheDir), "tmp.jpg").apply {
            writeBytes(ByteArray(1024) { 1 })
        }
        val shareFile = File(PrivacyAudit.getSharedTempDir(context.cacheDir), "share.jpg").apply {
            writeBytes(ByteArray(2048) { 2 })
        }
        assertTrue(camFile.exists() && shareFile.exists())
        val cleared = PrivacyAudit.clearTempCache(context.cacheDir)
        assertEquals(3072L, cleared)
        assertEquals(0L, PrivacyAudit.calculateTempCacheBytes(context.cacheDir))
    }
}
