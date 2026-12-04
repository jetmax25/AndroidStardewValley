package com.pickledgames.stardewvalleyguide.saveimport

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException
import org.xml.sax.helpers.DefaultHandler
import java.io.IOException
import java.io.InputStream
import java.io.StringReader
import javax.xml.parsers.SAXParserFactory

/**
 * Receives every element of the one streaming pass (iOS `SaveXMLEventSink`, `SaveProgressCollector.swift` 4-8), so
 * the progress sections (ASV-488) ride the header read. [didStart] and [didEnd] get the element stack as local names,
 * root first (the reader's own list: valid only during the call, copy it to keep it); the attribute names are as
 * written (with any `xsi:` / `p3:` prefix), as iOS's `attributeDict`.
 */
interface SaveXmlEventSink {
    fun didStart(stack: List<String>, attributes: Map<String, String>)

    fun characters(text: String)

    fun didEnd(stack: List<String>)
}

/**
 * One streaming (SAX) pass over a save XML file (iOS `SaveXMLReader.swift` at `034ccf35`). Never builds a DOM: farm
 * files are multi-megabyte. Text is kept only for the element paths asked for, matched on the full path from the
 * root, so a `<name>` or `<year>` nested inside `<locations>` never counts. Element names are compared by local name
 * (any `prefix:` dropped). The PC (`xsi:`) and mobile (`p3:`) prefixes sit on attributes, which the header pass does
 * not read, so both files read alike.
 *
 * The parser is the JDK / Android `SAXParserFactory`, namespace-unaware (iOS `shouldProcessNamespaces = false`), with
 * external entities and DTDs never fetched (iOS `shouldResolveExternalEntities = false`).
 */
class SaveXmlReader private constructor(
    private val wanted: Set<String>,
    private val sink: SaveXmlEventSink?,
) : DefaultHandler() {
    /** The root element's local name and the first trimmed text of each wanted path (`SaveGame/player/name`). */
    data class Result(val root: String?, val values: Map<String, String>)

    private val stack = ArrayList<String>()
    private val buffer = StringBuilder()
    private var capturing = false
    private var root: String? = null
    private val values = HashMap<String, String>()

    override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
        val name = localName(qName)
        if (root == null) root = name
        stack.add(name)
        if (sink != null) {
            val map = LinkedHashMap<String, String>(attributes.length)
            for (i in 0 until attributes.length) map[attributes.getQName(i)] = attributes.getValue(i)
            sink.didStart(stack, map)
        }
        val path = stack.joinToString("/")
        capturing = path in wanted && path !in values
        buffer.setLength(0)
    }

    override fun characters(ch: CharArray, start: Int, length: Int) {
        if (capturing) buffer.appendRange(ch, start, start + length)
        sink?.characters(String(ch, start, length))
    }

    override fun endElement(uri: String?, localName: String?, qName: String?) {
        if (capturing) {
            values[stack.joinToString("/")] = buffer.toString().trim()
            capturing = false
        }
        sink?.didEnd(stack)
        stack.removeAt(stack.lastIndex)
    }

    /** Never fetch an external entity or DTD: it reads as empty. */
    override fun resolveEntity(publicId: String?, systemId: String?): InputSource = InputSource(StringReader(""))

    companion object {
        /**
         * Reads [input] to the end and returns the root and the first text of each [wanted] path; [sink], when given,
         * also receives every element. The caller closes [input]. A parse error is [SaveParseError.MalformedXml] with
         * the parser's line; a read failure is [SaveParseError.NotASaveFolder] (iOS: an unreadable file).
         */
        fun read(input: InputStream, wanted: Set<String>, sink: SaveXmlEventSink? = null): Result {
            val reader = SaveXmlReader(wanted, sink)
            try {
                newParserFactory().newSAXParser().parse(InputSource(input), reader)
            } catch (e: SAXParseException) {
                throw SaveParseError.MalformedXml(e.lineNumber)
            } catch (e: SAXException) {
                throw SaveParseError.MalformedXml(0)
            } catch (e: IOException) {
                throw SaveParseError.NotASaveFolder
            }
            return Result(reader.root, reader.values.toMap())
        }

        /** The part after the last `:` (`p3:type` and `xsi:type` are both `type`). */
        fun localName(name: String): String = name.substringAfterLast(':')

        private fun newParserFactory(): SAXParserFactory =
            SAXParserFactory.newInstance().apply {
                isNamespaceAware = false
                isValidating = false
                // Not every parser knows every feature (Android's Expat-backed one knows few); resolveEntity covers
                // the rest.
                for (feature in listOf(
                    "http://xml.org/sax/features/external-general-entities",
                    "http://xml.org/sax/features/external-parameter-entities",
                    "http://apache.org/xml/features/nonvalidating/load-external-dtd",
                )) {
                    runCatching { setFeature(feature, false) }
                }
            }
    }
}
