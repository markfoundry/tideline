package com.priyanshu.tideline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The privacy policy says nothing Tideline stores goes into a backup or onto a new phone. allowBackup="false" does
 * not cover device-to-device transfer on every phone, so the two rule files must exclude every storage area and the
 * manifest must point at them.
 */
class BackupRulesTest {
    private val domains = setOf("root", "file", "database", "sharedpref", "external")

    private fun root(path: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path)).documentElement

    /** The excluded domains inside [parent], and a check that nothing is included. */
    private fun excluded(parent: Element): Set<String> {
        assertEquals("nothing may be included", 0, parent.getElementsByTagName("include").length)
        val nodes = parent.getElementsByTagName("exclude")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .onEach { assertEquals("the whole area, not one path", ".", it.getAttribute("path")) }
            .map { it.getAttribute("domain") }.toSet()
    }

    @Test fun cloudBackupAndDeviceTransferExcludeEveryStorageArea() {
        val rules = root("src/main/res/xml/data_extraction_rules.xml")
        for (section in listOf("cloud-backup", "device-transfer")) {
            val nodes = rules.getElementsByTagName(section)
            assertEquals("one <$section> section", 1, nodes.length)
            assertEquals(section, domains, excluded(nodes.item(0) as Element))
        }
    }

    @Test fun theRulesForOlderAndroidExcludeEveryStorageAreaToo() {
        assertEquals(domains, excluded(root("src/main/res/xml/backup_rules.xml")))
    }

    @Test fun theManifestTurnsBackupOffAndPointsAtBothRuleFiles() {
        val app = root("src/main/AndroidManifest.xml").getElementsByTagName("application").item(0) as Element
        assertEquals("false", app.getAttribute("android:allowBackup"))
        assertEquals("@xml/data_extraction_rules", app.getAttribute("android:dataExtractionRules"))
        assertEquals("@xml/backup_rules", app.getAttribute("android:fullBackupContent"))
        assertTrue(File("src/main/res/xml/data_extraction_rules.xml").isFile)
    }
}
