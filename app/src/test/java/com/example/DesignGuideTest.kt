package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.VdaaDarkPalette
import com.example.ui.theme.VdaaLightPalette
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keeps DESIGN.md, the instructions for AI tools and the code in step with each other. */
class DesignGuideTest {
    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "DESIGN.md").exists() }
    private val ui = File(root, "app/src/main/java/com/example/ui")
    private val guide = File(root, "DESIGN.md").readText()

    /** How often old-style code is still used in screens. Lower a number when you clean up. Never raise one. */
    private val oldStyleLimits = mapOf(
        "OutlinedButton(" to 27,
        "BorderStroke(" to 94,
        "Color(0x" to 69,
        "fontSize =" to 24
    )

    @Test
    fun `screens do not add colours, sizes or outlines of their own`() {
        val code = listOf("screens", "components")
            .flatMap { File(ui, it).walkTopDown().filter { file -> file.extension == "kt" } }
            .joinToString("\n") { it.readText() }
        oldStyleLimits.forEach { (pattern, limit) ->
            val found = code.split(pattern).size - 1
            assertTrue("\"$pattern\" is used $found times, the limit is $limit. Use the parts in DESIGN.md.", found <= limit)
        }
    }

    @Test
    fun `every part and token named in the guide exists`() {
        val code = ui.walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        val names = Regex("`((?:Vdaa|Settings|Person|Avatar)[A-Za-z]+)").findAll(guide).map { it.groupValues[1] }.toSet()
        val missing = names.filterNot { Regex("(fun|val|object) $it\\b").containsMatchIn(code) || File(ui, "components/$it.kt").exists() }
        assertEquals("Named in DESIGN.md but not in the code", emptyList<String>(), missing)
    }

    @Test
    fun `colour values in the guide match the theme`() {
        val dark = VdaaDarkPalette
        val light = VdaaLightPalette
        val expected = mapOf(
            "VdaaMidnight" to (dark.midnight to light.midnight),
            "VdaaSurface" to (dark.surface to light.surface),
            "VdaaSurfaceElevated" to (dark.surfaceElevated to light.surfaceElevated),
            "VdaaSurfaceHighest" to (dark.surfaceHighest to light.surfaceHighest),
            "VdaaAccent" to (dark.accent to light.accent),
            "VdaaGreen" to (dark.green to light.green),
            "VdaaGold" to (dark.gold to light.gold),
            "VdaaError" to (dark.error to light.error),
            "VdaaTextPrimary" to (dark.textPrimary to light.textPrimary),
            "VdaaTextSecondary" to (dark.textSecondary to light.textSecondary)
        )
        expected.forEach { (name, colours) ->
            assertTrue("$name in DESIGN.md is out of date", "| `$name` | `${colours.first.hex()}` | `${colours.second.hex()}` |" in guide)
        }
    }

    @Test
    fun `AI tools are sent to the guide`() {
        assertTrue("DESIGN.md" in File(root, "AGENTS.md").readText())
        assertTrue("@AGENTS.md" in File(root, "CLAUDE.md").readText())
    }

    private fun Color.hex(): String = "#%06X".format(toArgb() and 0xFFFFFF)
}
