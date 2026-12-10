package com.pickledgames.stardewvalleyguide.saveimport

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.Locator
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.io.SequenceInputStream
import java.io.StringReader
import java.nio.charset.Charset
import java.util.concurrent.atomic.AtomicInteger
import javax.xml.parsers.SAXParserFactory

/**
 * The attributes of the element a sink is told about, read on demand and only during [SaveXmlEventSink.didStart].
 *
 * Android only: Android's Expat wrapper interns every attribute name fetched (`Attributes.getQName`) as one JNI global
 * reference, and ART's table holds 51,200, past which the process aborts. So the reader fetches attribute names only
 * here, and refuses ([SaveParseError.MalformedXml]) once the names fetched in one read hold more than
 * [SaveXmlReader.MAX_ATTRIBUTES] distinct names: the bound is **per document read**, counted over a set of the distinct
 * names fetched, so one read interns at most `MAX_ATTRIBUTES + 1` attribute names however many elements it asks
 * about. A game save asks about few: the collector reads only `type` on `SaveGame/locations/GameLocation`, whose
 * attributes are `xsi:type` (PC) or `xmlns:p3` and `p3:type` (mobile), the same names on every location.
 *
 * One object serves every element of a read: a call outside [SaveXmlEventSink.didStart] (in
 * [SaveXmlEventSink.characters], [SaveXmlEventSink.didEnd], or after the read) returns null. Never keep it past
 * `didStart`.
 */
interface SaveXmlAttributes {
    /** The value of the first attribute, in document order, whose local name (any `prefix:` dropped) is [localName]. */
    fun value(localName: String): String?
}

/**
 * Receives every element of the one streaming pass (iOS `SaveXMLEventSink`, `SaveProgressCollector.swift` 4-8), so
 * the progress sections (ASV-488) ride the header read. [didStart] and [didEnd] get the element stack as local names,
 * root first (the reader's own list: valid only during the call, copy it to keep it). [didStart]'s attributes are read
 * on demand ([SaveXmlAttributes]), never copied: iOS hands over `attributeDict`, Android reads only what a sink asks
 * for (review of #267: every attribute name fetched is interned on Android).
 *
 * A sink throws nothing but a [SaveParseError] (iOS's collector never throws; Android's refuses a read past
 * [SaveProgressCollector.MAX_KEPT_ENTRIES] with [SaveParseError.TooLarge]): the JDK parser wraps a handler's exception
 * in a `SAXException`, Android's passes it through. [SaveXmlReader.read] unwraps a [SaveParseError] either way; any
 * other exception is not a contract.
 */
interface SaveXmlEventSink {
    fun didStart(stack: List<String>, attributes: SaveXmlAttributes)

    fun characters(text: String)

    fun didEnd(stack: List<String>)
}

/**
 * One streaming (SAX) pass over a save XML file (iOS `SaveXMLReader.swift` at `034ccf35`). Never builds a DOM: farm
 * files are multi-megabyte. Text is kept only for the element paths asked for, matched on the full path from the
 * root, so a `<name>` or `<year>` nested inside `<locations>` never counts. Element names are compared by local name
 * (any `prefix:` dropped). The PC (`xsi:`) and mobile (`p3:`) prefixes sit on attributes, which the header pass does
 * not read (with no sink, no attribute name is fetched at all), so both files read alike.
 *
 * The parser is the JDK / Android `SAXParserFactory`, namespace-unaware (iOS `shouldProcessNamespaces = false`), with
 * external entities and DTDs never fetched (iOS `shouldResolveExternalEntities = false`).
 *
 * Android only, not iOS: a document type declaration is refused ([SaveParseError.MalformedXml]) before any byte
 * reaches the parser ([checkProlog]). Android 10–12 parse with a libexpat that has no entity-expansion limit
 * (CVE-2013-0340, fixed in Expat 2.4.0, Android 13), so an internal-entity bomb would exhaust memory or pin the
 * thread instead of failing; parser features cannot stop it there. A game save (.NET `XmlSerializer`) never has one.
 * The prolog must also be ASCII, because that Expat misreads some malformed UTF-8 in names (CVE-2022-25235).
 *
 * Android only, not iOS (ASV-498): Android's Expat wrapper interns every distinct element name and
 * processing-instruction target as a JNI global reference, so one read may hold at most [MAX_ELEMENT_NAMES] distinct
 * names of the two kinds together; one more is [SaveParseError.MalformedXml].
 *
 * Android only, not iOS (ASV-548): what the parser reads after [checkProlog] passes through [BoundedSaveStream], which
 * refuses a file past [MAX_FARM_BYTES] ([SaveParseError.TooLarge]) and a token longer than [MAX_TOKEN_UNITS]
 * ([SaveParseError.MalformedXml]). Android's Expat before 2.6.0 re-parses an unfinished token from its start on every
 * buffer fill (CVE-2023-52425), so a multi-megabyte attribute value, comment, CDATA section, processing instruction or
 * character or entity reference in text (`&#` and 4 MB of leading zeros is well-formed) costs time quadratic in its
 * length; the prolog guard covers only the prolog. The `external/expat` version of each
 * release from `minSdk` 29 up, read from AOSP's `METADATA` (its `version` field) at the release's first tag:
 * - Android 10, `R_2_2_6`:
 *   `https://android.googlesource.com/platform/external/expat/+/refs/tags/android-10.0.0_r1/METADATA`
 * - Android 11, `R_2_2_9`:
 *   `https://android.googlesource.com/platform/external/expat/+/refs/tags/android-11.0.0_r1/METADATA`
 * - Android 12, `R_2_3_0`:
 *   `https://android.googlesource.com/platform/external/expat/+/refs/tags/android-12.0.0_r1/METADATA`
 * - Android 13, `R_2_4_6`:
 *   `https://android.googlesource.com/platform/external/expat/+/refs/tags/android-13.0.0_r1/METADATA`
 * - Android 14, `R_2_5_0`:
 *   `https://android.googlesource.com/platform/external/expat/+/refs/tags/android-14.0.0_r1/METADATA`
 * - Android 15, `R_2_6_2` (fixed):
 *   `https://android.googlesource.com/platform/external/expat/+/refs/tags/android-15.0.0_r1/METADATA`
 * - Android 16, `R_2_6_4` (fixed):
 *   `https://android.googlesource.com/platform/external/expat/+/refs/tags/android-16.0.0_r1/METADATA`
 *
 * So Android 10 to 14 (API 29 to 34) parse with an Expat older than 2.6.0 as tagged (a later security patch may have
 * moved a device; the bound does not rely on either). Every tag has a `METADATA`, so no `README.version` was needed.
 * The token bound caps the quadratic case for every token kind [BoundedSaveStream] scans (markup, and references in
 * text): such a token is refused at [MAX_TOKEN_UNITS], whose re-parse cost is small. Plain character data between
 * tags is reported by Expat in pieces as it arrives, not held as one token, so it is not bounded
 * (`SaveReaderLimitsTest.aMultiMegabyteTextNode_readsInLinearTime`). A token kind Expat holds whole that the scanner
 * does not know would not be bounded: the scanner covers every kind XML 1.0 allows after the prolog (tags, comments,
 * CDATA, PIs, references).
 *
 * The constructor is internal only so a test can drive [startElement] with its own attributes; callers use [read].
 */
class SaveXmlReader internal constructor(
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

    /**
     * No wanted path is deeper than this, so a deeper element is never joined into a path: deep nesting stays linear.
     */
    private val maxDepth = wanted.maxOfOrNull { path -> path.count { it == '/' } + 1 } ?: 0

    private var locator: Locator? = null

    /** The parser's locator, for a test of [releaseParsers]: null once the read has ended. */
    internal val documentLocator: Locator? get() = locator

    /** The element's attributes while a sink's [SaveXmlEventSink.didStart] runs. */
    private var current: Attributes? = null

    /**
     * The distinct names Android interns in this read's one intern table: element names as written and
     * processing-instruction targets (at most [MAX_ELEMENT_NAMES] together; one more is refused).
     */
    private val internedNames = HashSet<String>()

    /** The distinct attribute names fetched in this read (at most [MAX_ATTRIBUTES]; one more is refused). */
    private val fetchedNames = HashSet<String>()

    private val onDemand = object : SaveXmlAttributes {
        override fun value(localName: String): String? {
            val attributes = current ?: return null
            for (i in 0 until attributes.length) {
                val qName = attributes.getQName(i)
                if (fetchedNames.add(qName) && fetchedNames.size > MAX_ATTRIBUTES) refuse()
                if (localName(qName) == localName) return attributes.getValue(i)
            }
            return null
        }
    }

    override fun setDocumentLocator(locator: Locator?) {
        this.locator = locator
    }

    override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
        if (qName.length > MAX_NAME_LENGTH) refuse()
        // The name as written: Android has interned it by now, and once this throws it interns no more for the read.
        countInterned(qName)
        // A count, not a name: on Android each attribute name fetched is interned as a JNI global reference, so no
        // attribute name is fetched here; only a sink's SaveXmlAttributes.value fetches them.
        if (attributes.length > MAX_ATTRIBUTES) refuse()
        val name = localName(qName)
        if (root == null) root = name
        stack.add(name)
        if (sink != null) {
            current = attributes
            try {
                sink.didStart(stack, onDemand)
            } finally {
                current = null
            }
        }
        capturing = stack.size <= maxDepth && stack.joinToString("/").let { it in wanted && it !in values }
        buffer.setLength(0)
    }

    /**
     * A processing instruction anywhere (prolog or body) is allowed, but Android interns its [target] in the same table
     * as element names (`ExpatParser.cpp`'s `processingInstruction`), so the target counts against the same bound.
     */
    override fun processingInstruction(target: String, data: String?) {
        countInterned(target)
    }

    /** Counts [name] into the read's interned names; past [MAX_ELEMENT_NAMES] distinct names, refuses. */
    private fun countInterned(name: String) {
        if (internedNames.add(name) && internedNames.size > MAX_ELEMENT_NAMES) refuse()
    }

    override fun characters(ch: CharArray, start: Int, length: Int) {
        if (capturing) buffer.appendRange(ch, start, start + length)
        sink?.characters(String(ch, start, length))
    }

    override fun endElement(uri: String?, localName: String?, qName: String?) {
        if (capturing) {
            values[stack.joinToString("/")] = SwiftText.trim(buffer.toString())
            capturing = false
        }
        sink?.didEnd(stack)
        stack.removeAt(stack.lastIndex)
    }

    /** [SaveParseError.MalformedXml] at the current line, wrapped so both parsers hand it to [read] alike. */
    private fun refuse(): Nothing = throw SAXException(SaveParseError.MalformedXml(locator?.lineNumber ?: 0))

    /** Never fetch an external entity or DTD: it reads as empty. */
    override fun resolveEntity(publicId: String?, systemId: String?): InputSource = InputSource(StringReader(""))

    companion object {
        /**
         * Reads [input] to the end and returns the root and the first text of each [wanted] path; [sink], when given,
         * also receives every element. The caller closes [input]. A document type declaration or a parse error is
         * [SaveParseError.MalformedXml] with its line. A file past [MAX_FARM_BYTES], or a read keeping more than
         * [SaveProgressCollector.MAX_KEPT_ENTRIES] entries, is [SaveParseError.TooLarge]; a token past
         * [MAX_TOKEN_UNITS] is [SaveParseError.MalformedXml]. Any other [IOException] while reading is
         * [SaveParseError.NotASaveFolder] (Android only: iOS reads a local copy, so it has no mid-read failure).
         *
         * May block for a full collection plus finalizers when the names interned since the last release pass
         * [RELEASE_AFTER_NAMES] (about 30 to 40 ms measured in `app_process` on an API 35 emulator, with a tiny heap; a
         * real app, with a larger heap, pays more): never call it on the main thread or while holding a lock.
         *
         * The release covers finished reads only: a read still running holds its parser's references (up to 8,259)
         * until it ends, and cannot be cancelled mid-parse. On the emulator 6 concurrent 8 MB reads at the bound read
         * and 7 aborted. So a caller keeps at most 2 reads running at once (for example a `Mutex` or a `Semaphore`, or
         * `limitedParallelism`, around `SaveImportReader.read`): a superseded read keeps its references until it ends.
         * Worst case: 8,192 unreleased + N running x 8,259 + the app's own references (N = 3: 32,969; N = 4: 41,228,
         * which fits only if the app holds under about 9,900).
         */
        fun read(input: InputStream, wanted: Set<String>, sink: SaveXmlEventSink? = null): Result {
            val reader = SaveXmlReader(wanted, sink)
            try {
                parse(input, reader)
            } finally {
                // The parser lived only in parse, but Android's locator is an inner class of it: drop it, or the
                // collection cannot finalize this read's own parser.
                reader.locator = null
                val interned = reader.internedNames.size + reader.fetchedNames.size + 1
                if (internedSinceRelease.addAndGet(interned) > RELEASE_AFTER_NAMES) {
                    // set(0), not a subtraction: a count added between two passing reads' set(0) belongs to a parse
                    // that has finished, so the second read's collection frees it; subtracting under that race could
                    // drive the count negative and delay a release.
                    internedSinceRelease.set(0)
                    releaseParsers(reader)
                }
            }
            return Result(reader.root, reader.values.toMap())
        }

        private fun parse(input: InputStream, reader: SaveXmlReader) {
            try {
                val (checked, charset) = prolog(input)
                newParserFactory().newSAXParser().parse(InputSource(BoundedSaveStream(checked, charset)), reader)
            } catch (e: SAXException) {
                (e.exception as? SaveParseError)?.let { throw it }
                (e.exception as? BoundedSaveStream.Refusal)?.let { throw it.error }
                throw SaveParseError.MalformedXml((e as? SAXParseException)?.lineNumber ?: 0)
            } catch (e: IOException) {
                (e as? BoundedSaveStream.Refusal)?.let { throw it.error }
                throw SaveParseError.NotASaveFolder
            }
        }

        /**
         * Once the global references interned by reads since the last release (element names, PI targets and fetched
         * attribute names, plus each parser's text buffer) pass this many, the read that passes it asks for unreachable
         * parsers to be finalized when it ends, read or refused ([releaseParsers]), and the count starts again. Android
         * only, not iOS (ASV-498, reviews of #278). Android's Expat wrapper releases its interned names only when GC
         * finalizes the parser, and a read that makes little garbage triggers no collection: on an API 35 emulator the
         * seventh read in a row of a small file with 8,180 PI targets, or 8,180 element names nested deeper than any
         * wanted path, aborted the process, and so did the 25th of 2,048 nested names (a per-read trigger at 2,048
         * never fired for it). Counting across reads (process-wide) closes both.
         *
         * Equal to [MAX_ELEMENT_NAMES], so a single read at the bound triggers a release itself, and at most this many
         * plus one read's 8,259 (about 16,500, a third of ART's 51,200) are unreleased at any time, plus any read still
         * running on another thread (see [read]: callers keep at most 2 running). An unmodded save rarely pays: an
         * import reads the farm file (a real 1.6 one interns about 810) and `SaveGameInfo` (about 335), so one
         * collection every 7 imports or so.
         */
        internal const val RELEASE_AFTER_NAMES = 8192

        /** Global references interned by reads since the last release (process-wide; reads may run on any thread). */
        internal val internedSinceRelease = AtomicInteger()

        /**
         * Collects and runs finalizers, so unreachable parsers release their interned names; a test may swap it (it
         * gets the read whose end triggered it).
         */
        internal var releaseParsers: (SaveXmlReader) -> Unit = {
            Runtime.getRuntime().gc()
            System.runFinalization()
        }

        /**
         * The longest element name (as written, prefix included) a save may have; a longer one is
         * [SaveParseError.MalformedXml]. Android only, not iOS (ASV-488 review of #267): every per-element path join
         * (here and in [SaveProgressCollector]) costs the length of the names it joins, so one long-named element with
         * many children made a read quadratic, and Android's Expat has no name limit (the JDK parser refuses names
         * over 1000 characters itself). The longest name in the fixtures is 22 characters (`specificMonstersKilled`);
         * the game's `XmlSerializer` names are its C# member and type names, far shorter than this. Attribute names
         * are not checked: none is joined, only [SaveXmlAttributes] fetches any, and the reader keeps at most
         * `MAX_ATTRIBUTES + 1` fetched names for the read.
         */
        const val MAX_NAME_LENGTH = 256

        /**
         * The most distinct names one read may intern: element names (as written, prefix included) and
         * processing-instruction targets, counted together; one more is [SaveParseError.MalformedXml]. Android only,
         * not iOS (ASV-498). Android's Expat wrapper (`org.apache.harmony.xml.ExpatParser`) interns each distinct element
         * name and PI target as one JNI global reference, in one per-parser table, before it calls [startElement] or
         * [processingInstruction]; ART's table holds 51,200 and an overflow aborts the process (SIGABRT), which JVM
         * tests cannot see. The wrapper's intern table has 128 buckets, searched one by one, so a read costs up to
         * elements x distinct names: without a bound, quadratic.
         *
         * - Floor (counted, review of #278): two real saves (public repo `crackheadakira/SVCB`, `test_data/`) hold 808
         *   distinct element names (1.6.15 farm file, 7.8 MB) and 981 (1.5.6, 15 MB), 1,070 together; their
         *   `SaveGameInfo` files 334 and 459; no PI past the XML declaration. `XmlSerializer` element names are member
         *   and declared type names; dictionary keys, `xsi:type` subclass names, list items and farmhands are values,
         *   so nothing that grows with play becomes a name. A heavily modded save is estimated under 3,000. This bound
         *   is 8 to 10 times a real save.
         * - Ceiling: the references are released only when GC finalizes the parser, so several reads can be live at
         *   once. A read holds at most `MAX_ELEMENT_NAMES + 1` element names and PI targets, `MAX_ATTRIBUTES + 1`
         *   attribute names and one text-buffer reference (8,259): three unfinalized parsers at the bound fit with
         *   about 26,000 entries to spare, six only if the app holds under about 1,600 of its own. An import reads
         *   twice (the farm file with its snapshot, then `SaveGameInfo`), so the danger is reads piling up across
         *   imports:
         *   once the references interned since the last release pass [RELEASE_AFTER_NAMES], the read asks for
         *   unreachable parsers to be finalized, and they do not pile up.
         * - Cost (ASV-498's emulator table, API 35): the worst shape is the shortest names sharing one intern bucket;
         *   an 8 MB file cycling through this many of them reads in 3.2 to about 4.7 s (256-character names with one
         *   hash: 2.2 to 2.7 s), 13 to 18 times an honest-shaped 8 MB read (0.20 to 0.29 s), inside the ticket's
         *   budget of 20 times with a margin of about 1.1 to 1.5. The honest file has about twice a real save's element
         *   density. Past the bound's names a read's cost grows linearly with the file; a file of all-distinct
         *   colliding names is refused in about 1 s at any size.
         */
        const val MAX_ELEMENT_NAMES = 8192

        /**
         * Two Android-only bounds on attributes (review of #267), both refused as [SaveParseError.MalformedXml]:
         * - one element with more than this many attributes, checked from the count alone (no name is fetched);
         * - one read whose [SaveXmlAttributes] fetches have met more than this many distinct attribute names.
         *
         * Android's Expat wrapper interns every attribute name fetched with `getQName` as one JNI global reference, and
         * ART's table holds 51,200: past it the process aborts (SIGABRT), which the JVM tests cannot see. With no sink
         * no name is fetched; with the collector only a `GameLocation`'s are, until its `type`. The most attributes on
         * one element in the fixtures is 2 (`xmlns:xsi` and `xmlns:xsd` on the root; `xmlns:p3` and `p3:type` on a
         * mobile `GameLocation`; `xsi:type` on a PC one); the game writes at most those and `xsi:nil`.
         */
        const val MAX_ATTRIBUTES = 64

        /**
         * The most bytes a save file may have; one more is [SaveParseError.TooLarge]. Android only, not iOS
         * (ASV-548, BACKLOG 14.1.1): the reviews of #267 and #286 measured the heap growing about 5 to 21 times per
         * byte of save, and Android's heap is a fraction of an iPhone's address space.
         *
         * Measured (ASV-548): one snapshot read of `SaveFixtures.tenMegabyteFarm` (10,613,165 bytes) on the JVM, the
         * used heap (`Runtime` total minus free, sampled every 1 ms from a settled baseline) peaked 17.5 to 18.0 MB
         * above the baseline over three runs: about 1.7 times the file, since a streaming read keeps little. The
         * reviews' 5 to 21 times on Android would put a file at this ceiling at 0.5 to 2 GB, past some devices' heap:
         * there the model shows an `OutOfMemoryError` as [SaveParseError.TooLarge] too. The ceiling is 100 MiB
         * (104,857,600 bytes), over three times the largest real save the reviews saw (under 30 MB) and ten times
         * the fixture; it refuses crafted or corrupt files, not players.
         */
        const val MAX_FARM_BYTES: Long = 100L * 1024 * 1024

        /**
         * The longest token (a tag with its attributes, a comment, a CDATA section, a processing instruction, or a
         * character or entity reference in text, `&` to `;`), in code units of the file's encoding, a read may meet;
         * one more is [SaveParseError.MalformedXml] at the line reached; exactly this many reads. Android only, not
         * iOS (ASV-548, BACKLOG 14.1.2; see the class KDoc for Expat's CVE-2023-52425).
         *
         * Measured (ASV-548) with this scanner's states, references included, over every committed fixture
         * (`app/src/test/resources/saves`): the longest token is still 1,069 units (a fixture author's comment in
         * `pc16.farm.xml`, `mobile16.farm.xml` and `coop16/coop16`); the longest element tag 109 (the root
         * `<SaveGame xmlns:xsi=… xmlns:xsd=…>`); no fixture has a reference (no `&` at all). The game's
         * `XmlSerializer` writes values as element text, never in attributes, comments or CDATA, and escapes only
         * `&`, `<` and `>` as short entity references, so 65,536 units is 600 times its longest tag. At the ceiling,
         * Expat's re-parse of one token over its 8,096-byte buffer fills (`ExpatParser`) is about 270 KB of work in
         * UTF-8 and about 1.1 MB in UTF-16 (a 128 KB token over 16 fills), not the gigabytes of a 4 MB token. The same
         * count in both encodings: a UTF-16 token of N units is 2N bytes.
         */
        const val MAX_TOKEN_UNITS = 64 * 1024

        /** How many leading bytes [checkProlog] reads to find the root element. */
        internal const val PROLOG_LIMIT = 64 * 1024

        /**
         * Reads up to [PROLOG_LIMIT] leading bytes and returns a stream of the whole input; anything it refuses is
         * [SaveParseError.MalformedXml] with its line, so the check fails closed.
         *
         * - Before the root element only a byte-order mark, XML whitespace, `<?…?>` and `<!--…-->` may come: a
         *   `<!DOCTYPE`, anything else, or a prolog that does not reach the root inside the limit is refused.
         * - Every character from the start up to the root's first name character is printable ASCII or XML
         *   whitespace. Android 10–12's Expat (before 2.4.5, CVE-2022-25235) reads some malformed UTF-8 in a name as
         *   one name character, so a `?>` this check sees could be inside a PI target there and hide a DOCTYPE behind
         *   it; with ASCII only, both read the same bytes the same way. It also refuses control characters (an
         *   ISO-2022-JP escape).
         * - The XML declaration's `encoding`, if any, is UTF-8 or UTF-16 (the encodings this check decodes).
         * - A comment ends at its first `--`, which must be followed by `>` (XML 1.0 allows no `--` inside a comment);
         *   a processing instruction ends at the first `?>` after `<?`. A comment or PI left open is refused.
         * - When the input ends inside the limit, the bytes read are all the parser gets: a stream that has said EOF
         *   is not read again.
         */
        internal fun checkProlog(input: InputStream): InputStream = prolog(input).first

        /** [checkProlog], with the encoding it read the prolog in (UTF-16BE, UTF-16LE or UTF-8; [charsetOf]). */
        private fun prolog(input: InputStream): Pair<InputStream, Charset> {
            val prefix = ByteArray(PROLOG_LIMIT)
            var size = 0
            while (size < prefix.size) {
                val n = input.read(prefix, size, prefix.size - size)
                if (n < 0) break
                size += n
            }
            val charset = charsetOf(prefix, size)
            val text = String(prefix, 0, size, charset)
            var i = 0
            var line = 1
            fun advanceTo(end: Int) {
                for (k in i until end) {
                    val c = text[k]
                    if (!isXmlSpace(c) && c !in ' '..'~') throw SaveParseError.MalformedXml(line)
                    if (c == '\n') line++
                }
                i = end
            }
            if (text.startsWith('\uFEFF')) i = 1
            var first = true
            while (true) {
                while (i < text.length && isXmlSpace(text[i])) advanceTo(i + 1)
                if (i >= text.length) {
                    // Only whitespace after the prolog read so far: a whole short file goes to the parser, which
                    // reports it; a full prefix never reached the root.
                    if (size == prefix.size) throw SaveParseError.MalformedXml(line)
                    break
                }
                val start = i
                val end = when {
                    text.startsWith("<?", i) -> text.indexOf("?>", i + 2).let { if (it < 0) -1 else it + 2 }
                    text.startsWith("<!--", i) -> {
                        val dashes = text.indexOf("--", i + 4)
                        when {
                            dashes < 0 || dashes + 2 >= text.length -> -1
                            text[dashes + 2] == '>' -> dashes + 3
                            else -> throw SaveParseError.MalformedXml(line)
                        }
                    }
                    text[i] == '<' && i + 1 < text.length && isNameStart(text[i + 1]) -> {
                        advanceTo(i + 2)
                        break
                    }
                    else -> throw SaveParseError.MalformedXml(line)
                }
                if (end < 0) throw SaveParseError.MalformedXml(line)
                advanceTo(end)
                if (first && text.startsWith("<?xml", start) && isXmlSpace(text.getOrElse(start + 5) { 'x' })) {
                    checkEncoding(text.substring(start, end), line)
                }
                first = false
            }
            if (size < prefix.size) return ByteArrayInputStream(prefix, 0, size) to charset
            return SequenceInputStream(ByteArrayInputStream(prefix, 0, size), input) to charset
        }

        private val encodingAttribute = Regex("""\sencoding\s*=\s*(["'])([^"']*)\1""")

        /** The XML declaration names UTF-8 or UTF-16, or no encoding. */
        private fun checkEncoding(declaration: String, line: Int) {
            val name = encodingAttribute.find(declaration)?.groupValues?.get(2) ?: return
            if (name.lowercase() !in setOf("utf-8", "utf-16")) throw SaveParseError.MalformedXml(line)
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

        /** An ASCII name start (`A-Z`, `a-z`, `_`, `:`): narrower than XML's, so the check stays closed. */
        private fun isNameStart(c: Char): Boolean = c in 'A'..'Z' || c in 'a'..'z' || c == '_' || c == ':'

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

/**
 * The stream the parser reads (ASV-548): counts the file's bytes and the current token's length (markup, or a
 * reference in text), so neither
 * [SaveXmlReader.MAX_FARM_BYTES] nor [SaveXmlReader.MAX_TOKEN_UNITS] can be passed. It throws [Refusal] (an
 * [IOException], which both parsers pass on from a read) carrying the [SaveParseError]; [SaveXmlReader.read] unwraps
 * it. A token's line is the stream's own count of line ends, the line the token has reached: a line feed, a carriage
 * return, or the pair `CR LF` (one line end), as XML 1.0 normalizes them.
 *
 * The token scanner runs over **code units in the encoding [SaveXmlReader.checkProlog] detected**: 16-bit units in
 * UTF-16BE or UTF-16LE, read in that byte order (a unit split across two reads is joined), else bytes. A delimiter
 * matches only as a whole unit: U+3E22 is the bytes `22 3E` in UTF-16LE, which a byte scanner reads as a `"` and a
 * `>`; the unit scanner reads one unit that is neither. In UTF-8 every delimiter is ASCII and every byte of a
 * multi-byte sequence is 0x80 or above, so bytes are the units. The states, counted in units in every state but
 * [State.TEXT]:
 * - `TEXT`: `<` starts a token ([State.OPEN] reads on to tell which): `<!--` is a `COMMENT`, `<![CDATA[` a `CDATA`,
 *   `<?` a `PI`; `<!` (a doctype or declaration) and any other `<` a `TAG`. `&` starts a `REF`.
 * - `REF` (a character or entity reference in text, review of #306): until `;` (back to `TEXT`). Expat holds an
 *   unfinished reference whole, so `&#` and megabytes of leading zeros re-parse quadratically without the count.
 * - `TAG`: `"` enters `TAG_DQ`, `'` enters `TAG_SQ`, `>` ends the token. A doctype's internal subset (`[`…`]`) never
 *   gets here: the prolog guard refuses any doctype, so `TAG` needs no bracket state.
 * - `TAG_DQ` until the next `"`, `TAG_SQ` until the next `'` (back to `TAG`; a `>` inside is counted, not an end).
 * - `COMMENT` until `-->`, `CDATA` until `]]>`, `PI` until `?>` (back to `TEXT`).
 */
private class BoundedSaveStream(private val input: InputStream, charset: Charset) : InputStream() {
    /** A refusal on its way through the parser, which passes an [IOException] from its input on to its caller. */
    class Refusal(val error: SaveParseError) : IOException(error.message)

    private enum class State { TEXT, OPEN, TAG, TAG_DQ, TAG_SQ, COMMENT, CDATA, PI, REF }

    /** Whether units are 16-bit (UTF-16BE or UTF-16LE), and their byte order; else every byte is a unit (UTF-8). */
    private val utf16 = charset == Charsets.UTF_16BE || charset == Charsets.UTF_16LE
    private val bigEndian = charset == Charsets.UTF_16BE

    private var bytes = 0L

    /** The first byte of a UTF-16 unit whose second byte is still to come, or -1. */
    private var pending = -1

    private var state = State.TEXT

    /** The current token's length in units, from its `<` or `&`. */
    private var length = 0

    /** In [State.OPEN]: the opener being matched after `<` (`!--` or `![CDATA[`), and how many of its units matched. */
    private var opener: String? = null
    private var matched = 0

    /** The consecutive `-` (a comment) or `]` (CDATA) just read, or 1 when a PI's last unit was `?`. */
    private var run = 0

    private var line = 1

    /** Whether the last unit was a carriage return, so a line feed after it ends no second line. */
    private var afterCarriageReturn = false

    override fun read(): Int {
        val one = ByteArray(1)
        while (true) {
            val n = read(one, 0, 1)
            if (n < 0) return -1
            if (n == 1) return one[0].toInt() and 0xFF
        }
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val n = input.read(b, off, len)
        if (n <= 0) return n
        bytes += n
        if (bytes > SaveXmlReader.MAX_FARM_BYTES) throw Refusal(SaveParseError.TooLarge)
        for (k in off until off + n) {
            val byte = b[k].toInt() and 0xFF
            if (!utf16) {
                scan(byte)
            } else if (pending < 0) {
                pending = byte
            } else {
                scan(if (bigEndian) (pending shl 8) or byte else (byte shl 8) or pending)
                pending = -1
            }
        }
        return n
    }

    override fun available(): Int = input.available()

    override fun close() = input.close()

    private fun scan(unit: Int) {
        if (unit == '\r'.code || (unit == '\n'.code && !afterCarriageReturn)) line++
        afterCarriageReturn = unit == '\r'.code
        if (state == State.TEXT) {
            if (unit == '<'.code) {
                state = State.OPEN
                length = 1
                opener = null
                matched = 0
            } else if (unit == '&'.code) {
                state = State.REF
                length = 1
            }
            return
        }
        if (++length > SaveXmlReader.MAX_TOKEN_UNITS) throw Refusal(SaveParseError.MalformedXml(line))
        when (state) {
            State.OPEN -> open(unit)
            State.TAG -> tag(unit)
            State.TAG_DQ -> if (unit == '"'.code) state = State.TAG
            State.TAG_SQ -> if (unit == '\''.code) state = State.TAG
            State.COMMENT -> run = closing(unit, '-', 2)
            State.CDATA -> run = closing(unit, ']', 2)
            State.PI -> run = closing(unit, '?', 1)
            State.REF -> if (unit == ';'.code) state = State.TEXT
            State.TEXT -> Unit
        }
    }

    /** After `<`: tells a comment, a CDATA section and a PI from a tag, one unit at a time. */
    private fun open(unit: Int) {
        val target = opener
        when {
            target == null && matched == 0 && unit == '?'.code -> enter(State.PI)
            target == null && matched == 0 && unit == '!'.code -> matched = 1
            target == null && matched == 1 && unit == '-'.code -> {
                opener = COMMENT_OPENER
                matched = 2
            }
            target == null && matched == 1 && unit == '['.code -> {
                opener = CDATA_OPENER
                matched = 2
            }
            target != null && unit == target[matched].code -> {
                matched++
                if (matched == target.length) enter(if (target == COMMENT_OPENER) State.COMMENT else State.CDATA)
            }
            else -> {
                // `<!` and anything else (a declaration), or any other `<`: a tag, and this unit is part of it.
                state = State.TAG
                tag(unit)
            }
        }
    }

    private fun enter(next: State) {
        state = next
        run = 0
    }

    private fun tag(unit: Int) {
        when (unit) {
            '"'.code -> state = State.TAG_DQ
            '\''.code -> state = State.TAG_SQ
            '>'.code -> state = State.TEXT
        }
    }

    /**
     * In a comment, CDATA section or PI: a `>` after at least [needed] [mark]s ends the token (back to `TEXT`).
     * Returns the new run of [mark]s.
     */
    private fun closing(unit: Int, mark: Char, needed: Int): Int {
        if (unit == '>'.code && run >= needed) {
            state = State.TEXT
            return 0
        }
        return if (unit == mark.code) run + 1 else 0
    }

    private companion object {
        const val COMMENT_OPENER = "!--"
        const val CDATA_OPENER = "![CDATA["
    }
}
