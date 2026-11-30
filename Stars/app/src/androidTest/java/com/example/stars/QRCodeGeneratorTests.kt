package com.example.stars

/**
 * tests for qr code generation. Written by AI then reviewed.
 */

import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for QRCodeGenerator. Campsite IDs are random UUIDs, like the ones UpdateCampsiteScreen makes.
 */
class QRCodeGeneratorTests {
    private val generator = QRCodeGenerator()
    private val campsiteId = UUID.randomUUID().toString()

    @Test
    fun payloadLinksToTheCampsite() {
        assertEquals("stars://campsite/$campsiteId", generator.createPayload(campsiteId))
    }

    @Test
    fun scanningThePayloadGivesBackTheCampsiteId() {
        // the campsites screen reads scanned codes with parseCampsiteQrCode
        assertEquals(campsiteId, parseCampsiteQrCode(generator.createPayload(campsiteId)))
    }

    @Test
    fun sameCampsiteAlwaysGetsTheSameCode() {
        assertEquals(generator.createPayload(campsiteId), generator.createPayload(campsiteId))
        val first = generator.generate(campsiteId)
        val second = generator.generate(campsiteId)
        assertTrue(first.sameAs(second))
    }

    @Test
    fun differentCampsitesGetDifferentCodes() {
        val other = UUID.randomUUID().toString()
        assertTrue(!generator.generate(campsiteId).sameAs(generator.generate(other)))
    }

    @Test
    fun codeIsA512PixelSquare() {
        // QRCodeScreen uses the default size
        val bitmap = generator.generate(campsiteId)
        assertEquals(512, bitmap.width)
        assertEquals(512, bitmap.height)
    }

    @Test
    fun codeIsOnlyBlackAndWhite() {
        val bitmap = generator.generate(campsiteId)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        assertTrue(pixels.all { it == Color.BLACK || it == Color.WHITE })
        // and it actually has a code in it
        assertTrue(pixels.any { it == Color.BLACK })
    }

    @Test
    fun codeHasAWhiteBorder() {
        // the margin lets scanners find the code
        val bitmap = generator.generate(campsiteId)
        assertEquals(Color.WHITE, bitmap.getPixel(0, 0))
        assertEquals(Color.WHITE, bitmap.getPixel(bitmap.width - 1, bitmap.height - 1))
    }
}
