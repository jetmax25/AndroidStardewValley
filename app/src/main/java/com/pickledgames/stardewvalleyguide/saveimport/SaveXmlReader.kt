package com.pickledgames.stardewvalleyguide.saveimport

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.io.SequenceInputStream
import java.io.StringReader
import java.nio.charset.Charset
import javax.xml.parsers.SAXParserFactory

/**
 * Receives every element of the one streaming pass (iOS `SaveXMLEventSink`, `SaveProgressCollector.swift` 4-8), so
 * the progress sections (ASV-488) ride the header read. [didStart] and [didEnd] get the element stack as local names,
 * root first (the reader's own list: valid only during the call, copy it to keep it); the attribute names are as
 * written (with any `xsi:` / `p3:` prefix), as iOS's `attributeDict`.
 *
 * A sink must not throw (iOS's collector never does): the JDK parser wraps a handler's exception in a
 * `SAXException`, Android's passes it through. [SaveXmlReader.read] unwraps a [SaveParseError] either way; any other
 * exception is not a contract.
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
 *
 * Android only, not iOS: a document type declaration is refused ([SaveParseError.MalformedXml]) before any byte
 * reaches the parser ([checkProlog]). Android 10–12 parse with a libexpat that has no entity-expansion limit
 * (CVE-2013-0340, fixed in Expat 2.4.0, Android 13), so an internal-entity bomb would exhaust memory or pin the
 * thread instead of failing; parser features cannot stop it there. A game save (.NET `XmlSerializer`) never has one.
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
         * also receives every element. The caller closes [input]. A document type declaration or a parse error is
         * [SaveParseError.MalformedXml] with its line. An [IOException] while reading is [SaveParseError.NotASaveFolder]
         * (Android only: iOS reads a local copy, so it has no mid-read failure).
         */
        fun read(input: InputStream, wanted: Set<String>, sink: SaveXmlEventSink? = null): Result {
            val reader = SaveXmlReader(wanted, sink)
            try {
                val checked = checkProlog(input)
                newParserFactory().newSAXParser().parse(InputSource(checked), reader)
            } catch (e: SAXException) {
                (e.exception as? SaveParseError)?.let { throw it }
                throw SaveParseError.MalformedXml((e as? SAXParseException)?.lineNumber ?: 0)
            } catch (e: IOException) {
                throw SaveParseError.NotASaveFolder
            }
            return Result(reader.root, reader.values.toMap())
        }

        /** How many leading bytes [checkProlog] reads to find the root element. */
        internal const val PROLOG_LIMIT = 64 * 1024

        /**
         * Reads up to [PROLOG_LIMIT] leading bytes and returns a stream of the whole input. Before the root element
         * only a byte-order mark, whitespace, `<?…?>` and `<!--…-->` may come; anything else (a `<!DOCTYPE`, a
         * prolog longer than the limit, an encoding whose `<` is not followed by a name) is
         * [SaveParseError.MalformedXml], so the check fails closed. A comment ends at its first `--`, which must be
         * followed by `>` (XML's rule, as Expat and Xerces read it); a processing instruction ends at the first `?>`
         * after `<?`. A root element whose name does not start inside the limit is malformed too. An input that ends
         * inside the prolog goes to the parser, which reports it.
         */
        internal fun checkProlog(input: InputStream): InputStream {
            val prefix = ByteArray(PROLOG_LIMIT)
            var size = 0
            while (size < prefix.size) {
                val n = input.read(prefix, size, prefix.size - size)
                if (n < 0) break
                size += n
            }
            val text = String(prefix, 0, size, charsetOf(prefix, size))
            var i = 0
            var line = 1
            fun advanceTo(end: Int) {
                for (k in i until end) if (text[k] == '\n') line++
                i = end
            }
            if (text.startsWith('\uFEFF')) i = 1
            while (true) {
                while (i < text.length && isXmlSpace(text[i])) advanceTo(i + 1)
                if (i >= text.length) break // ends (or the prefix ends) inside the prolog: the parser decides
                val end = when {
                    text.startsWith("<?", i) -> text.indexOf("?>", i + 2).let { if (it < 0) -1 else it + 2 }
                    text.startsWith("<!--", i) -> {
                        // XML: a comment's body has no "--"; the first "--" after the opener must be its "-->".
                        val dashes = text.indexOf("--", i + 4)
                        when {
                            dashes < 0 || dashes + 2 >= text.length -> -1
                            text[dashes + 2] == '>' -> dashes + 3
                            else -> throw SaveParseError.MalformedXml(line)
                        }
                    }
                    text[i] == '<' && i + 1 < text.length && isNameStart(text[i + 1]) -> break
                    else -> throw SaveParseError.MalformedXml(line)
                }
                if (end < 0) {
                    if (size < prefix.size) break // the file ends inside it: the parser decides
                    throw SaveParseError.MalformedXml(line)
                }
                advanceTo(end)
            }
            if (i >= text.length && size == prefix.size) throw SaveParseError.MalformedXml(line)
            return SequenceInputStream(ByteArrayInputStream(prefix, 0, size), input)
        }

        /** A BOM, or XML's autodetection of a BOM-less UTF-16 `<?`; otherwise UTF-8. */
        private fun charsetOf(b: ByteArray, size: Int): Charset {
            fun at(k: Int) = if (k < size) b[k].toInt() and 0xFF else -1
            return when {
                at(0) == 0xFE && at(1) == 0xFF -> Charsets.UTF_16BE
                at(0) == 0xFF && at(1) == 0xFE -> Charsets.UTF_16LE
                at(0) == 0x00 && at(1) == 0x3C && at(2) == 0x00 && at(3) == 0x3F -> Charsets.UTF_16BE
                at(0) == 0x3C && at(1) == 0x00 && at(2) == 0x3F && at(3) == 0x00 -> Charsets.UTF_16LE
                else -> Charsets.UTF_8
            }
        }

        /** XML's `S`: `#x20 | #x9 | #xD | #xA`, nothing wider. */
        private fun isXmlSpace(c: Char): Boolean = c == ' ' || c == '\t' || c == '\r' || c == '\n'

        private fun isNameStart(c: Char): Boolean = c.isLetter() || c == '_' || c == ':'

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
