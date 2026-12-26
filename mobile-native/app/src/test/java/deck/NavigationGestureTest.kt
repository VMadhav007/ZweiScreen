package deck

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationGestureTest {
    @Test fun enteringClockDoesNotForceFullscreen() {
        assertEquals(-1, settledFullscreen(-1, 2))
        assertEquals(2, settledFullscreen(2, 2))
        assertEquals(-1, settledFullscreen(2, 1))
        assertEquals(-1, settledFullscreen(2, 3))
    }

    @Test fun systemSwipesNeverStartPlaybackGestures() {
        fun inside(x: Float, y: Float) = insideLyrics(x, y, 1520, 720, 96f, 56f, 120f, 56f)
        assertEquals(false, inside(1f, 360f))
        assertEquals(false, inside(1410f, 360f))
        assertEquals(false, inside(760f, 30f))
        assertEquals(false, inside(760f, 699f))
        assertEquals(true, inside(760f, 360f))
        assertEquals(true, inside(1200f, 200f))
    }

    @Test fun swipeUsesDominantAxisAndIgnoresSmallDrags() {
        assertEquals("Next", lyricSwipe(-80f, 14f, 36f))
        assertEquals("Previous", lyricSwipe(80f, -20f, 36f))
        assertEquals("StyleUp", lyricSwipe(40f, -85f, 36f))
        assertEquals("StyleDown", lyricSwipe(-50f, 85f, 36f))
        assertEquals("", lyricSwipe(30f, 3f, 36f))
        assertEquals("", lyricSwipe(50f, 50f, 36f))
    }
}
