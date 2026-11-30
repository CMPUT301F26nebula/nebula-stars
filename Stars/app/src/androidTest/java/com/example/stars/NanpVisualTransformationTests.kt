package com.example.stars

/**
 * tests for the phone number format. Written by AI then reviewed.
 */


import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for NanpVisualTransformation, which shows a phone number as (780) 555-1234 while typing.
 * The phone fields only allow up to 10 digits, so that's the most these tests use.
 */
class NanpVisualTransformationTests {
    private val transformation = NanpVisualTransformation()

    private fun shown(digits: String) = transformation.filter(AnnotatedString(digits)).text.text
    private fun mapping(digits: String) = transformation.filter(AnnotatedString(digits)).offsetMapping

    @Test
    fun emptyFieldShowsNothing() {
        assertEquals("", shown(""))
    }

    @Test
    fun areaCodeIsBracketed() {
        assertEquals("(7", shown("7"))
        assertEquals("(780", shown("780"))
    }

    @Test
    fun bracketClosesOnTheFourthDigit() {
        assertEquals("(780) 5", shown("7805"))
        assertEquals("(780) 555", shown("780555"))
    }

    @Test
    fun dashGoesBeforeTheLastFour() {
        assertEquals("(780) 555-1", shown("7805551"))
    }

    @Test
    fun fullNumberIsFormatted() {
        assertEquals("(780) 555-1234", shown("7805551234"))
    }

    @Test
    fun cursorMovesPastTheAddedCharacters() {
        val map = mapping("7805551234")
        assertEquals(0, map.originalToTransformed(0))
        assertEquals(4, map.originalToTransformed(3))   // after "(780"
        assertEquals(7, map.originalToTransformed(4))   // after "(780) 5"
        assertEquals(9, map.originalToTransformed(6))   // after "(780) 555"
        assertEquals(11, map.originalToTransformed(7))  // after "(780) 555-1"
        assertEquals(14, map.originalToTransformed(10)) // end of the number
    }

    @Test
    fun tappingInTheFormattedTextFindsTheRightDigit() {
        val map = mapping("7805551234")
        assertEquals(0, map.transformedToOriginal(0))
        assertEquals(3, map.transformedToOriginal(4))   // after "(780"
        assertEquals(4, map.transformedToOriginal(7))   // after "(780) 5"
        assertEquals(7, map.transformedToOriginal(11))  // after "(780) 555-1"
        assertEquals(10, map.transformedToOriginal(14)) // end of the number
    }

    @Test
    fun cursorMappingRoundTrips() {
        val map = mapping("7805551234")
        for (offset in 0..10) {
            assertEquals(offset, map.transformedToOriginal(map.originalToTransformed(offset)))
        }
    }
}
