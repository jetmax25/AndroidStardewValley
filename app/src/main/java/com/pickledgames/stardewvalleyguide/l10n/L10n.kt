package com.pickledgames.stardewvalleyguide.l10n

import android.app.LocaleManager
import android.content.Context
import android.content.res.Resources
import android.os.Build
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.squareup.moshi.Moshi
import java.io.IOException
import java.util.Collections
import java.util.Locale
import kotlin.concurrent.thread

/*
 * The translation lookup (ASV-660, decision D9). The call site keeps the English text, written as the iOS catalog
 * key, and these functions translate it at run time. With no catalog installed (plain JVM tests, English devices) the
 * English comes back.
 *
 * Specifiers are iOS's: `%@`, `%lld`, `%ld`, `%d`, positional `%1$@`, `%%`, and `%#@name@` in translations. Numbers
 * are formatted with `toString()`.
 *
 * Never store a result: a `val` at top level, in an `object` or a `companion`, or an enum constructor would keep the
 * old language. Use a getter (`val X: String get() = tr("…")`). `L10nSourceTest` enforces it, but cannot see a stored
 * copy of such a getter (`A(Words.DONE)`, `val ROWS = build()`): those are on the writer.
 */

/** [key]'s translation, formatted with [args]. */
fun tr(key: String, vararg args: Any?): String = L10n.text(null, key, args, null, key)

/** [tr] for a key whose translation differs between iOS packages: [table] is the package (`CoreUI`, `AppShell`, …). */
fun trc(table: String, key: String, vararg args: Any?): String = L10n.text(table, key, args, null, key)

/**
 * A counted string: [other] is the catalog key (iOS's, such as `%lld animals`); [one] is the English for a count of
 * one. With no [args] the count is the one argument.
 */
fun trn(count: Number, one: String, other: String, vararg args: Any?): String =
    L10n.counted(null, count, one, other, args)

/** [trn] for a key whose translation differs between iOS packages, such as `%@: %lld hearts`: [table] is the package. */
fun trnc(table: String, count: Number, one: String, other: String, vararg args: Any?): String =
    L10n.counted(table, count, one, other, args)

/** [key] itself: marks a key translated later with `tr(variable)`, such as an enum's title. */
@Suppress("FunctionName")
fun L(key: String): String = key

/** The installed language and catalog. */
object L10n {
    /** The six translated languages; anything else is English. */
    val LANGUAGES: List<String> = listOf("es", "pt-BR", "de", "fr", "zh-Hans", "ja")

    private const val ENGLISH = "en"
    private const val DIRECTORY = "i18n"

    /** Where the catalog files come from: the app's assets, or a test's. Paths are relative to the assets folder. */
    internal interface Source {
        /** The file's text, or null when there is none. */
        fun read(path: String): String?

        /** The file names under `i18n/android`. */
        fun overlays(): List<String>
    }

    /** One installed language. The catalog is read once, on first use or by [install]'s background thread. */
    private class Installed(val language: String, source: Source?, val fromApp: Boolean = false) {
        val catalog: Lazy<Catalog?> = lazy {
            if (source == null || language == ENGLISH) null else loadOrEnglish(source, language)
        }
    }

    @Volatile
    private var installed = Installed(ENGLISH, null)

    /**
     * [language]'s catalog, or null (English) when its files are broken: the load runs on a thread of its own, where an
     * uncaught error would close the app, and a lookup that loads it runs on the screen's thread.
     */
    private fun loadOrEnglish(source: Source, language: String): Catalog? = try {
        Catalog.load(source, language)
    } catch (e: Exception) {
        // `Log` is not there in a plain JVM test.
        runCatching { Log.e("L10n", "the $language catalog cannot be read", e) }
        null
    }

    private val missed: MutableSet<String> = Collections.synchronizedSet(LinkedHashSet())

    /** The installed language: `en` or one of [LANGUAGES]. */
    val language: String get() = installed.language

    /**
     * Tests only: wraps the translation's own text in `⟦…⟧`, never an argument, so a sweep can tell translated text
     * from a plain literal, and sees an argument that was not translated.
     */
    @Volatile
    @VisibleForTesting
    var pseudo: Boolean = false

    /** Changes whenever the words a lookup gives would: compare it to tell whether text built earlier is stale. */
    val wording: Any get() = installed.language to pseudo

    /** The keys a non-English catalog did not have, since [clearMisses]. */
    val misses: Set<String> get() = synchronized(missed) { LinkedHashSet(missed) }

    @VisibleForTesting
    fun clearMisses() = missed.clear()

    @Volatile
    private var app: Context? = null

    /**
     * The player's first language, which iOS sorts by (`Locale.preferredLanguages.first`): the app's own language
     * setting when one is set (Android 13+), else the device's first. [Locale.getDefault] and `LocaleList.getDefault()`
     * are not it: Android moves the first language the app has words for to the front, so a Swedish then German phone
     * reads as German. The language of the app's words stays [language].
     */
    fun playerLocale(): Locale {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val own = app?.getSystemService(LocaleManager::class.java)?.applicationLocales
            if (own != null && !own.isEmpty) return own[0]
        }
        return Resources.getSystem().configuration.locales[0]
    }

    /**
     * Installs the language of [locale] (default: the configuration's first). Cheap on the caller's thread: it only
     * records the language and starts a background thread that reads the catalog; a lookup made before that thread
     * finishes waits for it. English reads nothing. A language already installed, or still loading, is left alone.
     */
    fun install(context: Context, locale: Locale = context.resources.configuration.locales[0]) {
        app = context.applicationContext ?: context
        val assets = (context.applicationContext ?: context).assets
        install(
            languageOf(locale),
            object : Source {
                override fun read(path: String): String? = try {
                    assets.open(path).bufferedReader().use { it.readText() }
                } catch (_: IOException) {
                    null
                }

                override fun overlays(): List<String> = assets.list("$DIRECTORY/android").orEmpty().sorted()
            },
        )
    }

    /** What [install] does with the app's files as [source]. */
    @VisibleForTesting
    @Synchronized
    internal fun install(language: String, source: Source) {
        if (installed.fromApp && installed.language == language) return
        val next = Installed(language, source, fromApp = true)
        installed = next
        if (language != ENGLISH) thread(name = "l10n-load", isDaemon = true) { next.catalog.value }
    }

    /** Tests only: installs [language] read from [source]. */
    @VisibleForTesting
    internal fun use(language: String, source: Source?) {
        installed = Installed(language, source)
    }

    /** Tests only: as before any [install], for `L10nReset`. */
    @VisibleForTesting
    internal fun reset() {
        installed = Installed(ENGLISH, null)
        pseudo = false
        missed.clear()
    }

    /** The app language for [locale]: Traditional Chinese and every other language are English. */
    fun languageOf(locale: Locale): String = when (locale.language) {
        "es", "de", "fr", "ja" -> locale.language
        "pt" -> "pt-BR"
        "zh" -> if (locale.script == "Hant" || locale.country in setOf("TW", "HK", "MO")) ENGLISH else "zh-Hans"
        else -> ENGLISH
    }

    /** Whether [count] takes the `one` form in [language]. */
    internal fun isOne(language: String, count: Long): Boolean = when (language) {
        "zh-Hans", "ja" -> false
        "fr", "pt-BR" -> count == 0L || count == 1L
        else -> count == 1L
    }

    internal fun counted(table: String?, count: Number, one: String, other: String, args: Array<out Any?>): String {
        val english = if (count.toLong() == 1L) one else other
        val formatArgs: Array<out Any?> = if (args.isEmpty()) arrayOf<Any?>(count) else args
        return text(table, other, formatArgs, count.toLong(), english)
    }

    internal fun text(table: String?, key: String, args: Array<out Any?>, count: Long?, english: String): String {
        val state = installed
        val catalog = state.catalog.value
        val value = catalog?.find(table, key)
        if (catalog != null && value == null) missed.add(key)
        return if (value == null) format(english, args) else render(state.language, value, args, count)
    }

    private fun render(language: String, value: Value, args: Array<out Any?>, count: Long?): String = when (value) {
        is Value.Text -> format(value.value, args)
        is Value.Plural -> {
            val number = count ?: args.firstNotNullOfOrNull { it as? Int ?: it as? Long }?.toLong()
            format(value.form(language, number), args)
        }
        is Value.Substituted -> format(value.value, args) { name ->
            val sub = value.subs[name] ?: return@format null
            val argument = args.getOrNull(sub.arg - 1)
            val number = (argument as? Number)?.toLong() ?: argument?.toString()?.toLongOrNull()
            Substitution(sub.arg, sub.plural.form(language, number))
        }
    }

    private class Substitution(val arg: Int, val template: String)

    private val SPECIFIER = Regex("%%|%(?:(\\d+)\\$)?(?:#@(\\w+)@|(arg|@|lld|ld|d))")

    /**
     * [template] with its specifiers filled from [args]; one with no argument stays as written. [subArgument] is what
     * `%arg` stands for inside a substitution's form.
     */
    private fun format(
        template: String,
        args: Array<out Any?>,
        subArgument: Int? = null,
        substitution: (String) -> Substitution? = { null },
    ): String {
        val marked = pseudo
        if ('%' !in template && !marked) return template
        val result = StringBuilder()
        val own = StringBuilder()

        fun flush() {
            if (own.isEmpty()) return
            if (marked) result.append('⟦').append(own).append('⟧') else result.append(own)
            own.clear()
        }

        fun argument(value: String) {
            flush()
            result.append(value)
        }

        var next = 0
        var end = 0
        for (match in SPECIFIER.findAll(template)) {
            own.append(template, end, match.range.first)
            end = match.range.last + 1
            val spec = match.value
            if (spec == "%%") {
                own.append('%')
                continue
            }
            val name = match.groupValues[2]
            if (name.isNotEmpty()) {
                val sub = substitution(name)
                if (sub == null) {
                    own.append(spec)
                } else {
                    next = maxOf(next, sub.arg)
                    argument(format(sub.template, args, subArgument = sub.arg))
                }
                continue
            }
            val position = match.groupValues[1].toIntOrNull()
            val index = when {
                match.groupValues[3] == "arg" -> subArgument?.minus(1)
                position != null -> position - 1
                else -> next++
            }
            if (index != null && index in args.indices) argument(args[index].toString()) else own.append(spec)
        }
        own.append(template, end, template.length)
        flush()
        return result.toString()
    }

    private class Forms(val one: String?, val other: String) {
        fun form(language: String, count: Long?): String =
            if (one != null && count != null && isOne(language, count)) one else other
    }

    private class Sub(val arg: Int, val plural: Forms)

    private sealed interface Value {
        class Text(val value: String) : Value
        class Plural(private val forms: Forms) : Value {
            fun form(language: String, count: Long?): String = forms.form(language, count)
        }

        class Substituted(val value: String, val subs: Map<String, Sub>) : Value
    }

    private class Catalog(
        private val strings: Map<String, Value>,
        private val tables: Map<String, Map<String, Value>>,
        private val overlay: Map<String, Value>,
    ) {
        /** The Android overlay wins, then [table]'s own translation, then the one most iOS tables use. */
        fun find(table: String?, key: String): Value? =
            overlay[key] ?: table?.let { tables[it]?.get(key) } ?: strings[key]

        companion object {
            private val json by lazy { Moshi.Builder().build().adapter(Any::class.java) }

            fun load(source: Source, language: String): Catalog {
                val ios = source.read("$DIRECTORY/ios/$language.json")?.let(::parse).orEmpty()
                val overlay = LinkedHashMap<String, Value>()
                for (name in source.overlays()) {
                    val file = source.read("$DIRECTORY/android/$name")?.let(::parse).orEmpty()
                    for ((key, entry) in file) {
                        map(entry)[language]?.let { overlay[key] = value(it) }
                    }
                }
                return Catalog(
                    values(ios["strings"]),
                    map(ios["tables"]).mapValues { values(it.value) },
                    overlay,
                )
            }

            private fun parse(text: String): Map<String, Any?> = map(json.fromJson(text))

            @Suppress("UNCHECKED_CAST")
            private fun map(node: Any?): Map<String, Any?> = node as? Map<String, Any?> ?: emptyMap()

            private fun values(node: Any?): Map<String, Value> = map(node).mapValues { value(it.value) }

            private fun value(node: Any?): Value {
                if (node is String) return Value.Text(node)
                val entry = map(node)
                entry["plural"]?.let { return Value.Plural(forms(it)) }
                return Value.Substituted(
                    entry["value"] as String,
                    map(entry["subs"]).mapValues { (_, sub) ->
                        Sub((map(sub)["arg"] as Double).toInt(), forms(map(sub)["plural"]))
                    },
                )
            }

            private fun forms(node: Any?): Forms = Forms(map(node)["one"] as String?, map(node)["other"] as String)
        }
    }
}
