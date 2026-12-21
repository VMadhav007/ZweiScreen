package deck

import android.content.pm.ActivityInfo
import org.junit.Assert.*
import org.junit.Test

class OrientationTest {
    @Test fun oppositeLandscapeSides() {
        for (angle in 60..120)
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE, landscapeSide(angle))
        for (angle in 240..300)
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, landscapeSide(angle))
    }

    @Test fun noChangeWhileUprightFlatOrBetweenSides() {
        for (angle in -1..359)
            if (angle !in 60..120 && angle !in 240..300) assertNull(landscapeSide(angle))
    }
}
