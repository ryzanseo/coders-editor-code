package id.rizzdevs.coders

import android.graphics.Typeface
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.event.SelectionChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme as C
import io.github.rosemoe.sora.widget.schemes.SchemeDarcula

import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalConfiguration

private val Bg = Color(0xFF1E1E1E)
private val Panel = Color(0xFF252526)
private val Side = Color(0xFF181818)
private val Ink = Color(0xFFCCCCCC)
private val Muted = Color(0xFF858585)
private val Line = Color(0xFF333333)
private val Accent = Color(0xFF007ACC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(darkColorScheme(primary = Accent, onPrimary = Color.White, background = Bg, surface = Panel, onBackground = Ink, onSurface = Ink)) {
                Surface(Modifier.fillMaxSize(), color = Bg) { App() }
            }
        }
    }
}

@Composable
private fun Action(label: String, color: Color = Ink, onClick: () -> Unit) =
    Box(Modifier.defaultMinSize(48.dp, 48.dp).clickable(onClick = onClick).padding(horizontal = 12.dp), Alignment.Center) {
        Text(label, color = color, fontSize = 14.sp)
    }

@Composable
private fun Header(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(Side).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
        Spacer(Modifier.height(48.dp))
    }
    HorizontalDivider(color = Line)
}

@Composable
private fun Badge(name: String, folder: Boolean) {
    val ext = name.substringAfterLast('.', "").lowercase()
    val (label, color) = when (ext) {
        "js", "jsx" -> "JS" to 0xFFE5C07B
        "ts", "tsx" -> "TS" to 0xFF3178C6
        "html", "htm" -> "<>" to 0xFFE37933
        "css", "scss" -> "#" to 0xFF519ABA
        "json" -> "{}" to 0xFFCBCB41
        "py" -> "PY" to 0xFF4EC9B0
        "php" -> "PHP" to 0xFF8993BE
        "java" -> "J" to 0xFFCC6D2E
        "kt", "kts" -> "KT" to 0xFFA97BFF
        "rs" -> "RS" to 0xFFDEA584
        "go" -> "GO" to 0xFF00ADD8
        "md" -> "M↓" to 0xFF9CDCFE
        "xml" -> "XML" to 0xFFE37933
        else -> "≡" to 0xFF858585
    }
    val icon = if (folder) null else fileIcon(LocalContext.current, name)
    if (icon != null) Image(icon, null, Modifier.padding(end = 8.dp).size(24.dp))
    else Box(Modifier.padding(end = 8.dp).size(24.dp).background(if (folder) Color.Transparent else Color(color), RoundedCornerShape(4.dp)), Alignment.Center) {
        Text(if (folder) "📁" else label, color = Side, fontSize = if (label.length > 2) 8.sp else 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun Entry(title: String, detail: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp)) {
        Text(title, color = Accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(detail, color = Muted, fontSize = 12.sp)
    }
    HorizontalDivider(color = Line)
}

@Composable
fun App(vm: MainViewModel = viewModel()) {
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    var sidebar by remember { mutableStateOf(wide) }
    var home by remember { mutableStateOf(true) }
    var creating by remember { mutableStateOf<Boolean?>(null) }
    var renaming by remember { mutableStateOf<Node?>(null) }
    var deleting by remember { mutableStateOf<Node?>(null) }
    var closing by remember { mutableStateOf<Tab?>(null) }
    var input by remember { mutableStateOf("") }
    val folderPicker = rememberLauncherForActivityResult(OpenDocumentTree()) { it?.let { u -> vm.openFolder(u); home = false; sidebar = true } }
    val filePicker = rememberLauncherForActivityResult(OpenDocument()) {
        it?.let { u -> vm.open(u, DocumentFile.fromSingleUri(vm.getApplication(), u)?.name ?: "file"); home = false; sidebar = wide }
    }
    fun ask(folder: Boolean, prefix: String = "") { input = prefix; creating = folder }
    BackHandler(!home) { if (sidebar && !wide) sidebar = false else home = true }
    LaunchedEffect(vm.message) { if (vm.message != null) { delay(2000); vm.message = null } }

    Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        if (home) Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center) {
            Text("</>", color = Accent, fontSize = 40.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            Text("Coders", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("Your code. Anywhere.", color = Muted)
            Spacer(Modifier.height(32.dp))
            if (vm.root != null) Entry("Lanjutkan", vm.root?.name ?: "") { home = false }
            Entry("Open Folder", "Pilih workspace") { folderPicker.launch(null) }
            Entry("Open File", "Buka satu file") { filePicker.launch(arrayOf("*/*")) }
        } else Column(Modifier.fillMaxSize()) {
            Header(vm.current?.name ?: vm.root?.name ?: "Coders") {
                Action("⌂") { home = true }
                Action("☰", if (sidebar) Accent else Ink) { sidebar = !sidebar }
            }
            Box(Modifier.weight(1f)) {
                Row(Modifier.fillMaxSize()) {
                    if (wide && sidebar) Spacer(Modifier.width(260.dp))
                    Column(Modifier.weight(1f).fillMaxHeight()) { EditorPage(vm) { closing = it } }
                }
                if (sidebar) {
                    if (!wide) Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { sidebar = false })
                    Column(Modifier.width(260.dp).fillMaxHeight().background(Side)) {
                        Header("EXPLORER") {
                            if (vm.root != null) {
                                Action("+📄") { ask(false) }
                                Action("+📁") { ask(true) }
                                Action("↻") { vm.refresh() }
                            }
                        }
                        if (vm.root == null) Action("Open Folder", Accent) { folderPicker.launch(null) }
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(vm.visible(), key = { it.file.uri.toString() }) { node ->
                                var menu by remember { mutableStateOf(false) }
                                Row(Modifier.fillMaxWidth().height(40.dp).clickable {
                                    if (node.dir) vm.toggle(node) else { vm.open(node.file.uri, node.name); if (!wide) sidebar = false }
                                }.padding(start = (8 + 14 * node.path.count { it == '/' }).dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (!node.dir) "" else if (node.path in vm.expanded) "▾" else "▸", Modifier.width(18.dp), color = Muted)
                                    if (!node.dir) Badge(node.name, false)
                                    Text(node.name, Modifier.weight(1f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Box {
                                        Text("⋮", Modifier.clickable { menu = true }.padding(horizontal = 14.dp, vertical = 8.dp), color = Muted)
                                        DropdownMenu(menu, { menu = false }) {
                                            if (node.dir) {
                                                DropdownMenuItem({ Text("File baru di sini") }, { menu = false; ask(false, node.path + "/") })
                                                DropdownMenuItem({ Text("Folder baru di sini") }, { menu = false; ask(true, node.path + "/") })
                                            }
                                            DropdownMenuItem({ Text("Ganti nama") }, { menu = false; input = node.name; renaming = node })
                                            DropdownMenuItem({ Text("Hapus") }, { menu = false; deleting = node })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        vm.message?.let {
            Text(it, Modifier.align(Alignment.TopEnd).padding(12.dp).widthIn(max = 260.dp)
                .background(Color(0xFF333842), RoundedCornerShape(8.dp)).padding(horizontal = 16.dp, vertical = 12.dp), color = Color.White, fontSize = 13.sp)
        }
    }

    creating?.let { folder ->
        AlertDialog({ creating = null },
            title = { Text(if (folder) "Folder baru" else "File baru") },
            text = { Column {
                OutlinedTextField(input, { input = it }, singleLine = true, label = { Text("Path, contoh: App/Lib/index.js") })
                Text("Atau pilih folder:", Modifier.padding(top = 12.dp), color = Muted, fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    (listOf("") + vm.visible().filter { it.dir }.map { it.path + "/" }).forEach { dir ->
                        Action("/$dir", Accent) { input = dir + input.substringAfterLast('/') }
                    }
                }
            } },
            confirmButton = { TextButton({ vm.create(input, folder); creating = null }) { Text("Buat") } },
            dismissButton = { TextButton({ creating = null }) { Text("Batal") } })
    }
    renaming?.let { node ->
        AlertDialog({ renaming = null }, title = { Text("Ganti nama") },
            text = { OutlinedTextField(input, { input = it }, singleLine = true) },
            confirmButton = { TextButton({ if (input.isNotBlank()) vm.rename(node, input.trim()); renaming = null }) { Text("OK") } },
            dismissButton = { TextButton({ renaming = null }) { Text("Batal") } })
    }
    deleting?.let { node ->
        AlertDialog({ deleting = null }, title = { Text("Hapus ${node.name}?") },
            text = { Text("Tidak bisa dibatalkan. Perubahan yang belum disimpan ikut hilang.") },
            confirmButton = { TextButton({ vm.delete(node); deleting = null }) { Text("Hapus") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Batal") } })
    }
    closing?.let { tab ->
        AlertDialog({ closing = null }, title = { Text("Simpan ${tab.name}?") },
            confirmButton = { TextButton({ vm.save(tab) { if (!tab.dirty) vm.close(tab) }; closing = null }) { Text("Save") } },
            dismissButton = { Row {
                TextButton({ vm.close(tab); closing = null }) { Text("Discard") }
                TextButton({ closing = null }) { Text("Cancel") }
            } })
    }
}

private fun tabPath(tab: Tab, root: DocumentFile?): String {
    val id = runCatching { DocumentsContract.getDocumentId(tab.uri) }.getOrNull() ?: return tab.name
    val rootId = root?.let { runCatching { DocumentsContract.getDocumentId(it.uri) }.getOrNull() }
    val path = if (rootId != null && id.startsWith("$rootId/")) id.removePrefix("$rootId/") else id.substringAfter(':')
    return if ('/' in path) "/$path" else tab.name
}

private fun scheme() = SchemeDarcula().apply {
    mapOf(C.WHOLE_BACKGROUND to 0xFF1E1E1E, C.LINE_NUMBER_BACKGROUND to 0xFF1E1E1E, C.LINE_NUMBER to 0xFF858585,
        C.LINE_DIVIDER to 0xFF333333, C.CURRENT_LINE to 0xFF2A2A2A, C.SELECTED_TEXT_BACKGROUND to 0xFF264F78,
        C.TEXT_NORMAL to 0xFFD4D4D4, C.KEYWORD to 0xFF569CD6, C.COMMENT to 0xFF6A9955, C.LITERAL to 0xFFCE9178,
        C.HTML_TAG to 0xFF4EC9B0, C.ATTRIBUTE_VALUE to 0xFFB5CEA8, C.FUNCTION_NAME to 0xFFDCDCAA
    ).forEach { (id, color) -> setColor(id, color.toInt()) }
}

@Composable
private fun ColumnScope.EditorPage(vm: MainViewModel, askClose: (Tab) -> Unit) {
    val tab = vm.current ?: return Text("Belum ada file terbuka", Modifier.padding(24.dp), color = Muted)
    var editor by remember { mutableStateOf<CodeEditor?>(null) }
    var cursor by remember(tab.uri) { mutableStateOf("Ln 1 : 1") }
    val csv = tab.name.endsWith(".csv", true) || tab.name.endsWith(".tsv", true)
    var table by remember(tab.uri) { mutableStateOf(csv) }
    Header(tab.name) {
        if (csv) Action(if (table) "Teks" else "Tabel", Accent) { table = !table }
        if (!table) {
            Action("↶") { editor?.undo() }
            Action("↷") { editor?.redo() }
        }
        Action("Save", if (tab.dirty) Accent else Muted) { vm.save(tab) }
    }
    Row(Modifier.fillMaxWidth().background(Panel).horizontalScroll(rememberScrollState())) {
        vm.tabs.forEach { t ->
            Row(Modifier.background(if (t == tab) Bg else Panel), verticalAlignment = Alignment.CenterVertically) {
                val duplicate = vm.tabs.count { it.name == t.name } > 1
                Row(Modifier.height(48.dp).clickable { vm.current = t }.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Badge(t.name, false)
                    Text((if (duplicate) tabPath(t, vm.root) else t.name) + if (t.dirty) " ●" else "",
                        color = if (t == tab) Ink else Muted, fontSize = 14.sp,
                        fontStyle = if (duplicate) FontStyle.Italic else FontStyle.Normal)
                }
                Action("×", Muted) { if (t.dirty) askClose(t) else vm.close(t) }
            }
        }
    }
    if (table) CsvTable(tab, Modifier.weight(1f)) else {
    key(tab.uri) {
        AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { context ->
            CodeEditor(context).apply {
                colorScheme = scheme()
                typefaceText = Typeface.MONOSPACE
                typefaceLineNumber = Typeface.MONOSPACE
                setTextSize(14f)
                setEditorLanguage(SimpleHighlight(tab.name.substringAfterLast('.').lowercase()))
                setText(tab.content)
                subscribeEvent(ContentChangeEvent::class.java) { e, _ ->
                    if (e.action != ContentChangeEvent.ACTION_SET_NEW_TEXT) tab.dirty = true
                }
                subscribeEvent(SelectionChangeEvent::class.java) { e, _ -> cursor = "Ln ${e.left.line + 1} : ${e.left.column + 1}" }
                editor = this
            }
        }, onRelease = { it.release() })
    }
    Row(Modifier.fillMaxWidth().background(Panel).horizontalScroll(rememberScrollState())) {
        listOf("{}", "()", "[]", "<>", ";", ":", "=", "=>", ".", ",", "'", "\"", "/", "_").forEach { s ->
            Action(s) { editor?.insertText(s, if (s in listOf("{}", "()", "[]", "<>")) 1 else s.length) }
        }
    }
    }
    Row(Modifier.fillMaxWidth().background(Accent).padding(horizontal = 12.dp, vertical = 4.dp), Arrangement.SpaceBetween) {
        listOf(tab.name.substringAfterLast('.', "txt").uppercase(), "UTF-8", cursor).forEach { Text(it, color = Color.White, fontSize = 12.sp) }
    }
}
