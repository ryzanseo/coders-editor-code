package id.rizzdevs.coders

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import io.github.rosemoe.sora.lang.EmptyLanguage
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.analysis.StyleReceiver
import io.github.rosemoe.sora.lang.completion.CompletionPublisher
import io.github.rosemoe.sora.lang.styling.MappedSpans
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.lang.styling.TextStyle
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.ContentReference
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme as C
import java.util.concurrent.Executors

private val words = ("abstract as async await bool boolean break case catch char class const continue def default defer del do double echo elif else enum export extends false final finally float fn for foreach from fun func function go if impl implements import in include int interface is lambda let long match mod module mut namespace new nil not null object or and override package pass private protected pub public raise require return self static struct super switch this throw throws trait true try type typeof use using val var void when where while with yield None True False " +
    "SELECT FROM WHERE INSERT UPDATE DELETE CREATE TABLE JOIN").split(" ").toSet()

private fun rules(ext: String): Regex {
    val comment = when (ext) {
        "html", "htm", "xml", "md" -> """<!--[\s\S]*?(?:-->|$)"""
        "py", "rb", "sh", "yml", "yaml", "toml", "env", "ps1", "dockerfile", "ini" -> """#[^\n]*"""
        "sql" -> """--[^\n]*|/\*[\s\S]*?(?:\*/|$)"""
        "css", "scss", "json", "ipynb" -> """/\*[\s\S]*?(?:\*/|$)"""
        "txt", "log", "csv" -> """(?!)"""
        else -> """//[^\n]*|/\*[\s\S]*?(?:\*/|$)"""
    }
    val tag = if (ext in listOf("html", "htm", "xml", "svelte", "vue")) """</?[\w:-]+|/?>""" else """(?!)"""
    return Regex("""($comment)|("(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|`(?:\\.|[^`\\])*`)|($tag)|\b(\d+(?:\.\d+)?)\b|([A-Za-z_]\w*)(\s*\()?""")
}

class SimpleHighlight(private val ext: String) : EmptyLanguage() {
    private val manager = object : AnalyzeManager {
        private val worker = Executors.newSingleThreadExecutor()
        private val main = Handler(Looper.getMainLooper())
        private val regex = rules(ext)
        private var receiver: StyleReceiver? = null
        private var content: ContentReference? = null
        @Volatile private var version = 0

        override fun setReceiver(receiver: StyleReceiver?) { this.receiver = receiver }
        override fun reset(content: ContentReference, extraArguments: Bundle) { this.content = content; rerun() }
        override fun insert(start: CharPosition, end: CharPosition, insertedContent: CharSequence) = rerun()
        override fun delete(start: CharPosition, end: CharPosition, deletedContent: CharSequence) = rerun()
        override fun destroy() { receiver = null; worker.shutdownNow() }

        override fun rerun() {
            val text = content?.reference?.toString() ?: return
            val current = ++version
            if (worker.isShutdown || text.length > 300_000) return
            worker.execute {
                if (current != version) return@execute
                val styles = analyze(text)
                main.post { if (current == version) receiver?.setStyles(this, styles) }
            }
        }

        private fun analyze(text: String): Styles {
            val spans = MappedSpans.Builder()
            var line = 0
            var column = 0
            var at = 0
            val normal = TextStyle.makeStyle(C.TEXT_NORMAL)
            spans.addIfNeeded(0, 0, normal)
            fun paint(to: Int, style: Long) {
                if (to <= at) return
                spans.addIfNeeded(line, column, style)
                while (at < to) {
                    if (text[at++] == '\n') {
                        line++; column = 0
                        spans.addIfNeeded(line, 0, style)
                    } else column++
                }
            }
            for (m in regex.findAll(text)) {
                val g = m.groups
                val word = g[5]?.value
                val color = when {
                    g[1] != null -> C.COMMENT
                    g[2] != null -> C.LITERAL
                    g[3] != null -> C.HTML_TAG
                    g[4] != null -> C.ATTRIBUTE_VALUE
                    word in words -> C.KEYWORD
                    g[6] != null -> C.FUNCTION_NAME
                    else -> continue
                }
                paint(m.range.first, normal)
                paint(if (g[6] != null) g[5]!!.range.last + 1 else m.range.last + 1, TextStyle.makeStyle(color))
            }
            paint(text.length, normal)
            spans.determine(line)
            return Styles(spans.build())
        }
    }

    override fun getAnalyzeManager(): AnalyzeManager = manager

    override fun requireAutoComplete(content: ContentReference, position: CharPosition, publisher: CompletionPublisher, extraArguments: Bundle) {
        val before = content.getLine(position.line).substring(0, position.column)
        complete(ext, content.reference.toString(), before, publisher)
    }
}
