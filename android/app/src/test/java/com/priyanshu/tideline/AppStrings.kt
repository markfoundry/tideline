package com.priyanshu.tideline

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The words in res/values/strings.xml, for JVM tests (which have no Android resources). Looks a string up by the
 * name of its R.string field, so a test can check what the user will actually read.
 */
object AppStrings {
    /** Gradle runs unit tests from the module folder (android/app). */
    private val file = File("src/main/res/values/strings.xml")

    val byName: Map<String, String> by lazy {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        (0 until nodes.length).associate { i ->
            val node = nodes.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent.replace("\\'", "'").replace("\\\"", "\"")
        }
    }

    private val names: Map<Int, String> by lazy {
        R.string::class.java.fields.associate { it.getInt(null) to it.name }
    }

    fun text(id: Int): String = byName.getValue(names.getValue(id))
}
