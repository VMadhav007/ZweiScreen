package deck

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeTest {
    @Test fun keepsExistingPreference() {
        assertEquals(AppTheme.Dark, AppTheme.from(emptyMap()))
        assertEquals(AppTheme.Dark, AppTheme.from(mapOf("light" to "false")))
        assertEquals(AppTheme.Dark, AppTheme.from(mapOf("light" to "true")))
    }

    @Test fun explicitChoiceOverridesOldPreference() {
        for (removed in listOf("Light", "Pace", "Luna", "Aura", "Glow", "NothingOS")) assertEquals(AppTheme.Dark, AppTheme.from(mapOf("theme" to removed)))
        for (theme in AppTheme.available) {
            val prefs = mapOf("theme" to theme.name, "light" to "true")
            assertEquals(theme, AppTheme.from(prefs))
        }
    }

    @Test fun previewIconsAreCompleteAndDistinct() {
        val sets = listOf(AppTheme.Glow, AppTheme.Pace, AppTheme.Aura, AppTheme.Block).map { it.glyphs() }
        assertEquals(4, sets.distinct().size)
        for (set in sets) {
            assertEquals(28, set.size)
            assertEquals(cutPaths.keys, set.keys)
            assertEquals(emptySet<String>(), patterns.keys - set.keys - utilityPaths.keys)
        }
        for (key in cutPaths.keys) assertEquals(key, 4, sets.map { it.getValue(key) }.distinct().size)
    }

    @Test fun validateIconData() {
        for (rows in blockPaths.values) require(rows.matches(Regex("[0-9a-f]{14}")))
        for (set in listOf(lunaPaths, pacePaths, auraPaths, lightPaths, cutPaths, utilityPaths)) {
            for ((key, data) in set) {
                val nodes = androidx.compose.ui.graphics.vector.PathParser().parsePathString(data).toNodes()
                require(nodes.isNotEmpty()) { key }
            }
        }
    }
}
