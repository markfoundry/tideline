package com.priyanshu.tideline.widget

import com.priyanshu.tideline.AppStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards what TalkBack can say. A Glance widget cannot be inspected in a JVM test, so this reads the sources: every
 * tappable widget element must go through `tap(action, label)`, which cannot be called without a label, and no
 * screen may draw English words that are not in strings.xml.
 */
class WidgetAccessibilityTest {
    /** Gradle runs unit tests from the module folder (android/app). */
    private val sources = File("src").walkTopDown()
        .filter { it.extension == "kt" && it.path.split(File.separatorChar).none { part -> part.startsWith("test") || part.startsWith("debug") || part.endsWith("Debug") } }
        .toList()

    private fun code(file: File): List<String> =
        file.readLines().filterNot { it.trim().startsWith("import ") || it.trim().startsWith("//") || it.trim().startsWith("*") || it.trim().startsWith("/*") }

    @Test fun thereAreSourcesToCheck() {
        assertTrue(sources.any { it.name == "WidgetContent.kt" })
        assertTrue(sources.any { it.name == "WidgetCard.kt" })
    }

    @Test fun everyTappableWidgetElementHasALabel() {
        val widget = sources.filter { "${File.separatorChar}widget${File.separatorChar}" in it.path }
        val raw = widget.flatMap { file -> code(file).filter { "clickable(" in it }.map { "${file.name}: ${it.trim()}" } }
        assertEquals(
            "clickable() may only be used inside tap(action, label), so a widget button cannot be added without a TalkBack label",
            listOf("WidgetContent.kt: clickable(action).semantics { contentDescription = label }"),
            raw,
        )
    }

    @Test fun widgetImagesThatAreButtonsAreNotLeftToSpeakForThemselves() {
        // The label sits on the tappable box, so the glyph inside must stay silent or TalkBack reads two things.
        val glyph = code(sources.first { it.name == "WidgetContent.kt" }).first { "Image(ImageProvider(icon)" in it }
        assertTrue(glyph, "Image(ImageProvider(icon), null," in glyph)
    }

    @Test fun theLabelsSayWhatTheButtonDoes() {
        val expected = mapOf(
            "a11y_play" to "Play", "a11y_pause" to "Pause", "a11y_previous" to "Previous track", "a11y_next" to "Next track",
            "a11y_lyrics_turn_on" to "Turn lyrics on", "a11y_lyrics_turn_off" to "Turn lyrics off",
            "a11y_close_floating_lyrics" to "Close floating lyrics",
        )
        for ((name, text) in expected) assertEquals(name, text, AppStrings.byName[name])
        assertTrue(AppStrings.byName.getValue("a11y_widget_playing_with_lyric").contains("%3\$s"))
    }

    @Test fun noScreenDrawsWordsThatAreNotInStringsXml() {
        // Text("Some words", ...) or a title = "Some words" argument. Symbols such as the note are fine.
        val literal = Regex("""(Text|BasicText|PillButton|ActionRow|SwitchRow|SettingsGroup|CardLabel)\(\s*"[^"]*[A-Za-z]{2,}|contentDescription = "|onClickLabel = "|\b(title|summary|label|caption|description) = "[^"]*[A-Za-z]{2,}""")
        val found = sources.flatMap { file -> code(file).filter { literal.containsMatchIn(it) && "label = \"lyric" !in it && "label = \"line" !in it }.map { "${file.name}: ${it.trim()}" } }
        assertEquals("hard-coded user-visible text", emptyList<String>(), found)
    }
}
