package deck

import org.junit.Assert.assertEquals
import org.junit.Test

class PcSliderTest {
    @Test fun trackEndpointsAndMidpoint() {
        assertEquals(0f, sliderLevel(0f, 300f, 100f), .001f)
        assertEquals(.5f, sliderLevel(177.5f, 300f, 100f), .001f)
        assertEquals(1f, sliderLevel(300f, 300f, 100f), .001f)
    }

    @Test fun lyricsOpensMusic() {
        assertEquals(1, shortcutKind("Lyrics"))
    }
}
