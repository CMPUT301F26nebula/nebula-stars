package com.example.stars

/**
 * tests for the colour randomizer. Written by AI then reviewed.
 */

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
 * Tests for PseudoRandomColor, which gives each user or campsite a consistent accent colour
 */
class PseudoRandomColorTests {
    private val colors = PseudoRandomColor()
    private val accents get() = listOf(StarsColors.Accent1, StarsColors.Accent2, StarsColors.Accent3)
    private val ids = List(50) { UUID.randomUUID().toString() }

    @Test
    fun colourIsAlwaysAnAccent() {
        for (id in ids) {
            assertTrue(colors.fromId(id) in accents)
        }
    }

    @Test
    fun sameIdAlwaysGetsTheSameColour() {
        for (id in ids) {
            assertEquals(colors.fromId(id), colors.fromId(id))
        }
    }

    @Test
    fun manyIdsUseMoreThanOneColour() {
        assertTrue(ids.map { colors.fromId(it) }.toSet().size > 1)
    }

    @Test
    fun textOnAnAccentUsesOnAccent() {
        for (accent in accents) {
            assertEquals(StarsColors.OnAccent, colors.contrast(accent))
        }
    }

    @Test
    fun buttonColoursMatchTheIdsColour() {
        val id = ids.first()
        val buttonColors = colors.buttonColorsFromId(id)
        assertEquals(colors.fromId(id), buttonColors.containerColor)
        assertEquals(StarsColors.OnAccent, buttonColors.contentColor)
    }

    @Test
    fun cardColoursMatchTheIdsColour() {
        val id = ids.first()
        val cardColors = colors.cardColorsFromId(id)
        assertEquals(colors.fromId(id), cardColors.containerColor)
        assertEquals(StarsColors.OnAccent, cardColors.contentColor)
    }
}
