package com.example.stars

/**
 * test the PushTokenManager object. Written by AI then reviewed.
 */

import android.provider.Settings
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for PushTokenManager on the device running the tests
 */
class PushTokenManagerTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun androidIdIsTheDevicesId() {
        val expected = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        val androidId = PushTokenManager.getAndroidId(context)
        assertEquals(expected, androidId)
        assertFalse(androidId.isNullOrBlank())
    }

}
