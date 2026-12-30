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
    fun `without a pause, a steady or moving light never gets dark`() {
        for (pattern in BlinkPattern.entries) {
            val blink = Blink(pattern, onMs = 1000, offMs = 0)
            assertEquals(pattern >= BlinkPattern.STEADY, blink.endless)
            if (blink.endless) assertTrue((0L..999L).all { blink.levelAt(it) == 1f })
        }
    }

    @Test
    fun `changing the pattern keeps the speed only between soft ones`() {
        val slow = Blink(BlinkPattern.PULSE, 1234, 4321)
        assertEquals(Blink(BlinkPattern.BREATHING, 1234, 4321), slow.changedTo(BlinkPattern.BREATHING))
        assertEquals(slow, slow.changedTo(BlinkPattern.PULSE))
        val steady = slow.changedTo(BlinkPattern.STEADY)
        assertTrue(steady.endless)
        assertEquals(Blink(BlinkPattern.PULSE), steady.changedTo(BlinkPattern.PULSE))
    }

    @Test
    fun `changing the pattern keeps the colors`() {
        val blink = Blink(BlinkPattern.ORBIT, moreColors = listOf(2, 3))
        for (pattern in BlinkPattern.entries) assertEquals(listOf(2, 3), blink.changedTo(pattern).moreColors)
    }

    @Test
    fun `a line shows all colors and the other lights take turns`() {
        val orbit = Blink(BlinkPattern.ORBIT, moreColors = listOf(2, 3))
        for (turn in 0..4) assertEquals(listOf(1, 2, 3), orbit.colorsAt(turn, 1, isLine = true))
        assertEquals(listOf(1, 2, 3, 1), (0..3).map { orbit.colorsAt(it, 1, isLine = false).first() })
        val pulse = orbit.copy(pattern = BlinkPattern.PULSE)
        assertEquals(listOf(2, 3, 1), pulse.colorsAt(1, 1, isLine = true))
        assertEquals(listOf(1), Blink().colorsAt(5, 1, isLine = false))
        assertEquals(listOf(1), orbit.copy(pattern = BlinkPattern.RAINBOW).colorsAt(1, 1, isLine = true))
    }

    @Test
    fun `moving pieces fit the line and give every light a spot`() {
        for (pattern in listOf(BlinkPattern.SPINNER, BlinkPattern.ORBIT, BlinkPattern.SPARKLE)) {
            for (colors in 1..1 + Blink.MAX_MORE_COLORS) for (step in 0..20) {
                val pieces = movingPieces(pattern, step / 20f, colors)
                assertTrue(pieces.all { it.start > -1 && it.start < it.end && it.end <= 1.001f && it.level in 0f..1f })
                assertEquals((0..<colors).toSet(), pieces.map { it.color }.toSet())
            }
        }
        assertEquals(emptyList<LinePiece>(), movingPieces(BlinkPattern.PULSE, 0.5f, 2))
    }

    @Test
    fun `a spinner ends where it began`() {
        for (pattern in listOf(BlinkPattern.SPINNER, BlinkPattern.ORBIT)) {
            assertEquals(movingPieces(pattern, 0f, 1), movingPieces(pattern, 1f, 1))
        }
    }

    @Test
    fun `the line around the screen follows its corners`() {
        val (box, radius) = edgeLine(5f, screen.copy(cornerRadius = 100f))
        assertEquals(Box(5f, 5f, 995f, 1995f), box)
        assertEquals(95f, radius, 0f)
        assertEquals(0f, edgeLine(5f, screen).second, 0f)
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
    fun `the ring takes the chosen shape`() {
        val look = Appearance(LedStyle.CUTOUT_RING, ringGapDp = 0f, ringStrokeDp = 0f)
        val camera = screen.copy(hole = Box(480f, 20f, 520f, 60f))
        val wide = screen.copy(hole = Box(400f, 20f, 600f, 60f))
        assertEquals(Box(480f, 20f, 520f, 60f), ringBox(look.copy(ringShape = RingShape.CIRCLE), wide))
        assertEquals(Box(456f, 20f, 544f, 60f), ringBox(look.copy(ringShape = RingShape.PILL), camera))
        assertEquals(Box(400f, 20f, 600f, 60f), ringBox(look.copy(ringShape = RingShape.PILL), wide))
        assertEquals(Box(480f, 0f, 520f, 60f), ringBox(look.copy(ringShape = RingShape.NOTCH), camera))
    }

    @Test
    fun `width and height change separately, except for a circle`() {
        val look = Appearance(ringGapDp = 0f, ringStrokeDp = 0f, ringWidthDp = 10f, ringHeightDp = 5f)
        val camera = screen.copy(hole = Box(480f, 20f, 520f, 60f))
        assertEquals(Box(470f, 15f, 530f, 65f), ringBox(look, camera))
        assertEquals(Box(470f, 10f, 530f, 70f), ringBox(look.copy(ringShape = RingShape.CIRCLE), camera))
        assertEquals(Box(470f, 0f, 530f, 70f), ringBox(look.copy(ringShape = RingShape.NOTCH), camera))
    }

    @Test
    fun `an arrow moves the ring by exactly one pixel`() {
        val nord = Screen(1080f, 2400f, 2.55f, Box(71f, 37f, 141f, 107f))
        val look = Appearance(LedStyle.CUTOUT_RING)
        val before = ringBox(look, nord)
        val after = ringBox(look.movedBy(1f, -1f, nord), nord)
        assertEquals(before.left + 1, after.left, 0.01f)
        assertEquals(before.top - 1, after.top, 0.01f)
    }

    @Test
    fun `a split ring has equal parts with gaps between them`() {
        assertEquals(listOf(0f to 100f), ringParts(100f, 1, 10f, closed = true))
        assertEquals(listOf(5f to 45f, 55f to 95f), ringParts(100f, 2, 10f, closed = true))
        assertEquals(listOf(0f to 45f, 55f to 100f), ringParts(100f, 2, 10f, closed = false))
        val many = ringParts(100f, 20, 10f, closed = true)
        assertEquals(20, many.size)
        assertTrue(many.all { (start, end) -> end - start > 2 })
        assertTrue(many.zipWithNext().all { (a, b) -> b.first > a.second })
    }

    @Test
    fun `only a line shows several lights at once`() {
        val ring = LedSettings(appearance = Appearance(LedStyle.CUTOUT_RING), queueMode = QueueMode.SPLIT)
        assertTrue(ring.splitsLight)
        assertEquals(false, ring.copy(appearance = Appearance(LedStyle.DIODE)).splitsLight)
        assertTrue(ring.copy(appearance = Appearance(LedStyle.EDGE, edgeShape = EdgeShape.FULL)).splitsLight)
        assertEquals(false, ring.copy(appearance = Appearance(LedStyle.EDGE)).splitsLight)
        assertEquals(false, ring.copy(queueMode = QueueMode.CYCLE).splitsLight)
    }

    @Test
    fun `a hole reported up to the screen edge becomes the circle around the camera`() {
        assertEquals(Box(480f, 40f, 520f, 80f), roundHole(Box(480f, 0f, 520f, 80f), 1000f, 2000f))
        assertEquals(Box(40f, 480f, 80f, 520f), roundHole(Box(0f, 480f, 80f, 520f), 2000f, 1000f))
        assertEquals(Box(1920f, 480f, 1960f, 520f), roundHole(Box(1920f, 480f, 2000f, 520f), 2000f, 1000f))
    }

    @Test
    fun `a box that fills a corner becomes a circle at its inner corner`() {
        assertEquals(Box(60f, 30f, 120f, 90f), roundHole(Box(0f, 0f, 120f, 90f), 1000f, 2000f))
        assertEquals(Box(880f, 30f, 940f, 90f), roundHole(Box(880f, 0f, 1000f, 90f), 1000f, 2000f))
    }

    @Test
    fun `the exact hole is used in every rotation if it fits the reported box`() {
        // The values of a OnePlus Nord 2.
        val exact = parseHole("71,37:141,107")
        val upright = Screen(1080f, 2400f, 2.55f)
        val sideways = Screen(2400f, 1080f, 2.55f)
        assertEquals(Box(71f, 37f, 141f, 107f), upright.cameraHole(Box(0f, 0f, 150f, 107f), exact, 0))
        assertEquals(Box(37f, 939f, 107f, 1009f), sideways.cameraHole(Box(0f, 930f, 107f, 1080f), exact, 1))
        assertEquals(Box(939f, 2293f, 1009f, 2363f), upright.cameraHole(Box(930f, 2293f, 1080f, 2400f), exact, 2))
        assertEquals(Box(2293f, 71f, 2363f, 141f), sideways.cameraHole(Box(2293f, 0f, 2400f, 150f), exact, 3))
    }

    @Test
    fun `an exact hole that is missing or somewhere else is ignored`() {
        val reported = Box(480f, 20f, 520f, 60f)
        assertEquals(reported, screen.cameraHole(reported, null, 0))
        assertEquals(reported, screen.cameraHole(reported, Box(71f, 37f, 141f, 107f), 0))
    }

    @Test
    fun `only a complete hole is read`() {
        for (text in listOf("", "0,0", "-1,0:5,5", "9,9:3,3", "1,2:3,4:5,6", "a,b:c,d")) {
            assertEquals(null, parseHole(text))
        }
    }

    @Test
    fun `the tall box of a Galaxy S24 becomes a circle at its lower end`() {
        val reported = Box(511f, 0f, 569f, 103f)
        assertEquals(Box(511f, 45f, 569f, 103f), Screen(1080f, 2340f, 3f).cameraHole(reported, null, 0))
    }

    @Test
    fun `a tall box below the screen edge becomes a circle and not an oval`() {
        assertEquals(Box(480f, 20f, 520f, 60f), roundHole(Box(480f, 10f, 520f, 70f), 1000f, 2000f))
        assertEquals(Box(480f, 30f, 520f, 70f), roundHole(Box(480f, 5f, 520f, 95f), 1000f, 2000f))
        assertEquals(Box(30f, 480f, 70f, 520f), roundHole(Box(5f, 480f, 95f, 520f), 2000f, 1000f))
    }

    @Test
    fun `a pill stays a pill on a rotated screen`() {
        val pill = Box(20f, 400f, 80f, 600f)
        assertEquals(pill, roundHole(pill, 2000f, 1000f))
    }

    @Test
    fun `exact holes, pills and wide notches keep their shape`() {
        val boxes = listOf(Box(480f, 20f, 520f, 60f), Box(400f, 20f, 600f, 80f), Box(300f, 0f, 700f, 80f))
        for (box in boxes) assertEquals(box, roundHole(box, 1000f, 2000f))
    }

    @Test
    fun `the camera is at the same place of the phone in every rotation`() {
        val upright = screen.copy(hole = Box(100f, 20f, 140f, 60f))
        val left = Screen(2000f, 1000f, 2f, Box(20f, 860f, 60f, 900f))
        val upsideDown = screen.copy(hole = Box(860f, 1940f, 900f, 1980f))
        val right = Screen(2000f, 1000f, 2f, Box(1940f, 100f, 1980f, 140f))
        listOf(upright, left, upsideDown, right).forEachIndexed { rotation, rotated ->
            assertEquals(upright, rotated.upright(rotation))
        }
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
    fun `a wandering diode changes its place every minute and stays away from the edges`() {
        val look = Appearance(wander = true)
        val places = (0L..200L).map { look.wandered(it * 60_000) }
        assertTrue(places.all { it.x in 0.07f..0.93f && it.y in 0.07f..0.93f })
        assertTrue(places.zipWithNext().all { (a, b) -> a != b })
        assertEquals(look.wandered(60_000), look.wandered(119_999))
    }

    @Test
    fun `only the diode wanders, and only if the user wants it`() {
        for (look in listOf(Appearance(), Appearance(LedStyle.CUTOUT_RING, wander = true))) {
            assertEquals(look, look.wandered(60_000))
        }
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
