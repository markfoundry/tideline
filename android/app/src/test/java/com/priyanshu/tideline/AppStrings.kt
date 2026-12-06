package com.priyanshu.tideline

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The words in the strings files of this build (main plus the flavour's own), for JVM tests, which have no Android
 * resources. Looks a string up by the name of its R.string field, so a test can check what the user will actually read.
 */
object AppStrings {
    /** Gradle runs unit tests from the module folder (android/app). */
    private val files = listOf("main", BuildConfig.FLAVOR).flatMap { set ->
        File("src/$set/res/values").listFiles { file -> file.extension == "xml" }.orEmpty().toList()
    }

    val byName: Map<String, String> by lazy {
        files.flatMap { file ->
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
            (0 until nodes.length).map { i ->
                val node = nodes.item(i)
                node.attributes.getNamedItem("name").nodeValue to node.textContent.replace("\\'", "'").replace("\\\"", "\"")
            }
        }.toMap()
    }

    private val names: Map<Int, String> by lazy {
        R.string::class.java.fields.associate { it.getInt(null) to it.name }
    }

    fun text(id: Int): String = byName.getValue(names.getValue(id))
}
