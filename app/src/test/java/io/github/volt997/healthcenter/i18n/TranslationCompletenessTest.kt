package io.github.volt997.healthcenter.i18n

import com.google.common.truth.Truth.assertThat
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Test
import org.w3c.dom.Element

/**
 * A translated build is not allowed to fall back silently.
 *
 * Every translatable resource must exist in Polish, and its format placeholders must survive
 * translation — a missing `%2$s` is a runtime formatting crash, not a cosmetic miss.
 */
class TranslationCompletenessTest {
    private val appDir: File = sequenceOf(
        File("src/main"),
        File("app/src/main"),
    ).first { it.exists() }

    private val english = readResources(File(appDir, "res/values/strings.xml"))
    private val polish = readResources(File(appDir, "res/values-pl/strings.xml"))

    @Test
    fun everyTranslatableResourceHasAPolishTranslation() {
        val missing = english.keys - polish.keys

        assertThat(missing).isEmpty()
    }

    @Test
    fun formattingPlaceholdersArePreserved() {
        val mismatched = english.mapNotNull { (name, source) ->
            val translation = polish[name] ?: return@mapNotNull null
            val sourceSlots = source.placeholderSet()
            val translationSlots = translation.placeholderSet()
            if (sourceSlots == translationSlots) null else "$name: $sourceSlots -> $translationSlots"
        }

        assertThat(mismatched).isEmpty()
    }

    private fun readResources(file: File): Map<String, Resource> {
        val document = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(file)
        val nodes = document.documentElement.childNodes
        val resources = linkedMapOf<String, Resource>()

        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as? Element ?: continue
            if (element.getAttribute("translatable") == "false") continue
            val name = element.getAttribute("name")
            when (element.tagName) {
                "string" -> resources[name] = Resource(element.textContent)
                "plurals" -> {
                    val items = element.getElementsByTagName("item")
                    val forms = (0 until items.length).map {
                        (items.item(it) as Element).textContent
                    }
                    resources[name] = Resource(forms.joinToString("\n"))
                }
            }
        }
        return resources
    }

    private data class Resource(val content: String) {
        fun placeholderSet(): Set<String> =
            PLACEHOLDER.findAll(content).map { it.value }.toSet()
    }

    private companion object {
        val PLACEHOLDER = Regex("""%\d+\$[sd]""")
    }
}
