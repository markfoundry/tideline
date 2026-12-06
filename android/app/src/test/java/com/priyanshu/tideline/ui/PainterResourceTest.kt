package com.priyanshu.tideline.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Compose's painterResource loads only vector drawables and picture files. Given a shape, selector or layer-list it
 * throws when the screen is drawn, which no build step notices: the home screen crashed that way whenever a song had
 * no cover. Icons also reach painterResource through parameters, so the rule is on every drawable the Compose
 * screens name. The widget package is exempt: Glance's ImageProvider goes through RemoteViews, which takes any drawable.
 */
class PainterResourceTest {
    private val composeSources = File("src").walkTopDown()
        .filter { it.extension == "kt" && it.path.split(File.separatorChar).none { part -> part.startsWith("test") || part == "widget" } }
        .toList()

    /** Drawable name to the root element of its XML file. Picture files (png, webp, jpg) are not listed. */
    private val xmlRoots: Map<String, String> = File("src").walkTopDown()
        .filter { it.extension == "xml" && it.parentFile.name.startsWith("drawable") }
        .associate { file -> file.nameWithoutExtension to Regex("""<([A-Za-z][\w.-]*)""").find(file.readText().substringAfter("?>"))!!.groupValues[1] }

    @Test
    fun theComposeScreensNameOnlyVectorsOrPictures() {
        val used = composeSources.flatMap { file ->
            Regex("""R\.drawable\.(\w+)""").findAll(file.readText()).map { file.name to it.groupValues[1] }
        }.distinct()
        assertTrue("the scan found no drawable in the screens, so it proves nothing", used.size > 5)
        val wrong = used.filter { (_, name) -> xmlRoots[name]?.let { it != "vector" && it != "animated-vector" } ?: false }
            .map { (file, name) -> "$file: $name is a <${xmlRoots[name]}>" }
        assertEquals("painterResource cannot draw these; draw them in Compose instead", emptyList<String>(), wrong)
    }

    @Test
    fun painterResourceIsNotUsedInTheWidgetPackageWhereTheRuleIsNotChecked() {
        val inWidget = File("src").walkTopDown()
            .filter { it.extension == "kt" && it.path.split(File.separatorChar).contains("widget") && "painterResource(" in it.readText() }
            .map { it.name }.toList()
        assertEquals(emptyList<String>(), inWidget)
    }
}
