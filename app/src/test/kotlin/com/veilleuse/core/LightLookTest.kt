package com.veilleuse.core

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LightLookTest {

    private val screen = Screen(width = 1000f, height = 2000f, density = 2f)

    @Test
    fun `every pattern starts and ends dark, stays in range and gets bright`() {
        for (pattern in BlinkPattern.entries) {
            val blink = Blink(pattern, onMs = 1000)
            val levels = (0L..1000L).map(blink::levelAt)
            assertEquals(0f, levels.first(), 0f)
            assertEquals(0f, levels.last(), 0f)
            assertEquals(0f, blink.levelAt(5000), 0f)
            assertTrue("$pattern", levels.all { it in 0f..1f })
            assertTrue("$pattern", levels.max() > 0.99f)
        }
    }

    @Test
    fun `a pulse rises faster than it decays`() {
        val blink = Blink(BlinkPattern.PULSE, onMs = 1000)
        val levels = (0L..1000L).map(blink::levelAt)
        assertTrue(levels.indexOfFirst { it > 0.5f } < 50)
        assertEquals(1f, blink.levelAt(200), 0f)
        val decay = levels.drop(250)
        assertTrue(decay.zipWithNext().all { (a, b) -> b <= a })
    }

    @Test
    fun `a heartbeat goes dark between its two beats`() {
        val blink = Blink(BlinkPattern.HEARTBEAT, onMs = 1000)
        assertEquals(1f, blink.levelAt(80), 0f)
        assertEquals(0f, blink.levelAt(400), 0.01f)
        assertEquals(0.8f, blink.levelAt(520), 0.01f)
    }

    @Test
    fun `the diode stays on the screen`() {
        val look = Appearance(sizeDp = 10f, x = 1f, y = 0f)
        assertEquals(Point(990f, 10f), diodeCenter(look, screen))
        assertEquals(Point(500f, 1000f), diodeCenter(look.copy(x = 0.5f, y = 0.5f), screen))
    }

    @Test
    fun `the ring surrounds the camera hole and can be moved`() {
        val look = Appearance(ringGapDp = 2f, ringStrokeDp = 2f)
        val withHole = screen.copy(hole = Box(480f, 20f, 520f, 60f))
        assertEquals(Box(474f, 14f, 526f, 66f), ringBox(look, withHole))
        assertEquals(Box(484f, 4f, 536f, 56f), ringBox(look.copy(ringOffsetXDp = 5f, ringOffsetYDp = -5f), withHole))
    }

    @Test
    fun `without a camera hole the ring is centered at the top`() {
        val box = ringBox(Appearance(), screen)
        assertEquals(500f, (box.left + box.right) / 2, 0.01f)
        assertTrue(box.top > 0)
    }

    @Test
    fun `the corner dot is inside the rounded corner`() {
        val rounded = screen.copy(cornerRadius = 100f)
        val dot = cornerDotCenter(Appearance(edgeShape = EdgeShape.LEFT_CORNER), rounded)
        assertTrue(hypot(100 - dot.x, 100 - dot.y) < 100)
        val right = cornerDotCenter(Appearance(edgeShape = EdgeShape.RIGHT_CORNER), rounded)
        assertEquals(1000 - dot.x, right.x, 0.01f)
    }

    @Test
    fun `the burn-in shift moves by 2 to 4 pixels every 90 seconds`() {
        val shifts = (0L..8L).map { burnInShift(it * 90_000) }
        shifts.zipWithNext().forEach { (a, b) -> assertTrue(hypot(b.x - a.x, b.y - a.y) in 2f..4f) }
        assertEquals(shifts.first(), shifts.last())
        assertEquals(burnInShift(0), burnInShift(89_999))
    }

    @Test
    fun `dragging moves the diode and the ring but not the edge light`() {
        val screen = Screen(width = 1000f, height = 2000f, density = 2f)
        val diode = Appearance(x = 0.5f, y = 0.5f)
        assertEquals(diode.copy(x = 0.75f, y = 0.25f), diode.movedBy(250f, -500f, screen))
        assertEquals(diode.copy(x = 1f, y = 0f), diode.movedBy(9000f, -9000f, screen))

        val ring = Appearance(LedStyle.CUTOUT_RING)
        assertEquals(ring.copy(ringOffsetXDp = 5f, ringOffsetYDp = -60f), ring.movedBy(10f, -9000f, screen))

        val edge = Appearance(LedStyle.EDGE)
        assertEquals(edge, edge.movedBy(10f, 10f, screen))
    }
}
