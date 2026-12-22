package deck

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaCropTest {
    @Test fun panClampsAtBothEnds() {
        val start = MediaCrop()
        assertEquals(MediaCrop(0f, .5f), start.drag(100f, 100f, 2f, 70f, 20f, 1f))
        assertEquals(MediaCrop(.5f, 1f), start.drag(100f, 100f, .5f, 0f, -80f, 1f))
    }
    @Test fun zoomLimitsAndRoundTrip() {
        val zoom = MediaCrop().drag(100f, 100f, 1f, 0f, 0f, 8f)
        assertEquals(MediaCrop(.5f, .5f, 5f), MediaCrop.decode(zoom.encode()))
        assertEquals(MediaCrop(), zoom.drag(100f, 100f, 1f, 0f, 0f, .01f))
    }
}
