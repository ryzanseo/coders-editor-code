package id.rizzdevs.coders

import io.github.rosemoe.sora.lang.completion.CompletionPublisher
import io.github.rosemoe.sora.lang.completion.SimpleCompletionItem
import io.github.rosemoe.sora.lang.completion.SimpleSnippetCompletionItem
import io.github.rosemoe.sora.lang.completion.SnippetDescription
import io.github.rosemoe.sora.lang.completion.snippet.parser.CodeSnippetParser

private const val JS = "const let var function return if else for while switch case break continue class extends new this super import export from default async await try catch finally throw typeof instanceof null undefined true false console document window JSON Math Array Object String Number Promise Map Set fetch setTimeout setInterval parseInt addEventListener querySelector getElementById"
private const val C_WORDS = "int char float double void long short unsigned signed struct enum union typedef const static return if else for while do switch case break continue sizeof NULL printf scanf malloc free strlen strcpy #include #define"
private const val CSS = "align-items background background-color border border-radius bottom box-shadow box-sizing color cursor display flex flex-direction flex-wrap font-family font-size font-weight gap grid grid-template-columns height justify-content left line-height margin max-width min-height opacity overflow padding position right text-align text-decoration top transform transition width z-index @media @keyframes"
private val TAGS = "html head body title meta link script style div span p a img ul ol li h1 h2 h3 h4 h5 h6 table thead tbody tr td th form input button label select option textarea nav header footer main section article aside video audio canvas svg br hr strong em pre code iframe".split(" ")

private val keywords = mapOf(
    "js" to JS, "jsx" to "$JS useState useEffect useRef useMemo useCallback className onClick onChange",
    "ts" to "$JS interface type enum string number boolean any unknown never void readonly public private implements keyof",
    "tsx" to "$JS interface type string number boolean useState useEffect useRef className onClick onChange",
    "kt" to "package import class object interface fun val var if else when for while return null true false is in as data sealed enum companion override private public internal suspend lateinit by lazy listOf mutableListOf mapOf println String Int Boolean Unit launch remember mutableStateOf Composable Modifier",
    "java" to "package import class interface enum extends implements public private protected static final void int long double boolean char String new return if else for while switch case break continue try catch finally throw throws this super null true false System.out.println ArrayList HashMap List Map Override",
    "py" to "def class return if elif else for while in not and or is None True False import from as with try except finally raise lambda yield async await global pass break continue self print len range str int float list dict set tuple open input enumerate zip isinstance __init__ __name__",
    "c" to C_WORDS, "h" to C_WORDS,
    "cpp" to "$C_WORDS class public private protected virtual override template typename namespace using std cout cin endl vector string map auto new delete nullptr",
    "cs" to "using namespace class interface public private static void int string bool var new return if else for foreach while switch case async await Task List Dictionary Console.WriteLine get set null true false",
    "php" to "function class public private protected static return if else elseif foreach for while switch case echo print new null true false array isset empty require_once include namespace use try catch \$this \$_GET \$_POST \$_SESSION strlen count json_encode json_decode",
    "go" to "package import func var const type struct interface return if else for range switch case go chan defer select map make len append fmt.Println error nil true false string int bool",
    "rs" to "fn let mut const struct enum impl trait pub use mod match if else for while loop return self Self Some None Ok Err Option Result Vec String println! format! async await",
    "rb" to "def end class module if elsif else unless while do return require attr_accessor puts each map nil true false self yield",
    "swift" to "import class struct enum protocol extension func var let if else guard for in while switch case return nil true false self String Int Bool print",
    "dart" to "import class extends with void var final const int double String bool List Map if else for while return async await Future Widget BuildContext StatelessWidget StatefulWidget setState build print",
    "sql" to "SELECT FROM WHERE INSERT INTO VALUES UPDATE SET DELETE CREATE TABLE ALTER DROP JOIN LEFT INNER ON GROUP BY ORDER HAVING LIMIT DISTINCT COUNT SUM AVG MAX MIN AND OR NOT NULL PRIMARY KEY FOREIGN REFERENCES INTEGER VARCHAR TEXT",
    "sh" to "if then else fi for do done while case esac function echo read cd ls mkdir rm cp mv grep sed awk chmod curl git export local exit",
    "ps1" to "function param if else foreach return Write-Host Get-Content Set-Content Add-Content Get-ChildItem Copy-Item Remove-Item Expand-Archive",
    "dockerfile" to "FROM RUN CMD COPY ADD WORKDIR EXPOSE ENV ARG ENTRYPOINT VOLUME USER LABEL",
    "css" to CSS, "scss" to "$CSS @include @mixin @use @import",
    "json" to "true false null", "yml" to "true false null name version services jobs steps run uses with on",
    "yaml" to "true false null name version services jobs steps run uses with on", "toml" to "true false",
    "md" to "", "txt" to "", "csv" to "",
    "xml" to "xmlns:android android:layout_width android:layout_height android:id android:text match_parent wrap_content"
)

private val snippets = mapOf(
    "js" to mapOf("log" to "console.log($0);", "fun" to "function name() {\n\t$0\n}", "arrow" to "const name = () => {\n\t$0\n};", "for" to "for (let i = 0; i < $0; i++) {\n}", "if" to "if ($0) {\n}", "try" to "try {\n\t$0\n} catch (e) {\n}"),
    "kt" to mapOf("main" to "fun main() {\n\t$0\n}", "fun" to "fun name() {\n\t$0\n}", "for" to "for (i in 0 until $0) {\n}", "if" to "if ($0) {\n}", "composable" to "@Composable\nfun Name() {\n\t$0\n}"),
    "java" to mapOf("main" to "public static void main(String[] args) {\n\t$0\n}", "sout" to "System.out.println($0);", "for" to "for (int i = 0; i < $0; i++) {\n}"),
    "py" to mapOf("def" to "def name():\n\t$0", "for" to "for i in range($0):\n\tpass", "if" to "if $0:\n\tpass", "main" to "if __name__ == \"__main__\":\n\t$0", "class" to "class Name:\n\tdef __init__(self):\n\t\t$0"),
    "c" to mapOf("main" to "#include <stdio.h>\n\nint main(void) {\n\t$0\n\treturn 0;\n}", "for" to "for (int i = 0; i < $0; i++) {\n}"),
    "cpp" to mapOf("main" to "#include <iostream>\n\nint main() {\n\t$0\n\treturn 0;\n}", "for" to "for (int i = 0; i < $0; i++) {\n}"),
    "php" to mapOf("php" to "<?php\n$0", "foreach" to "foreach (\$items as \$item) {\n\t$0\n}"),
    "html" to mapOf("!" to "<!DOCTYPE html>\n<html lang=\"id\">\n<head>\n\t<meta charset=\"UTF-8\">\n\t<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n\t<title>Document</title>\n</head>\n<body>\n\t$0\n</body>\n</html>")
)

private val members = mapOf("console" to "log error warn info table", "document" to "getElementById querySelector querySelectorAll createElement addEventListener body",
    "Math" to "floor ceil round random max min abs", "JSON" to "parse stringify")

fun complete(ext: String, text: String, before: String, publisher: CompletionPublisher) {
    val type = when (ext) { "mjs", "cjs" -> "js"; "kts" -> "kt"; "ipynb" -> "py"; "htm", "svelte", "vue" -> "html"; "cc", "hpp" -> "cpp"; else -> ext }
    val prefix = before.takeLastWhile { it.isLetterOrDigit() || it in "_$!-#@" }
    val head = before.dropLast(prefix.length)
    val dot = head.endsWith(".")
    if (prefix.isEmpty() && !dot) return
    val seen = HashSet<String>()
    fun fits(label: String) = label.startsWith(prefix, true) && label != prefix && seen.add(label)
    fun word(label: String, kind: String) { if (seen.size < 60 && fits(label)) publisher.addItem(SimpleCompletionItem(label, kind, prefix.length, label)) }
    fun snippet(label: String, body: String) {
        if (label.startsWith(prefix, true) && seen.add("snippet:$label"))
            publisher.addItem(SimpleSnippetCompletionItem(label, "Snippet", SnippetDescription(prefix.length, CodeSnippetParser.parse(body), true)))
    }
    if (dot) {
        val owner = head.dropLast(1).takeLastWhile { it.isLetterOrDigit() || it == '_' }
        members[owner]?.split(" ")?.forEach { word(it, owner) }
    } else {
        val set = if (type in listOf("ts", "tsx", "jsx")) "js" else type
        snippets[set]?.forEach { (label, body) -> snippet(label, body) }
        if (type == "html") {
            TAGS.filter { it.startsWith(prefix, true) }.forEach {
                snippet(it, (if (head.endsWith("<")) "" else "<") + "$it>$0</$it>")
            }
            (keywords.getValue("css") + " " + JS + " class id href src alt type value").split(" ").forEach { word(it, "Web") }
        } else keywords[type]?.split(" ")?.forEach { word(it, "Keyword") }
    }
    if (prefix.isNotEmpty() && text.length < 300_000)
        Regex("[A-Za-z_][A-Za-z0-9_]{2,}").findAll(text).forEach { word(it.value, "Di file ini") }
}
