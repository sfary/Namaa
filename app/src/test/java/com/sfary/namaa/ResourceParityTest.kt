package com.sfary.namaa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every translatable English string has an Arabic translation and vice versa (NFR-06). */
class ResourceParityTest {
    private fun keys(dir: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        File("src/main/res/$dir").listFiles { f -> f.name.startsWith("strings") && f.extension == "xml" }!!.forEach { file ->
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            listOf("string", "plurals", "string-array").forEach { tag ->
                val nodes = doc.getElementsByTagName(tag)
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as org.w3c.dom.Element
                    if (el.getAttribute("translatable") != "false") result[el.getAttribute("name")] = el.textContent
                }
            }
        }
        return result
    }

    @Test fun arabicAndEnglishHaveTheSameKeys() {
        val en = keys("values"); val ar = keys("values-ar")
        assertTrue("No strings found", en.size > 50)
        assertEquals("Missing in Arabic", emptySet<String>(), en.keys - ar.keys)
        assertEquals("Missing in English", emptySet<String>(), ar.keys - en.keys)
    }

    @Test fun formatArgumentsMatchBetweenLanguages() {
        val en = keys("values"); val ar = keys("values-ar")
        val arg = Regex("%(\\d+\\$)?[sdf]")
        en.forEach { (k, v) ->
            val a = ar[k] ?: return@forEach
            assertEquals("Format args differ for $k", arg.findAll(v).map { it.value }.sorted().toList(), arg.findAll(a).map { it.value }.sorted().toList())
        }
    }
}
